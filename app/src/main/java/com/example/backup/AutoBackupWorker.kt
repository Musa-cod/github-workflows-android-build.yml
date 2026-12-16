package com.example.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.preferences.BackupFrequency
import com.example.data.preferences.PreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
  @Assisted appContext: Context,
  @Assisted workerParams: WorkerParameters,
  private val backupManager: BackupManager,
  private val preferencesRepository: PreferencesRepository,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val prefs = preferencesRepository.preferencesFlow.first()
    if (prefs.backupFrequency == BackupFrequency.OFF) return Result.success()

    val password = preferencesRepository.getAutoBackupPassword()
    if (password.isNullOrBlank()) return Result.success()

    val localResult = backupManager.createEncryptedBackupToFile(password, prefs.maxKeptBackups)
    return if (localResult.isSuccess) {
      preferencesRepository.recordBackupTimestamp(System.currentTimeMillis())
      Result.success()
    } else {
      Result.retry()
    }
  }
}

@Singleton
class BackupScheduler @Inject constructor(
  private val workManager: WorkManager,
) {
  fun schedule(frequency: BackupFrequency) {
    if (frequency == BackupFrequency.OFF) {
      workManager.cancelUniqueWork(UNIQUE_BACKUP_WORK)
      return
    }
    val intervalDays = frequency.intervalDays.coerceAtLeast(1L)
    val request =
      PeriodicWorkRequestBuilder<AutoBackupWorker>(intervalDays, TimeUnit.DAYS)
        .build()
    workManager.enqueueUniquePeriodicWork(
      UNIQUE_BACKUP_WORK,
      ExistingPeriodicWorkPolicy.UPDATE,
      request,
    )
  }

  companion object {
    private const val UNIQUE_BACKUP_WORK = "inkvault_auto_backup_work"
  }
}
