package com.example.data

import android.content.Context
import com.example.model.VoicePersona

class AaiyraPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var voicePersona: VoicePersona
        get() {
            val saved = prefs.getString(KEY_VOICE_PERSONA, VoicePersona.AOEDE.name)
            return VoicePersona.entries.firstOrNull { it.name == saved } ?: VoicePersona.AOEDE
        }
        set(value) {
            prefs.edit().putString(KEY_VOICE_PERSONA, value.name).apply()
        }

    var wakeSensitivity: Float
        get() = prefs.getFloat(KEY_WAKE_SENSITIVITY, 0.62f).coerceIn(0.15f, 1.0f)
        set(value) {
            prefs.edit().putFloat(KEY_WAKE_SENSITIVITY, value.coerceIn(0.15f, 1.0f)).apply()
        }

    var backgroundWakeEnabled: Boolean
        get() = prefs.getBoolean(KEY_BG_WAKE_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_BG_WAKE_ENABLED, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "aaiyra_voice_prefs"
        private const val KEY_VOICE_PERSONA = "voice_persona"
        private const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
        private const val KEY_BG_WAKE_ENABLED = "bg_wake_enabled"
    }
}
