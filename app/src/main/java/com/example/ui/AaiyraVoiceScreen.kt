package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HearingDisabled
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.example.R
import com.example.model.AaiyraRuntimeState
import com.example.model.ActiveToolBadge
import com.example.model.AssistantPhase
import com.example.model.PermissionSnapshot
import com.example.model.ToolKind
import com.example.model.VoicePersona
import com.example.ui.components.GuardrailsSheet
import com.example.ui.components.LivingVoiceOrb
import com.example.ui.components.VoiceWaveformBar
import com.example.ui.theme.AaiyraAmber
import com.example.ui.theme.AaiyraCyan
import com.example.ui.theme.AaiyraIris
import com.example.ui.theme.AaiyraRose
import com.example.ui.theme.AaiyraViolet
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusReady
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VelvetMuted
import com.example.ui.theme.VelvetWhite

@Composable
fun AaiyraVoiceScreen(
    runtimeState: AaiyraRuntimeState,
    permissions: PermissionSnapshot,
    onOrbClick: () -> Unit,
    onToggleBackgroundService: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectVoice: (VoicePersona) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onRequestAllPermissions: () -> Unit,
    onRequestSinglePermission: (String) -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
) {
    var showGuardrailsSheet by remember { mutableStateOf(false) }

    val isLive = runtimeState.phase == AssistantPhase.CONNECTING ||
        runtimeState.phase == AssistantPhase.LISTENING ||
        runtimeState.phase == AssistantPhase.SPEAKING ||
        runtimeState.phase == AssistantPhase.INTERRUPTED ||
        runtimeState.phase == AssistantPhase.THINKING ||
        runtimeState.phase == AssistantPhase.EXECUTING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
    ) {
        // Subtle Ambient Velvet Aura Background Art
        Image(
            painter = painterResource(R.drawable.aaiyra_ambient_aura_1798039957775),
            contentDescription = stringResource(R.string.cd_ambient_aura),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isLive) 0.72f else 0.48f),
        )

        // Vignette gradient to keep orb luminance razor-clean
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.62f),
                            Color.Transparent,
                            ObsidianVoid.copy(alpha = 0.78f),
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            val orbSize = min(maxWidth * 0.76f, maxHeight * 0.44f).coerceIn(200.dp, 340.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top Minimal Brand Bar
                TopVoiceBar(
                    phase = runtimeState.phase,
                    isServiceRunning = runtimeState.isServiceRunning,
                    isMuted = runtimeState.isMuted,
                    hasAllPermissions = permissions.allCoreGranted,
                    onOpenGuardrails = { showGuardrailsSheet = true },
                )

                // Centerpiece Living Voice Stage (Zero Chat, Purely Sonic)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Spacer(modifier = Modifier.weight(1f))

                    // Transient Native Tool Execution Halo Badge (appears briefly only when a tool runs)
                    AnimatedVisibility(
                        visible = runtimeState.activeTool != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f),
                    ) {
                        runtimeState.activeTool?.let { badge ->
                            ToolExecutionPill(badge = badge)
                        }
                    }

                    LivingVoiceOrb(
                        phase = runtimeState.phase,
                        userAmplitude = runtimeState.userAmplitude,
                        assistantAmplitude = runtimeState.assistantAmplitude,
                        wakeEnergyProgress = runtimeState.wakeEnergyProgress,
                        isMuted = runtimeState.isMuted,
                        onClick = onOrbClick,
                        modifier = Modifier.size(orbSize),
                    )

                    // Single Crisp Voice State Label + Ambient Waveform
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val statusText = when {
                            !permissions.hasMicrophone -> stringResource(R.string.status_permission_needed)
                            runtimeState.phase == AssistantPhase.IDLE -> stringResource(R.string.status_idle)
                            runtimeState.phase == AssistantPhase.WAKE_LISTENING -> stringResource(R.string.status_wake_listening)
                            runtimeState.phase == AssistantPhase.CONNECTING -> stringResource(R.string.status_connecting)
                            runtimeState.phase == AssistantPhase.LISTENING -> stringResource(R.string.status_listening)
                            runtimeState.phase == AssistantPhase.SPEAKING -> stringResource(R.string.status_speaking)
                            runtimeState.phase == AssistantPhase.INTERRUPTED -> stringResource(R.string.status_interrupted)
                            runtimeState.phase == AssistantPhase.THINKING -> stringResource(R.string.status_thinking)
                            runtimeState.phase == AssistantPhase.EXECUTING -> stringResource(R.string.status_executing)
                            else -> stringResource(R.string.status_error)
                        }

                        AnimatedContent(
                            targetState = statusText,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "status_headline",
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.headlineLarge,
                                color = if (runtimeState.phase == AssistantPhase.ERROR) StatusError else VelvetWhite,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val hintText = when {
                            !permissions.hasMicrophone -> stringResource(R.string.action_allow_mic)
                            runtimeState.phase == AssistantPhase.ERROR -> runtimeState.errorDetail
                                ?: stringResource(R.string.hint_error_retry)
                            runtimeState.phase == AssistantPhase.IDLE -> stringResource(R.string.hint_idle)
                            runtimeState.phase == AssistantPhase.WAKE_LISTENING -> stringResource(R.string.hint_wake_listening)
                            runtimeState.phase == AssistantPhase.CONNECTING -> stringResource(R.string.hint_connecting)
                            runtimeState.phase == AssistantPhase.LISTENING -> stringResource(R.string.hint_listening)
                            runtimeState.phase == AssistantPhase.SPEAKING -> stringResource(R.string.hint_speaking)
                            else -> runtimeState.selectedVoice.label
                        }

                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (runtimeState.phase == AssistantPhase.ERROR) {
                                StatusError.copy(alpha = 0.85f)
                            } else {
                                VelvetMuted
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        val barAmplitude = when (runtimeState.phase) {
                            AssistantPhase.SPEAKING -> runtimeState.assistantAmplitude
                            AssistantPhase.LISTENING -> if (runtimeState.isMuted) 0f else runtimeState.userAmplitude
                            AssistantPhase.WAKE_LISTENING -> runtimeState.userAmplitude * 0.6f
                            else -> 0.1f
                        }

                        VoiceWaveformBar(
                            phase = runtimeState.phase,
                            amplitude = barAmplitude,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))
                }

                // Bottom Floating Voice Dock
                BottomVoiceDock(
                    phase = runtimeState.phase,
                    isServiceRunning = runtimeState.isServiceRunning,
                    isMuted = runtimeState.isMuted,
                    isLive = isLive,
                    hasMicPermission = permissions.hasMicrophone,
                    onToggleBackground = onToggleBackgroundService,
                    onPrimaryOrbTap = onOrbClick,
                    onToggleMute = onToggleMute,
                    onOpenGuardrails = { showGuardrailsSheet = true },
                )
            }
        }

        if (showGuardrailsSheet) {
            GuardrailsSheet(
                runtimeState = runtimeState,
                permissions = permissions,
                onDismiss = { showGuardrailsSheet = false },
                onSelectVoice = onSelectVoice,
                onToggleWakeWord = onToggleWakeWord,
                onSensitivityChange = onSensitivityChange,
                onRequestAllPermissions = onRequestAllPermissions,
                onRequestSinglePermission = onRequestSinglePermission,
                onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
            )
        }
    }
}

