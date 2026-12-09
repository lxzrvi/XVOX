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
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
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

private val ICON_ACCOUNT = matIcon("account", "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zM7.35 18.5C8.66 17.56 10.26 17 12 17s3.34.56 4.65 1.5c-1.31.94-2.91 1.5-4.65 1.5s-3.34-.56-4.65-1.5zm10.79-1.38C16.45 15.8 14.32 15 12 15s-4.45.8-6.14 2.12C4.7 15.73 4 13.95 4 12c0-4.42 3.58-8 8-8s8 3.58 8 8c0 1.95-.7 3.73-1.86 5.12zM12 6c-1.93 0-3.5 1.57-3.5 3.5S10.07 13 12 13s3.5-1.57 3.5-3.5S13.93 6 12 6zm0 5c-.83 0-1.5-.67-1.5-1.5S11.17 8 12 8s1.5.67 1.5 1.5S12.83 11 12 11z")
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

/* ───────────────────── the fourteen mix shapes ───────────────────── */

private const val N = 200
private val TWO_PI = (2 * PI).toFloat()
private val COS = FloatArray(N) { cos(-PI.toFloat() + TWO_PI * it / N) }
private val SIN = FloatArray(N) { sin(-PI.toFloat() + TWO_PI * it / N) }

private object M3Shapes {
    /**
     * Traced from the app's own shape sheet, in reading order. Each entry is the outline's radius
     * at [N] angles, in tenths of a unit of a 100 x 100 box, so any two can morph into each other.
     */
    val tables: List<FloatArray> by lazy {
        raw.map { row ->
            val r = row.split(',').map { it.toInt() / 10f }.toFloatArray()
            // A traced point can sit slightly outside the 100 box; without this the layer clip
            // would flatten the star tips. Every shape stays inside its own box, all equally big.
            val reach = r.maxOrNull() ?: 48f
            if (reach <= 48f) r else FloatArray(r.size) { r[it] * (48f / reach) }
        }
    }

