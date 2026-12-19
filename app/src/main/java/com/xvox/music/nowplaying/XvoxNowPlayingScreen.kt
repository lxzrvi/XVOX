package com.xvox.music.nowplaying

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* =====================================================================
   NOW PLAYING — BitChord-style design (spec-faithful implementation).
   No Material; custom vector icons; palette-driven mesh backdrop;
   full-bleed cover, karaoke lyrics, queue, conveyor transport.
   Real playback hook: pass an NpEngine (wired to XvoxPlayer).
   ===================================================================== */

/* ---------- icons (24x24 vector paths) ---------- */

private object Ico {
    const val BACK_D = "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z"
    const val PLAY_D = "M8,5v14l11,-7z"
    const val PAUSE_D = "M6,5h4v14h-4zM14,5h4v14h-4z"
    const val NEXT_A = "M6,18l8.5,-6L6,6v12z"
    const val NEXT_B = "M16,6v12h2V6h-2z"
    const val PREV_A = "M18,6v12l-8.5,-6z"
    const val PREV_B = "M6,6v12h2V6h-2z"
    const val REPEAT_D = "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4z"
    const val SHUFFLE_D = "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zM14.5,14.5L17.96,17.96 20,15.5V20h-5.5l-2.04,-2.04 2.04,-2.04 -1.42,-1.41 -1.42,1.41 -1.42,-1.41 1.42,-1.42z"
    const val VOLUME_D = "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z"
    const val QUOTE_D = "M6,17h3l2,-4V7H5v6h3zM14,17h3l2,-4V7h-6v6h3z"
    const val QUEUE_D = "M15,6H3v2h12V6zM15,10H3v2h12v-2zM3,16h8v-2H3v2zM17,6v8.18c-0.31,-0.11 -0.65,-0.18 -1,-0.18 -1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3V8h3V6h-5z"
    const val DISMISS_D = "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z"
    const val OUT_D = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM11,19.93c-3.95,-0.49 -7,-3.85 -7,-7.93 0,-0.62 0.08,-1.21 0.21,-1.79L9,15v1c0,1.1 0.9,2 2,2v1.93zM17.9,17.39c-0.26,-0.81 -1,-1.39 -1.9,-1.39h-1v-3c0,-0.55 -0.45,-1 -1,-1H8v-2h2c0.55,0 1,-0.45 1,-1V7h2c1.1,0 2,-0.9 2,-2v-0.41c2.93,1.19 5,4.06 5,7.41 0,2.08 -0.8,3.97 -2.1,5.39z"
}

private object Pth {
    private val parser = PathParser()
    private val cache = HashMap<String, Path>()

    fun ico(d: String, w: Float, h: Float): Path = cache.getOrPut("$d|$w|$h") {
        val base = parser.parsePathString(d).toPath()
        val ap = android.graphics.Path(base.asAndroidPath())
        val m = android.graphics.Matrix()
        m.setScale(w / 24f, h / 24f)
        ap.transform(m)
        Path().apply { asAndroidPath().set(ap) }
    }
}

/* ---------- data model ---------- */

data class NpLine(val t: Float, val text: String)

data class NpPal(val cols: List<Color>, val base: Color, val lum: Float) {
    companion object {
        val FALLBACK = NpPal(
            listOf(Color(0xFF2B2E36), Color(0xFF6E7684), Color(0xFFD7DBE3), Color(0xFF3B3F4A), Color(0xFF9AA1AD)),
            Color(0xFF2B2E36),
            0.12f
        )
    }
}

class Song(
    val title: String,
    val artist: String,
    val album: String,
    val explicit: Boolean,
    val duration: Float,
    val lyrics: List<NpLine>,
    val art: ImageBitmap
) {
    val pal: NpPal = extractPalette(art)
}

/** Real-playback hook: implement over XvoxPlayer/MediaController. */
interface NpEngine {
    fun isPlaying(): Boolean
    fun positionMs(): Long
    fun durationMs(): Long
    fun currentIndex(): Int
    fun toggle()
    fun setVolume(v: Float) {}
    fun seekTo(ms: Long)
    fun skipTo(index: Int)
    fun next()
    fun prev()
}

/* ---------- palette: k-means 5, farthest-point init, 6 iters ---------- */

