package com.beyondheavven.waveify.core.ui.visualizer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember

/**
 * Jumps up on every new beat and fades out. Read `.value` inside a draw lambda so only the
 * drawing is invalidated, not the whole composition.
 */
@Composable
fun rememberBeatFlash(beatCount: Int, beatStrength: Float, fadeMillis: Int = 320): State<Float> {
    val flash = remember { Animatable(0f) }
    LaunchedEffect(beatCount) {
        if (beatCount == 0) return@LaunchedEffect
        flash.snapTo((0.6f + 0.4f * beatStrength).coerceIn(0f, 1f))
        flash.animateTo(0f, animationSpec = tween(fadeMillis, easing = LinearOutSlowInEasing))
    }
    return flash.asState()
}
