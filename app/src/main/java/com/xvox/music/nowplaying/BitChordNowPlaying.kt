

@file:OptIn(ExperimentalLayoutApi::class)

package com.xvox.music.nowplaying

import androidx.compose.ui.graphics.drawscope.clipPath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.snapshotFlow
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.xvox.music.prototype.LocalBodyFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val G = 26.dp
private val EaseHtml = CubicBezierEasing(.41f, 0f, .12f, .99f)
private val INTRO = listOf(
    "Warming up", "Words are on the way", "Lining up the lyrics", "Lyrics are coming together",
    "Setting the mood", "The song is starting", "Cue the vocals"
)
private val LINE_ALPHA = floatArrayOf(1f, .5f, .45f, .4f, .36f, .32f, .3f)
private val LINE_BLUR = floatArrayOf(0f, .5f, 1f, 1.6f, 2.2f, 2.8f, 3.4f)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun ss(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * (3f - 2f * x) }
private fun fmt(s: Int): String { val v = max(0, s); return "${v / 60}:${(v % 60).toString().padStart(2, '0')}" }

class Line(val t: Float, val text: String)

class Pal(val cols: List<Color>, val base: Color, val lum: Float)

private val PlaceholderPal = Pal(List(5) { Color(0xFF242424) }, Color(0xFF0E0E0E), .15f)

class Song(
    val title: String,
    val artist: String,
    val album: String,
    val explicit: Boolean,
    val duration: Int,
    lyrics: List<Line>,
    art: ImageBitmap,
    lazy: Boolean = false
) {
    /** real songs start with a placeholder cover/no lyrics and are filled in by the hydrator */
    var lyrics by mutableStateOf(lyrics)
    var art by mutableStateOf(art)
    var pal by mutableStateOf(if (lazy) PlaceholderPal else extractPalette(art))
    var lyricsLoaded by mutableStateOf(!lazy)
    var artLoaded by mutableStateOf(!lazy)
}

fun extractPalette(art: ImageBitmap): Pal {
    val sb = Bitmap.createScaledBitmap(art.asAndroidBitmap(), 16, 16, true)
    val px = IntArray(256)
    sb.getPixels(px, 0, 16, 0, 0, 16, 16)
    val pts = px.map { floatArrayOf(((it shr 16) and 255).toFloat(), ((it shr 8) and 255).toFloat(), (it and 255).toFloat()) }
    var lumSum = 0f
    pts.forEach { lumSum += (.299f * it[0] + .587f * it[1] + .114f * it[2]) / 255f }
    fun d(a: FloatArray, b: FloatArray) = sqrt((a[0] - b[0]).pow(2) + (a[1] - b[1]).pow(2) + (a[2] - b[2]).pow(2))
    var cs = mutableListOf(pts[0].copyOf())
    while (cs.size < 5) {
        var best = pts[0]; var bd = -1f
        for (q in pts) { val m = cs.minOf { d(it, q) }; if (m > bd) { bd = m; best = q } }
        cs.add(best.copyOf())
    }
    var cnt = IntArray(5)
    repeat(6) {
        val sum = Array(5) { FloatArray(4) }
        for (q in pts) {
            var bi = 0; var bm = Float.MAX_VALUE
            cs.forEachIndexed { i, c -> val m = d(c, q); if (m < bm) { bm = m; bi = i } }
            val t = sum[bi]; t[0] += q[0]; t[1] += q[1]; t[2] += q[2]; t[3] += 1f
        }
        cs = cs.mapIndexed { i, c ->
            if (sum[i][3] > 0f) floatArrayOf(sum[i][0] / sum[i][3], sum[i][1] / sum[i][3], sum[i][2] / sum[i][3]) else c
        }.toMutableList()
        cnt = IntArray(5) { sum[it][3].toInt() }
    }
    fun tune(c: FloatArray): Color {
        val g = (c[0] + c[1] + c[2]) / 3f
        val r = FloatArray(3) { (g + (c[it] - g) * 1.25f).coerceIn(0f, 255f) }
        val m = max(1f, max(r[0], max(r[1], r[2])))
        val k = if (m < 90f) 90f / m else if (m > 230f) 230f / m else 1f
        return Color((r[0] * k / 255f).coerceIn(0f, 1f), (r[1] * k / 255f).coerceIn(0f, 1f), (r[2] * k / 255f).coerceIn(0f, 1f))
    }
    val ranked = cs.indices.map { i ->
        val c = cs[i]; val mx = max(c[0], max(c[1], c[2])); val mn = min(c[0], min(c[1], c[2]))
        i to cnt[i] * (.35f + (mx - mn) / (if (mx == 0f) 1f else mx))
    }.sortedByDescending { it.second }
    val cols = ranked.map { tune(cs[it.first]) }
    val b = cols[0]
    return Pal(cols, Color(b.red * .42f, b.green * .42f, b.blue * .42f), lumSum / 256f)
}

@Stable
class NpState(val songs: List<Song>, private val scope: CoroutineScope, val engine: NpEngine? = null) {
    var idx by mutableIntStateOf((engine?.currentIndex() ?: 0).let { if (it in songs.indices) it else 0 })
    /** loads cover + lyrics for a song index on demand (real library) */
    var hydrate: (suspend (Int) -> Unit)? = null
    var playing by mutableStateOf(true)
    var pos by mutableFloatStateOf(0f)
    var loading by mutableStateOf(true)
    var lyLoading by mutableStateOf(true)
    var intro by mutableStateOf(INTRO[5])
    var token by mutableIntStateOf(0)
    var scrubbing by mutableStateOf(false)

    var lyrOpen by mutableStateOf(false)
    var queOpen by mutableStateOf(false)
    var away by mutableStateOf(false)
    var browsing by mutableStateOf(false)
    var browseStamp by mutableIntStateOf(0)
    private var scrollAcc = 0f

    var vol by mutableFloatStateOf(.7f)
    var shuf by mutableStateOf(false)
    var rep by mutableStateOf(false)
    var auto by mutableStateOf(true)
    var menuOpen by mutableStateOf(false)
    var sheetOpen by mutableStateOf(false)
    var moreBounds by mutableStateOf(Rect.Zero)
    var nextPulse by mutableIntStateOf(0)
    var prevPulse by mutableIntStateOf(0)

    var trTarget by mutableStateOf<Int?>(null)
    var trDir by mutableIntStateOf(1)
    var animP by mutableFloatStateOf(0f)
    var rubber by mutableFloatStateOf(0f)
    var settling by mutableStateOf(false)
    private var job: Job? = null

    val cur: Song get() = songs[idx]
    val panelOpen: Boolean get() = lyrOpen || queOpen
    val prevEnabled: Boolean get() = idx > 0 || pos > 3f

    fun progress(): Float = if (trTarget == null) 0f else animP

    fun activeIdx(): Int {
        var a = -1
        val l = cur.lyrics
        for (i in l.indices) if (l[i].t <= pos) a = i
        return a
    }

    fun lineP(k: Int): Float {
        val l = cur.lyrics
        val o = l[k].t
        val nx = if (k + 1 < l.size) l[k + 1].t else cur.duration.toFloat()
        val len = min(nx - o, 7f)
        return ((pos - o) / (len * .9f)).coerceIn(0f, 1f)
    }

    fun seek(t: Float) { val v = t.coerceIn(0f, cur.duration - .1f); if (engine != null) engine.seekTo((v * 1000f).toLong()) else pos = v }
    fun togglePlay() { if (engine != null) engine.toggle() else playing = !playing }
    fun updateVol(v: Float) { vol = v; engine?.setVolume(v) }

    fun onNext() { nextPulse++; skipTo((idx + 1) % songs.size, 1) }
    fun onPrev() {
        if (pos > 3f) { prevPulse++; pos = 0f; engine?.seekTo(0L) }
        else if (idx > 0) { prevPulse++; skipTo(idx - 1, -1) }
    }

    fun toggleLyrics() { lyrOpen = !lyrOpen; if (lyrOpen) queOpen = false; away = false; browsing = false }
    fun toggleQueue() { queOpen = !queOpen; if (queOpen) lyrOpen = false; away = false }

    fun userScrolled(dy: Float) {
        browsing = true; browseStamp++
        val d = -dy
        if (d == 0f) return
        if (scrollAcc != 0f && (scrollAcc > 0f) != (d > 0f)) scrollAcc = 0f
        scrollAcc += d
        if (abs(scrollAcc) > 8f) { away = scrollAcc > 0f; scrollAcc = 0f }
    }

