package com.example.bearinmind

import android.app.Application
import android.content.Context
import com.example.bearinmind.alarms.Notifications
import com.example.bearinmind.alarms.ReminderScheduler
import com.example.bearinmind.data.BearInMindRepository
import com.example.bearinmind.sync.SyncWorker

/** Hand-rolled dependency container, same idea as Folio's. */
object Graph {
    lateinit var repository: BearInMindRepository
        private set
    lateinit var scheduler: ReminderScheduler
        private set

    fun init(context: Context) {
        repository = BearInMindRepository(context)
        scheduler = ReminderScheduler(context)
    }
}

class BearInMindApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifications.createChannel(this)
        SyncWorker.schedulePeriodic(this)
    }
}
