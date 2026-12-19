package com.beyondheavven.waveify.core.ui.visualizer

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.beyondheavven.waveify.core.audio.AudioLevels
import com.beyondheavven.waveify.core.color.CoverTint
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Rounded spectrum bars mirrored around the centre line, bass on the left. Coloured with the
 * cover's accents. Bars glide between audio frames at the display's frame rate, so the
 * 20 fps audio capture still looks smooth. Without real audio a gentle synthetic pulse plays.
 *
 * [levels] is read only inside the frame loop, so new audio frames redraw the bars without
 * recomposing the screen that hosts them.
 */
@Composable
fun SpectrumBars(
    levels: () -> AudioLevels,
    isPlaying: Boolean,
    tint: CoverTint,
    barCount: Int,
    modifier: Modifier = Modifier,
    barSpacing: Dp = 3.dp,
    glow: Boolean = true,
) {
    val currentLevels by rememberUpdatedState(levels)
    val playing by rememberUpdatedState(isPlaying)

    val display = remember(barCount) { FloatArray(barCount) }
    val target = remember(barCount) { FloatArray(barCount) }
    var frameTick by remember { mutableLongStateOf(0L) }
    // Beat flash lives in the frame loop too: it jumps on a new beat and fades over ~360 ms.
    val flashState = remember { FloatArray(1) }

    LaunchedEffect(barCount) {
        var lastNanos = 0L
        var lastBeat = -1
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1e9f).coerceIn(0f, 0.1f)
                lastNanos = now
                val audio = currentLevels()
                if (lastBeat == -1) lastBeat = audio.beatCount
                if (audio.beatCount != lastBeat) {
                    lastBeat = audio.beatCount
                    flashState[0] = (0.6f + 0.4f * audio.beatStrength).coerceIn(0f, 1f)
                } else {
                    flashState[0] = max(0f, flashState[0] - dt / FLASH_SECONDS)
                }
                val real = playing && audio.hasSignal && audio.bands.isNotEmpty()
                when {
                    real -> groupBands(audio.bands, target)
                    playing -> syntheticBands(now / 1e9f, target)
                    else -> target.fill(0f)
                }
                var moving = false
                for (i in display.indices) {
                    val speed = if (target[i] > display[i]) 28f else 9f
                    val step = (target[i] - display[i]) * min(1f, speed * dt)
                    display[i] += step
                    if (abs(step) > 0.0005f || display[i] > 0.001f) moving = true
                }
                if (moving || playing) frameTick = now
            }
        }
    }

    val primary = Color(tint.primary)
    val secondary = Color(tint.secondary)

    Canvas(modifier = modifier) {
        frameTick // read so every animation frame redraws
        val flash = if (isPlaying) flashState[0] else 0f
        val spacing = barSpacing.toPx()
        val barWidth = max(1f, (size.width - spacing * (barCount - 1)) / barCount)
        val centerY = size.height / 2f
        val brush = Brush.horizontalGradient(listOf(primary, secondary), startX = 0f, endX = size.width)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until barCount) {
            val value = (display[i] * (1f + 0.18f * flash)).coerceIn(0f, 1f)
            val barHeight = max(barWidth, value * size.height)
            val left = i * (barWidth + spacing)
            if (glow && value > 0.05f) {
                val pad = barWidth * 0.6f
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left - pad / 2f, centerY - barHeight / 2f - pad / 2f),
                    size = Size(barWidth + pad, barHeight + pad),
                    cornerRadius = CornerRadius((barWidth + pad) / 2f, (barWidth + pad) / 2f),
                    alpha = 0.12f + 0.25f * flash
                )
            }
            drawRoundRect(
                brush = brush,
                topLeft = Offset(left, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
                alpha = if (isPlaying) 0.95f else 0.45f
            )
        }
    }
}

private const val FLASH_SECONDS = 0.36f

/** Squeezes the analyser's bands into [out].size bars, taking the loudest band of each group. */
private fun groupBands(bands: FloatArray, out: FloatArray) {
    val n = out.size
    for (i in 0 until n) {
        val from = i * bands.size / n
        val to = max(from + 1, (i + 1) * bands.size / n)
        var peak = 0f
        for (j in from until min(to, bands.size)) peak = max(peak, bands[j])
        out[i] = peak
    }
}

/** Calm 120 BPM pulse used when real audio is unavailable. */
private fun syntheticBands(timeSeconds: Float, out: FloatArray) {
    val beatPhase = (timeSeconds % 0.5f) / 0.5f
    val kick = exp(-beatPhase * 6f)
    val n = out.size
    for (i in 0 until n) {
        val f = i / max(1, n - 1).toFloat()
        val shimmer = abs(sin(timeSeconds * (1.3f + i * 0.37f) + i * 1.7f))
        out[i] = (0.12f + (1f - f) * 0.55f * kick + 0.28f * shimmer * (0.4f + 0.6f * f)).coerceIn(0f, 1f)
    }
}
