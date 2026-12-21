package com.xvox.music.prototype

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/* ---------- dominant colour of a cover ---------- */

/** most "colourful" common colour of a cover; falls back to a mid grey for monochrome art */
internal fun dominantColor(art: ImageBitmap): Color {
    val src = art.asAndroidBitmap()
    val small = android.graphics.Bitmap.createScaledBitmap(src, 16, 16, true)
    val px = IntArray(16 * 16)
    small.getPixels(px, 0, 16, 0, 0, 16, 16)
    val hsv = FloatArray(3)
    val weight = FloatArray(12)
    val sumR = FloatArray(12); val sumG = FloatArray(12); val sumB = FloatArray(12)
    var avgR = 0f; var avgG = 0f; var avgB = 0f
    for (p in px) {
        val r = android.graphics.Color.red(p) / 255f
        val g = android.graphics.Color.green(p) / 255f
        val b = android.graphics.Color.blue(p) / 255f
        avgR += r; avgG += g; avgB += b
        android.graphics.Color.colorToHSV(p, hsv)
        val w = 0.15f + hsv[1] * hsv[2]
        val k = (hsv[0] / 30f).toInt().coerceIn(0, 11)
        weight[k] += w; sumR[k] += r * w; sumG[k] += g * w; sumB[k] += b * w
    }
    val best = weight.indices.maxByOrNull { weight[it] } ?: 0
    val n = px.size.toFloat()
    val c = if (weight[best] > 0f) Color(sumR[best] / weight[best], sumG[best] / weight[best], sumB[best] / weight[best])
    else Color(avgR / n, avgG / n, avgB / n)
    // keep it usable as a fill under white text: not too light, not pitch black
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[2] = hsv[2].coerceIn(0.28f, 0.78f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
internal fun rememberDominant(art: ImageBitmap?): Color? {
    val s = produceState<Color?>(null, art) {
        value = art?.let { withContext(Dispatchers.Default) { dominantColor(it) } }
    }
    return s.value
}

/** gradient that eases in from transparent to the colour (no visible band start) */
internal fun easedScrim(c: Color): Brush = Brush.verticalGradient(
    0.00f to c.copy(alpha = 0f),
    0.28f to c.copy(alpha = 0.05f),
    0.44f to c.copy(alpha = 0.20f),
    0.60f to c.copy(alpha = 0.46f),
    0.78f to c.copy(alpha = 0.80f),
    1.00f to c.copy(alpha = 0.96f)
)

internal fun Color.darkened(f: Float = 0.62f) = Color(red * f, green * f, blue * f, alpha)