    private val raw = listOf(
        "480,480,480,480,480,480,480,480,480,480,480,479,478,478,478,478,478,478,478,478,479,480,480,480,480,479,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,478,479,479,479,479,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,481,482,482,482,482,482,481,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,481,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,482,481,480,480,480,480,480,480,480,481,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480,480",
        "479,480,480,482,483,485,488,491,495,499,504,509,515,520,526,531,535,539,543,546,549,551,552,553,554,554,554,553,552,550,547,544,541,538,534,529,524,519,514,509,504,499,495,491,488,485,482,480,480,479,479,479,480,481,483,485,488,491,495,499,504,509,514,520,525,530,534,538,542,545,549,551,552,554,555,555,555,555,554,552,549,547,544,540,536,532,527,522,516,511,506,501,497,493,490,487,485,483,482,481,481,481,482,483,485,487,489,493,496,500,505,511,516,522,528,533,538,542,545,549,551,553,555,556,557,557,557,556,555,554,552,549,545,542,538,533,528,523,517,512,507,502,498,494,491,488,485,483,482,482,482,482,482,483,485,487,490,493,497,502,507,512,518,523,529,533,538,541,544,547,550,552,554,555,555,555,555,555,554,552,549,546,543,539,535,531,526,520,515,509,504,499,495,491,488,485,483,482,480,480",
        "473,471,468,466,463,460,457,454,451,449,446,444,441,438,435,432,429,426,423,420,418,417,415,414,413,412,413,414,415,417,418,420,423,427,430,433,436,439,442,446,449,451,454,458,461,464,467,470,473,475,478,480,482,485,487,489,492,494,495,497,499,501,502,504,505,506,507,508,509,510,510,511,511,512,513,513,512,511,511,510,510,509,509,509,507,506,504,504,502,501,499,497,495,493,491,489,487,485,482,480,477,474,471,468,466,463,459,456,453,450,447,444,441,437,434,430,427,424,421,419,417,415,414,413,412,411,411,412,413,415,417,420,423,426,429,432,435,438,441,444,446,449,452,455,457,460,462,465,468,470,473,475,478,480,483,485,487,489,490,492,494,495,497,498,499,500,501,502,503,504,504,504,505,506,506,506,506,506,506,505,504,504,503,502,501,500,499,498,497,495,494,492,490,489,487,485,483,480,478,475",
        "400,400,398,396,394,390,386,381,376,372,367,363,360,357,355,353,350,349,348,347,347,347,347,347,348,350,351,353,355,358,361,365,369,373,378,384,391,397,404,412,420,430,440,450,458,464,469,473,476,478,478,478,476,474,470,464,458,451,442,433,422,413,405,398,392,386,380,375,371,367,364,361,358,355,353,351,350,349,349,348,348,349,349,350,351,353,356,359,362,366,370,374,378,383,387,392,395,398,400,401,402,402,401,400,398,394,390,385,380,375,371,367,363,360,357,355,353,352,351,350,350,350,350,351,352,353,355,356,359,361,364,368,372,377,382,387,394,400,408,417,426,435,445,454,462,469,473,477,480,481,481,481,480,477,473,468,461,453,443,433,424,416,408,400,394,387,382,377,372,367,364,361,358,356,353,352,351,350,349,348,349,349,350,351,353,355,357,360,362,366,370,374,378,383,387,392,395,398,400,400",
        "483,482,481,478,474,469,464,458,454,450,446,443,441,439,438,437,436,436,437,438,439,439,439,437,436,433,429,424,418,411,404,396,388,381,374,367,362,357,353,348,344,341,338,335,333,331,330,329,328,328,328,328,328,329,330,331,333,335,338,341,344,348,353,357,362,367,374,381,388,395,404,411,417,422,427,430,433,434,435,435,434,434,433,432,433,433,434,435,437,439,442,445,449,453,458,464,468,472,475,477,478,478,477,474,470,465,460,455,451,447,443,441,438,436,435,434,433,433,434,435,436,436,437,437,436,433,430,426,421,414,407,399,391,383,376,370,365,360,356,351,347,344,341,338,336,334,333,332,331,331,331,331,331,332,334,335,337,338,341,344,347,351,356,360,365,371,377,384,391,400,408,416,422,428,432,436,438,440,440,440,440,439,438,438,438,439,440,442,443,445,448,451,455,460,464,469,474,478,481,482",
        "464,469,474,478,481,483,484,484,483,481,478,474,468,462,455,447,440,434,429,424,419,414,411,407,404,402,399,398,397,396,396,396,396,397,398,399,401,403,406,409,413,418,423,428,434,438,442,445,447,448,449,448,447,445,442,438,434,429,424,419,414,411,407,404,402,401,399,398,397,397,396,397,398,399,401,402,404,407,411,414,418,423,428,434,441,448,456,463,470,475,479,482,484,485,485,484,482,478,475,470,465,460,456,452,449,447,444,443,442,441,440,440,441,442,444,445,447,450,454,457,462,467,472,478,485,492,498,504,509,513,514,515,514,513,511,506,501,495,488,482,477,473,469,465,462,460,458,456,455,454,454,454,455,457,458,460,462,465,469,473,477,482,488,495,501,506,511,514,516,516,516,514,511,506,500,493,485,479,473,467,462,459,455,452,449,447,444,443,442,442,442,442,442,443,444,447,449,452,456,460",
        "446,445,443,442,441,441,441,442,443,445,447,450,451,453,455,456,456,455,454,452,450,446,443,439,437,434,433,431,431,430,429,429,430,431,433,434,436,438,441,445,449,453,458,463,468,472,475,478,479,480,480,480,480,478,475,472,469,464,460,455,450,446,443,439,437,434,433,432,431,431,431,431,431,433,434,436,438,441,445,448,451,454,456,458,458,458,457,455,453,451,449,447,445,443,443,443,443,443,443,445,447,449,452,455,458,463,468,474,480,486,492,497,502,505,508,510,512,512,512,510,509,507,504,500,495,490,485,481,477,473,470,467,464,462,460,459,458,458,458,460,461,463,465,468,472,475,477,479,480,481,482,481,480,478,476,473,470,467,464,462,461,460,459,458,458,458,460,461,464,466,469,472,475,480,485,490,495,500,504,507,509,510,510,510,510,509,507,504,500,495,490,484,478,472,467,462,458,454,450,448",
        "482,481,479,473,465,456,447,439,432,425,419,415,412,413,415,419,425,431,438,446,455,464,472,478,481,483,482,478,472,464,455,446,438,430,424,418,414,412,413,416,420,425,432,439,447,456,465,473,479,482,483,481,476,470,462,453,444,437,429,423,417,413,410,410,413,418,424,430,437,445,454,462,470,476,479,481,479,475,468,460,451,442,435,427,420,415,411,409,410,412,416,422,429,436,444,453,462,470,475,478,479,477,473,467,458,450,441,433,427,420,415,411,409,408,410,415,420,427,435,442,451,459,467,473,477,478,477,473,467,458,449,440,431,424,418,413,409,407,407,409,413,418,425,433,441,449,458,466,472,476,478,477,474,468,461,453,444,436,429,422,416,412,409,408,409,413,418,425,432,440,449,459,467,474,479,481,479,476,470,463,455,446,438,430,424,419,413,410,410,412,416,422,428,435,444,453,461,470,476,481",
        "478,477,475,470,462,453,444,437,429,423,417,413,410,409,410,415,420,427,435,442,451,459,467,474,478,480,479,476,471,464,455,446,438,430,424,418,413,411,411,413,417,422,430,438,446,455,464,472,477,481,482,481,477,472,464,455,447,438,430,424,418,413,412,412,415,419,424,430,438,447,455,464,472,477,481,481,479,475,469,461,453,444,436,429,422,417,413,411,411,413,418,424,430,438,447,455,464,471,476,479,480,479,475,469,461,452,443,435,427,420,415,411,409,409,411,416,421,428,436,444,453,461,469,474,477,478,477,473,467,458,449,440,431,424,417,412,408,407,407,410,415,420,427,435,443,451,460,467,473,476,477,476,473,467,459,450,441,433,425,418,413,408,405,404,407,411,417,424,431,440,449,458,465,472,476,477,476,473,467,459,451,442,434,426,420,414,410,407,407,410,413,419,426,433,441,450,458,467,473,476",
        "422,423,425,428,432,438,445,454,464,476,488,500,510,519,528,537,544,550,556,561,564,568,570,572,573,573,573,571,570,567,564,560,555,549,543,536,528,519,510,500,489,477,466,455,445,438,432,427,425,423,423,423,425,427,431,437,445,454,464,476,488,499,510,519,528,535,543,549,555,560,564,567,570,572,574,574,574,573,571,568,565,562,557,551,544,537,530,521,512,501,490,478,466,455,446,439,433,428,425,423,423,423,425,428,433,439,446,455,465,477,489,501,512,521,530,537,544,551,557,562,566,569,571,573,574,575,574,573,571,569,566,562,557,551,544,537,530,521,511,501,489,477,466,455,447,439,434,429,426,425,425,425,427,430,434,439,447,457,468,479,490,501,511,521,530,537,544,551,557,562,565,568,570,572,573,573,573,573,571,568,564,561,556,551,544,537,528,519,510,500,488,476,464,454,445,438,432,427,425,423",
        "433,434,436,439,443,447,452,456,461,464,467,470,473,475,476,477,478,478,478,477,475,474,472,469,466,463,459,455,450,446,442,438,436,435,435,436,439,443,447,452,456,461,465,469,472,475,478,480,481,482,482,482,481,480,478,476,474,470,467,463,459,454,449,445,441,438,436,435,436,439,442,446,450,455,459,464,467,470,473,475,477,478,480,480,480,480,480,478,477,475,472,469,465,461,456,452,447,443,439,438,437,438,439,442,446,450,455,459,463,467,470,474,476,478,480,481,482,482,481,480,478,477,475,472,469,465,461,457,453,448,444,441,438,437,437,439,443,446,450,455,459,464,469,472,475,478,480,481,482,483,483,482,482,481,479,477,475,472,467,463,458,453,448,444,440,437,435,436,437,440,443,447,452,456,461,464,467,470,472,475,476,477,478,478,478,478,477,475,473,470,467,464,461,456,452,447,443,439,436,434",
        "464,458,452,447,444,441,441,441,442,444,447,452,457,462,467,472,475,478,480,482,482,482,481,480,478,475,472,467,462,457,451,446,441,437,435,433,433,434,436,439,444,450,456,461,467,470,473,475,477,478,478,478,477,476,475,472,468,464,458,452,446,441,437,435,433,434,435,437,441,446,451,457,463,468,472,476,480,482,483,483,484,483,482,480,478,475,470,465,460,455,450,447,444,443,443,444,446,450,455,461,467,474,479,483,486,489,491,493,494,494,494,493,491,488,484,480,475,469,464,460,456,454,454,455,457,460,466,472,478,485,491,496,500,503,505,507,508,508,507,505,502,499,495,491,485,480,474,469,465,463,463,463,466,469,474,480,486,491,496,500,503,505,506,507,506,505,504,502,499,495,490,484,477,471,465,460,456,454,454,455,457,460,464,469,474,478,483,486,488,490,491,492,491,491,489,487,484,480,475,470",
        "478,476,472,467,461,455,449,444,441,442,446,451,457,463,469,473,476,476,474,469,463,457,450,445,440,438,440,445,450,457,463,469,473,476,476,472,467,461,455,448,443,439,439,442,447,454,460,466,472,476,477,476,473,467,461,454,448,443,439,439,442,448,455,462,468,473,476,476,474,470,464,458,452,447,443,440,442,446,451,457,464,471,476,479,479,476,472,466,459,452,447,444,442,445,449,455,462,469,474,478,479,478,475,470,464,458,451,446,444,444,447,452,458,465,471,476,479,479,476,472,466,460,454,449,445,442,444,448,454,460,466,472,477,479,479,476,471,465,458,452,447,444,444,447,452,458,464,470,475,479,481,479,475,469,463,457,451,446,444,444,447,452,458,465,471,476,478,478,476,471,465,458,452,446,442,441,443,448,454,460,466,472,476,478,477,474,469,463,457,450,445,441,442,445,450,456,462,468,473,477",
        "448,452,459,467,474,480,485,490,494,497,499,501,502,502,501,499,496,493,489,484,478,472,465,458,451,449,453,460,468,474,480,486,491,494,498,500,502,502,502,501,499,496,493,489,484,478,472,465,458,451,448,451,457,464,472,478,484,489,493,496,499,501,502,502,501,499,498,495,491,487,482,475,468,461,453,449,451,458,465,472,478,484,490,494,497,500,502,502,502,502,500,498,494,491,486,481,475,468,460,453,450,452,459,467,475,481,486,491,494,498,500,502,504,504,502,501,499,496,491,486,481,475,469,462,455,452,455,462,470,477,483,489,494,498,500,502,504,504,504,504,502,499,496,492,488,482,475,468,460,453,450,453,461,468,475,482,488,492,496,499,502,504,505,505,504,502,500,497,493,488,483,476,469,461,454,451,454,461,468,475,482,488,492,496,499,501,502,503,503,502,500,497,493,489,484,478,472,465,458,451"
    )
}

