package com.pitaka.app

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
                    if (!AppLockHelper.canAuthenticate(this@MainActivity)) {
                        appViewModel.setAppLockEnabled(false)
                        appViewModel.unlockSession()
                        lockError = null
                    } else {
                        triggerUnlockPrompt()
                    }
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
                            onNavTargetConsumed = { pendingNavTarget = null },
                            modifier = if (needsUnlock) {
                                Modifier.semantics { hideFromAccessibility() }
                            } else {
                                Modifier
                            },
                        )

                        if (needsUnlock) {
                            BackHandler(enabled = true) {
                                moveTaskToBack(true)
                            }
                            AppLockGate(
                                errorMessage = lockError,
                                errorAttemptId = lockErrorAttemptId,
                                onUnlockClick = { triggerUnlockPrompt() },
                            )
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

    override fun onResume() {
        super.onResume()
        appViewModel.clearAutoLockSuppression()
    }

    override fun onStop() {
        super.onStop()
        PitakaQuickWidgetProvider.requestUpdate(this)
        if (!isChangingConfigurations) {
            appViewModel.lockSessionIfEnabled()
            lockError = null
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
        val tab = intent.getStringExtra(EXTRA_START_TAB)?.let { raw ->
            runCatching { PitakaTab.valueOf(raw) }.getOrNull()
        }
        val duesSection = intent.getStringExtra(EXTRA_DUES_SECTION)?.let { raw ->
            runCatching { BillsUtangSection.valueOf(raw) }.getOrNull()
        }
        val debtDirection = intent.getStringExtra(EXTRA_DUES_DEBT_DIRECTION)?.let { raw ->
            runCatching { DebtDirection.valueOf(raw) }.getOrNull()
        }
        val openQuickAdd = intent.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false)
        val openInsights = intent.getBooleanExtra(EXTRA_OPEN_INSIGHTS, false)

        if (tab == null && duesSection == null && !openQuickAdd && !openInsights) {
            return null
        }
        return NotificationNavTarget(
            tab = tab,
            duesSection = duesSection,
            debtDirection = debtDirection,
            openQuickAdd = openQuickAdd,
            openInsights = openInsights,
        )
    }

    companion object {
        const val EXTRA_START_TAB = "com.pitaka.app.EXTRA_START_TAB"
        const val EXTRA_DUES_SECTION = "com.pitaka.app.EXTRA_DUES_SECTION"
        const val EXTRA_DUES_DEBT_DIRECTION = "com.pitaka.app.EXTRA_DUES_DEBT_DIRECTION"
        const val EXTRA_OPEN_QUICK_ADD = "com.pitaka.app.EXTRA_OPEN_QUICK_ADD"
        const val EXTRA_OPEN_INSIGHTS = "com.pitaka.app.EXTRA_OPEN_INSIGHTS"
    }
}
