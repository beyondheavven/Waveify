package com.beyondheavven.waveify.theme

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.beyondheavven.waveify.core.color.CoverTint

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

object AppearanceSettings {

    private const val PREFS_NAME = "waveify_appearance_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    private var prefs: SharedPreferences? = null
    private val _themeMode = mutableStateOf(ThemeMode.DARK)

    val themeMode: ThemeMode get() = _themeMode.value

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs?.edit()?.putString(KEY_THEME_MODE, mode.name)?.apply()
    }

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs?.getString(KEY_THEME_MODE, ThemeMode.DARK.name)
        _themeMode.value = runCatching {
            ThemeMode.valueOf(saved ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)
    }
}

/** The two accent colours of the current cover, animated, for glass and aurora. */
@Immutable
data class GlassAccents(val primary: Color, val secondary: Color)

val LocalGlassAccents = staticCompositionLocalOf {
    GlassAccents(Color(CoverTint.Default.primary), Color(CoverTint.Default.secondary))
}

@Composable
fun WaveifyTheme(
    themeMode: ThemeMode = AppearanceSettings.themeMode,
    tint: CoverTint = CoverTint.Default,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val base = if (darkTheme) DarkWaveifyColorScheme else LightWaveifyColorScheme
    val palette = if (darkTheme) DarkWaveifyPalette else LightWaveifyPalette

    // On light glass the bright cover colour is deepened so white text on it stays readable.
    val targetPrimary = Color(tint.primary).let { if (darkTheme) it else lerp(it, Color.Black, 0.28f) }
    val targetSecondary = Color(tint.secondary).let { if (darkTheme) it else lerp(it, Color.Black, 0.28f) }
    val primary by animateColorAsState(targetPrimary, animationSpec = tween(900), label = "accentPrimary")
    val secondary by animateColorAsState(targetSecondary, animationSpec = tween(900), label = "accentSecondary")

    val colorScheme = base.copy(
        primary = primary,
        onPrimary = if (darkTheme) GlassDarkBase else Color.White,
        primaryContainer = primary.copy(alpha = if (darkTheme) 0.22f else 0.16f),
        onPrimaryContainer = if (darkTheme) lerp(primary, Color.White, 0.6f) else lerp(primary, Color.Black, 0.45f),
        tertiary = secondary,
        onTertiary = if (darkTheme) GlassDarkBase else Color.White,
        surfaceTint = primary
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalWaveifyPalette provides palette,
        LocalGlassAccents provides GlassAccents(primary, secondary)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
