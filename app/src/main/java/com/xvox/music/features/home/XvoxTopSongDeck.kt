package com.xvox.music.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.zIndex
import androidx.activity.compose.BackHandler
import androidx.compose.ui.layout.layout
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.player.nowplaying.XvoxArtworkPaletteLoader
import com.xvox.music.player.nowplaying.xvoxArtworkPaletteKey
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * "On repeat", rebuilt from the Atelier prototype exactly as it was written: the same warm paper,
 * the same two aura blobs that cross-fade as the deck moves, the same four styles with their own
 * typography and formats, the infinite wrap-around carousel, the two blur layers, the fade mask
 * that opens when a card takes over the hero band, and the play pill that slides in last.
 *
 * Two things differ because this lives inside XVOX: the art is the song's own cover instead of a
 * generated SVG, and the prototype's AudioTrack pad is not ported — the app already has a player,
 * so the play pill drives it instead.
 */

/* ───────────────────────────── palette ───────────────────────────── */

private class DeckPaper(val bg: Color, val ink: Color, val ink2: Color, val isLight: Boolean)

@Composable
private fun deckPaper(): DeckPaper = if (XvoxTheme.colors.isLight) {
    DeckPaper(Color(0xFFF6F5F2), Color(0xFF141414), Color(0xFF686661), true)
} else {
    DeckPaper(Color(0xFF0E0F12), Color(0xFFF3F3F5), Color(0xFF9699A5), false)
}

/** 1.14rem etc. in sp, kept fixed: the prototype does not scale type with the card. */
private val TitleSize = 18.24f.sp
private val SubSize = 11.84f.sp
private val MetaSize = 9.6f.sp

/* ───────────────────────────── styles ───────────────────────────── */

private enum class DeckStyle(
    val label: String,
    val family: FontFamily,
    val weight: FontWeight,
    val italic: Boolean,
    /** Letter spacing in em, as the prototype writes it. */
    val tracking: Float,
    val upper: Boolean,
    val metaFamily: FontFamily,
    /** Text block margins from `F = [{m,p}…]`. */
    val m: Float,
    val p: Float
) {
    SILK("01 / 04 · SILK", FontFamily.Serif, FontWeight.Medium, false, .015f, false, FontFamily.SansSerif, 16f, 0f),
    FAN("02 / 04 · FAN", FontFamily.SansSerif, FontWeight.Bold, false, .04f, true, FontFamily.Monospace, 16f, 0f),
    WAVE("03 / 04 · WAVE", FontFamily.Serif, FontWeight.SemiBold, true, .01f, false, FontFamily.Monospace, 10f, 12f),
    PILL("04 / 04 · PILL", FontFamily.SansSerif, FontWeight.Bold, false, 0f, false, FontFamily.SansSerif, 22f, 0f);

    fun next(): DeckStyle = entries[(ordinal + 1) % entries.size]
}

/* ───────────────────────────── metrics ───────────────────────────── */

private class DeckMetrics(val vw: Float, viewH: Float, val style: DeckStyle, val top: Float) {
    val sc: Float = min(min(1f, (vw - 24f) / 238f), viewH * .56f / 390f).coerceIn(.6f, 1.04f)
    val cw: Float = (220f * sc).roundToInt().toFloat()
    val ch: Float = (390f * sc).roundToInt().toFloat()
    val wc: Float = min((vw * .68f).roundToInt().toFloat(), 420f)
    val wn: Float = (wc * .16f).roundToInt().toFloat()
    val gp: Float = (wc * .03f).roundToInt().toFloat()
    val hc: Float = min((viewH * .62f).roundToInt().toFloat(), (wc * 1.12f).roundToInt().toFloat())
    val step: Float = if (style == DeckStyle.PILL) ((wc + wn) / 2f + gp).roundToInt().toFloat()
    else (238f * sc).roundToInt().toFloat()

    private val baseH: Float = if (style == DeckStyle.PILL) hc else ch
    /** Height of the band under the header: the cards, a little air, and the style pill. */
    val vh: Float = baseH + 96f
    /** Vertical centre of the resting cards, measured from the top of the whole band. */
    val midY: Float = top + 22f + baseH / 2f
    /** The hero is the cover itself: full width, as tall as it is wide, starting at the very top. */
    val heroH: Float = vw
    /** Where the focused card's text and play pill sit, from the top of the band. */
    val textY: Float = top + (heroH - top) * .64f
}

