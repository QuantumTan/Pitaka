package com.pitaka.app.data.security

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.biometric.BiometricManager
import androidx.room.Room
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.MainActivity
import com.pitaka.app.PitakaApplication
import com.pitaka.app.R
import com.pitaka.app.data.local.PitakaDatabase
import com.pitaka.app.data.preferences.PitakaPreferences
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.domain.usecase.PerformUndoUseCase
import com.pitaka.app.ui.app.AppViewModel
import com.pitaka.app.ui.app.UiFeedbackBus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PitakaApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AppLockSecurityTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var activityController: ActivityController<MainActivity>? = null
    private val inMemoryDatabases = mutableListOf<PitakaDatabase>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        AppLockHelper.availabilityOverrideForTesting = null
        AppLockHelper.biometricStatusOverrideForTesting = null
        AppLockHelper.promptUnlockOverrideForTesting = null
    }

    @After
    fun tearDown() {
        AppLockHelper.availabilityOverrideForTesting = null
        AppLockHelper.biometricStatusOverrideForTesting = null
        AppLockHelper.promptUnlockOverrideForTesting = null
        inMemoryDatabases.forEach { db -> runCatching { db.close() } }
        inMemoryDatabases.clear()
        activityController?.let { controller ->
            runCatching { controller.pause().stop().destroy() }
        }
        activityController = null
        val app = ApplicationProvider.getApplicationContext<Context>() as? PitakaApplication
        runCatching { app?.container?.database?.close() }
        app?.deleteDatabase(PitakaDatabase.DATABASE_NAME)
        app?.getSharedPreferences("pitaka_preferences", Context.MODE_PRIVATE)?.edit()?.clear()?.commit()
    }

    // --- HIGH-02: Typed AppLockAvailability classification ---

    @Test
    @Config(sdk = [34], application = Application::class)
    fun classifyAvailability_biometricSuccess_returnsAvailable() {
        assertEquals(
            AppLockAvailability.AVAILABLE,
            AppLockHelper.classifyAvailability(
                biometricStatus = BiometricManager.BIOMETRIC_SUCCESS,
                isDeviceSecure = false,
            ),
        )
        assertEquals(
            AppLockAvailability.AVAILABLE,
            AppLockHelper.classifyAvailability(
                biometricStatus = BiometricManager.BIOMETRIC_SUCCESS,
                isDeviceSecure = true,
            ),
        )
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun classifyAvailability_transientHardwareErrors_neverCollapseToNotEnrolled() {
        val transientCodes = listOf(
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
            BiometricManager.BIOMETRIC_STATUS_UNKNOWN,
        )
        for (code in transientCodes) {
            assertEquals(
                "Status code $code must be classified as TRANSIENT_UNAVAILABLE when device not secure",
                AppLockAvailability.TRANSIENT_UNAVAILABLE,
                AppLockHelper.classifyAvailability(biometricStatus = code, isDeviceSecure = false),
            )
            assertEquals(
                "Status code $code must be classified as TRANSIENT_UNAVAILABLE when device secure",
                AppLockAvailability.TRANSIENT_UNAVAILABLE,
                AppLockHelper.classifyAvailability(biometricStatus = code, isDeviceSecure = true),
            )
        }
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun classifyAvailability_noBiometricsFallsBackToKeyguardIsDeviceSecure() {
        val noBiometricCodes = listOf(
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED,
        )
        for (code in noBiometricCodes) {
            assertEquals(
                "Status code $code with secure keyguard must remain AVAILABLE",
                AppLockAvailability.AVAILABLE,
                AppLockHelper.classifyAvailability(biometricStatus = code, isDeviceSecure = true),
            )
            assertEquals(
                "Status code $code without secure keyguard must be NOT_ENROLLED_OR_UNSUPPORTED",
                AppLockAvailability.NOT_ENROLLED_OR_UNSUPPORTED,
                AppLockHelper.classifyAvailability(biometricStatus = code, isDeviceSecure = false),
            )
        }
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun checkAvailability_respectsKeyguardFallbackWhenNoBiometricHardware() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLockHelper.biometricStatusOverrideForTesting = { BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE }
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val shadowKeyguard = Shadows.shadowOf(keyguard)

        shadowKeyguard.setIsDeviceSecure(true)
        assertEquals(AppLockAvailability.AVAILABLE, AppLockHelper.checkAvailability(context))
        assertTrue(AppLockHelper.canAuthenticate(context))

        shadowKeyguard.setIsDeviceSecure(false)
        assertEquals(AppLockAvailability.NOT_ENROLLED_OR_UNSUPPORTED, AppLockHelper.checkAvailability(context))
        assertFalse(AppLockHelper.canAuthenticate(context))
    }

    @Test
    fun mainActivity_transientBiometricUnavailable_keepsAppLockedAndDoesNotDisableAppLock() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()
        app.container.settingsRepository.markOnboardingCompleted()
        app.container.settingsRepository.setAppLockEnabled(true)

        AppLockHelper.availabilityOverrideForTesting = { AppLockAvailability.TRANSIENT_UNAVAILABLE }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        assertTrue(
            "Transient biometric unavailability must NOT permanently turn off appLockEnabled",
            app.container.settingsRepository.appLockEnabled.value,
        )
        composeRule.onNodeWithText("Pitaka is locked").assertIsDisplayed()
        composeRule.onNodeWithText("temporarily unavailable", substring = true, ignoreCase = true).assertIsDisplayed()

        // Once hardware recovers, tapping Unlock retries and unlocks the session.
        AppLockHelper.availabilityOverrideForTesting = { AppLockAvailability.AVAILABLE }
        AppLockHelper.promptUnlockOverrideForTesting = { _, onSuccess, _ -> onSuccess() }
        composeRule.onNodeWithText("Unlock").performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithText("Pitaka is locked").fetchSemanticsNodes().isEmpty())
        assertTrue(
            "appLockEnabled must remain enabled after recovering from transient error",
            app.container.settingsRepository.appLockEnabled.value,
        )
    }

    @Test
    fun mainActivity_notEnrolledOrUnsupported_disablesAppLockAndUnlocks() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()
        app.container.settingsRepository.markOnboardingCompleted()
        app.container.settingsRepository.setAppLockEnabled(true)

        AppLockHelper.availabilityOverrideForTesting = { AppLockAvailability.NOT_ENROLLED_OR_UNSUPPORTED }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        assertFalse(
            "App lock must disable only when device has no screen lock or biometrics enrolled",
            app.container.settingsRepository.appLockEnabled.value,
        )
        assertTrue(composeRule.onAllNodesWithText("Pitaka is locked").fetchSemanticsNodes().isEmpty())
    }

    // --- HIGH-01: AppLockGate hosted in top-most Dialog window above open screen sheets ---

    @Test
    fun mainActivity_lockingWhileScreenSheetOpen_rendersLockGateDialogAboveSheetAndBlocksBackBypass() {
        val app = ApplicationProvider.getApplicationContext<PitakaApplication>()
        app.container.settingsRepository.markOnboardingCompleted()
        app.container.settingsRepository.setAppLockEnabled(true)
        app.container.settingsRepository.setHideInRecents(true)

        var shouldAutoUnlock = true
        AppLockHelper.availabilityOverrideForTesting = { AppLockAvailability.AVAILABLE }
        AppLockHelper.promptUnlockOverrideForTesting = { _, onSuccess, _ ->
            if (shouldAutoUnlock) {
                onSuccess()
            }
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activityController = controller
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        // Initial unlock succeeds so user reaches Home.
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Everyday wallets").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Wallets -> Add wallet screen-level ModalBottomSheet (separate Dialog window).
        composeRule.onNodeWithText("Everyday wallets").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Add wallet").onFirst().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("New wallet").assertIsDisplayed()

        val sheetDialog = ShadowDialog.getShownDialogs().lastOrNull { it.isShowing }
        assertNotNull("Expected screen-level Add wallet sheet to create a showing Dialog", sheetDialog)

        // Background the app so auto-lock engages; disable auto-unlock so we stay on AppLockGate.
        shouldAutoUnlock = false
        controller.pause().stop()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        controller.start().resume()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Pitaka is locked").assertIsDisplayed()

        val shownDialogs = ShadowDialog.getShownDialogs().filter { it.isShowing }
        assertTrue(
            "AppLockGate must be hosted in a Dialog window created AFTER the open sheet dialog",
            shownDialogs.size >= 2 && shownDialogs.last() !== sheetDialog,
        )

        val lockDialog = shownDialogs.last()
        val lockWindowFlags = lockDialog.window?.attributes?.flags ?: 0
        assertTrue(
            "Lock Dialog window must mirror FLAG_SECURE when hideInRecents is enabled",
            (lockWindowFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0,
        )

        // Pressing Back inside the lock Dialog must NOT dismiss the lock dialog or expose the sheet.
        when (lockDialog) {
            is ComponentDialog -> lockDialog.onBackPressedDispatcher.onBackPressed()
            else -> @Suppress("DEPRECATION") lockDialog.onBackPressed()
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        assertTrue("Lock dialog must remain showing after Back press", lockDialog.isShowing)
        composeRule.onNodeWithText("Pitaka is locked").assertIsDisplayed()
    }

    // --- MED-10a: Bounded auto-lock suppression grace window ---

    @Test
    @Config(sdk = [34], application = Application::class)
    fun appViewModel_autoLockSuppression_withinGraceWindowKeepsSessionUnlocked() {
        var fakeClockMs = 10_000L
        val vm = createAppViewModel(
            appLockEnabled = true,
            clock = { fakeClockMs },
        )
        vm.unlockSession()
        assertTrue(vm.isSessionUnlocked.value)

        // SAF picker launched at t = 10s, activity stops at t = 10.2s, returns at t = 40s (< 60s window).
        vm.suppressNextAutoLock()
        fakeClockMs = 10_200L
        vm.lockSessionIfEnabled()
        assertTrue("Within grace window, onStop must defer auto-lock", vm.isSessionUnlocked.value)

        fakeClockMs = 40_000L
        vm.checkDeferredAutoLock()
        vm.clearAutoLockSuppression()
        assertTrue("Returning within grace window must remain unlocked", vm.isSessionUnlocked.value)

        // Subsequent backgrounding without fresh suppression must lock immediately.
        fakeClockMs = 45_000L
        vm.lockSessionIfEnabled()
        assertFalse("Normal backgrounding after suppression cleared must lock", vm.isSessionUnlocked.value)
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun appViewModel_autoLockSuppression_expiredBeforeForegroundLocksImmediately() {
        var fakeClockMs = 10_000L
        val vm = createAppViewModel(
            appLockEnabled = true,
            clock = { fakeClockMs },
        )
        vm.unlockSession()

        // User opens SAF picker, activity stops, then user leaves phone idle for 2 hours.
        vm.suppressNextAutoLock()
        fakeClockMs = 10_100L
        vm.lockSessionIfEnabled()
        assertTrue(vm.isSessionUnlocked.value)

        fakeClockMs = 10_000L + AppViewModel.AUTO_LOCK_SUPPRESSION_WINDOW_MS + 1L
        vm.checkDeferredAutoLock()
        assertFalse(
            "Returning after auto-lock suppression window expired must lock immediately",
            vm.isSessionUnlocked.value,
        )
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun appViewModel_autoLockSuppression_expiredBeforeStopLocksImmediately() {
        var fakeClockMs = 10_000L
        val vm = createAppViewModel(
            appLockEnabled = true,
            clock = { fakeClockMs },
        )
        vm.unlockSession()

        vm.suppressNextAutoLock()
        fakeClockMs = 10_000L + AppViewModel.AUTO_LOCK_SUPPRESSION_WINDOW_MS + 1L
        vm.lockSessionIfEnabled()
        assertFalse(
            "Expired auto-lock suppression must not prevent locking on onStop",
            vm.isSessionUnlocked.value,
        )
    }

    // --- MED-10b: Data extraction rules XML & manifest wiring ---

    @Test
    @Config(sdk = [34], application = Application::class)
    fun dataExtractionRules_excludesAllSensitiveDomainsForCloudBackupAndDeviceTransfer() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expectedDomains = setOf("root", "file", "database", "sharedpref", "external")

        val cloudBackupExcluded = mutableSetOf<String>()
        val deviceTransferExcluded = mutableSetOf<String>()

        val parser = context.resources.getXml(R.xml.data_extraction_rules)
        var section: String? = null
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "cloud-backup" -> section = "cloud-backup"
                    "device-transfer" -> section = "device-transfer"
                    "exclude" -> {
                        val domain = parser.getAttributeValue(null, "domain")
                        if (domain != null) {
                            when (section) {
                                "cloud-backup" -> cloudBackupExcluded.add(domain)
                                "device-transfer" -> deviceTransferExcluded.add(domain)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "cloud-backup" || parser.name == "device-transfer") {
                    section = null
                }
            }
            eventType = parser.next()
        }

        assertEquals(
            "cloud-backup must exclude all sensitive domains",
            expectedDomains,
            cloudBackupExcluded,
        )
        assertEquals(
            "device-transfer must exclude all sensitive domains",
            expectedDomains,
            deviceTransferExcluded,
        )

        val appInfo = context.applicationInfo
        assertEquals(
            "android:allowBackup must remain false",
            0,
            appInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP,
        )
    }

    // --- Helper ---

    private fun createAppViewModel(
        appLockEnabled: Boolean,
        clock: () -> Long,
    ): AppViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PitakaPreferences(context)
        val settingsRepo = SettingsRepository(prefs)
        settingsRepo.setAppLockEnabled(appLockEnabled)
        val db = Room.inMemoryDatabaseBuilder(context, PitakaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        inMemoryDatabases.add(db)
        val txRepo = TransactionRepository(db)
        return AppViewModel(
            settingsRepository = settingsRepo,
            performUndoUseCase = PerformUndoUseCase(txRepo),
            feedbackBus = UiFeedbackBus(),
            elapsedRealtimeProvider = clock,
        )
    }
}
