package com.beyondheavven.waveify.core.ui.visualizer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.beyondheavven.waveify.core.model.TrackSource
import com.beyondheavven.waveify.theme.WaveifyColors
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun WaveifyVisualizer(
    source: TrackSource?,
    isPlaying: Boolean,
    realWaveData: ByteArray?,
    modifier: Modifier = Modifier
) {
    val palette = WaveifyColors.current
    val accent = when (source) {
        TrackSource.SPOTIFY -> palette.spotify
        TrackSource.SOUNDCLOUD -> palette.soundcloud
        else -> MaterialTheme.colorScheme.primary
    }
    val beamBrush = Brush.horizontalGradient(
        0f to accent.copy(alpha = 0.35f),
        0.25f to accent,
        0.65f to MaterialTheme.colorScheme.primary,
        1f to accent.copy(alpha = 0.7f)
    )

    val waveformData = remember(realWaveData) {
        val buckets = FloatArray(16)
        if (realWaveData != null && realWaveData.isNotEmpty()) {
            val bucketSize = (realWaveData.size / buckets.size).coerceAtLeast(1)
            for (bucket in buckets.indices) {
                val start = bucket * bucketSize
                val end = (start + bucketSize).coerceAtMost(realWaveData.size)
                if (start < end) {
                    var sum = 0L
                    for (i in start until end) {
                        val sample = (realWaveData[i].toInt() and 0xFF) - 128
                        sum += sample * sample
                    }
                    buckets[bucket] = (sqrt(sum / (end - start).toFloat()) / 64f).coerceIn(0f, 1f)
                }
            }
        }
        var total = 0f
        for (value in buckets) total += value
        buckets to (total / buckets.size)
    }
    val waveformBuckets = waveformData.first
    val realLevel = waveformData.second
    val hasRealLevel = source == TrackSource.SOUNDCLOUD && realLevel > 0.01f

    val pulse = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            pulse.snapTo(0.5f)
            pulse.animateTo(
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
        } else {
            pulse.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessMedium))
        }
    }
    val pulseValue by remember { derivedStateOf { pulse.value } }
    val waveLevel = animateFloatAsState(
        targetValue = if (hasRealLevel && isPlaying) realLevel else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 260f
        ),
        label = "waveLevel"
    )
    val levelValue by waveLevel

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.waveBackground)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val centerY = height / 2f

            for (i in 1 until 8) {
                val x = width * (i / 8f)
                drawLine(palette.waveGrid, Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
            }
            for (i in 1 until 4) {
                val y = height * (i / 4f)
                drawLine(palette.waveGrid, Offset(0f, y), Offset(width, y), strokeWidth = 1f)
            }
            drawLine(
                color = palette.waveGrid.copy(alpha = 0.9f),
                start = Offset(0f, centerY),
                end = Offset(width, centerY),
                strokeWidth = 1.5f
            )

            val points = 72
            val step = width / points
            val levelGain = if (hasRealLevel) 0.6f + levelValue * 0.4f else 1f
            val amplitude = 16f * pulseValue * levelGain
            val path = Path().apply {
                moveTo(0f, centerY)
                var x = 0f
                for (i in 0..points) {
                    val normX = i / points.toFloat()
                    val envelope = sin(normX * Math.PI.toFloat())
                    val localGain = if (hasRealLevel) {
                        val position = normX * (waveformBuckets.size - 1)
                        val index = position.toInt().coerceIn(0, waveformBuckets.size - 2)
                        val fraction = position - index
                        val bucketLevel =
                            waveformBuckets[index] * (1f - fraction) + waveformBuckets[index + 1] * fraction
                        0.75f + bucketLevel * 0.45f
                    } else {
                        1f
                    }
                    val harmonic =
                        sin(normX * 12f * Math.PI.toFloat()) * 0.55f +
                            sin(normX * 26f * Math.PI.toFloat()) * (0.2f + (pulseValue - 0.5f) * 0.06f) +
                            sin(normX * 5f * Math.PI.toFloat()) * 0.18f +
                            sin(normX * 61f * Math.PI.toFloat()) * 0.07f
                    val y = (centerY + harmonic * envelope * amplitude * localGain).coerceIn(4f, height - 4f)
                    lineTo(x, y)
                    x += step
                }
            }

            drawPath(
                path = path,
                color = accent.copy(alpha = 0.22f),
                style = Stroke(
                    width = 8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            drawPath(
                path = path,
                brush = beamBrush,
                style = Stroke(
                    width = 2.4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
