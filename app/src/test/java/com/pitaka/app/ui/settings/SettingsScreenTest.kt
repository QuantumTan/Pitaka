package com.pitaka.app.ui.settings

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsScreenDisplaysAppearancePrivacyBackupAndHandlesThemeSelection() {
        var selectedTheme = ThemeMode.SYSTEM

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = selectedTheme,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    onBack = {},
                    onSelectThemeMode = { selectedTheme = it },
                    onToggleAppLock = {},
                    onToggleHideInRecents = {},
                    onBuildBackupJson = { Result.success("{}") },
                    onRestoreBackupJson = { Result.success(Unit) },
                    onBuildCsvExport = { Result.success("") },
                    onNotify = {},
                )
            }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Biometric / PIN lock").assertIsDisplayed()
        composeRule.onNodeWithText("Hide in Recents").assertIsDisplayed()
        composeRule.onNodeWithText("Not backed up yet").assertIsDisplayed()
        composeRule.onNodeWithText("Save JSON backup").assertIsDisplayed()
        composeRule.onNodeWithText("Restore JSON").assertIsDisplayed()
        composeRule.onNodeWithText("Export CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Saved on device · pitaka.db (v1)").assertIsDisplayed()

        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)
    }
}
