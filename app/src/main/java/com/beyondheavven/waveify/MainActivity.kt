package com.beyondheavven.waveify
import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
            WaveifyTheme(themeMode = themeMode) {
                ProvideWindowLayout {
                    val layout = LocalWindowLayout.current
                    var currentTab by rememberSaveable { mutableStateOf(NavigationItem.HOME) }
                    var isFullPlayerVisible by rememberSaveable { mutableStateOf(false) }

                    val miniPlayer: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentWidth(Alignment.CenterHorizontally)
                                .widthIn(max = layout.maxContentWidth)
                        ) {
                            MiniPlayer(onClick = { isFullPlayerVisible = true })
                        }
                    }

                    if (layout.useNavigationRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            WaveifyNavigationRail(
                                selectedItem = currentTab,
                                onItemSelected = { currentTab = it }
                            )
                            Scaffold(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.background,
                                bottomBar = {
                                    Column(modifier = Modifier.navigationBarsPadding()) {
                                        miniPlayer()
                                    }
                                }
                            ) { innerPadding ->
                                AdaptiveContent {
                                    TabContent(
                                        tab = currentTab,
                                        padding = innerPadding,
                                        onTabChange = { currentTab = it }
                                    )
                                }
                            }
                        }
                    } else {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = MaterialTheme.colorScheme.background,
                            bottomBar = {
                                Column {
                                    miniPlayer()
                                    NavigationBar(
                                        selectedItem = currentTab,
                                        onItemSelected = { currentTab = it }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            AdaptiveContent {
                                TabContent(
                                    tab = currentTab,
                                    padding = innerPadding,
                                    onTabChange = { currentTab = it }
                                )
                            }
                        }
                    }

                    if (isFullPlayerVisible) {
                        PlayerModal(onDismiss = { isFullPlayerVisible = false })
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        SpotifyPlayerManager.disconnect()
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
