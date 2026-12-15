package com.xvox.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal object SetupTheme {
    val isLight = mutableStateOf(false)
}

private data class Tokens(
    val bg: Color,
    val surfaceElevated: Color,
    val hairline: Color,
    val content: Color
)

private val DarkTokens = Tokens(
    bg = Color(0xFF000000),
    surfaceElevated = Color(0xEB1A1A1A),
    hairline = Color(0x24FFFFFF),
    content = Color(0xFFFFFFFF)
)

private val LightTokens = Tokens(
    bg = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xEBE4E4E7),
    hairline = Color(0x1F000000),
    content = Color(0xFF09090B)
)

private const val SHAPE_COUNT = 26
private const val SHAPE_SCALE = 2.5f
private val BLUR_RADIUS = 120.dp

private const val BASE_HUE = 210f
private const val BASE_SAT = 0.10f
private val LIGHTNESS = listOf(16, 20, 24, 28, 32, 36, 40, 44, 58, 62, 66, 70, 74, 78, 82, 86)

private fun paletteColor(index: Int): Color =
    Color.hsl(BASE_HUE, BASE_SAT, LIGHTNESS[index % LIGHTNESS.size] / 100f)

private class FloatingShape(
    val variant: Int,
    val size: Float,
    val heightRatio: Float,
    val color: Color,
    val radii: FloatArray,
    val points: List<Offset>,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var rot: Float,
    var vRot: Float,
    var slideVy: Float = 0f
)

private fun createShapes(w: Float, h: Float, d: Float, rnd: Random): List<FloatingShape> {
    fun r() = rnd.nextFloat()
    return List(SHAPE_COUNT) { i ->
        val roll = r()
        val sizeDp = when {
            roll < 0.36f -> 32 + r() * 34
            roll < 0.76f -> 70 + r() * 52
            else -> 126 + r() * 59
        }
        val size = sizeDp * d
        val variant = i % 4
        var hr = 1f
        var radii = FloatArray(8)
        var pts = emptyList<Offset>()

        when (variant) {
            0 -> {
                val r1 = 36 + r() * 34
                val r3 = 34 + r() * 36
                val r5 = 38 + r() * 32
                val r7 = 35 + r() * 35
                radii = floatArrayOf(r1, 100 - r1, r3, 100 - r3, r5, 100 - r5, r7, 100 - r7)
            }
            1 -> pts = List(5) { p ->
                val ang = p / 5f * (2 * PI).toFloat()
                val rad = 32 + r() * 16
                Offset(50 + cos(ang) * rad, 50 + sin(ang) * rad)
            }
            2 -> pts = listOf(
                Offset(42 + r() * 16, 14f),
                Offset(74 + r() * 14, 70 + r() * 16),
                Offset(12 + r() * 14, 68 + r() * 18)
            )
            else -> {
                hr = 0.56f + r() * 0.24f
                radii = floatArrayOf(54f, 46f, 48f, 52f, 58f, 42f, 58f, 42f)
            }
        }

        val cols = max(4, sqrt(SHAPE_COUNT * (w / max(1f, h))).roundToInt())
        val rows = max(4, ceil(SHAPE_COUNT / cols.toFloat()).toInt())
        val col = i % cols
        val row = (i / cols) % rows
        val perm = (i * 7 + (i / cols) * 3) % SHAPE_COUNT
        val useCol = (col + perm % cols) % cols
        val useRow = (row + (perm / cols) % rows) % rows
        val cellW = w / cols
        val cellH = h / rows
        val rad = size * 0.5f
        val px = useCol * cellW + (0.18f + r() * 0.64f) * cellW - rad
        val py = useRow * cellH + (0.18f + r() * 0.64f) * cellH - rad

        val ang = i / SHAPE_COUNT.toFloat() * (2 * PI).toFloat() + (r() - 0.5f) * 0.8f
        val speed = (5 + r() * 7) * d

        FloatingShape(
            variant = variant,
            size = size,
            heightRatio = hr,
            color = paletteColor(i),
            radii = radii,
            points = pts,
            x = px.coerceIn(-rad * 0.5f, w - rad * 0.5f),
            y = py.coerceIn(-rad * 0.5f, h - rad * 0.5f),
            vx = cos(ang) * speed,
            vy = sin(ang) * speed,
            rot = r() * 360f,
            vRot = (r() - 0.5f) * 10f
        )
    }
}

