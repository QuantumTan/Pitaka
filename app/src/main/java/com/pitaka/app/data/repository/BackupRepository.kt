package com.pitaka.app.data.repository

import com.pitaka.app.data.backup.PitakaBackupManager
import java.time.ZoneId

class BackupRepository(
    private val backupManager: PitakaBackupManager,
    private val settingsRepository: SettingsRepository,
) {
    suspend fun exportBackupJson(): String {
        val json = backupManager.exportJson()
        settingsRepository.recordBackupCompleted()
        return json
    }

    suspend fun restoreBackupJson(rawJson: String) {
        backupManager.restoreFromJson(rawJson)
    }

    suspend fun exportTransactionsCsv(zoneId: ZoneId): String {
        return backupManager.exportTransactionsCsv(zoneId)
    }
}
