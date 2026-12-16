package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.local.AttachmentDao
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentType
import com.example.data.local.ChecklistItem
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTagCrossRef
import com.example.data.local.NoteVersionDao
import com.example.data.local.NoteVersionEntity
import com.example.data.local.NoteWithDetails
import com.example.data.local.NotebookDao
import com.example.data.local.NotebookEntity
import com.example.data.local.TagDao
import com.example.data.local.TagEntity
import com.example.security.CryptoService
import com.example.security.EncryptedPayload
import com.example.security.InputSanitizer
import com.example.security.KeystoreCryptoManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class SearchFilter(
  val query: String = "",
  val notebookId: Long? = null,
  val tagId: Long? = null,
  val attachmentType: AttachmentType? = null,
  val fromDateMillis: Long? = null,
  val toDateMillis: Long? = null,
  val includeArchived: Boolean = false,
)

@Singleton
class NoteRepository @Inject constructor(
  @param:ApplicationContext private val context: Context,
  private val noteDao: NoteDao,
  private val notebookDao: NotebookDao,
  private val tagDao: TagDao,
  private val attachmentDao: AttachmentDao,
  private val versionDao: NoteVersionDao,
  private val crypto: CryptoService,
) {
  private val json = Json { ignoreUnknownKeys = true }

  val attachmentsDir: File
    get() = File(context.filesDir, "attachments").apply { if (!exists()) mkdirs() }

  fun observeActiveNotes(): Flow<List<NoteWithDetails>> = noteDao.observeActiveNotes()

  fun observeFavoriteNotes(): Flow<List<NoteWithDetails>> = noteDao.observeFavoriteNotes()

  fun observeArchivedNotes(): Flow<List<NoteWithDetails>> = noteDao.observeArchivedNotes()

  fun observeDeletedNotes(): Flow<List<NoteWithDetails>> = noteDao.observeDeletedNotes()

  fun observeNotesByNotebook(notebookId: Long): Flow<List<NoteWithDetails>> =
    noteDao.observeNotesByNotebook(notebookId)

  fun observeNoteById(noteId: Long): Flow<NoteWithDetails?> = noteDao.observeNoteById(noteId)

  fun observeAllNotebooks(): Flow<List<NotebookEntity>> = notebookDao.observeAllNotebooks()

  fun observeAllTags(): Flow<List<TagEntity>> = tagDao.observeAllTags()

  fun observeVersions(noteId: Long): Flow<List<NoteVersionEntity>> =
    versionDao.observeVersionsForNote(noteId)

  suspend fun getNoteById(noteId: Long): NoteWithDetails? = noteDao.getNoteById(noteId)

  suspend fun getRecentNotesForWidget(limit: Int = 5): List<NoteWithDetails> =
    noteDao.getRecentNotesForWidget(limit)

  suspend fun getPendingReminderNotes(now: Long = System.currentTimeMillis()): List<NoteEntity> =
    noteDao.getPendingReminderNotes(now)

  fun searchNotes(filter: SearchFilter): Flow<List<NoteWithDetails>> {
    val cleanQuery = InputSanitizer.sanitizeSearchQuery(filter.query)
    val baseFlow =
      if (cleanQuery.isBlank()) {
        noteDao.observeActiveNotes()
      } else {
        val ftsTokens =
          cleanQuery
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" AND ") { "$it*" }
        noteDao.searchNotesFts(ftsTokens)
      }

    return baseFlow.map { list ->
      list.filter { item ->
        val note = item.note
        val matchesArchive = filter.includeArchived || !note.isArchived
        val matchesNotebook = filter.notebookId == null || note.notebookId == filter.notebookId
        val matchesTag = filter.tagId == null || item.tags.any { it.id == filter.tagId }
        val matchesAttachment =
          filter.attachmentType == null ||
            item.attachments.any { it.type == filter.attachmentType }
        val matchesFromDate = filter.fromDateMillis == null || note.updatedAt >= filter.fromDateMillis
        val matchesToDate = filter.toDateMillis == null || note.updatedAt <= filter.toDateMillis
        matchesArchive &&
          matchesNotebook &&
          matchesTag &&
          matchesAttachment &&
          matchesFromDate &&
          matchesToDate
      }
    }
  }

  suspend fun createNote(
    title: String = "",
    contentMarkdown: String = "",
    checklist: List<ChecklistItem> = emptyList(),
    notebookId: Long? = null,
    tagNames: List<String> = emptyList(),
  ): Long {
    val now = System.currentTimeMillis()
    val cleanTitle = InputSanitizer.sanitizeTitle(title)
    val cleanContent = InputSanitizer.sanitizeContent(contentMarkdown)
    val checklistJson = json.encodeToString(checklist)
    val entity =
      NoteEntity(
        title = cleanTitle,
        contentMarkdown = cleanContent,
        checklistJson = checklistJson,
        notebookId = notebookId,
        createdAt = now,
        updatedAt = now,
      )
    val id = noteDao.insertNote(entity)
    for (rawTag in tagNames) {
      addTagToNote(id, rawTag)
    }
    recordVersionSnapshot(id, cleanTitle, cleanContent, checklistJson, "Created")
    return id
  }

  suspend fun updateNoteContent(
    noteId: Long,
    title: String,
    contentMarkdown: String,
    checklist: List<ChecklistItem>,
    notebookId: Long?,
    colorAccent: String?,
    reminderAt: Long?,
    recordVersion: Boolean = false,
    versionSummary: String = "Auto-saved",
  ) {
    val existing = noteDao.getNoteById(noteId)?.note ?: return
    if (existing.isLocked) {
      // Locked note content updates must go through updateLockedNoteContent
      return
    }
    val cleanTitle = InputSanitizer.sanitizeTitle(title)
    val cleanContent = InputSanitizer.sanitizeContent(contentMarkdown)
    val checklistJson = json.encodeToString(checklist)
    val updated =
      existing.copy(
        title = cleanTitle,
        contentMarkdown = cleanContent,
        checklistJson = checklistJson,
        notebookId = notebookId,
        colorAccent = colorAccent,
        reminderAt = reminderAt,
        updatedAt = System.currentTimeMillis(),
      )
    noteDao.updateNote(updated)

    if (recordVersion) {
      val latest = versionDao.getLatestVersion(noteId)
      if (
        latest == null ||
          latest.titleSnapshot != cleanTitle ||
          latest.contentSnapshot != cleanContent ||
          latest.checklistSnapshot != checklistJson
      ) {
        recordVersionSnapshot(noteId, cleanTitle, cleanContent, checklistJson, versionSummary)
      }
    }
  }

  /**
   * Locks an individual note by encrypting its markdown & checklist payload with PBKDF2 + AES-256-GCM.
   * Plaintext content in the row is replaced by an empty string while locked.
   */
  suspend fun lockNote(noteId: Long, password: String): Boolean {
    if (password.length < 4) return false
    val existing = noteDao.getNoteById(noteId)?.note ?: return false
    if (existing.isLocked) return false

    val payloadJson =
      json.encodeToString(
        LockedNotePayload(
          contentMarkdown = existing.contentMarkdown,
          checklistJson = existing.checklistJson,
        )
      )
    val salt = crypto.generateRandomBytes(KeystoreCryptoManager.SALT_BYTES)
    val encrypted =
      crypto.encryptWithPassword(
        plainBytes = payloadJson.toByteArray(Charsets.UTF_8),
        password = password.toCharArray(),
        salt = salt,
      )
    val hash = crypto.hashPassword(password.toCharArray(), salt)

    noteDao.updateNote(
      existing.copy(
        contentMarkdown = "",
        checklistJson = "[]",
        isLocked = true,
        encryptedContent = encrypted.ciphertextBase64,
        encryptedIv = encrypted.ivBase64,
        lockSalt = Base64.encodeToString(salt, Base64.NO_WRAP),
        lockHash = hash.hashBase64,
        updatedAt = System.currentTimeMillis(),
      )
    )
    return true
  }

  suspend fun decryptLockedNote(noteId: Long, password: String): LockedNotePayload? {
    val note = noteDao.getNoteById(noteId)?.note ?: return null
    if (!note.isLocked) {
      return LockedNotePayload(note.contentMarkdown, note.checklistJson)
    }
    val saltB64 = note.lockSalt ?: return null
    val hashB64 = note.lockHash ?: return null
    val cipherB64 = note.encryptedContent ?: return null
    val ivB64 = note.encryptedIv ?: return null

    if (!crypto.verifyPassword(password.toCharArray(), hashB64, saltB64)) {
      return null
    }
    val salt = Base64.decode(saltB64, Base64.NO_WRAP)
    return runCatching {
      val plainBytes =
        crypto.decryptWithPassword(
          payload = EncryptedPayload(cipherB64, ivB64),
          password = password.toCharArray(),
          salt = salt,
        )
      json.decodeFromString<LockedNotePayload>(String(plainBytes, Charsets.UTF_8))
    }.getOrNull()
  }

  suspend fun updateLockedNoteContent(
    noteId: Long,
    password: String,
    title: String,
    contentMarkdown: String,
    checklist: List<ChecklistItem>,
  ): Boolean {
    val existing = noteDao.getNoteById(noteId)?.note ?: return false
    if (!existing.isLocked) return false
    val saltB64 = existing.lockSalt ?: return false
    val hashB64 = existing.lockHash ?: return false
    if (!crypto.verifyPassword(password.toCharArray(), hashB64, saltB64)) return false

    val cleanTitle = InputSanitizer.sanitizeTitle(title)
    val cleanContent = InputSanitizer.sanitizeContent(contentMarkdown)
    val checklistJson = json.encodeToString(checklist)
    val payloadJson = json.encodeToString(LockedNotePayload(cleanContent, checklistJson))
    val salt = Base64.decode(saltB64, Base64.NO_WRAP)
    val encrypted =
      crypto.encryptWithPassword(
        plainBytes = payloadJson.toByteArray(Charsets.UTF_8),
        password = password.toCharArray(),
        salt = salt,
      )
    noteDao.updateNote(
      existing.copy(
        title = cleanTitle,
        encryptedContent = encrypted.ciphertextBase64,
        encryptedIv = encrypted.ivBase64,
        updatedAt = System.currentTimeMillis(),
      )
    )
    return true
  }

  suspend fun removeNoteLock(noteId: Long, password: String): Boolean {
    val existing = noteDao.getNoteById(noteId)?.note ?: return false
    if (!existing.isLocked) return true
    val decrypted = decryptLockedNote(noteId, password) ?: return false
    noteDao.updateNote(
      existing.copy(
        contentMarkdown = decrypted.contentMarkdown,
        checklistJson = decrypted.checklistJson,
        isLocked = false,
        encryptedContent = null,
        encryptedIv = null,
        lockSalt = null,
        lockHash = null,
        updatedAt = System.currentTimeMillis(),
      )
    )
    return true
  }

  suspend fun restoreVersion(noteId: Long, version: NoteVersionEntity) {
    val existing = noteDao.getNoteById(noteId)?.note ?: return
    if (existing.isLocked) return
    noteDao.updateNote(
      existing.copy(
        title = version.titleSnapshot,
        contentMarkdown = version.contentSnapshot,
        checklistJson = version.checklistSnapshot,
        updatedAt = System.currentTimeMillis(),
      )
    )
    recordVersionSnapshot(
      noteId = noteId,
      title = version.titleSnapshot,
      content = version.contentSnapshot,
      checklistJson = version.checklistSnapshot,
      summary = "Restored version",
    )
  }

  private suspend fun recordVersionSnapshot(
    noteId: Long,
    title: String,
    content: String,
    checklistJson: String,
    summary: String,
  ) {
    versionDao.insertVersion(
      NoteVersionEntity(
        noteId = noteId,
        titleSnapshot = title,
        contentSnapshot = content,
        checklistSnapshot = checklistJson,
        changeSummary = summary,
      )
    )
    versionDao.pruneOldVersions(noteId)
  }

  suspend fun togglePinned(noteId: Long, pinned: Boolean) =
    noteDao.setPinned(noteId, pinned, System.currentTimeMillis())

  suspend fun toggleFavorite(noteId: Long, favorite: Boolean) =
    noteDao.setFavorite(noteId, favorite, System.currentTimeMillis())

  suspend fun setArchived(noteId: Long, archived: Boolean) =
    noteDao.setArchived(noteId, archived, System.currentTimeMillis())

  suspend fun moveToTrash(noteId: Long) =
    noteDao.setDeleted(noteId, true, System.currentTimeMillis())

  suspend fun restoreFromTrash(noteId: Long) =
    noteDao.setDeleted(noteId, false, System.currentTimeMillis())

  suspend fun permanentlyDeleteNote(noteId: Long) {
    val noteDetails = noteDao.getNoteById(noteId)
    noteDetails?.attachments?.forEach { attachment ->
      runCatching { File(attachment.filePath).delete() }
    }
    noteDao.hardDeleteNote(noteId)
  }

  suspend fun updateNoteOrders(orderedIds: List<Long>) {
    orderedIds.forEachIndexed { index, id ->
      noteDao.updateSortOrder(id, index)
    }
  }

  suspend fun createNotebook(
    name: String,
    parentId: Long? = null,
    colorHex: String = "#1B263B",
  ): Long {
    val cleanName = InputSanitizer.sanitizeNotebookName(name)
    require(cleanName.isNotBlank()) { "Notebook name cannot be empty" }
    return notebookDao.insertNotebook(
      NotebookEntity(
        name = cleanName,
        parentId = parentId,
        colorHex = colorHex,
      )
    )
  }

  suspend fun renameNotebook(notebook: NotebookEntity, newName: String) {
    val cleanName = InputSanitizer.sanitizeNotebookName(newName)
    if (cleanName.isNotBlank()) {
      notebookDao.updateNotebook(
        notebook.copy(name = cleanName, updatedAt = System.currentTimeMillis())
      )
    }
  }

  suspend fun deleteNotebook(notebook: NotebookEntity) {
    notebookDao.deleteNotebook(notebook)
  }

  suspend fun addTagToNote(noteId: Long, rawTagName: String) {
    val cleanTag = InputSanitizer.sanitizeTag(rawTagName)
    if (cleanTag.isBlank()) return
    val existing = tagDao.getTagByName(cleanTag)
    val tagId =
      existing?.id ?: tagDao.insertTag(TagEntity(name = cleanTag))
    if (tagId > 0) {
      tagDao.addTagToNote(NoteTagCrossRef(noteId = noteId, tagId = tagId))
    }
  }

  suspend fun removeTagFromNote(noteId: Long, tagId: Long) {
    tagDao.removeTagFromNote(noteId, tagId)
  }

  suspend fun importAttachmentFromUri(
    noteId: Long,
    uri: Uri,
    type: AttachmentType,
    durationMs: Long = 0L,
  ): AttachmentEntity? =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      val rawName = queryDisplayName(uri) ?: "file_${System.currentTimeMillis()}"
      val safeName = InputSanitizer.sanitizeFileName(rawName)
      val uniqueName = "${UUID.randomUUID().toString().take(8)}_$safeName"
      val destFile = InputSanitizer.resolveConfinedFile(attachmentsDir, uniqueName)

      resolver.openInputStream(uri)?.use { input ->
        destFile.outputStream().use { output -> input.copyTo(output) }
      } ?: return@withContext null

      val mimeType = resolver.getType(uri) ?: guessMimeType(type)
      val entity =
        AttachmentEntity(
          noteId = noteId,
          type = type,
          displayName = safeName,
          mimeType = mimeType,
          filePath = destFile.absolutePath,
          sizeBytes = destFile.length(),
          durationMs = durationMs,
        )
      val id = attachmentDao.insertAttachment(entity)
      entity.copy(id = id)
    }

  suspend fun registerPrivateAttachmentFile(
    noteId: Long,
    file: File,
    type: AttachmentType,
    displayName: String,
    mimeType: String,
    durationMs: Long = 0L,
  ): AttachmentEntity {
    val entity =
      AttachmentEntity(
        noteId = noteId,
        type = type,
        displayName = InputSanitizer.sanitizeFileName(displayName),
        mimeType = mimeType,
        filePath = file.absolutePath,
        sizeBytes = file.length(),
        durationMs = durationMs,
      )
    val id = attachmentDao.insertAttachment(entity)
    return entity.copy(id = id)
  }

  suspend fun deleteAttachment(attachmentId: Long) {
    val item = attachmentDao.getAttachmentById(attachmentId) ?: return
    runCatching { File(item.filePath).delete() }
    attachmentDao.deleteAttachmentById(attachmentId)
  }

  fun parseChecklist(checklistJson: String): List<ChecklistItem> {
    if (checklistJson.isBlank() || checklistJson == "[]") return emptyList()
    return runCatching { json.decodeFromString<List<ChecklistItem>>(checklistJson) }
      .getOrDefault(emptyList())
  }

  private fun queryDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
      ?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) return cursor.getString(idx)
        }
      }
    return uri.lastPathSegment
  }

  private fun guessMimeType(type: AttachmentType): String =
    when (type) {
      AttachmentType.IMAGE -> "image/*"
      AttachmentType.AUDIO -> "audio/mp4"
      AttachmentType.FILE -> "application/octet-stream"
    }
}

@kotlinx.serialization.Serializable
data class LockedNotePayload(
  val contentMarkdown: String,
  val checklistJson: String,
)
