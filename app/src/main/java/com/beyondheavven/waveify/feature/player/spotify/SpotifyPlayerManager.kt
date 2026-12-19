package com.beyondheavven.waveify.feature.player.spotify

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.beyondheavven.waveify.BuildConfig
import com.beyondheavven.waveify.feature.player.waveify.WaveifyPlayer
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote

object SpotifyPlayerManager {

    private const val TAG = "SpotifyPlayerManager"

    private var spotifyAppRemote: SpotifyAppRemote? = null

    var isConnected by mutableStateOf(false)
        private set

    var isPlaying by mutableStateOf(false)
        private set

    /** The track we asked Spotify to play, and when it should end if it keeps playing. */
    private var expectedUri: String? = null
    private var expectedEndAtMs: Long? = null
    private const val END_TOLERANCE_MS = 3_000L


    fun connect(context: Context, onConnected: (() -> Unit)? = null) {
        if (spotifyAppRemote?.isConnected == true) {
            onConnected?.invoke()
            return
        }

        val connectionParams = ConnectionParams.Builder(BuildConfig.SPOTIFY_CLIENT_ID)
            .setRedirectUri(BuildConfig.SPOTIFY_REDIRECT_URI)
            .showAuthView(true)
            .build()

        SpotifyAppRemote.connect(context, connectionParams, object : Connector.ConnectionListener{
            override fun onConnected(appRemote: SpotifyAppRemote?) {
                spotifyAppRemote = appRemote
                isConnected = true
                Log.d(TAG, "SpotifyAppRemote loaded successfully")

                appRemote?.playerApi?.subscribeToPlayerState()?.setEventCallback { playerState ->
                    val trackUri = playerState.track?.uri
                    if (detectTrackEnd(trackUri, playerState.isPaused, playerState.playbackPosition)) {
                        expectedUri = null
                        expectedEndAtMs = null
                        WaveifyPlayer.onTrackEnded()
                        return@setEventCallback
                    }
                    if (trackUri != null && trackUri == expectedUri) {
                        val duration = playerState.track?.duration ?: 0L
                        expectedEndAtMs = if (!playerState.isPaused && duration > 0) {
                            SystemClock.elapsedRealtime() + (duration - playerState.playbackPosition)
                        } else {
                            null
                        }
                    }
                    isPlaying = !playerState.isPaused
                    playerState.track?.duration?.let { dur ->
                        if (dur > 0) WaveifyPlayer.updateDuration(dur)
                    }
                    if (playerState.playbackPosition >= 0){
                        WaveifyPlayer.updatePosition(playerState.playbackPosition)
                    }
                }

                onConnected?.invoke()
            }

            override fun onFailure(throwable: Throwable) {
                isConnected = false
                Log.e(TAG, "Error occurred in SpotifyAppRemote ${throwable.message}", throwable)
            }
        })
    }

    /**
     * Spotify plays in its own app and moves on by itself (autoplay), so the end of our track is
     * inferred: it was due to end by now and Spotify either switched to another track or
     * stopped at the beginning of ours.
     */
    private fun detectTrackEnd(trackUri: String?, isPaused: Boolean, positionMs: Long): Boolean {
        val expected = expectedUri ?: return false
        val endAt = expectedEndAtMs ?: return false
        val dueToEnd = SystemClock.elapsedRealtime() >= endAt - END_TOLERANCE_MS
        val movedOn = trackUri != null && trackUri != expected
        val stoppedAtStart = trackUri == expected && isPaused && positionMs < 1_000L
        return dueToEnd && (movedOn || stoppedAtStart)
    }

    internal fun normalizeSpotifyUri(uriOrId: String): String = when {
        uriOrId.startsWith("spotify:") -> uriOrId
        else -> "spotify:track:$uriOrId"
    }

    fun play(uriOrId: String, context: Context? = null){
        val uri = normalizeSpotifyUri(uriOrId)
        expectedUri = uri
        expectedEndAtMs = null

        if (spotifyAppRemote?.isConnected == true) {
            Log.d(TAG, "Playing thru App Remote SDK: $uri")
            spotifyAppRemote?.playerApi?.play(uri)
            isPlaying = true
        } else if (context != null) {
            connect(context) {
                spotifyAppRemote?.playerApi?.play(uri)
                isPlaying = true
            }
        }
    }

    fun pause(){
        spotifyAppRemote?.playerApi?.pause()
        isPlaying = false
    }

    fun resume(){
        spotifyAppRemote?.playerApi?.resume()
        isPlaying = true
    }

    fun seekTo(positionMs: Long) {
        spotifyAppRemote?.playerApi?.seekTo(positionMs)
    }

    fun togglePlayPause(){
        if (isPlaying){
            pause()
        } else {
            resume()
        }
    }

    fun disconnect(){
        spotifyAppRemote?.let {
            SpotifyAppRemote.disconnect(it)
        }
        isPlaying = false
        isConnected = false
    }
}