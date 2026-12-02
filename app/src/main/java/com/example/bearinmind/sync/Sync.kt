package com.example.bearinmind.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.bearinmind.Graph
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Fetches reminders and updates this phone's alarms. Runs every 15 minutes as a safety net. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = Graph.repository.uid
        if (uid == null) {
            Graph.scheduler.cancelAll()
            return Result.success()
        }
        return try {
            Graph.scheduler.sync(Graph.repository.fetchReminders(), uid)
            Result.success()
        } catch (e: Exception) {
            Log.w("SyncWorker", "sync failed", e)
            Result.retry()
        }
    }

    companion object {
        fun schedulePeriodic(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "periodic-sync",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).build(),
            )
        }

        fun syncNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "sync-now",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().build(),
            )
        }
    }
}

/**
 * Receives the silent "sync" push the Cloudflare Worker sends when a friend adds, edits,
 * completes or deletes a shared reminder.
 */
class BearInMindMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Graph.repository.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] != "sync") return
        val uid = Graph.repository.uid ?: return
        // onMessageReceived runs on a background thread and may take a few seconds.
        val reminders = runBlocking { withTimeoutOrNull(15_000) { Graph.repository.fetchReminders() } }
        if (reminders != null) {
            Graph.scheduler.sync(reminders, uid)
        } else {
            SyncWorker.syncNow(this)
        }
    }
}

/** Android clears all alarms on reboot (and on app update), so set them up again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SyncWorker.syncNow(context)
    }
}