    fun skipTo(k: Int, dir: Int) {
        job?.cancel()
        if (trTarget != null) endTr(true)
        trTarget = k; trDir = dir; animP = 0f; settling = true
        job = scope.launch {
            animate(0f, 1f, 0f, spring(dampingRatio = .95f, stiffness = 230f)) { v, _ -> animP = v }
            endTr(true)
        }
    }

    fun dragTo(dx: Float, w: Float) {
        val d = if (dx < 0f) 1 else -1
        if (d < 0 && idx == 0) { rubber = dx * .18f; return }
        rubber = 0f
        if (trTarget == null || trDir != d) {
            if (trTarget != null) endTr(false)
            trTarget = (idx + d + songs.size) % songs.size; trDir = d
        }
        animP = (abs(dx) / w).coerceIn(0f, 1f)
    }

    fun release(dx: Float, vx: Float, w: Float) {
        if (trTarget == null) {
            scope.launch { animate(rubber, 0f, 0f, spring(dampingRatio = .55f, stiffness = 300f)) { v, _ -> rubber = v } }
            return
        }
        val d = trDir
        val p = abs(dx) / w
        val pv = (-d * vx) / w
        val commit = p > .35f || (pv > 1.2f && p > .05f)
        if (commit) { if (d > 0) nextPulse++ else prevPulse++ }
        settle(commit, pv.coerceIn(-6f, 6f))
    }

    private fun settle(commit: Boolean, v: Float) {
        job?.cancel(); settling = true
        job = scope.launch {
            animate(animP, if (commit) 1f else 0f, v, spring(dampingRatio = .95f, stiffness = 230f)) { x, _ -> animP = x }
            endTr(commit)
        }
    }

    private fun endTr(commit: Boolean) {
        val k = trTarget ?: return
        trTarget = null; animP = 0f; settling = false
        if (commit) { idx = k; pos = 0f; intro = INTRO.random(); loading = true; lyLoading = true; token++; engine?.skipTo(k) }
    }
}

@Composable
fun BitChordNowPlayingDemo(modifier: Modifier = Modifier) {
    val songs by produceState<List<Song>?>(null) { value = withContext(Dispatchers.Default) { buildDemoSongs() } }
    val ready = songs
    if (ready != null) BitChordNowPlaying(ready, modifier) else Box(modifier.fillMaxSize().background(Color.Black))
}

