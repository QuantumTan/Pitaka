package com.pitaka.app.ui.app

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AppUpdateDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleUpdate = AvailableUpdate(
        versionName = "0.2.0",
        tagName = "v0.2.0",
        releaseNotes = "- Faster Quick Add\n- Fixed back navigation",
        apkDownloadUrl = "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/pitaka-v0.2.0.apk",
        apkSizeBytes = 12L * 1024L * 1024L,
        assetName = "pitaka-v0.2.0.apk",
    )

    @Test
    fun availableStateShowsUpdatePopupAndInvokesUpdateNowAndLater() {
        var updated = false
        var dismissed = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.Available(
                        update = sampleUpdate,
                        currentVersionName = "0.1.0",
                        showDialog = true,
                    ),
                    onUpdateNow = { updated = true },
                    onLater = { dismissed = true },
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = {},
                    onRetry = {},
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Update available").assertIsDisplayed()
        composeRule.onNodeWithText("v0.1.0 → v0.2.0 · 12.0 MB").assertIsDisplayed()
        composeRule.onNodeWithText("- Faster Quick Add\n- Fixed back navigation").assertIsDisplayed()
        composeRule.onNodeWithText("Update now").performClick()
        assertTrue(updated)
        composeRule.onNodeWithText("Later").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun downloadingStateShowsProgressAndCancelAction() {
        var cancelled = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.Downloading(
                        update = sampleUpdate,
                        downloadedBytes = 6L * 1024L * 1024L,
                        totalBytes = 12L * 1024L * 1024L,
                    ),
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = { cancelled = true },
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = {},
                    onRetry = {},
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Downloading update…").assertIsDisplayed()
        composeRule.onNodeWithText("50% · 6.0 MB / 12.0 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun needsInstallPermissionShowsGuidanceAndOpensSettings() {
        var openedSettings = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.NeedsInstallPermission(
                        update = sampleUpdate,
                        apkFilePath = "/tmp/pitaka-update.apk",
                    ),
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = { openedSettings = true },
                    onInstallNow = {},
                    onRetry = {},
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Allow app installs").assertIsDisplayed()
        composeRule.onNodeWithText("Open settings").performClick()
        assertTrue(openedSettings)
    }

    @Test
    fun readyToInstallShowsInstallAction() {
        var installed = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.ReadyToInstall(
                        update = sampleUpdate,
                        apkFilePath = "/tmp/pitaka-update.apk",
                    ),
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = { installed = true },
                    onRetry = {},
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Ready to install").assertIsDisplayed()
        composeRule.onNodeWithText("Install update").performClick()
        assertTrue(installed)
    }
}
