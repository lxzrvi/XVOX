package com.lxzrvi.xvox.nowplaying

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.max

// ------------------------------------------------------------ animated mesh background

@Stable
class XvoxMeshState(val a: State<Color>, val b: State<Color>, val c: State<Color>, val outer: Color)

@Composable
internal fun rememberXvoxMesh(p: XvoxPalette, outer: Color): XvoxMeshState {
    val a = animateColorAsState(p.a, tween(520), label = "meshA")
    val b = animateColorAsState(p.b, tween(520), label = "meshB")
    val c = animateColorAsState(p.c, tween(520), label = "meshC")
    return remember(outer) { XvoxMeshState(a, b, c, outer) }
}

internal fun DrawScope.drawXvoxMesh(mesh: XvoxMeshState, w: Float, h: Float) {
    drawRect(mesh.outer, size = Size(w, h))
    blob(mesh.a.value, w * 0.18f, h * 0.20f, 0.58f, w, h)
    blob(mesh.b.value, w * 0.82f, h * 0.28f, 0.60f, w, h)
    blob(mesh.c.value, w * 0.48f, h * 0.85f, 0.64f, w, h)
}

private fun DrawScope.blob(color: Color, cx: Float, cy: Float, stop: Float, w: Float, h: Float) {
    val far = hypot(max(cx, w - cx), max(cy, h - cy))
    drawRect(
        Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = Offset(cx, cy), radius = far * stop),
        size = Size(w, h)
    )
}

// ------------------------------------------------------------ backdrop shared with every glass surface

@Stable
class XvoxBackdrop {
    var mesh by mutableStateOf<XvoxMeshState?>(null)
    var size by mutableStateOf(IntSize.Zero)
    var windowPos by mutableStateOf(Offset.Zero)
}

internal val LocalXvoxBackdrop = staticCompositionLocalOf { XvoxBackdrop() }

/**
 * Real live blur: the surface re-draws the live backdrop (same mesh, aligned to its window position),
 * blurs that layer with a RenderEffect (API 31+) and lays a tint on top. No fake borders, no shadows.
 * (To use Cloudy instead, replace the BlurEffect line with `.cloudy(radius = 40)` on that Box.)
 */
@Composable
internal fun XvoxGlass(
    shape: () -> Shape,
    tint: Color,
    modifier: Modifier = Modifier,
    blur: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val backdrop = LocalXvoxBackdrop.current
    val blurPx = with(LocalDensity.current) { blur.toPx() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInWindow() - backdrop.windowPos }
            .graphicsLayer { this.shape = shape(); clip = true }
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    if (Build.VERSION.SDK_INT >= 31) renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                }
                .drawBehind {
                    val m = backdrop.mesh ?: return@drawBehind
                    translate(-origin.x, -origin.y) {
                        drawXvoxMesh(m, backdrop.size.width.toFloat(), backdrop.size.height.toFloat())
                    }
                }
        )
        Box(Modifier.matchParentSize().background(tint))
        content()
    }
}

@Composable
internal fun XvoxBackdropSync(backdrop: XvoxBackdrop, mesh: XvoxMeshState) {
    SideEffect { backdrop.mesh = mesh }
}

// ------------------------------------------------------------ card shape: rounded card + notch for the pill

internal class XvoxNotchShape(
    private val cardR: Float,
    private val notchW: Float,
    private val notchH: Float,
    private val concaveR: Float,
    private val convexTopR: Float,
    private val convexRightR: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val r = cardR
        val rf = concaveR
        val rt = convexTopR
        val rr = convexRightR
        val nh = notchH
        if (w <= notchW + rf + rr || h <= nh + rr + r) {
            return Outline.Rounded(RoundRect(0f, 0f, w, h, CornerRadius(r)))
        }
        val x0 = w - notchW
        val p = Path()
        p.moveTo(r, 0f)
        p.lineTo(x0 - rt, 0f)
        p.arcTo(Rect(x0 - 2 * rt, 0f, x0, 2 * rt), -90f, 90f, false)          // convex: top edge -> notch side
        p.lineTo(x0, nh - rf)
        p.arcTo(Rect(x0, nh - 2 * rf, x0 + 2 * rf, nh), 180f, -90f, false)    // concave: concentric with the pill's round end
        p.lineTo(w - rr, nh)
        p.arcTo(Rect(w - 2 * rr, nh, w, nh + 2 * rr), -90f, 90f, false)       // convex: notch floor -> right edge
        if (r > 0f) {
            p.lineTo(w, h - r)
            p.arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
            p.lineTo(r, h)
            p.arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
            p.lineTo(0f, r)
            p.arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
        } else {
            p.lineTo(w, h)
            p.lineTo(0f, h)
        }
        p.close()
        return Outline.Generic(p)
    }
}
