package com.pitaka.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pitaka.app.data.security.AppLockHelper
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.app.AppLockGate
import com.pitaka.app.ui.app.AppViewModel
import com.pitaka.app.ui.app.PitakaApp
import com.pitaka.app.ui.theme.PitakaTheme

class MainActivity : FragmentActivity() {
    private val appViewModel: AppViewModel by viewModels {
        (application as PitakaApplication).container.viewModelFactory
    }

    private var isUnlocked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val container = (application as PitakaApplication).container
        isUnlocked = !appViewModel.isAppLockEnabledNow

        setContent {
            val state by appViewModel.uiState.collectAsStateWithLifecycle()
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

            val needsUnlock = state.appLockEnabled && !isUnlocked
            LaunchedEffect(needsUnlock) {
                if (needsUnlock) {
                    if (!AppLockHelper.canAuthenticate(this@MainActivity)) {
                        appViewModel.setAppLockEnabled(false)
                        isUnlocked = true
                        lockError = null
                    } else {
                        triggerUnlockPrompt()
                    }
                }
            }

            PitakaTheme(darkTheme = isDark) {
                if (needsUnlock) {
                    AppLockGate(
                        errorMessage = lockError,
                        onUnlockClick = { triggerUnlockPrompt() },
                    )
                } else {
                    PitakaApp(
                        container = container,
                        appViewModel = appViewModel,
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (appViewModel.isAppLockEnabledNow && !isChangingConfigurations) {
            isUnlocked = false
            lockError = null
        }
    }

    private fun triggerUnlockPrompt() {
        lockError = null
        AppLockHelper.promptUnlock(
            activity = this,
            onSuccess = {
                isUnlocked = true
                lockError = null
            },
            onError = { message ->
                lockError = message
            },
        )
    }
}
