package com.beyondheavven.waveify.feature.player.soundcloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.beyondheavven.waveify.core.model.TrackUiModel
import com.beyondheavven.waveify.data.soundcloud.client.SoundCloudClient
import com.beyondheavven.waveify.feature.player.visualizer.AudioReactiveEngine
import com.beyondheavven.waveify.feature.player.waveify.WaveifyPlayer
import com.beyondheavven.waveify.service.MusicService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SoundCloudPlayerManager {

    private const val TAG = "SoundCloudPlayer"

    private var exoPlayer: ExoPlayer? = null

    private var appContext: Context? = null

    private val scope = CoroutineScope(Dispatchers.IO)

    var isPlayingSc by mutableStateOf(false)
        private set

    var currentTrackTitle by mutableStateOf<String?>(null)
        private set

    var currentTrackId by mutableStateOf<Long?>(null)
        private set

    var isLoadingSc by mutableStateOf(false)
        private set

    fun play(track: TrackUiModel, context: Context) {
        val transcodingUrl = track.streamUrl
        if(transcodingUrl == null){
            Log.e(TAG, "No suitable audio stream found for tracks: ${track.title}")
            return
        }

        isLoadingSc = true
        currentTrackTitle = track.title
        appContext = context.applicationContext

        scope.launch {
            try{
                val streamResponse = SoundCloudClient.api.getStreamUrl(transcodingUrl)
                val directMp3Url = streamResponse.httpUrl

                withContext(Dispatchers.Main){
                    playUrl(directMp3Url, context, track)
                }
            } catch (e: Exception){
                Log.e(TAG, "Failed to resolve stream url", e)
                withContext(Dispatchers.Main){
                    isLoadingSc = false

                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun playUrl(url: String, context: Context, track: TrackUiModel){
        val player = getOrCreatePlayer(context)

        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setArtworkUri(track.coverUrl?.let { Uri.parse(it) })
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(mediaMetadata)
            .build()

        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()

        // A plain start: Media3 promotes MusicService to the foreground itself once it posts the
        // playback notification. startForegroundService() would crash the app if that takes
        // longer than the system deadline (ForegroundServiceDidNotStartInTimeException).
        val serviceIntent = Intent(context.applicationContext, MusicService::class.java)
        try {
            context.applicationContext.startService(serviceIntent)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "MusicService could not be started from the background: ${e.message}")
        }
    }

    @OptIn(UnstableApi::class)
    private fun attachVisualizer(context: Context) {
        val sessionId = exoPlayer?.audioSessionId ?: return
        AudioReactiveEngine.attachToSession(context, sessionId)
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun resume() {
        exoPlayer?.play()
    }

    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs)
    }

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        if (exoPlayer == null) {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build()

            exoPlayer = ExoPlayer.Builder(context.applicationContext)
                .setAudioAttributes(audioAttributes, true)
                // Keeps CPU and Wi-Fi awake while streaming with the screen off (needs WAKE_LOCK).
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build().apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        isPlayingSc = isPlaying
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        isLoadingSc = playbackState == Player.STATE_BUFFERING
                        if (playbackState == Player.STATE_READY) {
                            val duration = exoPlayer?.duration ?: 0L
                            if (duration > 0) {
                                WaveifyPlayer.updateDuration(duration)
                            }
                            appContext?.let { attachVisualizer(it) }
                        }
                        if (playbackState == Player.STATE_ENDED) {
                            WaveifyPlayer.onTrackEnded()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Log.e(TAG, "ExoPlayer error: ${error.message}", error)
                        isLoadingSc = false
                        isPlayingSc = false
                    }
                })
            }
        }

        return exoPlayer!!
    }

    fun getCurrentPosition(): Long = exoPlayer?.currentPosition ?: 0L

    fun togglePlayPause(){
        if (isPlayingSc) pause() else resume()
    }

    fun release(){
        AudioReactiveEngine.release()
        exoPlayer?.release()
        exoPlayer = null
        appContext = null
        isPlayingSc = false
    }
}