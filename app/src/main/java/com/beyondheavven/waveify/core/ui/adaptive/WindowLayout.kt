package com.beyondheavven.waveify.core.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Material window size buckets, computed from the window width in dp. */
enum class WindowWidthClass { COMPACT, MEDIUM, EXPANDED }

/**
 * Layout decisions for the current window. Built only from common Compose APIs, so it works
 * unchanged in Compose Multiplatform (Android and iOS).
 */
@Immutable
data class WindowLayout(
    val width: Dp,
    val height: Dp,
    val widthClass: WindowWidthClass,
) {
    /** Phone in landscape: wide but very short. */
    val isShortLandscape: Boolean get() = height < 480.dp && width > height

    /** Side rail instead of the bottom bar on tablets, foldables and phones in landscape. */
    val useNavigationRail: Boolean get() = widthClass != WindowWidthClass.COMPACT || isShortLandscape

    /** Full player puts the cover next to the controls instead of above them. */
    val playerTwoPane: Boolean get() = width > height && width >= 560.dp

    /** Content stops growing past this width and is centred. */
    val maxContentWidth: Dp get() = when (widthClass) {
        WindowWidthClass.COMPACT -> Dp.Infinity
        WindowWidthClass.MEDIUM -> 720.dp
        WindowWidthClass.EXPANDED -> 960.dp
    }

    val horizontalPadding: Dp get() = when (widthClass) {
        WindowWidthClass.COMPACT -> 20.dp
        WindowWidthClass.MEDIUM -> 28.dp
        WindowWidthClass.EXPANDED -> 32.dp
    }

    /** Size of album/track cards in the home carousels. */
    val cardSize: Dp get() = when (widthClass) {
        WindowWidthClass.COMPACT -> 132.dp
        WindowWidthClass.MEDIUM -> 152.dp
        WindowWidthClass.EXPANDED -> 172.dp
    }

    companion object {
        fun from(width: Dp, height: Dp) = WindowLayout(
            width = width,
            height = height,
            widthClass = when {
                width < 600.dp -> WindowWidthClass.COMPACT
                width < 840.dp -> WindowWidthClass.MEDIUM
                else -> WindowWidthClass.EXPANDED
            },
        )

        val Default = from(width = 400.dp, height = 800.dp)
    }
}

val LocalWindowLayout = staticCompositionLocalOf { WindowLayout.Default }

/** Measures the window and provides [LocalWindowLayout] to [content]. */
@Composable
fun ProvideWindowLayout(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layout = WindowLayout.from(maxWidth, maxHeight)
        CompositionLocalProvider(LocalWindowLayout provides layout) {
            content()
        }
    }
}

/** Centres [content] and limits its width on large screens. */
@Composable
fun AdaptiveContent(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val layout = LocalWindowLayout.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = layout.maxContentWidth),
    ) {
        content()
    }
}