@Composable
fun BitChordNowPlaying(
    songs: List<Song>,
    modifier: Modifier = Modifier,
    engine: NpEngine? = null,
    hydrate: (suspend (Int) -> Unit)? = null,
    onDragDown: (Float) -> Unit = {},
    onDragRelease: (Float, Float) -> Unit = { _, _ -> }
) {
    val scope = rememberCoroutineScope()
    val st = remember(songs) { NpState(songs, scope, engine) }
    st.hydrate = hydrate
    LaunchedEffect(st, st.idx) {
        val h = st.hydrate ?: return@LaunchedEffect
        val n = st.songs.size
        h(st.idx)
        for (d in intArrayOf(1, -1, 2, -2)) {
            if (n > 1) h(((st.idx + d) % n + n) % n)
        }
    }
    val haptic = LocalHapticFeedback.current
    val tick: () -> Unit = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    LaunchedEffect(st) {
        var last = withFrameNanos { it }
        while (true) {
            val n = withFrameNanos { it }
            val dt = min(.1f, (n - last) / 1e9f); last = n
            val eng = st.engine
            if (eng != null) {
                st.pos = eng.positionMs() / 1000f
                st.playing = eng.isPlaying()
                val ei = eng.currentIndex()
                if (ei in st.songs.indices && ei != st.idx && st.trTarget == null && !st.settling) st.idx = ei
            } else if (st.playing && !st.scrubbing && !st.loading) {
                st.pos += dt
                if (st.pos >= st.cur.duration) {
                    st.pos = st.cur.duration.toFloat()
                    if (st.trTarget == null) st.onNext()
                }
            }
        }
    }

    LaunchedEffect(st.token) {
        st.loading = true; st.lyLoading = true
        delay(700); st.loading = false; st.playing = true
        delay(500)
        // wait (bounded) for real lyrics; demo songs are already loaded
        withTimeoutOrNull(9000) { snapshotFlow { st.cur.lyricsLoaded }.first { it } }
        st.lyLoading = false
    }
    LaunchedEffect(st.browseStamp) { if (st.browseStamp > 0) { delay(4000); st.browsing = false } }

    BackHandler(enabled = st.menuOpen || st.sheetOpen || st.panelOpen) {
        when {
            st.menuOpen -> st.menuOpen = false
            st.sheetOpen -> st.sheetOpen = false
            st.lyrOpen -> st.toggleLyrics()
            st.queOpen -> st.toggleQueue()
        }
    }

    val density = LocalDensity.current
    val time = rememberInfiniteTransition(label = "mesh").animateFloat(
        0f, 400f, infiniteRepeatable(tween(400_000, easing = LinearEasing)), label = "t"
    )
    val pT = animateFloatAsState(if (st.panelOpen) 1f else 0f, tween(450, easing = EaseHtml), label = "pan")
    val lyrMode by animateFloatAsState(if (st.lyrOpen) 1f else 0f, tween(300), label = "lyrMode")
    val aAct = animateFloatAsState(if (st.away) 1f else 0f, tween(450, 0, EaseHtml), label = "a0")
    val aVol = animateFloatAsState(if (st.away) 1f else 0f, tween(450, 30, EaseHtml), label = "a1")
    val aTp = animateFloatAsState(if (st.away) 1f else 0f, tween(450, 60, EaseHtml), label = "a2")
    val aSl = animateFloatAsState(if (st.away) 1f else 0f, tween(450, 90, EaseHtml), label = "a3")
    val aStrip = animateFloatAsState(if (st.away) 1f else 0f, tween(450, 120, EaseHtml), label = "a4")

    val active by remember(st) { derivedStateOf { st.activeIdx() } }
    val secs by remember(st) { derivedStateOf { st.pos.toInt() } }
    val remain by remember(st) { derivedStateOf { (st.cur.duration - st.pos).toInt() } }

    BoxWithConstraints(modifier.fillMaxSize().background(st.cur.pal.base)) {
        val W = maxWidth
        val H = maxHeight
        val T = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().coerceAtLeast(24.dp)
        val navB = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val base = 349.dp + navB
        val sp = (H - W - base - 70.dp).coerceIn(0.dp, 48.dp)
        val ctlH = base + sp
        val trTop = H - ctlH
        // a little taller than the screen is wide: the cover runs further down behind the title row
        val heroH = min(W.value + 44f, (trTop - 2.dp).value).dp
        val panelTop = T + 94.dp
        val phLyr = (trTop + 58.dp) - panelTop
        val phQue = (trTop + 64.dp) - panelTop
        val phFull = H - panelTop - 12.dp
        val panelH by animateDpAsState(
            if (st.away) phFull else if (st.lyrOpen) phLyr else phQue, tween(450, easing = EaseHtml), label = "ph"
        )
        val dy = trTop + 25.dp - (T + 45.dp + 23.5.dp)

        Box(Modifier.fillMaxSize()) {
            MeshBackdrop(st.cur.pal, time, Modifier.fillMaxSize())
            st.trTarget?.let { k ->
                MeshBackdrop(st.songs[k].pal, time, Modifier.fillMaxSize().graphicsLayer { alpha = st.progress() })
            }
            Box(Modifier.fillMaxSize().drawWithContent {
                val p = pT.value
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = mix(.08f, .42f, p)), Color.Black.copy(alpha = mix(.22f, .55f, p)))))
            })
        }

        Box(
            Modifier
                .fillMaxSize()
                .layout { measurable, c ->
                    val p = pT.value
                    val w = mix(c.maxWidth.toFloat(), 47.dp.toPx(), p).roundToInt()
                    val h = mix(heroH.toPx(), 47.dp.toPx(), p).roundToInt()
                    val x = mix(0f, G.toPx(), p).roundToInt()
                    val y = mix(0f, (T + 45.dp).toPx(), p).roundToInt()
                    val pl = measurable.measure(Constraints.fixed(w, h))
                    layout(c.maxWidth, c.maxHeight) { pl.place(x, y) }
                }
                .graphicsLayer {
                    shape = RoundedCornerShape(mix(0f, 6.dp.toPx(), pT.value))
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(coverFadeMask(1f - pT.value, size.height), blendMode = BlendMode.DstIn)
                }
        ) {
            Image(
                bitmap = st.cur.art, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    translationX = -st.trDir * size.width * st.progress() + st.rubber
                    // zoom-crop the cover so it fills cleanly (no letterboxing)
                    scaleX = 1.08f
                    scaleY = 1.08f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.62f)
                }
            )
            st.trTarget?.let { k ->
                Image(
                    bitmap = st.songs[k].art, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        translationX = st.trDir * size.width * (1f - st.progress())
                        scaleX = 1.08f
                        scaleY = 1.08f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.62f)
                    }
                )
            }
        }

        if (!st.panelOpen) {
            Box(
                Modifier.fillMaxWidth().height(trTop + 50.dp).pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (st.settling) return@awaitEachGesture
                        val vt = VelocityTracker()
                        vt.addPosition(down.uptimeMillis, down.position)
                        val slop = viewConfiguration.touchSlop * 1.5f
                        val wPx = size.width.toFloat()
                        var dx = 0f
                        var started = false
                        var vert = false
                        var vDrag = 0f
                        var up = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { up = true; break }
                            vt.addPosition(ch.uptimeMillis, ch.position)
                            val tdx = ch.position.x - down.position.x
                            val tdy = ch.position.y - down.position.y
                            if (!started && !vert && abs(tdx) > slop && abs(tdx) > abs(tdy)) started = true
                            if (!started && !vert && abs(tdy) > slop && abs(tdy) > abs(tdx)) vert = true
                            if (started) { ch.consume(); dx = tdx; st.dragTo(dx, wPx) }
                            if (vert) { ch.consume(); vDrag = tdy; onDragDown(tdy.coerceAtLeast(0f)) }
                        }
                        if (started) { tick(); st.release(dx, vt.calculateVelocity().x, wPx) }
                        else if (vert) {
                            val vy = vt.calculateVelocity().y
                            if (vDrag < -60.dp.toPx() || vy < -1100f) { tick(); onDragRelease(0f, 0f); st.toggleQueue() }
                            else onDragRelease(vDrag, vy)
                        } else if (up) { tick(); st.toggleLyrics() }
                    }
                }
            )
        }

        if (st.panelOpen) {
            // the shrunk cover closes whichever panel is open
            Box(
                Modifier.offset(x = G, y = T + 45.dp).size(47.dp).clip(RoundedCornerShape(6.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        tick()
                        if (st.lyrOpen) st.toggleLyrics() else if (st.queOpen) st.toggleQueue()
                    }
            )
        }

        Column(
            Modifier.fillMaxWidth().padding(top = T + 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(34.dp, 4.dp).background(Color.White.copy(alpha = .85f), RoundedCornerShape(2.dp)))
            Spacer(Modifier.height(7.dp))
            Txt("Playing from ${st.cur.album}", 11f, FontWeight.Medium, modifier = Modifier.graphicsLayer { alpha = 1f - pT.value })
        }

        val showPanel = st.panelOpen || pT.value > .01f
        if (showPanel) {
            Box(
                Modifier.offset(y = panelTop).fillMaxWidth().height(panelH).graphicsLayer { alpha = pT.value }
            ) {
                val lyrA by animateFloatAsState(if (st.lyrOpen) 1f else 0f, tween(300), label = "la")
                val queA by animateFloatAsState(if (st.queOpen) 1f else 0f, tween(300), label = "qa")
                if (lyrA > .01f) LyricsPane(st, active, Modifier.fillMaxSize().graphicsLayer { alpha = lyrA })
                if (queA > .01f) QueuePane(st, Modifier.fillMaxSize().graphicsLayer { alpha = queA })
                if (st.lyrOpen) {
                    if (st.away) Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { st.away = false })
                }
                Box(
                    Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 6.dp)
                        .graphicsLayer { alpha = lyrA * (1f - aAct.value); translationY = aAct.value * 70.dp.toPx() }
                ) { RoundGlyph(IC_GLOBE) }
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 6.dp)
                        .graphicsLayer { alpha = lyrA * (1f - aAct.value); translationY = aAct.value * 70.dp.toPx() }
                ) { RoundGlyph(IC_TRANSLATE) }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(ctlH)
                .padding(start = G, end = G, bottom = 12.dp + navB)
        ) {

            Box(Modifier.fillMaxWidth().height(50.dp)) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationY = -dy.toPx() * pT.value }) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            InfoLayer(
                                st.cur, pT,
                                Modifier.graphicsLayer { translationX = -st.trDir * W.toPx() * st.progress() + st.rubber + 58.dp.toPx() * pT.value }
                            )
                            st.trTarget?.let { k ->
                                InfoLayer(
                                    st.songs[k], pT,
                                    Modifier.graphicsLayer { translationX = st.trDir * W.toPx() * (1f - st.progress()) + 58.dp.toPx() * pT.value }
                                )
                            }
                        }
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .onGloballyPositioned { st.moreBounds = it.boundsInRoot() }
                                .tap { tick(); st.menuOpen = false.not() },
                            contentAlignment = Alignment.Center
                        ) { Icon24(IC_MORE, 22.dp) }
                    }
                }
            }

            AwayGroup(aStrip, Modifier.padding(top = 20.dp).height(22.dp).fillMaxWidth()) {
                val src = remember { MutableInteractionSource() }
                Box(Modifier.fillMaxSize().clickable(interactionSource = src, indication = null) { if (!st.lyrOpen) { tick(); st.toggleLyrics() } }) {
                    val text = when { st.lyLoading -> "Lyrics are loading"; active < 0 -> st.intro; else -> st.cur.lyrics[active].text }
                    val note = !st.lyLoading && active < 0
                    Row(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - lyrMode }, verticalAlignment = Alignment.CenterVertically) {
                        if (note) { Txt("♫", 13f, color = Color.White.copy(alpha = .8f)); Spacer(Modifier.width(6.dp)) }
                        AnimatedContent(
                            targetState = text,
                            transitionSpec = {
                                (slideInVertically(tween(320, easing = CubicBezierEasing(.4f, 0f, .2f, 1f))) { (it * .4f).toInt() } + fadeIn(tween(320))) togetherWith ExitTransition.None
                            },
                            modifier = Modifier.weight(1f, fill = false),
                            label = "strip"
                        ) { t ->
                            if (st.lyLoading || note) Txt(t, 13.5f, FontWeight.Medium, Color.White.copy(alpha = .7f))
                            else SweepText(t, 13.5f, FontWeight.Medium) { if (active >= 0) st.lineP(active) else 0f }
                        }
                        if (!st.lyLoading) { Spacer(Modifier.width(6.dp)); Icon24(IC_CHEV, 12.dp, Color.White.copy(alpha = .5f)) }
                    }
                    Txt("Lyrics by lrc.red", 12f, color = Color.White.copy(alpha = .55f), underline = true,
                        modifier = Modifier.align(Alignment.CenterStart).graphicsLayer { alpha = lyrMode })
                }
            }

            AwayGroup(aSl, Modifier.fillMaxWidth().height(37.dp)) {
                Column {
                    ThinSlider(
                        value = { st.pos / st.cur.duration }, modifier = Modifier.fillMaxWidth().height(30.dp),
                        onStart = { st.scrubbing = true }, onValue = { v -> st.seek(v * st.cur.duration) }, onEnd = { st.scrubbing = false }
                    )
                    Row(
                        Modifier.fillMaxWidth().height(7.dp).wrapContentHeight(Alignment.Top, unbounded = true).offset(y = (-6).dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Txt(fmt(secs), 11f, FontWeight.Medium, Color.White.copy(alpha = .7f), lineHeight = 13f)
                        Txt("-" + fmt(remain), 11f, FontWeight.Medium, Color.White.copy(alpha = .7f), lineHeight = 13f)
                    }
                }
            }

            AwayGroup(aTp, Modifier.fillMaxWidth().padding(top = 14.dp + sp / 2, bottom = 10.dp + sp / 2).height(84.dp)) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                    SkipButton(true, st.prevPulse, st.prevEnabled) { tick(); st.onPrev() }
                    PlayButton(st) { tick(); if (!st.loading) st.togglePlay() }
                    SkipButton(false, st.nextPulse, true) { tick(); st.onNext() }
                }
            }

            AwayGroup(aVol, Modifier.fillMaxWidth().height(30.dp)) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Icon24(IC_VOL_DOWN, 16.dp, Color.White.copy(alpha = .75f))
                    Spacer(Modifier.width(10.dp))
                    ThinSlider({ st.vol }, Modifier.weight(1f).height(30.dp), onValue = { st.updateVol(it) })
                    Spacer(Modifier.width(10.dp))
                    Icon24(IC_VOL_UP, 16.dp, Color.White.copy(alpha = .75f))
                }
            }

            AwayGroup(aAct, Modifier.fillMaxWidth().padding(top = 8.dp).height(40.dp)) {
                val tile = androidx.compose.ui.graphics.lerp(Color.White, st.cur.pal.cols[0], .45f)
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                    ActionButton(IC_QUOTE, st.lyrOpen, tile) { tick(); st.toggleLyrics() }
                    ActionButton(IC_OUT, false, tile) { tick(); st.sheetOpen = true }
                    ActionButton(IC_QUEUE, st.queOpen, tile, badge = if (st.auto) "∞" else null) { tick(); st.toggleQueue() }
                }
            }
            AwayGroup(aAct, Modifier.fillMaxWidth().padding(top = 2.dp).height(20.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Txt("This phone", 11f, color = Color.White.copy(alpha = .75f)) }
            }
        }

        OptionsMenu(st, W, H)

        OutputSheet(st, navB)
    }
}

