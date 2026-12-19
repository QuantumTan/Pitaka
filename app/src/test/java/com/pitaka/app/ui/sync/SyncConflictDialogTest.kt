package com.pitaka.app.ui.sync

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.AuthUser
import com.pitaka.app.domain.model.SyncConflictResolution
import com.pitaka.app.domain.model.SyncConflictSummary
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.settings.SettingsScreen
import com.pitaka.app.ui.theme.PitakaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SyncConflictDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun syncConflictDialogDisplaysCountsAndEmitsSelectedResolution() {
        var chosen: SyncConflictResolution? = null
        val conflict = SyncConflictSummary(
            accountEmail = "maria@pitaka.ph",
            localWalletCount = 3,
            localTransactionCount = 12,
            remoteWalletCount = 4,
            remoteTransactionCount = 45,
            remoteUpdatedAtMillis = 1_750_000_000_000L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SyncConflictDialog(
                    conflict = conflict,
                    isResolving = false,
                    onResolve = { chosen = it },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Cloud data found").assertIsDisplayed()
        composeRule.onNodeWithText("3 wallets").assertIsDisplayed()
        composeRule.onNodeWithText("12 transactions").assertIsDisplayed()
        composeRule.onNodeWithText("4 wallets").assertIsDisplayed()
        composeRule.onNodeWithText("45 transactions").assertIsDisplayed()

        composeRule.onNodeWithTag("sync_conflict_merge").performClick()
        assertEquals(SyncConflictResolution.MERGE_BOTH, chosen)

        composeRule.onNodeWithTag("sync_conflict_cloud").performClick()
        assertEquals(SyncConflictResolution.USE_CLOUD, chosen)

        composeRule.onNodeWithTag("sync_conflict_local").performClick()
        assertEquals(SyncConflictResolution.KEEP_LOCAL, chosen)
    }

    @Test
    fun emptyRemoteConflictDialogShowsStartFreshCopyAndHidesMergeOption() {
        var chosen: SyncConflictResolution? = null
        val conflict = SyncConflictSummary(
            accountEmail = "newuser@pitaka.ph",
            localWalletCount = 3,
            localTransactionCount = 12,
            remoteWalletCount = 0,
            remoteTransactionCount = 0,
            remoteUpdatedAtMillis = 0L,
        )

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SyncConflictDialog(
                    conflict = conflict,
                    isResolving = false,
                    onResolve = { chosen = it },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Existing data on this phone").assertIsDisplayed()
        composeRule.onNodeWithText("No cloud data yet").assertIsDisplayed()
        composeRule.onNodeWithText("Start fresh for this account").assertIsDisplayed()
        composeRule.onNodeWithText("Upload this phone's data").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_conflict_merge").assertDoesNotExist()

        composeRule.onNodeWithTag("sync_conflict_cloud").performClick()
        assertEquals(SyncConflictResolution.USE_CLOUD, chosen)

        composeRule.onNodeWithTag("sync_conflict_local").performClick()
        assertEquals(SyncConflictResolution.KEEP_LOCAL, chosen)
    }

    @Test
    fun settingsScreenShowsSyncStatusAndTriggersManualSync() {
        var manualSyncClicked = false

        composeRule.setContent {
            PitakaTheme(darkTheme = false) {
                SettingsScreen(
                    themeMode = ThemeMode.LIGHT,
                    appLockEnabled = false,
                    canUseAppLock = true,
                    hideInRecents = false,
                    lastBackupMillis = null,
                    authSessionState = AuthSessionState.SignedIn(
                        AuthUser(uid = "u1", email = "maria@pitaka.ph", displayName = "Maria"),
                    ),
                    syncStatus = SyncStatus.Pending(isOnline = false, lastSyncedAtMillis = null),
                    onSyncNow = { manualSyncClicked = true },
                    onSignOut = {},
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
        list.performScrollToNode(hasText("Sync now"))
        composeRule.onNodeWithText("Offline · Changes will sync automatically when connected")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Sync now").performClick()
        assertTrue(manualSyncClicked)
    }
}