private fun fillMixPath(path: Path, from: FloatArray, to: FloatArray, e: Float, scale: Float, degrees: Float = 0f) {
    val turn = degrees * PI.toFloat() / 180f
    val ct = cos(turn)
    val st = sin(turn)
    path.rewind()
    for (k in 0 until N) {
        val r = (from[k] + (to[k] - from[k]) * e) * scale
        val x = 50f * scale + r * (COS[k] * ct - SIN[k] * st)
        val y = 50f * scale + r * (SIN[k] * ct + COS[k] * st)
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

    /** Spring-morphs from the shape currently on screen into table [idx]. */
    suspend fun morphTo(idx: Int) {
        val e = progress.value
        val now = FloatArray(N) { from[it] + (to[it] - from[it]) * e }
        from = now; to = M3Shapes.tables[idx]
        progress.snapTo(0f)
        progress.animateTo(1f, spring(dampingRatio = .75f, stiffness = 123f))
    }
}

/** A fixed place in the collage, as fractions of its width. Places never move, so shapes never meet. */
private class MatSpot(val x: Float, val y: Float, val size: Float, val turn: Float = 0f)

private val MAT_SPOTS = listOf(
    MatSpot(.140f, .115f, .163f),
    MatSpot(.500f, .250f, .440f),
    MatSpot(.862f, .385f, .163f),
    MatSpot(.214f, .700f, .270f, turn = -20f),
    MatSpot(.762f, .665f, .270f)
)
private const val MAT_COLLAGE_HEIGHT = .88f

/** Shapes of the first mix: circle, slanted, circle, squircle, six-lobe flower. */
private val MAT_FIRST_SHAPES = listOf(0, 2, 0, 1, 10)
private const val SHAPE_CIRCLE = 0
private const val SHAPE_SQUIRCLE = 1
private const val SHAPE_FLOWER = 10

/**
 * The mix on screen. [library] is the real song list; [mix] the five floating songs, re-rolled by
 * holding the shuffle button. Playback lives in MainPlayerViewModel; this only reports taps.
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
    val slots = List(MAT_SPOTS.size) { MatShapeSlot(MAT_FIRST_SHAPES[it]) }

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
        mix = library.shuffled().take(MAT_SPOTS.size).map { mixSongOf(it) }
        val shapes = if (first) MAT_FIRST_SHAPES else M3Shapes.tables.indices.shuffled()
        slots.forEachIndexed { i, slot ->
            if (first) {
                slot.from = M3Shapes.tables[shapes[i]].copyOf()
                slot.to = slot.from
            } else {
                scope.launch { slot.morphTo(shapes[i]) }
            }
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

/** Header pill height; the Stage's profile button is the same size and sits on the same line. */
private val MatHeaderHeight = 44.dp
private val MatHeaderTop = 11.dp

@OptIn(ExperimentalHazeMaterialsApi::class)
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
    // Live blur for the header band only: the page is the source, the band samples it.
    val haze = remember { HazeState() }
    val headerBlur by remember {
        androidx.compose.runtime.derivedStateOf {
            if (list.firstVisibleItemIndex > 0) 1f
            else (list.firstVisibleItemScrollOffset / 96f).coerceIn(0f, 1f)
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().hazeSource(haze),
            state = list,
            contentPadding = PaddingValues(
                top = statusTop + MatHeaderTop + MatHeaderHeight,
                bottom = bottomInset + 38.dp
            )
        ) {
            item { MatMixSection(state, onTap, onShuffle) }
            item { Spacer(Modifier.height(18.dp)) }
            item { MatAllSongsCard(state, onTap, onSeeAll) }
        }
        // The band is exactly the header box: blurred page behind, tinted so the pill stays legible.
        Box(
            Modifier
                .fillMaxWidth()
                .height(statusTop + MatHeaderTop + MatHeaderHeight + 12.dp)
                .graphicsLayer { alpha = headerBlur }
                .hazeEffect(state = haze, style = HazeMaterials.ultraThin(c.s)) {
                    inputScale = HazeInputScale.Fixed(.4f)
                }
                .background(c.s.copy(alpha = .38f))
        )
        MatPillHeader(c = c, onSearch = onSearch, shown = { headerBlur })
    }
}

