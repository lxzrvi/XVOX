package com.xvox.music.prototype

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.lxzrvi.xvox.nowplaying.XvoxGeneratedArtwork
import com.lxzrvi.xvox.nowplaying.XvoxLyricLine
import com.lxzrvi.xvox.nowplaying.XvoxLyricsSource
import com.lxzrvi.xvox.nowplaying.XvoxNowPlayingScreen
import com.lxzrvi.xvox.nowplaying.XvoxPlayback
import com.lxzrvi.xvox.nowplaying.XvoxPlayerActions
import com.lxzrvi.xvox.nowplaying.XvoxPlayerState
import com.lxzrvi.xvox.nowplaying.XvoxTrack
import com.lxzrvi.xvox.nowplaying.xvoxHashPalette
import com.xvox.music.playback.LibSong
import com.xvox.music.playback.XvoxLibrary
import com.xvox.music.playback.XvoxLyrics
import com.xvox.music.playback.XvoxPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/* =====================================================================
   XVOX NOW PLAYING HOST — real-data bridge to the new nowplaying package.
   Connects XvoxPlayer (Media3 session) + XvoxLibrary (phone songs, art,
   .lrc lyrics) + XvoxLyrics (LRCLIB) to XvoxNowPlayingScreen.
   ===================================================================== */

@Composable
internal fun XvoxNowPlayingHost() {
    val ctx = LocalContext.current
    val state = remember { XvoxPlayerState() }
    val lyricsCache = remember { mutableMapOf<String, List<XvoxLyricLine>>() }
    var lyricsVersion by remember { mutableIntStateOf(0) }

    fun loadLocalLyrics(song: LibSong): List<XvoxLyricLine> =
        XvoxLibrary.lyricsFor(song).map { XvoxLyricLine((it.first * 1000f).toLong(), it.second) }

    // engine -> state (only rebuilds the queue list when the order/ids changed)
    LaunchedEffect(Unit) {
        while (isActive) {
            val songs = XvoxPlayer.queue
            val idx = XvoxPlayer.currentIndex
            val ids = songs.map { it.id.toString() }
            if (ids != state.queue.map { it.id }) {
                state.queue = songs.mapIndexed { i, s ->
                    XvoxTrack(
                        id = s.id.toString(),
                        title = s.title,
                        artist = s.artist,
                        durationMs = s.durationSec * 1000L,
                        source = s.album.ifBlank { s.folder },
                        tag = s
                    )
                }
            }
            state.currentIndex = idx.coerceAtLeast(0)
            state.previousIndex = XvoxPlayer.previousIndex
            state.nextIndex = XvoxPlayer.nextIndex
            state.playback = if (XvoxPlayer.isPlaying) XvoxPlayback.Play else XvoxPlayback.Pause
            state.positionMs = XvoxPlayer.livePosition()
            state.volume = XvoxPlayer.volume
            state.shuffle = XvoxPlayer.shuffle
            state.repeat = XvoxPlayer.repeat
            delay(250)
        }
    }

    // lyrics: local .lrc first (instant), then LRCLIB online
    val cur = XvoxPlayer.current
    LaunchedEffect(cur?.id) {
        val s = cur ?: return@LaunchedEffect
        val key = s.id.toString()
        val local = loadLocalLyrics(s)
        if (local.isNotEmpty()) {
            lyricsCache[key] = local
            lyricsVersion++
        } else {
            val remote = runCatching { XvoxLyrics.fetch(s.title, s.artist, s.durationSec) }.getOrNull()
            if (!remote.isNullOrEmpty()) {
                lyricsCache[key] = remote.map { XvoxLyricLine((it.first * 1000f).toLong(), it.second) }
                lyricsVersion++
            }
        }
    }

    // "File" source: pick an .lrc from storage
    val pickLrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val s = XvoxPlayer.current ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        val lines = runCatching {
            val out = ArrayList<XvoxLyricLine>()
            val re = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]")
            ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { seq ->
                seq.forEach { raw ->
                    val m = re.findAll(raw).toList()
                    val text = re.replace(raw, "").trim()
                    if (m.isNotEmpty() && text.isNotEmpty()) {
                        val last = m.last()
                        val min = last.groupValues[1].toLong()
                        val sec = last.groupValues[2].toLong()
                        val frac = last.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                        out += XvoxLyricLine(min * 60_000 + sec * 1000 + frac, text)
                    }
                }
            }
            out.sortedBy { it.timeMs }
        }.getOrDefault(emptyList())
        if (lines.isNotEmpty()) {
            lyricsCache[s.id.toString()] = lines
            lyricsVersion++
        }
    }

    val actions = remember {
        XvoxPlayerActions(
            setPlayback = { p ->
                when (p) {
                    XvoxPlayback.Play -> if (!XvoxPlayer.isPlaying) XvoxPlayer.toggle()
                    XvoxPlayback.Pause -> if (XvoxPlayer.isPlaying) XvoxPlayer.toggle()
                    XvoxPlayback.Stop -> {
                        // stop acts as restart-and-play
                        XvoxPlayer.seek(0L)
                        if (!XvoxPlayer.isPlaying) XvoxPlayer.toggle()
                    }
                }
            },
            next = { XvoxPlayer.next() },
            previous = { XvoxPlayer.prev() },
            seekTo = { XvoxPlayer.seek(it) },
            setVolume = { XvoxPlayer.setVolume(it) },
            toggleShuffle = { XvoxPlayer.setShuffle(!XvoxPlayer.shuffle) },
            toggleRepeat = { XvoxPlayer.toggleRepeat() },
            playIndex = { XvoxPlayer.playAt(it) },
            moveQueueItem = { from, to -> XvoxPlayer.moveQueueItem(from, to) }
        )
    }

    val lyrics = remember(lyricsVersion) {
        { t: XvoxTrack, _: XvoxLyricsSource -> lyricsCache[t.id] ?: emptyList() }
    }

    // app font + original (uninverted) colours in every mode
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = LocalBodyFont.current)
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().xvoxOriginalColors()
        ) {
            XvoxNowPlayingScreen(
                state = state,
                actions = actions,
                darkTheme = !LocalAppLight.current,
                artwork = { track, m -> XvoxHostArtwork(track, m) },
                lyrics = lyrics,
                onPickLyricsFile = { pickLrc.launch(arrayOf("*/*")) },
                onOpenDevices = null,
                outputDevices = listOf("This Phone"),
                activeOutput = "This Phone",
                onSelectOutput = {}
            )
        }
    }
}

@Composable
private fun XvoxHostArtwork(track: XvoxTrack, m: Modifier) {
    val ctx = LocalContext.current
    val song = track.tag as? LibSong
    val bmp by produceState<ImageBitmap?>(null, track.id) {
        value = song?.let { XvoxLibrary.artFor(ctx, it) }
    }
    val b = bmp
    if (b != null) {
        Image(
            bitmap = b,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = m
                .xvoxOriginalColors()
                .graphicsLayer {
                    // zoom-crop so the cover fills cleanly
                    scaleX = 1.08f
                    scaleY = 1.08f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.62f)
                }
        )
    } else {
        XvoxGeneratedArtwork(track, xvoxHashPalette(track), m)
    }
}
