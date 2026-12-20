package com.lxzrvi.xvox.nowplaying

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

// ------------------------------------------------------------------ fallback cover (like the HTML generated covers)

@Composable
fun XvoxGeneratedArtwork(track: XvoxTrack, palette: XvoxPalette, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(palette.a, palette.b, palette.c), Offset.Zero, Offset(size.width, size.height)))
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(0.36f), Color.Transparent), Offset(size.width * 0.75f, size.height * 0.29f), size.width * 0.39f),
            radius = size.width * 0.39f, center = Offset(size.width * 0.75f, size.height * 0.29f)
        )
        var r = size.width * 0.125f
        while (r <= size.width * 0.375f) {
            drawCircle(Color.White.copy(0.28f), r, Offset(size.width / 2, size.height * 0.47f), style = Stroke(size.width * 0.004f))
            r += size.width * 0.0625f
        }
        if (size.width > 220f) {
            drawRect(Color.Black.copy(0.28f), Offset(0f, size.height * 0.78f), androidx.compose.ui.geometry.Size(size.width, size.height * 0.22f))
            drawText(measurer, track.title.uppercase(), Offset(size.width * 0.066f, size.height * 0.80f),
                TextStyle(color = Color.White, fontSize = (size.width * 0.075f / density).sp, fontWeight = FontWeight.Black))
            drawText(measurer, track.artist.uppercase(), Offset(size.width * 0.066f, size.height * 0.89f),
                TextStyle(color = Color.White.copy(0.85f), fontSize = (size.width * 0.033f / density).sp, fontWeight = FontWeight.Bold))
        }
    }
}

// ------------------------------------------------------------------ Media3 bridge (ExoPlayer or MediaController)

class XvoxMedia3Bridge internal constructor(val state: XvoxPlayerState, val actions: XvoxPlayerActions)

private fun MediaItem.toXvoxTrack(index: Int, liveDurationMs: Long): XvoxTrack {
    val m = mediaMetadata
    val d = if (liveDurationMs > 0) liveDurationMs else (m.durationMs ?: 0L)
    return XvoxTrack(
        id = mediaId.ifEmpty { "item$index" },
        title = m.title?.toString() ?: "Unknown",
        artist = (m.artist ?: m.albumArtist)?.toString() ?: "Unknown artist",
        durationMs = d,
        source = m.albumTitle?.toString()?.let { "playing from $it" } ?: "",
        tag = this
    )
}

@Composable
fun rememberXvoxMedia3Bridge(player: Player): XvoxMedia3Bridge {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val state = remember { XvoxPlayerState() }
    val stopped = remember { mutableStateOf(false) }

    fun idx(i: Int) = if (i == C.INDEX_UNSET) -1 else i

    fun sync() {
        val cur = player.currentMediaItemIndex
        state.queue = List(player.mediaItemCount) { i ->
            player.getMediaItemAt(i).toXvoxTrack(i, if (i == cur) player.duration.takeIf { it != C.TIME_UNSET } ?: 0L else 0L)
        }
        state.currentIndex = cur.coerceAtLeast(0)
        state.previousIndex = idx(player.previousMediaItemIndex)
        state.nextIndex = idx(player.nextMediaItemIndex)
        state.shuffle = player.shuffleModeEnabled
        state.repeat = player.repeatMode != Player.REPEAT_MODE_OFF
    }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) = sync()
        }
        player.addListener(l)
        sync()
        onDispose { player.removeListener(l) }
    }

    LaunchedEffect(player) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        while (isActive) {
            state.positionMs = player.currentPosition.coerceAtLeast(0L)
            state.volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
            state.playback = when {
                stopped.value -> XvoxPlayback.Stop
                player.playWhenReady -> XvoxPlayback.Play
                else -> XvoxPlayback.Pause
            }
            delay(250)
        }
    }

    val actions = remember(player) {
        XvoxPlayerActions(
            setPlayback = { p ->
                when (p) {
                    XvoxPlayback.Play -> { stopped.value = false; if (player.playbackState == Player.STATE_IDLE) player.prepare(); player.play() }
                    XvoxPlayback.Pause -> { stopped.value = false; player.pause() }
                    XvoxPlayback.Stop -> { stopped.value = true; player.pause(); player.seekTo(0L) }
                }
            },
            next = { stopped.value = false; player.seekToNextMediaItem() },
            previous = { stopped.value = false; player.seekToPreviousMediaItem() },
            seekTo = { player.seekTo(it) },
            setVolume = {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * max).roundToInt().coerceIn(0, max), 0)
            },
            toggleShuffle = { player.shuffleModeEnabled = !player.shuffleModeEnabled },
            toggleRepeat = {
                player.repeatMode = if (player.repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            },
            playIndex = { stopped.value = false; player.seekTo(it, 0L); player.play() },
            moveQueueItem = { from, to -> player.moveMediaItem(from, to) }
        )
    }
    return remember(state, actions) { XvoxMedia3Bridge(state, actions) }
}

