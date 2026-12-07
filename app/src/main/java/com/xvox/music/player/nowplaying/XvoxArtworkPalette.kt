package com.xvox.music.player.nowplaying

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.xvox.music.artwork.XvoxArtworkCache
import com.xvox.music.core.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** A song-specific key prevents album-art/cache lookups from being reused for a different track. */
internal fun Song.xvoxArtworkPaletteKey(): String =
    "${id}|${contentUri}|${artworkUri?.toString().orEmpty()}"

/**
 * Now Playing's faithful cover-background extractor.
 *
 * Every cover is first reduced to a stable 64 × 64 image, then similar RGB pixels are clustered.
 * Tiny logo, text, and accent clusters are ignored before the largest meaningful region is mapped
 * from RGB to HSL. Hue stays untouched; only extreme lightness and extremely harsh saturation are
 * balanced so both light and dark theme text remain usable over the resulting background.
 */
class XvoxArtworkPaletteLoader(
    context: Context
) {
    private val appContext = context.applicationContext

    companion object {
        private val cache = android.util.LruCache<String, Color>(1024)
        // Keep failure provenance alongside the palette cache. A URI can be present yet unreadable;
        // callers then need to use that song's themed wave palette rather than treating a generic
        // hash estimate as extracted cover colour.
        private val fallbackCache = android.util.LruCache<String, Boolean>(1024)
        // Multi-colour swatches (4-6 cover colours) power the iOS Now Playing colour field.
        private val swatchCache = android.util.LruCache<String, List<Color>>(512)
        private const val TargetSide = 64
        private const val SimilarRgbDistance = 48
        private const val SimilarRgbDistanceSquared = SimilarRgbDistance * SimilarRgbDistance
        private const val TinyClusterShare = .015f
        /** RGB distance under which two cover clusters count as the same colour. */
        private const val SwatchMinDistance = .16f
    }

    private data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

    /** An online RGB cluster whose centre continuously follows its member pixels. */
    private class RgbCluster(red: Int, green: Int, blue: Int) {
        var population = 1
            private set
        private var redTotal = red.toLong()
        private var greenTotal = green.toLong()
        private var blueTotal = blue.toLong()

        fun distanceSquared(red: Int, green: Int, blue: Int): Int {
            val redDifference = red - averageRed
            val greenDifference = green - averageGreen
            val blueDifference = blue - averageBlue
            return redDifference * redDifference +
                greenDifference * greenDifference +
                blueDifference * blueDifference
        }

        fun add(red: Int, green: Int, blue: Int) {
            population++
            redTotal += red
            greenTotal += green
            blueTotal += blue
        }

        val averageRed: Int get() = (redTotal / population).toInt()
        val averageGreen: Int get() = (greenTotal / population).toInt()
        val averageBlue: Int get() = (blueTotal / population).toInt()
    }

    private fun getCachedBitmap(uri: Uri): Bitmap? {
        val base = XvoxArtworkCache.keyFor(uri)
        return XvoxArtworkCache.get("${base}_1024")
            // Now Playing prewarms its exact original key. Reuse that decoded bitmap for the
            // tiny palette sample rather than triggering a parallel cover decode mid-swipe.
            ?: XvoxArtworkCache.get("${base}_0")
            ?: XvoxArtworkCache.get("${base}_640")
            ?: XvoxArtworkCache.get("${base}_512")
            ?: XvoxArtworkCache.get("${base}_320")
            ?: XvoxArtworkCache.get("${base}_256")
            ?: XvoxArtworkCache.get("${base}_160")
            ?: XvoxArtworkCache.get(base)
    }

    /**
     * A palette cache is scoped to the song identity as well as its artwork URI. Some media
     * providers recycle cover references while changing a track's artwork, so URI-only caching can
     * paint a valid-but-wrong previous palette on the next song.
     */
    private fun paletteCacheKey(uri: Uri?, songKey: String): String {
        val normalizedSongKey = songKey.trim()
        if (normalizedSongKey.isNotBlank()) return normalizedSongKey
        return uri?.toString()?.takeIf { it.isNotBlank() }.orEmpty()
    }

    /**
     * Never decode or examine pixels on the UI thread during ordinary paging. The surrounding
     * palette state preloads the current and neighbouring covers, while this immediate value keeps
     * a first frame responsive.
     */
    fun cachedColor(uri: Uri?, songKey: String = ""): Color? =
        paletteCacheKey(uri, songKey).takeIf { it.isNotBlank() }?.let(cache::get)

    /** True when this key resolved to an unreadable/missing image rather than decoded cover pixels. */
    fun usedFallback(uri: Uri?, songKey: String = ""): Boolean =
        paletteCacheKey(uri, songKey).takeIf { it.isNotBlank() }?.let(fallbackCache::get) == true

    fun fastEstimate(uri: Uri?, songKey: String = ""): Color =
        cachedColor(uri, songKey) ?: fallback(songKey)

    /**
     * The Mini Player warms the selected cover on IO before Now Playing can rise. Opening then
     * reads that completed shared value only—never image pixels on the UI thread—so the current
     * cover keeps its own backdrop instead of flashing through a temporary palette.
     */
    fun initialEstimate(uri: Uri?, songKey: String = ""): Color = fastEstimate(uri, songKey)

    suspend fun load(uri: Uri?, songKey: String = ""): Color {
        val key = paletteCacheKey(uri, songKey)
        if (key.isBlank()) return fallback(songKey)
        cache[key]?.let { return it }

        var fellBack = false
        val result = withContext(Dispatchers.IO) {
            val bitmap = uri?.let { coverUri -> decodeCover(coverUri) }
            val extracted = bitmap?.let { source ->
                runCatching { extract(source) }.getOrNull()
            }
            if (extracted == null) {
                fellBack = true
                fallback(songKey)
            } else {
                extracted
            }
        }

        cache.put(key, result)
        if (fellBack) fallbackCache.put(key, true) else fallbackCache.remove(key)
        return result
    }

    /** Reduces the cover to the 64 × 64 sampling square, then always releases the scaled copy. */
    private fun <T> withSamplingSquare(bitmap: Bitmap, block: (Bitmap) -> T): T {
        val resized = if (bitmap.width == TargetSide && bitmap.height == TargetSide) bitmap
        else Bitmap.createScaledBitmap(bitmap, TargetSide, TargetSide, true)
        try {
            return block(resized)
        } finally {
            if (resized !== bitmap && !resized.isRecycled) resized.recycle()
        }
    }

    /**
     * 64 × 64 RGB clustering. At this scale a 1.5% cluster is roughly sixty pixels, so small title
     * lettering or a badge falls away while a genuine colourful region remains eligible.
     * Loudest first, so callers can read either the single dominant region or the leading swatches.
     */
    private fun meaningfulClusters(square: Bitmap): List<RgbCluster> {
        val clusters = ArrayList<RgbCluster>()
        var opaqueSamples = 0

        for (y in 0 until TargetSide) {
            for (x in 0 until TargetSide) {
                val pixel = square.getPixel(x, y)
                if (AndroidColor.alpha(pixel) < 224) continue
                val red = AndroidColor.red(pixel)
                val green = AndroidColor.green(pixel)
                val blue = AndroidColor.blue(pixel)

                var nearest: RgbCluster? = null
                var nearestDistance = Int.MAX_VALUE
                for (cluster in clusters) {
                    val distance = cluster.distanceSquared(red, green, blue)
                    if (distance < nearestDistance) {
                        nearest = cluster
                        nearestDistance = distance
                    }
                }

                if (nearest != null && nearestDistance <= SimilarRgbDistanceSquared) {
                    nearest.add(red, green, blue)
                } else {
                    clusters += RgbCluster(red, green, blue)
                }
                opaqueSamples++
            }
        }

        if (clusters.isEmpty() || opaqueSamples == 0) return emptyList()
        val minimumMeaningfulPopulation = max(
            4,
            ceil(opaqueSamples.toDouble() * TinyClusterShare.toDouble()).toInt()
        )
        return clusters.filter { it.population >= minimumMeaningfulPopulation }
            .ifEmpty { clusters }
            .sortedByDescending { it.population }
    }

    /** The single cover colour Now Playing's backdrop and lyrics tint are built from. */
    private fun extract(bitmap: Bitmap): Color? {
        if (bitmap.width <= 0 || bitmap.height <= 0) return null
        return withSamplingSquare(bitmap) { square ->
            val dominant = meaningfulClusters(square).firstOrNull() ?: return@withSamplingSquare null
            adaptForBackground(
                rgbColor(dominant.averageRed, dominant.averageGreen, dominant.averageBlue)
            )
        }
    }

    /**
     * 4–6 colours straight out of the cover: the loudest distinct clusters, each pulled into a
     * usable painted band (never pure black or blown-out white) so gradients over them stay rich.
     * When a cover is nearly monochrome the list is completed with tonal relatives of its dominant
     * colour, so the field always has enough shape to draw.
     */
    private fun extractSwatches(bitmap: Bitmap, count: Int): List<Color> {
        if (bitmap.width <= 0 || bitmap.height <= 0) return emptyList()
        return withSamplingSquare(bitmap) { square ->
            val picked = ArrayList<Color>()
            for (cluster in meaningfulClusters(square)) {
                val colour = adaptAsSwatch(cluster.averageRed, cluster.averageGreen, cluster.averageBlue)
                if (picked.none { rgbDistance(it, colour) < SwatchMinDistance }) picked += colour
                if (picked.size >= count) break
            }
            picked
        }
    }

    /** Swatches keep more chroma and a wider lightness band than the single-background colour. */
    private fun adaptAsSwatch(red: Int, green: Int, blue: Int): Color {
        val hsl = rgbToHsl(red, green, blue)
        val saturation = (hsl.saturation * .96f + .16f).coerceIn(0f, .94f)
        val lightness = if (hsl.lightness <= .50f) {
            .30f + .30f * hsl.lightness
        } else {
            .45f + .46f * (hsl.lightness - .50f)
        }
        return hslToColor(hsl.hue, saturation, lightness.coerceIn(.24f, .78f))
    }

    private fun rgbDistance(first: Color, second: Color): Float {
        val red = first.red - second.red
        val green = first.green - second.green
        val blue = first.blue - second.blue
        return kotlin.math.sqrt(red * red + green * green + blue * blue)
    }

    /** Hue-shifted relatives of one colour, used to top a near-monochrome cover up to six tones. */
    private fun tintRelatives(base: Color, seed: String, count: Int): List<Color> {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(base.toArgb(), hsv)
        val hueOffset = (abs(seed.hashCode()) % 60).toFloat()
        return (0 until count).map { index ->
            val hue = (hsv[0] + hueOffset + (index + 1) * 41f) % 360f
            val saturation = (hsv[1] * (1f + .05f * index)).coerceIn(.24f, .92f)
            val value = (hsv[2] + .06f * ((index % 3) - 1)).coerceIn(.34f, .9f)
            Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
        }
    }

    /** Deterministic theme-tinted set for covers that cannot be read at all. */
    private fun fallbackSwatches(seed: String, count: Int): List<Color> {
        val base = fallback(seed)
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(base.toArgb(), hsv)
        return (0 until count).map { index ->
            val hue = (hsv[0] + index * (360f / count) * .62f) % 360f
            val saturation = (hsv[1] * (0.8f + .06f * index)).coerceIn(.22f, .9f)
            val value = (.40f + .06f * (index % 4)).coerceIn(.3f, .82f)
            Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value)))
        }
    }

    /** Cache-first cover decode. Coil's execute is suspending, so this is too. */
    private suspend fun decodeCover(uri: Uri): Bitmap? {
        getCachedBitmap(uri)?.let { return it }
        return runCatching {
            val loader = SingletonImageLoader.get(appContext)
            val request = ImageRequest.Builder(appContext)
                .data(uri)
                .size(TargetSide, TargetSide)
                .allowHardware(false)
                .build()
            val response = loader.execute(request)
            (response.image as? coil3.BitmapImage)?.bitmap
        }.getOrNull()
    }

    /** Warm, already-extracted swatches for the first frame; never decodes on the UI thread. */
    fun cachedSwatches(uri: Uri?, songKey: String = ""): List<Color>? =
        paletteCacheKey(uri, songKey).takeIf { it.isNotBlank() }?.let(swatchCache::get)

    /**
     * Loads the cover's 4–6 colour field. Always returns [count] colours so the caller can animate
     * a fixed number of shapes and never flicker between two different list sizes.
     */
    suspend fun loadSwatches(uri: Uri?, songKey: String = "", count: Int = 6): List<Color> {
        val key = paletteCacheKey(uri, songKey)
        if (key.isBlank()) return fallbackSwatches(songKey, count)
        swatchCache.get(key)?.let { cached -> return completeSwatches(cached, key, count) }

        val result = withContext(Dispatchers.IO) {
            val bitmap = uri?.let { coverUri -> decodeCover(coverUri) }
            val extracted = bitmap?.let { runCatching { extractSwatches(it, count) }.getOrNull() }
            extracted.orEmpty()
        }
        val complete = completeSwatches(result, key, count)
        swatchCache.put(key, complete)
        return complete
    }

    private fun completeSwatches(picked: List<Color>, seed: String, count: Int): List<Color> {
        if (picked.isEmpty()) return fallbackSwatches(seed, count)
        if (picked.size >= count) return picked.take(count)
        val filled = ArrayList(picked)
        val relatives = tintRelatives(picked.first(), seed, count - picked.size)
        filled += relatives
        return filled.take(count)
    }

    /**
     * Preserve the cover's hue exactly and almost all of its saturation. Lightness is compressed
     * into a durable middle band: black becomes charcoal, white becomes light grey, while dark
     * and light variants of red, blue, or green remain distinct rather than converging to a preset.
     */
    private fun adaptForBackground(color: Color): Color {
        val hsl = rgbToHsl(
            (color.red * 255f).toInt(),
            (color.green * 255f).toInt(),
            (color.blue * 255f).toInt()
        )

        // Only take the hard edge off neon-level saturation. Ordinary artwork saturation stays as-is.
        val harshness = ((hsl.saturation - .92f) / .08f).coerceIn(0f, 1f)
        val saturation = (hsl.saturation - .08f * harshness).coerceIn(0f, 1f)

        // This ordered, centre-preserving mapping keeps light/dark cover identity while removing
        // unusable extremes: 0.00 -> 0.30 charcoal, 0.50 -> 0.50, 1.00 -> 0.62 mid/light grey.
        // Dark-red versus light-red (and the other hues) therefore remain visibly distinct.
        val lightness = if (hsl.lightness <= .50f) {
            .30f + .40f * hsl.lightness
        } else {
            .50f + .24f * (hsl.lightness - .50f)
        }
        return hslToColor(hsl.hue, saturation, lightness.coerceIn(.30f, .62f))
    }

    private fun fallback(seed: String): Color {
        if (seed.isBlank()) return hslToColor(235f, .18f, .50f)
        val hue = (abs(seed.hashCode()) % 360).toFloat()
        return hslToColor(hue, .40f, .50f)
    }

    private fun rgbToHsl(red: Int, green: Int, blue: Int): Hsl {
        val r = red / 255f
        val g = green / 255f
        val b = blue / 255f
        val maximum = max(r, max(g, b))
        val minimum = min(r, min(g, b))
        val delta = maximum - minimum
        val lightness = (maximum + minimum) / 2f
        if (delta <= .00001f) return Hsl(0f, 0f, lightness)

        val saturation = delta / (1f - abs(2f * lightness - 1f)).coerceAtLeast(.00001f)
        val hue = when (maximum) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return Hsl(hue, saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))
    }

    private fun hslToColor(hue: Float, saturation: Float, lightness: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val chroma = (1f - abs(2f * l - 1f)) * s
        val secondary = chroma * (1f - abs((h / 60f) % 2f - 1f))
        val (red, green, blue) = when (h.toInt()) {
            in 0 until 60 -> Triple(chroma, secondary, 0f)
            in 60 until 120 -> Triple(secondary, chroma, 0f)
            in 120 until 180 -> Triple(0f, chroma, secondary)
            in 180 until 240 -> Triple(0f, secondary, chroma)
            in 240 until 300 -> Triple(secondary, 0f, chroma)
            else -> Triple(chroma, 0f, secondary)
        }
        val match = l - chroma / 2f
        return Color(red + match, green + match, blue + match)
    }

    private fun rgbColor(red: Int, green: Int, blue: Int): Color = Color(
        red = red / 255f,
        green = green / 255f,
        blue = blue / 255f
    )
}
