package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class AppConverters {
  @TypeConverter
  fun fromAttachmentType(value: AttachmentType): String = value.name

  @TypeConverter
  fun toAttachmentType(value: String): AttachmentType =
    runCatching { AttachmentType.valueOf(value) }.getOrDefault(AttachmentType.FILE)
}

@Database(
  entities = [
    NotebookEntity::class,
    NoteEntity::class,
    NoteFtsEntity::class,
    TagEntity::class,
    NoteTagCrossRef::class,
    AttachmentEntity::class,
    NoteVersionEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(AppConverters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun noteDao(): NoteDao
  abstract fun notebookDao(): NotebookDao
  abstract fun tagDao(): TagDao
  abstract fun attachmentDao(): AttachmentDao
  abstract fun noteVersionDao(): NoteVersionDao

  companion object {
    const val DB_NAME = "inkvault_encrypted.db"
  }
}
