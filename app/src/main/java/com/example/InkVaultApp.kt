package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class InkVaultApp : Application(), Configuration.Provider {

  @Inject lateinit var workerFactory: HiltWorkerFactory

  override val workManagerConfiguration: Configuration
    get() =
      Configuration.Builder()
        .setWorkerFactory(workerFactory)
        .build()

  override fun onCreate() {
    super.onCreate()
    createReminderNotificationChannel()
  }

  private fun createReminderNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          REMINDER_CHANNEL_ID,
          getString(R.string.notification_channel_reminders),
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = getString(R.string.notification_channel_reminders_desc)
        }
      val manager = getSystemService(NotificationManager::class.java)
      manager?.createNotificationChannel(channel)
    }
  }

  companion object {
    const val REMINDER_CHANNEL_ID = "inkvault_note_reminders"
  }
}
