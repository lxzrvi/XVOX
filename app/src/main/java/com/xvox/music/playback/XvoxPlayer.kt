package com.xvox.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/* =====================================================================
   XVOX PLAYER — UI-side facade over the Media3 session.
   Real playback: queue, transport, seek; state exposed as Compose state.
   ===================================================================== */

object XvoxPlayer {
    private var controller: MediaController? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            controller?.let { c ->
                if (c.isPlaying) {
                    positionMs = c.currentPosition.coerceAtLeast(0L)
                    durationMs = c.duration.takeIf { it > 0 } ?: durationMs
                }
            }
            handler.postDelayed(this, 250L)
        }
    }
    private var pending: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null

    var ready by mutableStateOf(false)
        private set
    var isPlaying by mutableStateOf(false)
    var currentIndex by mutableIntStateOf(-1)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var playbackSpeed by mutableStateOf(1f)
    var queue by mutableStateOf<List<LibSong>>(emptyList())
        private set

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            isPlaying = player.isPlaying
            currentIndex = player.currentMediaItemIndex
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0 } ?: durationMs
        }
    }

    fun connect(context: Context) {
        if (controller != null || pending != null) return
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, XvoxPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        pending = future
        future.addListener({
            runCatching {
                val c = future.get()
                controller = c
                c.addListener(listener)
                ready = true
                isPlaying = c.isPlaying
                currentIndex = c.currentMediaItemIndex
                durationMs = c.duration.takeIf { it > 0 } ?: 0L
                handler.removeCallbacks(ticker)
                handler.post(ticker)
                pendingPlay?.let { (s, i) -> pendingPlay = null; playAll(s, i) }
            }
        }, { it.run() })
    }

    private var pendingPlay: Pair<List<LibSong>, Int>? = null

    fun playAll(songs: List<LibSong>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        val c = controller ?: run {
            // not connected yet: remember the request and run it as soon as the session is up
            pendingPlay = songs to startIndex
            return
        }
        queue = songs
        val items = songs.map { s ->
            MediaItem.Builder()
                .setUri(s.uri)
                .setMediaId(s.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(s.title)
                        .setArtist(s.artist)
                        .setAlbumTitle(s.album)
                        .setArtworkUri(android.content.ContentUris.withAppendedId(android.net.Uri.parse("content://media/external/audio/albumart"), s.albumId))
                        .build()
                )
                .build()
        }
        c.setMediaItems(items, startIndex.coerceIn(0, songs.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun playAt(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.seekTo(index, 0L)
            c.play()
        }
    }

    /** the song that is loaded right now, or null */
    val current: LibSong? get() = queue.getOrNull(currentIndex)

    val shuffle: Boolean get() = controller?.shuffleModeEnabled ?: false
    val repeat: Boolean get() = controller?.repeatMode != Player.REPEAT_MODE_OFF
    val volume: Float get() = controller?.volume ?: 1f
    val nextIndex: Int get() = controller?.nextMediaItemIndex?.takeIf { it != -1 } ?: -1
    val previousIndex: Int get() = controller?.previousMediaItemIndex?.takeIf { it != -1 } ?: -1

    fun setShuffle(on: Boolean) {
        controller?.shuffleModeEnabled = on
    }

    fun toggleRepeat() {
        val c = controller ?: return
        c.repeatMode =
            if (c.repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
    }

    fun moveQueueItem(from: Int, to: Int) {
        val c = controller ?: return
        if (from == to || from !in queue.indices || to !in queue.indices) return
        c.moveMediaItem(from, to)
        queue = queue.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun prev() {
        val c = controller ?: return
        if (c.currentPosition > 3000) c.seekTo(0L) else c.seekToPreviousMediaItem()
    }

    fun seek(ms: Long) {
        val c = controller ?: return
        positionMs = ms
        c.seekTo(ms)
    }

    fun setVolume(v: Float) {
        controller?.volume = v.coerceIn(0f, 1f)
    }

    fun setSpeed(speed: Float) {
        playbackSpeed = speed
        controller?.setPlaybackSpeed(speed)
    }

    fun livePosition(): Long = controller?.currentPosition?.coerceAtLeast(0L) ?: positionMs
    fun liveDuration(): Long = controller?.duration?.takeIf { it > 0 } ?: durationMs
}
