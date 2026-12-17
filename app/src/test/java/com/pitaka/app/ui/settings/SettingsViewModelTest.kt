package com.pitaka.app.ui.settings

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.data.backup.PitakaBackupManager
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.local.StarterDataSeeder
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.reminders.ReminderCheckRunner
import com.pitaka.app.data.repository.BackupRepository
import com.pitaka.app.data.repository.BillRepository
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.SavingsRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SettingsViewModelTest {

    private lateinit var app: Application
    private lateinit var database: PitakaDatabase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var feedbackBus: UiFeedbackBus
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() = runTest {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("pitaka_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        database = Room.inMemoryDatabaseBuilder(app, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        StarterDataSeeder.seedIfNeeded(database)
        settingsRepository = SettingsRepository(PitakaPreferences(app))
        feedbackBus = UiFeedbackBus()
        val runner = ReminderCheckRunner(
            context = app,
            billRepository = BillRepository(database),
            debtRepository = DebtRepository(database),
            savingsRepository = SavingsRepository(database),
            settingsRepository = settingsRepository,
        )
        viewModel = SettingsViewModel(
            settingsRepository = settingsRepository,
            backupRepository = BackupRepository(PitakaBackupManager(database), settingsRepository),
            feedbackBus = feedbackBus,
            reminderCheckRunner = runner,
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

    @Test
    fun setThemePalette_defaultsToCobalt_andPersistsAcrossReload() {
        assertEquals(ThemePalette.COBALT, settingsRepository.themePalette.value)
        assertEquals(ThemePalette.COBALT, viewModel.uiState.value.themePalette)

        viewModel.setThemePalette(ThemePalette.EMERALD)
        assertEquals(ThemePalette.EMERALD, settingsRepository.themePalette.value)

        // Fresh PitakaPreferences instance reads persisted palette from SharedPreferences.
        val reloaded = PitakaPreferences(app)
        assertEquals(ThemePalette.EMERALD, reloaded.themePalette.value)

        viewModel.setThemePalette(ThemePalette.PLUM)
        assertEquals(ThemePalette.PLUM, PitakaPreferences(app).themePalette.value)
    }

    @Test
    fun billReminderPrefs_defaultEnabledAt8Am_andUpdateStateAndPrefs() {
        assertEquals(true, settingsRepository.billRemindersEnabled.value)
        assertEquals(8, settingsRepository.billReminderHour.value)

        viewModel.setBillRemindersEnabled(false)
        viewModel.setBillReminderHour(19)

        assertEquals(false, settingsRepository.billRemindersEnabled.value)
        assertEquals(19, settingsRepository.billReminderHour.value)
    }

    @Test
    fun buildBackupJson_doesNotStampLastBackupMillis_untilMarkBackupSavedCalled() = runTest {
        assertNull(settingsRepository.lastBackupMillis.value)

        val result = viewModel.buildBackupJson()
        assertTrue(result.isSuccess)
        assertNull(settingsRepository.lastBackupMillis.value)

        viewModel.markBackupSaved()
        assertNotNull(settingsRepository.lastBackupMillis.value)
    }

    @Test
    fun allReminderPrefs_haveExpectedDefaults_andPersistUpdates() {
        assertTrue(settingsRepository.utangRemindersEnabled.value)
        assertEquals(9, settingsRepository.utangReminderHour.value)
        assertFalse(settingsRepository.dailyNudgeEnabled.value)
        assertEquals(20, settingsRepository.dailyNudgeHour.value)
        assertTrue(settingsRepository.weeklyRecapEnabled.value)
        assertEquals(18, settingsRepository.weeklyRecapHour.value)
        assertTrue(settingsRepository.savingsRemindersEnabled.value)
        assertEquals(9, settingsRepository.savingsReminderHour.value)

        viewModel.setReminderEnabled(ReminderKind.UTANG, false)
        viewModel.setReminderHour(ReminderKind.UTANG, 12)
        viewModel.setReminderEnabled(ReminderKind.DAILY_NUDGE, true)
        viewModel.setReminderHour(ReminderKind.DAILY_NUDGE, 21)
        viewModel.setReminderEnabled(ReminderKind.WEEKLY_RECAP, false)
        viewModel.setReminderHour(ReminderKind.WEEKLY_RECAP, 20)
        viewModel.setReminderEnabled(ReminderKind.SAVINGS_DEADLINE, false)
        viewModel.setReminderHour(ReminderKind.SAVINGS_DEADLINE, 19)

        assertFalse(settingsRepository.utangRemindersEnabled.value)
        assertEquals(12, settingsRepository.utangReminderHour.value)
        assertTrue(settingsRepository.dailyNudgeEnabled.value)
        assertEquals(21, settingsRepository.dailyNudgeHour.value)
        assertFalse(settingsRepository.weeklyRecapEnabled.value)
        assertEquals(20, settingsRepository.weeklyRecapHour.value)
        assertFalse(settingsRepository.savingsRemindersEnabled.value)
        assertEquals(19, settingsRepository.savingsReminderHour.value)
    }

    @Test
    fun sendTestNotification_emitsFeedbackMatchingPermissionState() = runTest {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var captured: FeedbackEvent? = null
        val job = launch {
            captured = feedbackBus.events.first()
        }
        viewModel.sendTestNotification()
        job.join()
        assertEquals("Test notification sent", (captured as? FeedbackEvent.ShowMessage)?.message)
    }
}
