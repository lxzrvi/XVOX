package com.xvox.music.features.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxLogoFont
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/*
 * Material You home. Every colour is a tone of the theme accent (real M3 roles: surface,
 * surface container, primary, on-surface…), the header is a flat pill with the app mark and the
 * Cinzel wordmark, the mix is five floating M3 Expressive shapes holding real covers, and the
 * ALL SONGS card lists the mix. Section rhythm follows PixelPlayer's home: 24 dp between
 * full-bleed sections, each with its own internal padding, 38 dp above the chrome.
 */

/* ───────────────────────── M3 colours, derived from the accent ───────────────────────── */

@Immutable
class MatHomeColors(
    val p: Color, val op: Color, val pc: Color, val opc: Color,
    val sc: Color, val osc: Color, val s: Color, val c: Color,
    val lo: Color, val hi: Color, val on: Color, val onv: Color, val ov: Color
)

/** HSL → Color, so tones step evenly like the M3 tonal palette. */
private fun hsl(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s.coerceIn(0f, 1f)
    val hp = ((h % 360f) + 360f) % 360f / 60f
    val x = c * (1f - abs(hp % 2f - 1f))
    val (r, g, b) = when (hp.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = l - c / 2f
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
}

/** The accent's hue drives every role; chroma stays low so surfaces read as neutral-tinted. */
private fun matHomeColors(accent: Color, background: Color, dark: Boolean): MatHomeColors {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    val h = hsv[0]
    return if (!dark) {
        MatHomeColors(
            p = accent,
            op = if (accent.luminance() > .55f) hsl(h, .5f, .08f) else Color.White,
            pc = hsl(h, .52f, .88f),
            opc = hsl(h, .55f, .12f),
            sc = hsl(h, .30f, .90f),
            osc = hsl(h, .38f, .16f),
            s = background,
            c = hsl(h, .18f, .945f),
            lo = hsl(h, .07f, 1f),
            hi = hsl(h, .16f, .912f),
            on = hsl(h, .32f, .11f),
            onv = hsl(h, .12f, .36f),
            ov = hsl(h, .08f, .60f)
        )
    } else {
        MatHomeColors(
            p = accent,
            op = hsl(h, .45f, .14f),
            pc = hsl(h, .42f, .28f),
            opc = hsl(h, .40f, .92f),
            sc = hsl(h, .28f, .28f),
            osc = hsl(h, .24f, .90f),
            s = background,
            c = hsl(h, .20f, .13f),
            lo = hsl(h, .16f, .175f),
            hi = hsl(h, .16f, .225f),
            on = hsl(h, .12f, .93f),
            onv = hsl(h, .10f, .72f),
            ov = hsl(h, .12f, .40f)
        )
    }
}

private val LocalMatHomeColors = staticCompositionLocalOf {
    MatHomeColors(
        Color(0xFF386A20), Color.White, Color(0xFFB8F397), Color(0xFF072100),
        Color(0xFFD9E7CB), Color(0xFF131F0D), Color(0xFFF8FAF0), Color(0xFFECEFE4),
        Color.White, Color(0xFFE6E9DF), Color(0xFF191D16), Color(0xFF43483E), Color(0xFFC3C8BB)
    )
}

/* ───────────────────────── icons ───────────────────────── */

private fun matIcon(name: String, d: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.Black))
        .build()

