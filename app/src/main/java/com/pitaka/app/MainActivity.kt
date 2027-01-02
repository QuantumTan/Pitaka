package com.pitaka.app

import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pitaka.app.data.security.AppLockAvailability
import com.pitaka.app.data.security.AppLockHelper
import com.pitaka.app.domain.model.DebtDirection
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.app.AppLockGate
import com.pitaka.app.ui.app.AppViewModel
import com.pitaka.app.ui.app.NotificationNavTarget
import com.pitaka.app.ui.app.PitakaApp
import com.pitaka.app.ui.app.PitakaSplashOverlay
import com.pitaka.app.ui.app.PitakaTab
import com.pitaka.app.ui.auth.AuthViewModel
import com.pitaka.app.ui.dues.BillsUtangSection
import com.pitaka.app.ui.onboarding.OnboardingFlow
import com.pitaka.app.ui.plan.PlanSection
import com.pitaka.app.ui.plan.PlannedSubTab
import com.pitaka.app.ui.theme.PitakaTheme
import com.pitaka.app.ui.widget.PitakaQuickWidgetProvider

class MainActivity : FragmentActivity() {
    private val appViewModel: AppViewModel by viewModels {
        (application as PitakaApplication).container.viewModelFactory
    }

    private var lockError by mutableStateOf<String?>(null)
    private var lockErrorAttemptId by mutableIntStateOf(0)
    private var pendingNavTarget by mutableStateOf<NotificationNavTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val container = (application as PitakaApplication).container
        pendingNavTarget = parseNavTarget(intent)

        setContent {
            val state by appViewModel.uiState.collectAsStateWithLifecycle()
            val isUnlocked by appViewModel.isSessionUnlocked.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (state.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(state.themeMode) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val uiModeManager = getSystemService(UiModeManager::class.java)
                    val targetNightMode = when (state.themeMode) {
                        ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                        ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                        ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                    }
                    uiModeManager?.setApplicationNightMode(targetNightMode)
                }
                onDispose {}
            }

            DisposableEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }

            DisposableEffect(state.hideInRecents) {
                if (state.hideInRecents) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose {}
            }

            var showSplash by rememberSaveable { mutableStateOf(true) }
            val needsOnboarding = !state.onboardingCompleted
            val needsUnlock = !needsOnboarding && state.appLockEnabled && !isUnlocked
            LaunchedEffect(needsUnlock, showSplash) {
                if (needsUnlock && !showSplash) {
                    attemptUnlock()
                }
            }

            PitakaTheme(
                darkTheme = isDark,
                palette = state.themePalette,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (needsOnboarding) {
                        val authViewModel: AuthViewModel = viewModel(factory = container.viewModelFactory)
                        OnboardingFlow(
                            authViewModel = authViewModel,
                            onContinueOffline = appViewModel::completeOnboardingAsGuest,
                            onAuthenticated = {
                                // AuthRepository already marks onboarding completed on sign-in/sign-up.
                            },
                        )
                    } else {
                        // Keep PitakaApp mounted underneath AppLockGate so ActivityResult launchers
                        // (SAF backup/restore, CSV export, receipt picker) and unsaved drafts survive
                        // backgrounding. Hide from TalkBack while locked so amounts cannot leak.
                        PitakaApp(
                            container = container,
                            appViewModel = appViewModel,
                            requestedNavTarget = if (needsUnlock) null else pendingNavTarget,
                            onNavTargetConsumed = {
                                pendingNavTarget = null
                                clearNavTargetExtras(intent)
                            },
                            isLocked = needsUnlock,
                            modifier = if (needsUnlock) {
                                Modifier.semantics { hideFromAccessibility() }
                            } else {
                                Modifier
                            },
                        )

                        if (needsUnlock && showSplash) {
                            // During launch splash, keep AppLockGate in the main window underneath
                            // PitakaSplashOverlay so the splash iris opens onto the lock gate.
                            BackHandler(enabled = true) {
                                moveTaskToBack(true)
                            }
                            AppLockGate(
                                errorMessage = lockError,
                                errorAttemptId = lockErrorAttemptId,
                                onUnlockClick = { attemptUnlock() },
                            )
                        } else if (needsUnlock) {
                            // Opaque main-window backdrop prevents PitakaApp from peeking through
                            // while the top-most Dialog window attaches or detaches.
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                                    .semantics { hideFromAccessibility() },
                            )
                            // Host AppLockGate in a full-screen, non-dismissible Dialog created
                            // after any open screen-level modal sheets so it always Z-orders above them.
                            Dialog(
                                onDismissRequest = {},
                                properties = DialogProperties(
                                    dismissOnBackPress = false,
                                    dismissOnClickOutside = false,
                                    securePolicy = if (state.hideInRecents) {
                                        SecureFlagPolicy.SecureOn
                                    } else {
                                        SecureFlagPolicy.SecureOff
                                    },
                                    usePlatformDefaultWidth = false,
                                    decorFitsSystemWindows = false,
                                ),
                            ) {
                                val dialogView = LocalView.current
                                val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
                                DisposableEffect(dialogWindow, state.hideInRecents, isDark) {
                                    dialogWindow?.let { win ->
                                        win.setLayout(
                                            WindowManager.LayoutParams.MATCH_PARENT,
                                            WindowManager.LayoutParams.MATCH_PARENT,
                                        )
                                        win.setDimAmount(0f)
                                        win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                                        if (state.hideInRecents) {
                                            win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                        } else {
                                            win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                                        }
                                        WindowCompat.setDecorFitsSystemWindows(win, false)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            win.isNavigationBarContrastEnforced = false
                                        }
                                        val insetsController = WindowCompat.getInsetsController(win, dialogView)
                                        insetsController.isAppearanceLightStatusBars = !isDark
                                        insetsController.isAppearanceLightNavigationBars = !isDark
                                    }
                                    onDispose {}
                                }
                                BackHandler(enabled = true) {
                                    moveTaskToBack(true)
                                }
                                AppLockGate(
                                    errorMessage = lockError,
                                    errorAttemptId = lockErrorAttemptId,
                                    onUnlockClick = { attemptUnlock() },
                                )
                            }
                        }
                    }

                    if (showSplash) {
                        BackHandler(enabled = true) {
                            // Consume Back during the brief launch animation so it doesn't exit or leak.
                        }
                        PitakaSplashOverlay(
                            onFinished = { showSplash = false },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseNavTarget(intent)?.let { pendingNavTarget = it }
    }

    override fun onStart() {
        super.onStart()
        appViewModel.checkDeferredAutoLock()
        val container = (application as PitakaApplication).container
        container.cloudSyncManager.onAppForegrounded()
        container.challengeSyncManager.onForeground()
    }

    override fun onResume() {
        super.onResume()
        appViewModel.clearAutoLockSuppression()
    }

    override fun onStop() {
        super.onStop()
        PitakaQuickWidgetProvider.requestUpdate(this)
        if (!isChangingConfigurations) {
            val container = (application as PitakaApplication).container
            container.cloudSyncManager.onAppBackgrounded()
            container.challengeSyncManager.onBackground()
            appViewModel.lockSessionIfEnabled()
            lockError = null
        }
    }

    private fun attemptUnlock() {
        when (AppLockHelper.checkAvailability(this)) {
            AppLockAvailability.AVAILABLE -> triggerUnlockPrompt()
            AppLockAvailability.TRANSIENT_UNAVAILABLE -> {
                lockError = "Biometric or screen lock is temporarily unavailable. Try again."
                lockErrorAttemptId++
            }
            AppLockAvailability.NOT_ENROLLED_OR_UNSUPPORTED -> {
                appViewModel.setAppLockEnabled(false)
                appViewModel.unlockSession()
                lockError = null
            }
        }
    }

    private fun clearNavTargetExtras(targetIntent: Intent?) {
        if (targetIntent == null) return
        CONSUMED_NAV_EXTRAS.forEach { key ->
            targetIntent.removeExtra(key)
        }
    }

    private fun triggerUnlockPrompt() {
        lockError = null
        AppLockHelper.promptUnlock(
            activity = this,
            onSuccess = {
                appViewModel.unlockSession()
                lockError = null
            },
            onError = { message ->
                lockError = message
                lockErrorAttemptId++
            },
        )
    }

    private fun parseNavTarget(intent: Intent?): NotificationNavTarget? {
        if (intent == null) return null
        val rawTab = intent.getStringExtra(EXTRA_START_TAB)
        val tab = when (rawTab) {
            "HOME" -> PitakaTab.HOME
            "HISTORY", "LEDGER" -> PitakaTab.LEDGER
            "BILLS_UTANG", "SAVINGS", "PLAN" -> PitakaTab.PLAN
            "STATS" -> PitakaTab.STATS
            else -> rawTab?.let { runCatching { PitakaTab.valueOf(it) }.getOrNull() }
        }
        val duesSection = intent.getStringExtra(EXTRA_DUES_SECTION)?.let { raw ->
            runCatching { BillsUtangSection.valueOf(raw) }.getOrNull()
        }
        val explicitPlanSection = intent.getStringExtra(EXTRA_PLAN_SECTION)?.let { raw ->
            runCatching { PlanSection.valueOf(raw) }.getOrNull()
        }
        val derivedPlanSection = explicitPlanSection ?: when {
            rawTab == "SAVINGS" -> PlanSection.ALKANSYA
            duesSection == BillsUtangSection.UTANG -> PlanSection.UTANG
            duesSection != null -> PlanSection.PLANNED
            else -> null
        }
        val derivedPlannedSubTab = when (duesSection) {
            BillsUtangSection.BILLS -> PlannedSubTab.BILLS
            BillsUtangSection.TIMELINE -> PlannedSubTab.TIMELINE
            else -> null
        }
        val debtDirection = intent.getStringExtra(EXTRA_DUES_DEBT_DIRECTION)?.let { raw ->
            runCatching { DebtDirection.valueOf(raw) }.getOrNull()
        }
        val openQuickAdd = intent.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false)
        val openInsights = intent.getBooleanExtra(EXTRA_OPEN_INSIGHTS, false)
        val openChallengeJar = intent.getBooleanExtra(EXTRA_OPEN_CHALLENGE_JAR, false)
        val challengeId = intent.getStringExtra(EXTRA_CHALLENGE_ID)?.takeIf { it.isNotBlank() }

        if (
            tab == null &&
            duesSection == null &&
            derivedPlanSection == null &&
            !openQuickAdd &&
            !openInsights &&
            !openChallengeJar
        ) {
            return null
        }
        return NotificationNavTarget(
            tab = tab,
            duesSection = duesSection,
            planSection = derivedPlanSection,
            plannedSubTab = derivedPlannedSubTab,
            debtDirection = debtDirection,
            openQuickAdd = openQuickAdd,
            openInsights = openInsights,
            openChallengeJar = openChallengeJar,
            challengeId = challengeId,
        )
    }

    companion object {
        const val EXTRA_START_TAB = "com.pitaka.app.EXTRA_START_TAB"
        const val EXTRA_DUES_SECTION = "com.pitaka.app.EXTRA_DUES_SECTION"
        const val EXTRA_PLAN_SECTION = "com.pitaka.app.EXTRA_PLAN_SECTION"
        const val EXTRA_DUES_DEBT_DIRECTION = "com.pitaka.app.EXTRA_DUES_DEBT_DIRECTION"
        const val EXTRA_OPEN_QUICK_ADD = "com.pitaka.app.EXTRA_OPEN_QUICK_ADD"
        const val EXTRA_OPEN_INSIGHTS = "com.pitaka.app.EXTRA_OPEN_INSIGHTS"
        const val EXTRA_OPEN_CHALLENGE_JAR = "com.pitaka.app.EXTRA_OPEN_CHALLENGE_JAR"
        const val EXTRA_CHALLENGE_ID = "com.pitaka.app.EXTRA_CHALLENGE_ID"

        private val CONSUMED_NAV_EXTRAS = listOf(
            EXTRA_START_TAB,
            EXTRA_DUES_SECTION,
            EXTRA_PLAN_SECTION,
            EXTRA_DUES_DEBT_DIRECTION,
            EXTRA_OPEN_QUICK_ADD,
            EXTRA_OPEN_INSIGHTS,
            EXTRA_OPEN_CHALLENGE_JAR,
            EXTRA_CHALLENGE_ID,
        )
    }
}
