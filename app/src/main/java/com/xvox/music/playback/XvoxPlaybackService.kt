package com.xvox.music.playback

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/* =====================================================================
   XVOX PLAYBACK SERVICE — Media3 MediaSessionService
   background playback, notification, lockscreen, Bluetooth.
   The player runs here; the UI talks to it via MediaController.
   ===================================================================== */

class XvoxPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val eqProcessor = XvoxEqProcessor()
        val player = ExoPlayer.Builder(this)
            .setRenderersFactory { eventHandler, videoListener, audioListener, _, _ ->
                arrayOf(
                    androidx.media3.exoplayer.video.MediaCodecVideoRenderer(this, androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT, 5000L),
                    androidx.media3.exoplayer.audio.MediaCodecAudioRenderer(
                        this,
                        androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT,
                        eventHandler,
                        audioListener,
                        androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(this)
                            .setAudioProcessors(arrayOf(eqProcessor))
                            .build()
                    )
                )
            }
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(
                android.app.PendingIntent.getActivity(
                    this, 0,
                    packageManager.getLaunchIntentForPackage(packageName),
                    android.app.PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
