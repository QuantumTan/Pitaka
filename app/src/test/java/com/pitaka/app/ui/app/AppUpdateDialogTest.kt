package com.pitaka.app.ui.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pitaka.app.data.update.UpdateErrorMapper
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AvailableUpdate
import com.pitaka.app.domain.model.UpdateErrorKind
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
    fun availableStateShowsUpdatePopupAndInvokesDownloadAndLater() {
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
        composeRule.onNodeWithText("Pitaka v0.2.0").assertIsDisplayed()
        composeRule.onNodeWithText("Current v0.1.0").assertIsDisplayed()
        composeRule.onNodeWithText("12.0 MB").assertIsDisplayed()
        composeRule.onNodeWithText("- Faster Quick Add\n- Fixed back navigation").assertIsDisplayed()
        composeRule.onNodeWithText("Download update").performClick()
        assertTrue(updated)
        composeRule.onNodeWithText("Later").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun downloadingStateShowsProgressMilestoneAndCancelAction() {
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
        composeRule.onNodeWithText("Pitaka v0.2.0").assertIsDisplayed()
        composeRule.onNodeWithText("50%").assertIsDisplayed()
        composeRule.onNodeWithText("6.0 MB of 12.0 MB").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Downloading update, 50 percent complete").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun persistentDialogTransitionsSmoothlyAcrossUpdatePhases() {
        var currentState by mutableStateOf<AppUpdateState>(
            AppUpdateState.Available(
                update = sampleUpdate,
                currentVersionName = "0.1.0",
                showDialog = true,
            ),
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = currentState,
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = {},
                    onRetry = {},
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Update available").assertIsDisplayed()

        composeRule.runOnIdle {
            currentState = AppUpdateState.Downloading(
                update = sampleUpdate,
                downloadedBytes = 3L * 1024L * 1024L,
                totalBytes = 12L * 1024L * 1024L,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Downloading update…").assertIsDisplayed()
        composeRule.onNodeWithText("25%").assertIsDisplayed()

        composeRule.runOnIdle {
            currentState = AppUpdateState.ReadyToInstall(
                update = sampleUpdate,
                apkFilePath = "/tmp/pitaka-update.apk",
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ready to install").assertIsDisplayed()
        composeRule.onNodeWithText("Install update").assertIsDisplayed()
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

    @Test
    fun installingStateShowsPreparingDialogAndCancelAction() {
        var cancelled = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.Installing(
                        update = sampleUpdate,
                        apkFilePath = "/tmp/pitaka-update.apk",
                    ),
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = {},
                    onRetry = {},
                    onDismissError = {},
                    onCancelInstall = { cancelled = true },
                )
            }
        }

        composeRule.onNodeWithText("Preparing update…").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun signatureMismatchErrorShowsBackupGuidanceAndOpenBackupCta() {
        var openedBackup = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.Error(
                        kind = UpdateErrorKind.SIGNATURE_MISMATCH,
                        title = "Can't install over this build",
                        message = "Installed Pitaka uses a different signing key.",
                        guidance = UpdateErrorMapper.BACKUP_AND_REINSTALL_GUIDANCE,
                        technicalDetail = "STATUS_FAILURE_CONFLICT",
                        update = sampleUpdate,
                    ),
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = {},
                    onRetry = {},
                    onDismissError = {},
                    onOpenBackup = { openedBackup = true },
                )
            }
        }

        composeRule.onNodeWithText("Can't install over this build").assertIsDisplayed()
        composeRule.onNodeWithText("Details: STATUS_FAILURE_CONFLICT").assertIsDisplayed()
        composeRule.onNodeWithText("Open backup").performClick()
        assertTrue(openedBackup)
    }

    @Test
    fun downloadErrorShowsDownloadAgainAction() {
        var retried = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                AppUpdateDialog(
                    state = AppUpdateState.Error(
                        kind = UpdateErrorKind.DOWNLOAD_INTERRUPTED,
                        title = "Download interrupted",
                        message = "Lost internet connection.",
                        update = sampleUpdate,
                    ),
                    onUpdateNow = {},
                    onLater = {},
                    onCancelDownload = {},
                    onOpenInstallPermissionSettings = {},
                    onInstallNow = {},
                    onRetry = { retried = true },
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithText("Download interrupted").assertIsDisplayed()
        composeRule.onNodeWithText("Download again").performClick()
        assertTrue(retried)
    }
}
