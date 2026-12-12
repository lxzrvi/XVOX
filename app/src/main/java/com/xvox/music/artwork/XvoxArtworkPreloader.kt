// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/artwork/XvoxArtworkPreloader.kt
package com.xvox.music.artwork

import android.content.Context
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Size
import com.xvox.music.core.model.Song
import com.xvox.music.features.home.XvoxGridArtworkSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class XvoxArtworkPreloader(context: Context) {
    private val app = context.applicationContext
    suspend fun warm(
        songs: List<Song>,
        fromIndex: Int,
        count: Int,
        requestSize: Int = XvoxGridArtworkSize
    ) = withContext(Dispatchers.IO) {
        val start = fromIndex.coerceIn(0, songs.size)
        val originalQuality = requestSize == 0
        val exactSize = if (originalQuality) 0 else requestSize.coerceAtLeast(XvoxGridArtworkSize)
        // Full-player originals warm only the immediate three-cover window. Home prefetches only
        // its nearest visual runway so decoders never compete with a live fling; no path silently
        // substitutes a smaller requested decode for a visible cover.
        // Startup now warms the first visible Home runway behind the completed loader. Keep
        // high-resolution Recent cards bounded separately, while allowing the requested 36-card
        // grid runway to populate before the shell fades in.
        val maxCount = when {
            originalQuality -> 3
            exactSize >= 512 -> 12
            else -> 36
        }
        val end = (start + count.coerceIn(0, maxCount)).coerceAtMost(songs.size)
        if (start >= end) return@withContext
        val loader = SingletonImageLoader.get(app)
        val uris = songs.subList(start, end).mapNotNull { it.artworkUri }.distinct()

        suspend fun warmUri(uri: Any) {
            coroutineContext.ensureActive()
            // Warm the exact size that the forthcoming card asks Coil to decode. In particular,
            // non-unit mosaic tiles retain their 512px request and Now Playing retains original
            // artwork rather than falling back to a thumbnail during a fast gesture.
            val key = "${XvoxArtworkCache.keyFor(uri)}_$exactSize"
            if (XvoxArtworkCache.get(key) != null) return
            try {
                val builder = ImageRequest.Builder(app)
                    .data(uri)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.DISABLED)
                if (originalQuality) {
                    builder.size(Size.ORIGINAL).precision(Precision.INEXACT)
                } else {
                    builder.size(exactSize, exactSize).precision(Precision.EXACT)
                }
                val result = loader.execute(builder.build())
                (result.image as? BitmapImage)?.bitmap?.let { bitmap ->
                    XvoxArtworkCache.markSuccessful(uri)
                    bitmap.prepareToDraw()
                    XvoxArtworkCache.put(key, bitmap)
                } ?: XvoxArtworkCache.markFailed(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A missing cover must not delay the next visible card. Record it so every later
                // consumer immediately uses the supplied XVOX fallback rather than a blank URI.
                XvoxArtworkCache.markFailed(uri)
            }
        }

        if (originalQuality) {
            // The Now Playing pager has only its immediate three-cover runway. Decode that small
            // window concurrently so the first left or right swipe does not wait behind the other
            // adjacent cover and flash a temporary fallback before its actual artwork arrives.
            coroutineScope { uris.map { uri -> async { warmUri(uri) } }.awaitAll() }
        } else {
            for (uri in uris) warmUri(uri)
        }
    }
    // Keep first paint light: visible cards still request their full 256px artwork on demand, while
    // only a four-cover runway warms after the initial quiet frame so startup decode cannot compete
    // with a fast Home → All Songs scroll.
    suspend fun warmVisible(songs: List<Song>) { warm(songs, 0, 4, XvoxGridArtworkSize) }

    /**
     * Visible-first warm: what the user is looking at is decoded before anything else, then the
     * next screen's runway, and nothing beyond it.
     *
     * The previous startup path fired several unbounded ranges (0..36, 36..72, 72..108, …) at once,
     * which put hundreds of decodes in front of the covers on screen. A paged grid now hands over the
     * indices it is actually painting, in order, and every other cover is left to the LazyGrid/Coil
     * request that asks for it.
     */
    suspend fun warmPriority(
        songs: List<Song>,
        visibleIndices: List<Int>,
        requestSize: Int = XvoxGridArtworkSize,
        ahead: Int = 6
    ) = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext
        val originalQuality = requestSize == 0
        val exactSize = if (originalQuality) 0 else requestSize.coerceAtLeast(XvoxGridArtworkSize)
        val loader = SingletonImageLoader.get(app)
        val seen = HashSet<Any>()

        // Visible rows first, in the order they are painted, then a short runway past the last one.
        val order = visibleIndices.filter { it in songs.indices } +
            ((visibleIndices.maxOrNull() ?: -1) + 1..(visibleIndices.maxOrNull() ?: -1) + ahead)
                .filter { it in songs.indices }
        val uris = order.mapNotNull { songs[it].artworkUri }.filter { seen.add(it) }

        suspend fun warmUri(uri: Any) {
            coroutineContext.ensureActive()
            val key = "${XvoxArtworkCache.keyFor(uri)}_$exactSize"
            if (XvoxArtworkCache.get(key) != null) return
            try {
                val builder = ImageRequest.Builder(app)
                    .data(uri)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.DISABLED)
                if (originalQuality) {
                    builder.size(Size.ORIGINAL).precision(Precision.INEXACT)
                } else {
                    builder.size(exactSize, exactSize).precision(Precision.EXACT)
                }
                val result = loader.execute(builder.build())
                (result.image as? BitmapImage)?.bitmap?.let { bitmap ->
                    XvoxArtworkCache.markSuccessful(uri)
                    bitmap.prepareToDraw()
                    XvoxArtworkCache.put(key, bitmap)
                } ?: XvoxArtworkCache.markFailed(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                XvoxArtworkCache.markFailed(uri)
            }
        }

        for (uri in uris) warmUri(uri)
    }
}
