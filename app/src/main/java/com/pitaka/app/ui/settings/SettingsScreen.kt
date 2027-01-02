package com.pitaka.app.ui.settings

import android.Manifest
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.FileNotFoundException
import java.io.OutputStream
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pitaka.app.BuildConfig
import com.pitaka.app.data.reminders.PitakaNotificationHelper
import com.pitaka.app.ui.app.LocalSuppressNextAppLock
import com.pitaka.app.domain.model.AppUpdateState
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.ReminderKind
import com.pitaka.app.domain.model.ReminderPreferences
import com.pitaka.app.domain.model.SyncStatus
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.domain.model.ThemePalette
import com.pitaka.app.domain.model.TransactionType
import com.pitaka.app.ui.components.CATEGORY_ICON_OPTIONS
import com.pitaka.app.ui.components.CategoryIcon
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.clearFocusOnDone
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.pitakaScreenContentPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.CategoryTone
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import com.pitaka.app.ui.theme.displayName
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val BackupDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val SyncDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
private val MemberSinceFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
private val AVATAR_COLOR_NAMES = listOf(
    "Cobalt",
    "Terracotta",
    "Peso green",
    "Hibiscus",
    "Indigo",
    "Sea teal",
    "Brass amber",
    "Vermilion",
)

private enum class SettingsSubPage {
    MAIN,
    APPEARANCE,
    NOTIFICATIONS,
    CATEGORIES,
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    appLockEnabled: Boolean,
    canUseAppLock: Boolean,
    hideInRecents: Boolean,
    lastBackupMillis: Long?,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleHideInRecents: (Boolean) -> Unit,
    onBuildBackupJson: suspend () -> Result<String> = { Result.failure(IllegalStateException("Backup unavailable")) },
    onRestoreBackupJson: suspend (String) -> Result<Unit> = { Result.failure(IllegalStateException("Restore unavailable")) },
    onBuildCsvExport: suspend () -> Result<String> = { Result.failure(IllegalStateException("CSV export unavailable")) },
    onNotify: (String) -> Unit = {},
    isBackupBusy: Boolean = false,
    backupStatusError: String? = null,
    pendingRestoreJson: String? = null,
    onSaveBackupJsonToUri: (ContentResolver, Uri) -> Unit = { _, _ -> },
    onLoadBackupForRestoreFromUri: (ContentResolver, Uri) -> Unit = { _, _ -> },
    onExportTransactionsCsvToUri: (ContentResolver, Uri) -> Unit = { _, _ -> },
    onConfirmPendingRestore: () -> Unit = {},
    onDismissPendingRestore: () -> Unit = {},
    themePalette: ThemePalette = ThemePalette.COBALT,
    onSelectThemePalette: (ThemePalette) -> Unit = {},
    billRemindersEnabled: Boolean = true,
    billReminderHour: Int = 8,
    onToggleBillReminders: (Boolean) -> Unit = {},
    onSelectBillReminderHour: (Int) -> Unit = {},
    reminders: ReminderPreferences = ReminderPreferences(
        billRemindersEnabled = billRemindersEnabled,
        billReminderHour = billReminderHour,
    ),
    onToggleReminder: (ReminderKind, Boolean) -> Unit = { kind, enabled ->
        if (kind == ReminderKind.BILLS) onToggleBillReminders(enabled)
    },
    onSelectReminderHour: (ReminderKind, Int) -> Unit = { kind, hour ->
        if (kind == ReminderKind.BILLS) onSelectBillReminderHour(hour)
    },
    onCheckRemindersNow: () -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onMarkBackupSaved: () -> Unit = {},
    showLoggingStreak: Boolean = true,
    onToggleShowLoggingStreak: (Boolean) -> Unit = {},
    profileDisplayName: String = "",
    profileTagline: String = "",
    profileAvatarToneIndex: Int = 0,
    memberSinceMillis: Long = 0L,
    walletCount: Int = 0,
    goalsCount: Int = 0,
    loggingStreakDays: Int = 0,
    expenseCategories: List<Category> = emptyList(),
    incomeCategories: List<Category> = emptyList(),
    onCreateCategory: (suspend (name: String, direction: CategoryDirection, iconKey: String) -> Result<Unit>)? = null,
    onUpdateCategory: (suspend (categoryId: String, name: String, iconKey: String) -> Result<Unit>)? = null,
    onDeleteCategory: (suspend (categoryId: String, categoryName: String) -> Result<Unit>)? = null,
    onUpdateProfile: (displayName: String, tagline: String, avatarToneIndex: Int) -> Unit = { _, _, _ -> },
    onOpenWallets: () -> Unit = {},
    onOpenSavings: () -> Unit = {},
    onOpenBudgets: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    appVersionName: String = BuildConfig.VERSION_NAME,
    updateState: AppUpdateState = AppUpdateState.Idle,
    onCheckForUpdates: (() -> Unit)? = null,
    authSessionState: AuthSessionState = AuthSessionState.SignedOut,
    isAuthAvailable: Boolean = true,
    onOpenAuth: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    syncStatus: SyncStatus = SyncStatus.SignedOut,
    onSyncNow: (() -> Unit)? = null,
    onResolveSyncConflict: (() -> Unit)? = null,
    onRefreshToday: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val suppressNextAppLock = LocalSuppressNextAppLock.current
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val saveableStateHolder = rememberSaveableStateHolder()
    val mainListState = rememberLazyListState()

    var activeSubPage by rememberSaveable { mutableStateOf(SettingsSubPage.MAIN) }
    var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var editingTimeReminderKindName by rememberSaveable { mutableStateOf<String?>(null) }

    val editingTimeReminder = remember(editingTimeReminderKindName, reminders) {
        val kind = editingTimeReminderKindName?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
            ?: return@remember null
        when (kind) {
            ReminderKind.BILLS -> ReminderTimePickerSpec(kind, "Bill reminder time", reminders.billReminderHour, DAILY_MORNING_PRESETS)
            ReminderKind.UTANG -> ReminderTimePickerSpec(kind, "Utang reminder time", reminders.utangReminderHour, DAILY_MORNING_PRESETS)
            ReminderKind.DAILY_NUDGE -> ReminderTimePickerSpec(kind, "Daily check-in time", reminders.dailyNudgeHour, DAILY_EVENING_PRESETS)
            ReminderKind.WEEKLY_RECAP -> ReminderTimePickerSpec(kind, "Weekly recap time", reminders.weeklyRecapHour, WEEKLY_SUNDAY_PRESETS)
            ReminderKind.SAVINGS_DEADLINE -> ReminderTimePickerSpec(kind, "Alkansya deadline time", reminders.savingsReminderHour, DAILY_MORNING_PRESETS)
            ReminderKind.CHALLENGE_JAR -> ReminderTimePickerSpec(kind, "Challenge deposit reminder", reminders.challengeReminderHour, DAILY_EVENING_PRESETS)
        }
    }

