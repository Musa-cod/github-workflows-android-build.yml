package com.example.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.example.data.local.AppDatabase
import com.example.data.local.AttachmentDao
import com.example.data.local.NoteDao
import com.example.data.local.NoteVersionDao
import com.example.data.local.NotebookDao
import com.example.data.local.TagDao
import com.example.security.CryptoService
import com.example.security.DatabasePassphraseManager
import com.example.security.KeystoreCryptoManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CryptoModule {
  @Binds
  @Singleton
  abstract fun bindCryptoService(impl: KeystoreCryptoManager): CryptoService
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

  @Provides
  @Singleton
  fun provideAppDatabase(
    @ApplicationContext context: Context,
    passphraseManager: DatabasePassphraseManager,
  ): AppDatabase {
    System.loadLibrary("sqlcipher")
    val passphrase = passphraseManager.getOrCreateDatabasePassphrase()
    val factory = SupportOpenHelperFactory(passphrase)
    return Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DB_NAME)
      .openHelperFactory(factory)
      .fallbackToDestructiveMigration(dropAllTables = false)
      .build()
  }

  @Provides fun provideNoteDao(db: AppDatabase): NoteDao = db.noteDao()
  @Provides fun provideNotebookDao(db: AppDatabase): NotebookDao = db.notebookDao()
  @Provides fun provideTagDao(db: AppDatabase): TagDao = db.tagDao()
  @Provides fun provideAttachmentDao(db: AppDatabase): AttachmentDao = db.attachmentDao()
  @Provides fun provideNoteVersionDao(db: AppDatabase): NoteVersionDao = db.noteVersionDao()

  @Provides
  @Singleton
  fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
    WorkManager.getInstance(context)

  @Provides
  @Singleton
  fun provideOkHttpClient(): OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(25, TimeUnit.SECONDS)
      .build()
}
