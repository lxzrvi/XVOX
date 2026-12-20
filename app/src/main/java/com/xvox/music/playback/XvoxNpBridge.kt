package com.xvox.music.playback

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.xvox.music.nowplaying.extractPalette
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xvox.music.nowplaying.Line
import com.xvox.music.nowplaying.NpEngine
import com.xvox.music.nowplaying.Song

/* =====================================================================
   XVOX NpBridge — real library + player -> BitChord Now Playing screen.
   Lyrics order: .lrc sidecar -> LRCLIB -> none. Art: embedded album art.
   ===================================================================== */

object XvoxNpEngine : NpEngine {
    override fun isPlaying(): Boolean = XvoxPlayer.isPlaying
    override fun positionMs(): Long = XvoxPlayer.livePosition()
    override fun durationMs(): Long = XvoxPlayer.liveDuration()
    override fun currentIndex(): Int = XvoxPlayer.currentIndex
    override fun toggle() = XvoxPlayer.toggle()
    override fun setVolume(v: Float) = XvoxPlayer.setVolume(v)
    override fun seekTo(ms: Long) = XvoxPlayer.seek(ms)
    override fun skipTo(index: Int) = XvoxPlayer.playAt(index)
    override fun next() = XvoxPlayer.next()
    override fun prev() = XvoxPlayer.prev()
}

object XvoxNpBridge {

    /** one tiny shared cover until the real one is loaded */
    private val placeholder: ImageBitmap by lazy {
        Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).also { it.eraseColor(0xFF141414.toInt()) }.asImageBitmap()
    }

    /** instant: no cover decoding, no network. Covers/lyrics are filled in by [hydrate]. */
    fun buildSongs(libSongs: List<LibSong>): List<Song> =
        libSongs.map { ls ->
            Song(
                title = ls.title,
                artist = ls.artist,
                album = ls.album,
                explicit = false,
                duration = ls.durationSec,
                lyrics = emptyList(),
                art = placeholder,
                lazy = true
            )
        }

    /** load cover + lyrics for one song (cheap if already loaded) */
    suspend fun hydrate(context: Context, ls: LibSong, song: Song) {
        if (!song.artLoaded) {
            val img = XvoxLibrary.artFor(context, ls) ?: fallbackCover(ls.albumId + ls.id)
            val pal = withContext(Dispatchers.Default) { extractPalette(img) }
            song.art = img
            song.pal = pal
            song.artLoaded = true
        }
        if (!song.lyricsLoaded) {
            val raw = XvoxLibrary.lyricsFor(ls).ifEmpty {
                XvoxLyrics.fetch(ls.title, ls.artist, ls.durationSec)
            }
            song.lyrics = raw.map { Line(it.first, it.second) }
            song.lyricsLoaded = true
        }
    }

    private fun fallbackCover(seed: Long): ImageBitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val h = ((seed * 37) % 360).toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, size.toFloat(), size.toFloat(),
            intArrayOf(
                android.graphics.Color.HSVToColor(floatArrayOf(h, 0.5f, 0.3f)),
                android.graphics.Color.HSVToColor(floatArrayOf((h + 40f) % 360f, 0.6f, 0.18f))
            ),
            null, Shader.TileMode.CLAMP
        )
        c.drawPaint(paint)
        return bmp.asImageBitmap()
    }
}