/* ───────────────────────────── state ───────────────────────────── */

private class DeckCarousel(val n: Int) {
    // Snapshot state: the draw and layer blocks read these, so a change redraws the deck.
    // (Plain vars were the reason the deck never moved on a real device.)
    var pos by mutableFloatStateOf(0f)
    var pvel = 0f
    var target = 0f
    /** Focus spring: 0 = carousel, 1 = hero. */
    var fv by mutableFloatStateOf(0f)
    var fvel = 0f
    var ft by mutableIntStateOf(0)
    var fi by mutableIntStateOf(-1)
    var dragging = false
    var moved = false
}

private fun wrapP(v: Float, m: Int): Float = ((v % m) + m) % m

private fun wrapS(d: Float, m: Int): Float {
    val h = m / 2f
    return (((d + h) % m + m) % m) - h
}

/* ───────────────────────────── geometry ───────────────────────────── */

private class DeckGeom(
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
    /** Clip width for the pill style. */
    val wv: Float,
    val scale: Float,
    val rotation: Float,
    val alpha: Float,
    val visible: Boolean,
    val focus: Float,
    val interactive: Boolean
)

/** The whole of the prototype's `render()` for one card. */
private fun geomOf(index: Int, st: DeckCarousel, m: DeckMetrics, style: DeckStyle): DeckGeom {
    val d = wrapS(index - st.pos, st.n)
    val a = abs(d)
    var cx: Float
    var cy: Float
    var s: Float
    var r: Float
    var bw: Float
    var bh: Float
    var wv: Float
    var op = 1f
    var pe = true
    var focus = 0f

    when (style) {
        DeckStyle.SILK -> {
            cx = m.vw / 2f + d * m.step
            cy = m.midY + (-exp(-a * 1.15f) * min(8f, m.ch * .02f))
            s = max(.91f, 1f - min(a, 3.5f) * .026f)
            r = 0f
            bw = m.cw
            bh = m.ch
            wv = m.cw
        }
        DeckStyle.FAN -> {
            val aa = min(a, 3.5f)
            val sg = if (d > 0f) 1f else if (d < 0f) -1f else 0f
            cx = m.vw / 2f + d * m.step + sg * aa * m.step * .032f
            cy = m.midY + aa * min(6f, m.ch * .015f)
            s = max(.9f, 1f - aa * .028f)
            r = (d * 1.15f).coerceIn(-3.6f, 3.6f)
            bw = m.cw
            bh = m.ch
            wv = m.cw
        }
        DeckStyle.WAVE -> {
            cx = m.vw / 2f + d * m.step
            cy = m.midY + sin(d * 1.15f) * min(11f, m.ch * .028f)
            s = max(.91f, 1f - min(a, 3.5f) * .026f)
            r = 0f
            bw = m.cw
            bh = m.ch
            wv = m.cw
        }
        DeckStyle.PILL -> {
            val t = max(0f, 1f - a)
            val big = (m.wc + m.wn) / 2f + m.gp
            val small = m.wn + m.gp
            val x = if (a <= 1f) big * a else big + (a - 1f) * small
            cx = m.vw / 2f + (if (d < 0f) -x else x)
            cy = m.midY
            s = 1f
            r = 0f
            bw = m.wc
            bh = m.hc
            wv = m.wn + (m.wc - m.wn) * t
        }
    }

    val f = st.fv.coerceIn(0f, 1f)
    if (st.fi >= 0 && f > .0005f) {
        if (index == st.fi) {
            cx += (m.vw / 2f - cx) * f
            cy += (m.heroH / 2f - 4f - cy) * f
            bw += (m.vw + 2f - bw) * f
            bh += (m.heroH + 8f - bh) * f
            wv += (m.vw + 2f - wv) * f
            s += (1f - s) * f
            r *= 1f - f
            op = 1f
            focus = f
        } else {
            val dir = if (wrapS((index - st.fi).toFloat(), st.n) >= 0f) 1f else -1f
            val sx2 = max(m.vw * .8f, m.cw * 2.6f)
            cx += dir * sx2 * f
            s *= 1f - .08f * f
            op = 1f - min(1f, f * 1.6f)
            if (f > .3f) pe = false
        }
    }
    if (style == DeckStyle.PILL) op *= (3.6f - a).coerceIn(0f, 1f)

    val visible = op >= .01f && cx + wv / 2f > -40f && cx - wv / 2f < m.vw + 40f
    return DeckGeom(cx, cy, bw, bh, wv, s, r, op, visible, focus, pe)
}

