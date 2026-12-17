package com.xvox.setup

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

@Composable
fun LogoLoader(
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    color: Color = Color(0xFFFDFDFD),
) {
    val morph = remember { LogoMorph() }
    var time by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { time = (it - start) * 5 / 2 }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val sigma = blurAmount(time.toFloat()) * this.size.width / VIEW
                    compositingStrategy = CompositingStrategy.Offscreen
                    renderEffect = if (sigma > 0.8f) liquidEffect(sigma) else null
                }
            },
    ) {
        val t = time.toFloat()
        val scale = this.size.minDimension / VIEW
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(-VIEW_START, -VIEW_START)
        }) {
            if (t < WAIT + MORPH) {
                val m = clamp((t - WAIT) / MORPH)
                val melt = meltOf(m)

                drawPath(morph.frame(m), color)

                val pivot = Offset(C, C)
                val pull = 1f - 0.3f * melt
                for (n in 0 until 4) {
                    withTransform({
                        rotate(38f * melt, pivot)
                        scale(pull, pull, pivot)
                    }) {
                        drawPath(morph.piece(n, m), color)
                    }
                }
            } else {
                val s = patternTime(t)
                for (k in 0 until 5) drawCircle(color, DOT_RADIUS, dotPosition(k, s))
            }
        }
    }
}

private const val WAIT = 1500f
private const val MORPH = 900f
private const val BLEND = 800f
private const val DOT_RADIUS = 34f
private const val VIEW = 560f
private const val VIEW_START = 232f
private const val C = 512f
private const val N = 300
private const val TAU = (2 * PI).toFloat()

private fun clamp(x: Float) = x.coerceIn(0f, 1f)
private fun smooth(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)
private fun frac(x: Float) = x - floor(x)
private fun meltOf(x: Float): Float = sin(PI.toFloat() * x).let { it * it }
private fun polar(r: Float, a: Float) = Offset(C + r * cos(a), C + r * sin(a))
private fun mix(a: Offset, b: Offset, w: Float) = Offset(a.x + (b.x - a.x) * w, a.y + (b.y - a.y) * w)

private val durations = floatArrayOf(4200f, 3300f, 3900f, 3500f)
private val loopTime = durations.sum()

private fun patternAt(index: Int, k: Int, s: Float): Offset = when (index) {
    0 -> polar(170f, -TAU / 4 - k * 0.5f + TAU * smooth(frac(s / 1600f - k * 0.075f)))
    1 -> Offset(C + (k - 2) * 104f, C + 62f * sin(TAU * (s / 1100f - k * 0.13f)))
    2 -> {
        val a = TAU * (s / 2400f + k / 5f)
        Offset(C + 215f * sin(a), C + 108f * sin(2 * a))
    }

    else -> polar(
        135f + 52f * sin(TAU * (s / 1200f - k / 5f)),
        -TAU / 4 + k * TAU / 5 + s / 650f,
    )
}

private class Step(val index: Int, val change: Float)

private fun stepAt(s: Float): Step {
    var x = s % loopTime
    var i = 0
    while (x >= durations[i]) {
        x -= durations[i]
        i++
    }
    return Step(i, clamp((x - (durations[i] - BLEND)) / BLEND))
}

private fun dotPosition(k: Int, s: Float): Offset {
    val step = stepAt(s)
    val w = smooth(clamp((step.change - k * 0.06f) / 0.76f))
    return mix(
        patternAt(step.index, k, s),
        patternAt((step.index + 1) % durations.size, k, s),
        w,
    )
}

private fun patternTime(t: Float): Float {
    val e = t - WAIT - MORPH
    return if (e < 900f) e * e / 1800f else e - 450f
}

private fun blurAmount(t: Float): Float =
    if (t < WAIT + MORPH) 15f * meltOf(clamp((t - WAIT) / MORPH))
    else 9f * meltOf(stepAt(patternTime(t)).change)

@androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
private fun liquidEffect(sigma: Float): androidx.compose.ui.graphics.RenderEffect {
    val radius = ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.1f)
    val blur = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL)
    val threshold = ColorMatrixColorFilter(
        floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 20f, -9f * 255f,
        ),
    )
    return RenderEffect.createColorFilterEffect(threshold, blur).asComposeRenderEffect()
}

private class LogoMorph {
    private val logoPaths = listOf(OUTER, HOLE, SAT_TOP, SAT_LEFT, SAT_RIGHT, SAT_BOTTOM)
        .map { PathParser().parsePathString(it).toPath() }

    private val from = logoPaths.map { sample(it) }

    private val to: List<List<Offset>> = run {
        val first = List(5) { dotPosition(it, 0f) }
        val targets = listOf(circle(first[0], DOT_RADIUS), circle(first[0], 0.1f)) +
            first.drop(1).map { circle(it, DOT_RADIUS) }
        targets.mapIndexed { i, target -> align(from[i], target) }
    }

    private val restFrame = Path().apply {
        fillType = PathFillType.EvenOdd
        addPath(logoPaths[0])
        addPath(logoPaths[1])
    }
    private val framePath = Path().apply { fillType = PathFillType.EvenOdd }
    private val piecePaths = List(4) { Path() }

    fun frame(m: Float): Path {
        if (m == 0f) return restFrame
        framePath.rewind()
        add(framePath, 0, progress(m, 0.08f))
        add(framePath, 1, progress(m, 0.08f))
        return framePath
    }

    fun piece(n: Int, m: Float): Path {
        if (m == 0f) return logoPaths[n + 2]
        return piecePaths[n].also {
            it.rewind()
            add(it, n + 2, progress(m, n * 0.05f))
        }
    }

    private fun progress(m: Float, delay: Float) = smooth(clamp((m - delay) / 0.86f))

