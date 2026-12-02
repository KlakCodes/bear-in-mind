package com.example.bearinmind.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.example.bearinmind.data.Reminder

/**
 * Keeps this phone's alarms in line with the reminders in Firestore.
 *
 * Every phone sets its own alarms, so the reminder fires even with no signal at 9am.
 * [sync] is idempotent: call it with the full list whenever anything might have changed.
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)

    @Synchronized
    fun sync(reminders: List<Reminder>, myUid: String) {
        val now = System.currentTimeMillis()
        val fired = prefs.getStringSet(KEY_FIRED, emptySet()).orEmpty()

        // Future reminders, plus ones that came due in the last hour while this phone hadn't
        // heard about them yet (e.g. it was offline) - those fire straight away.
        val wanted = reminders.filter { r ->
            !r.done && !r.deleted &&
                (r.dueAt > now || (r.dueAt > now - LATE_WINDOW_MS && firedKey(r.id, r.dueAt) !in fired))
        }
        val wantedIds = wanted.map { it.id }.toSet()

        val previous = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty()
        (previous - wantedIds).forEach { cancelAlarm(it) }
        wanted.forEach { schedule(it, myUid, maxOf(it.dueAt, now)) }

        // If someone ticked a reminder off or deleted it, clear it from this phone's notifications.
        val notifications = NotificationManagerCompat.from(context)
        reminders.filter { it.done || it.deleted }.forEach { notifications.cancel(Notifications.idFor(it.id)) }

        // Only remember "fired" markers for reminders that still exist, so the set stays small.
        val liveKeys = reminders.map { firedKey(it.id, it.dueAt) }.toSet()
        prefs.edit()
            .putStringSet(KEY_SCHEDULED, wantedIds)
            .putStringSet(KEY_FIRED, fired.intersect(liveKeys))
            .apply()
    }

    @Synchronized
    fun markFired(id: String, dueAt: Long) {
        val fired = prefs.getStringSet(KEY_FIRED, emptySet()).orEmpty() + firedKey(id, dueAt)
        val scheduled = prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty() - id
        prefs.edit().putStringSet(KEY_FIRED, fired).putStringSet(KEY_SCHEDULED, scheduled).apply()
    }

    @Synchronized
    fun cancelAll() {
        prefs.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty().forEach { cancelAlarm(it) }
        prefs.edit().clear().apply()
        NotificationManagerCompat.from(context).cancelAll()
    }

    private fun schedule(reminder: Reminder, myUid: String, at: Long) {
        val from = reminder.createdByName.takeIf { reminder.createdBy != myUid && it.isNotBlank() }
        val intent = alarmIntent(reminder.id)
            .putExtra(EXTRA_TITLE, reminder.title)
            .putExtra(EXTRA_DUE, reminder.dueAt)
            .putExtra(EXTRA_FROM, from)
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            // Exact alarms turned off in system settings: still fires, maybe a few minutes late.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun cancelAlarm(id: String) {
        val pending = PendingIntent.getBroadcast(
            context, 0, alarmIntent(id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    /** The data URI makes each reminder's PendingIntent distinct. */
    private fun alarmIntent(id: String) = Intent(context, ReminderAlarmReceiver::class.java)
        .setData(Uri.parse("bearinmind://reminder/$id"))

    private fun firedKey(id: String, dueAt: Long) = "$id@$dueAt"

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_DUE = "due"
        const val EXTRA_FROM = "from"
        private const val KEY_SCHEDULED = "scheduled"
        private const val KEY_FIRED = "fired"
        private const val LATE_WINDOW_MS = 60 * 60 * 1000L
    }
}
