package com.pitaka.app.ui.settings

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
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
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.local.entity.TransactionEntity
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.app.FeedbackEvent
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SettingsViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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
        assertTrue(settingsRepository.challengeRemindersEnabled.value)
        assertEquals(19, settingsRepository.challengeReminderHour.value)

        viewModel.setReminderEnabled(ReminderKind.UTANG, false)
        viewModel.setReminderHour(ReminderKind.UTANG, 12)
        viewModel.setReminderEnabled(ReminderKind.DAILY_NUDGE, true)
        viewModel.setReminderHour(ReminderKind.DAILY_NUDGE, 21)
        viewModel.setReminderEnabled(ReminderKind.WEEKLY_RECAP, false)
        viewModel.setReminderHour(ReminderKind.WEEKLY_RECAP, 20)
        viewModel.setReminderEnabled(ReminderKind.SAVINGS_DEADLINE, false)
        viewModel.setReminderHour(ReminderKind.SAVINGS_DEADLINE, 19)
        viewModel.setReminderEnabled(ReminderKind.CHALLENGE_JAR, false)
        viewModel.setReminderHour(ReminderKind.CHALLENGE_JAR, 21)

        assertFalse(settingsRepository.utangRemindersEnabled.value)
        assertEquals(12, settingsRepository.utangReminderHour.value)
        assertTrue(settingsRepository.dailyNudgeEnabled.value)
        assertEquals(21, settingsRepository.dailyNudgeHour.value)
        assertFalse(settingsRepository.weeklyRecapEnabled.value)
        assertEquals(20, settingsRepository.weeklyRecapHour.value)
        assertFalse(settingsRepository.savingsRemindersEnabled.value)
        assertEquals(19, settingsRepository.savingsReminderHour.value)
        assertFalse(settingsRepository.challengeRemindersEnabled.value)
        assertEquals(21, settingsRepository.challengeReminderHour.value)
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

    @Test
    fun maxBackupFileBytes_isTwentyFiveMegabytes() {
        assertEquals(25 * 1024 * 1024, MAX_BACKUP_FILE_BYTES)
    }

    @Test
    fun readBoundedUtf8Text_readsExactByteLimitIncludingMultiByteUtf8AcrossChunkBoundaries() {
        val unit = "₱123.45" // 3 bytes for ₱ + 6 ASCII bytes = 9 bytes
        val repeats = 1100 // 9900 bytes (> 8192 buffer size)
        val payload = unit.repeat(repeats)
        val bytes = payload.toByteArray(Charsets.UTF_8)

        val result = readBoundedUtf8Text(ByteArrayInputStream(bytes), maxBytes = bytes.size)
        assertEquals(payload, result)
    }

    @Test
    fun readBoundedUtf8Text_rejectsOversizedStreamEarlyWithoutBufferingWholeStream() {
        val simulatedTotalBytes = 500L * 1024L * 1024L // 500 MB arbitrary file
        var bytesServed = 0L
        val giantStream = object : InputStream() {
            override fun read(): Int {
                if (bytesServed >= simulatedTotalBytes) return -1
                bytesServed++
                return 'a'.code
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (bytesServed >= simulatedTotalBytes) return -1
                val toRead = minOf(len.toLong(), simulatedTotalBytes - bytesServed).toInt()
                b.fill('a'.code.toByte(), off, off + toRead)
                bytesServed += toRead
                return toRead
            }
        }

        val error = assertThrows(BackupFileTooLargeException::class.java) {
            readBoundedUtf8Text(giantStream, maxBytes = 1024)
        }
        assertEquals("Backup file is too large (max 25 MB)", error.message)
        assertTrue(
            "Expected stream read to stop early, but read $bytesServed bytes",
            bytesServed <= 1024L + DEFAULT_BUFFER_SIZE,
        )
    }

    @Test
    fun loadBackupForRestoreFromUri_oversizedFileSetsCleanErrorAndDoesNotOpenDialog() = runTest {
        val oversizedFile = tempFolder.newFile("huge.bin")
        oversizedFile.writeBytes(ByteArray(2048) { 'x'.code.toByte() })
        val uri = registerFileProvider("com.pitaka.test.settings.oversized", oversizedFile)

        val limitedVm = SettingsViewModel(
            settingsRepository = settingsRepository,
            backupRepository = BackupRepository(PitakaBackupManager(database), settingsRepository),
            feedbackBus = feedbackBus,
            zoneId = ZoneOffset.UTC,
            maxBackupFileBytes = 1024,
        )

        val collector = launch(UnconfinedTestDispatcher()) { limitedVm.uiState.collect {} }
        try {
            limitedVm.loadBackupForRestoreFromUri(app.contentResolver, uri)
            val state = awaitCondition {
                val s = limitedVm.uiState.value
                if (!s.isBackupBusy && s.backupStatusError != null) s else null
            }
            assertNull(state.pendingRestoreJson)
            assertEquals("Backup file is too large (max 25 MB)", state.backupStatusError)
            assertFalse(limitedVm.isBackupBusy)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun loadBackupForRestoreFromUri_populatesPendingRestoreJsonInUiState_andDismissClearsIt() = runTest {
        val validJson = viewModel.buildBackupJson().getOrThrow()
        val backupFile = tempFolder.newFile("valid_backup.json")
        backupFile.writeText(validJson, Charsets.UTF_8)
        val uri = registerFileProvider("com.pitaka.test.settings.validload", backupFile)

        val collector = launch(UnconfinedTestDispatcher()) { viewModel.uiState.collect {} }
        try {
            viewModel.loadBackupForRestoreFromUri(app.contentResolver, uri)
            val loadedState = awaitCondition {
                val s = viewModel.uiState.value
                if (!s.isBackupBusy && s.pendingRestoreJson != null) s else null
            }
            assertEquals(validJson, loadedState.pendingRestoreJson)
            assertNull(loadedState.backupStatusError)
            assertFalse(loadedState.isBackupBusy)

            viewModel.dismissPendingRestore()
            val dismissedState = awaitCondition {
                val s = viewModel.uiState.value
                if (s.pendingRestoreJson == null) s else null
            }
            assertNull(dismissedState.pendingRestoreJson)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun confirmPendingRestore_guardsDoubleTapSynchronouslyAndResetsBusyInFinally() = runTest {
        val validJson = viewModel.buildBackupJson().getOrThrow()
        val backupFile = tempFolder.newFile("restore_double_tap.json")
        backupFile.writeText(validJson, Charsets.UTF_8)
        val uri = registerFileProvider("com.pitaka.test.settings.doubletap", backupFile)

        val restoreGate = CompletableDeferred<Unit>()
        val restoreStarted = CompletableDeferred<Unit>()
        val restoreDispatches = AtomicInteger(0)
        val gatedDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                val dispatchIndex = restoreDispatches.incrementAndGet()
                Dispatchers.Default.dispatch(
                    context,
                    Runnable {
                        if (dispatchIndex == 1) {
                            restoreStarted.complete(Unit)
                            kotlinx.coroutines.runBlocking { restoreGate.await() }
                        }
                        block.run()
                    },
                )
            }
        }
        val gatedVm = SettingsViewModel(
            settingsRepository = settingsRepository,
            backupRepository = BackupRepository(
                PitakaBackupManager(database, workDispatcher = gatedDispatcher),
                settingsRepository,
            ),
            feedbackBus = feedbackBus,
            zoneId = ZoneOffset.UTC,
        )

        val collector = launch(UnconfinedTestDispatcher()) { gatedVm.uiState.collect {} }
        val feedbackEvents = mutableListOf<FeedbackEvent>()
        val feedbackJob = launch(UnconfinedTestDispatcher()) {
            feedbackBus.events.collect { feedbackEvents.add(it) }
        }
        try {
            gatedVm.loadBackupForRestoreFromUri(app.contentResolver, uri)
            awaitCondition {
                val s = gatedVm.uiState.value
                if (!s.isBackupBusy && s.pendingRestoreJson != null) s else null
            }

            // Double-tap Restore synchronously back-to-back before coroutine advances
            gatedVm.confirmPendingRestore()
            assertTrue("Expected isBackupBusy to become true synchronously", gatedVm.isBackupBusy)
            gatedVm.confirmPendingRestore()
            // Dismissing while busy must be ignored
            gatedVm.dismissPendingRestore()

            awaitCondition { if (restoreStarted.isCompleted) Unit else null }
            assertEquals(
                "Expected only one restore operation to start on double-tap",
                1,
                restoreDispatches.get(),
            )
            assertNotNull(gatedVm.uiState.value.pendingRestoreJson)

            restoreGate.complete(Unit)
            val finishedState = awaitCondition {
                val s = gatedVm.uiState.value
                if (!s.isBackupBusy && s.pendingRestoreJson == null) s else null
            }
            assertFalse(finishedState.isBackupBusy)
            assertNull(finishedState.pendingRestoreJson)
            assertNull(finishedState.backupStatusError)
            val event = awaitCondition { feedbackEvents.firstOrNull() }
            assertEquals("Backup restored", (event as? FeedbackEvent.ShowMessage)?.message)
            assertEquals(1, feedbackEvents.size)
        } finally {
            restoreGate.complete(Unit)
            collector.cancel()
            feedbackJob.cancel()
        }
    }

    @Test
    fun confirmPendingRestore_resetsBusyAndReportsErrorOnCorruptJson() = runTest {
        val corruptFile = tempFolder.newFile("corrupt_backup.json")
        corruptFile.writeText("{not-valid-json", Charsets.UTF_8)
        val uri = registerFileProvider("com.pitaka.test.settings.corrupt", corruptFile)

        val collector = launch(UnconfinedTestDispatcher()) { viewModel.uiState.collect {} }
        try {
            viewModel.loadBackupForRestoreFromUri(app.contentResolver, uri)
            awaitCondition {
                val s = viewModel.uiState.value
                if (!s.isBackupBusy && s.pendingRestoreJson != null) s else null
            }

            viewModel.confirmPendingRestore()
            val errorState = awaitCondition {
                val s = viewModel.uiState.value
                if (!s.isBackupBusy && s.pendingRestoreJson == null && s.backupStatusError != null) s else null
            }
            assertFalse(viewModel.isBackupBusy)
            assertEquals("Invalid backup file format", errorState.backupStatusError)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun saveBackupJsonToUri_writesTruncatedJsonMarksBackupSavedAndEmitsFeedback() = runTest {
        val targetFile = tempFolder.newFile("export_backup.json")
        targetFile.writeText("x".repeat(200_000), Charsets.UTF_8)
        val uri = registerFileProvider("com.pitaka.test.settings.savejson", targetFile)

        val collector = launch(UnconfinedTestDispatcher()) { viewModel.uiState.collect {} }
        val feedbackEvents = mutableListOf<FeedbackEvent>()
        val feedbackJob = launch(UnconfinedTestDispatcher()) {
            feedbackBus.events.collect { feedbackEvents.add(it) }
        }
        try {
            assertNull(settingsRepository.lastBackupMillis.value)
            viewModel.saveBackupJsonToUri(app.contentResolver, uri)
            val event = awaitCondition { feedbackEvents.firstOrNull() }
            assertEquals("JSON backup saved", (event as? FeedbackEvent.ShowMessage)?.message)
            awaitCondition { if (!viewModel.uiState.value.isBackupBusy && !viewModel.isBackupBusy) Unit else null }
            assertFalse(viewModel.isBackupBusy)
            assertNotNull(settingsRepository.lastBackupMillis.value)
            val written = targetFile.readText(Charsets.UTF_8)
            assertTrue(written.contains("\"schemaVersion\": 1"))
            assertFalse(written.endsWith("xxxx"))
        } finally {
            collector.cancel()
            feedbackJob.cancel()
        }
    }

    @Test
    fun exportTransactionsCsvToUri_writesTruncatedCsvAndEmitsFeedback() = runTest {
        val targetFile = tempFolder.newFile("export_txns.csv")
        targetFile.writeText("STALE_TRAILING_GARBAGE".repeat(100), Charsets.UTF_8)
        val uri = registerFileProvider("com.pitaka.test.settings.exportcsv", targetFile)

        val collector = launch(UnconfinedTestDispatcher()) { viewModel.uiState.collect {} }
        val feedbackEvents = mutableListOf<FeedbackEvent>()
        val feedbackJob = launch(UnconfinedTestDispatcher()) {
            feedbackBus.events.collect { feedbackEvents.add(it) }
        }
        try {
            viewModel.exportTransactionsCsvToUri(app.contentResolver, uri)
            val event = awaitCondition { feedbackEvents.firstOrNull() }
            assertEquals("CSV exported", (event as? FeedbackEvent.ShowMessage)?.message)
            awaitCondition { if (!viewModel.uiState.value.isBackupBusy && !viewModel.isBackupBusy) Unit else null }
            assertFalse(viewModel.isBackupBusy)
            val written = targetFile.readText(Charsets.UTF_8)
            assertTrue(written.startsWith("\uFEFFDate,Type,Category,Wallet,Amount (PHP),Note,Transfer Group,Labels"))
            assertFalse(written.contains("STALE_TRAILING_GARBAGE"))
        } finally {
            collector.cancel()
            feedbackJob.cancel()
        }
    }

    @Test
    fun streakDays_doesNotCapAt500Transactions_andRefreshesPastMidnight() = runTest {
        val txRepo = TransactionRepository(database)
        val day1 = LocalDate.of(2026, 12, 10)
        val day2 = LocalDate.of(2026, 12, 11)
        val day3 = LocalDate.of(2026, 12, 12)
        val day1Millis = day1.atTime(9, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
        val day2Millis = day2.atTime(9, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()

        // Insert 1 transaction on day1 and 505 transactions on day2 (> 500 cap of old query)
        val bulk = buildList {
            add(
                TransactionEntity(
                    id = "tx_day1",
                    type = TransactionType.EXPENSE,
                    amountCentavos = 1000L,
                    walletId = StarterDataSeeder.WALLET_CASH_ID,
                    categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                    transferGroupId = null,
                    billOccurrenceId = null,
                    debtPaymentId = null,
                    note = "Day 1",
                    occurredAtMillis = day1Millis,
                    createdAtMillis = day1Millis,
                ),
            )
            repeat(505) { idx ->
                add(
                    TransactionEntity(
                        id = "tx_day2_$idx",
                        type = TransactionType.EXPENSE,
                        amountCentavos = 100L,
                        walletId = StarterDataSeeder.WALLET_CASH_ID,
                        categoryId = StarterDataSeeder.CAT_EXPENSE_FOOD_ID,
                        transferGroupId = null,
                        billOccurrenceId = null,
                        debtPaymentId = null,
                        note = "Bulk $idx",
                        occurredAtMillis = day2Millis + idx,
                        createdAtMillis = day2Millis + idx,
                    ),
                )
            }
        }
        database.transactionDao().insertAll(bulk)

        val streakVm = SettingsViewModel(
            settingsRepository = settingsRepository,
            backupRepository = BackupRepository(PitakaBackupManager(database), settingsRepository),
            feedbackBus = feedbackBus,
            transactionRepository = txRepo,
            zoneId = ZoneOffset.UTC,
            todayEpochDay = day2.toEpochDay(),
        )

        val collector = launch(UnconfinedTestDispatcher()) { streakVm.uiState.collect {} }
        try {
            val stateDay2 = awaitCondition {
                val s = streakVm.uiState.value
                if (s.loggingStreakDays == 2) s else null
            }
            assertEquals(2, stateDay2.loggingStreakDays)

            // Advance past midnight to day3 (still within grace period -> 2 days), then day4 (streak breaks to 0)
            streakVm.refreshToday(day3)
            val stateDay3 = awaitCondition {
                val s = streakVm.uiState.value
                if (s.loggingStreakDays == 2) s else null
            }
            assertEquals(2, stateDay3.loggingStreakDays)

            val day4 = LocalDate.of(2026, 12, 13)
            streakVm.refreshToday(day4)
            val stateDay4 = awaitCondition {
                val s = streakVm.uiState.value
                if (s.loggingStreakDays == 0) s else null
            }
            assertEquals(0, stateDay4.loggingStreakDays)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun buildBackupJson_rethrowsCancellationExceptionInsteadOfSwallowing() = runTest {
        var caughtCancellation = false
        var returnedResult: Result<String>? = null
        val job = launch {
            currentCoroutineContext().cancel()
            try {
                returnedResult = viewModel.buildBackupJson()
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
        }
        job.join()
        assertTrue("Expected CancellationException to be rethrown", caughtCancellation)
        assertNull("Expected suspendRunCatching not to return Result.failure on cancellation", returnedResult)
    }

    private suspend fun <T : Any> awaitCondition(
        timeoutMillis: Long = 5_000L,
        predicate: () -> T?,
    ): T {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (true) {
            ShadowLooper.idleMainLooper()
            predicate()?.let { return it }
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError("Timed out after ${timeoutMillis}ms waiting for condition")
            }
            withContext(Dispatchers.Default) { delay(10) }
        }
    }

    private fun registerFileProvider(authority: String, backingFile: File): Uri {
        val provider = object : ContentProvider() {
            override fun onCreate(): Boolean = true
            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
                ParcelFileDescriptor.open(backingFile, ParcelFileDescriptor.parseMode(mode))
            override fun query(
                uri: Uri,
                projection: Array<out String>?,
                selection: String?,
                selectionArgs: Array<out String>?,
                sortOrder: String?,
            ): Cursor? = null
            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
            override fun update(
                uri: Uri,
                values: ContentValues?,
                selection: String?,
                selectionArgs: Array<out String>?,
            ): Int = 0
        }
        val info = ProviderInfo().apply {
            this.authority = authority
            packageName = app.packageName
        }
        provider.attachInfo(app, info)
        ShadowContentResolver.registerProviderInternal(authority, provider)
        return Uri.parse("content://$authority/${backingFile.name}")
    }
}