    private fun add(path: Path, k: Int, t: Float) {
        for (i in 0 until N) {
            val p = mix(from[k][i], to[k][i], t)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        path.close()
    }

    private fun sample(path: Path): List<Offset> {
        val measure = PathMeasure().apply { setPath(path, false) }
        val length = measure.length
        val points = List(N) { measure.getPosition(length * it / N) }
        var area = 0f
        for (i in 0 until N) {
            val p = points[i]
            val q = points[(i + 1) % N]
            area += p.x * q.y - q.x * p.y
        }
        return if (area < 0f) points.reversed() else points
    }

    private fun circle(center: Offset, r: Float) = List(N) {
        val a = -TAU / 4 + TAU * it / N
        Offset(center.x + r * cos(a), center.y + r * sin(a))
    }

    private fun align(a: List<Offset>, b: List<Offset>): List<Offset> {
        fun centre(list: List<Offset>) =
            Offset(list.sumOf { it.x.toDouble() }.toFloat() / N, list.sumOf { it.y.toDouble() }.toFloat() / N)
        val ca = centre(a)
        val cb = centre(b)
        var best = 0
        var low = Float.MAX_VALUE
        for (o in 0 until N) {
            var sum = 0f
            for (i in 0 until N step 3) {
                val q = b[(i + o) % N]
                val dx = a[i].x - ca.x - q.x + cb.x
                val dy = a[i].y - ca.y - q.y + cb.y
                sum += dx * dx + dy * dy
            }
            if (sum < low) {
                low = sum
                best = o
            }
        }
        return b.drop(best) + b.take(best)
    }
}

private const val OUTER =
    "M478.25 706.53C468.29 707.94 458.08 707.33 448.04 707.27C438.70 707.22 429.37 707.37 420.04 707.39" +
    "C414.71 707.40 409.37 707.25 404.04 707.28C394.71 707.32 385.37 707.19 376.04 707.30" +
    "C371.37 707.36 366.72 707.46 362.05 707.29C359.07 707.19 356.05 707.09 353.15 706.34" +
    "C347.53 704.90 342.64 701.11 339.70 696.12C336.64 690.94 336.16 684.61 337.97 678.92" +
    "C339.84 673.05 343.74 667.50 346.81 662.18C352.30 652.65 357.75 643.10 363.31 633.61" +
    "C365.84 629.30 368.23 624.90 370.73 620.57C380.40 603.84 390.06 587.10 399.68 570.33" +
    "C405.23 560.65 410.99 551.08 416.51 541.38C419.64 535.87 422.85 530.42 425.98 524.91" +
    "C427.58 522.08 429.50 519.22 430.60 516.14C431.02 514.97 431.23 513.73 431.10 512.48" +
    "C430.84 510.07 429.51 507.85 428.38 505.76C427.18 503.56 425.96 501.38 424.73 499.21" +
    "C420.87 492.39 417.14 485.50 413.24 478.72C411.00 474.82 408.99 470.79 406.76 466.88" +
    "C391.19 439.51 375.78 412.05 360.29 384.63C355.87 376.79 351.41 368.98 347.01 361.12" +
    "C344.07 355.87 340.38 350.50 339.20 344.50C337.84 337.63 340.02 330.33 345.13 325.50" +
    "C348.63 322.19 353.22 320.19 357.95 319.47C361.24 318.97 364.59 319.05 367.91 319.05" +
    "C371.74 319.06 375.57 319.05 379.41 319.04C393.24 319.01 407.07 319.03 420.91 319.05" +
    "C432.91 319.06 444.91 319.08 456.91 319.08C460.41 319.07 463.91 319.06 467.41 319.05" +
    "C470.73 319.03 474.07 318.99 477.36 319.53C483.70 320.56 489.96 323.18 494.95 327.26" +
    "C501.18 332.34 505.09 339.61 508.94 346.52C512.10 352.20 515.17 357.92 518.24 363.66" +
    "C520.12 367.18 522.15 370.63 524.05 374.15C530.62 386.32 537.20 398.48 543.75 410.66" +
    "C556.30 433.99 568.71 457.40 581.30 480.70C584.16 485.98 587.00 491.25 589.81 496.56" +
    "C592.46 501.57 595.85 506.77 596.15 512.60C596.34 516.12 595.31 519.46 593.84 522.61" +
    "C592.64 525.17 591.25 527.64 589.95 530.16C584.51 540.67 578.49 550.85 572.80 561.22" +
    "C558.44 587.35 543.98 613.45 529.02 639.24C522.09 651.21 515.39 663.31 508.55 675.33" +
    "C506.40 679.09 504.22 682.83 502.00 686.55C500.21 689.55 498.47 692.60 496.29 695.33" +
    "C491.29 701.59 485.81 704.41 478.25 706.53Z"

private const val HOLE =
    "M464.45 679.24C465.34 678.91 466.26 678.72 467.13 678.34C470.01 677.06 472.32 674.92 474.18 672.41" +
    "C478.33 666.83 481.47 660.43 485.02 654.45C493.35 640.41 501.38 626.19 509.60 612.08" +
    "C521.78 591.22 533.98 570.37 546.02 549.42C549.26 543.79 552.46 538.13 555.72 532.51" +
    "C558.40 527.90 561.20 523.37 563.59 518.60C564.58 516.62 565.48 514.51 565.19 512.25" +
    "C564.80 509.24 562.90 506.39 561.47 503.77C558.68 498.65 555.69 493.64 552.90 488.52" +
    "C547.57 478.71 541.96 469.06 536.53 459.30C526.73 441.69 517.00 424.02 507.33 406.34" +
    "C501.65 395.96 495.64 385.76 489.98 375.37C487.66 371.13 485.23 366.96 482.86 362.75" +
    "C481.08 359.58 479.44 356.24 477.08 353.45C475.06 351.05 472.51 349.15 469.55 348.05" +
    "C463.73 345.88 455.51 346.59 449.28 346.58C438.28 346.57 427.28 346.60 416.28 346.58" +
    "C409.78 346.56 403.28 346.52 396.78 346.56C392.88 346.58 388.70 346.30 384.92 347.41" +
    "C382.74 348.04 380.76 349.24 379.31 351.01C376.98 353.86 376.56 357.55 377.62 361.01" +
    "C379.14 365.93 382.39 370.69 384.89 375.18C389.27 383.04 393.61 390.92 398.03 398.76" +
    "C404.66 410.51 411.39 422.20 418.02 433.96C421.45 440.06 424.76 446.22 428.21 452.32" +
    "C433.86 462.32 439.63 472.27 445.21 482.32C448.20 487.72 451.38 493.00 454.30 498.42" +
    "C457.15 503.70 460.99 509.10 460.14 515.40C459.55 519.83 456.88 523.75 454.75 527.57" +
    "C451.58 533.25 448.29 538.85 445.13 544.53C442.94 548.46 440.59 552.29 438.34 556.19" +
    "C435.00 561.95 431.72 567.76 428.45 573.56C417.65 592.71 406.99 611.96 395.97 630.99" +
    "C393.30 635.61 390.76 640.29 388.12 644.92C385.89 648.83 383.58 652.69 381.40 656.63" +
    "C379.38 660.27 376.18 665.07 375.28 669.07C374.86 670.93 374.92 672.90 375.70 674.65" +
    "C376.90 677.36 379.51 678.91 382.32 679.49C386.18 680.29 390.32 679.97 394.24 679.97" +
    "C400.74 679.97 407.24 679.96 413.74 679.95C423.57 679.94 433.41 679.94 443.24 679.96" +
    "C446.57 679.96 449.91 679.94 453.24 679.94C456.04 679.94 458.86 680.00 461.65 679.71" +
    "C462.60 679.61 463.51 679.38 464.45 679.24Z"

private const val SAT_TOP =
    "M609.27 454.47C608.49 454.51 607.73 454.69 606.94 454.71C603.31 454.77 599.87 453.47 597.25 450.96" +
    "C595.45 449.25 594.03 447.17 592.66 445.11C590.08 441.22 587.84 437.12 585.38 433.16" +
    "C577.05 419.69 569.05 406.04 560.91 392.46C558.94 389.18 556.86 385.96 554.88 382.68" +
    "C550.06 374.69 545.36 366.63 540.60 358.60C538.65 355.31 536.60 352.06 534.69 348.74" +
    "C533.29 346.30 531.88 343.82 530.99 341.14C529.50 336.63 530.28 332.01 532.95 328.10" +
    "C535.56 324.26 539.72 321.70 544.23 320.74C548.44 319.85 552.88 320.09 557.16 320.08" +
    "C564.49 320.05 571.83 320.15 579.16 320.12C605.33 320.03 631.49 320.11 657.66 320.11" +
    "C663.03 320.11 668.80 319.58 674.06 320.86C682.85 323.01 688.77 330.89 686.70 340.00" +
    "C686.16 342.43 684.99 344.63 683.73 346.76C678.34 355.95 672.30 364.78 666.52 373.72" +
    "C658.10 386.73 649.83 399.84 641.46 412.88C636.34 420.88 631.26 428.91 626.09 436.87" +
    "C623.24 441.28 620.55 446.09 616.99 449.97C615.46 451.64 613.63 453.03 611.51 453.84" +
    "C610.78 454.12 610.00 454.22 609.27 454.47Z"

private const val SAT_LEFT =
    "M304.40 591.23C303.10 591.15 301.89 591.29 300.59 591.01C298.52 590.56 296.60 589.58 294.99 588.21" +
    "C289.90 583.85 289.66 577.11 289.65 570.91C289.65 568.24 289.64 565.58 289.61 562.91" +
    "C289.36 535.25 289.58 507.58 289.60 479.91C289.61 472.91 289.59 465.91 289.60 458.91" +
    "C289.61 454.35 289.23 449.49 290.55 445.06C292.06 439.97 296.08 435.87 301.43 435.05" +
    "C304.04 434.64 306.64 435.18 309.04 436.22C313.29 438.07 316.91 441.24 320.59 443.99" +
    "C326.47 448.38 332.31 452.81 338.15 457.23C352.77 468.29 367.41 479.31 381.98 490.42" +
    "C385.16 492.85 388.30 495.33 391.48 497.76C394.73 500.25 398.31 502.61 400.62 506.08" +
    "C402.54 508.94 403.38 512.42 402.66 515.82C402.05 518.74 400.33 521.21 398.21 523.26" +
    "C396.18 525.22 393.87 526.89 391.62 528.59C388.57 530.91 385.52 533.24 382.45 535.53" +
    "C372.98 542.61 363.47 549.65 354.01 556.76C345.89 562.86 337.75 568.95 329.70 575.14" +
    "C326.13 577.89 322.49 580.53 318.91 583.25C315.65 585.73 312.40 588.54 308.59 590.14" +
    "C307.21 590.72 305.84 590.88 304.40 591.23Z"

private const val SAT_RIGHT =
    "M722.46 591.21C721.66 591.13 720.85 591.23 720.04 591.12C717.76 590.81 715.61 589.90 713.64 588.72" +
    "C710.93 587.11 708.46 585.09 705.95 583.18C702.24 580.36 698.53 577.53 694.81 574.71" +
    "C682.06 565.07 669.31 555.41 656.51 545.82C649.30 540.43 642.09 535.06 634.93 529.60" +
    "C630.84 526.47 625.88 523.57 623.23 519.00C620.36 514.07 621.78 508.29 625.42 504.20" +
    "C627.31 502.09 629.61 500.42 631.86 498.73C637.46 494.53 642.93 490.17 648.51 485.94" +
    "C662.97 474.96 677.50 464.06 692.02 453.16C696.15 450.06 700.26 446.93 704.38 443.82" +
    "C709.09 440.27 714.06 435.59 720.19 434.95C726.24 434.31 731.73 438.36 733.79 443.92" +
    "C735.47 448.45 735.15 453.46 735.13 458.20C735.11 463.37 735.09 468.53 735.14 473.70" +
    "C735.20 480.37 735.05 487.03 735.04 493.70C735.02 498.36 735.25 503.02 735.23 507.69" +
    "C735.20 516.19 735.05 524.69 735.04 533.19C735.04 537.02 735.16 540.85 735.16 544.69" +
    "C735.16 550.19 735.05 555.68 735.12 561.18C735.16 564.52 735.15 567.85 735.09 571.18" +
    "C734.95 578.43 734.54 586.32 727.11 589.98C725.57 590.73 724.08 590.85 722.46 591.21Z"

private const val SAT_BOTTOM =
    "M673.36 706.41C668.08 707.06 662.84 706.99 657.52 706.99C651.35 706.99 645.19 706.99 639.02 706.98" +
    "C620.52 706.95 602.02 707.07 583.52 707.01C574.35 706.97 565.19 707.03 556.02 707.01" +
    "C550.79 707.00 545.24 707.46 540.11 706.24C534.84 705.00 529.99 701.60 527.76 696.56" +
    "C525.93 692.41 526.15 687.81 527.86 683.66C529.19 680.44 531.22 677.53 533.09 674.61" +
    "C535.42 670.96 537.72 667.29 540.09 663.66C547.10 652.92 553.97 642.07 560.88 631.27" +
    "C569.05 618.49 577.20 605.71 585.50 593.02C587.69 589.68 589.84 586.30 592.05 582.97" +
    "C593.69 580.51 595.31 577.92 597.50 575.91C600.92 572.79 605.82 571.74 610.25 573.00" +
    "C612.98 573.77 615.18 575.48 617.01 577.60C620.46 581.61 623.10 586.39 625.92 590.84" +
    "C630.03 597.31 634.21 603.73 638.32 610.20C647.62 624.82 656.96 639.41 666.28 654.02" +
    "C669.15 658.51 672.17 662.91 675.00 667.43C677.04 670.67 679.09 673.91 681.14 677.15" +
    "C685.38 683.84 689.33 690.32 684.92 698.13C682.97 701.59 679.84 704.19 676.13 705.60" +
    "C675.22 705.94 674.28 706.11 673.36 706.41Z"
