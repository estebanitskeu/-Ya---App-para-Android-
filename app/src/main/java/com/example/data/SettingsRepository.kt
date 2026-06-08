package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("ya_settings_prefs", Context.MODE_PRIVATE)

    private val _themeDark = MutableStateFlow(prefs.getBoolean("theme_dark", false))
    val themeDark: StateFlow<Boolean> = _themeDark

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean("notifications_enabled", true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled

    private val _vibrationEnabled = MutableStateFlow(prefs.getBoolean("vibration_enabled", true))
    val vibrationEnabled: StateFlow<Boolean> = _vibrationEnabled

    private val _soundEnabled = MutableStateFlow(prefs.getBoolean("sound_enabled", true))
    val soundEnabled: StateFlow<Boolean> = _soundEnabled

    private val _frequencyPreset = MutableStateFlow(prefs.getString("frequency_preset", "ESTÁNDAR") ?: "ESTÁNDAR")
    val frequencyPreset: StateFlow<String> = _frequencyPreset

    fun setThemeDark(value: Boolean) {
        prefs.edit().putBoolean("theme_dark", value).apply()
        _themeDark.value = value
    }

    fun setNotificationsEnabled(value: Boolean) {
        prefs.edit().putBoolean("notifications_enabled", value).apply()
        _notificationsEnabled.value = value
    }

    fun setVibrationEnabled(value: Boolean) {
        prefs.edit().putBoolean("vibration_enabled", value).apply()
        _vibrationEnabled.value = value
    }

    fun setSoundEnabled(value: Boolean) {
        prefs.edit().putBoolean("sound_enabled", value).apply()
        _soundEnabled.value = value
    }

    fun setFrequencyPreset(value: String) {
        prefs.edit().putString("frequency_preset", value).apply()
        _frequencyPreset.value = value
    }
}
