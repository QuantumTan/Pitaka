package com.pitaka.app

import android.app.Application
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.LedgerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PitakaApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: PitakaDatabase by lazy { PitakaDatabase.create(this) }
    val ledgerRepository: LedgerRepository by lazy { LedgerRepository(database) }
    val preferences: PitakaPreferences by lazy { PitakaPreferences(this) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            StarterDataSeeder.seedIfNeeded(database)
        }
    }
}
