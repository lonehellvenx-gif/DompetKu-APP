package com.dompetku.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.ZoneId

/**
 * Doze-safe AlarmManager scheduler for DompetKu reminders (Work Item [7]).
 * - Uses setExactAndAllowWhileIdle when permitted (API 31+ checked via canScheduleExactAlarms()).
 * - Falls back gracefully to setAndAllowWhileIdle when exact-alarm permission is not granted,
 *   avoiding SecurityException crashes on Android 12-15.
 */
class ReminderScheduler(private val context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val store = ReminderStore(appContext)

    fun canUseExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                alarmManager.canScheduleExactAlarms()
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    fun schedule(item: ReminderItem): Boolean {
        if (!item.enabled) return false
        store.upsert(item)
        return scheduleAlarmInternal(item)
    }

    fun cancel(reminderId: Int) {
        val pi = buildPendingIntent(reminderId, ReminderItem(reminderId, ReminderMode.AT_TIME, ReminderRepeat.ONCE, 0L, ""))
        alarmManager.cancel(pi)
        pi.cancel()
        store.remove(reminderId)
    }

    fun rescheduleAll(nowEpochMs: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()) {
        val existing = store.getAll()
        val retained = mutableListOf<ReminderItem>()
        for (item in existing) {
            val nextTrigger = ReminderScheduleCalculator.computeNextOccurrenceAfter(item, nowEpochMs, zoneId)
            if (nextTrigger != null) {
                val updated = item.copy(triggerAtEpochMs = nextTrigger)
                retained.add(updated)
                scheduleAlarmInternal(updated)
            }
        }
        store.saveAll(retained)
    }

    private fun scheduleAlarmInternal(item: ReminderItem): Boolean {
        val pi = buildPendingIntent(item.id, item)
        return try {
            if (canUseExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtEpochMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtEpochMs, pi)
            }
            true
        } catch (_: SecurityException) {
            // Fallback to inexact Doze-safe alarm if OEM revokes exact alarm mid-call
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtEpochMs, pi)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun buildPendingIntent(id: Int, item: ReminderItem): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIRE_REMINDER
            putExtra(ReminderReceiver.EXTRA_REMINDER_ID, id)
            putExtra(ReminderReceiver.EXTRA_REMINDER_LABEL, item.label)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(appContext, id, intent, flags)
    }
}
