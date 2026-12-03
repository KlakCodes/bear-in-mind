package com.example.bearinmind

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.bearinmind.alarms.Notifications
import com.example.bearinmind.alarms.ReminderScheduler
import com.example.bearinmind.data.BearInMindRepository
import com.example.bearinmind.data.SettingsRepository
import com.example.bearinmind.sync.SyncWorker

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Hand-rolled dependency container, same idea as Folio's. */
object Graph {
    lateinit var repository: BearInMindRepository
        private set
    lateinit var scheduler: ReminderScheduler
        private set
    lateinit var settingsRepository: SettingsRepository
        private set

    fun init(context: Context) {
        repository = BearInMindRepository(context)
        scheduler = ReminderScheduler(context)
        settingsRepository = SettingsRepository(context.applicationContext.settingsDataStore)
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
