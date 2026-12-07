package com.xvox.music.core.design.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol

/** Which navigation bar the app draws. iOS is the Prismal droplet bar. */
internal enum class XvoxNavStyle {
    Xvox,
    Ios,
    Material;

    companion object {
        fun of(value: String): XvoxNavStyle = when (value.lowercase()) {
            "xvox" -> Xvox
            "material" -> Material
            else -> Ios
        }
    }
}

/**
 * The navigation bar in whichever style Settings has chosen:
 * XVOX (a white capsule of text labels with the active one in an accent pill),
 * iOS (the Prismal droplet bar) and Material (icon + label pill with a round search button).
 */
@Composable
internal fun BoxScope.StageNavBarHost(
    style: XvoxNavStyle,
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
    when (style) {
        XvoxNavStyle.Ios -> StageNavBar(
            entries = entries,
            selectedKey = selectedKey,
            compactProgress = compactProgress,
            onSelect = onSelect,
            onExpand = onExpand,
            onSearch = onSearch,
            prismalBackdrop = prismalBackdrop,
            maxBarWidth = maxBarWidth,
            controlHeight = controlHeight,
            gap = gap,
            sideMargin = sideMargin
        )

        XvoxNavStyle.Xvox -> StageXvoxNavBar(
            entries = entries,
            selectedKey = selectedKey,
            compactProgress = compactProgress,
            onSelect = onSelect,
            onExpand = onExpand,
            maxBarWidth = maxBarWidth,
            controlHeight = controlHeight,
            sideMargin = sideMargin
        )

        XvoxNavStyle.Material -> StageMaterialNavBar(
            entries = entries,
            selectedKey = selectedKey,
            compactProgress = compactProgress,
            onSelect = onSelect,
            onExpand = onExpand,
            onSearch = onSearch,
            maxBarWidth = maxBarWidth,
            controlHeight = controlHeight,
            gap = gap,
            sideMargin = sideMargin
        )
    }
}

/** One round, solid button that matches the solid bars (not the glass ones). */
@Composable
private fun SolidCircle(
    symbol: SfSymbol,
    label: String,
    size: Dp,
    panel: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .size(size)
            .shadow(12.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(panel)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        SfIcon(symbol, label, tint = tint, size = 25.dp)
    }
}

/**
 * XVOX: one white capsule, text-only tabs, the active tab sitting in an accent pill.
 * Search stays reachable from the profile menu in this style, exactly as the reference has no
 * separate search control.
 */
@Composable
private fun BoxScope.StageXvoxNavBar(
    entries: List<StageNavEntry>,
    selectedKey: Int,
    compactProgress: () -> Float,
    onSelect: (Int) -> Unit,
    onExpand: () -> Unit,
    maxBarWidth: Dp,
    controlHeight: Dp,
    sideMargin: Dp
) {
    val colors = XvoxTheme.colors
    val p = compactProgress().coerceIn(0f, 1f)
    val panel = if (colors.isLight) Color.White else Color(0xFF1C1C1E)
    val label = colors.primaryText
    val activePill = colors.primaryAccent.copy(alpha = if (colors.isLight) .26f else .34f)
    val selectedIndex = entries.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)

    BoxWithConstraints(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(controlHeight)
    ) {
        val barWidth = minOf(maxBarWidth, maxWidth - sideMargin * 2)
        val left = (maxWidth - barWidth) / 2

        if (p < .5f) {
            Row(
                Modifier
                    .offset(x = left)
                    .width(barWidth)
                    .height(controlHeight)
                    .graphicsLayer { alpha = 1f - p * 2f }
                    .shadow(14.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(panel)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.forEach { entry ->
                    val active = entry.key == selectedKey
                    val interaction = remember(entry.key) { MutableInteractionSource() }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .clip(CircleShape)
                            .background(if (active) activePill else Color.Transparent)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { if (!active) onSelect(entry.key) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            entry.label,
                            color = label,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        } else {
            SolidCircle(
                symbol = entries[selectedIndex].symbol,
                label = entries[selectedIndex].label,
                size = controlHeight,
                panel = panel,
                tint = label,
                onClick = onExpand,
                modifier = Modifier.offset(x = left).graphicsLayer { alpha = p * 2f - 1f }
            )
        }
    }
}

/**
 * Material: a white capsule where the active tab grows into a grey pill with its icon and label,
 * and the other tabs stay as bare icons. The round button beside it opens search.
 */
@Composable
private fun BoxScope.StageMaterialNavBar(
    entries: List<StageNavEntry>,
    selectedKey: Int,
    compactProgress: () -> Float,
    onSelect: (Int) -> Unit,
    onExpand: () -> Unit,
    onSearch: () -> Unit,
    maxBarWidth: Dp,
    controlHeight: Dp,
    gap: Dp,
    sideMargin: Dp
) {
    val colors = XvoxTheme.colors
    val p = compactProgress().coerceIn(0f, 1f)
    val panel = if (colors.isLight) Color.White else Color(0xFF1C1C1E)
    val activePill = if (colors.isLight) Color(0xFFF0F0F0) else Color(0xFF2C2C2E)
    val label = colors.primaryText
    val idle = label.copy(alpha = .55f)
    val selectedIndex = entries.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)

    BoxWithConstraints(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(controlHeight)
    ) {
        val total = minOf(maxBarWidth, maxWidth - sideMargin * 2)
        val pillWidth = (total - gap - controlHeight).coerceAtLeast(controlHeight * 2)
        val left = (maxWidth - total) / 2

        if (p < .5f) {
            Box(
                Modifier
                    .offset(x = left)
                    .width(total)
                    .height(controlHeight)
                    .graphicsLayer { alpha = 1f - p * 2f }
            ) {
                Row(
                    Modifier
                        .width(pillWidth)
                        .height(controlHeight)
                        .shadow(14.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(panel)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    entries.forEach { entry ->
                        val active = entry.key == selectedKey
                        val interaction = remember(entry.key) { MutableInteractionSource() }
                        Row(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(vertical = 6.dp)
                                .clip(CircleShape)
                                .background(if (active) activePill else Color.Transparent)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = { if (!active) onSelect(entry.key) }
                                ),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SfIcon(
                                entry.symbol,
                                entry.label,
                                tint = if (active) label else idle,
                                size = 24.dp
                            )
                            if (active) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    entry.label,
                                    color = label,
                                    fontSize = 15.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                SolidCircle(
                    symbol = SfSymbol.Search,
                    label = "Search",
                    size = controlHeight,
                    panel = panel,
                    tint = label,
                    onClick = onSearch,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        } else {
            SolidCircle(
                symbol = entries[selectedIndex].symbol,
                label = entries[selectedIndex].label,
                size = controlHeight,
                panel = panel,
                tint = label,
                onClick = onExpand,
                modifier = Modifier.offset(x = left).graphicsLayer { alpha = p * 2f - 1f }
            )
        }
    }
}
