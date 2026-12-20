package com.lxzrvi.xvox.nowplaying

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

internal val XvoxEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Geometry: pill 166x46 + 10dp gap. The card curve around the pill's round end is concentric:
 *  same centre as the pill cap, radius = pill radius (23) + gap (10) = 33. */
internal object XvoxDims {
    val PillW = 166.dp
    val PillH = 46.dp
    val NotchGap = 10.dp
    val NotchW = PillW + NotchGap
    val NotchH = PillH + NotchGap
    val ConcaveR = PillH / 2 + NotchGap
    val ConvexTopR = 16.dp
    val ConvexRightR = 32.dp
    val CardR = 32.dp
    val CoverGap = 24.dp
    val PagerPad = 12.dp
}

// ---------------------------------------------------------------- models

@Immutable
data class XvoxTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val source: String = "",
    /** your own object (Song / MediaItem) - handed back to the artwork slot */
    val tag: Any? = null
)

@Immutable
data class XvoxLyricLine(val timeMs: Long, val text: String)

enum class XvoxPlayback { Pause, Play, Stop }
enum class XvoxLyricsSource { Offline, Online, File }

/** One mutable state object: only the composables that read a field recompose. */
@Stable
class XvoxPlayerState {
    var queue by mutableStateOf<List<XvoxTrack>>(emptyList())
    var currentIndex by mutableIntStateOf(0)
    var previousIndex by mutableIntStateOf(-1)
    var nextIndex by mutableIntStateOf(-1)
    var playback by mutableStateOf(XvoxPlayback.Pause)
    var positionMs by mutableLongStateOf(0L)
    var volume by mutableFloatStateOf(0.6f)
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(false)
    val current: XvoxTrack? get() = queue.getOrNull(currentIndex)
}

@Immutable
class XvoxPlayerActions(
    val setPlayback: (XvoxPlayback) -> Unit = {},
    val next: () -> Unit = {},
    val previous: () -> Unit = {},
    val seekTo: (Long) -> Unit = {},
    val setVolume: (Float) -> Unit = {},
    val toggleShuffle: () -> Unit = {},
    val toggleRepeat: () -> Unit = {},
    val playIndex: (Int) -> Unit = {},
    val moveQueueItem: (from: Int, to: Int) -> Unit = { _, _ -> }
)

// ---------------------------------------------------------------- palette

@Immutable
data class XvoxPalette(val a: Color, val b: Color, val c: Color, val blend: Color)

/** Default colours from a hash of the id. Plug your own (e.g. rememberSongCardColor) through the `palette` param. */
fun xvoxHashPalette(track: XvoxTrack): XvoxPalette {
    val hue = ((track.id.hashCode() and 0x7fffffff) % 360).toFloat()
    return XvoxPalette(
        Color.hsl(hue, 0.85f, 0.62f),
        Color.hsl((hue + 40f) % 360f, 0.72f, 0.48f),
        Color.hsl((hue + 95f) % 360f, 0.62f, 0.38f),
        Color.hsl(hue, 0.45f, 0.22f)
    )
}

// ---------------------------------------------------------------- colours

@Immutable
class XvoxColors(
    val dark: Boolean,
    val outer: Color,
    val glass: Color,
    val pillActive: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val transportBg: Color,
    val transportActive: Color,
    val handle: Color,
    val row: Color,
    val rowActive: Color
)

internal fun xvoxColors(dark: Boolean): XvoxColors =
    if (dark) XvoxColors(
        true, Color(0xFF0D0E13), Color(0x9E0E0F14), Color(0x38FFFFFF), Color.White, Color(0xBDFFFFFF),
        Color(0x47FFFFFF), Color(0x8FFFFFFF), Color(0xFF090A0E), Color(0xC7B4B8C4), Color(0x14FFFFFF), Color(0x2EFFFFFF)
    ) else XvoxColors(
        false, Color(0xFFEEF0F5), Color(0x9EFFFFFF), Color(0x240F1016), Color(0xFF0D0E13), Color(0xB80D0E13),
        Color(0x380D0E13), Color(0x2E0D0E13), Color(0xFF0D0E13), Color(0xB85A606E), Color(0x0F0D0E13), Color(0x210D0E13)
    )

internal val LocalXvoxColors = staticCompositionLocalOf { xvoxColors(true) }

internal fun formatMs(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

// ---------------------------------------------------------------- layout-phase helpers (no recomposition per animation frame)

internal fun Modifier.exactHeight(px: () -> Int): Modifier = layout { measurable, constraints ->
    val h = constraints.constrainHeight(px().coerceAtLeast(0))
    val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
    layout(p.width, h) { p.placeRelative(0, 0) }
}

internal fun Modifier.dynamicPadding(
    start: () -> Int = { 0 },
    top: () -> Int = { 0 },
    end: () -> Int = { 0 },
    bottom: () -> Int = { 0 }
): Modifier = layout { measurable, constraints ->
    val s = start(); val t = top(); val e = end(); val b = bottom()
    val p = measurable.measure(constraints.offset(-(s + e), -(t + b)))
    layout(constraints.constrainWidth(p.width + s + e), constraints.constrainHeight(p.height + t + b)) {
        p.placeRelative(s, t)
    }
}