private fun extractPalette(bmp: ImageBitmap): NpPal {
    val b = bmp.asAndroidBitmap().let { if (it.width > 16) Bitmap.createScaledBitmap(it, 16, 16, true) else it }
    val w = b.width
    val h = b.height
    val px = IntArray(w * h)
    b.getPixels(px, 0, w, 0, 0, w, h)
    val pts = ArrayList<FloatArray>(px.size)
    for (p in px) {
        pts.add(floatArrayOf(((p shr 16) and 0xFF) / 255f, ((p shr 8) and 0xFF) / 255f, (p and 0xFF) / 255f))
    }
    if (pts.isEmpty()) return NpPal.FALLBACK
    val k = 5
    val centers = ArrayList<FloatArray>()
    centers.add(pts[pts.size / 2].copyOf())
    while (centers.size < k) {
        var best = pts[0]
        var bestD = -1f
        for (p in pts) {
            var dMin = Float.MAX_VALUE
            for (c in centers) {
                val d = (p[0] - c[0]).pow(2) + (p[1] - c[1]).pow(2) + (p[2] - c[2]).pow(2)
                if (d < dMin) dMin = d
            }
            if (dMin > bestD) {
                bestD = dMin
                best = p
            }
        }
        centers.add(best.copyOf())
    }
    val assign = IntArray(pts.size)
    repeat(6) {
        for (i in pts.indices) {
            var bi = 0
            var bd = Float.MAX_VALUE
            for (ci in centers.indices) {
                val c = centers[ci]
                val p = pts[i]
                val d = (p[0] - c[0]).pow(2) + (p[1] - c[1]).pow(2) + (p[2] - c[2]).pow(2)
                if (d < bd) {
                    bd = d
                    bi = ci
                }
            }
            assign[i] = bi
        }
        val sums = Array(k) { FloatArray(4) }
        for (i in pts.indices) {
            val a = sums[assign[i]]
            a[0] += pts[i][0]; a[1] += pts[i][1]; a[2] += pts[i][2]; a[3] += 1f
        }
        for (ci in 0 until k) {
            val a = sums[ci]
            if (a[3] > 0f) centers[ci] = floatArrayOf(a[0] / a[3], a[1] / a[3], a[2] / a[3])
        }
    }
    val counts = IntArray(k)
    for (i in assign) counts[i]++
    val order = (0 until k).sortedByDescending { counts[it] }
    val cols = order.map { ci ->
        val c = centers[ci]
        val hsl = rgbToHsl(c[0], c[1], c[2])
        Color.hsl(hsl[0], (hsl[1] * 1.12f).coerceIn(0f, 1f), hsl[2])
    }.distinct().take(5)
    val finalCols = cols.ifEmpty { NpPal.FALLBACK.cols }
    val top = finalCols[0]
    val th = FloatArray(3)
    colorToHsl(top, th)
    val base = Color.hsl(th[0], (th[1] * 0.8f).coerceIn(0f, 1f), (th[2] * 0.42f).coerceIn(0.02f, 1f))
    val lum = (th[2] * 0.6f + th[1] * 0.2f + 0.1f).coerceIn(0f, 1f)
    return NpPal(finalCols, base, lum)
}

private fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
    val maxV = max(r, max(g, b))
    val minV = min(r, min(g, b))
    val l = (maxV + minV) / 2f
    if (maxV == minV) return floatArrayOf(0f, 0f, l)
    val d = maxV - minV
    val s = if (l > 0.5f) d / (2f - maxV - minV) else d / (maxV + minV)
    val h = when (maxV) {
        r -> ((g - b) / d + (if (g < b) 6 else 0)) * 60f
        g -> ((b - r) / d + 2) * 60f
        else -> ((r - g) / d + 4) * 60f
    }
    return floatArrayOf(h, s, l)
}

private fun colorToHsl(c: Color, out: FloatArray) {
    val a = rgbToHsl(c.red, c.green, c.blue)
    out[0] = a[0]; out[1] = a[1]; out[2] = a[2]
}

/* ---------- procedural cover art (demo songs) ---------- */

private fun renderCover(seed: Int, size: Int = 512): ImageBitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val rnd = Random(seed * 31L + 17L)
    val hue = rnd.nextFloat() * 360f
    val base = Color.hsl(hue, 0.5f, 0.22f)
    val mid = Color.hsl((hue + 28f) % 360f, 0.62f, 0.42f)
    val hi = Color.hsl((hue + 56f) % 360f, 0.7f, 0.62f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(
        0f, 0f, size * 0.7f, size.toFloat(),
        intArrayOf(base.toArgb(), mid.toArgb()), null, Shader.TileMode.CLAMP
    )
    c.drawPaint(paint)
    val cx = size * (0.3f + rnd.nextFloat() * 0.5f)
    val cy = size * (0.3f + rnd.nextFloat() * 0.5f)
    val r = size * (0.4f + rnd.nextFloat() * 0.45f)
    paint.shader = RadialGradient(cx, cy, r, intArrayOf(hi.toArgb(), mid.toArgb()), null, Shader.TileMode.CLAMP)
    c.drawCircle(cx, cy, r, paint)
    val bandH = size * (0.035f + rnd.nextFloat() * 0.03f)
    val bandY = size * (0.3f + rnd.nextFloat() * 0.5f)
    c.drawRect(0f, bandY, size.toFloat(), bandY + bandH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hi.copy(alpha = 0.55f).toArgb() })
    val vign = Paint(Paint.ANTI_ALIAS_FLAG)
    vign.shader = RadialGradient(size / 2f, size / 2f, size * 0.72f, intArrayOf(0, 0x90000000.toInt()), null, Shader.TileMode.CLAMP)
    c.drawPaint(vign)
    return bmp.asImageBitmap()
}

private fun parseLrc(lrcText: String, title: String, artist: String, album: String, duration: Float, art: ImageBitmap): Song {
    val re = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]")
    val lines = lrcText.lineSequence().mapNotNull { raw ->
        val ms = re.findAll(raw).toList()
        if (ms.isEmpty()) return@mapNotNull null
        val text = re.replace(raw, "").trim()
        if (text.isEmpty()) return@mapNotNull null
        ms.map { m ->
            val min = m.groupValues[1].toFloatOrNull() ?: 0f
            val sec = m.groupValues[2].toFloatOrNull() ?: 0f
            val frac = m.groupValues[3].let { if (it.isEmpty()) 0f else ("0.$it").toFloatOrNull() ?: 0f }
            NpLine(min * 60f + sec + frac, text)
        }
    }.flatten().toList().sortedBy { it.t }
    return Song(title, artist, album, false, duration, lines, art)
}

