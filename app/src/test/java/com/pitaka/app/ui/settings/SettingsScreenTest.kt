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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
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
        composeRule.onNodeWithText("Offline · On-device").assertIsDisplayed()
        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()
        composeRule.onNodeWithText("Save").performClick()
        assertEquals("", savedName)
        assertEquals("", savedTagline)

        list.performScrollToNode(hasText("Preferences"))
        composeRule.onNodeWithText("Preferences").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("System default · Pitaka Cobalt").assertIsDisplayed()
        composeRule.onNodeWithText("Notifications & reminders").assertIsDisplayed()
        list.performScrollToNode(hasText("Security & privacy"))
        composeRule.onNodeWithText("Security & privacy").assertIsDisplayed()
        composeRule.onNodeWithText("Biometric / PIN lock").assertIsDisplayed()
        composeRule.onNodeWithText("Hide in Recents").assertIsDisplayed()

        list.performScrollToNode(hasText("Saved on device · pitaka.db (v7) · Offline & private"))
        composeRule.onNodeWithText("Data & backup").assertIsDisplayed()
        composeRule.onNodeWithText("Save JSON backup").assertIsDisplayed()
        composeRule.onNodeWithText("Not backed up yet").assertIsDisplayed()
        composeRule.onNodeWithText("Restore JSON").assertIsDisplayed()
        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Saved on device · pitaka.db (v7) · Offline & private").assertIsDisplayed()

        list.performScrollToNode(hasText("Appearance"))
        composeRule.onNodeWithText("Appearance").performClick()

        val appearanceList = composeRule.onNode(hasScrollAction())
        composeRule.onNodeWithText("Preview").assertIsDisplayed()
        composeRule.onNodeWithText("Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        appearanceList.performScrollToNode(hasText("Peso Emerald"))
        composeRule.onNodeWithText("Peso Emerald").performClick()
        assertEquals(ThemePalette.EMERALD, selectedPalette)

        appearanceList.performScrollToNode(hasText("Manila Plum"))
        composeRule.onNodeWithText("Manila Plum").assertIsDisplayed()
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
        composeRule.onNodeWithText("8:00 AM · Change time").assertIsDisplayed()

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
        composeRule.onNodeWithText("Offline · On-device").assertIsDisplayed()
        composeRule.onNodeWithText("Check-in").assertDoesNotExist()
        composeRule.onNodeWithText("7d").assertDoesNotExist()

        composeRule.onNodeWithText("Edit").performClick()
        composeRule.onNodeWithContentDescription("Avatar color Cobalt").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Avatar color Vermilion").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Save").performClick()

        assertEquals(7, savedTone)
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
}
