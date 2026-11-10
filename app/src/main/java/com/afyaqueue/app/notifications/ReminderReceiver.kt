package com.afyaqueue.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.afyaqueue.app.AfyaQueueApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant

/** Fires a scheduled appointment reminder. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        PhoneAlerts.createChannels(context)
        PhoneAlerts.show(
            context, PhoneAlerts.CHANNEL_REMINDERS, id,
            intent.getStringExtra(EXTRA_TITLE).orEmpty(), intent.getStringExtra(EXTRA_BODY).orEmpty(),
        )
        // Forget it, so the next sync doesn't think it's still pending.
        val prefs = (context.applicationContext as AfyaQueueApp).container.prefs
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                prefs.setScheduledReminders(prefs.scheduledReminders() - id)
            } finally {
                done.finish()
            }
        }
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
    }
}

/** Alarms don't survive a restart: re-arm reminders that are still in the future. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs = (context.applicationContext as AfyaQueueApp).container.prefs
        val done = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val now = Instant.now()
                val kept = prefs.scheduledReminders().filter { (id, value) ->
                    val r = PhoneAlerts.decode(id, value) ?: return@filter false
                    if (!r.at.isAfter(now)) return@filter false
                    PhoneAlerts.schedule(context, r)
                    true
                }
                prefs.setScheduledReminders(kept)
            } finally {
                done.finish()
            }
        }
    }
}
