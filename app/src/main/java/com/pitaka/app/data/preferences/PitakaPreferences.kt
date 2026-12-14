package com.pitaka.app.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

class PitakaPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _lastUsedWalletId = MutableStateFlow(prefs.getString(KEY_LAST_WALLET_ID, null))
    val lastUsedWalletId: StateFlow<String?> = _lastUsedWalletId.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setLastUsedWalletId(walletId: String) {
        prefs.edit().putString(KEY_LAST_WALLET_ID, walletId).apply()
        _lastUsedWalletId.value = walletId
    }

    private fun readThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    companion object {
        private const val PREFS_NAME = "pitaka_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LAST_WALLET_ID = "last_used_wallet_id"
    }
}
