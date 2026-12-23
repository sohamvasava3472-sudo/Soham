package com.example.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AssistantPhase {
    IDLE,
    WAKE_LISTENING,
    CONNECTING,
    LISTENING,
    SPEAKING,
    INTERRUPTED,
    THINKING,
    EXECUTING,
    ERROR,
}

enum class VoicePersona(val apiVoiceName: String, val label: String) {
    AOEDE("Aoede", "Aoede"),
    LEDA("Leda", "Leda"),
    KORE("Kore", "Kore"),
}

enum class ToolKind {
    OPEN_APP,
    CALL_CONTACT,
    WHATSAPP,
    GMAIL,
}

data class ActiveToolBadge(
    val kind: ToolKind,
    val label: String,
    val isSuccess: Boolean? = null,
)

data class PermissionSnapshot(
    val hasMicrophone: Boolean = false,
    val hasContacts: Boolean = false,
    val hasCallPhone: Boolean = false,
    val hasNotifications: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = false,
) {
    val allCoreGranted: Boolean
        get() = hasMicrophone && hasContacts && hasCallPhone && hasNotifications
}

data class AaiyraRuntimeState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val isServiceRunning: Boolean = false,
    val isMuted: Boolean = false,
    val userAmplitude: Float = 0f,
    val assistantAmplitude: Float = 0f,
    val wakeEnergyProgress: Float = 0f,
    val activeTool: ActiveToolBadge? = null,
    val errorDetail: String? = null,
    val selectedVoice: VoicePersona = VoicePersona.AOEDE,
    val wakeSensitivity: Float = 0.62f,
    val backgroundWakeEnabled: Boolean = true,
)

object AaiyraStateBus {
    private val _state = MutableStateFlow(AaiyraRuntimeState())
    val state: StateFlow<AaiyraRuntimeState> = _state.asStateFlow()

    fun update(transform: (AaiyraRuntimeState) -> AaiyraRuntimeState) {
        _state.update(transform)
    }

    fun setPhase(phase: AssistantPhase, errorDetail: String? = null) {
        _state.update {
            it.copy(
                phase = phase,
                errorDetail = if (phase == AssistantPhase.ERROR) errorDetail else null,
            )
        }
    }

    fun setAmplitudes(user: Float? = null, assistant: Float? = null, wakeProgress: Float? = null) {
        _state.update {
            it.copy(
                userAmplitude = user?.coerceIn(0f, 1f) ?: it.userAmplitude,
                assistantAmplitude = assistant?.coerceIn(0f, 1f) ?: it.assistantAmplitude,
                wakeEnergyProgress = wakeProgress?.coerceIn(0f, 1f) ?: it.wakeEnergyProgress,
            )
        }
    }

    fun setActiveTool(badge: ActiveToolBadge?) {
        _state.update { it.copy(activeTool = badge) }
    }
}
