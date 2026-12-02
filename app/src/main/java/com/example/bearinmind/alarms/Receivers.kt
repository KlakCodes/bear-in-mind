package com.example.bearinmind.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.bearinmind.Graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Fired by AlarmManager at the reminder's due time. */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment ?: return
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: return
        val due = intent.getLongExtra(ReminderScheduler.EXTRA_DUE, 0L)
        val from = intent.getStringExtra(ReminderScheduler.EXTRA_FROM)
        Graph.scheduler.markFired(id, due)
        Notifications.showReminder(context, id, title, from)
    }
}

/** The "Done" button on a reminder notification. Ticks it off for everyone it's shared with. */
class MarkDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment ?: return
        NotificationManagerCompat.from(context).cancel(Notifications.idFor(id))
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Broadcast receivers get ~10 seconds. If we're offline the write is still queued
                // and Firestore sends it next time the app runs.
                withTimeoutOrNull(9_000) { Graph.repository.setDone(id, true).join() }
            } finally {
                pending.finish()
            }
        }
    }
}