@Composable
private fun TopVoiceBar(
    phase: AssistantPhase,
    isServiceRunning: Boolean,
    isMuted: Boolean,
    hasAllPermissions: Boolean,
    onOpenGuardrails: () -> Unit,
) {
    val dotColor = when {
        phase == AssistantPhase.ERROR -> StatusError
        phase == AssistantPhase.SPEAKING -> AaiyraRose
        phase == AssistantPhase.LISTENING -> if (isMuted) StatusWarning else AaiyraAmber
        phase == AssistantPhase.EXECUTING || phase == AssistantPhase.THINKING -> AaiyraCyan
        isServiceRunning -> AaiyraIris
        else -> VelvetMuted.copy(alpha = 0.5f)
    }

    val chipLabel = when {
        phase == AssistantPhase.SPEAKING ||
            phase == AssistantPhase.LISTENING ||
            phase == AssistantPhase.CONNECTING ||
            phase == AssistantPhase.THINKING ||
            phase == AssistantPhase.EXECUTING ||
            phase == AssistantPhase.INTERRUPTED -> if (isMuted) R.string.chip_muted else R.string.chip_live
        isServiceRunning -> R.string.chip_standby
        else -> R.string.chip_off
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = stringResource(R.string.brand_wordmark),
                style = MaterialTheme.typography.titleLarge,
                color = VelvetWhite,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = dotColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, dotColor.copy(alpha = 0.42f)),
            ) {
                Text(
                    text = stringResource(chipLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = VelvetWhite,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            IconButton(
                onClick = onOpenGuardrails,
                modifier = Modifier.testTag("open_guardrails_top_button"),
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        tint = VelvetWhite,
                        modifier = Modifier.size(22.dp),
                    )
                    if (!hasAllPermissions) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(AaiyraAmber)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolExecutionPill(badge: ActiveToolBadge) {
    val icon = when (badge.kind) {
        ToolKind.OPEN_APP -> Icons.Rounded.Launch
        ToolKind.CALL_CONTACT -> Icons.Rounded.Call
        ToolKind.WHATSAPP -> Icons.Rounded.Forum
        ToolKind.GMAIL -> Icons.Rounded.Email
    }
    val accent = when (badge.isSuccess) {
        true -> StatusReady
        false -> StatusError
        null -> AaiyraCyan
    }

    Surface(
        color = ObsidianSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.testTag("active_tool_pill"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = badge.label,
                style = MaterialTheme.typography.labelLarge,
                color = VelvetWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = when (badge.isSuccess) {
                    false -> Icons.Rounded.ErrorOutline
                    else -> Icons.Rounded.CheckCircle
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun BottomVoiceDock(
    phase: AssistantPhase,
    isServiceRunning: Boolean,
    isMuted: Boolean,
    isLive: Boolean,
    hasMicPermission: Boolean,
    onToggleBackground: () -> Unit,
    onPrimaryOrbTap: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenGuardrails: () -> Unit,
) {
    Surface(
        color = ObsidianDeep.copy(alpha = 0.78f),
        shape = RoundedCornerShape(36.dp),
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.65f)),
        modifier = Modifier
            .padding(bottom = 8.dp)
            .widthIn(min = 248.dp, max = 320.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Background Wake-Word Guard Toggle
            Surface(
                color = if (isServiceRunning) AaiyraIris.copy(alpha = 0.22f) else ObsidianSurface,
                shape = CircleShape,
                border = BorderStroke(
                    1.dp,
                    if (isServiceRunning) AaiyraViolet.copy(alpha = 0.7f) else ObsidianOutline,
                ),
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleBackground)
                    .testTag("toggle_background_service_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isServiceRunning) Icons.Rounded.Hearing else Icons.Rounded.HearingDisabled,
                        contentDescription = stringResource(R.string.cd_background_service_toggle),
                        tint = if (isServiceRunning) VelvetWhite else VelvetMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Center: Primary Wake / Interrupt / Sleep Trigger
            Surface(
                color = if (isLive) AaiyraRose else AaiyraViolet,
                shape = CircleShape,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPrimaryOrbTap)
                    .testTag("dock_primary_voice_button"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.background(
                        Brush.linearGradient(
                            if (isLive) listOf(AaiyraRose, AaiyraAmber)
                            else listOf(AaiyraViolet, AaiyraRose)
                        )
                    ),
                ) {
                    Icon(
                        imageVector = when {
                            !hasMicPermission -> Icons.Rounded.Mic
                            phase == AssistantPhase.SPEAKING -> Icons.Rounded.Stop
                            isLive -> Icons.Rounded.PowerSettingsNew
                            else -> Icons.Rounded.Mic
                        },
                        contentDescription = stringResource(
                            if (isLive) R.string.cd_voice_orb_active else R.string.cd_voice_orb_idle
                        ),
                        tint = ObsidianVoid,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            // Right: Mute during live session OR Guardrails sheet while idle
            Surface(
                color = if (isLive && isMuted) StatusWarning.copy(alpha = 0.2f) else ObsidianSurface,
                shape = CircleShape,
                border = BorderStroke(
                    1.dp,
                    if (isLive && isMuted) StatusWarning.copy(alpha = 0.7f) else ObsidianOutline,
                ),
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable(onClick = if (isLive) onToggleMute else onOpenGuardrails)
                    .testTag(if (isLive) "dock_mute_button" else "dock_guardrails_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isLive && isMuted -> Icons.Rounded.MicOff
                            isLive -> Icons.Rounded.Mic
                            else -> Icons.Rounded.Tune
                        },
                        contentDescription = stringResource(
                            if (isLive) R.string.cd_mute_toggle else R.string.cd_open_settings
                        ),
                        tint = if (isLive && isMuted) StatusWarning else VelvetMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