fun buildDemoSongs(): List<Song> {
    data class Q(val title: String, val artist: String, val album: String, val lyr: String, val explicit: Boolean)
    val raw = listOf(
        Q("Night Bus", "Signal Path", "Neon Autobahn", """
            [00:00:02.20] The city folds into the glass
            [00:00:13.50] We ride the last blue line
            [00:00:25.00] Nobody asks where the night went
            [00:00:36.00] The engine hums the melody
            [00:00:47.00] The windows fill with stars
            [00:00:58.00] Every stop is a memory
            [00:01:09.00] And every mile is a verse
            [00:01:20.00] We are the night bus
            [00:01:31.00] Rolling through the silence
            [00:01:42.00] Holding on to the glow
        """.trimIndent(), false),
        Q("Parallel Lines", "Signal Path", "Neon Autobahn", """
            [00:00:02.00] We move like lines that never meet
            [00:00:13.20] Chasing the same horizon
            [00:00:24.00] The neon writes our names in light
            [00:00:35.00] And the rain erases them
            [00:00:46.00] We keep the rhythm steady
            [00:00:57.00] While the world drifts out of frame
            [00:01:08.00] Parallel but never alone
            [00:01:19.00] Moving through the same dream
            [00:01:30.00] Drawing closer with every beat
            [00:01:41.00] Until the lines converge
        """.trimIndent(), true),
        Q("Cold Start", "Signal Path", "Neon Autobahn", """
            [00:00:01.80] The morning is a blank machine
            [00:00:12.00] The coffee is a quiet fire
            [00:00:23.00] We press the keys and watch it wake
            [00:00:34.00] The world boots up in light
            [00:00:45.00] Every system finds its voice
            [00:00:56.00] Every signal finds its line
            [00:01:07.00] It is a cold start
            [00:01:18.00] But the future warms the screen
            [00:01:29.00] And the day begins to render
            [00:01:40.00] In colors we can name
        """.trimIndent(), false),
        Q("Afterglow", "Signal Path", "Neon Autobahn", """
            [00:00:02.40] The night dissolves into the dawn
            [00:00:13.60] The stars fade but do not leave
            [00:00:25.00] They stay behind the eyes
            [00:00:36.00] A soft and silver echo
            [00:00:47.00] We hold the afterglow
            [00:00:58.00] Like a lantern in the chest
            [00:01:09.00] The world turns but we remember
            [00:01:20.00] The color of the dark
            [00:01:31.00] And the sound of our own hearts
            [00:01:42.00] Beating in the afterglow
        """.trimIndent(), false)
    )
    return raw.mapIndexed { i, q ->
        parseLrc(q.lyr, q.title, q.artist, q.album, 205f, renderCover(i + 1))
    }
}

/* ---------- easing + falloff constants ---------- */

private val EaseHtml = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private val EaseOut = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val LINE_ALPHA = floatArrayOf(1f, 0.5f, 0.45f, 0.40f, 0.36f, 0.32f, 0.30f)
private val LINE_BLUR = floatArrayOf(0f, 0.5f, 1f, 1.6f, 2.2f, 2.8f, 3.4f)

/* ---------- state ---------- */

private class NpState(val songs: List<Song>, private val scope: CoroutineScope, val engine: NpEngine?) {
    var idx by mutableIntStateOf(0)
    var playing by mutableStateOf(true)
    var pos by mutableFloatStateOf(0f)
    var loading by mutableStateOf(false)
    var lyLoading by mutableStateOf(true)
    var intro by mutableStateOf(true)
    var scrubbing by mutableStateOf(false)
    var dragX by mutableFloatStateOf(0f)
    var lyrOpen by mutableStateOf(false)
    var queOpen by mutableStateOf(false)
    var away by mutableFloatStateOf(0f)
    var browsing by mutableStateOf(false)
    var browseStamp by mutableLongStateOf(0L)
    var lastUserScroll by mutableLongStateOf(0L)
    var vol by mutableFloatStateOf(0.7f)
    var shuf by mutableStateOf(false)
    var rep by mutableIntStateOf(0)
    var auto by mutableStateOf(false)
    var menuOpen by mutableStateOf(false)
    var sheetOpen by mutableStateOf(false)
    var moreBounds by mutableStateOf(Rect(0f, 0f, 0f, 0f))
    var trTarget by mutableIntStateOf(0)
    var trDir by mutableIntStateOf(1)
    var animP by mutableFloatStateOf(0f)
    var rubber by mutableFloatStateOf(0f)
    var settling by mutableStateOf(false)
    var token by mutableIntStateOf(0)

    val dur: Float
        get() = engine?.durationMs()?.takeIf { it > 0 }?.let { it / 1000f }
            ?: songs.getOrNull(idx)?.duration ?: 205f

    fun togglePlay() {
        if (engine != null) engine.toggle() else playing = !playing
    }

    fun seek(t: Float) {
        val c = t.coerceIn(0f, dur)
        if (engine != null) engine.seekTo((c * 1000f).toLong()) else pos = c
    }

    fun skipTo(i: Int, dir: Int = if (i > idx) 1 else -1) {
        val target = i.coerceIn(0, songs.lastIndex)
        if (target == idx && trTarget == idx) return
        trDir = if (dir == 0) 1 else dir
        trTarget = target
        if (engine != null) {
            engine.skipTo(target)
        }
        token++
        scope.launch {
            loading = true
            delay(280)
            idx = target
            pos = 0f
            loading = false
            lyLoading = true
            delay(360)
            lyLoading = false
        }
    }

