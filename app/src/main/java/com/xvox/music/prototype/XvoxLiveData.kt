package com.xvox.music.prototype

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.xvox.music.playback.LibSong
import com.xvox.music.playback.XvoxLibrary

/* =====================================================================
   Shared helpers: real song covers and durations for every screen.
   ===================================================================== */

/** embedded cover of a library song (null while loading / when it has none) */
@Composable
internal fun rememberSongArt(song: LibSong?): ImageBitmap? {
    val ctx = LocalContext.current
    return produceState<ImageBitmap?>(null, song?.id) {
        value = if (song == null) null else XvoxLibrary.artFor(ctx, song)
    }.value
}

internal fun fmtSeconds(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

internal fun fmtTotal(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
