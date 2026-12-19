package com.beyondheavven.waveify.feature.player.waveify

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.beyondheavven.waveify.core.model.TrackSource
import com.beyondheavven.waveify.core.model.TrackUiModel
import com.beyondheavven.waveify.core.player.PlaybackQueue
import com.beyondheavven.waveify.feature.player.soundcloud.SoundCloudPlayerManager
import com.beyondheavven.waveify.feature.player.spotify.SpotifyPlayerManager
import com.beyondheavven.waveify.feature.player.cover.CoverTintManager
import com.beyondheavven.waveify.feature.player.visualizer.AudioReactiveEngine
import com.beyondheavven.waveify.service.MusicService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

object WaveifyPlayer {

    private const val RESTART_THRESHOLD_MS = 3_000L

    /** How often the playback position is refreshed; progress bars animate between ticks. */
    const val TICK_MS = 250L

    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    private var progressJob: Job? = null

    var currentTrack by mutableStateOf<TrackUiModel?>(null)
        private set

    /** Play order with shuffle and repeat; the UI reads it for the controls and "up next". */
    var queue by mutableStateOf(PlaybackQueue<TrackUiModel>())
        private set

    private var appContext: Context? = null

    var isPlaying by mutableStateOf(false)
        private set

    var currentPositionMs by mutableLongStateOf(0L)
        private set

    var durationMs by mutableLongStateOf(1L)
        private set

    var isScrubbing by mutableStateOf(false)
        private set

    var scrubPositionMs by mutableLongStateOf(0L)
        private set

    val displayPositionMs: Long
        get() = if (isScrubbing) scrubPositionMs else currentPositionMs

    fun onScrub(positionMs: Long) {
        isScrubbing = true
        scrubPositionMs = positionMs
    }

    fun onScrubFinished() {
        seekTo(scrubPositionMs)
        isScrubbing = false
    }

    fun play(track: TrackUiModel, playlist: List<TrackUiModel>, context: Context) {
        val list = if (playlist.any { it.id == track.id }) playlist else listOf(track) + playlist
        queue = queue.start(list, list.indexOfFirst { it.id == track.id })
        startCurrent(context)
    }

    private fun startCurrent(context: Context) {
        val track = queue.current ?: return
        appContext = context.applicationContext
        currentTrack = track
        currentPositionMs = 0L

        durationMs = if (track.durationMs > 0) track.durationMs else 1L
        CoverTintManager.update(context, track.coverUrl)

        when (track.source) {
            TrackSource.SPOTIFY -> {
                SoundCloudPlayerManager.pause()
                SpotifyPlayerManager.play(track.id, context)
                AudioReactiveEngine.attachToOutputMix(context)
            }

            TrackSource.SOUNDCLOUD -> {
                SpotifyPlayerManager.pause()
                SoundCloudPlayerManager.play(track, context)
            }
        }

        isPlaying = true
        startProgressTicker()
    }

    fun togglePlayPause() {
        val track = currentTrack ?: return
        if (isPlaying) {
            pause()
        } else {
            resume()
        }
    }

    fun pause() {
        when (currentTrack?.source) {
            TrackSource.SPOTIFY -> SpotifyPlayerManager.pause()
            TrackSource.SOUNDCLOUD -> SoundCloudPlayerManager.pause()
            null -> Unit
        }
        isPlaying = false
    }

    fun resume() {
        when (currentTrack?.source) {
            TrackSource.SPOTIFY -> SpotifyPlayerManager.resume()
            TrackSource.SOUNDCLOUD -> SoundCloudPlayerManager.resume()
            null -> Unit
        }
        isPlaying = true
    }

    fun next(context: Context) {
        val nextQueue = queue.next() ?: return
        queue = nextQueue
        startCurrent(context)
    }

    /** Like most players: restarts the track if it has played for a while, else goes back. */
    fun previous(context: Context) {
        val previousQueue = queue.previous()
        if (currentPositionMs > RESTART_THRESHOLD_MS || previousQueue == null) {
            seekTo(0L)
            return
        }
        queue = previousQueue
        startCurrent(context)
    }

    /** Called by the source players when the current track finished on its own. */
    fun onTrackEnded() {
        val context = appContext ?: return
        val nextQueue = queue.next(auto = true)
        if (nextQueue == null) {
            isPlaying = false
            currentPositionMs = 0L
            return
        }
        queue = nextQueue
        startCurrent(context)
    }

    fun toggleShuffle() {
        queue = queue.withShuffle(!queue.shuffle)
    }

    fun cycleRepeat() {
        queue = queue.cycleRepeat()
    }

    /** Jumps to a track from the "up next" list. */
    fun skipTo(upNextIndex: Int, context: Context) {
        val target = queue.skipTo(upNextIndex) ?: return
        queue = target
        startCurrent(context)
    }

    fun removeFromQueue(upNextIndex: Int) {
        queue = queue.removeUpNext(upNextIndex)
    }

    fun playNext(track: TrackUiModel) {
        queue = queue.playNext(track)
    }

    fun seekTo(positionMs: Long) {
        currentPositionMs = positionMs
        when(currentTrack?.source){
            TrackSource.SPOTIFY -> SpotifyPlayerManager.seekTo(positionMs)
            TrackSource.SOUNDCLOUD -> SoundCloudPlayerManager.seekTo(positionMs)
            else -> Unit
        }
    }

    fun updateDuration(duration: Long) {
        durationMs = duration
    }

    fun updatePosition(position: Long) {
        currentPositionMs = position
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var lastTick = SystemClock.elapsedRealtime()
            while (isActive) {
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - lastTick
                lastTick = now
                if (isPlaying && !isScrubbing) {
                    when(currentTrack?.source) {
                        TrackSource.SOUNDCLOUD -> {
                            val pos = SoundCloudPlayerManager.getCurrentPosition()
                            if (pos > 0) {
                                currentPositionMs = pos
                            }
                        }

                        TrackSource.SPOTIFY -> {
                            // Spotify plays in its own app; advance by the real time that passed.
                            currentPositionMs += elapsed
                        }
                        else -> Unit
                    }
                }
                delay(TICK_MS.milliseconds)
            }
        }
    }

}