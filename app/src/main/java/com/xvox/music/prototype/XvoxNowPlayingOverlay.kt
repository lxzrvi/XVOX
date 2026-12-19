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
import com.xvox.music.playback.XvoxLibrary
import com.xvox.music.playback.XvoxNpBridge
import com.xvox.music.playback.XvoxNpEngine
import com.xvox.music.playback.XvoxPlayer

/* =====================================================================
   NOW PLAYING OVERLAY — real queue/library songs + real playback engine.
   Falls back to the built-in demo songs when the library is empty.
   ===================================================================== */

@Composable
fun XvoxNowPlayingOverlay(onClose: () -> Unit) {
    val context = LocalContext.current
    val lib = XvoxLibrary.songs
    val queue = XvoxPlayer.queue
    val source = queue.ifEmpty { lib }
    var songs by remember { mutableStateOf<List<Song>?>(null) }

    LaunchedEffect(source) {
        songs = if (source.isEmpty()) {
            buildDemoSongs()
        } else {
            XvoxNpBridge.buildSongs(context, source)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        BackHandler { onClose() }
        songs?.let { list ->
            BitChordNowPlaying(
                songs = list,
                modifier = Modifier.fillMaxSize(),
                engine = if (source.isEmpty()) null else XvoxNpEngine
            )
        }
    }
}

/** real library -> SimpleTrack rows for the prototype pages */
internal fun realSimpleTracks(): List<SimpleTrack> =
    XvoxLibrary.songs.mapIndexed { i, s ->
        SimpleTrack(
            id = i + 1,
            title = s.title,
            sub = s.artist,
            dur = "%d:%02d".format(s.durationSec / 60, s.durationSec % 60),
            gA = Color(0xFF2A2A2A),
            gB = Color(0xFF141414)
        )
    }

/** start real playback from a prototype row */
internal fun protoPlay(index: Int) {
    val songs = XvoxLibrary.songs
    if (songs.isNotEmpty()) {
        XvoxPlayer.playAll(songs, index.coerceIn(0, songs.lastIndex))
    }
}
