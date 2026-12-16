package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.Serializable

@Serializable
data class ChecklistItem(
  val id: String,
  val text: String,
  val isChecked: Boolean = false,
)

enum class AttachmentType {
  IMAGE,
  AUDIO,
  FILE,
}

@Entity(
  tableName = "notebooks",
  indices = [Index("parentId")],
)
data class NotebookEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val parentId: Long? = null,
  val colorHex: String = "#1B263B",
  val iconName: String = "folder",
  val sortOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "notes",
  foreignKeys = [
    ForeignKey(
      entity = NotebookEntity::class,
      parentColumns = ["id"],
      childColumns = ["notebookId"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [Index("notebookId"), Index("updatedAt"), Index("isPinned"), Index("isArchived")],
)
data class NoteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val contentMarkdown: String,
  val checklistJson: String = "[]",
  val notebookId: Long? = null,
  val isPinned: Boolean = false,
  val isFavorite: Boolean = false,
  val isArchived: Boolean = false,
  val isDeleted: Boolean = false,
  val isLocked: Boolean = false,
  val encryptedContent: String? = null,
  val encryptedIv: String? = null,
  val lockSalt: String? = null,
  val lockHash: String? = null,
  val sortOrder: Int = 0,
  val reminderAt: Long? = null,
  val colorAccent: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Fts4(contentEntity = NoteEntity::class)
@Entity(tableName = "notes_fts")
data class NoteFtsEntity(
  @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
  val title: String,
  val contentMarkdown: String,
)

@Entity(
  tableName = "tags",
  indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val colorHex: String = "#2A9D8F",
)

@Entity(
  tableName = "note_tag_cross_ref",
  primaryKeys = ["noteId", "tagId"],
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["noteId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TagEntity::class,
      parentColumns = ["id"],
      childColumns = ["tagId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index("tagId")],
)
data class NoteTagCrossRef(
  val noteId: Long,
  val tagId: Long,
)

@Entity(
  tableName = "attachments",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["noteId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("noteId"), Index("type")],
)
data class AttachmentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val noteId: Long,
  val type: AttachmentType,
  val displayName: String,
  val mimeType: String,
  val filePath: String,
  val sizeBytes: Long = 0L,
  val durationMs: Long = 0L,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "note_versions",
  foreignKeys = [
    ForeignKey(
      entity = NoteEntity::class,
      parentColumns = ["id"],
      childColumns = ["noteId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("noteId"), Index("createdAt")],
)
data class NoteVersionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val noteId: Long,
  val titleSnapshot: String,
  val contentSnapshot: String,
  val checklistSnapshot: String = "[]",
  val changeSummary: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

data class NoteWithDetails(
  @Embedded val note: NoteEntity,
  @Relation(
    parentColumn = "notebookId",
    entityColumn = "id",
  )
  val notebook: NotebookEntity?,
  @Relation(
    parentColumn = "id",
    entityColumn = "id",
    associateBy = Junction(
      value = NoteTagCrossRef::class,
      parentColumn = "noteId",
      entityColumn = "tagId",
    ),
  )
  val tags: List<TagEntity>,
  @Relation(
    parentColumn = "id",
    entityColumn = "noteId",
  )
  val attachments: List<AttachmentEntity>,
)