    fun onNext(dir: Int = 1) {
        val i = (idx + dir).let { if (it < 0) songs.size - 1 else if (it >= songs.size) 0 else it }
        skipTo(i, dir)
    }

    fun dragTo(deltaNorm: Float) {
        if (settling) return
        val span = 1f
        val raw = deltaNorm * span
        rubber = if ((idx == 0 && raw < 0) || (idx == songs.lastIndex && raw > 0)) raw * 0.25f else raw
        animP = (idx.toFloat() + rubber).coerceIn(-1.2f, 1.2f)
    }

    fun release(vel: Float) {
        if (settling) return
        val p = animP
        val commit = abs(p - idx.toFloat()) > 0.35f || abs(vel) > 1.2f
        val dir = if (p > idx.toFloat()) 1 else if (p < idx.toFloat()) -1 else if (vel > 0) 1 else -1
        val target = (idx + dir).let { if (it < 0) songs.size - 1 else if (it >= songs.size) 0 else it }
        if (commit && target != idx) {
            skipTo(target, dir)
        }
        settleBack()
    }

    fun settleBack() {
        settling = true
        scope.launch {
            Animatable(animP).animateTo(
                targetValue = idx.toFloat(),
                animationSpec = spring(dampingRatio = 0.95f, stiffness = 230f)
            ) {
                animP = value
                rubber = value - idx.toFloat()
                if (abs(value - idx.toFloat()) < 0.004f) {
                    animP = idx.toFloat()
                    rubber = 0f
                    settling = false
                }
            }
            animP = idx.toFloat()
            rubber = 0f
            settling = false
        }
    }

    fun userScrolled() {
        lastUserScroll = System.currentTimeMillis()
        browsing = true
        browseStamp = lastUserScroll
    }
}

/* ---------- entry points ---------- */

@Composable
fun BitChordNowPlayingDemo(modifier: Modifier = Modifier, onClose: () -> Unit = {}) {
    val songs = remember { buildDemoSongs() }
    BitChordNowPlaying(songs = songs, modifier = modifier, onClose = onClose)
}

