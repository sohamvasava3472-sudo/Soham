package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantPhase
import com.example.ui.theme.AaiyraAmber
import com.example.ui.theme.AaiyraCyan
import com.example.ui.theme.AaiyraIris
import com.example.ui.theme.AaiyraRose
import com.example.ui.theme.AaiyraViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import com.example.ui.theme.VelvetWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LivingVoiceOrb(
    phase: AssistantPhase,
    userAmplitude: Float,
    assistantAmplitude: Float,
    wakeEnergyProgress: Float,
    isMuted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val infiniteTransition = rememberInfiniteTransition(label = "orb_oscillator")

    val flowPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flow_phase",
    )

    val fastSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fast_spin",
    )

    val breath by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )

    val activeEnergy = when (phase) {
        AssistantPhase.SPEAKING -> assistantAmplitude.coerceAtLeast(0.18f)
        AssistantPhase.LISTENING -> if (isMuted) 0.02f else userAmplitude.coerceAtLeast(0.08f)
        AssistantPhase.WAKE_LISTENING -> (userAmplitude * 0.45f).coerceAtMost(0.45f)
        AssistantPhase.CONNECTING,
        AssistantPhase.THINKING,
        AssistantPhase.EXECUTING -> 0.42f
        AssistantPhase.INTERRUPTED -> 0.25f
        AssistantPhase.ERROR -> 0.14f
        AssistantPhase.IDLE -> 0.03f
    }

    val smoothEnergy by animateFloatAsState(
        targetValue = activeEnergy,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "smooth_energy",
    )

    val smoothWakeProgress by animateFloatAsState(
        targetValue = if (phase == AssistantPhase.WAKE_LISTENING) wakeEnergyProgress else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "wake_progress",
    )

    val primaryColor by animateColorAsState(
        targetValue = when (phase) {
            AssistantPhase.IDLE -> AaiyraViolet.copy(alpha = 0.72f)
            AssistantPhase.WAKE_LISTENING -> AaiyraIris
            AssistantPhase.CONNECTING -> AaiyraViolet
            AssistantPhase.LISTENING -> if (isMuted) Color(0xFF6B6280) else AaiyraRose
            AssistantPhase.SPEAKING -> AaiyraRose
            AssistantPhase.INTERRUPTED -> AaiyraAmber
            AssistantPhase.THINKING -> AaiyraCyan
            AssistantPhase.EXECUTING -> AaiyraCyan
            AssistantPhase.ERROR -> StatusError
        },
        animationSpec = tween(durationMillis = 320),
        label = "orb_primary_color",
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (phase) {
            AssistantPhase.IDLE -> AaiyraIris.copy(alpha = 0.5f)
            AssistantPhase.WAKE_LISTENING -> AaiyraRose.copy(alpha = 0.75f)
            AssistantPhase.CONNECTING -> AaiyraAmber
            AssistantPhase.LISTENING -> if (isMuted) Color(0xFF4A425D) else AaiyraAmber
            AssistantPhase.SPEAKING -> AaiyraAmber
            AssistantPhase.INTERRUPTED -> AaiyraRose
            AssistantPhase.THINKING -> AaiyraViolet
            AssistantPhase.EXECUTING -> AaiyraRose
            AssistantPhase.ERROR -> AaiyraAmber.copy(alpha = 0.6f)
        },
        animationSpec = tween(durationMillis = 320),
        label = "orb_secondary_color",
    )

    val tertiaryColor by animateColorAsState(
        targetValue = when (phase) {
            AssistantPhase.SPEAKING -> AaiyraViolet
            AssistantPhase.LISTENING -> AaiyraViolet
            AssistantPhase.EXECUTING -> AaiyraAmber
            AssistantPhase.THINKING -> AaiyraIris
            else -> AaiyraViolet
        },
        animationSpec = tween(durationMillis = 320),
        label = "orb_tertiary_color",
    )

    val isActiveSession = phase == AssistantPhase.LISTENING ||
        phase == AssistantPhase.SPEAKING ||
        phase == AssistantPhase.CONNECTING ||
        phase == AssistantPhase.THINKING ||
        phase == AssistantPhase.EXECUTING ||
        phase == AssistantPhase.INTERRUPTED

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = primaryColor),
                onClickLabel = stringResource(
                    if (isActiveSession) R.string.cd_voice_orb_active
                    else R.string.cd_voice_orb_idle
                ),
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .testTag("voice_orb_button"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val baseRadius = maxR * (0.50f + smoothEnergy * 0.09f) * (if (phase == AssistantPhase.IDLE) breath else 1f)

            // 1. Deep Ambient Aura Halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.34f + smoothEnergy * 0.24f),
                        secondaryColor.copy(alpha = 0.16f + smoothEnergy * 0.12f),
                        tertiaryColor.copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR * (0.94f + smoothEnergy * 0.06f),
                ),
                radius = maxR,
                center = center,
            )

            // 2. Subtle Expanding Echo Rings when active
            if (phase != AssistantPhase.IDLE) {
                for (ring in 0..2) {
                    val progress = ((flowPhase / (2f * PI.toFloat())) + ring * 0.33f) % 1f
                    val ringRadius = baseRadius * (1.06f + progress * (0.52f + smoothEnergy * 0.28f))
                    val alpha = (1f - progress) * (0.20f + smoothEnergy * 0.26f)
                    drawCircle(
                        color = if (ring % 2 == 0) primaryColor.copy(alpha = alpha)
                        else secondaryColor.copy(alpha = alpha),
                        radius = ringRadius.coerceAtMost(maxR * 0.98f),
                        center = center,
                        style = Stroke(width = (1.5f + smoothEnergy * 2.5f)),
                    )
                }
            }

            // 3. Organic Harmonic Silk Waveform Blob (Outer & Inner layers)
            for (layer in 0..2) {
                val layerScale = when (layer) {
                    0 -> 1.15f
                    1 -> 1.03f
                    else -> 0.92f
                }
                val layerFreq = when (layer) {
                    0 -> 3.0
                    1 -> 5.0
                    else -> 4.0
                }
                val phaseShift = flowPhase * (if (layer % 2 == 0) 1f else -1.3f) + layer * 1.1f
                val deform = (0.045f + smoothEnergy * 0.16f) * (1f - layer * 0.18f)

                val path = Path()
                val steps = 96
                for (i in 0..steps) {
                    val theta = (i.toFloat() / steps) * (2.0 * PI)
                    val wave1 = sin(theta * layerFreq + phaseShift)
                    val wave2 = cos(theta * (layerFreq + 2.0) - phaseShift * 1.4)
                    val r = baseRadius * layerScale * (1f + (wave1 * 0.65 + wave2 * 0.35).toFloat() * deform)
                    val x = center.x + (cos(theta) * r).toFloat()
                    val y = center.y + (sin(theta) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()

                val layerAlpha = when (layer) {
                    0 -> 0.26f + smoothEnergy * 0.22f
                    1 -> 0.42f + smoothEnergy * 0.24f
                    else -> 0.92f
                }
                val brush = when (layer) {
                    0 -> Brush.sweepGradient(
                        colors = listOf(primaryColor, tertiaryColor, secondaryColor, primaryColor),
                        center = center,
                    )
                    1 -> Brush.linearGradient(
                        colors = listOf(secondaryColor, primaryColor, tertiaryColor),
                        start = Offset(center.x - baseRadius, center.y - baseRadius),
                        end = Offset(center.x + baseRadius, center.y + baseRadius),
                    )
                    else -> Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = 0.95f),
                            primaryColor.copy(alpha = 0.92f),
                            tertiaryColor.copy(alpha = 0.85f),
                            ObsidianVoid.copy(alpha = 0.88f),
                        ),
                        center = Offset(center.x - baseRadius * 0.24f, center.y - baseRadius * 0.26f),
                        radius = baseRadius * 1.28f,
                    )
                }

                drawPath(path = path, brush = brush, alpha = layerAlpha)

                if (layer < 2) {
                    drawPath(
                        path = path,
                        color = VelvetWhite.copy(alpha = 0.14f + smoothEnergy * 0.14f),
                        style = Stroke(width = 1.6f),
                    )
                }
            }

            // 4. Inner Specular Glass Rim
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        VelvetWhite.copy(alpha = 0.45f),
                        Color.Transparent,
                        secondaryColor.copy(alpha = 0.28f),
                    ),
                    start = Offset(center.x - baseRadius * 0.6f, center.y - baseRadius * 0.7f),
                    end = Offset(center.x + baseRadius * 0.6f, center.y + baseRadius * 0.7f),
                ),
                radius = baseRadius * 0.88f,
                center = center,
                style = Stroke(width = 2.2f),
            )

            // 5. Orbital Progress Arc for Connecting / Thinking / Executing
            if (
                phase == AssistantPhase.CONNECTING ||
                phase == AssistantPhase.THINKING ||
                phase == AssistantPhase.EXECUTING
            ) {
                val arcR = baseRadius * 1.24f
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, secondaryColor, primaryColor, VelvetWhite),
                        center = center,
                    ),
                    startAngle = fastSpin,
                    sweepAngle = 145f,
                    useCenter = false,
                    topLeft = Offset(center.x - arcR, center.y - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round),
                )
            }

            // 6. Wake-Word Acoustic Match Ring
            if (phase == AssistantPhase.WAKE_LISTENING && smoothWakeProgress > 0.04f) {
                val wakeR = baseRadius * 1.22f
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(AaiyraIris, AaiyraRose, AaiyraAmber, AaiyraIris),
                        center = center,
                    ),
                    startAngle = -90f,
                    sweepAngle = smoothWakeProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - wakeR, center.y - wakeR),
                    size = Size(wakeR * 2f, wakeR * 2f),
                    style = Stroke(width = 6f, cap = StrokeCap.Round),
                )
            }
        }

        // Tactile Center Voice Glyph
        val centerIcon = when {
            isMuted && isActiveSession -> Icons.Rounded.MicOff
            phase == AssistantPhase.SPEAKING -> Icons.Rounded.GraphicEq
            phase == AssistantPhase.WAKE_LISTENING -> Icons.Rounded.Hearing
            phase == AssistantPhase.CONNECTING || phase == AssistantPhase.THINKING -> Icons.Rounded.AutoAwesome
            phase == AssistantPhase.EXECUTING -> Icons.Rounded.Bolt
            phase == AssistantPhase.ERROR -> Icons.Rounded.Refresh
            else -> Icons.Rounded.Mic
        }

        Icon(
            imageVector = centerIcon,
            contentDescription = null,
            tint = VelvetWhite.copy(alpha = if (phase == AssistantPhase.IDLE) 0.82f else 0.96f),
            modifier = Modifier.size(46.dp),
        )
    }
}
