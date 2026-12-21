package com.xvox.music.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import com.xvox.music.nowplaying.BitChordNowPlaying
import com.xvox.music.nowplaying.Song
import com.xvox.music.nowplaying.buildDemoSongs
import com.xvox.music.playback.LibSong
import com.xvox.music.playback.XvoxLibrary
import com.xvox.music.playback.XvoxNpBridge
import com.xvox.music.playback.XvoxNpEngine
import com.xvox.music.playback.XvoxPlayer

/* =====================================================================
   NOW PLAYING OVERLAY — real queue/library songs + real playback engine.
   Falls back to the built-in demo songs when the library is empty.
   ===================================================================== */

@Composable
fun XvoxNowPlayingOverlay(
    onClose: () -> Unit,
    onDragDown: (Float) -> Unit = {},
    onDragRelease: (Float, Float) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val lib = XvoxLibrary.songs
    val queue = XvoxPlayer.queue
    // nothing queued yet: line up the whole library (paused) so the screen has real songs and controls work
    val source = queue.ifEmpty { lib }
    LaunchedEffect(lib, queue.isEmpty(), XvoxPlayer.ready) {
        if (queue.isEmpty() && lib.isNotEmpty() && XvoxPlayer.ready) XvoxPlayer.playAll(lib, 0)
    }
    val songs = remember(source) { if (source.isEmpty()) null else XvoxNpBridge.buildSongs(source) }
    val demo = remember(source.isEmpty()) { if (source.isEmpty()) buildDemoSongs() else null }
    val list = songs ?: demo

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .xvoxOriginalColors()
    ) {
        BackHandler { onClose() }
        if (list != null) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalTextStyle provides
                    androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = LocalBodyFont.current)
            ) {
            BitChordNowPlaying(
                songs = list,
                modifier = Modifier.fillMaxSize(),
                engine = if (songs == null) null else XvoxNpEngine,
                onDragDown = onDragDown,
                onDragRelease = onDragRelease,
                hydrate = if (songs == null) null else { i ->
                    val ls = source.getOrNull(i)
                    val s = songs.getOrNull(i)
                    if (ls != null && s != null) XvoxNpBridge.hydrate(context, ls, s)
                }
            )
            }
        }
    }
}

/** real library songs -> SimpleTrack rows (with the song attached so rows can show its cover) */
internal fun realSimpleTracks(songs: List<LibSong> = XvoxLibrary.songs): List<SimpleTrack> =
    songs.mapIndexed { i, s ->
        SimpleTrack(
            id = i + 1,
            title = s.title,
            sub = s.artist,
            dur = "%d:%02d".format(s.durationSec / 60, s.durationSec % 60),
            gA = Color(0xFF2A2A2A),
            gB = Color(0xFF141414),
            song = s
        )
    }

/** start real playback of exactly the list that is shown, from the tapped row */
internal fun protoPlay(songs: List<LibSong>, index: Int) {
    if (songs.isNotEmpty()) {
        XvoxPlayer.playAll(songs, index.coerceIn(0, songs.lastIndex))
    }
}
