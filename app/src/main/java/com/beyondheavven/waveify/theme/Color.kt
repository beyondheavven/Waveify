package com.beyondheavven.waveify.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val WaveifyRed = Color(0xFFE50914)
val WaveifyRedDark = Color(0xFFB1060E)
val WaveifyRedLight = Color(0xFFFF5963)
val DarkBackground = Color(0xFF0B0B0D)

private val LightText = Color(0xFF14131A)
private val LightTextSecondary = Color(0xFF55545F)
private val LightTextMuted = Color(0xFF8A8996)

private val DarkText = Color(0xFFF5F5FA)
private val DarkTextSecondary = Color(0xFFBDBCCB)
private val DarkTextMuted = Color(0xFF8E8D9E)

/** Deep base under the aurora; the cover colours glow on top of it. */
val GlassDarkBase = Color(0xFF07070C)
val GlassLightBase = Color(0xFFF1F0F6)

/**
 * Base schemes. Primary is only a placeholder: [WaveifyTheme] replaces the accent colours
 * with the current cover's tint. Surfaces are translucent so the aurora shows through.
 */
val LightWaveifyColorScheme = lightColorScheme(
    primary = Color(0xFF6A5CFF),
    onPrimary = Color.White,
    primaryContainer = Color(0x226A5CFF),
    onPrimaryContainer = Color(0xFF2B2370),
    secondary = LightTextSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0x99FFFFFF),
    onSecondaryContainer = LightText,
    background = GlassLightBase,
    onBackground = LightText,
    surface = Color(0xB3FFFFFF),
    onSurface = LightText,
    surfaceVariant = Color(0x80FFFFFF),
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0x26000000),
    outlineVariant = Color(0x14000000),
    error = Color(0xFFD03A4A),
    onError = Color.White,
    errorContainer = Color(0x26D03A4A),
    onErrorContainer = Color(0xFF6E1420),
    scrim = Color(0xFF000000)
)

val DarkWaveifyColorScheme = darkColorScheme(
    primary = Color(0xFF8B7CFF),
    onPrimary = GlassDarkBase,
    primaryContainer = Color(0x338B7CFF),
    onPrimaryContainer = Color(0xFFE4E0FF),
    secondary = DarkTextSecondary,
    onSecondary = GlassDarkBase,
    secondaryContainer = Color(0x1FFFFFFF),
    onSecondaryContainer = DarkText,
    background = GlassDarkBase,
    onBackground = DarkText,
    surface = Color(0x1AFFFFFF),
    onSurface = DarkText,
    surfaceVariant = Color(0x14FFFFFF),
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x1AFFFFFF),
    error = Color(0xFFFF8A95),
    onError = GlassDarkBase,
    errorContainer = Color(0x33FF8A95),
    onErrorContainer = Color(0xFFFFDDE1),
    scrim = Color(0xFF000000)
)

data class WaveifyPalette(
    val isDark: Boolean,
    val success: Color,
    val successContainer: Color,
    val errorContainer: Color,
    val infoContainer: Color,
    /** Glass fill for cards and panels. */
    val elevatedSurface: Color,
    /** Hairline edge of glass panels. */
    val subtleBorder: Color,
    val muted: Color,
    val waveBackground: Color,
    val waveGrid: Color,
    val coverPlaceholder: Color,
    val spotify: Color,
    val soundcloud: Color,
    /** Solid base under the aurora. */
    val glassBase: Color,
    /** Tint laid over the blur of floating bars (navigation, mini player). */
    val glassBarTint: Color,
    /** Used instead of blur on Android 11 and older. */
    val glassFallback: Color,
    /** Top edge highlight of glass panels. */
    val glassHighlight: Color
)

val LightWaveifyPalette = WaveifyPalette(
    isDark = false,
    success = Color(0xFF16803C),
    successContainer = Color(0x2616803C),
    errorContainer = Color(0x26D03A4A),
    infoContainer = Color(0xB3FFFFFF),
    elevatedSurface = Color(0x8CFFFFFF),
    subtleBorder = Color(0x1F000000),
    muted = LightTextMuted,
    waveBackground = Color(0x80FFFFFF),
    waveGrid = Color(0x1F000000),
    coverPlaceholder = Color(0x80FFFFFF),
    spotify = Color(0xFF16803C),
    soundcloud = Color(0xFFE26200),
    glassBase = GlassLightBase,
    glassBarTint = Color(0x99FFFFFF),
    glassFallback = Color(0xE6F7F6FB),
    glassHighlight = Color(0xCCFFFFFF)
)

val DarkWaveifyPalette = WaveifyPalette(
    isDark = true,
    success = Color(0xFF5DD18A),
    successContainer = Color(0x265DD18A),
    errorContainer = Color(0x26FF8A95),
    infoContainer = Color(0x1FFFFFFF),
    elevatedSurface = Color(0x14FFFFFF),
    subtleBorder = Color(0x1FFFFFFF),
    muted = DarkTextMuted,
    waveBackground = Color(0x0FFFFFFF),
    waveGrid = Color(0x26FFFFFF),
    coverPlaceholder = Color(0x1AFFFFFF),
    spotify = Color(0xFF5DD18A),
    soundcloud = Color(0xFFFF9A5C),
    glassBase = GlassDarkBase,
    glassBarTint = Color(0x66101018),
    glassFallback = Color(0xE6101018),
    glassHighlight = Color(0x33FFFFFF)
)

val LocalWaveifyPalette = staticCompositionLocalOf { LightWaveifyPalette }

object WaveifyColors {
    val current: WaveifyPalette
        @Composable get() = LocalWaveifyPalette.current
}
