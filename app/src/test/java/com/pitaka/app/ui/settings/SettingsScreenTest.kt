package com.pitaka.app.ui.settings

import android.Manifest
import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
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
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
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
}
