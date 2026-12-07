package com.xvox.music.core.design.kit

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.effects.XvoxGlassLevel
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol

internal data class StageNavEntry(val key: Int, val label: String, val symbol: SfSymbol)

/** The glass material the Settings "Glass blur" level stands for. Shared by the bar and the mini player. */
internal fun xvoxNavBlurRadius(): Dp = when (XvoxGlassLevel.key) {
    "clear", "small" -> 4.dp
    "regular" -> 8.dp
    else -> 14.dp
}

/** Prismal ke default surface tint. */
@Composable
internal fun xvoxPrismalSurface(): Color =
    if (XvoxTheme.colors.isLight) Color(0xFFFAFAFA).copy(alpha = .4f) else Color(0xFF121212).copy(alpha = .4f)

/** Round Prismal button with its icon exactly in the centre. */
@Composable
private fun StageGlassCircle(
    backdrop: PrismalBackdrop,
    symbol: SfSymbol,
    label: String,
    tint: Color,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val latest by rememberUpdatedState(onClick)
    val stable = remember { { latest() } }
    PrismalGlassSurface(
        backdrop = backdrop,
        modifier = modifier.size(size),
        shape = { PrismalCapsule() },
        onClick = stable,
        blurRadius = xvoxNavBlurRadius(),
        surfaceColor = xvoxPrismalSurface(),
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 28.dp.toPx() }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SfIcon(symbol, label, tint = tint, size = 27.dp)
        }
    }
}

/**
 * The real PrismalGlassBottomTabs (droplet pill, drag, stretch, lens). On scroll it fades into a
 * circle showing the current tab, with the search circle beside it.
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
    val selectedIndex by rememberUpdatedState(entries.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0))
    val select by rememberUpdatedState(onSelect)
    val indexProvider = remember { { selectedIndex } }
    val p = compactProgress().coerceIn(0f, 1f)

    BoxWithConstraints(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(controlHeight)
    ) {
        val full = maxWidth - sideMargin * 2
        val restTotal = minOf(maxBarWidth, full)
        val barTotal = lerp(restTotal, full, p)
        val barWidth = restTotal - gap - controlHeight
        val left = (maxWidth - barTotal) / 2

        if (p < .5f) {
            Box(
                Modifier
                    .offset(x = left)
                    .width(barWidth)
                    .requiredHeight(64.dp)
                    .graphicsLayer { alpha = 1f - p * 2f }
                    // Droplet selected tab ko dhak leta hai: uska dobara tap yahan se bhejte hain.
                    .pointerInput(entries.size) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                if (!change.pressed) {
                                    val inset = 4.dp.toPx()
                                    val slot = ((down.position.x - inset) / ((size.width - inset * 2) / entries.size))
                                        .toInt().coerceIn(0, entries.size - 1)
                                    if (!moved && slot == selectedIndex) select(entries[slot].key)
                                    break
                                }
                            }
                        }
                    }
            ) {
                PrismalGlassBottomTabs(
                    selectedTabIndex = indexProvider,
                    onTabSelected = { index -> if (index != selectedIndex) select(entries[index].key) },
                    backdrop = prismalBackdrop,
                    tabsCount = entries.size,
                    modifier = Modifier.width(barWidth),
                    blurRadius = xvoxNavBlurRadius(),
                    dropletContentTint = glass.accent
                ) {
                    entries.forEachIndexed { index, entry ->
                        PrismalGlassBottomTab(onClick = { if (index != selectedIndex) select(entry.key) }) {
                            SfIcon(entry.symbol, entry.label, tint = glass.content, size = 25.dp)
                            Text(
                                entry.label,
                                color = glass.content,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else {
            val current = entries[selectedIndex]
            StageGlassCircle(
                backdrop = prismalBackdrop,
                symbol = current.symbol,
                label = current.label,
                tint = glass.accent,
                size = controlHeight,
                onClick = onExpand,
                modifier = Modifier.offset(x = left).graphicsLayer { alpha = p * 2f - 1f }
            )
        }

        StageGlassCircle(
            backdrop = prismalBackdrop,
            symbol = SfSymbol.Search,
            label = "Search",
            tint = glass.content,
            size = controlHeight,
            onClick = onSearch,
            modifier = Modifier.offset(x = left + barTotal - controlHeight)
        )
    }
}