private fun stepShapes(shapes: List<FloatingShape>, w: Float, h: Float, d: Float, dt: Float) {
    for (s in shapes) {
        if (abs(s.slideVy) > 0.5f * d) {
            s.y += s.slideVy * dt
            s.slideVy *= exp(-3.1f * dt)
            if (abs(s.slideVy) <= 0.5f * d) s.slideVy = 0f
        }
        s.x += s.vx * dt
        s.y += (s.vy - 2.2f * d) * dt
        s.rot += s.vRot * dt

        val activeW = s.size * SHAPE_SCALE
        val activeH = s.size * s.heightRatio * SHAPE_SCALE
        val marginX = activeW + 96f * d
        val marginY = activeH + 96f * d

        if (s.x < -marginX) s.x += w + marginX + activeW
        else if (s.x > w + marginX) s.x -= w + marginX + activeW

        if (s.y < -marginY) s.y += h + marginY + activeH
        else if (s.y > h + marginY) s.y -= h + marginY + activeH
    }
}

private fun upwardWave(shapes: List<FloatingShape>, d: Float) {
    for (s in shapes) s.slideVy = max(-1350f * d, s.slideVy - 860f * d)
}

private fun cssRoundRect(w: Float, h: Float, p: FloatArray): Path = Path().apply {
    addRoundRect(
        RoundRect(
            left = 0f,
            top = 0f,
            right = w,
            bottom = h,
            topLeftCornerRadius = CornerRadius(w * p[0] / 100f, h * p[4] / 100f),
            topRightCornerRadius = CornerRadius(w * p[1] / 100f, h * p[5] / 100f),
            bottomRightCornerRadius = CornerRadius(w * p[2] / 100f, h * p[6] / 100f),
            bottomLeftCornerRadius = CornerRadius(w * p[3] / 100f, h * p[7] / 100f)
        )
    )
}

private fun DrawScope.drawShape(s: FloatingShape) {
    val w = s.size
    val h = s.size * s.heightRatio
    val pivot = Offset(w / 2f, h / 2f)

    val path = when (s.variant) {
        0, 3 -> cssRoundRect(w, h, s.radii)
        else -> Path().apply {
            s.points.forEachIndexed { i, p ->
                val px = p.x / 100f * w
                val py = p.y / 100f * h
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
    }

    withTransform({
        translate(s.x, s.y)
        rotate(s.rot, pivot)
        scale(SHAPE_SCALE, SHAPE_SCALE, pivot)
    }) {
        drawPath(path, s.color)
    }
}

@Composable
internal fun SetupShapesBackground(
    waveSignal: Int,
    modifier: Modifier = Modifier
) {
    val tokens = if (SetupTheme.isLight.value) LightTokens else DarkTokens
    val bg by animateColorAsState(tokens.bg, label = "bg")

    val density = LocalDensity.current
    val d = density.density

    BoxWithConstraints(modifier.fillMaxSize().background(bg)) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }

        val shapes = remember(wPx.roundToInt(), hPx.roundToInt()) {
            createShapes(wPx, hPx, d, Random.Default)
        }
        var frame by remember { mutableLongStateOf(0L) }

        LaunchedEffect(shapes) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        val dt = ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                        stepShapes(shapes, wPx, hPx, d, dt)
                    }
                    last = now
                    frame = now
                }
            }
        }

        LaunchedEffect(waveSignal) {
            if (waveSignal != 0) upwardWave(shapes, d)
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .blur(BLUR_RADIUS, BlurredEdgeTreatment.Unbounded)
        ) {
            frame
            shapes.forEach { drawShape(it) }
        }
    }
}
