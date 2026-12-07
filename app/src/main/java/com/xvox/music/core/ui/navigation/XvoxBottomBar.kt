package com.xvox.music.core.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.chrome.LocalXvoxChromeStyle
import com.xvox.music.core.ui.chrome.parseHexColor
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import com.xvox.music.core.ui.haptics.LocalXvoxHaptics
import com.xvox.music.core.ui.icons.painterResource

/** Prismal tab bar ki fixed height (andar ka droplet 56dp). */
private val PrismalBarHeight = 64.dp

/** Search / dock circle: Prismal glass with its own press ripple and stretch motion. */
@Composable
fun XvoxNavCircle(
    iconRes: Int,
    selected: Boolean,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = XvoxTheme.colors
    val chrome = LocalXvoxChromeStyle.current
    val density = LocalDensity.current
    val latestClick by rememberUpdatedState(onClick)
    val stableClick = remember { { latestClick() } }
    val surface = if (colors.background.luminance() < .5f) Color(0xFF121212).copy(alpha = .4f)
    else Color(0xFFFAFAFA).copy(alpha = .4f)
    val tint by animateColorAsState(
        if (selected) (parseHexColor(chrome.pillIconColor) ?: colors.primaryAccent) else colors.primaryText,
        tween(220), label = "navCircleTint"
    )
    PrismalGlassSurface(
        backdrop = xvoxClearGlassBackdrop(),
        modifier = modifier.requiredSize(size),
        shape = { PrismalCapsule() },
        onClick = stableClick,
        blurRadius = 4.dp,
        surfaceColor = surface,
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 28.dp.toPx() }
    ) {
        Image(
            painterResource(iconRes), contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.align(Alignment.Center).size(26.dp)
        )
    }
}

@Composable
fun XvoxBottomBar(
    selected: XvoxNavTab,
    onSelected: (XvoxNavTab) -> Unit,
    onSearch: (() -> Unit)? = null,
    searchSelected: Boolean = false,
    pillActive: Boolean = true,
    @Suppress("UNUSED_PARAMETER") onLongPressSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = XvoxTheme.colors
    val chrome = LocalXvoxChromeStyle.current
    val haptics = LocalXvoxHaptics.current
    val configuration = LocalConfiguration.current
    val tabs = XvoxNavTab.entries
    val navBarHeight = chrome.navigationBarHeight.coerceIn(52f, 88f).dp
    val gap = 10.dp
    val searchExtra = if (onSearch != null) PrismalBarHeight + gap else 0.dp
    val available = (configuration.screenWidthDp.dp - 24.dp - searchExtra).coerceAtLeast(190.dp)
    val barWidth = (chrome.navigationBarWidth.coerceIn(190f, 380f) + 70f).dp.coerceAtMost(available)
    val landscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val placementY = if (landscape) 31.5.dp else 10.5.dp
    val hostHeight = if (landscape) navBarHeight else navBarHeight + 20.dp
    val topOffset = if (landscape) 0.dp else XvoxNavigationGeometry.hostOverflow

    val accent = parseHexColor(chrome.pillIconColor) ?: colors.primaryAccent
    val inactive = colors.primaryText

    val selectedIndex by rememberUpdatedState(tabs.indexOf(selected))
    val latestSelect by rememberUpdatedState(onSelected)
    val indexProvider = remember { { selectedIndex } }

    Box(
        modifier
            .offset(
                x = chrome.navigationBarOffsetX.coerceIn(-220f, 220f).dp,
                y = placementY + chrome.navigationBarOffsetY.coerceIn(-260f, 260f).dp
            )
            .width(barWidth + searchExtra)
            .height(hostHeight)
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(y = topOffset)
                .width(barWidth)
                .height(navBarHeight),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .width(barWidth)
                    .requiredHeight(PrismalBarHeight)
                    // Selected tab ke upar droplet hota hai, isliye uska dobara tap yahan pakadte hain
                    // (Search page se wapas aane ke liye zaroori).
                    .pointerInput(tabs.size) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                if (!change.pressed) {
                                    val inset = 4.dp.toPx()
                                    val slot = ((down.position.x - inset) / ((size.width - inset * 2) / tabs.size))
                                        .toInt().coerceIn(0, tabs.size - 1)
                                    if (!moved && slot == selectedIndex) {
                                        haptics.tap()
                                        latestSelect(tabs[slot])
                                    }
                                    break
                                }
                            }
                        }
                    }
            ) {
                PrismalGlassBottomTabs(
                    selectedTabIndex = indexProvider,
                    onTabSelected = { index -> if (index != selectedIndex) latestSelect(tabs[index]) },
                    backdrop = xvoxClearGlassBackdrop(),
                    tabsCount = tabs.size,
                    dropletContentTint = if (pillActive) accent else inactive,
                    modifier = Modifier.width(barWidth)
                ) {
                    tabs.forEachIndexed { index, tab ->
                        PrismalGlassBottomTab(onClick = {
                            if (index != selectedIndex) {
                                haptics.tap()
                                latestSelect(tab)
                            }
                        }) {
                            Image(
                                painterResource(tab.icon), contentDescription = tab.label,
                                colorFilter = ColorFilter.tint(inactive),
                                modifier = Modifier.size(if (chrome.navigationLabels) 22.dp else 26.dp)
                            )
                            if (chrome.navigationLabels) {
                                Text(
                                    tab.label, color = inactive, fontSize = 10.sp, lineHeight = 12.sp,
                                    fontWeight = FontWeight.Medium, maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        if (onSearch != null) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(y = topOffset).size(PrismalBarHeight, navBarHeight),
                contentAlignment = Alignment.Center
            ) {
                XvoxNavCircle(R.drawable.ic_xvox_search, searchSelected, PrismalBarHeight, onSearch)
            }
        }
    }
}
