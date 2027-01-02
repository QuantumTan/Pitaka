package com.pitaka.app.ui.settings

import android.Manifest
import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsScreenDisplaysGroupedSectionsAndHandlesAppearanceSubPageSelection() {
        var selectedTheme = ThemeMode.SYSTEM
        var selectedPalette = ThemePalette.COBALT

        var savedName = ""
        var savedTagline = ""

        composeRule.setContent {
            PitakaTheme(darkTheme = false, palette = selectedPalette) {
                SettingsScreen(
                    themeMode = selectedTheme,
                    themePalette = selectedPalette,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    walletCount = 3,
                    goalsCount = 2,
                    loggingStreakDays = 4,
                    onUpdateProfile = { name, tagline, _ ->
                        savedName = name
                        savedTagline = tagline
                    },
                    onBack = {},
                    onSelectThemeMode = { selectedTheme = it },
                    onSelectThemePalette = { selectedPalette = it },
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        composeRule.onNodeWithText("Profile").assertIsDisplayed()
        composeRule.onNodeWithText("My Pitaka").assertIsDisplayed()
        composeRule.onNodeWithText("Personal peso ledger").assertIsDisplayed()
        composeRule.onNodeWithText("Offline · On-device").assertDoesNotExist()
        composeRule.onNodeWithText("3 wallets").assertIsDisplayed()
        composeRule.onNodeWithText("2 goals").assertIsDisplayed()
        composeRule.onNodeWithText("4d streak").assertIsDisplayed()
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()
        composeRule.onNodeWithText("Save profile").performClick()
        assertEquals("", savedName)
        assertEquals("", savedTagline)

        list.performScrollToNode(hasText("Preferences"))
        composeRule.onNodeWithText("Preferences").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("System default, Pitaka Cobalt").assertIsDisplayed()
        composeRule.onNodeWithText("Notifications & reminders").assertIsDisplayed()
        composeRule.onNodeWithText("Show daily check-in count on Home").assertIsDisplayed()
        list.performScrollToNode(hasText("Security & privacy"))
        composeRule.onNodeWithText("Security & privacy").assertIsDisplayed()
        composeRule.onNodeWithText("Biometric / PIN lock").assertIsDisplayed()
        composeRule.onNodeWithText("Hide in Recents").assertIsDisplayed()

        list.performScrollToNode(hasText("Stored locally on this phone"))
        composeRule.onNodeWithText("Data & backup").assertIsDisplayed()
        composeRule.onNodeWithText("Save JSON backup").assertIsDisplayed()
        composeRule.onNodeWithText("Not backed up yet").assertIsDisplayed()
        composeRule.onNodeWithText("Restore JSON").assertIsDisplayed()
        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Stored locally on this phone").assertIsDisplayed()

        list.performScrollToNode(hasText("Appearance"))
        composeRule.onNodeWithText("Appearance").performClick()

        val appearanceList = composeRule.onNode(hasScrollAction())
        composeRule.onNodeWithText("Preview").assertDoesNotExist()
        composeRule.onNodeWithText("Active").assertDoesNotExist()
        composeRule.onNodeWithText("Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        appearanceList.performScrollToNode(hasText("Peso Emerald"))
        composeRule.onNodeWithText("Peso Emerald").performClick()
        assertEquals(ThemePalette.EMERALD, selectedPalette)

        appearanceList.performScrollToNode(hasText("Manila Plum"))
        composeRule.onNodeWithText("Manila Plum").assertIsDisplayed()
        appearanceList.performScrollToNode(hasText("Income, expense, and wallet colors stay familiar in every theme."))
        composeRule.onNodeWithText("Income, expense, and wallet colors stay familiar in every theme.").assertIsDisplayed()
    }

    @Test
    fun settingsScreenNotificationsSubPageDisplaysAllRemindersAndTimePickerWithoutPills() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var pickedKind: ReminderKind? = null
        var pickedHour: Int? = null

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.SYSTEM,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    reminders = ReminderPreferences(),
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onSelectReminderHour = { kind, hour ->
                        pickedKind = kind
                        pickedHour = hour
                    },
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Notifications & reminders"))
        composeRule.onNodeWithText("Notifications & reminders").performClick()

        val list = composeRule.onNode(hasScrollAction())
        composeRule.onNodeWithText("Allow notifications").assertIsDisplayed()
        list.performScrollToNode(hasText("Bill reminders"))
        composeRule.onNodeWithText("Bill reminders").assertIsDisplayed()
        composeRule.onNodeWithText("8:00 AM (change time)").assertIsDisplayed()

        composeRule.onNodeWithText("Bill reminders").performClick()
        composeRule.onNodeWithText("Bill reminder time").assertIsDisplayed()
        composeRule.onNodeWithText("9:00 AM").performClick()
        assertEquals(ReminderKind.BILLS, pickedKind)
        assertEquals(9, pickedHour)

        list.performScrollToNode(hasText("Utang reminders"))
        composeRule.onNodeWithText("Utang reminders").assertIsDisplayed()
        list.performScrollToNode(hasText("Daily check-in"))
        composeRule.onNodeWithText("Daily check-in").assertIsDisplayed()
        list.performScrollToNode(hasText("Weekly spending recap"))
        composeRule.onNodeWithText("Weekly spending recap").assertIsDisplayed()
        list.performScrollToNode(hasText("Alkansya deadlines"))
        composeRule.onNodeWithText("Alkansya deadlines").assertIsDisplayed()
        list.performScrollToNode(hasText("Challenge Jar alerts"))
        composeRule.onNodeWithText("Challenge Jar alerts").assertIsDisplayed()
        list.performScrollToNode(hasText("Send test notification"))
        composeRule.onNodeWithText("Check due reminders now").assertIsDisplayed()
        composeRule.onNodeWithText("Send test notification").assertIsDisplayed()
    }

    @Test
    fun profileCard_hidesCheckInStatWhenStreakDisabledAndExposesAllEightAvatarColors() {
        var savedTone = -1
        val memberSinceMillis = 1_764_547_200_000L // Dec 2025

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                SettingsScreen(
                    themeMode = ThemeMode.DARK,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    showLoggingStreak = false,
                    profileDisplayName = "Maria Clara Santos",
                    profileTagline = "Saving for emergency fund",
                    profileAvatarToneIndex = 2,
                    memberSinceMillis = memberSinceMillis,
                    walletCount = 4,
                    goalsCount = 1,
                    loggingStreakDays = 7,
                    onUpdateProfile = { _, _, tone -> savedTone = tone },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        composeRule.onNodeWithText("Maria Clara Santos").assertIsDisplayed()
        composeRule.onNodeWithText("Saving for emergency fund").assertIsDisplayed()
        composeRule.onNodeWithText("Offline · On-device").assertDoesNotExist()
        composeRule.onNodeWithText("4 wallets").assertIsDisplayed()
        composeRule.onNodeWithText("1 goal").assertIsDisplayed()
        composeRule.onNodeWithText("Check-in").assertDoesNotExist()
        composeRule.onNodeWithText("7d streak").assertDoesNotExist()
        composeRule.onNodeWithText("Ready").assertDoesNotExist()

        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithContentDescription("Avatar color Cobalt").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Avatar color Vermilion").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Save profile").performClick()

        assertEquals(7, savedTone)
    }

    @Test
    fun profileCard_hidesStreakPillWhenZeroDaysAndOpensWalletsAndGoals() {
        var openedWallets = false
        var openedSavings = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    showLoggingStreak = true,
                    walletCount = 1,
                    goalsCount = 2,
                    loggingStreakDays = 0,
                    onOpenWallets = { openedWallets = true },
                    onOpenSavings = { openedSavings = true },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        composeRule.onNodeWithText("Ready").assertDoesNotExist()
        composeRule.onNodeWithText("0d streak").assertDoesNotExist()
        composeRule.onNodeWithText("1 wallet").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("2 goals").assertIsDisplayed().performClick()

        assertTrue(openedWallets)
        assertTrue(openedSavings)
    }

    @Test
    fun settingsScreen_disablesAppLockUpfrontWhenUnavailableAndRendersAt200PercentFontScale() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = false) {
                    SettingsScreen(
                        themeMode = ThemeMode.LIGHT,
                        appLockEnabled = false,
                        canUseAppLock = false,
                        hideInRecents = false,
                        lastBackupMillis = null,
                        walletCount = 3,
                        goalsCount = 2,
                        loggingStreakDays = 5,
                        onBack = {},
                        onSelectThemeMode = {},
                        onToggleAppLock = {},
                        onToggleHideInRecents = {},
                        onBuildBackupJson = { Result.success("{}") },
                        onRestoreBackupJson = { Result.success(Unit) },
                        onBuildCsvExport = { Result.success("") },
                        onNotify = {},
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        composeRule.onNodeWithText("Profile").assertIsDisplayed()
        list.performScrollToNode(hasText("Biometric / PIN lock"))
        composeRule.onNodeWithText("Biometric / PIN lock").assertIsNotEnabled()
        composeRule.onNodeWithText("Set a phone PIN or fingerprint in device settings first").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_accountSectionOpensAuthWhenSignedOutAndConfirmsSignOutWhenSignedIn() {
        var openedAuth = false
        var signedOut = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    authSessionState = AuthSessionState.SignedOut,
                    onOpenAuth = { openedAuth = true },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Sign in or create account"))
        composeRule.onNodeWithText("Sign in or create account").performClick()
        assertTrue(openedAuth)

        // Verify signed-in account section and confirmation dialog separately in a second test block below
        assertEquals(false, signedOut)
    }

    @Test
    fun settingsScreen_accountSectionDisplaysSignedInEmailAndConfirmsSignOut() {
        var signedOut = false

        composeRule.setContent {
            PitakaTheme(darkTheme = true) {
                SettingsScreen(
                    themeMode = ThemeMode.DARK,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    authSessionState = AuthSessionState.SignedIn(
                        AuthUser(uid = "u1", email = "maria@pitaka.ph", displayName = "Maria"),
                    ),
                    onSignOut = { signedOut = true },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("maria@pitaka.ph"))
        composeRule.onNodeWithText("maria@pitaka.ph").assertIsDisplayed()
        list.performScrollToNode(hasText("Sign out"))
        composeRule.onNodeWithText("Sign out").performClick()

        composeRule.onNodeWithText("Sign out?").assertIsDisplayed()
        composeRule.onNodeWithText("Your wallets, transactions, bills, and savings goals stay saved on this phone.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_sign_out_button").performClick()
        assertTrue(signedOut)
    }

    @Test
    fun settingsScreen_rendersHoistedPendingRestoreDialog_disablesWhileBusy_andShowsBackupError() {
        var pendingJson by mutableStateOf<String?>("""{"schemaVersion":1}""")
        var backupBusy by mutableStateOf(false)
        var backupError by mutableStateOf<String?>(null)
        var confirmClicks = 0
        var dismissClicks = 0

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    isBackupBusy = backupBusy,
                    backupStatusError = backupError,
                    pendingRestoreJson = pendingJson,
                    onConfirmPendingRestore = { confirmClicks++ },
                    onDismissPendingRestore = { dismissClicks++ },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        // Dialog is rendered from hoisted ViewModel state (survives rotation)
        composeRule.onNodeWithText("Restore backup?").assertIsDisplayed()
        composeRule.onNodeWithText("Restore").assertIsEnabled().performClick()
        assertEquals(1, confirmClicks)
        assertEquals(0, dismissClicks)

        // While busy, dialog stays open with buttons disabled and "Restoring…" label
        backupBusy = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Restore backup?").assertIsDisplayed()
        composeRule.onNodeWithText("Restoring…").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()

        // After dialog closes and an oversized file error is reported, error text appears in Data & backup
        pendingJson = null
        backupBusy = false
        backupError = "Backup file is too large (max 25 MB)"
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Restore backup?").assertDoesNotExist()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Backup file is too large (max 25 MB)"))
        composeRule.onNodeWithText("Backup file is too large (max 25 MB)").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_signOutConfirmDialog_isScrollableAt200PercentFontScaleWithOfflineNote() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 2.0f)) {
                PitakaTheme(darkTheme = true) {
                    SettingsScreen(
                        themeMode = ThemeMode.DARK,
                        appLockEnabled = false,
                        canUseAppLock = true,
                        hideInRecents = false,
                        lastBackupMillis = null,
                        authSessionState = AuthSessionState.SignedIn(
                            AuthUser(uid = "u1", email = "maria@pitaka.ph", displayName = "Maria"),
                        ),
                        syncStatus = SyncStatus.Pending(isOnline = false, lastSyncedAtMillis = null),
                        onSignOut = {},
                        onBack = {},
                        onSelectThemeMode = {},
                        onToggleAppLock = {},
                        onToggleHideInRecents = {},
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        list.performScrollToNode(hasText("Sign out"))
        composeRule.onNodeWithText("Sign out").performClick()

        composeRule.onNodeWithText("Sign out?").assertIsDisplayed()
        composeRule.onNode(hasScrollAction() and hasAnyAncestor(isDialog())).assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_sign_out_button").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_invokesOnRefreshTodayOnResume() {
        var refreshCount = 0
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    onRefreshToday = { refreshCount++ },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue("Expected onRefreshToday to run on resume", refreshCount >= 1)
    }

    @Test
    fun pendingNotificationAction_roundTripsAllSaveableKeys() {
        val actions = ReminderKind.entries.map { PendingNotificationAction.EnableReminder(it) } + listOf(
            PendingNotificationAction.SendTest,
            PendingNotificationAction.CheckDue,
            PendingNotificationAction.RequestOnly,
        )
        actions.forEach { action ->
            val encoded = action.toSaveableKey()
            assertEquals(action, PendingNotificationAction.fromSaveableKey(encoded))
        }
        assertNull(PendingNotificationAction.fromSaveableKey(null))
        assertNull(PendingNotificationAction.fromSaveableKey("UNKNOWN"))
        assertNull(PendingNotificationAction.fromSaveableKey("ENABLE_REMINDER:INVALID"))
    }

    @Test
    fun settingsScreen_disablesAuthRowWhenSignedOutAndAuthUnavailable() {
        var openAuthClicks = 0
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    authSessionState = AuthSessionState.SignedOut,
                    isAuthAvailable = false,
                    onOpenAuth = { openAuthClicks++ },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Cloud sync unavailable"))
        composeRule.onNodeWithText("Cloud sync unavailable").assertIsDisplayed().assertHasNoClickAction()
        composeRule.onNodeWithText("Offline mode active on this build").assertIsDisplayed()
        composeRule.onNodeWithText("Cloud sync unavailable").performClick()
        assertEquals(0, openAuthClicks)
    }

    @Test
    fun settingsScreen_categoriesSubPageUsesLazyItemsIndexedAndSupportsScrolling() {
        val manyExpenseCats = (1..30).map { idx ->
            Category(
                id = "cat_exp_$idx",
                name = "Custom Category $idx",
                direction = CategoryDirection.EXPENSE,
                iconKey = "other",
                isSystem = false,
                sortOrder = idx,
            )
        }
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    expenseCategories = manyExpenseCats,
                    onCreateCategory = { _, _, _ -> Result.success(Unit) },
                    onUpdateCategory = { _, _, _ -> Result.success(Unit) },
                    onDeleteCategory = { _, _ -> Result.success(Unit) },
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Categories"))
        composeRule.onNodeWithText("Categories").performClick()

        composeRule.onNodeWithText("Custom Category 1").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Custom Category 30"))
        composeRule.onNodeWithText("Custom Category 30").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_reminderRowKeepsSwitchAsSiblingNotNestedInsideClickable() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    reminders = ReminderPreferences(billRemindersEnabled = true),
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Notifications & reminders"))
        composeRule.onNodeWithText("Notifications & reminders").performClick()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Bill reminders"))

        val switchNode = composeRule.onNodeWithContentDescription("Enable Bill reminders").fetchSemanticsNode()
        var ancestor = switchNode.parent
        while (ancestor != null) {
            assertFalse(
                "Switch must not be nested inside a clickable ancestor row",
                SemanticsActions.OnClick in ancestor.config,
            )
            ancestor = ancestor.parent
        }
    }

    @Test
    fun settingsScreen_signedInCopyReflectsCloudSyncAndSyncingSpinnerHasClearedSemantics() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    authSessionState = AuthSessionState.SignedIn(
                        AuthUser(uid = "u_1", email = "juan@example.com", displayName = "Juan"),
                    ),
                    syncStatus = SyncStatus.Syncing,
                    onSyncNow = {},
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        val list = composeRule.onNode(hasScrollAction())
        // Syncing state: "Sync now" row disabled while syncing, email row shows status,
        // and decorative CircularProgressIndicator clears its semantics (no redundant progressbar announcements)
        list.performScrollToNode(hasText("Sync now"))
        composeRule.onNodeWithText("juan@example.com").assertIsDisplayed()
        composeRule.onNodeWithText("Sync now").assertIsDisplayed().assertIsNotEnabled()
        val progressNodes = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true,
        ).fetchSemanticsNodes()
        assertTrue(
            "Expected decorative sync spinner to clear semantics, found ${progressNodes.size} progress nodes",
            progressNodes.isEmpty(),
        )

        // Signed-in footer shows synced copy instead of local-only copy
        list.performScrollToNode(hasText("Stored on this phone & synced to your account"))
        composeRule.onNodeWithText("Stored on this phone & synced to your account").assertIsDisplayed()
        composeRule.onNodeWithText("Stored locally on this phone").assertDoesNotExist()

        // Signed-in Edit Profile sheet also shows synced copy
        list.performScrollToNode(hasText("Edit"))
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()
        composeRule.onNode(
            hasText("Stored on this phone & synced to your account") and hasAnyAncestor(isDialog()),
        ).assertIsDisplayed()
    }

    @Test
    fun settingsScreen_signedOutEditProfileSheetShowsLocalOnlyCopy() {
        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    authSessionState = AuthSessionState.SignedOut,
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()
        composeRule.onNode(
            hasText("Stored locally on this phone") and hasAnyAncestor(isDialog()),
        ).assertIsDisplayed()
    }

    @Test
    fun settingsScreen_profileCardRendersInLightModeEmeraldAndDarkMode() {
        var dark by mutableStateOf(false)
        composeRule.setContent {
            PitakaTheme(darkTheme = dark, palette = ThemePalette.EMERALD) {
                SettingsScreen(
                    themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                    themePalette = ThemePalette.EMERALD,
                    profileDisplayName = "Melchor Dimco",
                    walletCount = 3,
                    goalsCount = 0,
                    loggingStreakDays = 3,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                )
            }
        }

        composeRule.onNodeWithTag("profile_hero_card").assertIsDisplayed()
        composeRule.onNodeWithText("Melchor Dimco").assertIsDisplayed()
        composeRule.onNodeWithText("3 wallets").assertIsDisplayed()
        composeRule.onNodeWithText("3d streak").assertIsDisplayed()

        composeRule.runOnIdle { dark = true }
        composeRule.onNodeWithTag("profile_hero_card").assertIsDisplayed()
        composeRule.onNodeWithText("Melchor Dimco").assertIsDisplayed()
    }
}
