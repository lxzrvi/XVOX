package com.xvox.music.features.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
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
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.navigation.LocalXvoxBottomInset
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.prismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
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
 * Material You home: five floating M3 Expressive shapes, each filled with its own song's cover.
 * Rolled from the user's real library; the dice reshuffles songs, shapes and the layout together.
 * Tapping a shape plays it, the selected shape turns into the playing one, and All Songs opens the
 * library with a filter field.
 */

/* ───────────────────────── colours (M3 tokens, light + dark) ───────────────────────── */

@Immutable
class MatHomeColors(
    val p: Color, val op: Color, val pc: Color, val opc: Color,
    val sc: Color, val osc: Color, val s: Color, val c: Color,
    val lo: Color, val hi: Color, val on: Color, val onv: Color, val ov: Color
)

private val MatLightColors = MatHomeColors(
    Color(0xFF386A20), Color.White, Color(0xFFB8F397), Color(0xFF072100),
    Color(0xFFD9E7CB), Color(0xFF131F0D), Color(0xFFF8FAF0), Color(0xFFECEFE4),
    Color.White, Color(0xFFE6E9DF), Color(0xFF191D16), Color(0xFF43483E), Color(0xFFC3C8BB)
)

private val MatDarkColors = MatHomeColors(
    Color(0xFF9DD67D), Color(0xFF113800), Color(0xFF225108), Color(0xFFB8F397),
    Color(0xFF3E4A35), Color(0xFFD9E7CB), Color(0xFF11140E), Color(0xFF1D211A),
    Color(0xFF0C0F09), Color(0xFF272B24), Color(0xFFE1E4D9), Color(0xFFC3C8BB), Color(0xFF43483E)
)

private val LocalMatHomeColors = staticCompositionLocalOf { MatLightColors }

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
private val ICON_CHEVRON = matIcon("chevron", "M10 6 8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z")

/* ───────────────────────── songs ───────────────────────── */

/** One song of the mix, with the cover palette its artwork is drawn from. */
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

/** Twelve cover palettes, picked per song from its id so a cover never changes colour. */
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

/** Procedural cover, the same 240-unit canvas the reference draws, scaled to [px]. */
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

/* ───────────────────────── M3 Expressive shapes (morphable) ───────────────────────── */

private const val N = 200
private val TWO_PI = (2 * PI).toFloat()
private val COS = FloatArray(N) { cos(-PI.toFloat() + TWO_PI * it / N) }
private val SIN = FloatArray(N) { sin(-PI.toFloat() + TWO_PI * it / N) }