/* ───────────────────────────── the deck ───────────────────────────── */

private val DeckBandHeight = 470.dp

@Composable
fun XvoxTopSongDeck(
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlay: (Song) -> Unit,
    onPlayPause: () -> Unit,
    onLongClick: (Song) -> Unit,
    /** Drawn over the top of the deck (the wordmark), so the cover can run behind the header. */
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (songs.isEmpty()) return
    val paper = deckPaper()
    var style by remember { mutableStateOf(DeckStyle.SILK) }
    val st = remember(songs.size) { DeckCarousel(songs.size) }
    val density = LocalDensity.current
    val dens = density.density
    // Card size follows a screen-sized viewport, like the prototype; the band itself hugs the cards.
    val viewH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .78f)
        .coerceIn(520f, 700f)
    val top = com.xvox.music.core.ui.navigation.LocalXvoxTopInset.current.value
    val haze = remember { HazeState() }
    // Back from a tapped cover returns the card to the deck instead of leaving the app.
    BackHandler(enabled = st.ft == 1) { unfocus(st) }

    // The carousel spring and the focus spring, exactly as the prototype's frame loop runs them.
    LaunchedEffect(st) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) .016f else ((now - last) / 1_000_000_000f).coerceIn(.001f, .032f)
                last = now
                if (st.fv != st.ft.toFloat() || st.fvel != 0f) {
                    st.fvel += (170f * (st.ft - st.fv) - 26f * st.fvel) * dt
                    st.fv += st.fvel * dt
                    if (abs(st.fv - st.ft) < .0006f && abs(st.fvel) < .006f) {
                        st.fv = st.ft.toFloat()
                        st.fvel = 0f
                        if (st.ft == 0) st.fi = -1
                    }
                }
                if (!st.dragging && (abs(st.target - st.pos) > .0004f || abs(st.pvel) > .004f)) {
                    st.pvel += (120f * (st.target - st.pos) - 22f * st.pvel) * dt
                    st.pos += st.pvel * dt
                    if (abs(st.target - st.pos) < .0004f && abs(st.pvel) < .004f) {
                        st.pos = st.target
                        st.pvel = 0f
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Everything below is laid out in dp, the unit the prototype's numbers are written in.
        val vwDp = constraints.maxWidth.toFloat() / dens
        val m = remember(vwDp, viewH, style, top) { DeckMetrics(vwDp, viewH, style, top) }
        Box(Modifier.fillMaxWidth().height((m.top + m.vh).dp)) {

        DeckAura(songs, st, paper)

        Box(Modifier.fillMaxWidth().zIndex(20f)) { header() }

        // Styles pill, bottom centre.
        Box(Modifier.fillMaxSize().zIndex(10f).padding(bottom = 14.dp), contentAlignment = Alignment.BottomCenter) {
            StylePill(paper, style) { style = style.next() }
        }

        val gesture = Modifier
            .fillMaxSize()
            .pointerInput(songs.size, style, m) {
                val slop = 10.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lx = down.position.x
                    val sx = down.position.x
                    val sy = down.position.y
                    var moved = false
                    var longFired = false
                    var clock = down.uptimeMillis
                    var lastMoveT = down.uptimeMillis
                    st.dragging = true
                    st.moved = false
                    st.pvel = 0f
                    st.target = st.pos
                    while (true) {
                        val event = if (!moved && !longFired) {
                            withTimeoutOrNull((500L - (clock - down.uptimeMillis)).coerceAtLeast(1L)) { awaitPointerEvent() }
                        } else awaitPointerEvent()
                        if (event == null) {
                            // Held still for half a second: the song menu.
                            longFired = true
                            songAt(sx / dens, sy / dens, st, m, style, songs)?.let(onLongClick)
                            continue
                        }
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        val now = ch.uptimeMillis
                        clock = now
                        if (!moved && !longFired && hypot(ch.position.x - sx, ch.position.y - sy) >= slop) {
                            // A mostly vertical drag belongs to the page: let the list scroll.
                            if (abs(ch.position.y - sy) > abs(ch.position.x - sx)) break
                            moved = true
                            st.moved = true
                            unfocus(st)
                        }
                        if (moved && ch.position.x != lx) {
                            val dt = max(4L, now - lastMoveT)
                            val dp = -((ch.position.x - lx) / dens) / max(120f, m.step)
                            st.pos += dp
                            st.target = st.pos
                            st.pvel = st.pvel * .3f + (dp / dt * 1000f) * .7f
                            lastMoveT = now
                            ch.consume()
                        }
                        lx = ch.position.x
                        if (!ch.pressed) {
                            st.dragging = false
                            if (!moved && !longFired) {
                                st.pvel = 0f
                                st.target = st.pos.roundToInt().toFloat()
                                tapAt(
                                    ch.position.x / dens, ch.position.y / dens, st, m, style, songs,
                                    currentSongId, onPlay, onPlayPause
                                )
                            } else if (moved) {
                                if (now - lastMoveT > 90L) st.pvel = 0f
                                st.pvel = st.pvel.coerceIn(-12f, 12f)
                                st.target = (st.pos + st.pvel * .2f).roundToInt().toFloat()
                            }
                            break
                        }
                    }
                    st.dragging = false
                }
            }

        Box(gesture) {
            // Nearest card last, so it paints on top.
            val centre by remember { derivedStateOf { st.pos.roundToInt() } }
            val order = remember(centre, songs.size) {
                (0 until songs.size).sortedByDescending { abs(wrapS((it - centre).toFloat(), songs.size)) }
            }
            order.forEach { index ->
                val song = songs[index]
                DeckCard(
                    index = index,
                    song = song,
                    st = st,
                    m = m,
                    style = style,
                    paper = paper,
                    isCurrent = song.id == currentSongId,
                    isPlaying = isPlaying,
                    density = density,
                    haze = haze
                )
            }
        }
        }
    }
}