@Composable
private fun MeshBackdrop(pal: Pal, time: State<Float>, modifier: Modifier) {
    Canvas(modifier) {
        drawRect(pal.base)
        val w = size.width; val h = size.height
        val pos = listOf(-12f to -8f, 42f to -4f, -18f to 42f, 38f to 50f, 8f to 22f)
        val t = time.value
        pal.cols.take(5).forEachIndexed { i, c ->
            val period = 14f + i * 4f
            val u = (t / period) % 2f
            val tri = if (u < 1f) u else 2f - u
            var e = tri * tri * (3f - 2f * tri)
            if (i % 2 == 1) e = 1f - e
            val d = .85f * 1.6f * w
            val cx = -.3f * w + 1.6f * w * pos[i].first / 100f + d / 2f + e * .14f * d
            val cy = -.3f * h + 1.6f * h * pos[i].second / 100f + d / 2f - e * .10f * d
            val r = d / 2f * (1f + .18f * e)
            drawCircle(
                brush = Brush.radialGradient(listOf(c.copy(alpha = .95f), c.copy(alpha = 0f)), center = Offset(cx, cy), radius = r * .93f),
                radius = r, center = Offset(cx, cy)
            )
        }
    }
}

private fun coverFadeMask(f: Float, h: Float): Brush {
    val stops = ArrayList<Pair<Float, Color>>()
    stops.add(0f to Color.Black)
    for (i in 0..8) {
        val t = i / 8f
        val a = 1f - (t * t * t * (t * (t * 6f - 15f) + 10f))
        stops.add((1f - f * .42f * (1f - t)) to Color.Black.copy(alpha = a))
    }
    return Brush.verticalGradient(*stops.toTypedArray(), startY = 0f, endY = h)
}

@Composable
private fun InfoLayer(s: Song, pT: State<Float>, modifier: Modifier) {
    val p = pT.value
    val tSize = mix(19f, 13.5f, p)
    val aSize = mix(16f, 13f, p)
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.explicit) {
                Box(Modifier.size(14.dp).background(Color.White.copy(alpha = .6f), RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) {
                    Txt("E", 9.5f, FontWeight.ExtraBold, Color(0xFF222222))
                }
                Spacer(Modifier.width(6.dp))
            }
            Txt(s.title, tSize, FontWeight.SemiBold, lineHeight = mix(23f, 18f, p))
        }
        Txt(s.artist, aSize, FontWeight.Normal, Color.White.copy(alpha = mix(.72f, .6f, p)), lineHeight = mix(21f, 18f, p))
    }
}

@Composable
private fun LyricsPane(st: NpState, active: Int, modifier: Modifier) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val rowTops = remember(st.idx, st.cur.lyrics.size) { IntArray(st.cur.lyrics.size) }
    var viewH by remember { mutableIntStateOf(0) }

    LaunchedEffect(active, st.browsing, st.lyLoading, st.idx) {
        if (!st.browsing && !st.lyLoading && viewH > 0) {
            val target = if (active < 0) 0 else max(0, rowTops[active] - (viewH * .05f).toInt() - with(density) { 22.dp.roundToPx() })
            scroll.animateScrollTo(target, tween(400, easing = EaseHtml))
        }
    }
    val conn = remember(st) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { st.userScrolled(available.y); return Offset.Zero }
        }
    }
    Box(
        modifier.nestedScroll(conn).onGloballyPositioned { viewH = it.size.height }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val h = size.height
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent, (24.dp.toPx() / h).coerceIn(0f, .4f) to Color.Black,
                        (1f - 46.dp.toPx() / h).coerceIn(.6f, 1f) to Color.Black, 1f to Color.Transparent
                    ), blendMode = BlendMode.DstIn
                )
            }
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = G)) {
            Spacer(Modifier.height(22.dp))
            if (st.lyLoading) {
                LyricsSkeleton()
            } else {

                val dotsH by animateDpAsState(if (active < 0) 22.dp else 0.dp, tween(400, easing = EaseHtml), label = "dots")
                Canvas(Modifier.size(width = 48.dp, height = dotsH).graphicsLayer { alpha = if (dotsH.toPx() > 4f) 1f else 0f }) {
                    val first = st.cur.lyrics.firstOrNull()?.t ?: 1f
                    val f = st.pos / first.coerceAtLeast(0.1f)
                    for (k in 0..2) {
                        drawCircle(
                            if (f > k / 3f) Color.White else Color.White.copy(alpha = .35f), 6.dp.toPx(),
                            Offset(6.dp.toPx() + k * 18.dp.toPx(), size.height / 2f)
                        )
                    }
                }
                if (st.cur.lyrics.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.TopStart) {
                        Txt("No lyrics for this song", 15f, FontWeight.Medium, Color.White.copy(alpha = .55f))
                    }
                }
                st.cur.lyrics.forEachIndexed { k, line ->
                    LyricRow(
                        line, k, active, st,
                        modifier = Modifier.onGloballyPositioned { rowTops[k] = it.positionInParent().y.toInt() },
                        onClick = { if (st.away) st.away = false else st.seek(line.t) }
                    )
                }
                Spacer(Modifier.height(with(density) { (viewH * .7f).toDp() }))
            }
        }
    }
}

@Composable
private fun LyricRow(line: Line, k: Int, active: Int, st: NpState, modifier: Modifier, onClick: () -> Unit) {
    val d = abs(k - active)
    val step = min(d, 6)
    val isActive = k == active
    val a = animateFloatAsState(if (st.browsing) .8f else if (isActive) 1f else LINE_ALPHA[step], tween(400, easing = EaseHtml), label = "a")
    val b = animateFloatAsState(if (st.browsing || isActive) 0f else LINE_BLUR[step], tween(400, easing = EaseHtml), label = "b")
    val s = animateFloatAsState(if (isActive) 1f else .98f, tween(400, easing = EaseHtml), label = "s")
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) .96f else 1f, tween(120), label = "p")
    val words = remember(line) {
        val parts = line.text.split(" ")
        val tot = line.text.length.toFloat()
        var acc = 0
        parts.map { w -> val r = Triple(w, acc / tot, (acc + w.length) / tot); acc += w.length + 1; r }
    }
    Box(modifier.fillMaxWidth().clickable(interactionSource = src, indication = null, onClick = onClick).padding(vertical = 9.dp)) {
        FlowRow(
            Modifier.graphicsLayer {
                alpha = a.value
                scaleX = s.value * press.value; scaleY = s.value * press.value
                transformOrigin = TransformOrigin(0f, .5f)
                if (Build.VERSION.SDK_INT >= 31 && b.value > .05f) {
                    val r = b.value * density
                    renderEffect = BlurEffect(r, r, TileMode.Decal)
                }
            },
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            words.forEach { (w, fa, fb) ->
                SweepWord(w, active = isActive, glow = isActive) {
                    val lp = if (isActive) st.lineP(k) else 1f
                    ((lp - fa) / (fb - fa)).coerceIn(0f, 1f)
                }
            }
        }
    }
}

