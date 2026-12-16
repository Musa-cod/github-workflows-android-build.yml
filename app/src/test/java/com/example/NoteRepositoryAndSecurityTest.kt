package com.example

import android.content.Context
import android.util.Base64
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ChecklistItem
import com.example.data.repository.NoteRepository
import com.example.data.repository.SearchFilter
import com.example.editor.EditorSnapshot
import com.example.editor.RichFormatAction
import com.example.editor.RichTextFormatter
import com.example.editor.UndoRedoManager
import com.example.security.CryptoService
import com.example.security.EncryptedPayload
import com.example.security.InputSanitizer
import com.example.security.PasswordHash
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoteRepositoryAndSecurityTest {

  private lateinit var db: AppDatabase
  private lateinit var repository: NoteRepository
  private lateinit var crypto: CryptoService

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    crypto = JvmTestCryptoService()
    repository =
      NoteRepository(
        context = context,
        noteDao = db.noteDao(),
        notebookDao = db.notebookDao(),
        tagDao = db.tagDao(),
        attachmentDao = db.attachmentDao(),
        versionDao = db.noteVersionDao(),
        crypto = crypto,
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun createUpdateArchiveRestoreAndTrashNote() = runTest {
    val nbId = repository.createNotebook("Work")
    val noteId = repository.createNote("Meeting", "Initial notes", notebookId = nbId, tagNames = listOf("urgent"))

    val loaded = repository.getNoteById(noteId)
    assertNotNull(loaded)
    assertEquals("Meeting", loaded!!.note.title)
    assertEquals(nbId, loaded.note.notebookId)
    assertEquals(1, loaded.tags.size)

    repository.setArchived(noteId, true)
    assertEquals(0, repository.observeActiveNotes().first().size)
    assertEquals(1, repository.observeArchivedNotes().first().size)

    repository.setArchived(noteId, false)
    assertEquals(1, repository.observeActiveNotes().first().size)

    repository.moveToTrash(noteId)
    assertEquals(1, repository.observeDeletedNotes().first().size)
    repository.restoreFromTrash(noteId)
    assertEquals(0, repository.observeDeletedNotes().first().size)
  }

  @Test
  fun lockAndDecryptNoteWithPassword() = runTest {
    val noteId = repository.createNote("Secret Plan", "Sensitive blueprint", listOf(ChecklistItem("1", "Task", false)))
    assertTrue(repository.lockNote(noteId, "MyStrongPass123"))

    val lockedRow = repository.getNoteById(noteId)!!.note
    assertTrue(lockedRow.isLocked)
    assertEquals("", lockedRow.contentMarkdown) // Plaintext wiped from DB row

    assertNull(repository.decryptLockedNote(noteId, "WrongPass"))
    val decrypted = repository.decryptLockedNote(noteId, "MyStrongPass123")
    assertNotNull(decrypted)
    assertEquals("Sensitive blueprint", decrypted!!.contentMarkdown)
  }

  @Test
  fun ftsSearchAndVersionRestoreWork() = runTest {
    val id = repository.createNote("Project Alpha", "Encrypted architecture draft")
    repository.updateNoteContent(
      noteId = id,
      title = "Project Alpha v2",
      contentMarkdown = "Updated architecture details",
      checklist = emptyList(),
      notebookId = null,
      colorAccent = null,
      reminderAt = null,
      recordVersion = true,
      versionSummary = "v2",
    )

    val versions = repository.observeVersions(id).first()
    assertTrue(versions.size >= 2)
    val oldest = versions.last()
    repository.restoreVersion(id, oldest)
    assertEquals("Project Alpha", repository.getNoteById(id)!!.note.title)

    val searchResults = repository.searchNotes(SearchFilter(query = "Encrypted")).first()
    assertEquals(1, searchResults.size)
  }

  @Test
  fun inputSanitizerBlocksPathTraversal() {
    val base = File("/tmp/inkvault_test_dir")
    val safe = InputSanitizer.resolveConfinedFile(base, "../../etc/passwd")
    assertTrue(safe.canonicalPath.startsWith(base.canonicalPath))
    assertFalse(safe.name.contains(".."))
  }

  @Test
  fun undoRedoAndRichFormatterWork() {
    val manager = UndoRedoManager()
    manager.reset(EditorSnapshot("T1", "Hello"))
    manager.record(EditorSnapshot("T1", "Hello World"))
    assertTrue(manager.canUndo)
    assertEquals("Hello", manager.undo()!!.content)
    assertTrue(manager.canRedo)
    assertEquals("Hello World", manager.redo()!!.content)

    val (formatted, _) = RichTextFormatter.applyFormat("Hello", 0, 5, RichFormatAction.BOLD)
    assertEquals("**Hello**", formatted)
  }
}

private class JvmTestCryptoService : CryptoService {
  private val random = SecureRandom()
  private val masterKey = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")

  override fun encryptWithKeystore(plainBytes: ByteArray): EncryptedPayload {
    val iv = generateRandomBytes(12)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
    return EncryptedPayload(
      Base64.encodeToString(cipher.doFinal(plainBytes), Base64.NO_WRAP),
      Base64.encodeToString(iv, Base64.NO_WRAP),
    )
  }

  override fun decryptWithKeystore(payload: EncryptedPayload): ByteArray {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(
      Cipher.DECRYPT_MODE,
      masterKey,
      GCMParameterSpec(128, Base64.decode(payload.ivBase64, Base64.NO_WRAP)),
    )
    return cipher.doFinal(Base64.decode(payload.ciphertextBase64, Base64.NO_WRAP))
  }

  override fun encryptStringWithKeystore(plaintext: String): EncryptedPayload =
    encryptWithKeystore(plaintext.toByteArray(Charsets.UTF_8))

  override fun decryptStringWithKeystore(payload: EncryptedPayload): String =
    String(decryptWithKeystore(payload), Charsets.UTF_8)

  override fun encryptWithPassword(plainBytes: ByteArray, password: CharArray, salt: ByteArray): EncryptedPayload {
    val key = derive(password, salt)
    val iv = generateRandomBytes(12)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
    return EncryptedPayload(
      Base64.encodeToString(cipher.doFinal(plainBytes), Base64.NO_WRAP),
      Base64.encodeToString(iv, Base64.NO_WRAP),
    )
  }

  override fun decryptWithPassword(payload: EncryptedPayload, password: CharArray, salt: ByteArray): ByteArray {
    val key = derive(password, salt)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(
      Cipher.DECRYPT_MODE,
      key,
      GCMParameterSpec(128, Base64.decode(payload.ivBase64, Base64.NO_WRAP)),
    )
    return cipher.doFinal(Base64.decode(payload.ciphertextBase64, Base64.NO_WRAP))
  }

  override fun hashPassword(password: CharArray, existingSalt: ByteArray?): PasswordHash {
    val salt = existingSalt ?: generateRandomBytes(16)
    val key = derive(password, salt).encoded
    return PasswordHash(
      Base64.encodeToString(key, Base64.NO_WRAP),
      Base64.encodeToString(salt, Base64.NO_WRAP),
    )
  }

  override fun verifyPassword(password: CharArray, expectedHashBase64: String, saltBase64: String): Boolean {
    val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
    val actual = hashPassword(password, salt)
    return MessageDigest.isEqual(
      Base64.decode(actual.hashBase64, Base64.NO_WRAP),
      Base64.decode(expectedHashBase64, Base64.NO_WRAP),
    )
  }

  override fun generateRandomBytes(length: Int): ByteArray = ByteArray(length).also { random.nextBytes(it) }

  private fun derive(password: CharArray, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(password, salt, 10_000, 256)
    val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    return SecretKeySpec(bytes, "AES")
  }
}