@Composable
fun BitChordNowPlaying(
    songs: List<Song>,
    modifier: Modifier = Modifier,
    engine: NpEngine? = null,
    onClose: () -> Unit = {}
) {
    if (songs.isEmpty()) return
    val scope = rememberCoroutineScope()
    val st = remember(songs, engine) { NpState(songs, scope, engine) }
    val s = songs[st.idx.coerceIn(0, songs.lastIndex)]
    val density = LocalDensity.current

    // playback clock (real engine or design-local simulation)
    LaunchedEffect(engine) {
        while (true) {
            withFrameNanos {
                if (engine != null) {
                    st.pos = engine.positionMs() / 1000f
                    st.playing = engine.isPlaying()
                    val ei = engine.currentIndex()
                    if (ei in songs.indices && ei != st.idx && !st.settling && abs(st.animP - st.idx) < 0.01f) {
                        st.idx = ei
                    }
                } else {
                    if (st.playing && !st.scrubbing && !st.loading && !st.intro) {
                        st.pos += 0.016f
                        if (st.pos >= st.dur) {
                            st.pos = st.dur
                            st.onNext(1)
                        }
                    }
                }
            }
        }
    }

    // intro + browsing return
    LaunchedEffect(Unit) {
        delay(520)
        st.intro = false
        delay(420)
        st.lyLoading = false
    }
    LaunchedEffect(st.browsing) {
        if (st.browsing) {
            val stamp = st.browseStamp
            while (st.browsing && st.browseStamp == stamp) {
                withFrameNanos { }
                if (System.currentTimeMillis() - st.lastUserScroll > 1800) st.browsing = false
            }
        }
    }

    val panelOpen = st.lyrOpen || st.queOpen
    val panelAnim = remember { Animatable(0f) }
    LaunchedEffect(panelOpen) {
        panelAnim.animateTo(if (panelOpen) 1f else 0f, tween(380, easing = EaseHtml))
    }
    val panel = panelAnim.value

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(songs) {
                detectHorizontalDragGestures(
                    onDragStart = { st.dragX = 0f },
                    onDragEnd = { st.release(st.dragX) },
                    onHorizontalDrag = { _, amount ->
                        st.dragX += amount / size.width.toFloat()
                        st.dragTo(st.dragX)
                    }
                )
            }
    ) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val G = 26.dp

        MeshBackdrop(st, s, Modifier.fillMaxSize())

        // full-bleed cover with swipe-follow + morph to 47dp header thumb
        val coverSizeDp = Dp(maxWidth.value + (47f - maxWidth.value) * panel)
        val coverSizePx = with(density) { coverSizeDp.toPx() }
        val coverOffsetX = (wPx - coverSizePx - with(density) { (G + 44.dp).toPx() }) * panel
        val coverOffsetY = hPx * 0.13f + (with(density) { 22.dp.toPx() } - hPx * 0.13f) * panel
        val swipeShift = (st.animP - st.idx.toFloat()) * wPx * 0.9f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = if (panel < 0.01f) swipeShift else 0f
                    alpha = 1f - panel * 0.15f
                }
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        this.translationX = coverOffsetX
                        this.translationY = coverOffsetY
                    }
                    .size(with(density) { coverSizePx.toDp() })
                    .drawWithCache {
                        val bmp = s.art.asAndroidBitmap()
                        val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                        val fade = Bitmap.createBitmap(1, 512, Bitmap.Config.ARGB_8888).also {
                            val cv = Canvas(it)
                            val p = Paint()
                            p.shader = LinearGradient(
                                0f, 0f, 0f, 512f,
                                intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt()),
                                floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP
                            )
                            cv.drawRect(0f, 0f, 1f, 512f, p)
                        }
                        val fadeShader = BitmapShader(fade, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            this.shader = ComposeShader(shader, fadeShader, PorterDuff.Mode.DST_IN)
                        }
                        val radius = 8.dp.toPx() * panel
                        onDrawBehind {
                            drawIntoCanvas { cv ->
                                cv.nativeCanvas.drawRoundRect(RectF(0f, 0f, size.width, size.height), radius, radius, paint)
                            }
                        }
                    }
            ) {}
        }

        // bottom black gradient scrim for readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            0.72f to Color.Black.copy(alpha = 0.72f),
                            1f to Color.Black
                        )
                    )
                }
        ) {}

        // lyrics / queue panel
        if (panel > 0.001f) {
            if (st.lyrOpen) {
                LyricsPanel(st, s, panel, Modifier.fillMaxSize())
            } else {
                QueuePanel(st, songs, panel, Modifier.fillMaxSize())
            }
        }

        // handle + top row
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 34.dp, height = 4.dp)
                    .background(Color.White.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
            ) {}
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    IconPath(Ico.BACK_D, Color.White.copy(alpha = 0.9f), 20.dp)
                }
                Spacer(Modifier.weight(1f))
                BcText(
                    "Playing from album",
                    TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, letterSpacing = 0.08.em, color = Color.White.copy(alpha = 0.75f))
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(44.dp)
                        .onGloballyPositioned { c ->
                            val p = c.localToWindow(Offset(0f, 0f))
                            val d = density.density
                            st.moreBounds = Rect(p.x / d, p.y / d, (p.x + c.size.width) / d, (p.y + c.size.height) / d)
                        }
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            st.menuOpen = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    BcText("⋯", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 20.sp, color = Color.White.copy(alpha = 0.9f)))
                }
            }

            Spacer(Modifier.weight(1f))

            // title row climbs toward header as panel opens
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = G)
                    .graphicsLayer { translationY = -58.dp.toPx() * panel }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        BcText(
                            s.title,
                            TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = (22f - 7f * panel).sp,
                                color = Color.White
                            )
                        )
                        BcText(
                            s.artist,
                            TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = (13f - 2f * panel).sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        )
                    }
                    if (s.explicit) {
                        Box(
                            Modifier
                                .size(16.dp)
                                .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            BcText("E", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 9.sp, color = Color.White))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                StatusStrip(st)
                Spacer(Modifier.height(8.dp))
                ThinSlider(
                    progress = if (st.dur > 0f) (st.pos / st.dur).coerceIn(0f, 1f) else 0f,
                    onSeek = { f -> st.seek(f * st.dur) },
                    onScrub = { st.scrubbing = it }
                )
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BcText(fmt(st.pos), TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f)))
                    BcText(fmt(st.dur), TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f)))
                }
                Spacer(Modifier.height(16.dp))
                TransportRow(st)
                Spacer(Modifier.height(14.dp))
                VolumeRow(st)
                Spacer(Modifier.height(12.dp))
                ActionRow(st, s)
                Spacer(Modifier.height(26.dp))
            }
        }

        if (st.menuOpen) {
            OptionsMenu(st) { st.menuOpen = false }
        }
        if (st.sheetOpen) {
            OutputSheet(st) { st.sheetOpen = false }
        }
    }
}

/* ---------- backdrop ---------- */

@Composable
private fun MeshBackdrop(st: NpState, s: Song, modifier: Modifier = Modifier) {
    val pal = s.pal
    val t = rememberInfiniteTransition(label = "mesh")
    val phase by t.animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(400_000, easing = LinearEasing)), label = "phase"
    )
    Box(
        modifier.drawBehind {
            drawRect(pal.base)
            for (i in 0 until 5) {
                val col = pal.cols[i % pal.cols.size]
                val fx = (0.5 + 0.35 * cos(phase + i * 1.2)).toFloat()
                val fy = (0.5 + 0.35 * sin(phase * 0.8 + i * 1.7)).toFloat()
                val rad = (0.35 + 0.12 * sin(phase * 0.6 + i)).toFloat() * max(size.width, size.height)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(col.copy(alpha = 0.85f), col.copy(alpha = 0f)),
                        center = Offset(fx * size.width, fy * size.height),
                        radius = rad
                    ),
                    radius = rad,
                    center = Offset(fx * size.width, fy * size.height)
                )
            }
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.25f),
                    1f to Color.Black.copy(alpha = 0.65f)
                )
            )
        }
    )
}

/* ---------- lyrics panel ---------- */

