package com.pitaka.app.ui.settings

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.app.UiFeedbackBus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SettingsViewModelTest {

    private lateinit var database: PitakaDatabase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepository = SettingsRepository(PitakaPreferences(context))
        viewModel = SettingsViewModel(
            settingsRepository = settingsRepository,
            backupRepository = BackupRepository(PitakaBackupManager(database), settingsRepository),
            feedbackBus = UiFeedbackBus(),
            zoneId = ZoneOffset.UTC,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun setThemeMode_updatesPersistedPreference() {
        viewModel.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, settingsRepository.themeMode.value)
        viewModel.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, settingsRepository.themeMode.value)
    }
}
