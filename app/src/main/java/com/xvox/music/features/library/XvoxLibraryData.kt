package com.xvox.music.features.library

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.xvox.music.core.model.Song
import com.xvox.music.data.preferences.XvoxPlaylist

/**
 * One immutable snapshot of everything the Library / Artists pages draw.
 *
 * Both UI languages (iOS and Material) read the same snapshot, so a prototype never invents its
 * own catalogue: likes, playlists and recents stay the app's single source of truth.
 */
@Immutable
data class XvoxLibraryData(
    val songs: List<Song> = emptyList(),
    val recent: List<Song> = emptyList(),
    val playlists: List<XvoxPlaylist> = emptyList(),
    val likedSongIds: Set<Long> = emptySet(),
    val likedPlaylistIds: Set<String> = emptySet(),
    val likedArtistNames: Set<String> = emptySet(),
    val currentSongId: Long? = null,
    val isPlaying: Boolean = false
) {
    // Built once per snapshot: a page with a dozen playlist cards must not re-index the whole
    // library on every recomposition.
    private val songIndex by lazy(LazyThreadSafetyMode.NONE) { songs.associateBy { it.id } }

    val likedSongs: List<Song>
        get() = songs.filter { it.id in likedSongIds }

    /** Resolves a playlist's real songs in its own stored order. */
    fun songsOf(playlist: XvoxPlaylist): List<Song> = playlist.songIds.mapNotNull(songIndex::get)

    val likedPlaylists: List<XvoxPlaylist>
        get() = playlists.filter { it.id in likedPlaylistIds }

    /** Playlists to show first: liked ones, falling back to the whole set so the page is never blank. */
    val featuredPlaylists: List<XvoxPlaylist>
        get() = likedPlaylists.ifEmpty { playlists }
}

/** mm:ss for a millisecond duration. */
fun xvoxDurationText(durationMs: Long): String {
    val total = (durationMs / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60L, total % 60L)
}

/**
 * HSV to an sRGB colour.
 *
 * Written out rather than pulled from a helper so every page that tints itself from a name
 * (playlist wash, artist palette) resolves through exactly one implementation.
 */
fun xvoxHsv(hue: Float, saturation: Float, value: Float): Color {
    val h = (((hue % 360f) + 360f) % 360f) / 60f
    val c = value * saturation
    val x = c * (1f - kotlin.math.abs((h % 2f) - 1f))
    val m = value - c
    val rgb = when (h.toInt().coerceIn(0, 5)) {
        0 -> floatArrayOf(c, x, 0f)
        1 -> floatArrayOf(x, c, 0f)
        2 -> floatArrayOf(0f, c, x)
        3 -> floatArrayOf(0f, x, c)
        4 -> floatArrayOf(x, 0f, c)
        else -> floatArrayOf(c, 0f, x)
    }
    return Color(rgb[0] + m, rgb[1] + m, rgb[2] + m, 1f)
}

/** Hue that stays stable for a name, so a playlist or artist keeps its own colour. */
fun xvoxSeedHue(seed: String): Float = (((seed.hashCode() % 360) + 360) % 360).toFloat()

/** Stable two-colour gradient for a playlist or artist that has no cover of its own. */
fun xvoxCoverGradient(seed: String): Pair<Color, Color> {
    val hue = xvoxSeedHue(seed)
    return xvoxHsv(hue, 0.62f, 0.66f) to xvoxHsv((hue + 34f) % 360f, 0.74f, 0.26f)
}
