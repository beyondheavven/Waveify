package com.beyondheavven.waveify.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.beyondheavven.waveify.MainActivity
import com.beyondheavven.waveify.feature.player.soundcloud.SoundCloudPlayerManager


class MusicService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        val player = SoundCloudPlayerManager.getOrCreatePlayer(this)

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
        mediaSession = session

        // Without a connected MediaController the service never learns about the session, so
        // Media3 would never post the playback notification or call startForeground().
        // Registering it here lets Media3 manage the notification and foreground state.
        addSession(session)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        mediaSession?.run {
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

}