@Composable
private fun LyricsPanel(st: NpState, s: Song, progress: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val scroll = remember { Animatable(0f) }
    val lineHeightPx = with(density) { 44.dp.toPx() }
    val lines = s.lyrics

    val curIdx = lines.indexOfLast { it.t <= st.pos + 0.15f }.coerceAtLeast(0)
    LaunchedEffect(curIdx, st.browsing) {
        if (!st.browsing) {
            scroll.animateTo(curIdx * lineHeightPx, tween(520, easing = EaseHtml))
        }
    }

    var panelH by remember { mutableFloatStateOf(1f) }
    Box(
        modifier
            .graphicsLayer { alpha = progress }
            .background(Color.Black.copy(alpha = 0.55f * progress))
            .onSizeChanged { panelH = it.height.toFloat() }
            .pointerInput(s) {
                detectVerticalDragGestures(
                    onDragStart = { st.userScrolled() },
                    onDragEnd = { st.lastUserScroll = System.currentTimeMillis() },
                    onVerticalDrag = { _, amount ->
                        st.userScrolled()
                        scope.launch {
                            val maxScroll = ((lines.size - 1).coerceAtLeast(0)) * lineHeightPx
                            scroll.snapTo((scroll.value - amount).coerceIn(0f, maxScroll))
                        }
                    }
                )
            }
            .drawWithContent {
                drawContent()
                val fadeH = size.height * 0.22f
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        fadeH / size.height to Color.White,
                        1f - fadeH / size.height to Color.White,
                        1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        if (st.lyLoading) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 26.dp),
                verticalArrangement = Arrangement.Center
            ) {
                repeat(5) { i ->
                    Box(
                        Modifier
                            .padding(vertical = 10.dp)
                            .fillMaxWidth((0.62f + 0.08f * (i % 3)))
                            .height(16.dp)
                            .blur(6.dp)
                            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    ) {}
                }
            }
        } else if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BcText("No lyrics", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, color = Color.White.copy(alpha = 0.5f)))
            }
        } else {
            val startPad = with(density) { 26.dp.toPx() }
            val topPad = panelH / 2f
            // word-level sweep for current line
            val cur = lines[curIdx]
            val nextT = lines.getOrNull(curIdx + 1)?.t ?: (cur.t + 4f)
            val wp = ((st.pos - cur.t) / (nextT - cur.t).coerceAtLeast(0.2f)).coerceIn(0f, 1f)

            lines.forEachIndexed { i, line ->
                val dist = abs(i - curIdx)
                val isCur = dist == 0
                val alpha = if (st.browsing && !isCur) 0.8f else LINE_ALPHA[min(dist, LINE_ALPHA.size - 1)]
                val blurPx = LINE_BLUR[min(dist, LINE_BLUR.size - 1)]
                val meas = measurer.measure(
                    AnnotatedString(line.text),
                    TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 26.sp)
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = topPad + i * lineHeightPx - scroll.value }
                        .padding(start = 26.dp)
                ) {
                    val glowColor = s.pal.cols.getOrElse(0) { Color.White }
                    Box(
                        Modifier.drawBehind {
                            if (isCur && wp > 0f) {
                                val sweepW = meas.size.width * wp
                                drawIntoCanvas { cv ->
                                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        maskFilter = BlurMaskFilter(10f * density.density, BlurMaskFilter.Blur.NORMAL)
                                        color = glowColor.copy(alpha = 0.35f).toArgb()
                                    }
                                    cv.nativeCanvas.drawRect(
                                        RectF(0f, 0f, sweepW, meas.size.height.toFloat()), p
                                    )
                                }
                            }
                        }
                    ) {
                        if (isCur && wp > 0f && wp < 1f) {
                            // clip-sweep: bright portion up to wp, dim after
                            Box(Modifier.drawWithContent {
                                val sweepW = meas.size.width * wp
                                drawText(textLayoutResult = meas, color = Color.White.copy(alpha = 0.35f))
                                clipRect(0f, 0f, sweepW, size.height) {
                                    drawText(textLayoutResult = meas, color = Color.White)
                                }
                            }) {}
                        } else {
                            BcText(
                                line.text,
                                TextStyle(
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 26.sp,
                                    color = Color.White.copy(alpha = if (isCur) 1f else alpha)
                                ),
                                blurDp = blurPx.dp
                            )
                        }
                    }
                }
            }

            // 3-dot intro before first line
            if (st.intro) {
                Row(
                    Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(3) {
                        Box(Modifier.size(5.dp).background(Color.White.copy(alpha = 0.5f), CircleShape)) {}
                    }
                }
            }

            BcText(
                "Lyrics by lrc.red",
                TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color.White.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
            )
        }
    }
}

/* ---------- queue panel ---------- */

@Composable
private fun QueuePanel(st: NpState, songs: List<Song>, progress: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val scroll = remember { Animatable(0f) }
    val rowH = with(density) { 58.dp.toPx() }

    Box(
        modifier
            .graphicsLayer { alpha = progress }
            .background(Color.Black.copy(alpha = 0.7f * progress))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp)
        ) {
            Spacer(Modifier.height(96.dp))
            BcText("QUEUE", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, letterSpacing = 0.12.em, color = Color.White.copy(alpha = 0.8f)))
            Spacer(Modifier.height(16.dp))
            var listH by remember { mutableFloatStateOf(1f) }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { listH = it.height.toFloat() }
                    .pointerInput(songs) {
                        detectVerticalDragGestures(
                            onDragStart = { st.userScrolled() },
                            onDragEnd = { st.lastUserScroll = System.currentTimeMillis() },
                            onVerticalDrag = { _, amount ->
                                st.userScrolled()
                                scope.launch {
                                    val maxScroll = (songs.size * rowH - size.height).coerceAtLeast(0f)
                                    scroll.snapTo((scroll.value - amount).coerceIn(0f, maxScroll))
                                }
                            }
                        )
                    }
                    .drawWithContent {
                        drawContent()
                        val fadeH = size.height * 0.15f
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                fadeH / size.height to Color.White,
                                1f - fadeH / size.height to Color.White,
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                val first = (scroll.value / rowH).toInt().coerceAtLeast(0)
                val shown = (listH / rowH).toInt() + 2
                for (i in first until (first + shown).coerceAtMost(songs.size)) {
                    val song = songs[i]
                    val top = i * rowH - scroll.value
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .graphicsLayer { translationY = top }
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                st.skipTo(i, if (i > st.idx) 1 else -1)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .drawBehind {
                                    drawImage(song.art, dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)))
                                }
                        ) {}
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            BcText(
                                song.title,
                                TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, color = if (i == st.idx) Color.White else Color.White.copy(alpha = 0.8f))
                            )
                            BcText(
                                song.artist,
                                TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                            )
                        }
                        if (i == st.idx) {
                            Box(Modifier.size(6.dp).background(Color.White, CircleShape)) {}
                        }
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
        }
    }
}

