package com.xvox.music.playback

import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/* =====================================================================
   XVOX LIBRARY — real MediaStore scan: songs, folders, artists
   MediaStore = fast scan; MediaMetadataRetriever = embedded covers.
   ===================================================================== */

data class LibSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val uri: Uri,
    val dataPath: String,
    val folder: String,
    val albumId: Long
)

data class LibFolder(val name: String, val path: String, val songs: List<LibSong>)

object XvoxLibrary {
    var songs by mutableStateOf<List<LibSong>>(emptyList())
        private set
    var scanRunning by mutableStateOf(false)
        private set

    private val artCache = java.util.concurrent.ConcurrentHashMap<Long, ImageBitmap>()

    fun hasPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 33) {
            context.checkSelfPermission(android.Manifest.permission.READ_MEDIA_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }

    suspend fun scan(context: Context) = withContext(Dispatchers.IO) {
        scanRunning = true
        try {
            val out = ArrayList<LibSong>()
            val proj = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.ALBUM_ID
            )
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                proj,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000",
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { c ->
                val idI = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val ti = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val ai = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val ali = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val di = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dai = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val albi = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                while (c.moveToNext()) {
                    val id = c.getLong(idI)
                    val path = c.getString(dai) ?: continue
                    val dir = File(path).parentFile?.name ?: ""
                    out.add(
                        LibSong(
                            id = id,
                            title = c.getString(ti) ?: File(path).nameWithoutExtension,
                            artist = c.getString(ai)?.takeIf { it != "<unknown>" } ?: "Unknown Artist",
                            album = c.getString(ali)?.takeIf { it.isNotBlank() } ?: "Unknown Album",
                            durationSec = ((c.getLong(di) ?: 0L) / 1000L).toInt().coerceAtLeast(1),
                            uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                            dataPath = path,
                            folder = dir,
                            albumId = c.getLong(albi)
                        )
                    )
                }
            }
            songs = out
        } finally {
            scanRunning = false
        }
    }

    /** flat folder list: real directories that contain songs */
    fun folders(): List<LibFolder> =
        songs.groupBy { it.folder }
            .map { (name, list) -> LibFolder(name, name, list) }
            .sortedBy { it.name.lowercase() }

    fun songsInFolder(name: String): List<LibSong> = songs.filter { it.folder == name }

    fun artists(): List<Pair<String, List<LibSong>>> =
        songs.groupBy { it.artist }.toList().sortedBy { it.first.lowercase() }

    fun songsByArtist(name: String): List<LibSong> = songs.filter { it.artist == name }

    /** embedded album art, deduped per album; falls back to null */
    suspend fun artFor(context: Context, song: LibSong): ImageBitmap? = withContext(Dispatchers.IO) {
        if (song.albumId > 0) artCache[song.albumId]?.let { return@withContext it }
        val loaded = loadAlbumArt(context, song) ?: return@withContext null
        // the palette extractor reads pixels, which hardware bitmaps do not allow
        val bmp = if (loaded.config == android.graphics.Bitmap.Config.HARDWARE)
            loaded.copy(android.graphics.Bitmap.Config.ARGB_8888, false) ?: return@withContext null
        else loaded
        val img = bmp.asImageBitmap()
        // songs without an album id are cached per song, otherwise per album
        if (song.albumId > 0) artCache[song.albumId] = img
        img
    }

    private fun loadAlbumArt(context: Context, song: LibSong): android.graphics.Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) {
            // the audio item itself resolves to its album art
            runCatching {
                context.contentResolver.loadThumbnail(song.uri, android.util.Size(512, 512), null)
            }.getOrNull()?.let { return it }
        }
        runCatching {
            MediaMetadataRetriever().use { mmr ->
                mmr.setDataSource(context, song.uri)
                mmr.embeddedPicture?.let { bytes ->
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { return it }
                }
            }
        }
        runCatching {
            context.contentResolver.openInputStream(
                ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), song.albumId)
            )?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.let { return it }
        return null
    }

    /** .lrc sidecar next to the audio file -> list of (seconds, text) */
    fun lyricsFor(song: LibSong): List<Pair<Float, String>> {
        val lrc = File(song.dataPath.substringBeforeLast('.') + ".lrc")
        if (!lrc.exists()) return emptyList()
        return runCatching {
            val out = ArrayList<Pair<Float, String>>()
            val re = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]")
            lrc.readLines().forEach { raw ->
                val ms = re.findAll(raw).toList()
                if (ms.isEmpty()) return@forEach
                val text = re.replace(raw, "").trim()
                if (text.isEmpty()) return@forEach
                ms.forEach { m ->
                    val min = m.groupValues[1].toFloat()
                    val sec = m.groupValues[2].toFloat()
                    val frac = m.groupValues[3].let { if (it.isEmpty()) 0f else ("0.$it").toFloat() }
                    out.add((min * 60f + sec + frac) to text)
                }
            }
            out.sortedBy { it.first }
        }.getOrDefault(emptyList())
    }
}
