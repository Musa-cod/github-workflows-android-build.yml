package com.example.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.data.local.AppDatabase
import com.example.security.CryptoService
import com.example.security.EncryptedPayload
import com.example.security.InputSanitizer
import com.example.security.KeystoreCryptoManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupManifest(
  val formatVersion: Int = 1,
  val createdAt: Long,
  val saltBase64: String,
  val ivBase64: String,
  val attachmentCount: Int,
)

data class BackupRecord(
  val fileName: String,
  val file: File,
  val createdAt: Long,
  val sizeBytes: Long,
)

/**
 * Exports and restores the entire SQLCipher database + app-private attachments into a single
 * password-protected encrypted .zip archive (outer ZIP with manifest.json + AES-256-GCM encrypted vault.enc).
 */
@Singleton
class BackupManager @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val database: AppDatabase,
  private val crypto: CryptoService,
) {
  private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

  val backupDir: File
    get() = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }

  suspend fun createEncryptedBackupToFile(
    password: String,
    maxKeptBackups: Int = 5,
  ): Result<BackupRecord> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(password.length >= 4) { "Backup password must be at least 4 characters" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(backupDir, "InkVault_Backup_$stamp.zip")
        outFile.outputStream().use { out ->
          writeEncryptedBackupStream(password, out)
        }
        pruneOldBackups(maxKeptBackups)
        BackupRecord(
          fileName = outFile.name,
          file = outFile,
          createdAt = outFile.lastModified(),
          sizeBytes = outFile.length(),
        )
      }
    }

  suspend fun createEncryptedBackupToUri(
    password: String,
    destinationUri: Uri,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        require(password.length >= 4) { "Backup password must be at least 4 characters" }
        context.contentResolver.openOutputStream(destinationUri)?.use { out ->
          writeEncryptedBackupStream(password, out)
        } ?: error("Unable to open destination output stream")
      }
    }

  private fun writeEncryptedBackupStream(password: String, outputStream: OutputStream) {
    // Checkpoint WAL into main database file before copying
    runCatching {
      database.openHelper.writableDatabase.query(SimpleSQLiteQuery("PRAGMA wal_checkpoint(FULL)"))
        .close()
    }

    val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
    val attachmentsRoot = File(context.filesDir, "attachments")
    val attachmentFiles =
      attachmentsRoot.listFiles()?.filter { it.isFile } ?: emptyList()

    // 1. Build inner ZIP containing database + all attachment files
    val innerBytes = ByteArrayOutputStream()
    ZipOutputStream(innerBytes).use { innerZip ->
      if (dbFile.exists()) {
        innerZip.putNextEntry(ZipEntry("database/${AppDatabase.DB_NAME}"))
        dbFile.inputStream().use { it.copyTo(innerZip) }
        innerZip.closeEntry()
      }
      for (att in attachmentFiles) {
        innerZip.putNextEntry(ZipEntry("attachments/${att.name}"))
        att.inputStream().use { it.copyTo(innerZip) }
        innerZip.closeEntry()
      }
    }

    // 2. Encrypt inner ZIP with PBKDF2-HMAC-SHA256 + AES-256-GCM
    val salt = crypto.generateRandomBytes(KeystoreCryptoManager.SALT_BYTES)
    val encryptedPayload =
      crypto.encryptWithPassword(
        plainBytes = innerBytes.toByteArray(),
        password = password.toCharArray(),
        salt = salt,
      )
    val ciphertextBytes = Base64.decode(encryptedPayload.ciphertextBase64, Base64.NO_WRAP)

    val manifest =
      BackupManifest(
        createdAt = System.currentTimeMillis(),
        saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
        ivBase64 = encryptedPayload.ivBase64,
        attachmentCount = attachmentFiles.size,
      )

    // 3. Write outer standard .zip containing manifest.json + vault.enc
    ZipOutputStream(outputStream).use { outerZip ->
      outerZip.putNextEntry(ZipEntry("manifest.json"))
      outerZip.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
      outerZip.closeEntry()

      outerZip.putNextEntry(ZipEntry("vault.enc"))
      outerZip.write(ciphertextBytes)
      outerZip.closeEntry()
    }
  }

  suspend fun restoreFromEncryptedUri(uri: Uri, password: String): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          restoreFromStream(stream, password)
        } ?: error("Unable to open backup file")
      }
    }

  suspend fun restoreFromLocalFile(file: File, password: String): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        file.inputStream().use { stream -> restoreFromStream(stream, password) }
      }
    }

  private fun restoreFromStream(inputStream: InputStream, password: String): Int {
    var manifest: BackupManifest? = null
    var encryptedVaultBytes: ByteArray? = null

    ZipInputStream(inputStream).use { outerZip ->
      var entry = outerZip.nextEntry
      while (entry != null) {
        when (entry.name) {
          "manifest.json" -> {
            val text = outerZip.readBytes().toString(Charsets.UTF_8)
            manifest = json.decodeFromString<BackupManifest>(text)
          }
          "vault.enc" -> {
            encryptedVaultBytes = outerZip.readBytes()
          }
        }
        outerZip.closeEntry()
        entry = outerZip.nextEntry
      }
    }

    val parsedManifest = manifest ?: error("Invalid InkVault backup: missing manifest.json")
    val vaultBytes = encryptedVaultBytes ?: error("Invalid InkVault backup: missing vault.enc")
    val salt = Base64.decode(parsedManifest.saltBase64, Base64.NO_WRAP)

    val decryptedInnerZip =
      crypto.decryptWithPassword(
        payload =
          EncryptedPayload(
            ciphertextBase64 = Base64.encodeToString(vaultBytes, Base64.NO_WRAP),
            ivBase64 = parsedManifest.ivBase64,
          ),
        password = password.toCharArray(),
        salt = salt,
      )

    database.close()

    val dbTarget = context.getDatabasePath(AppDatabase.DB_NAME)
    dbTarget.parentFile?.mkdirs()
    val walFile = File(dbTarget.path + "-wal")
    val shmFile = File(dbTarget.path + "-shm")
    if (walFile.exists()) walFile.delete()
    if (shmFile.exists()) shmFile.delete()

    val attachmentsRoot = File(context.filesDir, "attachments").apply { mkdirs() }
    var restoredFiles = 0

    ZipInputStream(ByteArrayInputStream(decryptedInnerZip)).use { innerZip ->
      var entry = innerZip.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          when {
            entry.name == "database/${AppDatabase.DB_NAME}" -> {
              dbTarget.outputStream().use { out -> innerZip.copyTo(out) }
              restoredFiles++
            }
            entry.name.startsWith("attachments/") -> {
              val relName = entry.name.removePrefix("attachments/")
              val dest = InputSanitizer.resolveConfinedFile(attachmentsRoot, relName)
              dest.outputStream().use { out -> innerZip.copyTo(out) }
              restoredFiles++
            }
          }
        }
        innerZip.closeEntry()
        entry = innerZip.nextEntry
      }
    }
    return restoredFiles
  }

  fun listLocalBackups(): List<BackupRecord> {
    return backupDir
      .listFiles()
      ?.filter { it.isFile && it.name.endsWith(".zip") }
      ?.sortedByDescending { it.lastModified() }
      ?.map {
        BackupRecord(
          fileName = it.name,
          file = it,
          createdAt = it.lastModified(),
          sizeBytes = it.length(),
        )
      } ?: emptyList()
  }

  fun pruneOldBackups(maxKeptBackups: Int) {
    val backups = listLocalBackups()
    if (backups.size > maxKeptBackups) {
      backups.drop(maxKeptBackups).forEach { it.file.delete() }
    }
  }
}