/** App mark and name in a pill on the left; search beside the profile button on the right. */
@Composable
private fun MatPillHeader(c: MatHomeColors, onSearch: () -> Unit, shown: () -> Float = { 1f }) {
    // Read inside this composable so a scroll tick only restyles the header, never the page.
    val shownNow = shown()
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, top = MatHeaderTop, end = 16.dp).height(MatHeaderHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.height(MatHeaderHeight).clip(CircleShape)
                .background(c.c.copy(alpha = .62f * shownNow))
                .padding(start = 14.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The same mark the XVOX home uses, at the wordmark's own height.
            Icon(
                painterResource(R.drawable.xvox), "XVOX",
                tint = c.on, modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text("xvox", color = c.on, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(MatHeaderHeight).clip(CircleShape).background(c.c.copy(alpha = .62f * shownNow))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSearch),
            contentAlignment = Alignment.Center
        ) { Icon(ICON_SEARCH, "Search", tint = c.on, modifier = Modifier.size(22.dp)) }
        // Room for the profile button the Stage floats in this corner.
        Spacer(Modifier.width(6.dp + MatHeaderHeight))
    }
}

/** Flat account button for the Material home, matching the search circle. */
@Composable
fun XvoxMaterialProfileAnchor(onClick: () -> Unit) {
    val theme = XvoxTheme.colors
    val c = matHomeColors(theme.primaryAccent, theme.background, !theme.isLight)
    Box(
        Modifier.size(MatHeaderHeight).clip(CircleShape).background(c.c.copy(alpha = .58f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(ICON_ACCOUNT, "Profile", tint = c.on, modifier = Modifier.size(24.dp)) }
}

/* ───────────────────────── your mix ───────────────────────── */

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MatMixSection(state: MatHomeState, onTap: (MixSong) -> Unit, onShuffle: () -> Unit) {
    val c = LocalMatHomeColors.current
    val spin by animateFloatAsState(state.spin, tween(500), label = "rollSpin")
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 22.dp, top = 58.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Your\nMix",
                    color = c.on,
                    fontSize = 56.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-.5).sp
                )
                Spacer(Modifier.height(14.dp))
                Text("Today's Mix for you", color = c.on, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
            }
            // Tap: shuffle. Hold: roll a new mix.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .size(84.dp)
                    .shadow(6.dp, CircleShape)
                    .background(if (state.shuffleOn) c.p else c.ink(), CircleShape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onLongClick = state::onRollClick,
                        onClick = onShuffle
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    ICON_SHUFFLE, "Shuffle (hold for a new mix)",
                    tint = if (state.shuffleOn) c.op else c.s,
                    modifier = Modifier.size(32.dp).rotate(spin)
                )
            }
            Spacer(Modifier.height(9.dp))
            // The mix pill: rolls new covers for Your Mix and for the All Songs rows below.
            Box(
                Modifier
                    .width(88.dp).height(40.dp)
                    .background(
                        c.hi,
                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state::onRollClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(ICON_DICE, "New mix", tint = c.on, modifier = Modifier.size(15.dp).rotate(spin))
                    Spacer(Modifier.width(6.dp))
                    Text("Mix", color = c.on, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 52.dp)) {
            val width = androidx.compose.ui.unit.min(maxWidth, 430.dp)
            val originX = (maxWidth - width) / 2
            Box(Modifier.fillMaxWidth().height(width * MAT_COLLAGE_HEIGHT)) {
                if (state.mix.isEmpty()) {
                    Text(
                        "No songs yet. Add some music and the mix appears here.",
                        color = c.onv, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 30.dp)
                    )
                }
                state.slots.forEachIndexed { i, slot ->
                    val song = state.mix.getOrNull(i)
                    if (song != null) {
                        key(i) { MatFloatingShape(i, slot, MAT_SPOTS[i], song, width, originX, onTap) }
                    }
                }
            }
        }
    }
}