private object M3Shapes {
    /** 0 wavy cookie, 1 clover, 2 arch, 3 heart, 4 soft triangle, each as a radius table. */
    val tables: List<FloatArray> by lazy {
        listOf(
            polar(9, .9f, 1f, 1f),
            polar(4, .7f, 1f, .8f, PI.toFloat()),
            Path().apply {
                moveTo(12f, 80f); quadraticTo(12f, 92f, 24f, 92f); lineTo(76f, 92f)
                quadraticTo(88f, 92f, 88f, 80f); lineTo(88f, 50f)
                arcTo(Rect(12f, 12f, 88f, 88f), 0f, -180f, false); close()
            },
            Path().apply {
                moveTo(50f, 90f); cubicTo(12f, 62f, 4f, 42f, 10f, 28f); cubicTo(16f, 12f, 38f, 10f, 50f, 28f)
                cubicTo(62f, 10f, 84f, 12f, 90f, 28f); cubicTo(96f, 42f, 88f, 62f, 50f, 90f); close()
            },
            rounded(regular(3, 50f, 58f), 30f)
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

    private fun regular(n: Int, r: Float, cy: Float) = List(n) {
        val a = -PI.toFloat() / 2f + it * TWO_PI / n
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
    listOf(floatArrayOf(0f, 2f, 42f), floatArrayOf(58f, 0f, 42f), floatArrayOf(36f, 34f, 34f), floatArrayOf(0f, 60f, 40f), floatArrayOf(62f, 58f, 38f)),
    listOf(floatArrayOf(30f, 0f, 40f), floatArrayOf(0f, 26f, 38f), floatArrayOf(62f, 26f, 38f), floatArrayOf(0f, 68f, 32f), floatArrayOf(38f, 58f, 42f))
)

private fun matLayout(): List<FloatArray> {
    val fx = Random.nextBoolean(); val fy = Random.nextBoolean()
    return MAT_LAY.random().map { p ->
        floatArrayOf(if (fx) 100f - p[0] - p[2] else p[0], if (fy) 100f - p[1] - p[2] else p[1], p[2])
    }.shuffled()
}

/**
 * The mix on screen. [library] is the real song list; [mix] the five floating songs, re-rolled by
 * the dice. Playback itself lives in MainPlayerViewModel — this only reports taps.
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

    /** Keeps the mix in step with the library: rolls again only when the songs really changed. */
    fun syncLibrary(songs: List<Song>) {
        if (songs.map { it.id } == library.map { it.id }) return
        val wasEmpty = library.isEmpty()
        library = songs
        if (wasEmpty || mix.any { s -> songs.none { it.id == s.id } }) roll(first = wasEmpty)
    }

    fun roll(first: Boolean = false) {
        val picked = library.shuffled().take(5).map { mixSongOf(it) }
        mix = picked
        val shapes = (0 until 5).shuffled(); val pos = matLayout()
        slots.forEachIndexed { i, s ->
            s.left = pos[i][0]; s.top = pos[i][1]; s.z = pos[i][2]; s.index = i
            if (first) { s.from = M3Shapes.tables[shapes[i]].copyOf(); s.to = s.from }
            else scope.launch { s.morphTo(shapes[i]) }
        }
    }

    fun onRollClick() { spin += 360f; roll(); showToast("Rolled songs & shapes") }

    /** Shuffle belongs to the player: the mix and its shapes stay exactly where they are. */
    fun syncShuffle(on: Boolean) {
        if (shuffleOn != on) showToast("Shuffle " + if (on) "on" else "off")
        shuffleOn = on
    }

    fun mixSongs(): List<Song> = mix.map { it.song }
}

/* ───────────────────────── screen ───────────────────────── */

/**
 * Material You home. [onPlay] gets the whole mix as the queue plus the tapped song; a tap on the
 * song that is already playing is a play/pause toggle.
 */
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
    /** False while another tab is up: the surface is still composed, but takes no Back. */
    active: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = if (XvoxTheme.colors.isLight) MatLightColors else MatDarkColors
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
    // Leaving the Home tab closes the library page, so returning shows the mix again.
    LaunchedEffect(active) { if (!active) showAll = false }

    fun tap(song: MixSong) {
        if (state.currentId == song.id) onTogglePlay() else onPlay(state.mixSongs(), song.song)
    }

    CompositionLocalProvider(LocalMatHomeColors provides colors) {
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
                    Text(
                        state.toast, color = colors.s, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 20.dp)
                            .background(colors.on, RoundedCornerShape(16.dp))
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

/** Height of the glass header bar, below the status bar. */
private val MatHeaderHeight = 54.dp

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
    // The list is its own recorded layer, so the header refracts the real covers sliding beneath
    // it instead of painting a flat translucent strip.
    val glass = rememberPrismalGlassLayer()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().prismalGlassLayer(glass),
            state = list,
            contentPadding = PaddingValues(top = statusTop + MatHeaderHeight)
        ) {
            item { MatMixSection(state, onTap, onShuffle) }
            item { MatAllSongsSheet(state, onTap, onSeeAll) }
        }
        MatGlassHeader(c = c, glass = glass, onSearch = onSearch)
    }
}

/** Slim Prismal header: live blur of the page behind it, never a flat colour. */
@Composable
private fun MatGlassHeader(c: MatHomeColors, glass: PrismalBackdrop, onSearch: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().matGlass(glass, c.s.copy(alpha = .55f)))
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                // The end inset keeps the button clear of the profile button over the corner.
                .padding(start = 16.dp, end = 62.dp).height(MatHeaderHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("xvox", color = c.on, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            MatCircleIconButton(ICON_SEARCH, onSearch, size = 38.dp)
        }
    }
}

/** Prismal glass over whatever the recorded layer holds, tinted like the reference header. */
@Composable
private fun Modifier.matGlass(backdrop: PrismalBackdrop, tint: Color): Modifier {
    val density = LocalDensity.current
    return this.background(tint).drawPrismalGlass(
        backdrop = backdrop,
        shape = { PrismalRoundedRectangle(1.dp) },
        effects = prismalGlassEffects(density)
    )
}