@Composable
private fun SweepWord(word: String, active: Boolean, glow: Boolean, p: () -> Float) {
    val style = TextStyle(
        fontSize = 25.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.2).sp,
        fontFamily = LocalBodyFont.current,
        shadow = if (glow) Shadow(Color.White.copy(alpha = .4f), Offset.Zero, 10f) else null
    )
    Box {
        BasicText(word, style = style.copy(color = Color.White.copy(alpha = .4f)))
        BasicText(
            word, style = style.copy(color = Color.White),
            modifier = Modifier.drawWithContent {
                val pw = p().coerceIn(0f, 1f)
                clipRect(right = size.width * pw) { this@drawWithContent.drawContent() }
            }
        )
    }
}

@Composable
private fun SweepText(text: String, size: Float, weight: FontWeight, p: () -> Float) {
    val st = TextStyle(fontSize = size.sp, fontWeight = weight, fontFamily = LocalBodyFont.current)
    Box {
        BasicText(text, style = st.copy(color = Color.White.copy(alpha = .6f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(
            text, style = st.copy(color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.drawWithContent {
                clipRect(right = this.size.width * p().coerceIn(0f, 1f)) { this@drawWithContent.drawContent() }
            }
        )
    }
}

@Composable
private fun LyricsSkeleton() {
    val a by rememberInfiniteTransition(label = "sk").animateFloat(
        .14f, .3f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "ska"
    )
    Column {
        repeat(5) { g ->
            Column(Modifier.padding(vertical = 9.dp).blur(5.dp)) {
                Box(Modifier.padding(vertical = 8.dp).fillMaxWidth(if (g % 2 == 0) .86f else .7f).height(20.dp).background(Color.White.copy(alpha = a), RoundedCornerShape(5.dp)))
                Box(Modifier.padding(vertical = 8.dp).fillMaxWidth(.48f).height(20.dp).background(Color.White.copy(alpha = a), RoundedCornerShape(5.dp)))
            }
        }
    }
}

@Composable
private fun RoundGlyph(ico: Ico) {
    Box(Modifier.size(32.dp).background(Color.White.copy(alpha = .2f), CircleShape), contentAlignment = Alignment.Center) { Icon24(ico, 17.dp) }
}

@Composable
private fun QueuePane(st: NpState, modifier: Modifier) {
    Box(
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
            drawContent()
            val h = size.height
            drawRect(
                Brush.verticalGradient(0f to Color.Black, (1f - 46.dp.toPx() / h).coerceIn(.6f, 1f) to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn
            )
        }
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = G)) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QueuePill(IC_SHUFFLE, st.shuf, Modifier.weight(1f)) { st.shuf = !st.shuf }
                QueuePill(IC_REPEAT, st.rep, Modifier.weight(1f)) { st.rep = !st.rep }
                QueuePill(IC_INF, st.auto, Modifier.weight(1f)) { st.auto = !st.auto }
                QueuePill(IC_TOGGLE, false, Modifier.weight(1f)) { }
            }
            QueueHeader("Continue Playing", "From ${st.cur.album}", true)
            QueueRow(st.cur, null)
            Spacer(Modifier.height(10.dp))
            QueueHeader("From AutoPlay", null, false)
            for (n in 1 until st.songs.size) {
                val k = (st.idx + n) % st.songs.size
                QueueRow(st.songs[k]) { st.skipTo(k, 1) }
            }
            Spacer(Modifier.height(60.dp))
        }
    }
}

@Composable
private fun QueuePill(ico: Ico, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateFloatAsState(if (on) .86f else .2f, tween(250), label = "pill")
    Box(
        modifier.height(31.dp).background(Color.White.copy(alpha = bg), RoundedCornerShape(16.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon24(ico, 19.dp, if (on) Color(0xFF1C1C1C) else Color.White) }
}

@Composable
private fun QueueHeader(title: String, sub: String?, select: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Column {
            Txt(title, if (sub != null) 13f else 12f, if (sub != null) FontWeight.SemiBold else FontWeight.Normal, if (sub != null) Color.White else Color.White.copy(alpha = .6f))
            if (sub != null) Txt(sub, 12f, color = Color.White.copy(alpha = .6f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (select) { Txt("Select", 13f, color = Color.White.copy(alpha = .7f)); Spacer(Modifier.width(16.dp)) }
            Icon24(IC_ADD, 20.dp, Color.White.copy(alpha = .8f))
        }
    }
}

@Composable
private fun QueueRow(s: Song, onClick: (() -> Unit)?) {
    val m = if (onClick != null) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick) else Modifier
    Row(Modifier.fillMaxWidth().height(49.dp).then(m), verticalAlignment = Alignment.CenterVertically) {
        Image(bitmap = s.art, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(5.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s.explicit) {
                    Box(Modifier.size(13.dp).background(Color.White.copy(alpha = .6f), RoundedCornerShape(3.dp)), contentAlignment = Alignment.Center) { Txt("E", 9f, FontWeight.ExtraBold, Color(0xFF222222)) }
                    Spacer(Modifier.width(6.dp))
                }
                Txt(s.title, 14.5f, FontWeight.Medium)
            }
            Txt(s.artist, 12.5f, color = Color.White.copy(alpha = .6f))
        }
        Canvas(Modifier.size(12.dp, 8.dp)) {
            drawLine(Color.White.copy(alpha = .5f), Offset(0f, 1f), Offset(size.width, 1f), 1.5.dp.toPx())
            drawLine(Color.White.copy(alpha = .5f), Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.5.dp.toPx())
        }
    }
}

@Composable
private fun AwayGroup(a: State<Float>, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        if (a.value < .99f) {
            Box(Modifier.graphicsLayer { translationY = a.value * 120.dp.toPx(); alpha = 1f - a.value }) { content() }
        }
    }
}

@Composable
private fun ThinSlider(
    value: () -> Float, modifier: Modifier,
    onStart: () -> Unit = {}, onValue: (Float) -> Unit, onEnd: () -> Unit = {},
    idle: Dp = 6.dp, active: Dp = 10.dp
) {
    var dragging by remember { mutableStateOf(false) }
    val h by animateDpAsState(
        if (dragging) active else idle, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMediumLow), label = "slh"
    )
    Box(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                dragging = true; onStart()
                onValue((down.position.x / size.width).coerceIn(0f, 1f))
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    onValue((ch.position.x / size.width).coerceIn(0f, 1f))
                    ch.consume()
                }
                dragging = false; onEnd()
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxWidth().height(h)) {
            val r = CornerRadius(size.height / 2f)
            val track = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }
            drawRoundRect(Color.White.copy(alpha = .3f), cornerRadius = r)
            // the beam lives inside the track; its leading tip is always fully round
            clipPath(track) {
                val w = size.width * value().coerceIn(0f, 1f)
                val bw = maxOf(w, size.height)
                drawRoundRect(
                    Color.White.copy(alpha = .92f),
                    topLeft = Offset(w - bw, 0f),
                    size = Size(bw, size.height),
                    cornerRadius = r
                )
            }
        }
    }
}

@Composable
private fun GlyphButton(
    modifier: Modifier, size: Dp, holdMs: Int, enabled: Boolean = true, onClick: () -> Unit,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) { if (pressed) on = true else if (on) { delay(holdMs.toLong()); on = false } }
    val disc = animateFloatAsState(if (on) 1f else 0f, tween(if (on) 45 else 100), label = "disc")
    Box(
        modifier.size(size).clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(52.dp).graphicsLayer { alpha = disc.value }.background(Color.White.copy(alpha = .1f), CircleShape))
        content(pressed)
    }
}

private const val NEXT_A = "M144.5,207.9 L462.0,434.4 A56,56 0 0 1 462.0,525.6 L144.5,752.1 A56,56 0 0 1 55.9,706.5 L55.9,253.5 A56,56 0 0 1 144.5,207.9 Z"
private const val NEXT_B = "M563.7,207.9 L881.3,434.4 A56,56 0 0 1 881.3,525.6 L563.7,752.1 A56,56 0 0 1 475.2,706.5 L475.2,253.5 A56,56 0 0 1 563.7,207.9 Z"
private const val PREV_A = "M814.2,207.9 L496.7,434.4 A56,56 0 0 0 496.7,525.6 L814.2,752.1 A56,56 0 0 0 902.7,706.5 L902.7,253.5 A56,56 0 0 0 814.2,207.9 Z"
private const val PREV_B = "M398.3,207.9 L80.7,434.4 A56,56 0 0 0 80.7,525.6 L398.3,752.1 A56,56 0 0 0 486.8,706.5 L486.8,253.5 A56,56 0 0 0 398.3,207.9 Z"
private const val PLAY_D = "M406.6,242.0 L699.6,433.1 A56,56 0 0 1 699.6,526.9 L406.6,718.0 A56,56 0 0 1 320.0,671.0 L320.0,289.0 A56,56 0 0 1 406.6,242.0 Z"
private const val PAUSE_D = "M325,240 L405,240 A40,40 0 0 1 445,280 L445,680 A40,40 0 0 1 405,720 L325,720 A40,40 0 0 1 285,680 L285,280 A40,40 0 0 1 325,240 Z M555,240 L635,240 A40,40 0 0 1 675,280 L675,680 A40,40 0 0 1 635,720 L555,720 A40,40 0 0 1 515,680 L515,280 A40,40 0 0 1 555,240 Z"

