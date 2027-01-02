package com.pitaka.app

import android.app.Application
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.reminders.PitakaReminderScheduler
import com.pitaka.app.di.AppContainer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class PitakaApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initializedDeferred = CompletableDeferred<Unit>()

    val container: AppContainer by lazy { AppContainer(this) }

    open suspend fun awaitInitialized() {
        initializedDeferred.await()
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            try {
                StarterDataSeeder.seedIfNeeded(container.database, container.preferences)
                runCatching {
                    container.routineRepository.materializeDueOccurrences()
                }
                runCatching {
                    container.cloudSyncManager.start()
                }
                runCatching {
                    container.challengeSyncManager.start()
                }
            } finally {
                initializedDeferred.complete(Unit)
            }
        }
        runCatching {
            PitakaReminderScheduler.syncAllForCurrentZone(
                context = this,
                settings = container.settingsRepository,
                preferences = container.preferences,
            )
        }
    }
}