private val ICON_SEARCH = matIcon("search", "M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z")
private val ICON_DICE = matIcon("dice", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zm3 4a1.4 1.4 0 1 0 0 2.8A1.4 1.4 0 0 0 8 7zm8 0a1.4 1.4 0 1 0 0 2.8A1.4 1.4 0 0 0 16 7zm-4 4.6a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8zM8 14.2a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8zm8 0a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8z")
private val ICON_SHUFFLE = matIcon("shuffle", "M10.59 9.17 5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 17.96 7.46 20 9.5V4h-5.5zm.33 9.41-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 2.04-3.13-3.13z")
private val ICON_PLAY = matIcon("play", "M8 5v14l11-7z")
private val ICON_PAUSE = matIcon("pause", "M6 5h4v14H6zm8 0h4v14h-4z")
private val ICON_BACK = matIcon("back", "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z")
private val ICON_ARROW = matIcon("arrow", "M4 11h12.2l-4.6-4.6L13 5l7 7-7 7-1.4-1.4 4.6-4.6H4z")
private val ICON_MORE = matIcon("more", "M12 4a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm0 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4zm0 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z")

/* ───────────────────────── songs ───────────────────────── */

/** One song of the mix, with the fallback cover palette used when it has no artwork. */
@Immutable
class MixSong(
    val song: Song,
    val dark: Color,
    val mid: Color,
    val light: Color
) {
    val id: Long get() = song.id
    val title: String get() = song.title
    val artist: String get() = song.artist

    val dur: String
        get() {
            val s = (song.duration / 1000).coerceAtLeast(0)
            return "%d:%02d".format(s / 60, s % 60)
        }
}

private val MIX_TONES = listOf(
    Triple(0xFF1B3A1A, 0xFF4C8A3A, 0xFFC8F5A8),
    Triple(0xFF3B1D4A, 0xFF8A4FB3, 0xFFF0C8FF),
    Triple(0xFF0F3A4A, 0xFF2E8FA8, 0xFFB8ECF5),
    Triple(0xFF4A2C0B, 0xFFD68A2A, 0xFFFFE2A8),
    Triple(0xFF4A0F2C, 0xFFD4456F, 0xFFFFC0D4),
    Triple(0xFF25302B, 0xFF6A8A78, 0xFFD3E8DC),
    Triple(0xFF2A1A5A, 0xFF5A4FD4, 0xFFC8C0FF),
    Triple(0xFF0B2F3A, 0xFF1F7A74, 0xFFA8F0E0),
    Triple(0xFF3A1A1A, 0xFFB8523A, 0xFFFFD0C0),
    Triple(0xFF14213A, 0xFF3A5FA8, 0xFFC0D4FF),
    Triple(0xFF2F2A14, 0xFF8A8A3A, 0xFFF0F0B0),
    Triple(0xFF0F2A3A, 0xFF2A6A9A, 0xFFA8DCFF)
)

private fun mixSongOf(song: Song): MixSong {
    val tone = MIX_TONES[(song.id.hashCode() and 0x7fffffff) % MIX_TONES.size]
    return MixSong(song, Color(tone.first), Color(tone.second), Color(tone.third))
}

/** Procedural cover for songs with no artwork. */
private fun DrawScope.drawMixCover(song: MixSong, variant: Int, px: Float) {
    val u = px / 240f
    drawRect(Brush.linearGradient(0f to song.dark, .55f to song.mid, 1f to song.dark, start = Offset.Zero, end = Offset(px, px)))
    val l = song.light
    when (variant % 3) {
        0 -> {
            drawCircle(l.copy(alpha = .35f), 74 * u, Offset(178 * u, 62 * u))
            drawCircle(l.copy(alpha = .25f), 58 * u, Offset(64 * u, 184 * u))
            val arc = Path().apply { moveTo(32 * u, 132 * u); quadraticTo(120 * u, 48 * u, 208 * u, 132 * u) }
            drawPath(arc, l.copy(alpha = .55f), style = Stroke(10 * u, cap = StrokeCap.Round))
        }
        1 -> {
            drawCircle(l.copy(alpha = .32f), 92 * u, Offset(120 * u, 120 * u))
            drawCircle(l.copy(alpha = .45f), 38 * u, Offset(120 * u, 120 * u))
        }
        else -> {
            val wave = Path().apply {
                moveTo(0f, 155 * u); cubicTo(75 * u, 95 * u, 165 * u, 210 * u, 240 * u, 135 * u)
                lineTo(240 * u, 240 * u); lineTo(0f, 240 * u); close()
            }
            drawPath(wave, l.copy(alpha = .36f))
            drawCircle(l.copy(alpha = .42f), 42 * u, Offset(82 * u, 76 * u))
        }
    }
}

/* ───────────────────── M3 Expressive shapes: circle → squircle → polygons → flowers ───────────────────── */

private const val N = 200
private val TWO_PI = (2 * PI).toFloat()
private val COS = FloatArray(N) { cos(-PI.toFloat() + TWO_PI * it / N) }
private val SIN = FloatArray(N) { sin(-PI.toFloat() + TWO_PI * it / N) }

private object M3Shapes {
    /**
     * The fourteen shapes of the reference sheet: circle, squircle, cookie, diamond, hexagon,
     * pentagon, heptagon, 8-point star, 10-point star, 4-lobe clover, then 6 / 8 / 12 / 14-lobe
     * flowers.
     */
    val tables: List<FloatArray> by lazy {
        listOf(
            Path().apply { addOval(Rect(4f, 4f, 96f, 96f)) },
            rounded(regular(4, 54f, 52f), 30f),
            rounded(regular(4, 54f, 52f, .28f), 34f),
            rounded(regular(4, 54f, 50f, 0f), 18f),
            rounded(regular(6, 54f, 52f, 0f), 17f),
            rounded(regular(5, 54f, 52f, -PI.toFloat() / 2f), 17f),
            rounded(regular(7, 54f, 52f, 0f), 16f),
            polar(8, .74f, 1f, .5f),
            polar(10, .78f, 1f, .55f),
            polar(4, .58f, 1f, .5f),
            polar(6, .82f, 1f, 1f),
            polar(8, .84f, 1f, 1f),
            polar(12, .87f, 1f, 1f),
            polar(14, .88f, 1f, 1f)
        ).map(::table)
    }

    private fun polar(n: Int, rin: Float, rout: Float, p: Float, ph: Float = 0f): Path {
        val path = Path()
        for (i in 0 until 360) {
            val t = i / 360f * TWO_PI
            val f = ((cos(n * (t + PI.toFloat() / 2f) + ph) + 1f) / 2f).pow(p)
            val r = (rin + (rout - rin) * f) * 47f
            val x = 50f + r * cos(t); val y = 50f + r * sin(t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun regular(n: Int, r: Float, cy: Float, phase: Float = PI.toFloat() / 4f) = List(n) {
        val a = phase + it * TWO_PI / n
        Offset(50f + r * cos(a), cy + r * sin(a))
    }

    private fun rounded(pts: List<Offset>, rad: Float): Path {
        val path = Path(); val n = pts.size
        pts.forEachIndexed { i, p1 ->
            val p0 = pts[(i + n - 1) % n]; val p2 = pts[(i + 1) % n]
            val v1 = p0 - p1; val v2 = p2 - p1
            val l1 = hypot(v1.x, v1.y); val l2 = hypot(v2.x, v2.y)
            val r = min(rad, min(l1 / 2f, l2 / 2f))
            val a = Offset(p1.x + v1.x / l1 * r, p1.y + v1.y / l1 * r)
            val b = Offset(p1.x + v2.x / l2 * r, p1.y + v2.y / l2 * r)
            if (i == 0) path.moveTo(a.x, a.y) else path.lineTo(a.x, a.y)
            path.quadraticTo(p1.x, p1.y, b.x, b.y)
        }
        path.close()
        return path
    }

    /** Centres the shape, scales it to fill 95 % of the box and samples N radii around it. */
    private fun table(path: Path): FloatArray {
        val m = PathMeasure(); m.setPath(path, false)
        val len = m.length; val count = 1600
        val xs = FloatArray(count); val ys = FloatArray(count)
        var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
        for (i in 0 until count) {
            val o = m.getPosition(len * i / count)
            xs[i] = o.x; ys[i] = o.y
            x0 = min(x0, o.x); x1 = max(x1, o.x); y0 = min(y0, o.y); y1 = max(y1, o.y)
        }
        val s = 95f / max(x1 - x0, y1 - y0); val cx = (x0 + x1) / 2f; val cy = (y0 + y1) / 2f
        val ang = FloatArray(count); val rad = FloatArray(count)
        for (i in 0 until count) {
            val dx = (xs[i] - cx) * s; val dy = (ys[i] - cy) * s
            ang[i] = atan2(dy, dx); rad[i] = hypot(dx, dy)
        }
        return FloatArray(N) { k ->
            val a = -PI.toFloat() + TWO_PI * k / N
            var best = Float.MAX_VALUE; var r = 0f
            for (i in 0 until count) {
                var e = abs(ang[i] - a); e = min(e, TWO_PI - e)
                if (e < best) { best = e; r = rad[i] }
            }
            r
        }
    }
}

private fun fillMixPath(path: Path, from: FloatArray, to: FloatArray, e: Float, scale: Float) {
    path.rewind()
    for (k in 0 until N) {
        val r = (from[k] + (to[k] - from[k]) * e) * scale
        val x = 50f * scale + r * COS[k]; val y = 50f * scale + r * SIN[k]
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

/* ───────────────────────── state ───────────────────────── */

@Stable
class MatShapeSlot(initial: Int) {
    var from by mutableStateOf(M3Shapes.tables[initial].copyOf())
    var to by mutableStateOf(from)
    val progress = Animatable(1f)
    var index by mutableIntStateOf(0)
    var left by mutableFloatStateOf(0f)
    var top by mutableFloatStateOf(0f)
    var z by mutableFloatStateOf(30f)

    /** Spring-morphs from the shape currently on screen into table [idx] (slight overshoot). */
    suspend fun morphTo(idx: Int) {
        val e = progress.value
        val now = FloatArray(N) { from[it] + (to[it] - from[it]) * e }
        from = now; to = M3Shapes.tables[idx]
        progress.snapTo(0f)
        progress.animateTo(1f, spring(dampingRatio = .585f, stiffness = 123f))
    }
}

private val MAT_LAY = listOf(
    listOf(floatArrayOf(4f, 5f, 21f), floatArrayOf(28f, 13f, 46f), floatArrayOf(76f, 34f, 22f), floatArrayOf(8f, 62f, 30f), floatArrayOf(62f, 64f, 28f)),
    listOf(floatArrayOf(73f, 4f, 24f), floatArrayOf(10f, 15f, 44f), floatArrayOf(2f, 37f, 22f), floatArrayOf(56f, 60f, 30f), floatArrayOf(20f, 58f, 27f))
)

private fun matLayout(): List<FloatArray> {
    val fx = Random.nextBoolean(); val fy = Random.nextBoolean()
    return MAT_LAY.random().map { p ->
        floatArrayOf(if (fx) 100f - p[0] - p[2] else p[0], if (fy) 100f - p[1] - p[2] else p[1], p[2])
    }.shuffled()
}

/**
 * The mix on screen. [library] is the real song list; [mix] the five floating songs, re-rolled by
 * the dice. Playback lives in MainPlayerViewModel — this only reports taps.
 */
@Stable
class MatHomeState(private val scope: CoroutineScope) {
    var library by mutableStateOf<List<Song>>(emptyList())
        private set
    var mix by mutableStateOf<List<MixSong>>(emptyList())
        private set
    var currentId by mutableStateOf<Long?>(null)
    var playing by mutableStateOf(false)
    var shuffleOn by mutableStateOf(false)
    var spin by mutableFloatStateOf(0f)
    var toast by mutableStateOf("")
    var toastOn by mutableStateOf(false)
    private var toastJob: Job? = null
    val slots = List(5) { MatShapeSlot(it) }

    init { roll(first = true) }

    fun showToast(msg: String) {
        toastJob?.cancel(); toast = msg; toastOn = true
        toastJob = scope.launch { delay(1900); toastOn = false }
    }

    fun syncLibrary(songs: List<Song>) {
        if (songs.map { it.id } == library.map { it.id }) return
        val wasEmpty = library.isEmpty()
        library = songs
        if (wasEmpty || mix.any { s -> songs.none { it.id == s.id } }) roll(first = wasEmpty)
    }

    fun roll(first: Boolean = false) {
        val picked = library.shuffled().take(5).map { mixSongOf(it) }
        mix = picked
        val shapes = M3Shapes.tables.indices.shuffled()
        val pos = matLayout()
        slots.forEachIndexed { i, s ->
            s.left = pos[i][0]; s.top = pos[i][1]; s.z = pos[i][2]; s.index = i
            val shape = shapes[i % shapes.size]
            if (first) { s.from = M3Shapes.tables[shape].copyOf(); s.to = s.from }
            else scope.launch { s.morphTo(shape) }
        }
    }

    fun onRollClick() { spin += 360f; roll(); showToast("Rolled songs & shapes") }

    /** Shuffle belongs to the player: the mix and its shapes stay exactly where they are. */
    private var shuffleSeen = false

    fun syncShuffle(on: Boolean) {
        if (shuffleSeen && shuffleOn != on) showToast("Shuffle " + if (on) "on" else "off")
        shuffleSeen = true
        shuffleOn = on
    }

    fun mixSongs(): List<Song> = mix.map { it.song }
}

/* ───────────────────────── screen ───────────────────────── */

/** Opens a song's sheet; the second value is "Show in All Songs" where that makes sense. */
private val LocalMatSongOptions = androidx.compose.runtime.compositionLocalOf<(Song, (() -> Unit)?) -> Unit> {
    { _, _ -> }
}

@Composable
fun XvoxMaterialHome(
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    onShuffleChange: (Boolean) -> Unit,
    onPlay: (List<Song>, Song) -> Unit,
    onTogglePlay: () -> Unit,
    onActiveListState: (LazyListState) -> Unit = {},
    onSongOptions: (Song, (() -> Unit)?) -> Unit = { _, _ -> },
    /** False while another tab is up: the surface is still composed, but takes no Back. */
    active: Boolean = true,
    modifier: Modifier = Modifier
) {
    val themeColors = XvoxTheme.colors
    val dark = !themeColors.isLight
    val accent = themeColors.primaryAccent
    val background = themeColors.background
    val colors = remember(dark, accent, background) { matHomeColors(accent, background, dark) }
    val scope = rememberCoroutineScope()
    val state = remember { MatHomeState(scope) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    LaunchedEffect(songs) { state.syncLibrary(songs) }
    LaunchedEffect(currentSongId, isPlaying) {
        state.currentId = currentSongId
        state.playing = isPlaying
    }
    LaunchedEffect(isShuffleEnabled) { state.syncShuffle(isShuffleEnabled) }
    LaunchedEffect(list) { onActiveListState(list) }
    BackHandler(enabled = showAll && active) { showAll = false }
    LaunchedEffect(active) { if (!active) showAll = false }

    fun tap(song: MixSong) {
        if (state.currentId == song.id) onTogglePlay() else onPlay(state.mixSongs(), song.song)
    }

    CompositionLocalProvider(
        LocalMatHomeColors provides colors,
        LocalMatSongOptions provides onSongOptions
    ) {
        Box(modifier.fillMaxSize().background(colors.s)) {
            MatHomePage(
                state = state,
                list = list,
                onTap = ::tap,
                onShuffle = { onShuffleChange(!isShuffleEnabled) },
                onSeeAll = { focusSearch = false; showAll = true },
                onSearch = { focusSearch = true; showAll = true }
            )
            AnimatedVisibility(
                visible = showAll,
                enter = slideInVertically(tween(450, easing = CubicBezierEasing(.2f, 0f, 0f, 1f))) { it },
                exit = slideOutVertically(tween(300, easing = CubicBezierEasing(.2f, 0f, 0f, 1f))) { it }
            ) {
                MatAllSongsPage(
                    songs = state.library,
                    currentId = state.currentId,
                    playing = state.playing,
                    focusOnOpen = focusSearch,
                    onTap = { song -> onPlay(state.library, song) },
                    onBack = { showAll = false }
                )
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                AnimatedVisibility(state.toastOn, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
                    val c = LocalMatHomeColors.current
                    Text(
                        state.toast, color = c.s, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 20.dp)
                            .background(c.on, RoundedCornerShape(16.dp))
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

/** Pill header height, below the status bar. */
private val MatHeaderHeight = 44.dp

@Composable
private fun MatHomePage(
    state: MatHomeState,
    list: LazyListState,
    onTap: (MixSong) -> Unit,
    onShuffle: () -> Unit,
    onSeeAll: () -> Unit,
    onSearch: () -> Unit
) {
    val c = LocalMatHomeColors.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = LocalXvoxBottomInset.current
    Box(Modifier.fillMaxSize()) {
        // PixelPlayer rhythm: full-bleed sections, 24 dp between them, 38 dp of air above chrome.
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(
                top = statusTop + MatHeaderHeight + 22.dp,
                bottom = bottomInset + 38.dp
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item { MatMixSection(state, onTap, onShuffle) }
            item { MatAllSongsCard(state, onTap, onSeeAll) }
        }
        MatPillHeader(c = c, onSearch = onSearch)
    }
}

/** Flat pill header: Cinzel wordmark left, search and the app's launcher mark right. No glass. */
@Composable
private fun MatPillHeader(c: MatHomeColors, onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, top = 8.dp, end = 16.dp).height(MatHeaderHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.height(MatHeaderHeight).clip(CircleShape).background(c.c)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "xvox",
                color = c.on,
                fontFamily = XvoxLogoFont,
                fontSize = 17.sp,
                letterSpacing = .5.sp
            )
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(MatHeaderHeight).clip(CircleShape).background(c.c)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSearch),
            contentAlignment = Alignment.Center
        ) { Icon(ICON_SEARCH, "Search", tint = c.on, modifier = Modifier.size(21.dp)) }
        Spacer(Modifier.width(10.dp))
        // The app's own launcher mark, top right (the mark is white, so the launcher's black
        // background travels with it in both light and dark themes).
        Box(
            Modifier.size(MatHeaderHeight).clip(CircleShape).background(Color(0xFF000000)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground_vector),
                contentDescription = "XVOX",
                modifier = Modifier.size(72.dp)
            )
        }
        // The Stage floats the profile button over this corner.
        Spacer(Modifier.width(52.dp))
    }
}

/* ───────────────────────── your mix ───────────────────────── */

@Composable
private fun MatMixSection(state: MatHomeState, onTap: (MixSong) -> Unit, onShuffle: () -> Unit) {
    val c = LocalMatHomeColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Your Mix",
                    color = c.on,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-.4).sp
                )
                Spacer(Modifier.height(3.dp))
                Text("Today's Mix for you", color = c.onv, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            // Shuffle circle, then the dice pill right under it.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(70.dp)
                        .background(if (state.shuffleOn) c.p else c.on, CircleShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onShuffle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        ICON_SHUFFLE, "Shuffle",
                        tint = if (state.shuffleOn) c.op else c.s,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .width(70.dp).height(34.dp)
                        .background(c.hi, CircleShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = state::onRollClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(ICON_DICE, "Roll the mix", tint = c.on, modifier = Modifier.size(19.dp).rotate(state.spin))
                }
            }
        }
        // Collage: 400 dp tall, 14 dp of air inside, exactly like the reference home.
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(top = 6.dp).height(400.dp).padding(horizontal = 14.dp)
        ) {
            val side = androidx.compose.ui.unit.min(maxWidth, maxHeight)
            val originX = (maxWidth - side) / 2
            if (state.mix.isEmpty()) {
                Text(
                    "No songs yet — add some music and the mix appears here.",
                    color = c.onv, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 30.dp)
                )
            }
            state.slots.forEachIndexed { i, slot ->
                val song = state.mix.getOrNull(slot.index)
                if (song != null) {
                    key(i) {
                        MatFloatingShape(
                            index = i, slot = slot, song = song,
                            side = side, originX = originX, state = state, onTap = onTap
                        )
                    }
                }
            }
        }
    }
}

/* ───────────────────────── floating morphing shape ───────────────────────── */

private class MatFloatParams(val dur: Int, val dy: Float, val rot: Float, val offset: Int)

/** A cover in an M3 Expressive shape. No rim, no badges: a tap simply plays the song. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MatFloatingShape(
    index: Int,
    slot: MatShapeSlot,
    song: MixSong,
    side: Dp,
    originX: Dp,
    state: MatHomeState,
    onTap: (MixSong) -> Unit
) {
    val move = spring<Float>(dampingRatio = .72f, stiffness = Spring.StiffnessLow)
    val left by animateFloatAsState(slot.left, move, label = "left")
    val top by animateFloatAsState(slot.top, move, label = "top")
    val z by animateFloatAsState(slot.z, move, label = "z")

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 70L); enter.animateTo(1f, tween(500)) }

    val fl = remember {
        MatFloatParams(4000 + Random.nextInt(3000), -(5f + Random.nextFloat() * 5f), Random.nextFloat() * 3f - 1.5f, Random.nextInt(6000))
    }
    val inf = rememberInfiniteTransition(label = "float")
    val f by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(fl.dur / 2, easing = CubicBezierEasing(.42f, 0f, .58f, 1f)), RepeatMode.Reverse, StartOffset(fl.offset, StartOffsetType.FastForward)),
        label = "floatF"
    )

    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) .95f else 1f, label = "pressScale")
    val outline = remember { Path() }
    val options = LocalMatSongOptions.current
    val density = LocalDensity.current.density

    Box(
        Modifier
            .offset(originX + side * left / 100f, side * top / 100f)
            .size(side * z / 100f)
            .graphicsLayer {
                val e = enter.value
                scaleX = (.6f + .4f * e) * pressScale; scaleY = scaleX; alpha = e
            }
            .combinedClickable(
                interactionSource = src, indication = null,
                onLongClick = { options(song.song, null) },
                onClick = { onTap(song) }
            )
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = fl.dy * f * density; rotationZ = fl.rot * f }) {
            // The shape morphs every frame, so the cover is clipped by a GenericShape built from
            // the same radius table: draw-phase only, no recomposition while the spring runs.
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val e = slot.progress.value
                    val from = slot.from
                    val to = slot.to
                    shape = GenericShape { sz, _ ->
                        outline.also { fillMixPath(it, from, to, e, sz.minDimension / 100f) }
                    }
                    clip = true
                }
            ) {
                if (song.song.artworkUri != null) {
                    XvoxSongArtwork(artwork = song.song.artworkUri, requestSize = 320, modifier = Modifier.fillMaxSize())
                } else {
                    Canvas(Modifier.fillMaxSize()) { drawMixCover(song, index + (song.id % 3).toInt(), size.minDimension) }
                }
            }
        }
    }
}

/* ───────────────────────── all songs ───────────────────────── */

/** Dark ALL SONGS card: title, source line and the three most recent covers piled up. */
@Composable
private fun MatAllSongsCard(state: MatHomeState, onTap: (MixSong) -> Unit, onSeeAll: () -> Unit) {
    val c = LocalMatHomeColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.on)
                .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("ALL SONGS", color = c.s, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = .4.sp)
                Spacer(Modifier.height(2.dp))
                Text("Based on your files", color = c.s.copy(alpha = .6f), fontSize = 13.sp)
            }
            state.mix.take(3).forEachIndexed { i, song ->
                Box(
                    Modifier
                        .offset(x = (-14 * i).dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c.hi),
                    contentAlignment = Alignment.Center
                ) {
                    if (song.song.artworkUri != null) {
                        XvoxSongArtwork(artwork = song.song.artworkUri, requestSize = 160, modifier = Modifier.fillMaxSize())
                    } else {
                        Canvas(Modifier.fillMaxSize()) { drawMixCover(song, i, size.minDimension) }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth()) {
            state.mix.take(5).forEach { song ->
                MatSongCard(
                    song = song,
                    current = state.currentId == song.id,
                    playing = state.playing,
                    onPlay = { onTap(song) },
                    onShowAll = onSeeAll
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(
                Modifier.fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSeeAll)
                    .padding(horizontal = 4.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Check all songs", color = c.on, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Icon(ICON_ARROW, "All songs", tint = c.on, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** One library row: cover, title, artist, and the three-dot button. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MatSongCard(
    song: MixSong,
    current: Boolean,
    playing: Boolean,
    onPlay: () -> Unit,
    onShowAll: (() -> Unit)? = null
) {
    val c = LocalMatHomeColors.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .98f else 1f, label = "rowScale")
    val options = LocalMatSongOptions.current
    Row(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(22.dp)).background(c.lo)
            .combinedClickable(
                interactionSource = src, indication = null,
                onLongClick = { options(song.song, onShowAll) },
                onClick = onPlay
            )
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))) {
            if (song.song.artworkUri != null) {
                XvoxSongArtwork(artwork = song.song.artworkUri, requestSize = 160, modifier = Modifier.fillMaxSize())
            } else {
                Canvas(Modifier.fillMaxSize()) { drawMixCover(song, song.title.length + song.artist.length, size.minDimension) }
            }
            if (current) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)), contentAlignment = Alignment.Center) {
                    if (playing) Icon(ICON_PAUSE, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    else Icon(ICON_PLAY, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                song.title, color = if (current) c.osc else c.on, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                song.artist, color = c.onv, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier.size(38.dp).background(c.hi, CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    options(song.song, onShowAll)
                },
            contentAlignment = Alignment.Center
        ) { Icon(ICON_MORE, "Options", tint = c.on, modifier = Modifier.size(20.dp)) }
    }
}

/* ───────────────────────── all songs page ───────────────────────── */

/** Full-screen library page: slides up over Home and covers everything down to the nav bar. */
@Composable
private fun MatAllSongsPage(
    songs: List<Song>,
    currentId: Long?,
    playing: Boolean,
    focusOnOpen: Boolean,
    onTap: (Song) -> Unit,
    onBack: () -> Unit
) {
    val c = LocalMatHomeColors.current
    val bottomInset = LocalXvoxBottomInset.current
    var q by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusOnOpen) { if (focusOnOpen) { delay(480); focus.requestFocus() } }
    val list = remember(q, songs) {
        val s = q.trim().lowercase()
        songs.filter { s.isEmpty() || it.title.lowercase().contains(s) || it.artist.lowercase().contains(s) }.map { mixSongOf(it) }
    }
    Column(Modifier.fillMaxSize().background(c.s).pointerInput(Unit) { detectTapGestures { } }) {
        Column(
            Modifier.fillMaxWidth().background(c.s).windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MatCircleButton(ICON_BACK, "Back", c.c, c.on, size = 42.dp, onClick = onBack)
                Text(
                    "All Songs", color = c.on, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f).padding(start = 10.dp)
                )
                MatCountChip(
                    "${list.size} " + if (list.size == 1) "track" else "tracks",
                    // Clears the profile button the Stage floats over the top-right corner.
                    Modifier.padding(end = 46.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).height(46.dp)
                    .background(c.hi, RoundedCornerShape(50)).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(ICON_SEARCH, null, tint = c.onv, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    textStyle = TextStyle(color = c.on, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(c.p),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (q.isEmpty()) {
                                Text(
                                    "Filter songs or artists...", color = c.onv,
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                            inner()
                        }
                    }
                )
            }
        }
        if (list.isEmpty()) {
            Text(
                "No matching tracks", color = c.on, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(30.dp)
            )
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomInset + 38.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(list, key = { it.id }) { song ->
                MatSongCard(
                    song = song,
                    current = currentId == song.id,
                    playing = playing,
                    onPlay = { onTap(song.song) }
                )
            }
        }
    }
}

@Composable
private fun MatCountChip(text: String, modifier: Modifier = Modifier) {
    val c = LocalMatHomeColors.current
    Text(
        text, color = c.osc, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.background(c.sc, RoundedCornerShape(50)).padding(horizontal = 11.dp, vertical = 5.dp)
    )
}

@Composable
private fun MatCircleButton(
    icon: ImageVector,
    label: String,
    background: Color,
    tint: Color,
    size: Dp = 42.dp,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "circleScale")
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape).background(background)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(size * .5f)) }
}
