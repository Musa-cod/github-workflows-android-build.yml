package com.example.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.InkVaultApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.NoteDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

  @EntryPoint
  @InstallIn(SingletonComponent::class)
  interface ReminderBootEntryPoint {
    fun noteDao(): NoteDao
    fun reminderScheduler(): ReminderScheduler
  }

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      Intent.ACTION_BOOT_COMPLETED -> {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
          try {
            val entryPoint =
              EntryPointAccessors.fromApplication(appContext, ReminderBootEntryPoint::class.java)
            val now = System.currentTimeMillis()
            val pendingNotes = entryPoint.noteDao().getPendingReminderNotes(now)
            val scheduler = entryPoint.reminderScheduler()
            for (note in pendingNotes) {
              val triggerAt = note.reminderAt ?: continue
              if (triggerAt > now) {
                scheduler.scheduleReminder(note.id, note.title, triggerAt)
              }
            }
          } catch (_: Exception) {
            // Avoid crashing on boot if database is locked or unavailable
          } finally {
            pendingResult.finish()
          }
        }
      }
      ACTION_TRIGGER_REMINDER -> {
        val noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1L)
        val title = intent.getStringExtra(EXTRA_NOTE_TITLE)?.ifBlank {
          context.getString(R.string.untitled_note)
        } ?: context.getString(R.string.untitled_note)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
              PackageManager.PERMISSION_GRANTED
          if (!granted) return
        }

        val openIntent =
          Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
          }
        val openPendingIntent =
          PendingIntent.getActivity(
            context,
            noteId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )

        val notification =
          NotificationCompat.Builder(context, InkVaultApp.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.reminder_notification_body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(noteId.toInt(), notification)
      }
    }
  }

  companion object {
    const val ACTION_TRIGGER_REMINDER = "com.example.action.TRIGGER_REMINDER"
    const val EXTRA_NOTE_ID = "extra_note_id"
    const val EXTRA_NOTE_TITLE = "extra_note_title"
  }
}