@Composable
private fun SkipButton(prev: Boolean, pulse: Int, enabled: Boolean, onClick: () -> Unit) {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(pulse) {
        if (pulse > 0) { prog.snapTo(0f); prog.animateTo(1f, tween(600, easing = LinearEasing)); prog.snapTo(0f) }
    }
    val back = remember(prev) { path(if (prev) PREV_A else NEXT_A) }
    val front = remember(prev) { path(if (prev) PREV_B else NEXT_B) }
    val bc = if (prev) Offset(699.7f, 480f) else Offset(259f, 480f)
    val fc = if (prev) Offset(283.75f, 480f) else Offset(678.25f, 480f)
    val shift = fc.x - bc.x
    GlyphButton(Modifier.graphicsLayer { alpha = if (enabled) 1f else .3f }, 56.dp, 125, enabled, onClick) {
        Canvas(Modifier.size(47.dp).graphicsLayer { scaleY = .85f }) {
            val k = size.width / 960f
            scale(k, k, Offset.Zero) {
                val p = prog.value
                if (p <= 0f || p >= .9f) {
                    drawPath(front, Color.White); drawPath(back, Color.White)
                } else {
                    val c = (p / .35f).coerceIn(0f, 1f)
                    val fs = 1f - ss(c); val fa = 1f - ss(c * c)
                    val t = (p / .9f).coerceIn(0f, 1f)
                    val travel = t + t * t * (1f - t)
                    val gr = ss((p - .28f) / .62f)
                    withTransform({ translate(fc.x, fc.y); scale(fs, fs, Offset.Zero); translate(-fc.x, -fc.y) }) { drawPath(front, Color.White, alpha = fa) }
                    translate(shift * travel, 0f) { drawPath(back, Color.White) }
                    withTransform({ translate(bc.x, bc.y); scale(gr, gr, Offset.Zero); translate(-bc.x, -bc.y) }) { drawPath(back, Color.White, alpha = gr) }
                }
            }
        }
    }
}