    val currentOnRefreshToday by rememberUpdatedState(onRefreshToday)
    var hasNotificationPermission by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
    }
    var notificationPermissionDenied by remember { mutableStateOf(false) }
    var pendingPermissionActionKey by rememberSaveable { mutableStateOf<String?>(null) }

    // Only intercept Back when on a nested sub-page; root PitakaApp handles exiting Profile.
    BackHandler(enabled = activeSubPage != SettingsSubPage.MAIN) {
        activeSubPage = SettingsSubPage.MAIN
    }

    LifecycleResumeEffect(Unit) {
        currentOnRefreshToday()
        val granted = PitakaNotificationHelper.canPostNotifications(context)
        hasNotificationPermission = granted
        if (granted) {
            notificationPermissionDenied = false
        }
        onPauseOrDispose {}
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
        val action = PendingNotificationAction.fromSaveableKey(pendingPermissionActionKey)
        pendingPermissionActionKey = null
        if (granted) {
            notificationPermissionDenied = false
            when (action) {
                is PendingNotificationAction.EnableReminder -> onToggleReminder(action.kind, true)
                PendingNotificationAction.SendTest -> onSendTestNotification()
                PendingNotificationAction.CheckDue -> onCheckRemindersNow()
                PendingNotificationAction.RequestOnly, null -> Unit
            }
        } else {
            notificationPermissionDenied = true
            if (action is PendingNotificationAction.EnableReminder) {
                onToggleReminder(action.kind, false)
            }
        }
    }

    fun ensureNotificationPermissionThen(action: PendingNotificationAction, onReady: () -> Unit) {
        val grantedNow = PitakaNotificationHelper.canPostNotifications(context)
        hasNotificationPermission = grantedNow
        if (grantedNow || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionDenied = false
            onReady()
        } else {
            pendingPermissionActionKey = action.toSaveableKey()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onSaveBackupJsonToUri(context.contentResolver, uri)
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onLoadBackupForRestoreFromUri(context.contentResolver, uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onExportTransactionsCsvToUri(context.contentResolver, uri)
    }

    val switchColors = SwitchDefaults.colors(
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedTrackColor = extended.control,
        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
    )

    val listContentPadding = pitakaScreenContentPadding(
        includeSystemBars = true,
        topExtra = 8.dp,
        bottomExtra = 32.dp,
    )

    val showPermissionBanner = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !hasNotificationPermission &&
        (reminders.anyEnabled || notificationPermissionDenied)

    AnimatedContent(
        targetState = activeSubPage,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val enteringSub = targetState != SettingsSubPage.MAIN
                val enter = slideInHorizontally(
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                    initialOffsetX = { full ->
                        if (enteringSub) (full * 0.08f).roundToInt() else -(full * 0.04f).roundToInt()
                    },
                ) + fadeIn(tween(120))
                val exit = slideOutHorizontally(
                    animationSpec = tween(100, easing = FastOutSlowInEasing),
                    targetOffsetX = { full ->
                        if (enteringSub) -(full * 0.04f).roundToInt() else (full * 0.08f).roundToInt()
                    },
                ) + fadeOut(tween(90))
                enter togetherWith exit
            }
        },
        label = "settingsSubPageTransition",
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) { page ->
        saveableStateHolder.SaveableStateProvider("settings_${page.name}") {
            when (page) {
                SettingsSubPage.MAIN -> {
                    MainSettingsPage(
                        listState = mainListState,
                        themeMode = themeMode,
                    themePalette = themePalette,
                    appLockEnabled = appLockEnabled,
                    canUseAppLock = canUseAppLock,
                    hideInRecents = hideInRecents,
                    lastBackupMillis = lastBackupMillis,
                    reminders = reminders,
                    showLoggingStreak = showLoggingStreak,
                    profileDisplayName = profileDisplayName,
                    profileTagline = profileTagline,
                    profileAvatarToneIndex = profileAvatarToneIndex,
                    memberSinceMillis = memberSinceMillis,
                    walletCount = walletCount,
                    goalsCount = goalsCount,
                    loggingStreakDays = loggingStreakDays,
                    showPermissionBanner = showPermissionBanner,
                    isBusy = isBackupBusy,
                    statusError = backupStatusError,
                    switchColors = switchColors,
                    contentPadding = listContentPadding,
                    onBack = onBack,
                    onOpenEditProfile = { showEditProfileDialog = true },
                    onOpenWallets = onOpenWallets,
                    onOpenSavings = onOpenSavings,
                    onOpenBudgets = onOpenBudgets,
                    onOpenRoutines = onOpenRoutines,
                    onOpenAppearance = { activeSubPage = SettingsSubPage.APPEARANCE },
                    onOpenNotifications = { activeSubPage = SettingsSubPage.NOTIFICATIONS },
                    categoriesCount = expenseCategories.size + incomeCategories.size,
                    onOpenCategories = if (onCreateCategory != null) {
                        { activeSubPage = SettingsSubPage.CATEGORIES }
                    } else null,
                    onToggleShowLoggingStreak = onToggleShowLoggingStreak,
                    onToggleAppLock = { enable ->
                        if (!enable || canUseAppLock) {
                            onToggleAppLock(enable)
                        }
                    },
                    onToggleHideInRecents = onToggleHideInRecents,
                    onSaveJsonBackup = {
                        val today = LocalDate.now().toString()
                        suppressNextAppLock()
                        saveJsonLauncher.launch("pitaka-backup-$today.json")
                    },
                    onRestoreJsonBackup = {
                        suppressNextAppLock()
                        openJsonLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onExportCsv = {
                        val today = LocalDate.now().toString()
                        suppressNextAppLock()
                        exportCsvLauncher.launch("pitaka-transactions-$today.csv")
                    },
                    appVersionName = appVersionName,
                    updateState = updateState,
                    onCheckForUpdates = onCheckForUpdates,
                    authSessionState = authSessionState,
                    isAuthAvailable = isAuthAvailable,
                    onOpenAuth = onOpenAuth,
                    onRequestSignOut = if (onSignOut != null) {
                        { showSignOutConfirmDialog = true }
                    } else null,
                    syncStatus = syncStatus,
                    onSyncNow = onSyncNow,
                    onResolveSyncConflict = onResolveSyncConflict,
                )
            }

            SettingsSubPage.APPEARANCE -> {
                AppearanceSettingsPage(
                    themeMode = themeMode,
                    themePalette = themePalette,
                    reducedMotion = reducedMotion,
                    contentPadding = listContentPadding,
                    onBack = { activeSubPage = SettingsSubPage.MAIN },
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectThemePalette = onSelectThemePalette,
                )
            }

            SettingsSubPage.NOTIFICATIONS -> {
                NotificationsSettingsPage(
                    reminders = reminders,
                    showPermissionBanner = showPermissionBanner,
                    notificationPermissionDenied = notificationPermissionDenied,
                    switchColors = switchColors,
                    contentPadding = listContentPadding,
                    onBack = { activeSubPage = SettingsSubPage.MAIN },
                    onRequestPermission = {
                        ensureNotificationPermissionThen(PendingNotificationAction.RequestOnly) {}
                    },
                    onOpenSystemSettings = {
                        val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                        runCatching { context.startActivity(settingsIntent) }
                    },
                    onToggleReminder = { kind, enable ->
                        if (!enable) {
                            onToggleReminder(kind, false)
                        } else {
                            ensureNotificationPermissionThen(PendingNotificationAction.EnableReminder(kind)) {
                                onToggleReminder(kind, true)
                            }
                        }
                    },
                    onPickReminderTime = { spec -> editingTimeReminderKindName = spec.kind.name },
                    onCheckRemindersNow = {
                        ensureNotificationPermissionThen(PendingNotificationAction.CheckDue) {
                            onCheckRemindersNow()
                        }
                    },
                    onSendTestNotification = {
                        ensureNotificationPermissionThen(PendingNotificationAction.SendTest) {
                            onSendTestNotification()
                        }
                    },
                )
            }

            SettingsSubPage.CATEGORIES -> {
                CategoriesSettingsPage(
                    expenseCategories = expenseCategories,
                    incomeCategories = incomeCategories,
                    reducedMotion = reducedMotion,
                    contentPadding = listContentPadding,
                    onBack = { activeSubPage = SettingsSubPage.MAIN },
                    onCreateCategory = { name, direction, iconKey ->
                        onCreateCategory?.invoke(name, direction, iconKey)
                            ?: Result.failure(IllegalStateException("Unavailable"))
                    },
                    onUpdateCategory = { categoryId, name, iconKey ->
                        onUpdateCategory?.invoke(categoryId, name, iconKey)
                            ?: Result.failure(IllegalStateException("Unavailable"))
                    },
                        onDeleteCategory = { categoryId, categoryName ->
                            onDeleteCategory?.invoke(categoryId, categoryName)
                                ?: Result.failure(IllegalStateException("Unavailable"))
                        },
                    )
                }
            }
        }
    }

    if (showEditProfileDialog) {
        EditProfileSheet(
            currentName = profileDisplayName,
            currentTagline = profileTagline,
            currentToneIndex = profileAvatarToneIndex,
            authSessionState = authSessionState,
            onSave = { name, tagline, toneIndex ->
                onUpdateProfile(name, tagline, toneIndex)
                showEditProfileDialog = false
            },
            onDismiss = { showEditProfileDialog = false },
        )
    }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Sign out?", style = MaterialTheme.typography.titleLarge) },
            text = {
                val pendingOfflineNote = if (syncStatus is SyncStatus.Pending && !syncStatus.isOnline) {
                    " You have offline changes that haven't synced yet — they will stay saved on this phone."
                } else {
                    ""
                }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Your wallets, transactions, bills, and savings goals stay saved on this phone.$pendingOfflineNote",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirmDialog = false
                        onSignOut?.invoke()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_sign_out_button"),
                ) {
                    Text("Sign out")
                }
            },
        )
    }

    editingTimeReminder?.let { spec ->
        ReminderTimePickerDialog(
            title = spec.title,
            selectedHour = spec.selectedHour,
            presets = spec.presets,
            onSelectHour = { hour ->
                onSelectReminderHour(spec.kind, hour)
                editingTimeReminderKindName = null
            },
            onDismiss = { editingTimeReminderKindName = null },
        )
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { if (!isBackupBusy) onDismissPendingRestore() },
            shape = MaterialTheme.shapes.large,
            properties = DialogProperties(
                dismissOnBackPress = !isBackupBusy,
                dismissOnClickOutside = !isBackupBusy,
            ),
            title = { Text("Restore backup?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Replaces current data on this phone with the backup file.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBackupBusy,
                    onClick = onDismissPendingRestore,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBackupBusy,
                    onClick = onConfirmPendingRestore,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (isBackupBusy) "Restoring…" else "Restore", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainSettingsPage(
    listState: LazyListState,
    themeMode: ThemeMode,
    themePalette: ThemePalette,
    appLockEnabled: Boolean,
    canUseAppLock: Boolean,
    hideInRecents: Boolean,
    lastBackupMillis: Long?,
    reminders: ReminderPreferences,
    showLoggingStreak: Boolean,
    profileDisplayName: String,
    profileTagline: String,
    profileAvatarToneIndex: Int,
    memberSinceMillis: Long,
    walletCount: Int,
    goalsCount: Int,
    loggingStreakDays: Int,
    showPermissionBanner: Boolean,
    isBusy: Boolean,
    statusError: String?,
    switchColors: SwitchColors,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenNotifications: () -> Unit,
    categoriesCount: Int = 0,
    onOpenCategories: (() -> Unit)? = null,
    onToggleShowLoggingStreak: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleHideInRecents: (Boolean) -> Unit,
    onSaveJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onExportCsv: () -> Unit,
    appVersionName: String = BuildConfig.VERSION_NAME,
    updateState: AppUpdateState = AppUpdateState.Idle,
    onCheckForUpdates: (() -> Unit)? = null,
    authSessionState: AuthSessionState = AuthSessionState.SignedOut,
    isAuthAvailable: Boolean = true,
    onOpenAuth: (() -> Unit)? = null,
    onRequestSignOut: (() -> Unit)? = null,
    syncStatus: SyncStatus = SyncStatus.SignedOut,
    onSyncNow: (() -> Unit)? = null,
    onResolveSyncConflict: (() -> Unit)? = null,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val activeReminderCount = countActiveReminders(reminders)
    val remindersSubtitle = when {
        showPermissionBanner -> "Permission needed to send reminders"
        activeReminderCount == 0 -> "All reminders off"
        else -> "$activeReminderCount of 6 active"
    }
    val lastBackupLabel = remember(lastBackupMillis) {
        lastBackupMillis?.let {
            val date = Instant.ofEpochMilli(it)
                .atZone(ZoneId.systemDefault())
                .format(BackupDateFormatter)
            "Last backup: $date"
        } ?: "Not backed up yet"
    }
    val memberSinceLabel = remember(memberSinceMillis) {
        if (memberSinceMillis > 0L) {
            Instant.ofEpochMilli(memberSinceMillis)
                .atZone(ZoneId.systemDefault())
                .format(MemberSinceFormatter)
        } else {
            null
        }
    }
    val displayTitle = profileDisplayName.ifBlank { "My Pitaka" }
    val displaySubtitle = profileTagline.ifBlank { DEFAULT_PROFILE_SUBTITLE }
    val initials = remember(profileDisplayName) { computeInitials(profileDisplayName) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = contentPadding,
    ) {
        item(key = "settings_title", contentType = "header") {
            ScreenTitle(
                title = "Profile",
                onBack = onBack,
            )
            Spacer(modifier = Modifier.height(12.dp))
            val extended = PitakaThemeDefaults.colors
            val avatarTone = extended.categoryTone(profileAvatarToneIndex)
            val card = extended.overviewCard
            val onCard = MaterialTheme.colorScheme.onSurface
            val onCardMuted = MaterialTheme.colorScheme.onSurfaceVariant
            val subtleRule = extended.divider
            val spineColor = MaterialTheme.colorScheme.primary.copy(
                alpha = if (extended.isDark) 0.28f else 0.22f,
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = card.surface,
                border = BorderStroke(1.dp, card.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_hero_card"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .passbookSpineCraft(stitchColor = spineColor)
                            .padding(start = 24.dp, end = 16.dp, top = 18.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val editProfileButton: @Composable () -> Unit = {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = "Edit profile",
                                        onClick = onOpenEditProfile,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = extended.control,
                                    border = BorderStroke(1.dp, subtleRule),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = null,
                                            tint = onCard,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Edit",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = onCard,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }

                        if (largeFont) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ProfileAvatarBadge(
                                        initials = initials,
                                        tone = avatarTone,
                                        isDark = extended.isDark,
                                        onDarkHero = false,
                                        size = 52.dp,
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = onCard,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = displaySubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onCardMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (memberSinceLabel != null) {
                                            Text(
                                                text = "Since $memberSinceLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = onCardMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                editProfileButton()
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProfileAvatarBadge(
                                    initials = initials,
                                    tone = avatarTone,
                                    isDark = extended.isDark,
                                    onDarkHero = false,
                                    size = 52.dp,
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = onCard,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = displaySubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = onCardMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (memberSinceLabel != null) {
                                        Text(
                                            text = "Since $memberSinceLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onCardMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                editProfileButton()
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(subtleRule),
                    )

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(card.footerSurface)
                            .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        PassbookSummaryPill(
                            text = if (walletCount == 1) "1 wallet" else "$walletCount wallets",
                            contentColor = onCard,
                            containerColor = card.surface,
                            borderColor = card.border,
                            onClickLabel = "Open wallets",
                            onClick = onOpenWallets,
                        )
                        PassbookSummaryPill(
                            text = if (goalsCount == 1) "1 goal" else "$goalsCount goals",
                            contentColor = onCard,
                            containerColor = card.surface,
                            borderColor = card.border,
                            onClickLabel = "Open savings goals",
                            onClick = onOpenSavings,
                        )
                        if (showLoggingStreak && loggingStreakDays > 0) {
                            PassbookSummaryPill(
                                text = "${loggingStreakDays}d streak",
                                contentColor = extended.positive,
                                containerColor = extended.positiveContainer,
                                borderColor = extended.positive.copy(alpha = 0.24f),
                                leadingIcon = Icons.Outlined.EventAvailable,
                                onClickLabel = null,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }

        if (onOpenAuth != null || authSessionState is AuthSessionState.SignedIn) {
            item(key = "account_section", contentType = "account") {
                Spacer(modifier = Modifier.height(20.dp))
                SectionHeader(title = "Account & Cloud Sync")
                SettingsSectionCard {
                    when (authSessionState) {
                        is AuthSessionState.SignedIn -> {
                            val syncSubtitle = remember(syncStatus) {
                                formatSyncStatusSubtitle(syncStatus)
                            }
                            val syncLeadingIcon = when (syncStatus) {
                                is SyncStatus.Synced -> Icons.Outlined.CloudDone
                                SyncStatus.Syncing -> Icons.Outlined.CloudSync
                                is SyncStatus.Pending -> if (syncStatus.isOnline) Icons.Outlined.CloudSync else Icons.Outlined.CloudOff
                                is SyncStatus.Idle -> if (syncStatus.isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff
                                is SyncStatus.NeedsConflictResolution,
                                is SyncStatus.Error -> Icons.Outlined.SyncProblem
                                SyncStatus.Unavailable,
                                SyncStatus.SignedOut -> Icons.Outlined.AccountCircle
                            }
                            PitakaListRow(
                                title = authSessionState.user.email.ifBlank { "Signed in" },
                                subtitle = syncSubtitle,
                                leading = { SettingsLeadingIcon(syncLeadingIcon) },
                                onClick = if (syncStatus is SyncStatus.NeedsConflictResolution && onResolveSyncConflict != null) {
                                    onResolveSyncConflict
                                } else null,
                            )
                            if (syncStatus is SyncStatus.NeedsConflictResolution && onResolveSyncConflict != null) {
                                PitakaDivider(startIndent = 48.dp)
                                PitakaListRow(
                                    title = "Resolve sync conflict",
                                    subtitle = "Choose how to combine local and cloud data",
                                    leading = { SettingsLeadingIcon(Icons.Outlined.SyncProblem) },
                                    trailing = { SettingsChevron() },
                                    onClick = onResolveSyncConflict,
                                )
                            } else if (onSyncNow != null && syncStatus !is SyncStatus.Unavailable) {
                                PitakaDivider(startIndent = 48.dp)
                                val syncNowSubtitle = when (syncStatus) {
                                    SyncStatus.Syncing -> "Syncing your ledger…"
                                    is SyncStatus.Pending -> if (syncStatus.isOnline) {
                                        "Pending changes · Auto-syncing shortly"
                                    } else {
                                        "Offline · Will sync automatically when connected"
                                    }
                                    is SyncStatus.Error -> "Tap to retry sync now"
                                    is SyncStatus.Idle -> if (syncStatus.isOnline) {
                                        "Auto-syncs whenever you're online"
                                    } else {
                                        "Offline · Auto-syncs when connected"
                                    }
                                    else -> "Auto-syncs whenever you're online"
                                }
                                PitakaListRow(
                                    title = "Sync now",
                                    subtitle = syncNowSubtitle,
                                    leading = { SettingsLeadingIcon(Icons.Outlined.Sync) },
                                    trailing = if (syncStatus is SyncStatus.Syncing) {
                                        {
                                            CircularProgressIndicator(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clearAndSetSemantics {},
                                                strokeWidth = 2.dp,
                                            )
                                        }
                                    } else {
                                        { SettingsChevron() }
                                    },
                                    enabled = syncStatus !is SyncStatus.Syncing,
                                    onClick = onSyncNow,
                                )
                            }
                            if (onRequestSignOut != null) {
                                PitakaDivider(startIndent = 48.dp)
                                PitakaListRow(
                                    title = "Sign out",
                                    subtitle = "Keep using Pitaka offline without removing data",
                                    leading = {
                                        SettingsLeadingIcon(
                                            icon = Icons.AutoMirrored.Outlined.Logout,
                                            style = SettingsIconStyle.NEUTRAL,
                                        )
                                    },
                                    trailing = { SettingsChevron() },
                                    onClick = onRequestSignOut,
                                )
                            }
                        }

                        AuthSessionState.SignedOut -> {
                            PitakaListRow(
                                title = if (isAuthAvailable) "Sign in or create account" else "Cloud sync unavailable",
                                subtitle = if (isAuthAvailable) {
                                    "Sign in to automatically sync your ledger whenever you're online."
                                } else {
                                    "Offline mode active on this build"
                                },
                                leading = { SettingsLeadingIcon(Icons.Outlined.AccountCircle) },
                                trailing = if (isAuthAvailable) {
                                    { SettingsChevron() }
                                } else null,
                                enabled = isAuthAvailable,
                                onClick = if (isAuthAvailable) onOpenAuth else null,
                            )
                        }
                    }
                }
            }
        }

        item(key = "preferences_section", contentType = "preferences") {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(title = "Preferences")
            SettingsSectionCard {
                PitakaListRow(
                    title = "Appearance",
                    subtitle = "${themeModeLabel(themeMode)}, ${themePalette.displayName()}",
                    leading = { SettingsLeadingIcon(Icons.Outlined.DarkMode) },
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            SettingsChevron()
                        }
                    },
                    onClick = onOpenAppearance,
                )
                PitakaDivider(startIndent = 48.dp)
                PitakaListRow(
                    title = "Notifications & reminders",
                    subtitle = remindersSubtitle,
                    subtitleColor = if (showPermissionBanner) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    leading = {
                        SettingsLeadingIcon(
                            icon = Icons.Outlined.Notifications,
                            style = if (showPermissionBanner) {
                                SettingsIconStyle.NEGATIVE
                            } else {
                                SettingsIconStyle.NEUTRAL
                            },
                        )
                    },
                    trailing = { SettingsChevron() },
                    onClick = onOpenNotifications,
                )
                if (onOpenCategories != null) {
                    PitakaDivider(startIndent = 48.dp)
                    PitakaListRow(
                        title = "Categories",
                        subtitle = if (categoriesCount > 0) "$categoriesCount active" else "Add, rename, or remove",
                        leading = { SettingsLeadingIcon(Icons.Outlined.Category) },
                        trailing = { SettingsChevron() },
                        onClick = onOpenCategories,
                    )
                }
                PitakaDivider(startIndent = 48.dp)
                SettingsSwitchRow(
                    icon = Icons.Outlined.EventAvailable,
                    title = "Logging check-in streak",
                    subtitle = "Show daily check-in count on Home",
                    checked = showLoggingStreak,
                    switchColors = switchColors,
                    onCheckedChange = onToggleShowLoggingStreak,
                )
            }
        }

        item(key = "privacy_section", contentType = "privacy") {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(title = "Security & privacy")
            SettingsSectionCard {
                val lockAvailable = canUseAppLock || appLockEnabled
                SettingsSwitchRow(
                    icon = Icons.Outlined.Lock,
                    title = "Biometric / PIN lock",
                    subtitle = if (lockAvailable) {
                        "Require unlock when opening Pitaka"
                    } else {
                        "Set a phone PIN or fingerprint in device settings first"
                    },
                    checked = appLockEnabled,
                    enabled = lockAvailable,
                    switchColors = switchColors,
                    onCheckedChange = onToggleAppLock,
                )

                PitakaDivider(startIndent = 48.dp)

                SettingsSwitchRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Hide in Recents",
                    subtitle = "Mask balances in app switcher",
                    checked = hideInRecents,
                    switchColors = switchColors,
                    onCheckedChange = onToggleHideInRecents,
                )
            }
        }

        item(key = "backup_section", contentType = "backup") {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeader(title = "Data & backup", modifier = Modifier.weight(1f))
                if (isBusy) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Working…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            SettingsSectionCard {
                PitakaListRow(
                    title = "Save JSON backup",
                    subtitle = lastBackupLabel,
                    leading = { SettingsLeadingIcon(Icons.Outlined.SaveAlt) },
                    trailing = { SettingsChevron() },
                    enabled = !isBusy,
                    onClick = onSaveJsonBackup,
                )
                PitakaDivider(startIndent = 48.dp)
                PitakaListRow(
                    title = "Restore JSON",
                    subtitle = "Replace data from a saved backup file",
                    leading = { SettingsLeadingIcon(Icons.Outlined.Restore) },
                    trailing = { SettingsChevron() },
                    enabled = !isBusy,
                    onClick = onRestoreJsonBackup,
                )
                PitakaDivider(startIndent = 48.dp)
                PitakaListRow(
                    title = "Export CSV",
                    subtitle = "Save transactions as a spreadsheet",
                    leading = { SettingsLeadingIcon(Icons.Outlined.Description) },
                    trailing = { SettingsChevron() },
                    enabled = !isBusy,
                    onClick = onExportCsv,
                )
            }

            statusError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        if (onCheckForUpdates != null) {
            item(key = "app_updates_section", contentType = "app_updates") {
                val isCheckingUpdate = updateState is AppUpdateState.Checking && updateState.isManual
                val isUpdateBusy = isCheckingUpdate ||
                    updateState is AppUpdateState.Downloading ||
                    updateState is AppUpdateState.Installing
                val updateSubtitle = when (updateState) {
                    is AppUpdateState.Checking -> if (updateState.isManual) "Checking for updates…" else "Current version v$appVersionName"
                    is AppUpdateState.Available -> "Version ${updateState.update.versionName} available"
                    is AppUpdateState.Downloading -> "Downloading v${updateState.update.versionName}…"
                    is AppUpdateState.ReadyToInstall -> "v${updateState.update.versionName} ready to install"
                    is AppUpdateState.Installing -> "Preparing v${updateState.update.versionName} installer…"
                    is AppUpdateState.NeedsInstallPermission -> "Allow app installs to finish v${updateState.update.versionName}"
                    is AppUpdateState.UpToDate -> "Up to date on v$appVersionName"
                    is AppUpdateState.Error -> "${updateState.title} (v$appVersionName)"
                    AppUpdateState.Idle -> "Current version v$appVersionName"
                }
                val hasUpdateWaiting = updateState is AppUpdateState.Available ||
                    updateState is AppUpdateState.ReadyToInstall ||
                    updateState is AppUpdateState.NeedsInstallPermission
                val hasUpdateError = updateState is AppUpdateState.Error
                Spacer(modifier = Modifier.height(20.dp))
                SectionHeader(title = "App updates")
                SettingsSectionCard {
                    PitakaListRow(
                        title = "Check for updates",
                        subtitle = updateSubtitle,
                        subtitleColor = when {
                            hasUpdateError -> MaterialTheme.colorScheme.error
                            hasUpdateWaiting -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        leading = {
                            SettingsLeadingIcon(
                                icon = Icons.Outlined.SystemUpdate,
                                style = when {
                                    hasUpdateError -> SettingsIconStyle.NEGATIVE
                                    hasUpdateWaiting -> SettingsIconStyle.ACCENT
                                    else -> SettingsIconStyle.NEUTRAL
                                },
                            )
                        },
                        trailing = {
                            if (isUpdateBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                SettingsChevron()
                            }
                        },
                        enabled = !isUpdateBusy,
                        onClick = onCheckForUpdates,
                    )
                }
            }
        }

        item(key = "storage_footer", contentType = "footer") {
            Spacer(modifier = Modifier.height(24.dp))
            PitakaDivider()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (authSessionState is AuthSessionState.SignedIn) {
                    "Stored on this phone & synced to your account"
                } else {
                    "Stored locally on this phone"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationsSettingsPage(
    reminders: ReminderPreferences,
    showPermissionBanner: Boolean,
    notificationPermissionDenied: Boolean,
    switchColors: SwitchColors,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onToggleReminder: (ReminderKind, Boolean) -> Unit,
    onPickReminderTime: (ReminderTimePickerSpec) -> Unit,
    onCheckRemindersNow: () -> Unit,
    onSendTestNotification: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = contentPadding,
    ) {
        item(key = "notifications_title", contentType = "header") {
            ScreenTitle(
                title = "Notifications & reminders",
                onBack = onBack,
            )
        }

        if (showPermissionBanner) {
            item(key = "permission_banner", contentType = "banner") {
                Spacer(modifier = Modifier.height(8.dp))
                SettingsSectionCard(
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (notificationPermissionDenied) {
                                "Notification permission is off. Allow notifications in system settings to receive Pitaka reminders."
                            } else {
                                "Notifications are blocked on this phone. Allow them to receive Pitaka reminders."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TextButton(
                                onClick = onRequestPermission,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Allow notifications")
                            }
                            TextButton(
                                onClick = onOpenSystemSettings,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Open notification settings")
                            }
                        }
                    }
                }
            }
        }

        item(key = "schedules_section", contentType = "schedules") {
            Spacer(modifier = Modifier.height(16.dp))
            SectionHeader(title = "Schedules")
            SettingsSectionCard {
                ReminderRow(
                    title = "Bill reminders",
                    subtitle = "Upcoming and overdue bills",
                    enabled = reminders.billRemindersEnabled,
                    scheduleLabel = formatPresetLabel(reminders.billReminderHour, DAILY_MORNING_PRESETS),
                    switchColors = switchColors,
                    onToggle = { onToggleReminder(ReminderKind.BILLS, it) },
                    onClickTime = {
                        onPickReminderTime(
                            ReminderTimePickerSpec(
                                kind = ReminderKind.BILLS,
                                title = "Bill reminder time",
                                selectedHour = reminders.billReminderHour,
                                presets = DAILY_MORNING_PRESETS,
                            ),
                        )
                    },
                )
                PitakaDivider()
                ReminderRow(
                    title = "Utang reminders",
                    subtitle = "Debts due within 2 days or overdue",
                    enabled = reminders.utangRemindersEnabled,
                    scheduleLabel = formatPresetLabel(reminders.utangReminderHour, DAILY_MORNING_PRESETS),
                    switchColors = switchColors,
                    onToggle = { onToggleReminder(ReminderKind.UTANG, it) },
                    onClickTime = {
                        onPickReminderTime(
                            ReminderTimePickerSpec(
                                kind = ReminderKind.UTANG,
                                title = "Utang reminder time",
                                selectedHour = reminders.utangReminderHour,
                                presets = DAILY_MORNING_PRESETS,
                            ),
                        )
                    },
                )
                PitakaDivider()
                ReminderRow(
                    title = "Daily check-in",
                    subtitle = "Evening nudge if nothing logged today",
                    enabled = reminders.dailyNudgeEnabled,
                    scheduleLabel = formatPresetLabel(reminders.dailyNudgeHour, DAILY_EVENING_PRESETS),
                    switchColors = switchColors,
                    onToggle = { onToggleReminder(ReminderKind.DAILY_NUDGE, it) },
                    onClickTime = {
                        onPickReminderTime(
                            ReminderTimePickerSpec(
                                kind = ReminderKind.DAILY_NUDGE,
                                title = "Daily check-in time",
                                selectedHour = reminders.dailyNudgeHour,
                                presets = DAILY_EVENING_PRESETS,
                            ),
                        )
                    },
                )
                PitakaDivider()
                ReminderRow(
                    title = "Weekly spending recap",
                    subtitle = "Sunday summary of your week's gastos",
                    enabled = reminders.weeklyRecapEnabled,
                    scheduleLabel = formatPresetLabel(reminders.weeklyRecapHour, WEEKLY_SUNDAY_PRESETS),
                    switchColors = switchColors,
                    onToggle = { onToggleReminder(ReminderKind.WEEKLY_RECAP, it) },
                    onClickTime = {
                        onPickReminderTime(
                            ReminderTimePickerSpec(
                                kind = ReminderKind.WEEKLY_RECAP,
                                title = "Weekly recap time",
                                selectedHour = reminders.weeklyRecapHour,
                                presets = WEEKLY_SUNDAY_PRESETS,
                            ),
                        )
                    },
                )
                PitakaDivider()
                ReminderRow(
                    title = "Alkansya deadlines",
                    subtitle = "Savings goals due within 7 days",
                    enabled = reminders.savingsRemindersEnabled,
                    scheduleLabel = formatPresetLabel(reminders.savingsReminderHour, DAILY_MORNING_PRESETS),
                    switchColors = switchColors,
                    onToggle = { onToggleReminder(ReminderKind.SAVINGS_DEADLINE, it) },
                    onClickTime = {
                        onPickReminderTime(
                            ReminderTimePickerSpec(
                                kind = ReminderKind.SAVINGS_DEADLINE,
                                title = "Alkansya deadline time",
                                selectedHour = reminders.savingsReminderHour,
                                presets = DAILY_MORNING_PRESETS,
                            ),
                        )
                    },
                )
                PitakaDivider()
                ReminderRow(
                    title = "Challenge Jar alerts",
                    subtitle = "Friend joins, call-outs, slips, and pending deposits",
                    enabled = reminders.challengeRemindersEnabled,
                    scheduleLabel = formatPresetLabel(reminders.challengeReminderHour, DAILY_EVENING_PRESETS),
                    switchColors = switchColors,
                    onToggle = { onToggleReminder(ReminderKind.CHALLENGE_JAR, it) },
                    onClickTime = {
                        onPickReminderTime(
                            ReminderTimePickerSpec(
                                kind = ReminderKind.CHALLENGE_JAR,
                                title = "Challenge deposit reminder",
                                selectedHour = reminders.challengeReminderHour,
                                presets = DAILY_EVENING_PRESETS,
                            ),
                        )
                    },
                )
            }
        }

        item(key = "reminders_tools", contentType = "reminders_actions") {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(title = "Tools")
            SettingsSectionCard {
                PitakaListRow(
                    title = "Check due reminders now",
                    subtitle = "Check bills, utang, Alkansya, and Challenge deposits",
                    trailing = { SettingsChevron() },
                    onClick = onCheckRemindersNow,
                )
                PitakaDivider()
                PitakaListRow(
                    title = "Send test notification",
                    subtitle = "Verify notification delivery and lock-screen privacy",
                    trailing = { SettingsChevron() },
                    onClick = onSendTestNotification,
                )
            }
        }
    }
}

@Composable
private fun ReminderRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    scheduleLabel: String,
    switchColors: SwitchColors,
    onToggle: (Boolean) -> Unit,
    onClickTime: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (enabled) "Change $title time" else "Turn on $title",
                    onClick = {
                        if (enabled) onClickTime() else onToggle(true)
                    },
                )
                .padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (enabled) {
                Text(
                    text = "$scheduleLabel (change time)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = switchColors,
            modifier = Modifier.semantics {
                contentDescription = "Enable $title"
            },
        )
    }
}

@Composable
private fun ReminderTimePickerDialog(
    title: String,
    selectedHour: Int,
    presets: List<Pair<Int, String>>,
    onSelectHour: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
            ) {
                presets.forEach { (hour, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 52.dp)
                            .clip(MaterialTheme.shapes.small)
                            .selectable(
                                selected = hour == selectedHour,
                                role = Role.RadioButton,
                                onClick = { onSelectHour(hour) },
                            )
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = hour == selectedHour, onClick = null)
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Close")
            }
        },
    )
}

private enum class SettingsIconStyle {
    NEUTRAL,
    ACCENT,
    NEGATIVE,
}

@Composable
private fun SettingsSectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color = PitakaThemeDefaults.colors.divider,
    content: @Composable () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = extended.fill,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchColors: SwitchColors,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val titleColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val subtitleColor = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsLeadingIcon(icon)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            colors = switchColors,
        )
    }
}

@Composable
private fun SettingsLeadingIcon(
    icon: ImageVector,
    style: SettingsIconStyle = SettingsIconStyle.NEUTRAL,
    size: Dp = 34.dp,
) {
    val extended = PitakaThemeDefaults.colors
    val tone = when (style) {
        SettingsIconStyle.NEUTRAL -> CategoryTone(
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            container = extended.control,
        )
        SettingsIconStyle.ACCENT -> CategoryTone(
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            container = MaterialTheme.colorScheme.primaryContainer,
        )
        SettingsIconStyle.NEGATIVE -> CategoryTone(
            content = extended.negative,
            container = extended.negativeContainer,
        )
    }
    ToneIcon(
        icon = icon,
        tone = tone,
        size = size,
    )
}

@Composable
private fun SettingsChevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "System default"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

private fun countActiveReminders(reminders: ReminderPreferences): Int = listOf(
    reminders.billRemindersEnabled,
    reminders.utangRemindersEnabled,
    reminders.dailyNudgeEnabled,
    reminders.weeklyRecapEnabled,
    reminders.savingsRemindersEnabled,
    reminders.challengeRemindersEnabled,
).count { it }

private fun formatPresetLabel(hour: Int, presets: List<Pair<Int, String>>): String {
    presets.firstOrNull { it.first == hour }?.let { return it.second }
    val normalized = ((hour % 24) + 24) % 24
    val amPm = if (normalized < 12) "AM" else "PM"
    val hour12 = when {
        normalized == 0 -> 12
        normalized > 12 -> normalized - 12
        else -> normalized
    }
    return "$hour12:00 $amPm"
}

private data class ReminderTimePickerSpec(
    val kind: ReminderKind,
    val title: String,
    val selectedHour: Int,
    val presets: List<Pair<Int, String>>,
)

internal sealed interface PendingNotificationAction {
    data class EnableReminder(val kind: ReminderKind) : PendingNotificationAction
    data object SendTest : PendingNotificationAction
    data object CheckDue : PendingNotificationAction
    data object RequestOnly : PendingNotificationAction

    fun toSaveableKey(): String = when (this) {
        is EnableReminder -> "ENABLE_REMINDER:${kind.name}"
        SendTest -> "SEND_TEST"
        CheckDue -> "CHECK_DUE"
        RequestOnly -> "REQUEST_ONLY"
    }

    companion object {
        fun fromSaveableKey(key: String?): PendingNotificationAction? {
            if (key == null) return null
            return when {
                key == "SEND_TEST" -> SendTest
                key == "CHECK_DUE" -> CheckDue
                key == "REQUEST_ONLY" -> RequestOnly
                key.startsWith("ENABLE_REMINDER:") -> {
                    val kindName = key.removePrefix("ENABLE_REMINDER:")
                    runCatching { ReminderKind.valueOf(kindName) }.getOrNull()?.let { EnableReminder(it) }
                }
                else -> null
            }
        }
    }
}

private val DAILY_MORNING_PRESETS = listOf(
    8 to "8:00 AM",
    9 to "9:00 AM",
    12 to "12:00 PM",
    19 to "7:00 PM",
)

private val DAILY_EVENING_PRESETS = listOf(
    19 to "7:00 PM",
    20 to "8:00 PM",
    21 to "9:00 PM",
    22 to "10:00 PM",
)

private val WEEKLY_SUNDAY_PRESETS = listOf(
    9 to "Sun 9:00 AM",
    18 to "Sun 6:00 PM",
    20 to "Sun 8:00 PM",
)

private fun computeInitials(name: String): String = name
    .trim()
    .split(Regex("\\s+"))
    .filter { it.isNotEmpty() }
    .take(2)
    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
    .joinToString("")

private const val DEFAULT_PROFILE_SUBTITLE = "Personal peso ledger"

@Composable
private fun ProfileAvatarBadge(
    initials: String,
    tone: CategoryTone,
    isDark: Boolean,
    onDarkHero: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (onDarkHero && isDark) {
        tone.content.copy(alpha = 0.20f)
    } else {
        tone.container
    }
    val borderColor = when {
        onDarkHero && isDark -> tone.content.copy(alpha = 0.55f)
        onDarkHero -> Color.White.copy(alpha = 0.28f)
        else -> tone.content.copy(alpha = 0.28f)
    }
    val iconSize = if (size >= 50.dp) 26.dp else 22.dp
    val textStyle = if (size >= 50.dp) {
        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    } else {
        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = modifier
            .sizeIn(minWidth = size, minHeight = size)
            .clearAndSetSemantics {},
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            if (initials.isNotEmpty()) {
                Text(
                    text = initials,
                    style = textStyle,
                    color = tone.content,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = tone.content,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
private fun PassbookSummaryPill(
    text: String,
    contentColor: Color,
    containerColor: Color,
    borderColor: Color,
    leadingIcon: ImageVector? = null,
    onClickLabel: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    Box(
        modifier = modifier
            .heightIn(min = if (onClick != null) 48.dp else 32.dp)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = onClickLabel,
                        onClick = onClick,
                    )
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onClick != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = contentColor.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    currentName: String,
    currentTagline: String,
    currentToneIndex: Int,
    authSessionState: AuthSessionState = AuthSessionState.SignedOut,
    onSave: (displayName: String, tagline: String, avatarToneIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val toneCount = extended.categoryTones.size.coerceAtLeast(1)
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    var tagline by rememberSaveable(currentTagline) { mutableStateOf(currentTagline) }
    var toneIndex by rememberSaveable(currentToneIndex) {
        mutableIntStateOf(currentToneIndex.coerceIn(0, toneCount - 1))
    }
    val previewTone = extended.categoryTone(toneIndex)
    val previewInitials = remember(name) { computeInitials(name) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Edit profile",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatarBadge(
                        initials = previewInitials,
                        tone = previewTone,
                        isDark = extended.isDark,
                        onDarkHero = false,
                        size = 48.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name.trim().ifEmpty { "My Pitaka" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = tagline.trim().ifEmpty { DEFAULT_PROFILE_SUBTITLE },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 32) name = it },
                label = { Text("Display name") },
                placeholder = { Text("e.g., Juan") },
                supportingText = { Text("${name.length}/32") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = tagline,
                onValueChange = { if (it.length <= 48) tagline = it },
                label = { Text("Personal note (optional)") },
                placeholder = { Text("e.g., Building my emergency fund") },
                supportingText = { Text("${tagline.length}/48") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Avatar color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0 until toneCount).chunked(4).forEach { rowIndices ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            rowIndices.forEach { idx ->
                                val swatch = extended.categoryTone(idx)
                                val selected = toneIndex == idx
                                val colorName = AVATAR_COLOR_NAMES.getOrElse(idx) { "Color ${idx + 1}" }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(swatch.container)
                                        .selectable(
                                            selected = selected,
                                            role = Role.RadioButton,
                                            onClick = { toneIndex = idx },
                                        )
                                        .semantics {
                                            contentDescription = "Avatar color $colorName"
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = swatch.content,
                                        modifier = Modifier.size(if (selected) 28.dp else 20.dp),
                                    ) {
                                        if (selected) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.surface,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            repeat(4 - rowIndices.size) {
                                Spacer(modifier = Modifier.size(48.dp))
                            }
                        }
                    }
                }
            }

            Text(
                text = if (authSessionState is AuthSessionState.SignedIn) {
                    "Stored on this phone & synced to your account"
                } else {
                    "Stored locally on this phone"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrimaryButton(
                text = "Save profile",
                onClick = { onSave(name, tagline, toneIndex) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoriesSettingsPage(
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    reducedMotion: Boolean,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onCreateCategory: suspend (name: String, direction: CategoryDirection, iconKey: String) -> Result<Unit>,
    onUpdateCategory: suspend (categoryId: String, name: String, iconKey: String) -> Result<Unit>,
    onDeleteCategory: suspend (categoryId: String, categoryName: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var direction by rememberSaveable { mutableStateOf(CategoryDirection.EXPENSE) }
    var creatingDirectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var isDeleting by remember { mutableStateOf(false) }

    val items = if (direction == CategoryDirection.EXPENSE) expenseCategories else incomeCategories
    val txType = if (direction == CategoryDirection.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME
    val allCategories = remember(expenseCategories, incomeCategories) { expenseCategories + incomeCategories }
    val creatingDirection = creatingDirectionName?.let { runCatching { CategoryDirection.valueOf(it) }.getOrNull() }
    val editingCategory = remember(allCategories, editingCategoryId) {
        editingCategoryId?.let { id -> allCategories.firstOrNull { it.id == id } }
    }
    val deletingCategory = remember(allCategories, deletingCategoryId) {
        deletingCategoryId?.let { id -> allCategories.firstOrNull { it.id == id } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = contentPadding,
    ) {
        item(key = "categories_header", contentType = "header") {
            ScreenTitle(
                title = "Categories",
                onBack = onBack,
            )
            Spacer(modifier = Modifier.height(10.dp))
            PitakaSlidingSegmentBar(
                options = listOf(CategoryDirection.EXPENSE, CategoryDirection.INCOME),
                selectedOption = direction,
                labelFor = { if (it == CategoryDirection.EXPENSE) "Expenses" else "Income" },
                onSelect = {
                    direction = it
                    pageError = null
                },
                reducedMotion = reducedMotion,
            )
            Spacer(modifier = Modifier.height(12.dp))
            PrimaryButton(
                text = if (direction == CategoryDirection.EXPENSE) "Add expense category" else "Add income category",
                onClick = {
                    pageError = null
                    creatingDirectionName = direction.name
                },
                modifier = Modifier.fillMaxWidth(),
            )
            pageError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (items.isEmpty()) {
            item(key = "categories_empty", contentType = "empty") {
                EmptyState(
                    title = "No categories yet",
                    body = "Create custom categories for the way you spend or earn.",
                )
            }
        } else {
            itemsIndexed(
                items = items,
                key = { _, category -> category.id },
                contentType = { _, _ -> "category_row" },
            ) { index, category ->
                val extended = PitakaThemeDefaults.colors
                val isFirst = index == 0
                val isLast = index == items.lastIndex
                val rowShape = when {
                    isFirst && isLast -> MaterialTheme.shapes.medium
                    isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                    else -> RoundedCornerShape(0.dp)
                }
                Surface(
                    shape = rowShape,
                    color = extended.fill,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(
                                        role = Role.Button,
                                        onClickLabel = "Edit ${category.name}",
                                    ) {
                                        pageError = null
                                        editingCategoryId = category.id
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryIcon(
                                    categoryName = category.name,
                                    transactionType = txType,
                                    iconHint = category.iconKey,
                                    size = 40.dp,
                                )
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        pageError = null
                                        deletingCategoryId = category.id
                                    }
                                    .semantics { contentDescription = "Delete ${category.name}" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (!isLast) {
                            PitakaDivider(startIndent = 52.dp)
                        }
                    }
                }
            }
        }
    }

    creatingDirection?.let { dir ->
        CategoryEditorSheet(
            title = if (dir == CategoryDirection.EXPENSE) "New expense category" else "New income category",
            initialName = "",
            initialIcon = if (dir == CategoryDirection.EXPENSE) "other" else "salary",
            direction = dir,
            reducedMotion = reducedMotion,
            onDismiss = { creatingDirectionName = null },
            onSave = { name, iconKey ->
                onCreateCategory(name, dir, iconKey)
            },
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorSheet(
            title = "Edit category",
            initialName = cat.name,
            initialIcon = cat.iconKey.ifBlank { "other" },
            direction = cat.direction,
            reducedMotion = reducedMotion,
            onDismiss = { editingCategoryId = null },
            onSave = { name, iconKey ->
                onUpdateCategory(cat.id, name, iconKey)
            },
        )
    }

    deletingCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { if (!isDeleting) deletingCategoryId = null },
            shape = MaterialTheme.shapes.large,
            properties = DialogProperties(
                dismissOnBackPress = !isDeleting,
                dismissOnClickOutside = !isDeleting,
            ),
            title = { Text("Delete ${cat.name}?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Only unused categories can be deleted. Categories linked to past entries, bills, or templates stay protected.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { deletingCategoryId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true
                        scope.launch {
                            val res = onDeleteCategory(cat.id, cat.name)
                            isDeleting = false
                            deletingCategoryId = null
                            if (res.isFailure) {
                                pageError = res.exceptionOrNull()?.message ?: "Could not delete category."
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (isDeleting) "Deleting…" else "Delete", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorSheet(
    title: String,
    initialName: String,
    initialIcon: String,
    direction: CategoryDirection,
    reducedMotion: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (name: String, iconKey: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(title, initialName) { mutableStateOf(initialName) }
    var iconKey by rememberSaveable(title, initialIcon) { mutableStateOf(initialIcon) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val txType = if (direction == CategoryDirection.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME

    PitakaModalSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissOnBackPress = !isSaving,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryIcon(
                    categoryName = name.ifBlank { "Category" },
                    transactionType = txType,
                    iconHint = iconKey,
                    size = 42.dp,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 28) {
                        name = it
                        errorMessage = null
                    }
                },
                label = { Text("Category name") },
                placeholder = { Text("e.g., Coffee, Pets, Sideline") },
                supportingText = { Text("${name.length}/28") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = clearFocusOnDone(),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Icon",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CATEGORY_ICON_OPTIONS.forEach { option ->
                        PitakaChip(
                            label = option.label,
                            selected = iconKey == option.key,
                            leadingIcon = option.icon,
                            onClick = { iconKey = option.key },
                            reducedMotion = reducedMotion,
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PrimaryButton(
                text = "Save category",
                isLoading = isSaving,
                enabled = !isSaving && name.trim().isNotEmpty(),
                onClick = {
                    isSaving = true
                    errorMessage = null
                    scope.launch {
                        onSave(name.trim(), iconKey)
                            .onSuccess { onDismiss() }
                            .onFailure { err ->
                                errorMessage = err.message ?: "Could not save category."
                                isSaving = false
                            }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatSyncStatusSubtitle(syncStatus: SyncStatus): String = when (syncStatus) {
    is SyncStatus.Synced -> {
        val whenStr = Instant.ofEpochMilli(syncStatus.lastSyncedAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(SyncDateTimeFormatter)
        "Auto-sync on · Synced $whenStr"
    }
    SyncStatus.Syncing -> "Auto-sync on · Syncing your ledger…"
    is SyncStatus.Pending -> if (syncStatus.isOnline) {
        "Auto-sync on · Syncing changes shortly…"
    } else {
        "Offline · Changes will sync automatically when connected"
    }
    is SyncStatus.Idle -> if (syncStatus.isOnline) {
        syncStatus.lastSyncedAtMillis?.let {
            val whenStr = Instant.ofEpochMilli(it)
                .atZone(ZoneId.systemDefault())
                .format(SyncDateTimeFormatter)
            "Auto-sync on · Last synced $whenStr"
        } ?: "Auto-sync on · Ready when online"
    } else {
        "Offline · Auto-sync resumes when connected"
    }
    is SyncStatus.NeedsConflictResolution -> "Action needed · Tap to resolve sync conflict"
    is SyncStatus.Error -> syncStatus.message
    SyncStatus.Unavailable -> "Signed in · Cloud sync unavailable in this build"
    SyncStatus.SignedOut -> "Signed out"
}

internal fun openTruncatedOutputStream(
    contentResolver: ContentResolver,
    uri: Uri,
): OutputStream? = try {
    contentResolver.openOutputStream(uri, "wt")
} catch (_: IllegalArgumentException) {
    contentResolver.openOutputStream(uri)
} catch (_: FileNotFoundException) {
    contentResolver.openOutputStream(uri)
}
