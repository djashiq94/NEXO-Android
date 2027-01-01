package com.nexo.community

import android.content.SharedPreferences

enum class NexoThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    fun resolveIsDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromKey(raw: String?): NexoThemeMode {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: SYSTEM
        }
    }
}

object NexoThemePreferences {
    private fun modeKey(accountId: String): String = "theme_mode_$accountId"
    private fun legacyDarkKey(accountId: String): String = "dark_mode_$accountId"

    fun load(preferences: SharedPreferences, accountId: String?): NexoThemeMode {
        if (accountId.isNullOrBlank()) return NexoThemeMode.SYSTEM
        val storedMode = preferences.getString(modeKey(accountId), null)
        if (!storedMode.isNullOrBlank()) {
            return NexoThemeMode.fromKey(storedMode)
        }
        return if (preferences.contains(legacyDarkKey(accountId))) {
            if (preferences.getBoolean(legacyDarkKey(accountId), false)) {
                NexoThemeMode.DARK
            } else {
                NexoThemeMode.LIGHT
            }
        } else {
            NexoThemeMode.SYSTEM
        }
    }

    fun save(
        preferences: SharedPreferences,
        accountId: String?,
        mode: NexoThemeMode,
        systemDark: Boolean
    ) {
        if (accountId.isNullOrBlank()) return
        preferences.edit()
            .putString(modeKey(accountId), mode.key)
            .putBoolean(legacyDarkKey(accountId), mode.resolveIsDark(systemDark))
            .apply()
    }
}