@Composable
private fun MatMixSection(state: MatHomeState, onTap: (MixSong) -> Unit, onShuffle: () -> Unit) {
    val c = LocalMatHomeColors.current
    val spin by animateFloatAsState(state.spin, tween(600, easing = CubicBezierEasing(.2f, 0f, 0f, 1f)), label = "spin")
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your Mix", color = c.on, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            MatToggle(ICON_DICE, selected = false, rotation = spin, onClick = state::onRollClick)
            Spacer(Modifier.width(10.dp))
            MatToggle(ICON_SHUFFLE, selected = state.shuffleOn, onClick = onShuffle)
        }
        Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = 460.dp).fillMaxWidth().aspectRatio(1f)) {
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
                                index = i, slot = slot, song = song, w = maxWidth, state = state,
                                onTap = onTap
                            )
                        }
                    }
                }
            }
        }
    }
}

/** M3 toggle button: circle when off, rounded square when on, corners spring while pressed. */
@Composable
private fun MatToggle(icon: ImageVector, selected: Boolean, rotation: Float = 0f, onClick: () -> Unit) {
    val c = LocalMatHomeColors.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val radius by animateDpAsState(
        when { selected && pressed -> 24.dp; selected -> 16.dp; pressed -> 14.dp; else -> 24.dp },
        spring(dampingRatio = .5f, stiffness = Spring.StiffnessMedium), label = "m3Radius"
    )
    val bg by animateColorAsState(if (selected) c.p else c.sc, tween(250), label = "m3Bg")
    val fg by animateColorAsState(if (selected) c.op else c.osc, tween(250), label = "m3Fg")
    val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "m3Scale")
    Box(
        Modifier.size(48.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp))).background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, modifier = Modifier.size(22.dp).rotate(rotation), tint = fg) }
}

@Composable
private fun MatCircleIconButton(icon: ImageVector, onClick: () -> Unit, size: Dp = 42.dp) {
    val c = LocalMatHomeColors.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val radius by animateDpAsState(if (pressed) 14.dp else 21.dp, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMedium), label = "ibRadius")
    val scale by animateFloatAsState(if (pressed) .92f else 1f, label = "ibScale")
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp))).background(c.hi)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = c.on, modifier = Modifier.size(22.dp)) }
}

/* ───────────────────────── floating morphing shape ───────────────────────── */

private class MatFloatParams(val dur: Int, val dy: Float, val rot: Float, val offset: Int)