/* ───────────────────────── floating morphing shape ───────────────────────── */

private class MatFloatParams(val dur: Int, val dy: Float, val rot: Float, val offset: Int)

/** A cover cut into one of the shapes. Tap plays it, hold opens its sheet. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MatFloatingShape(
    index: Int,
    slot: MatShapeSlot,
    spot: MatSpot,
    song: MixSong,
    width: Dp,
    originX: Dp,
    onTap: (MixSong) -> Unit
) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 70L); enter.animateTo(1f, tween(500)) }

    // A few dp only: the gaps between the places are bigger than this drift.
    val fl = remember {
        MatFloatParams(4000 + Random.nextInt(3000), -(2f + Random.nextFloat() * 2f), Random.nextFloat() * 3f - 1.5f, Random.nextInt(6000))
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
    val options = LocalMatSongOptions.current
    val density = LocalDensity.current.density
    val size = width * spot.size

    Box(
        Modifier
            .offset(originX + width * spot.x - size / 2, width * spot.y - size / 2)
            .size(size)
            .graphicsLayer {
                val e = enter.value
                scaleX = (.6f + .4f * e) * pressScale; scaleY = scaleX; alpha = e
                translationY = fl.dy * f * density
                rotationZ = fl.rot * f
            }
            .combinedClickable(
                interactionSource = src, indication = null,
                onLongClick = { options(song.song, null) },
                onClick = { onTap(song) }
            )
    ) {
        // Only the outline is turned and morphed; the cover itself stays upright.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val e = slot.progress.value
                val from = slot.from
                val to = slot.to
                shape = GenericShape { sz, _ -> fillMixPath(this, from, to, e, sz.minDimension / 100f, spot.turn) }
                clip = true
            }
        ) {
            MatCover(song, requestSize = 480, variant = index)
        }
    }
}

@Composable
private fun MatCover(song: MixSong, requestSize: Int, variant: Int) {
    if (song.song.artworkUri != null) {
        XvoxSongArtwork(artwork = song.song.artworkUri, requestSize = requestSize, modifier = Modifier.fillMaxSize())
    } else {
        Canvas(Modifier.fillMaxSize()) { drawMixCover(song, variant + (song.id % 3).toInt(), size.minDimension) }
    }
}

/* ───────────────────────── all songs ───────────────────────── */

