package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
  @Transaction
  @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC")
  fun observeActiveNotes(): Flow<List<NoteWithDetails>>

  @Transaction
  @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 AND isFavorite = 1 ORDER BY isPinned DESC, updatedAt DESC")
  fun observeFavoriteNotes(): Flow<List<NoteWithDetails>>

  @Transaction
  @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 1 ORDER BY updatedAt DESC")
  fun observeArchivedNotes(): Flow<List<NoteWithDetails>>

  @Transaction
  @Query("SELECT * FROM notes WHERE isDeleted = 1 ORDER BY updatedAt DESC")
  fun observeDeletedNotes(): Flow<List<NoteWithDetails>>

  @Transaction
  @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 AND notebookId = :notebookId ORDER BY isPinned DESC, sortOrder ASC, updatedAt DESC")
  fun observeNotesByNotebook(notebookId: Long): Flow<List<NoteWithDetails>>

  @Transaction
  @Query("SELECT * FROM notes WHERE id = :noteId")
  fun observeNoteById(noteId: Long): Flow<NoteWithDetails?>

  @Transaction
  @Query("SELECT * FROM notes WHERE id = :noteId")
  suspend fun getNoteById(noteId: Long): NoteWithDetails?

  @Query("SELECT * FROM notes WHERE reminderAt IS NOT NULL AND reminderAt > :now AND isDeleted = 0")
  suspend fun getPendingReminderNotes(now: Long): List<NoteEntity>

  @Transaction
  @Query("SELECT * FROM notes WHERE isDeleted = 0 AND isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
  suspend fun getRecentNotesForWidget(limit: Int): List<NoteWithDetails>

  @Transaction
  @Query(
    """
    SELECT notes.* FROM notes
    JOIN notes_fts ON notes.id = notes_fts.rowid
    WHERE notes_fts MATCH :ftsQuery AND notes.isDeleted = 0
    ORDER BY notes.isPinned DESC, notes.updatedAt DESC
    """
  )
  fun searchNotesFts(ftsQuery: String): Flow<List<NoteWithDetails>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNote(note: NoteEntity): Long

  @Update
  suspend fun updateNote(note: NoteEntity)

  @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :noteId")
  suspend fun setPinned(noteId: Long, pinned: Boolean, updatedAt: Long)

  @Query("UPDATE notes SET isFavorite = :favorite, updatedAt = :updatedAt WHERE id = :noteId")
  suspend fun setFavorite(noteId: Long, favorite: Boolean, updatedAt: Long)

  @Query("UPDATE notes SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :noteId")
  suspend fun setArchived(noteId: Long, archived: Boolean, updatedAt: Long)

  @Query("UPDATE notes SET isDeleted = :deleted, updatedAt = :updatedAt WHERE id = :noteId")
  suspend fun setDeleted(noteId: Long, deleted: Boolean, updatedAt: Long)

  @Query("UPDATE notes SET sortOrder = :sortOrder WHERE id = :noteId")
  suspend fun updateSortOrder(noteId: Long, sortOrder: Int)

  @Query("DELETE FROM notes WHERE id = :noteId")
  suspend fun hardDeleteNote(noteId: Long)
}

@Dao
interface NotebookDao {
  @Query("SELECT * FROM notebooks ORDER BY sortOrder ASC, name ASC")
  fun observeAllNotebooks(): Flow<List<NotebookEntity>>

  @Query("SELECT * FROM notebooks WHERE id = :id")
  suspend fun getById(id: Long): NotebookEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNotebook(notebook: NotebookEntity): Long

  @Update
  suspend fun updateNotebook(notebook: NotebookEntity)

  @Delete
  suspend fun deleteNotebook(notebook: NotebookEntity)
}

@Dao
interface TagDao {
  @Query("SELECT * FROM tags ORDER BY name ASC")
  fun observeAllTags(): Flow<List<TagEntity>>

  @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
  suspend fun getTagByName(name: String): TagEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertTag(tag: TagEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun addTagToNote(crossRef: NoteTagCrossRef)

  @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId AND tagId = :tagId")
  suspend fun removeTagFromNote(noteId: Long, tagId: Long)

  @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId")
  suspend fun clearTagsForNote(noteId: Long)

  @Delete
  suspend fun deleteTag(tag: TagEntity)
}

@Dao
interface AttachmentDao {
  @Query("SELECT * FROM attachments WHERE noteId = :noteId ORDER BY createdAt DESC")
  fun observeAttachmentsForNote(noteId: Long): Flow<List<AttachmentEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAttachment(attachment: AttachmentEntity): Long

  @Query("DELETE FROM attachments WHERE id = :attachmentId")
  suspend fun deleteAttachmentById(attachmentId: Long)

  @Query("SELECT * FROM attachments WHERE id = :attachmentId")
  suspend fun getAttachmentById(attachmentId: Long): AttachmentEntity?
}

@Dao
interface NoteVersionDao {
  @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC")
  fun observeVersionsForNote(noteId: Long): Flow<List<NoteVersionEntity>>

  @Insert
  suspend fun insertVersion(version: NoteVersionEntity): Long

  @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC LIMIT 1")
  suspend fun getLatestVersion(noteId: Long): NoteVersionEntity?

  @Query("DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN (SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY createdAt DESC LIMIT 30)")
  suspend fun pruneOldVersions(noteId: Long)
}
