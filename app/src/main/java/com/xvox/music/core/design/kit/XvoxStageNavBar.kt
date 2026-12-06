package com.xvox.music.core.design.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.effects.XvoxGlassLevel
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal data class StageNavEntry(val key: Int, val label: String, val symbol: SfSymbol)

/** The glass material the Settings "Glass blur" level stands for. Shared by the bar and the mini player. */
internal fun xvoxNavBlurRadius(): Dp = when (XvoxGlassLevel.key) {
    "clear", "small" -> 4.dp
    "regular" -> 8.dp
    else -> 14.dp
}

/**
 * XVOX's navigation bar in PrismalAGSL's language: a liquid-glass capsule with a chromatic
 * droplet selection pill, 27.dp icons over labels, and the same fold-to-circle compact behaviour
 * XVOX already had. The bar and the search button frost wallpaper + page via one merged Prismal
 * source, so refraction follows the real pixels behind them.
 */
@Composable
internal fun BoxScope.StageNavBar(
    entries: List<StageNavEntry>,
    selectedKey: Int,
    compactProgress: () -> Float,
    onSelect: (Int) -> Unit,
    onExpand: () -> Unit,
    onSearch: () -> Unit,
    prismalBackdrop: PrismalBackdrop = xvoxClearGlassBackdrop(),
    maxBarWidth: Dp,
    controlHeight: Dp,
    gap: Dp,
    sideMargin: Dp,
) {
    val glass = LocalGlassColors.current
    val scope = rememberCoroutineScope()
    val count = entries.size
    val selectedIndex = entries.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val pillPos = remember { Animatable(selectedIndex.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    // One spring drives the whole pill, so its left and right edges can never disagree.
    LaunchedEffect(selectedIndex) {
        if (!dragging) {
            pillPos.animateTo(selectedIndex.toFloat(), spring(dampingRatio = .84f, stiffness = 420f))
        }
    }
    val pillScale by animateFloatAsState(
        targetValue = if (pressed || dragging) 1.07f else 1f,
        animationSpec = spring(dampingRatio = .62f, stiffness = Spring.StiffnessMedium),
        label = "pillScale"
    )
    val blur = xvoxNavBlurRadius()
    val p = compactProgress().coerceIn(0f, 1f)

    BoxWithConstraints(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(controlHeight)
    ) {
        val full = maxWidth - sideMargin * 2
        val barTotal = lerp(minOf(maxBarWidth, full), full, p)
        val capsuleW = lerp(barTotal - gap - controlHeight, controlHeight, p)
        val left = (maxWidth - barTotal) / 2

        Box(Modifier.offset(x = left).width(capsuleW).height(controlHeight)) {
            PrismalGlassSurface(
                modifier = Modifier.fillMaxSize().xvoxGlassRim(CircleShape),
                backdrop = prismalBackdrop,
                shape = { PrismalCapsule() },
                blurRadius = blur,
                tintAlpha = .38f,
                refractionHeightPx = 16f,
                refractionAmountPx = 28f
            ) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val inset = 4.dp
                    val slotW = (capsuleW - inset * 2) / count
                    val slotPx = with(LocalDensity.current) { slotW.toPx() }
                    val insetPx = with(LocalDensity.current) { inset.toPx() }
                    val compact by rememberUpdatedState(p > .5f)
                    val slotNow by rememberUpdatedState(slotPx)
                    val countNow by rememberUpdatedState(count)

                    // Selection pill: a liquid droplet with chromatic aberration at the edge.
                    val pillH = controlHeight - inset * 2
                    val pillW = lerp(slotW, controlHeight - inset * 2, p)
                    val pillCenter = lerp(inset + slotW * (pillPos.value + .5f), capsuleW / 2, p)
                    PrismalGlassSurface(
                        modifier = Modifier
                            .offset(x = pillCenter - pillW / 2, y = inset)
                            .size(pillW, pillH)
                            .graphicsLayer { scaleX = pillScale; scaleY = pillScale },
                        backdrop = prismalBackdrop,
                        shape = { PrismalCapsule() },
                        blurRadius = blur + 2.dp,
                        tintAlpha = .52f,
                        chromaticAberration = .45f,
                        depthEffect = true,
                        refractionHeightPx = 14f,
                        refractionAmountPx = 14f
                    ) {
                        Box(Modifier.fillMaxSize().background(glass.content.copy(alpha = .08f)))
                    }

                    entries.forEachIndexed { index, entry ->
                        val isSelected = index == selectedIndex
                        val center = lerp(
                            inset + slotW * (index + .5f),
                            if (isSelected) capsuleW / 2 else inset + slotW * (index + .5f),
                            p
                        )
                        val tint = if (isSelected) glass.accent else glass.content.copy(alpha = .72f)
                        Column(
                            modifier = Modifier
                                .offset(x = center - slotW / 2)
                                .width(slotW)
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (isSelected) 1f else 1f - p },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SfIcon(entry.symbol, entry.label, tint = tint, size = 27.dp)
                            Text(
                                entry.label,
                                color = tint,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.graphicsLayer { alpha = 1f - p }
                            )
                        }
                    }

                    // Tap a tab, or press and slide the pill across them.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        pressed = true
                                        tryAwaitRelease()
                                        pressed = false
                                    },
                                    onTap = { offset ->
                                        if (compact) {
                                            onExpand()
                                        } else {
                                            val idx = ((offset.x - insetPx) / slotNow).toInt().coerceIn(0, countNow - 1)
                                            onSelect(entries[idx].key)
                                        }
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = { if (!compact) dragging = true },
                                    onDragEnd = {
                                        if (dragging) {
                                            dragging = false
                                            val idx = pillPos.value.roundToInt().coerceIn(0, countNow - 1)
                                            scope.launch { pillPos.animateTo(idx.toFloat(), spring(dampingRatio = .84f, stiffness = 420f)) }
                                            onSelect(entries[idx].key)
                                        }
                                    },
                                    onDragCancel = {
                                        dragging = false
                                        scope.launch { pillPos.animateTo(selectedIndex.toFloat(), spring(dampingRatio = .84f, stiffness = 420f)) }
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        if (dragging) {
                                            change.consume()
                                            val f = ((change.position.x - insetPx) / slotNow - .5f).coerceIn(0f, (countNow - 1).toFloat())
                                            scope.launch { pillPos.snapTo(f) }
                                        }
                                    }
                                )
                            }
                    )
                }
            }
        }

        // Search button, a Prismal glass circle beside the bar.
        PrismalGlassSurface(
            modifier = Modifier
                .offset(x = left + barTotal - controlHeight)
                .size(controlHeight)
                .xvoxGlassRim(CircleShape),
            backdrop = prismalBackdrop,
            shape = { PrismalCapsule() },
            onClick = onSearch,
            blurRadius = blur,
            tintAlpha = .40f,
            chromaticAberration = .25f
        ) {
            SfIcon(SfSymbol.Search, "Search", tint = glass.content, size = 27.dp)
        }
    }
}