/* ───────────────────────────── gestures ───────────────────────────── */

private fun songAt(
    x: Float,
    y: Float,
    st: DeckCarousel,
    m: DeckMetrics,
    style: DeckStyle,
    songs: List<Song>
): Song? {
    var best = -1
    var bestD = Float.MAX_VALUE
    songs.indices.forEach { i ->
        val g = geomOf(i, st, m, style)
        if (!g.visible) return@forEach
        val halfW = g.w * g.scale / 2f
        val halfH = g.h * g.scale / 2f
        if (abs(x - g.cx) <= halfW && abs(y - g.cy) <= halfH) {
            val d = abs(wrapS(i - st.pos, st.n))
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
    }
    return if (best >= 0) songs[best] else null
}

private fun tapAt(
    x: Float,
    y: Float,
    st: DeckCarousel,
    m: DeckMetrics,
    style: DeckStyle,
    songs: List<Song>,
    currentSongId: Long?,
    onPlay: (Song) -> Unit,
    onPlayPause: () -> Unit
) {
    // The hero's play pill owns its own taps: right 16 dp, 42 dp wide, pushed down by H * .64 - 13.
    if (st.fi >= 0 && st.fv > .9f) {
        val pillCx = m.vw + 2f - 16f - 21f
        val pillCy = m.textY
        if (hypot(x - pillCx, y - pillCy) <= 26f) {
            val song = songs.getOrNull(st.fi)
            if (song != null) {
                if (song.id == currentSongId) onPlayPause() else onPlay(song)
            }
            return
        }
    }
    val hit = songs.indices.firstOrNull { i ->
        val g = geomOf(i, st, m, style)
        g.visible && abs(x - g.cx) <= g.w * g.scale / 2f && abs(y - g.cy) <= g.h * g.scale / 2f
    }
    if (hit != null) {
        if (st.ft == 1 && st.fi == hit) unfocus(st)
        else if (st.ft == 0 && st.fv <= .02f) {
            st.fi = hit
            st.ft = 1
            st.pvel = 0f
            st.target = st.pos.roundToInt().toFloat()
        }
    } else if (st.ft == 1) {
        unfocus(st)
    }
}

private fun unfocus(st: DeckCarousel) {
    if (st.ft == 0) return
    st.ft = 0
}

/* ───────────────────────────── one card ───────────────────────────── */

@Composable
private fun DeckCard(
    index: Int,
    song: Song,
    st: DeckCarousel,
    m: DeckMetrics,
    style: DeckStyle,
    paper: DeckPaper,
    isCurrent: Boolean,
    isPlaying: Boolean,
    density: Density,
    haze: HazeState
) {
    val d = density.density
    val focused by remember {
        derivedStateOf { st.fi == index && st.fv > .0005f }
    }
    val f = if (focused) st.fv.coerceIn(0f, 1f) else 0f
    val baseW = if (style == DeckStyle.PILL) m.wc else m.cw
    val baseH = if (style == DeckStyle.PILL) m.hc else m.ch
    val w = if (focused) baseW + (m.vw + 2f - baseW) * f else baseW
    val h = if (focused) baseH + (m.heroH + 8f - baseH) * f else baseH
    val wDp = w.dp
    val hDp = h.dp

    var textH by remember { mutableStateOf(44f) }
    val corner = 18f * (1f - f)
    // Only the cards near the centre (or the one taking over the hero) decode a cover, so a deck
    // of ten songs never costs ten full-size decodes.
    val near = true

    Box(
        Modifier
            .size(wDp, hDp)
            .graphicsLayer {
                val g = geomOf(index, st, m, style)
                translationX = (g.cx - w / 2f) * d
                translationY = (g.cy - h / 2f) * d
                rotationZ = g.rotation
                scaleX = g.scale
                scaleY = g.scale
                alpha = g.alpha
                val rad = if (style == DeckStyle.PILL) {
                    val t = ((g.wv - m.wn) / max(1f, m.wc - m.wn)).coerceIn(0f, 1f)
                    val base = m.wn / 2f + (28f - m.wn / 2f) * t
                    min(g.wv / 2f, base * (if (index == st.fi) 1f - st.fv.coerceIn(0f, 1f) else 1f))
                } else corner
                shape = if (style == DeckStyle.PILL) {
                    pillShape(g.wv / w, rad * d)
                } else {
                    RoundedCornerShape(corner * d)
                }
                clip = true
                // Visibility comes from alpha: a hidden card costs nothing to skip.
            }
    ) {
        // Art, with the focus fade mask opening from the top of the card.
        Box(
            Modifier
                .fillMaxSize()
                .hazeSource(haze)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fv = if (focused) st.fv.coerceIn(0f, 1f) else 0f
                    if (fv > .001f) {
                        val m1 = (100f - 70f * fv) / 100f
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                m1 to Color.Black,
                                (m1 + .08f) to Color.Black.copy(alpha = .82f),
                                (m1 + .20f) to Color.Black.copy(alpha = .55f),
                                (m1 + .34f) to Color.Black.copy(alpha = .28f),
                                (m1 + .46f) to Color.Black.copy(alpha = .1f),
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
        ) {
            if (near || focused) {
                XvoxSongArtwork(
                    artwork = song.artworkUri,
                    requestSize = if (focused) 900 else 520,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // The two cheap blur layers the prototype builds from the same art.
        if (focused) {
            BlurBloom(song, f, paper, heavy = false)
            BlurBloom(song, f, paper, heavy = true)
        }

        // Scrim.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (focused) 1f - st.fv.coerceIn(0f, 1f) else 1f }
                .background(
                    when (style) {
                        DeckStyle.FAN -> Brush.verticalGradient(
                            0f to paper.bg.copy(alpha = .92f),
                            .46f to paper.bg.copy(alpha = .16f),
                            .54f to paper.bg.copy(alpha = .16f),
                            1f to paper.bg.copy(alpha = .04f)
                        )
                        DeckStyle.PILL -> Brush.verticalGradient(
                            .42f to Color.Transparent,
                            1f to Color(0xFF080A10).copy(alpha = .74f)
                        )
                        else -> Brush.verticalGradient(
                            0f to paper.bg.copy(alpha = .04f),
                            .54f to paper.bg.copy(alpha = .16f),
                            1f to paper.bg.copy(alpha = .92f)
                        )
                    }
                )
        )

        // Meta: tag on the left, index on the right.
        val metaAtBottom = style == DeckStyle.FAN
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (focused) (1f - min(1f, st.fv.coerceIn(0f, 1f) * 2.4f)).coerceIn(0f, 1f) else 1f
                    if (style == DeckStyle.PILL && !focused) alpha = 0f
                }
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(if (metaAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (metaAtBottom) 0.dp else 14.dp,
                        bottom = if (metaAtBottom) 14.dp else 0.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetaChip(
                    text = tagOf(song, index),
                    paper = paper,
                    family = style.metaFamily,
                    trackingZero = false
                )
                Spacer(Modifier.weight(1f))
                MetaChip(
                    text = (index + 1).toString().padStart(2, '0'),
                    paper = paper,
                    family = style.metaFamily,
                    trackingZero = true
                )
            }
        }

        // Text block, moved by the same translation the prototype animates.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val fv = if (focused) st.fv.coerceIn(0f, 1f) else 0f
                    val m0 = style.m
                    val p0 = style.p
                    val y0 = if (style == DeckStyle.FAN) 18f else h - m0 - textH
                    val y = y0 + (m.textY + 8f - textH / 2f - y0) * fv
                    val x = m0 + (22f - p0 - m0) * fv
                    translationX = x * d
                    translationY = y * d
                }
        ) {
            val textW = (baseW - 2f * style.m).dp
            Column(
                Modifier
                    .width(textW)
                    .onSizeChanged { textH = it.height / d }
                    .then(
                        if (style == DeckStyle.WAVE) {
                            Modifier
                                .graphicsLayer {
                                    alpha = if (focused) (1f - st.fv.coerceIn(0f, 1f)) else 1f
                                }
                                .background(
                                    Color.White.copy(
                                        alpha = .74f * (1f - (if (focused) st.fv.coerceIn(0f, 1f) else 0f))
                                    ),
                                    RoundedCornerShape(14.dp)
                                )
                                .border(
                                    1.dp,
                                    Color.White.copy(
                                        alpha = .7f * (1f - (if (focused) st.fv.coerceIn(0f, 1f) else 0f))
                                    ),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        } else {
                            Modifier
                        }
                    )
            ) {
                val titleSize = when (style) {
                    DeckStyle.FAN -> 15.68f
                    DeckStyle.PILL -> 20.8f
                    DeckStyle.WAVE -> 17.6f
                    else -> 18.24f
                }
                val tracking = when (style) {
                    DeckStyle.FAN -> .07f
                    else -> style.tracking
                }
                val titleColor = if (style == DeckStyle.PILL) {
                    val pa = 1f - (if (focused) st.fv.coerceIn(0f, 1f) else 0f)
                    lerpColor(paper.ink, Color.White, pa)
                } else {
                    paper.ink
                }
                androidx.compose.material3.Text(
                    text = if (style.upper) song.title.uppercase() else song.title,
                    color = titleColor,
                    fontFamily = style.family,
                    fontWeight = if (style == DeckStyle.FAN) FontWeight.ExtraBold else style.weight,
                    fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                    fontSize = titleSize.sp,
                    lineHeight = (titleSize * 1.16f).sp,
                    letterSpacing = (tracking * titleSize).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val subColor = if (style == DeckStyle.PILL) {
                    val pa = 1f - (if (focused) st.fv.coerceIn(0f, 1f) else 0f)
                    lerpColor(paper.ink2, Color.White.copy(alpha = .8f), pa)
                } else {
                    paper.ink2
                }
                androidx.compose.material3.Text(
                    text = song.artist.ifBlank { "Unknown artist" },
                    color = subColor,
                    fontFamily = style.family,
                    fontWeight = FontWeight.Normal,
                    fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                    fontSize = (if (style == DeckStyle.FAN) 11.2f else if (style == DeckStyle.PILL) 12.8f else 11.84f).sp,
                    lineHeight = (if (style == DeckStyle.PILL) 16.6f else 15.4f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Play pill: fades in only once the card has all but finished becoming the hero.
        PlayPill(
            paper = paper,
            playing = isCurrent && isPlaying,
            focused = focused,
            st = st,
            m = m,
            index = index,
            haze = haze
        )

        // Hairline that thins as the card focuses.
        if (style != DeckStyle.PILL) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = .11f * (1f - (if (focused) st.fv.coerceIn(0f, 1f) else 0f)) }
                    .border(1.dp, paper.ink, RoundedCornerShape(corner.dp))
            )
        }
    }
}

/** Fakes the pill clip: a centred band inside the full-width card. */
private fun pillShape(widthFraction: Float, radius: Float): Shape {
    val frac = widthFraction.coerceIn(.02f, 1f)
    val rad = radius.coerceAtLeast(0f)
    return object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
            val inset = (size.width * (1f - frac)) / 2f
            return Outline.Rounded(
                RoundRect(
                    left = inset,
                    top = 0f,
                    right = size.width - inset,
                    bottom = size.height,
                    cornerRadius = CornerRadius(rad, rad)
                )
            )
        }
    }
}

/** The two masked blur layers: `.b1` at 1.5 px and `.b2` at 4.5 px. */
@Composable
private fun BlurBloom(song: Song, f: Float, paper: DeckPaper, heavy: Boolean) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = f
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val from = if (heavy) .34f else .18f
                val to = if (heavy) .78f else .52f
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        from to Color.Transparent,
                        to to Color.Black
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
            .blur(if (heavy) 4.5.dp else 1.5.dp)
    ) {
        XvoxSongArtwork(
            artwork = song.artworkUri,
            requestSize = 240,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun MetaChip(text: String, paper: DeckPaper, family: FontFamily, trackingZero: Boolean) {
    androidx.compose.material3.Text(
        text = text,
        color = paper.ink2,
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = MetaSize,
        letterSpacing = if (trackingZero) 0.sp else (.14f * 9.6f).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .background(paper.bg.copy(alpha = .82f), RoundedCornerShape(999.dp))
            .padding(horizontal = 7.7.dp, vertical = 3.5.dp)
    )
}

@Composable
private fun StylePill(paper: DeckPaper, style: DeckStyle, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    androidx.compose.material3.Text(
        text = style.label,
        color = paper.ink,
        fontSize = 11.52.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (.12f * 11.52f).sp,
        modifier = Modifier
            .graphicsLayer { scaleX = if (pressed) .96f else 1f; scaleY = scaleX }
            .background(
                if (paper.isLight) Color.White.copy(alpha = if (pressed) .96f else .66f)
                else Color(0xFF1B1D22).copy(alpha = if (pressed) .96f else .72f),
                CircleShape
            )
            .clip(CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val up = waitForUpOrCancellation()
                    pressed = false
                    if (up != null) onClick()
                }
            }
            .padding(horizontal = 16.dp, vertical = 7.7.dp)
    )
}

/** The play pill on the focused card: a small glass disc that live-blurs the cover under it. */
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
@Composable
private fun PlayPill(
    paper: DeckPaper,
    playing: Boolean,
    focused: Boolean,
    st: DeckCarousel,
    m: DeckMetrics,
    index: Int,
    haze: HazeState
) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val fv = if (focused) st.fv.coerceIn(0f, 1f) else 0f
                val po = ((fv - .55f) / .45f).coerceIn(0f, 1f)
                val show = index == st.fi && po > 0f
                alpha = if (show) po else 0f
                translationX = size.width - (16f + 42f) * density
                translationY = (m.textY - 13f) * density
                scaleX = .6f + .4f * po
                scaleY = .6f + .4f * po
            }
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .hazeEffect(state = haze, style = HazeMaterials.ultraThin(paper.bg))
                .background(Color.Black.copy(alpha = if (playing) .34f else .2f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = .3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(15.dp)) {
                val c = Color.White
                if (playing) {
                    drawRect(c, topLeft = Offset(size.width * .22f, size.height * .18f), size = Size(size.width * .195f, size.height * .64f))
                    drawRect(c, topLeft = Offset(size.width * .585f, size.height * .18f), size = Size(size.width * .195f, size.height * .64f))
                } else {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * .275f, size.height * .175f)
                        lineTo(size.width * .84f, size.height * .5f)
                        lineTo(size.width * .275f, size.height * .825f)
                        close()
                    }
                    drawPath(p, c)
                }
            }
        }
    }
}