@Composable
private fun MatFloatingShape(
    index: Int,
    slot: MatShapeSlot,
    song: MixSong,
    w: Dp,
    state: MatHomeState,
    onTap: (MixSong) -> Unit
) {
    val c = LocalMatHomeColors.current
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
    val pressScale by animateFloatAsState(if (pressed) .94f else 1f, label = "pressScale")
    val density = LocalDensity.current.density

    val selected = state.currentId == song.id
    val path = remember { Path() }

    Box(
        Modifier
            .offset(w * left / 100f, w * top / 100f)
            .size(w * z / 100f)
            .graphicsLayer {
                val e = enter.value
                scaleX = (.6f + .4f * e) * pressScale; scaleY = scaleX; alpha = e
            }
            .clickable(interactionSource = src, indication = null) { onTap(song) }
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = fl.dy * f * density; rotationZ = fl.rot * f }) {
            // The shape morphs every frame, so the cover is clipped by a GenericShape built from
            // the same radius table: draw-phase only, no recomposition while the spring runs.
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    // Read the animation here, inside the observed layer block, so every spring
                    // frame re-creates the clipping shape instead of freezing at the first one.
                    val e = slot.progress.value
                    val from = slot.from
                    val to = slot.to
                    shape = GenericShape { sz, _ -> fillMixPath(this, from, to, e, sz.minDimension / 100f) }
                    clip = true
                }
            ) {
                if (song.song.artworkUri != null) {
                    XvoxSongArtwork(artwork = song.song.artworkUri, requestSize = 320, modifier = Modifier.fillMaxSize())
                } else {
                    Canvas(Modifier.fillMaxSize()) { drawMixCover(song, index + (song.id % 3).toInt(), size.minDimension) }
                }
                if (selected) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .28f)))
            }
            // Rim on top of the cover.
            Canvas(Modifier.fillMaxSize()) {
                fillMixPath(path, slot.from, slot.to, slot.progress.value, size.minDimension / 100f)
                drawPath(path, if (selected) c.p else c.ov, style = Stroke(1.5.dp.toPx()))
            }
            if (selected) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val pl = state.playing
                    Box(
                        Modifier.size(36.dp).background(if (pl) c.p else c.lo, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (pl) MatEq(c.op, 14.dp)
                        else Icon(ICON_PLAY, null, tint = c.on, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MatEq(color: Color, height: Dp) {
    val t = rememberInfiniteTransition(label = "eq")
    Row(Modifier.height(height), horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.Bottom) {
        listOf(800, 650, 950).forEach { d ->
            val h by t.animateFloat(.25f, 1f, infiniteRepeatable(tween(d / 2, easing = EaseInOut), RepeatMode.Reverse), label = "bar")
            Box(Modifier.width(3.dp).fillMaxHeight(h).background(color, RoundedCornerShape(50)))
        }
    }
}

/* ───────────────────────── All Songs sheet + See all ───────────────────────── */

@Composable
private fun MatAllSongsSheet(state: MatHomeState, onTap: (MixSong) -> Unit, onSeeAll: () -> Unit) {
    val c = LocalMatHomeColors.current
    val bottomInset = LocalXvoxBottomInset.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)).background(c.c)
            .padding(start = 18.dp, end = 18.dp, top = 24.dp)
            .padding(bottom = bottomInset + 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("All Songs", color = c.on, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            MatCountChip("${state.library.size} tracks")
        }
        Spacer(Modifier.height(16.dp))
        val cur = state.currentId
        state.mix.take(5).forEach { song ->
            MatSongRow(song, cur == song.id, state.playing) { onTap(song) }
            Spacer(Modifier.height(10.dp))
        }
        MatSeeAllButton(onSeeAll)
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
private fun MatSeeAllButton(onClick: () -> Unit) {
    val c = LocalMatHomeColors.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val radius by animateDpAsState(if (pressed) 16.dp else 25.dp, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMedium), label = "seeAllRadius")
    val scale by animateFloatAsState(if (pressed) .98f else 1f, label = "seeAllScale")
    Row(
        Modifier.fillMaxWidth().height(50.dp).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(radius.coerceAtLeast(0.dp))).background(c.sc)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        Text("See all", color = c.osc, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Icon(ICON_CHEVRON, null, tint = c.osc, modifier = Modifier.padding(start = 6.dp).size(20.dp))
    }
}

@Composable
private fun MatSongRow(song: MixSong, current: Boolean, playing: Boolean, onPlay: () -> Unit) {
    val c = LocalMatHomeColors.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, label = "rowScale")
    val bg by animateColorAsState(if (current) c.sc else c.lo, tween(250), label = "rowBg")
    val fg = if (current) c.osc else c.on
    Row(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(22.dp)).background(bg)
            .clickable(interactionSource = src, indication = null, onClick = onPlay)
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))) {
            if (song.song.artworkUri != null) {
                XvoxSongArtwork(artwork = song.song.artworkUri, requestSize = 160, modifier = Modifier.fillMaxSize())
            } else {
                Canvas(Modifier.fillMaxSize()) { drawMixCover(song, song.title.length + song.artist.length, size.minDimension) }
            }
            if (current) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)), contentAlignment = Alignment.Center) {
                    if (playing) MatEq(Color.White, 16.dp) else Icon(ICON_PAUSE, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(song.title, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                song.artist, color = fg.copy(alpha = .8f), fontSize = 12.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
            )
        }
        Text(song.dur, color = fg.copy(alpha = .8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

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
                MatCircleIconButton(ICON_BACK, onBack)
                Text("All Songs", color = c.on, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f).padding(start = 10.dp))
                MatCountChip(
                    "${list.size} " + if (list.size == 1) "track" else "tracks",
                    // Clears the profile button the Stage floats over the top-right corner.
                    Modifier.padding(end = 46.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).height(46.dp).background(c.hi, RoundedCornerShape(50)).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(ICON_SEARCH, null, tint = c.on.copy(alpha = .7f), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    textStyle = TextStyle(color = c.on, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    cursorBrush = SolidColor(c.p),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (q.isEmpty()) {
                                Text("Filter songs or artists...", color = c.onv.copy(alpha = .7f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = bottomInset + 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(list, key = { it.id }) { song ->
                MatSongRow(song, currentId == song.id, playing) { onTap(song.song) }
            }
        }
    }
}
