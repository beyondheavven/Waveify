package com.beyondheavven.waveify
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.beyondheavven.waveify.core.ui.glass.AuroraBackground
import com.beyondheavven.waveify.core.ui.glass.LocalHazeState
import com.beyondheavven.waveify.core.ui.glass.glassBar
import com.beyondheavven.waveify.feature.player.cover.CoverTintManager
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.beyondheavven.waveify.core.ui.adaptive.AdaptiveContent
import com.beyondheavven.waveify.core.ui.adaptive.LocalWindowLayout
import com.beyondheavven.waveify.core.ui.adaptive.ProvideWindowLayout
import com.beyondheavven.waveify.navigation.WaveifyNavigationRail
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.beyondheavven.waveify.data.soundcloud.auth.SoundCloudAuthManager
import com.beyondheavven.waveify.feature.player.spotify.SpotifyPlayerManager
import com.beyondheavven.waveify.feature.player.visualizer.AudioPermissionManager
import com.beyondheavven.waveify.core.storage.AsciiSettings
import com.beyondheavven.waveify.navigation.NavigationBar
import com.beyondheavven.waveify.navigation.NavigationItem
import com.beyondheavven.waveify.feature.player.MiniPlayer
import com.beyondheavven.waveify.feature.player.PlayerModal
import com.beyondheavven.waveify.feature.home.HomeScreen
import com.beyondheavven.waveify.feature.library.LibraryScreen
import com.beyondheavven.waveify.feature.profile.ProfileScreen
import com.beyondheavven.waveify.feature.search.SearchScreen
import com.beyondheavven.waveify.feature.settings.SettingsScreen
import com.beyondheavven.waveify.theme.AppearanceSettings
import com.beyondheavven.waveify.theme.WaveifyTheme

class MainActivity : ComponentActivity() {

    private val requestRecordAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        AudioPermissionManager.onPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AudioPermissionManager.register(requestRecordAudioPermission)
        enableEdgeToEdge()
        AsciiSettings.init(this)
        AppearanceSettings.init(this)
        SoundCloudAuthManager.init(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU){
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        setContent {
            val themeMode = AppearanceSettings.themeMode
            val coverTint by CoverTintManager.tint.collectAsState()
            WaveifyTheme(themeMode = themeMode, tint = coverTint) {
                ProvideWindowLayout {
                    WaveifyApp()
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        SpotifyPlayerManager.disconnect()
    }
}

/**
 * Screens scroll over the cover-tinted aurora; navigation and the mini player float on top
 * as frosted glass that blurs whatever scrolls behind them.
 */
@Composable
private fun WaveifyApp() {
    val layout = LocalWindowLayout.current
    val density = LocalDensity.current
    val hazeState = rememberHazeState()
    var currentTab by rememberSaveable { mutableStateOf(NavigationItem.HOME) }
    var isFullPlayerVisible by rememberSaveable { mutableStateOf(false) }
    var bottomBarHeight by remember { mutableStateOf(0.dp) }
    var railWidth by remember { mutableStateOf(0.dp) }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val contentPadding = PaddingValues(top = topInset, bottom = bottomBarHeight)

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(hazeState)
            ) {
                AuroraBackground()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = if (layout.useNavigationRail) railWidth else 0.dp)
                ) {
                    AdaptiveContent {
                        // Screens cross-fade with a slight rise instead of snapping.
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                (fadeIn(tween(220, delayMillis = 40)) +
                                    slideInVertically(tween(260)) { it / 40 }) togetherWith
                                    fadeOut(tween(120))
                            },
                            label = "tab"
                        ) { tab ->
                            TabContent(
                                tab = tab,
                                padding = contentPadding,
                                onTabChange = { currentTab = it }
                            )
                        }
                    }
                }
            }

            if (layout.useNavigationRail) {
                WaveifyNavigationRail(
                    selectedItem = currentTab,
                    onItemSelected = { currentTab = it },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .onSizeChanged { railWidth = with(density) { it.width.toDp() } }
                        .glassBar()
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = if (layout.useNavigationRail) railWidth else 0.dp)
                    .onSizeChanged { bottomBarHeight = with(density) { it.height.toDp() } }
                    .then(if (layout.useNavigationRail) Modifier else Modifier.glassBar())
                    .then(if (layout.useNavigationRail) Modifier.navigationBarsPadding() else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = layout.maxContentWidth)
                ) {
                    MiniPlayer(
                        onClick = { isFullPlayerVisible = true },
                        floating = layout.useNavigationRail
                    )
                }
                if (!layout.useNavigationRail) {
                    NavigationBar(
                        selectedItem = currentTab,
                        onItemSelected = { currentTab = it }
                    )
                }
            }
        }
    }

    if (isFullPlayerVisible) {
        PlayerModal(onDismiss = { isFullPlayerVisible = false })
    }
}

@Composable
private fun TabContent(
    tab: NavigationItem,
    padding: PaddingValues,
    onTabChange: (NavigationItem) -> Unit
) {
    when (tab) {
        NavigationItem.HOME -> HomeScreen(
            padding = padding,
            onNavigateToLibrary = { onTabChange(NavigationItem.LIBRARY) },
            onNavigateToProfile = { onTabChange(NavigationItem.PROFILE) }
        )

        NavigationItem.SEARCH -> SearchScreen(
            padding = padding,
            onNavigateToProfile = { onTabChange(NavigationItem.PROFILE) }
        )

        NavigationItem.LIBRARY -> LibraryScreen(
            padding = padding,
            onNavigationToProfile = { onTabChange(NavigationItem.PROFILE) }
        )

        NavigationItem.PROFILE -> ProfileScreen(
            padding = padding,
            onNavigateToSettings = { onTabChange(NavigationItem.SETTINGS) }
        )

        NavigationItem.SETTINGS -> SettingsScreen(
            padding = padding,
            onNavigateToProfile = { onTabChange(NavigationItem.PROFILE) }
        )
    }
}
