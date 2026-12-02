package com.dompetku.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.dompetku.app.MainActivity
import com.dompetku.app.R
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE_REMINDER = "com.dompetku.app.ACTION_FIRE_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_LABEL = "extra_reminder_label"
        const val CHANNEL_ID = "dompetku_alerts"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_FIRE_REMINDER) return
        val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
        val fallbackLabel = intent.getStringExtra(EXTRA_REMINDER_LABEL)
            ?: context.getString(R.string.reminder_default_body)

        val store = ReminderStore(context)
        val item = if (reminderId > 0) store.findById(reminderId) else null
        val bodyText = item?.label?.ifBlank { fallbackLabel } ?: fallbackLabel

        postNotification(context, if (reminderId > 0) reminderId else 2001, bodyText)

        // Handle repeat vs one-shot cleanup
        if (item != null) {
            val now = System.currentTimeMillis()
            val nextTrigger = ReminderScheduleCalculator.computeNextOccurrenceAfter(
                item = item,
                nowEpochMs = now + 1_000L,
                zoneId = ZoneId.systemDefault()
            )
            if (nextTrigger != null) {
                ReminderScheduler(context).schedule(item.copy(triggerAtEpochMs = nextTrigger))
            } else {
                store.remove(item.id)
            }
        }
    }

    private fun postNotification(context: Context, notifId: Int, bodyText: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }

        // Deep-link directly to Add-Transaction form in MainActivity
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ADD_TX, true)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_dompetku)
            .setContentTitle(context.getString(R.string.reminder_notif_title))
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(0, context.getString(R.string.reminder_action_quick_add), contentPi)
            .build()

        nm.notify(notifId, notif)
    }
}
