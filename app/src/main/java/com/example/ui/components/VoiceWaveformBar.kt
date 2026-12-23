package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.model.AssistantPhase
import com.example.ui.theme.AaiyraAmber
import com.example.ui.theme.AaiyraCyan
import com.example.ui.theme.AaiyraIris
import com.example.ui.theme.AaiyraRose
import com.example.ui.theme.AaiyraViolet
import com.example.ui.theme.StatusError
import com.example.ui.theme.VelvetDim
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceWaveformBar(
    phase: AssistantPhase,
    amplitude: Float,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "wave_bars")
    val tick by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_tick",
    )

    val activeColorStart = when (phase) {
        AssistantPhase.SPEAKING -> AaiyraRose
        AssistantPhase.LISTENING -> AaiyraAmber
        AssistantPhase.WAKE_LISTENING -> AaiyraIris
        AssistantPhase.THINKING, AssistantPhase.EXECUTING -> AaiyraCyan
        AssistantPhase.ERROR -> StatusError
        AssistantPhase.CONNECTING -> AaiyraViolet
        AssistantPhase.INTERRUPTED -> AaiyraAmber
        AssistantPhase.IDLE -> VelvetDim.copy(alpha = 0.4f)
    }

    val activeColorEnd = when (phase) {
        AssistantPhase.SPEAKING -> AaiyraAmber
        AssistantPhase.LISTENING -> AaiyraRose
        AssistantPhase.WAKE_LISTENING -> AaiyraRose.copy(alpha = 0.7f)
        AssistantPhase.THINKING, AssistantPhase.EXECUTING -> AaiyraViolet
        AssistantPhase.ERROR -> AaiyraRose
        else -> AaiyraViolet
    }

    Canvas(
        modifier = modifier
            .width(184.dp)
            .height(28.dp)
    ) {
        val barCount = 15
        val gap = size.width / (barCount * 2f)
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val centerIdx = (barCount - 1) / 2f
        val brush = Brush.horizontalGradient(listOf(activeColorStart, activeColorEnd))

        for (i in 0 until barCount) {
            val dist = abs(i - centerIdx) / centerIdx
            val envelope = (1f - dist * 0.72f).coerceIn(0.2f, 1f)
            val baseHeight = when (phase) {
                AssistantPhase.IDLE -> 0.14f
                AssistantPhase.WAKE_LISTENING -> 0.18f + amplitude * 0.38f
                AssistantPhase.CONNECTING,
                AssistantPhase.THINKING,
                AssistantPhase.EXECUTING -> 0.32f + 0.25f * abs(sin(tick * 1.4f + i * 0.5f))
                AssistantPhase.SPEAKING -> 0.22f + amplitude * 0.78f
                AssistantPhase.LISTENING -> 0.18f + amplitude * 0.76f
                AssistantPhase.INTERRUPTED -> 0.30f
                AssistantPhase.ERROR -> 0.16f
            }
            val wave = if (phase == AssistantPhase.IDLE) {
                1f
            } else {
                0.55f + 0.45f * abs(sin(tick * 2f + i * 0.65f))
            }
            val barHeight = (size.height * baseHeight * envelope * wave)
                .coerceIn(4.dp.toPx(), size.height)

            val x = i * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