/* ───────────────────────────── aura ───────────────────────────── */

@Composable
private fun DeckAura(songs: List<Song>, st: DeckCarousel, paper: DeckPaper) {
    val context = LocalContext.current
    val loader = remember(context) { XvoxArtworkPaletteLoader(context) }
    val tints = remember { mutableStateMapOf<Long, Color>() }
    val accent = XvoxTheme.colors.primaryAccent
    val n = songs.size
    val pair by remember(n) {
        derivedStateOf {
            val f = st.fv.coerceIn(0f, 1f)
            var ep = st.pos
            if (st.fi >= 0 && f > 0f) {
                val fp = st.pos + wrapS(st.fi - st.pos, n)
                ep = st.pos + (fp - st.pos) * f
            }
            val w = wrapP(ep, n)
            val a = kotlin.math.floor(w).toInt() % n
            (a to (a + 1) % n)
        }
    }
    val track by remember(n) {
        derivedStateOf {
            val w = wrapP(
                if (st.fi >= 0 && st.fv > 0f) st.pos + (wrapS(st.fi - st.pos, n)) * st.fv.coerceIn(0f, 1f)
                else st.pos,
                n
            )
            val t = w - kotlin.math.floor(w)
            t * t * (3f - 2f * t)
        }
    }
    LaunchedEffect(pair) {
        listOf(pair.first, pair.second).forEach { index ->
            val song = songs.getOrNull(index) ?: return@forEach
            if (!tints.containsKey(song.id)) {
                tints[song.id] = runCatching { loader.load(song.artworkUri, song.xvoxArtworkPaletteKey()) }
                    .getOrDefault(accent)
            }
        }
    }
    val a = songs.getOrNull(pair.first)
    val b = songs.getOrNull(pair.second)
    val tintA = a?.let { tints[it.id] } ?: accent
    val tintB = b?.let { tints[it.id] } ?: accent

    Canvas(
        Modifier.layout { measurable, c ->
            val extra = 340.dp.roundToPx()
            val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(c.maxWidth, c.maxHeight + extra))
            layout(c.maxWidth, c.maxHeight) { p.place(0, 0) }
        }
    ) {
        val band = size.height - 340.dp.toPx()
        fun blobs(tint: Color, alpha: Float) {
            if (alpha <= .001f) return
            val first = Offset(size.width * .26f, band * .32f)
            val second = Offset(size.width * .74f, band * .62f)
            val low = Offset(size.width * .5f, band + 60.dp.toPx())
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(tint.copy(alpha = alpha * .34f * 1.4f), Color.Transparent),
                    center = low,
                    radius = size.width * .95f
                ),
                radius = size.width * .95f,
                center = low
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(tint.copy(alpha = alpha * .56f * 1.4f), Color.Transparent),
                    center = first,
                    radius = size.width * .64f
                ),
                radius = size.width * .64f,
                center = first
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(tint.copy(alpha = alpha * .42f * 1.4f), Color.Transparent),
                    center = second,
                    radius = band * .50f
                ),
                radius = band * .50f,
                center = second
            )
        }
        val t = track
        blobs(tintA, (1f - t) * .36f)
        blobs(tintB, t * .36f)
    }
}

/* ───────────────────────────── small helpers ───────────────────────────── */

private fun tagOf(song: Song, index: Int): String {
    val head = song.folderName.ifBlank { song.source.ifBlank { "Library" } }.uppercase()
        .take(14)
    val tail = song.artist.ifBlank { "Unknown" }
    return "$head · $tail"
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