/* ---------- controls ---------- */

@Composable
private fun StatusStrip(st: NpState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = if (st.loading) "Song is starting..." else "Lossless • 24-bit / 48 kHz",
            transitionSpec = {
                (slideInVertically { it } + fadeIn(tween(220))) togetherWith
                    (slideOutVertically { -it } + fadeOut(tween(180)))
            },
            label = "status"
        ) { txt ->
            BcText(txt, TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f)))
        }
    }
}

@Composable
private fun ThinSlider(progress: Float, onSeek: (Float) -> Unit, onScrub: (Boolean) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    val thumb = remember { Animatable(6f) }
    LaunchedEffect(dragging) {
        thumb.animateTo(if (dragging) 10f else 6f, spring(dampingRatio = 0.6f, stiffness = 230f))
    }
    var trackW by remember { mutableFloatStateOf(1f) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { trackW = it.width.toFloat() }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; onScrub(true) },
                    onDragEnd = { dragging = false; onScrub(false) },
                    onHorizontalDrag = { _, amount ->
                        val w = size.width.toFloat()
                        onSeek(((progress * w + amount) / w).coerceIn(0f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(3.dp))
        ) {}
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(6.dp)
                .background(Color.White, RoundedCornerShape(3.dp))
        ) {}
        Box(
            Modifier
                .offset {
                    val tPx = thumb.value.dp.toPx()
                    IntOffset((progress * (trackW - tPx)).toInt().coerceAtLeast(0), (44.dp.toPx() - tPx).toInt() / 2)
                }
                .size(thumb.value.dp)
                .background(Color.White, CircleShape)
        ) {}
    }
}

@Composable
private fun TransportRow(st: NpState) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { st.shuf = !st.shuf },
            contentAlignment = Alignment.Center
        ) {
            IconPath(Ico.SHUFFLE_D, if (st.shuf) Color.White else Color.White.copy(alpha = 0.4f), 22.dp)
        }
        SkipButton(st, -1)
        PlayButton(st)
        SkipButton(st, 1)
        Box(
            Modifier
                .size(44.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { st.rep = (st.rep + 1) % 3 },
            contentAlignment = Alignment.Center
        ) {
            IconPath(Ico.REPEAT_D, if (st.rep > 0) Color.White else Color.White.copy(alpha = 0.4f), 22.dp)
        }
    }
}

@Composable
private fun SkipButton(st: NpState, dir: Int) {
    val anim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .size(52.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                st.onNext(dir)
                scope.launch {
                    anim.snapTo(0f)
                    anim.animateTo(1f, tween(600, easing = EaseOut))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // conveyor: old glyph slides out, new slides in
        val a = anim.value
        Box(Modifier.graphicsLayer { translationX = -dir * a * 14f; alpha = 1f - a }) {
            IconPath(if (dir > 0) Ico.NEXT_A else Ico.PREV_A, Color.White, 26.dp)
            IconPath(if (dir > 0) Ico.NEXT_B else Ico.PREV_B, Color.White, 26.dp)
        }
        Box(Modifier.graphicsLayer { translationX = dir * (1f - a) * 14f; alpha = a }) {
            IconPath(if (dir > 0) Ico.NEXT_A else Ico.PREV_A, Color.White, 26.dp)
            IconPath(if (dir > 0) Ico.NEXT_B else Ico.PREV_B, Color.White, 26.dp)
        }
    }
}

@Composable
private fun PlayButton(st: NpState) {
    var pressed by remember { mutableStateOf(false) }
    val morph = remember { Animatable(if (st.playing) 1f else 0f) }
    LaunchedEffect(st.playing) {
        morph.animateTo(
            if (st.playing) 1f else 0f,
            spring(dampingRatio = 0.68f, stiffness = 170f)
        )
    }
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .size(68.dp)
            .graphicsLayer {
                val sc = if (pressed) 0.92f else 1f + 0.04f * abs(morph.value - 0.5f)
                scaleX = sc
                scaleY = sc
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                pressed = true
                st.togglePlay()
                scope.launch { delay(60); pressed = false }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.16f), CircleShape)
        ) {}
        if (st.loading) {
            Spinner(28.dp)
        } else {
            Box(Modifier.graphicsLayer { alpha = 1f - morph.value; rotationZ = morph.value * 24f }) {
                IconPath(Ico.PLAY_D, Color.White, 34.dp)
            }
            Box(Modifier.graphicsLayer { alpha = morph.value }) {
                IconPath(Ico.PAUSE_D, Color.White, 34.dp)
            }
        }
    }
}

