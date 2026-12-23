package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.example.data.AaiyraPreferences
import com.example.model.AaiyraRuntimeState
import com.example.model.AaiyraStateBus
import com.example.model.AssistantPhase
import com.example.model.PermissionSnapshot
import com.example.model.VoicePersona
import com.example.service.AaiyraVoiceService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AaiyraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = AaiyraPreferences(appContext)

    val runtimeState: StateFlow<AaiyraRuntimeState> = AaiyraStateBus.state

    private val _permissions = MutableStateFlow(readPermissions())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    init {
        AaiyraStateBus.update {
            it.copy(
                selectedVoice = preferences.voicePersona,
                wakeSensitivity = preferences.wakeSensitivity,
                backgroundWakeEnabled = preferences.backgroundWakeEnabled,
            )
        }
    }

    fun refreshPermissions() {
        _permissions.value = readPermissions()
    }

    fun onOrbTapped(requestMicPermission: () -> Unit) {
        if (!_permissions.value.hasMicrophone) {
            requestMicPermission()
            return
        }
        when (runtimeState.value.phase) {
            AssistantPhase.IDLE,
            AssistantPhase.WAKE_LISTENING,
            AssistantPhase.ERROR -> {
                AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_WAKE_NOW)
            }
            AssistantPhase.SPEAKING -> {
                AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_INTERRUPT)
            }
            AssistantPhase.CONNECTING,
            AssistantPhase.LISTENING,
            AssistantPhase.INTERRUPTED,
            AssistantPhase.THINKING,
            AssistantPhase.EXECUTING -> {
                AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_SLEEP)
            }
        }
    }

    fun onToggleBackgroundService(requestMicPermission: () -> Unit) {
        if (!_permissions.value.hasMicrophone) {
            requestMicPermission()
            return
        }
        val running = runtimeState.value.isServiceRunning
        if (running) {
            preferences.backgroundWakeEnabled = false
            AaiyraStateBus.update { it.copy(backgroundWakeEnabled = false) }
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_STOP_ALL)
        } else {
            preferences.backgroundWakeEnabled = true
            AaiyraStateBus.update { it.copy(backgroundWakeEnabled = true) }
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_START_WAKE_GUARD)
        }
    }

    fun onToggleMute() {
        if (runtimeState.value.isServiceRunning) {
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_TOGGLE_MUTE)
        }
    }

    fun onSelectVoice(persona: VoicePersona) {
        preferences.voicePersona = persona
        AaiyraStateBus.update { it.copy(selectedVoice = persona) }
        // If live right now, reconnect smoothly so the new voice speaks immediately
        val phase = runtimeState.value.phase
        if (
            phase == AssistantPhase.LISTENING ||
            phase == AssistantPhase.SPEAKING ||
            phase == AssistantPhase.THINKING
        ) {
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_WAKE_NOW)
        }
    }

    fun onUpdateSensitivity(value: Float) {
        val clamped = value.coerceIn(0.15f, 1.0f)
        preferences.wakeSensitivity = clamped
        AaiyraStateBus.update { it.copy(wakeSensitivity = clamped) }
    }

    fun onToggleWakeWordPreference(enabled: Boolean, requestMicPermission: () -> Unit) {
        if (enabled && !_permissions.value.hasMicrophone) {
            requestMicPermission()
            return
        }
        preferences.backgroundWakeEnabled = enabled
        AaiyraStateBus.update { it.copy(backgroundWakeEnabled = enabled) }
        if (enabled && !runtimeState.value.isServiceRunning) {
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_START_WAKE_GUARD)
        } else if (!enabled && runtimeState.value.phase == AssistantPhase.WAKE_LISTENING) {
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_STOP_ALL)
        }
    }

    fun autoStartWakeGuardIfReady() {
        refreshPermissions()
        if (
            _permissions.value.hasMicrophone &&
            preferences.backgroundWakeEnabled &&
            !runtimeState.value.isServiceRunning
        ) {
            AaiyraVoiceService.dispatch(appContext, AaiyraVoiceService.ACTION_START_WAKE_GUARD)
        }
    }

    fun createBatteryOptimizationIntent(): Intent {
        return try {
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } catch (_: Exception) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun missingRuntimePermissions(): Array<String> {
        val needed = mutableListOf<String>()
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            needed += Manifest.permission.RECORD_AUDIO
        }
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            needed += Manifest.permission.READ_CONTACTS
        }
        if (!hasPermission(Manifest.permission.CALL_PHONE)) {
            needed += Manifest.permission.CALL_PHONE
        }
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        return needed.toTypedArray()
    }

    private fun readPermissions(): PermissionSnapshot {
        val pm = appContext.getSystemService(PowerManager::class.java)
        val ignoringBattery = pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        return PermissionSnapshot(
            hasMicrophone = hasPermission(Manifest.permission.RECORD_AUDIO),
            hasContacts = hasPermission(Manifest.permission.READ_CONTACTS),
            hasCallPhone = hasPermission(Manifest.permission.CALL_PHONE),
            hasNotifications = hasNotif,
            isIgnoringBatteryOptimizations = ignoringBattery,
        )
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
}
