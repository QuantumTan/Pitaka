package com.pitaka.app

import android.app.Application
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.reminders.BillReminderScheduler
import com.pitaka.app.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PitakaApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            StarterDataSeeder.seedIfNeeded(container.database)
        }
        runCatching {
            BillReminderScheduler.scheduleDaily(this)
        }
    }
}
