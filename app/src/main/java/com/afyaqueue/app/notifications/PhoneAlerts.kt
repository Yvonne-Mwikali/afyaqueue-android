package com.afyaqueue.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.afyaqueue.app.MainActivity
import com.afyaqueue.app.R
import com.afyaqueue.app.domain.usecase.PlannedReminder
import java.time.Instant

/**
 * Device notifications (no remote push: that needs FCM credentials and
 * trusted server code). Two kinds, like the reference app:
 * - reminders 24 h and 1 h before booked appointments, scheduled with
 *   AlarmManager and re-armed after reboot;
 * - queue alerts for queue notifications that arrive while the app runs.
 * Tapping either opens the in-app notification center.
 */
object PhoneAlerts {
    const val CHANNEL_REMINDERS = "appointment-reminders"
    const val CHANNEL_QUEUE = "queue-alerts"
    const val EXTRA_OPEN = "afyaqueue.open"
    const val OPEN_NOTIFICATIONS = "notifications"
    private const val SEP = '\u001F'

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Appointment reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "24 hours and 1 hour before a booked appointment" }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_QUEUE, "Queue alerts", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "When you're called, held or back in the queue" }
        )
    }

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun openCenter(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_OPEN, OPEN_NOTIFICATIONS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Shows a notification now; false when the phone doesn't allow it. */
    fun show(context: Context, channel: String, id: String, title: String, body: String): Boolean {
        if (!canPost(context)) return false
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_afyaqueue)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(if (channel == CHANNEL_QUEUE) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openCenter(context, id.hashCode()))
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, 0, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    // ---- reminders ----------------------------------------------------------

    fun encode(r: PlannedReminder): String =
        listOf(r.at.toEpochMilli().toString(), r.title, r.body, r.appointmentId).joinToString(SEP.toString())

    fun decode(id: String, value: String): PlannedReminder? {
        val parts = value.split(SEP)
        if (parts.size != 4) return null
        val at = parts[0].toLongOrNull() ?: return null
        return PlannedReminder(id, Instant.ofEpochMilli(at), parts[1], parts[2], parts[3])
    }

    private fun alarmIntent(context: Context, r: PlannedReminder?, id: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction("afyaqueue.REMINDER.$id")
        if (r != null) {
            intent.putExtra(ReminderReceiver.EXTRA_ID, r.id).putExtra(ReminderReceiver.EXTRA_TITLE, r.title)
                .putExtra(ReminderReceiver.EXTRA_BODY, r.body)
        }
        return PendingIntent.getBroadcast(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /**
     * Arms one reminder. Exact when the phone allows exact alarms, otherwise
     * a while-idle alarm (may arrive a few minutes late in Doze).
     */
    fun schedule(context: Context, r: PlannedReminder) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmIntent(context, r, r.id)
        val at = r.at.toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun cancel(context: Context, id: String) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.cancel(alarmIntent(context, null, id))
    }
}