@Composable
private fun PlayButton(st: NpState, onClick: () -> Unit) {
    val phase = remember { Animatable(1f) }
    LaunchedEffect(st.playing) { phase.animateTo(if (st.playing) 1f else 0f, spring(dampingRatio = .68f, stiffness = 170f)) }
    val play = remember { path(PLAY_D) }
    val pause = remember { path(PAUSE_D) }
    GlyphButton(Modifier, 84.dp, 200, true, onClick) { pressed ->
        val ps by animateFloatAsState(if (pressed) .9f else 1f, tween(100), label = "pp")
        if (st.loading) {
            Spinner()
        } else {
            Box(Modifier.size(63.dp).graphicsLayer { scaleX = ps; scaleY = ps }) {
                for (i in 0..1) {
                    Canvas(
                        Modifier.fillMaxSize().graphicsLayer {
                            val w = if (i == 0) 1f - phase.value else phase.value
                            alpha = ss(w)
                            val s = w.coerceIn(.35f, 1.08f)
                            scaleX = s; scaleY = s
                            val r = 63.dp.toPx() * .16f * (1f - w.coerceIn(0f, 1f))
                            if (Build.VERSION.SDK_INT >= 31 && r > .5f) renderEffect = BlurEffect(r, r, TileMode.Decal)
                        }
                    ) {
                        val k = size.width / 960f
                        scale(k, k, Offset.Zero) { drawPath(if (i == 0) play else pause, Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Spinner() {
    val rot by rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "rot"
    )
    Canvas(Modifier.size(38.dp).graphicsLayer { rotationZ = rot }) {
        val sw = 3.dp.toPx()
        drawArc(Color.White, 0f, 216f, false, Offset(sw, sw), Size(size.width - 2 * sw, size.height - 2 * sw), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun ActionButton(ico: Ico, on: Boolean, tile: Color, badge: String? = null, onClick: () -> Unit) {
    val t by animateFloatAsState(if (on) 1f else 0f, tween(250), label = "tile")
    Box(
        Modifier.size(44.dp, 40.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(34.dp).graphicsLayer { alpha = t * .92f }.background(tile, RoundedCornerShape(9.dp)))
        Icon24(ico, 24.dp, androidx.compose.ui.graphics.lerp(Color.White, Color(0xC7141414), t))
        if (badge != null) {
            Txt(badge, 12f, FontWeight.Bold, androidx.compose.ui.graphics.lerp(Color.White, Color(0xC7141414), t),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 3.dp))
        }
    }
}

private class MenuEntry(val ico: Ico, val label: String, val sub: String? = null)

@Composable
private fun OptionsMenu(st: NpState, W: Dp, H: Dp) {
    val a by animateFloatAsState(if (st.menuOpen) 1f else 0f, tween(240, easing = EaseHtml), label = "menu")
    if (a < .01f && !st.menuOpen) return
    val density = LocalDensity.current
    val dark = st.cur.pal.lum < .5f
    val bg = if (dark) Color(0xE6343130) else Color(0xE6EEE8DE)
    val fg = if (dark) Color.White else Color(0xFF1F1D1A)
    val groups = listOf(
        listOf(MenuEntry(IC_SPARK, "Upgrade quality"), MenuEntry(IC_VIDEO, "Convert to video")),
        listOf(MenuEntry(IC_RADIO, "Start radio"), MenuEntry(IC_NEXT, "Play next"), MenuEntry(IC_QADD, "Add to queue"), MenuEntry(IC_DL, "Download"), MenuEntry(IC_BIN, "Remove from cache")),
        listOf(MenuEntry(IC_ALBUM, "Open album", st.cur.album), MenuEntry(IC_MIC, "Open artist", st.cur.artist), MenuEntry(IC_INFO, "Song Info")),
        listOf(MenuEntry(IC_TIMER, "Sleep timer"), MenuEntry(IC_TUNE, "Lyrics offset"), MenuEntry(IC_BUG, "Copy log"))
    )
    val menuH = min(590f, H.value - 20f).dp
    val topDp = with(density) { st.moreBounds.top.toDp() - 8.dp }.coerceIn(8.dp, H - menuH - 10.dp)
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { st.menuOpen = false }) {
        Column(
            Modifier.align(Alignment.TopEnd).padding(end = 16.dp).offset(y = topDp).width(218.dp).heightIn(max = menuH)
                .graphicsLayer {
                    alpha = a; scaleX = .88f + .12f * a; scaleY = .88f + .12f * a; transformOrigin = TransformOrigin(1f, 0f)
                }
                .background(bg, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState()).padding(vertical = 6.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().height(58.dp).tap { st.menuOpen = false },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) { Icon24(IC_SHARE, 17.dp, fg); Spacer(Modifier.height(4.dp)); Txt("Share", 11f, color = fg) }
            groups.forEach { g ->
                Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(fg.copy(alpha = .15f)))
                g.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().height(if (e.sub != null) 44.dp else 36.dp).tap { st.menuOpen = false }.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon24(e.ico, 17.dp, fg)
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.Center) {
                            Txt(e.label, 14f, color = fg)
                            if (e.sub != null) Txt(e.sub, 10.5f, color = fg.copy(alpha = .55f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutputSheet(st: NpState, navB: Dp) {
    val a by animateFloatAsState(if (st.sheetOpen) 1f else 0f, tween(400, easing = EaseHtml), label = "sheet")
    if (a < .01f && !st.sheetOpen) return
    var sheetPx by remember { mutableIntStateOf(1) }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = a }.background(Color.Black.copy(alpha = .5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { st.sheetOpen = false }
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onGloballyPositioned { sheetPx = it.size.height }
                .graphicsLayer { translationY = (1f - a) * sheetPx * 1.05f }
                .background(Color(0xF7242220), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 18.dp + navB)
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(34.dp, 4.dp).background(Color.White.copy(alpha = .4f), RoundedCornerShape(2.dp)))
            Spacer(Modifier.height(12.dp))
            Txt("Audio output", 17f, FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
            SheetRow(IC_PHONE, "This phone", "Playing here", true) { Icon24(IC_CHECK, 18.dp) }
            SheetRow(IC_CAST, "Cast", "Chromecast and Google Cast speakers", false) { Icon24(IC_CHEV, 18.dp, Color.White.copy(alpha = .7f)) }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).height(58.dp).background(Color.White.copy(alpha = .07f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(36.dp).background(Color.White.copy(alpha = .1f), CircleShape), contentAlignment = Alignment.Center) { Icon24(IC_VOL_DOWN, 19.dp) }
                Spacer(Modifier.width(12.dp))
                ThinSlider({ st.vol }, Modifier.weight(1f).height(30.dp), onValue = { st.updateVol(it) })
            }
            SheetRow(IC_WAVE, "Audio Pipeline", "16-bit PCM · 48 kHz", false) { Icon24(IC_CHEV, 18.dp, Color.White.copy(alpha = .7f)) }
        }
    }
}

@Composable
private fun SheetRow(ico: Ico, title: String, sub: String, selected: Boolean, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).height(58.dp)
            .background(Color.White.copy(alpha = if (selected) .14f else .07f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).background(Color.White.copy(alpha = .1f), CircleShape), contentAlignment = Alignment.Center) { Icon24(ico, 19.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, 14.5f, FontWeight.SemiBold)
            Txt(sub, 11.5f, color = Color.White.copy(alpha = .6f))
        }
        trailing()
    }
}

@Composable
private fun Txt(
    text: String, size: Float, weight: FontWeight = FontWeight.Normal, color: Color = Color.White,
    modifier: Modifier = Modifier, lineHeight: Float = size * 1.25f, underline: Boolean = false, align: TextAlign = TextAlign.Start
) {
    BasicText(
        text = text, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = color, fontSize = size.sp, fontWeight = weight, lineHeight = lineHeight.sp,
            fontFamily = LocalBodyFont.current,
            textDecoration = if (underline) TextDecoration.Underline else null, textAlign = align
        )
    )
}

@Composable
private fun Modifier.tap(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

private sealed interface Part
private class Pth(val d: String, val stroke: Float = 0f) : Part
private class Cir(val cx: Float, val cy: Float, val r: Float, val stroke: Float = 0f) : Part
private class Ico(val parts: List<Part>)
private fun ico(vararg p: Part) = Ico(p.toList())

private val pathCache = HashMap<String, Path>()
private fun path(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

@Composable
private fun Icon24(ico: Ico, sizeDp: Dp, tint: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp)) {
        val k = this.size.width / 24f
        scale(k, k, Offset.Zero) {
            ico.parts.forEach { p ->
                when (p) {
                    is Pth -> if (p.stroke > 0f) drawPath(path(p.d), tint, style = Stroke(p.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)) else drawPath(path(p.d), tint)
                    is Cir -> if (p.stroke > 0f) drawCircle(tint, p.r, Offset(p.cx, p.cy), style = Stroke(p.stroke)) else drawCircle(tint, p.r, Offset(p.cx, p.cy))
                }
            }
        }
    }
}

private fun quoteMark(x: Float) = "M$x 8L${x + 3} 8L${x + 3} 11.1Q${x + 3} 13.2 ${x + .5f} 13.7L${x + .5f} 12.3Q${x + 1.7f} 12 ${x + 1.7f} 11L$x 11Z"

private val IC_MORE = ico(Cir(5.5f, 12f, 1.9f), Cir(12f, 12f, 1.9f), Cir(18.5f, 12f, 1.9f))
private val IC_QUOTE = ico(Pth("M6 3.5H18Q21 3.5 21 6.5V15Q21 18 18 18H10L6 21V18Q3 18 3 15V6.5Q3 3.5 6 3.5Z", 2f), Pth(quoteMark(7.6f)), Pth(quoteMark(12.8f)))
private val IC_QUEUE = ico(Pth("M8 6H21M8 12H21M8 18H17", 2f), Cir(3.1f, 6f, 1.25f), Cir(3.1f, 12f, 1.25f), Cir(3.1f, 18f, 1.25f))
private val IC_OUT = ico(Pth("M6.6 17.2a7.6 7.6 0 1 1 10.8 0", 1.9f), Pth("M9.2 14.6a4 4 0 1 1 5.6 0", 1.9f), Pth("M12 13.6l4.4 6.4H7.6z"))
private val IC_VOL_DOWN = ico(Pth("M3 9v6h4l5 4V5L7 9z"))
private val IC_VOL_UP = ico(Pth("M3 9v6h4l5 4V5L7 9z"), Pth("M15.5 9a4 4 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11", 1.8f))
private val IC_CHEV = ico(Pth("M9 6l6 6-6 6", 2.2f))
private val IC_SHUFFLE = ico(Pth("M3 7h3.5c5 0 5 10 10.5 10H21M3 17h3.5c1.6 0 2.8-.7 3.8-1.8M13.6 8.7C14.6 7.6 15.8 7 17.4 7H21M18.5 4.5L21 7l-2.5 2.5M18.5 14.5L21 17l-2.5 2.5", 2f))
private val IC_REPEAT = ico(Pth("M4 11V9.5A3.5 3.5 0 0 1 7.5 6H20M17 3l3 3-3 3M20 13v1.5a3.5 3.5 0 0 1-3.5 3.5H4M7 21l-3-3 3-3", 2f))
private val IC_INF = ico(Pth("M12 12c-2-3-3.6-4-5.4-4C4.5 8 3 9.7 3 12s1.5 4 3.6 4c1.8 0 3.4-1 5.4-4s3.6-4 5.4-4c2.1 0 3.6 1.7 3.6 4s-1.5 4-3.6 4c-1.8 0-3.4-1-5.4-4z", 2.4f))
private val IC_TOGGLE = ico(Pth("M8 6.5h8a5.5 5.5 0 0 1 0 11H8a5.5 5.5 0 0 1 0-11z", 2f), Cir(16f, 12f, 3f))
private val IC_ADD = ico(Pth("M3 6h12M3 11h12M3 16h7M17 13v7M13.5 16.5h7", 1.8f))
private val IC_GLOBE = ico(Pth("M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17z", 1.7f), Pth("M3.5 12h17M12 3.5c3 3 3 14 0 17M12 3.5c-3 3-3 14 0 17", 1.7f))
private val IC_TRANSLATE = ico(Pth("M4 6h9M8.5 4v2M6 6c.6 3.2 3 5.8 6.5 7M12 6c-.8 3.6-3.8 6.2-8 7.5M13 20l4-9 4 9M14.5 17h5", 1.8f))
private val IC_SHARE = ico(Pth("M12 15V4M8 8l4-4 4 4M5 12v7h14v-7", 1.8f))
private val IC_SPARK = ico(Pth("M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8zM18.5 15l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z"))
private val IC_VIDEO = ico(Pth("M5 6h9a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z", 1.8f), Pth("M16 10.5l5-3v9l-5-3z"))
private val IC_RADIO = ico(Cir(12f, 12f, 2f), Pth("M7.5 7.5a6.4 6.4 0 0 0 0 9M16.5 7.5a6.4 6.4 0 0 1 0 9M4.7 4.7a10.4 10.4 0 0 0 0 14.6M19.3 4.7a10.4 10.4 0 0 1 0 14.6", 1.7f))
private val IC_NEXT = ico(Pth("M3 6h12M3 11h8M3 16h8", 1.8f), Pth("M13 12l7 4-7 4z"))
private val IC_QADD = ico(Pth("M3 6h14M3 11h14M3 16h8M16 14v7M12.5 17.5h7", 1.8f))
private val IC_DL = ico(Pth("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", 1.8f), Pth("M12 7.5v8M8.5 12.5l3.5 3.5 3.5-3.5", 1.8f))
private val IC_BIN = ico(Pth("M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13M10 11v6M14 11v6", 1.8f))
private val IC_ALBUM = ico(Pth("M8 3.5h8a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2z", 1.8f), Pth("M9 3.5v6l3-1.5 3 1.5v-6", 1.5f))
private val IC_MIC = ico(Pth("M12 3a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-5 0v-5A2.5 2.5 0 0 1 12 3z", 1.8f), Pth("M6 11a6 6 0 0 0 12 0M12 17v4", 1.8f))
private val IC_INFO = ico(Pth("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z", 1.8f), Pth("M12 11v6", 2f), Cir(12f, 7.8f, 1.1f))
private val IC_TIMER = ico(Pth("M12 7v5l3 2M20 12a8 8 0 1 1-3-6.2", 1.8f))
private val IC_TUNE = ico(Pth("M4 7h9M17 7h3M4 12h3M11 12h9M4 17h11M19 17h1", 1.8f), Cir(15f, 7f, 2f), Cir(9f, 12f, 2f), Cir(17f, 17f, 2f))
private val IC_BUG = ico(Pth("M8 8h8v8a4 4 0 0 1-8 0zM9 6l1.5 2M15 6l-1.5 2M4 11h4M16 11h4M5 18l3-2M19 18l-3-2", 1.7f))
private val IC_PHONE = ico(Pth("M9.2 2.5h5.6a2.2 2.2 0 0 1 2.2 2.2v14.6a2.2 2.2 0 0 1-2.2 2.2H9.2A2.2 2.2 0 0 1 7 19.3V4.7a2.2 2.2 0 0 1 2.2-2.2z", 1.8f), Pth("M11 18.5h2", 1.8f))
private val IC_CAST = ico(Pth("M3 8V6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-6M3 12a9 9 0 0 1 9 9M3 16a5 5 0 0 1 5 5M3 20h.01", 1.8f))
private val IC_WAVE = ico(Pth("M5 10v4M8.5 7v10M12 4v16M15.5 8v8M19 10.5v3", 1.8f))
private val IC_CHECK = ico(Pth("M5 12.5l4.5 4.5L19 7", 2f))

private fun ln(t: Int, s: String) = Line(t.toFloat(), s)

fun buildDemoSongs(): List<Song> = listOf(
    Song("Neon Tide", "Aria Vale", "Neon Tide", false, 104, listOf(
        ln(8, "The city hums beneath my feet"), ln(14, "Every window holds a different sky"), ln(21, "I keep the radio on low"),
        ln(27, "So the night can’t hear me cry"), ln(35, "Ride the tide, ride the tide"), ln(41, "Neon rivers in my eyes"),
        ln(48, "Ride the tide, ride the tide"), ln(54, "Take me where the quiet lies"), ln(64, "Streetlights bending into gold"),
        ln(71, "Every story left half told"), ln(79, "I’ll be gone before the dawn"), ln(88, "But the tide keeps rolling on")
    ), renderCover(0, "Neon Tide", "Aria Vale")),
    Song("Paper Moons", "Ilan Moreau", "Paper Moons", true, 98, listOf(
        ln(8, "Cut me a moon from yesterday’s news"), ln(15, "Pin it to the ceiling of this room"), ln(22, "We were never built to last"),
        ln(29, "But we glowed like we were new"), ln(37, "Paper moons, paper moons"), ln(44, "Floating over empty streets"),
        ln(51, "Paper moons, paper moons"), ln(58, "Hum along to a broken beat"), ln(67, "Fold the night into a boat"),
        ln(74, "Let the quiet keep us afloat"), ln(82, "If the morning comes too soon"), ln(90, "Leave the light on, paper moon")
    ), renderCover(1, "Paper Moons", "Ilan Moreau")),
    Song("Slow Honey", "Mira & the Quiet Hours", "Sunday Spills", false, 110, listOf(
        ln(8, "Sunday spills across the floor"), ln(15, "You hum a song I don’t know yet"), ln(22, "Nothing here is asking for more"),
        ln(29, "Just the kind of day we won’t forget"), ln(37, "Slow honey, run it slow"), ln(44, "Let the afternoon unwind"),
        ln(51, "Slow honey, don’t let go"), ln(58, "Of this sweet and lazy time"), ln(68, "Coffee cooling on the sill"),
        ln(75, "Curtains breathing, world is still"), ln(84, "Stay a little, stay with me"), ln(93, "Sweet as slow as it can be")
    ), renderCover(2, "Slow Honey", "Mira & the Quiet Hours")),
    Song("Greenline", "Tomas Wren", "Greenline", false, 92, listOf(
        ln(8, "Follow the greenline home"), ln(14, "Past the factory and the bridge"), ln(21, "Every platform is a poem"),
        ln(27, "Written on a window ledge"), ln(34, "Greenline, take me out"), ln(40, "Where the city thins to hills"),
        ln(47, "Greenline, wash me out"), ln(53, "Of the noise and of the bills"), ln(62, "Wheels are singing, wheels are low"),
        ln(69, "Fields are turning gold and slow"), ln(76, "Whatever waits behind the glass"), ln(83, "I’m just glad to watch it pass")
    ), renderCover(3, "Greenline", "Tomas Wren"))
)

fun renderCover(kind: Int, title: String, artist: String, px: Int = 512): ImageBitmap {
    val bmp = ImageBitmap(px, px)
    val k = px / 720f
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(bmp), Size(px.toFloat(), px.toFloat())) {
        scale(k, k, Offset.Zero) {
            val full = Size(720f, 720f)
            val rnd = kotlin.random.Random(13 + kind * 97)
            fun grad(a: Long, b: Long) = Brush.verticalGradient(listOf(Color(a), Color(b)), 0f, 720f)
            when (kind) {
                0 -> {
                    drawRect(grad(0xFFFFB347, 0xFFC0262D), size = full)
                    drawCircle(Color(0xFFFFE3A3), 170f, Offset(360f, 330f))
                    var y = 360f
                    while (y < 720f) { drawRect(Color(120 / 255f, 10 / 255f, 40 / 255f, (.15f + (y - 360f) / 700f).coerceIn(0f, 1f)), Offset(0f, y), Size(720f, 18f)); y += 34f }
                    drawRect(Color(0xFF4A0A24), Offset(0f, 560f), Size(720f, 160f))
                }
                1 -> {
                    drawRect(grad(0xFF0B2A3A, 0xFF12767A), size = full)
                    repeat(90) { drawRect(Color.White.copy(alpha = rnd.nextFloat() * .8f), Offset(rnd.nextFloat() * 720f, rnd.nextFloat() * 500f), Size(3f, 3f)) }
                    drawCircle(Color(0xFFF4EFD8), 120f, Offset(430f, 260f))
                    drawCircle(Color(0xFF0F5560), 112f, Offset(470f, 235f))
                    val m = Path().apply {
                        moveTo(0f, 720f)
                        var x = 0f
                        while (x <= 720f) { lineTo(x, 520f + rnd.nextFloat() * 90f); x += 60f }
                        lineTo(720f, 720f); close()
                    }
                    drawPath(m, Color(0xFF06202B))
                }
                2 -> {
                    drawRect(grad(0xFF3B1458, 0xFFE0508F), size = full)
                    listOf(Triple(200f, 240f, 260f) to 0xFFFF9AB8, Triple(520f, 200f, 220f) to 0xFF8A4FD6, Triple(420f, 500f, 300f) to 0xFFFFB6A0, Triple(120f, 560f, 200f) to 0xFF5B2A9A)
                        .forEach { (p, c) ->
                            val ctr = Offset(p.first, p.second)
                            drawCircle(Brush.radialGradient(listOf(Color(c), Color.Transparent), center = ctr, radius = p.third), p.third, ctr)
                        }
                }
                else -> {
                    drawRect(grad(0xFFE8E26A, 0xFF1D8A4A), size = full)
                    for (n in 0..8) {
                        val r = 80f + n * 80f
                        drawArc(Color(10 / 255f, 70 / 255f, 40 / 255f, .2f + n * .08f), 180f, 90f, false, Offset(720f - r, 720f - r), Size(2 * r, 2 * r), style = Stroke(26f))
                    }
                    drawCircle(Color(0xFF0C3B26), 70f, Offset(190f, 200f))
                }
            }
        }
        val nc = drawContext.canvas.nativeCanvas
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 255, 255, 255); textSize = 54f * k; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        nc.drawText(title.uppercase(), px / 2f, 610f * k, p)
        p.textSize = 26f * k; p.typeface = Typeface.DEFAULT; p.color = android.graphics.Color.argb(190, 255, 255, 255)
        nc.drawText(artist.uppercase(), px / 2f, 652f * k, p)
    }
    return bmp
}