/** The dark tone of the shuffle button and the ALL SONGS header. */
private fun MatHomeColors.ink(): Color = androidx.compose.ui.graphics.lerp(on, s, .14f)

/** A small ringed cover in one of the shapes, for the pile on the header. */
@Composable
private fun MatShapeThumb(song: MixSong, shapeIndex: Int, size: Dp, ring: Color) {
    val table = M3Shapes.tables[shapeIndex]
    Box(
        Modifier
            .size(size)
            .drawWithCache {
                val outline = Path()
                fillMixPath(outline, table, table, 0f, this.size.minDimension / 100f)
                onDrawWithContent {
                    drawContent()
                    drawPath(outline, ring, style = Stroke(3.dp.toPx()))
                }
            }
            .graphicsLayer {
                shape = GenericShape { sz, _ -> fillMixPath(this, table, table, 0f, sz.minDimension / 100f) }
                clip = true
            }
    ) {
        MatCover(song, requestSize = 160, variant = shapeIndex)
    }
}

@Composable
private fun MatAllSongsCard(state: MatHomeState, onTap: (MixSong) -> Unit, onSeeAll: () -> Unit) {
    val c = LocalMatHomeColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 10.dp, bottomEnd = 10.dp))
                .background(c.ink())
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSeeAll)
                .padding(start = 18.dp, end = 12.dp)
                .height(80.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("ALL SONGS", color = c.s, fontSize = 19.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text("Based on your files", color = c.s.copy(alpha = .8f), fontSize = 14.sp)
            }
            val pile = listOf(
                Triple(2, SHAPE_FLOWER, 36.dp),
                Triple(1, SHAPE_CIRCLE, 42.dp),
                Triple(0, SHAPE_SQUIRCLE, 48.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy((-12).dp), verticalAlignment = Alignment.CenterVertically) {
                pile.forEach { (position, shapeIndex, size) ->
                    state.mix.getOrNull(position)?.let { MatShapeThumb(it, shapeIndex, size, c.s) }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.mix.take(4).forEach { song ->
                MatHomeRow(
                    song = song,
                    current = state.currentId == song.id,
                    playing = state.playing,
                    onPlay = { onTap(song) },
                    onShowAll = onSeeAll
                )
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSeeAll)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Check all songs", color = c.on, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Icon(ICON_ARROW, "All songs", tint = c.on, modifier = Modifier.size(22.dp))
        }
    }
}

/** A text-only row of the home card: title, artist and the three-dot button. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MatHomeRow(
    song: MixSong,
    current: Boolean,
    playing: Boolean,
    onPlay: () -> Unit,
    onShowAll: () -> Unit
) {
    val c = LocalMatHomeColors.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .98f else 1f, label = "homeRowScale")
    val options = LocalMatSongOptions.current
    Row(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(22.dp))
            // Only the song that is playing wears a card; everything else sits on the page.
            .background(if (current) c.sc else Color.Transparent)
            .combinedClickable(
                interactionSource = src, indication = null,
                onLongClick = { options(song.song, onShowAll) },
                onClick = onPlay
            )
            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp))) {
            MatCover(song, requestSize = 200, variant = 1)
            if (current) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .34f)), contentAlignment = Alignment.Center) {
                    Icon(if (playing) ICON_PAUSE else ICON_PLAY, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                song.title, color = if (current) c.osc else c.on, fontSize = 17.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(song.artist, color = c.onv, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Bare dots: no chip behind them, only the glyph follows the row.
        Box(
            Modifier.size(38.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    options(song.song, onShowAll)
                },
            contentAlignment = Alignment.Center
        ) { Icon(ICON_MORE, "Options", tint = if (current) c.osc else c.on.copy(alpha = .72f), modifier = Modifier.size(21.dp)) }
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
            .clip(RoundedCornerShape(22.dp))
            .background(if (current) c.lo else Color.Transparent)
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
        // Bare dots: no chip behind them, only the glyph follows the row.
        Box(
            Modifier.size(38.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    options(song.song, onShowAll)
                },
            contentAlignment = Alignment.Center
        ) { Icon(ICON_MORE, "Options", tint = if (current) c.osc else c.on.copy(alpha = .72f), modifier = Modifier.size(21.dp)) }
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