@Composable
private fun Spinner(size: Dp) {
    val t = rememberInfiniteTransition(label = "spin")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "rot")
    Box(
        Modifier
            .size(size)
            .graphicsLayer { rotationZ = rot }
            .drawBehind {
                drawArc(
                    color = Color.White,
                    startAngle = 0f,
                    sweepAngle = 216f,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
    ) {}
}

@Composable
private fun VolumeRow(st: NpState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconPath(Ico.VOLUME_D, Color.White.copy(alpha = 0.6f), 18.dp)
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, amount ->
                        st.vol = (st.vol + amount / size.width).coerceIn(0f, 1f)
                        st.engine?.setVolume(st.vol)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(2.dp))
            ) {}
            Box(
                Modifier
                    .fillMaxWidth(st.vol)
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
            ) {}
        }
    }
}

@Composable
private fun ActionRow(st: NpState, s: Song) {
    val tile = lerp(Color.White, s.pal.cols.getOrElse(0) { Color.White }, 0.45f)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ActionButton(Ico.QUOTE_D, st.lyrOpen, tile, "Lyrics") {
            st.lyrOpen = !st.lyrOpen
            if (st.lyrOpen) st.queOpen = false
        }
        ActionButton(Ico.OUT_D, st.sheetOpen, tile, "This phone") {
            st.sheetOpen = true
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.TopEnd) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.TopEnd) {
                    ActionButton(Ico.QUEUE_D, st.queOpen, tile, "Queue") {
                        st.queOpen = !st.queOpen
                        if (st.queOpen) st.lyrOpen = false
                    }
                    if (st.auto) {
                        Box(
                            Modifier
                                .padding(2.dp)
                                .size(14.dp)
                                .background(Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            BcText("∞", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 9.sp, color = Color.Black))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButton(d: String, active: Boolean, tile: Color, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(52.dp)
                .background(if (active) tile.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            IconPath(d, if (active) Color.White else Color.White.copy(alpha = 0.6f), 22.dp)
        }
        Spacer(Modifier.height(4.dp))
        BcText(label, TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 9.sp, color = Color.White.copy(alpha = 0.45f)))
    }
}

/* ---------- options menu + output sheet ---------- */

@Composable
private fun OptionsMenu(st: NpState, onClose: () -> Unit) {
    val dark = st.let { it.songs[it.idx].pal.lum < 0.5f }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
        )
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 74.dp, end = 16.dp)
                .width(218.dp)
                .background(if (dark) Color(0xF0161616) else Color(0xF5F2F2F2), RoundedCornerShape(18.dp))
                .padding(vertical = 8.dp)
        ) {
            val ink = if (dark) Color.White else Color(0xFF161616)
            MenuItem("Share", ink, onClose)
            MenuDivider(dark)
            MenuItem("Upgrade quality", ink, onClose)
            MenuItem("Convert to video", ink, onClose)
            MenuDivider(dark)
            MenuItem("Start radio", ink, onClose)
            MenuItem("Play next", ink, onClose)
            MenuItem("Add to queue", ink, onClose)
            MenuItem("Download", ink, onClose)
            MenuItem("Remove from cache", ink, onClose)
            MenuDivider(dark)
            MenuItem("Open album", ink, onClose)
            MenuItem("Open artist", ink, onClose)
            MenuItem("Song Info", ink, onClose)
            MenuDivider(dark)
            MenuItem("Sleep timer", ink, onClose)
            MenuItem("Lyrics offset", ink, onClose)
            MenuItem("Copy log", ink, onClose)
        }
    }
}

@Composable
private fun MenuItem(text: String, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        BcText(text, TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.5f.sp, color = ink))
    }
}

@Composable
private fun MenuDivider(dark: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
    ) {}
}

@Composable
private fun OutputSheet(st: NpState, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xF0161616), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .padding(22.dp)
        ) {
            BcText("Output", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, color = Color.White))
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(Color(0xFF4ADE80), CircleShape)) {}
                Spacer(Modifier.width(10.dp))
                BcText("This phone", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, color = Color.White))
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(Color.White.copy(alpha = 0.25f), CircleShape)) {}
                Spacer(Modifier.width(10.dp))
                BcText("Cast", TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, color = Color.White.copy(alpha = 0.55f)))
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconPath(Ico.VOLUME_D, Color.White.copy(alpha = 0.6f), 18.dp)
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(2.dp))
                    ) {}
                    Box(
                        Modifier
                            .fillMaxWidth(st.vol)
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                    ) {}
                }
            }
            Spacer(Modifier.height(16.dp))
            BcText(
                "Audio Pipeline 16-bit • 48 kHz",
                TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White.copy(alpha = 0.45f))
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

/* ---------- text + icon helpers ---------- */

@Composable
private fun BcText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    blurDp: Dp = 0.dp
) {
    val m = if (blurDp.value > 0f) modifier.blur(blurDp) else modifier
    androidx.compose.foundation.text.BasicText(
        text = text,
        style = style,
        modifier = m
    )
}

@Composable
private fun IconPath(d: String, tint: Color, size: Dp) {
    Box(
        Modifier
            .size(size)
            .drawBehind {
                drawPath(Pth.ico(d, this.size.width, this.size.height), color = tint)
            }
    ) {}
}

/* ---------- helpers ---------- */

private fun fmt(t: Float): String {
    val total = t.toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
