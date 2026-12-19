package com.beyondheavven.waveify.feature.player

import androidx.compose.foundation.background
import android.os.Build
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.beyondheavven.waveify.core.ui.glass.AuroraBackground
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.beyondheavven.waveify.core.ui.adaptive.LocalWindowLayout
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.beyondheavven.waveify.core.player.RepeatMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beyondheavven.waveify.core.model.TrackSource
import com.beyondheavven.waveify.core.model.formatDuration
import com.beyondheavven.waveify.feature.player.soundcloud.SoundCloudPlayerManager
import com.beyondheavven.waveify.feature.player.spotify.SpotifyPlayerManager
import com.beyondheavven.waveify.feature.player.cover.CoverTintManager
import com.beyondheavven.waveify.feature.player.visualizer.AudioReactiveEngine
import com.beyondheavven.waveify.feature.player.waveify.WaveifyPlayer
import com.beyondheavven.waveify.core.ui.cover.CoverSize
import com.beyondheavven.waveify.core.ui.cover.WaveifyCover
import com.beyondheavven.waveify.core.ui.visualizer.WaveifyVisualizer
import com.beyondheavven.waveify.theme.WaveifyColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerModal(
    onDismiss: () -> Unit
) {
    val track = WaveifyPlayer.currentTrack ?: return
    val context = LocalContext.current
    val palette = WaveifyColors.current
    val isPlaying = when (track.source) {
        TrackSource.SOUNDCLOUD -> SoundCloudPlayerManager.isPlayingSc
        TrackSource.SPOTIFY -> SpotifyPlayerManager.isPlaying
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val layout = LocalWindowLayout.current
    var showQueue by remember { mutableStateOf(false) }
    if (showQueue) {
        QueueSheet(onDismiss = { showQueue = false })
    }
    val sheetScroll = rememberScrollState()

    val playerCover: @Composable (Modifier) -> Unit = { coverModifier ->
        Box(
            modifier = coverModifier
                .aspectRatio(1f)
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(28.dp),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                )
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            WaveifyCover(
                coverUrl = track.coverUrl,
                size = CoverSize.LARGE,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    val playerDetails: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        val coverTint by CoverTintManager.tint.collectAsState()
        WaveifyVisualizer(
            isPlaying = isPlaying,
            levels = { AudioReactiveEngine.levels.value },
            tint = coverTint,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        PlaybackProgress()

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val queue = WaveifyPlayer.queue
            val inactiveTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            IconButton(onClick = { WaveifyPlayer.toggleShuffle() }) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = if (queue.shuffle) "Shuffle on" else "Shuffle off",
                    tint = if (queue.shuffle) MaterialTheme.colorScheme.primary else inactiveTint,
                    modifier = Modifier.size(24.dp)
                )
            }

            IconButton(onClick = { WaveifyPlayer.previous(context) }) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(32.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { WaveifyPlayer.togglePlayPause() }) {
                    Icon(
                        imageVector = if (isPlaying) {
                            Icons.Default.Pause
                        } else {
                            Icons.Default.PlayArrow
                        },
                        contentDescription = "Play/Pause",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            IconButton(onClick = { WaveifyPlayer.next(context) }) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(32.dp)
                )
            }

            IconButton(onClick = { WaveifyPlayer.cycleRepeat() }) {
                Icon(
                    imageVector = if (queue.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = when (queue.repeat) {
                        RepeatMode.OFF -> "Repeat off"
                        RepeatMode.ALL -> "Repeat all"
                        RepeatMode.ONE -> "Repeat one"
                    },
                    tint = if (queue.repeat == RepeatMode.OFF) inactiveTint else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Box {
            PlayerBackdrop(coverUrl = track.coverUrl, modifier = Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .then(
                        if (layout.playerTwoPane) Modifier else Modifier.verticalScroll(sheetScroll)
                    )
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.subtleBorder)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.muted
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = { showQueue = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                if (layout.playerTwoPane) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(0.42f),
                            contentAlignment = Alignment.Center
                        ) {
                            playerCover(
                                Modifier
                                    .widthIn(max = (layout.height - 120.dp).coerceAtLeast(160.dp))
                                    .fillMaxWidth()
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            playerDetails()
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                    playerCover(Modifier.fillMaxWidth(0.82f))
                    Spacer(modifier = Modifier.height(32.dp))
                    playerDetails()
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/** Cover-tinted aurora with the cover itself blurred on top, darkened for readable controls. */
@Composable
private fun PlayerBackdrop(coverUrl: String?, modifier: Modifier = Modifier) {
    val palette = WaveifyColors.current
    Box(modifier = modifier) {
        AuroraBackground(modifier = Modifier.matchParentSize(), animated = true)
        // Modifier.blur needs Android 12+; on older versions the sharp cover would be too busy.
        if (!coverUrl.isNullOrEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .blur(80.dp, BlurredEdgeTreatment.Rectangle)
                    .alpha(if (palette.isDark) 0.5f else 0.4f)
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.glassBase.copy(alpha = 0.25f),
                            palette.glassBase.copy(alpha = 0.7f)
                        )
                    )
                )
        )
    }
}

/**
 * Seek bar and times. Kept in its own composable so the 4-per-second position ticks only
 * recompose this, not the whole player sheet.
 */
@Composable
private fun PlaybackProgress() {
    val palette = WaveifyColors.current
    val totalDuration = WaveifyPlayer.durationMs.coerceAtLeast(1L)
    val currentPos = WaveifyPlayer.displayPositionMs.coerceIn(0L, totalDuration)

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = currentPos.toFloat(),
            onValueChange = { WaveifyPlayer.onScrub(it.toLong()) },
            onValueChangeFinished = { WaveifyPlayer.onScrubFinished() },
            valueRange = 0f..totalDuration.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = palette.waveGrid
            )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(currentPos),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted
            )
            Text(
                text = formatDuration(totalDuration),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted
            )
        }
    }
}
