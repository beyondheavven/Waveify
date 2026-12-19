package com.beyondheavven.waveify.core.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.beyondheavven.waveify.theme.LocalGlassAccents
import com.beyondheavven.waveify.theme.WaveifyColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Haze source shared by the screen content; floating glass bars blur what is behind them. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Full-screen backdrop: the deep glass base with glows in the current cover's colours.
 * Everything glassy in the app sits on top of this.
 *
 * With [animated] the glows drift slowly. The main screens keep it still: the glass bars blur
 * this backdrop, and a moving backdrop would force that blur to be redone on every frame.
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, animated: Boolean = false) {
    val palette = WaveifyColors.current
    val accents = LocalGlassAccents.current
    val drift: State<Float> = if (animated) {
        rememberInfiniteTransition(label = "aurora").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
            label = "auroraDrift"
        )
    } else {
        remember { mutableFloatStateOf(0.1f) }
    }
    val glowAlpha = if (palette.isDark) 0.55f else 0.35f
    val blend = lerp(accents.primary, accents.secondary, 0.5f)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(palette.glassBase)
        // Read in the draw phase: drifting only redraws, it never recomposes.
        val angle = drift.value * 2f * PI.toFloat()
        val r = max(size.width, size.height)

        fun glow(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
            val center = Offset(cx, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        glow(
            accents.primary,
            size.width * (0.15f + 0.08f * cos(angle)),
            size.height * (0.12f + 0.05f * sin(angle)),
            r * 0.75f,
            glowAlpha
        )
        glow(
            accents.secondary,
            size.width * (0.9f + 0.06f * sin(angle)),
            size.height * (0.62f + 0.07f * cos(angle)),
            r * 0.7f,
            glowAlpha * 0.85f
        )
        glow(
            blend,
            size.width * (0.45f + 0.1f * sin(angle + 1.3f)),
            size.height * (1.02f + 0.04f * cos(angle)),
            r * 0.55f,
            glowAlpha * 0.6f
        )
        // Soft vignette keeps text readable at the top of the screen.
        drawRect(
            brush = Brush.verticalGradient(
                0f to palette.glassBase.copy(alpha = if (palette.isDark) 0.35f else 0.2f),
                0.35f to Color.Transparent
            )
        )
    }
}

/**
 * Frosted glass for floating bars (navigation, mini player): blurs the content scrolling
 * behind them. On Android 11 and older Haze cannot blur, so a near-opaque fill is used.
 */
@Composable
fun Modifier.glassBar(shape: Shape = RectangleShape): Modifier {
    val palette = WaveifyColors.current
    val hazeState = LocalHazeState.current
    val style = HazeStyle(
        backgroundColor = palette.glassBase,
        tint = HazeTint(palette.glassBarTint),
        blurRadius = 28.dp,
        noiseFactor = 0.06f,
        fallbackTint = HazeTint(palette.glassFallback)
    )
    return this
        .clip(shape)
        .then(if (hazeState != null) Modifier.hazeEffect(state = hazeState, style = style) else Modifier)
}

/** Edge of a glass panel: a hairline that is brighter at the top, like light catching glass. */
@Composable
fun Modifier.glassEdge(shape: Shape = RoundedCornerShape(20.dp)): Modifier {
    val palette = WaveifyColors.current
    return this.border(
        width = 1.dp,
        brush = Brush.verticalGradient(listOf(palette.glassHighlight, palette.subtleBorder)),
        shape = shape
    )
}