/** One-liner for your route when you drive the screen from a Media3 Player. */
@Composable
fun XvoxNowPlayingRoute(
    player: Player,
    modifier: Modifier = Modifier,
    artwork: @Composable (XvoxTrack, Modifier) -> Unit = { t, m -> XvoxGeneratedArtwork(t, xvoxHashPalette(t), m) },
    lyrics: (XvoxTrack, XvoxLyricsSource) -> List<XvoxLyricLine> = { _, _ -> emptyList() },
    onPickLyricsFile: () -> Unit = {},
    onOpenDevices: (() -> Unit)? = null
) {
    val bridge = rememberXvoxMedia3Bridge(player)
    XvoxNowPlayingScreen(
        state = bridge.state, actions = bridge.actions, modifier = modifier,
        artwork = artwork, lyrics = lyrics, onPickLyricsFile = onPickLyricsFile, onOpenDevices = onOpenDevices
    )
}

// ------------------------------------------------------------------ demo (test the UI without a player)

@Composable
fun XvoxNowPlayingDemo(modifier: Modifier = Modifier) {
    val state = remember {
        XvoxPlayerState().apply {
            val names = listOf("AFTERGLOW", "NEON RAIN", "PAPER MOON", "LOW TIDE", "VELVET STATIC", "GOLDEN HOUR", "HALCYON", "MIDNIGHT BUS")
            queue = List(24) { i -> XvoxTrack("demo$i", names[i % names.size] + if (i >= names.size) " ${i / names.size + 1}" else "", "ARTIST ${i % 5}", 180_000L + i * 7_000L, "playing from xvox") }
            currentIndex = 0; previousIndex = 23; nextIndex = 1; playback = XvoxPlayback.Play; positionMs = 26_000L
        }
    }
    fun go(to: Int) {
        val n = state.queue.size
        state.currentIndex = (to + n) % n; state.previousIndex = (to - 1 + n) % n; state.nextIndex = (to + 1) % n; state.positionMs = 0
    }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1000)
            if (state.playback == XvoxPlayback.Play) state.positionMs += 1000
            val d = state.current?.durationMs ?: 0L
            if (d > 0 && state.positionMs >= d) go(state.currentIndex + 1)
        }
    }
    val actions = remember {
        XvoxPlayerActions(
            setPlayback = { state.playback = it; if (it == XvoxPlayback.Stop) state.positionMs = 0 },
            next = { go(state.currentIndex + 1) }, previous = { go(state.currentIndex - 1) },
            seekTo = { state.positionMs = it }, setVolume = { state.volume = it },
            toggleShuffle = { state.shuffle = !state.shuffle }, toggleRepeat = { state.repeat = !state.repeat },
            playIndex = { go(it) },
            moveQueueItem = { f, t ->
                val cur = state.current
                state.queue = state.queue.toMutableList().apply { add(t, removeAt(f)) }
                state.currentIndex = state.queue.indexOf(cur).coerceAtLeast(0); go(state.currentIndex)
            }
        )
    }
    val lyricPool = listOf("Streetlights bleeding into the rain", "I keep your name inside my pocket", "Every window holds a different sky", "Hold the light a little longer", "Carry me home through the blue hour", "Say it slow so I can keep it")
    XvoxNowPlayingScreen(
        state = state, actions = actions, modifier = modifier,
        lyrics = { _, _ -> List(36) { XvoxLyricLine(it * 5_000L, lyricPool[it % lyricPool.size]) } }
    )
}
