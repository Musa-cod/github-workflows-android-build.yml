package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
  @param:ApplicationContext private val context: Context,
) {
  private val alarmManager: AlarmManager?
    get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

  fun scheduleReminder(noteId: Long, title: String, triggerAtMillis: Long) {
    if (triggerAtMillis <= System.currentTimeMillis()) return
    val intent =
      Intent(context, ReminderReceiver::class.java).apply {
        action = ReminderReceiver.ACTION_TRIGGER_REMINDER
        putExtra(ReminderReceiver.EXTRA_NOTE_ID, noteId)
        putExtra(ReminderReceiver.EXTRA_NOTE_TITLE, title)
      }
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        noteId.toInt(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val manager = alarmManager ?: return
    val canExact =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        manager.canScheduleExactAlarms()
      } else {
        true
      }

    if (canExact) {
      manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    } else {
      manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
  }

  fun cancelReminder(noteId: Long) {
    val intent =
      Intent(context, ReminderReceiver::class.java).apply {
        action = ReminderReceiver.ACTION_TRIGGER_REMINDER
      }
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        noteId.toInt(),
        intent,
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
      )
    if (pendingIntent != null) {
      alarmManager?.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }
}
