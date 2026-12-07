package com.lxzrvi.xvox.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.xvox.music.core.design.kit.xvoxNavBlurRadius
import com.xvox.music.core.design.kit.xvoxPrismalSurface
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class NavStyle {
    XVOX,
    IOS,
    MATERIAL;

    companion object {
        fun of(value: String?): NavStyle = when (value?.lowercase()) {
            "xvox" -> XVOX
            "material" -> MATERIAL
            else -> IOS
        }
    }
}

class NavItem(
    val label: String,
    val badge: Int = 0,
    val icon: @Composable (tint: Color, active: Boolean) -> Unit = { _, _ -> },
)

/* ───────────────────────── scroll behaviour ───────────────────────── */

@Stable
class BottomBarScroll(private val rangePx: Float = 420f) {
    /** 0 = dock expanded, 1 = dock folded into the bar */
    var hidden by mutableFloatStateOf(0f)
        private set

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y != 0f) hidden = (hidden - available.y / rangePx).coerceIn(0f, 1f)
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val target = if (hidden > 0.5f) 1f else 0f
            animate(hidden, target, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> hidden = v }
            return Velocity.Zero
        }
    }

    fun show() { hidden = 0f }
}

/* ───────────────────────── sizes ───────────────────────── */

private fun barH(s: NavStyle): Dp = when (s) {
    NavStyle.XVOX -> 62.dp
    NavStyle.IOS -> 64.dp
    NavStyle.MATERIAL -> 62.dp
}

private fun miniH(s: NavStyle): Dp = when (s) {
    NavStyle.XVOX -> 60.dp
    NavStyle.IOS -> 58.dp
    NavStyle.MATERIAL -> 56.dp
}

/** Equal inset on every side of a bar, shared by all three styles. */
private val BarInset = 5.dp
private val ChromeGap = 8.dp
private val SideGap = 16.dp

/* ───────────────────────── surfaces ───────────────────────── */

@Composable
private fun GlassPanel(
    shape: Shape,
    modifier: Modifier = Modifier,
    elevation: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    PrismalGlassSurface(
        backdrop = xvoxClearGlassBackdrop(),
        modifier = modifier.shadow(elevation, shape, clip = false),
        shape = { shape },
        blurRadius = xvoxNavBlurRadius(),
        surfaceColor = xvoxPrismalSurface(),
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 28.dp.toPx() },
        content = content
    )
}

@Composable
private fun GlassCircle(
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    PrismalGlassSurface(
        backdrop = xvoxClearGlassBackdrop(),
        modifier = modifier.size(size).shadow(10.dp, CircleShape, clip = false),
        shape = { CircleShape },
        onClick = onClick,
        blurRadius = xvoxNavBlurRadius(),
        surfaceColor = xvoxPrismalSurface(),
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 28.dp.toPx() },
        content = content
    )
}

@Composable
private fun SolidPanel(
    shape: Shape,
    modifier: Modifier = Modifier,
    fill: Color,
    elevation: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier
            .shadow(elevation, shape, clip = false)
            .clip(shape)
            .background(fill, shape),
        content = content
    )
}

@Composable
private fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        enabled = enabled,
        onClick = onClick
    )

/* ───────────────────────── sliding strip ───────────────────────── */

/**
 * Equal slots, or one growing slot (extra > 0). The pill keeps the same inset on all four sides
 * while it travels and while it grows, so it never touches the bar edge.
 */
@Composable
fun SlidingStrip(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    extra: Float = 0f,
    inset: Dp = BarInset,
    pressScale: Float = 0.06f,
    enabled: Boolean = true,
    indicator: @Composable (pressed: Float) -> Unit,
    item: @Composable (index: Int, closeness: Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val density = LocalDensity.current
    val insetPx = with(density) { inset.toPx() }
    // Soft and quick: the pill reads as if it is being carried by the finger.
    val spec = remember { spring<Float>(dampingRatio = 0.9f, stiffness = 420f) }
    val curSelected by rememberUpdatedState(selected)
    val curOnSelect by rememberUpdatedState(onSelect)

    val anim = remember { Animatable(selected.toFloat()) }
    var touching by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(selected.toFloat()) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val pos = if (touching) dragPos else anim.value
    val pressed by animateFloatAsState(if (touching) 1f else 0f, spring(0.7f, 500f), label = "press")

    LaunchedEffect(selected) { if (!touching) anim.animateTo(selected.toFloat(), spec) }

    val trackPx = (widthPx - 2 * insetPx).coerceAtLeast(1f)
    val unit = (trackPx / (count + extra)).coerceAtLeast(1f)
    val stepPx = unit * (1f + extra / 2f)

    fun w(i: Int, p: Float) = 1f + extra * max(0f, 1f - abs(p - i))
    fun left(i: Int, p: Float): Float { var s = 0f; for (j in 0 until i) s += w(j, p); return s }
    fun slotAt(x: Float, p: Float): Int {
        var acc = 0f
        for (i in 0 until count) { acc += w(i, p) * unit; if (x <= acc) return i }
        return count - 1
    }

    val lo = floor(pos).toInt().coerceIn(0, count - 1)
    val hi = (lo + 1).coerceAtMost(count - 1)
    val t = (pos - lo).coerceIn(0f, 1f)
    val rawWidth = lerp(w(lo, pos), w(hi, pos), t) * unit
    val rawLeft = lerp(left(lo, pos), left(hi, pos), t) * unit
    val indWidth = rawWidth.coerceIn(1f, trackPx)
    val indLeft = (insetPx + rawLeft).coerceIn(insetPx, insetPx + trackPx - indWidth)

    val gesture = if (!enabled) Modifier else Modifier.pointerInput(count, unit, extra) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            touching = true
            dragPos = anim.value
            scope.launch { anim.stop() }
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            val tapIdx = slotAt(down.position.x - insetPx, dragPos)
            var totalDx = 0f
            var lastIdx = dragPos.roundToInt()

            drag(down.id) { change ->
                val dx = change.positionChange().x
                totalDx += dx
                tracker.addPosition(change.uptimeMillis, change.position)
                // Lighter follow than before: a short drag already moves the pill.
                dragPos = (dragPos + dx / (stepPx * 0.82f)).coerceIn(0f, count - 1f)
                val idx = dragPos.roundToInt()
                if (idx != lastIdx) {
                    lastIdx = idx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (abs(totalDx) > touchSlop * 0.6f) change.consume()
            }

            val moved = abs(totalDx) > touchSlop * 0.6f
            val vx = tracker.calculateVelocity().x
            val target = if (!moved) tapIdx
            else (dragPos + vx / stepPx * 0.22f).roundToInt().coerceIn(0, count - 1)
            val from = dragPos
            scope.launch {
                anim.snapTo(from)
                touching = false
                anim.animateTo(target.toFloat(), spec)
            }
            if (target != curSelected) curOnSelect(target)
        }
    }

    Box(
        modifier
            .onSizeChanged { widthPx = it.width.toFloat() }
            .then(gesture)
    ) {
        Box(
            Modifier
                .offset { IntOffset(indLeft.roundToInt(), 0) }
                .width(with(density) { indWidth.toDp() })
                .fillMaxHeight()
                .padding(inset)
                .graphicsLayer {
                    val s = 1f + pressScale * pressed
                    scaleX = s; scaleY = s
                }
        ) { indicator(pressed) }

        Row(Modifier.fillMaxSize().padding(inset)) {
            for (i in 0 until count) {
                val c = max(0f, 1f - abs(pos - i))
                Box(
                    Modifier.weight(w(i, pos)).fillMaxHeight().clipToBounds(),
                    contentAlignment = Alignment.Center
                ) { item(i, c) }
            }
        }
    }
}

private fun Modifier.revealWidth(f: Float): Modifier = this
    .layout { m, c ->
        val p = m.measure(c.copy(minWidth = 0, maxWidth = Constraints.Infinity))
        val w = (p.width * f).roundToInt()
        layout(w, p.height) { p.place(0, 0) }
    }
    .clipToBounds()
    .alpha(f)

/* ───────────────────────── strips ───────────────────────── */

/** XVOX: the selected slot grows to show its label; the icon takes the accent colour. */
@Composable
private fun XvoxStrip(
    items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean,
    enabled: Boolean, accent: Color, modifier: Modifier,
) {
    val on = if (dark) Color.White else Color.Black
    val off = if (dark) Color(0xFF9A9AA0) else Color(0xFF8E8E93)
    val family = LocalTextStyle.current.fontFamily
    SlidingStrip(
        count = items.size, selected = selected, onSelect = onSelect, modifier = modifier,
        extra = 1.0f, inset = BarInset, enabled = enabled,
        indicator = {
            Box(
                Modifier.fillMaxSize().background(
                    if (dark) Color.White.copy(0.18f) else Color.Black.copy(0.07f), CircleShape
                )
            )
        },
        item = { i, c ->
            val nav = items[i]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                nav.icon(lerpColor(off, accent, c), c > 0.5f)
                Box(Modifier.revealWidth(c)) {
                    BasicText(
                        nav.label,
                        modifier = Modifier.padding(start = BarInset),
                        style = TextStyle(
                            color = accent,
                            fontFamily = family,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    )
}

/** iOS: straight Prismal. Taps and drags are handled by the Prismal bar itself. */
@Composable
private fun IosStrip(
    items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean,
    accent: Color, modifier: Modifier,
) {
    val current by rememberUpdatedState(selected)
    val indexProvider = remember(current) { { current } }
    val idle = if (dark) Color.White.copy(0.75f) else Color(0xCC3C3C43)
    val family = LocalTextStyle.current.fontFamily
    PrismalGlassBottomTabs(
        selectedTabIndex = indexProvider,
        onTabSelected = { index -> onSelect(index) },
        backdrop = xvoxClearGlassBackdrop(),
        tabsCount = items.size,
        modifier = modifier,
        blurRadius = xvoxNavBlurRadius(),
        dropletContentTint = accent
    ) {
        items.forEachIndexed { index, nav ->
            PrismalGlassBottomTab(onClick = { onSelect(index) }) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    nav.icon(if (index == current) accent else idle, index == current)
                    BasicText(
                        nav.label,
                        style = TextStyle(
                            color = if (index == current) accent else idle,
                            fontFamily = family,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    }
}

/* ───────────────────────── chrome ───────────────────────── */

@Composable
fun XvoxBottomChrome(
    style: NavStyle,
    dark: Boolean,
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    scroll: BottomBarScroll,
    modifier: Modifier = Modifier,
    iosAccent: Color = Color(0xFF0A84FF),
    materialAccent: Color = Color(0xFFB7F09A),
    materialOnAccent: Color = Color(0xFF0B0B0B),
    onSearch: () -> Unit = {},
    searchIcon: @Composable (tint: Color) -> Unit = {},
    miniPlayer: (@Composable (Modifier) -> Unit)? = null,
) {
    val p = scroll.hidden.coerceIn(0f, 1f)
    Column(
        modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = SideGap, end = SideGap, bottom = 12.dp)
    ) {
        when (style) {
            NavStyle.MATERIAL -> MaterialDock(
                dark = dark, items = items, selected = selected, onSelect = onSelect, p = p,
                accent = materialAccent, onAccent = materialOnAccent,
                onSearch = onSearch, searchIcon = searchIcon, miniPlayer = miniPlayer
            )
            NavStyle.IOS, NavStyle.XVOX -> PillChrome(
                dark = dark, items = items, selected = selected, onSelect = onSelect, p = p,
                accent = iosAccent, style = style, onExpand = { scroll.show() },
                onSearch = onSearch, searchIcon = searchIcon, miniPlayer = miniPlayer
            )
        }
    }
}

/**
 * Material You dock, as in the reference: a solid bar of tab chips that grow with the selection,
 * the mini player pill sitting on top of it, and a compact capsule once the pill has folded away.
 */
@Composable
private fun MaterialDock(
    dark: Boolean,
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    p: Float,
    accent: Color,
    onAccent: Color,
    onSearch: () -> Unit,
    searchIcon: @Composable (tint: Color) -> Unit,
    miniPlayer: (@Composable (Modifier) -> Unit)?,
) {
    val navH = barH(NavStyle.MATERIAL)
    val miniHeight = miniH(NavStyle.MATERIAL)
    val fold = 0.5f
    val folded = p > fold
    val fill = if (dark) Color(0xFF1C1C1E) else Color.White
    val label = if (dark) Color.White else Color(0xFF0B0B0B)
    val idle = label.copy(alpha = .55f)
    val family = LocalTextStyle.current.fontFamily
    val space by animateDpAsState(
        targetValue = if (folded) 0.dp else miniHeight + ChromeGap,
        animationSpec = spring(dampingRatio = .86f, stiffness = Spring.StiffnessMediumLow),
        label = "materialSpace"
    )

    Box(Modifier.fillMaxWidth().height(space + navH)) {
        // The bar stays; only its contents change as the pill folds in.
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navH),
            horizontalArrangement = Arrangement.spacedBy(ChromeGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SolidPanel(shape = CircleShape, fill = fill, elevation = 12.dp, modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, nav ->
                        val active = index == selected
                        val w by animateDpAsState(
                            targetValue = if (active) 96.dp else 44.dp,
                            animationSpec = spring(dampingRatio = .82f, stiffness = Spring.StiffnessMediumLow),
                            label = "chipW"
                        )
                        val bg by animateColorAsState(
                            targetValue = if (active) accent else Color.Transparent,
                            label = "chipBg"
                        )
                        Box(
                            Modifier
                                .height(44.dp)
                                .width(w)
                                .clip(CircleShape)
                                .background(bg, CircleShape)
                                .tap { if (!active) onSelect(index) },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                nav.icon(if (active) onAccent else idle, active)
                                if (active) {
                                    Spacer(Modifier.width(6.dp))
                                    BasicText(
                                        nav.label,
                                        style = TextStyle(
                                            color = onAccent, fontFamily = family,
                                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1, softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
            SolidPanel(shape = CircleShape, fill = fill, elevation = 12.dp) {
                Box(Modifier.size(navH).tap(onClick = onSearch), contentAlignment = Alignment.Center) {
                    searchIcon(label)
                }
            }
        }

        // Mini player pill: folds down into the bar and shrinks into the capsule.
        if (miniPlayer != null && !folded) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(miniHeight)
                    .graphicsLayer {
                        translationY = p / fold * (miniHeight.toPx() + ChromeGap.toPx())
                        val s = 1f - .18f * (p / fold)
                        scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(.5f, 1f)
                        alpha = (1f - 1.4f * (p / fold)).coerceIn(0f, 1f)
                    }
            ) { miniPlayer(Modifier.fillMaxWidth()) }
        }
    }
}

/**
 * XVOX and iOS: a pill beside the search circle. On scroll the pill travels to the right while the
 * mini player drops away, and the two circles take over.
 */
@Composable
private fun PillChrome(
    dark: Boolean,
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    p: Float,
    accent: Color,
    style: NavStyle,
    onExpand: () -> Unit,
    onSearch: () -> Unit,
    searchIcon: @Composable (tint: Color) -> Unit,
    miniPlayer: (@Composable (Modifier) -> Unit)?,
) {
    val navH = barH(style)
    val miniHeight = miniH(style)
    val folded = p > 0.5f
    val iconTint = if (dark) Color.White else Color.Black
    val current = items[selected.coerceIn(0, items.lastIndex)]
    val enter = ((0.5f - p) / 0.5f).coerceIn(0f, 1f)
    val settle = ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
    val space by animateDpAsState(
        targetValue = if (folded) 0.dp else miniHeight + ChromeGap,
        animationSpec = spring(dampingRatio = .86f, stiffness = Spring.StiffnessMediumLow),
        label = "pillSpace"
    )

    Box(Modifier.fillMaxWidth().height(space + navH)) {
        if (!folded) {
            if (miniPlayer != null) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(miniHeight)
                        .graphicsLayer {
                            // Drops down as the page scrolls away.
                            translationY = p * 2f * (miniHeight.toPx() + ChromeGap.toPx())
                            alpha = enter
                        }
                ) { miniPlayer(Modifier.fillMaxWidth()) }
            }
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navH)
                    .graphicsLayer {
                        // The bar travels right as it goes.
                        translationX = (1f - enter) * 34.dp.toPx()
                        alpha = enter
                    },
                horizontalArrangement = Arrangement.spacedBy(ChromeGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (style == NavStyle.IOS) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        IosStrip(items, selected, onSelect, dark, accent, Modifier.fillMaxWidth().height(navH))
                    }
                } else {
                    GlassPanel(shape = CircleShape, modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.fillMaxSize()) {
                            XvoxStrip(items, selected, onSelect, dark, true, accent, Modifier.fillMaxSize())
                        }
                    }
                }
                GlassCircle(size = navH, onClick = onSearch) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { searchIcon(iconTint) }
                }
            }
        } else {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(navH)
                    .graphicsLayer { alpha = settle },
                horizontalArrangement = Arrangement.spacedBy(ChromeGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // XVOX: mini player first, then the tab circle, then search.
                // iOS: the tab circle leads, then the centred mini player.
                val miniFirst = style == NavStyle.XVOX
                if (miniFirst && miniPlayer != null) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.align(Alignment.Center).fillMaxWidth()) {
                            miniPlayer(Modifier.fillMaxWidth())
                        }
                    }
                }
                GlassCircle(size = miniHeight, onClick = onExpand) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        current.icon(iconTint, true)
                    }
                }
                if (!miniFirst && miniPlayer != null) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.align(Alignment.Center).fillMaxWidth()) {
                            miniPlayer(Modifier.fillMaxWidth())
                        }
                    }
                }
                GlassCircle(size = miniHeight, onClick = onSearch) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { searchIcon(iconTint) }
                }
            }
        }
    }
}

/* ───────────────────────── mini player ───────────────────────── */

@Composable
fun XvoxMiniPlayer(
    style: NavStyle,
    dark: Boolean,
    title: String,
    artist: String,
    isPlaying: Boolean,
    progress: () -> Float,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFB7F09A),
    onAccent: Color = Color(0xFF0B0B0B),
    cover: @Composable (Modifier) -> Unit,
) {
    val on = if (dark) Color.White else Color(0xFF0B0B0B)
    val muted = if (dark) Color(0xFF9A9AA0) else Color(0xFF6E6E73)
    val family = LocalTextStyle.current.fontFamily
    val shape: Shape = CircleShape
    val coverSize = miniH(style) - 14.dp
    // The cover follows the radius of the card it sits in.
    val coverShape: Shape = CircleShape
    val solidFill = if (dark) Color(0xFF232326) else Color.White
    val ringBg = if (dark) Color(0xFF38383B) else Color(0xFFEDEDEF)

    val body: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .height(miniH(style))
                .tap(onClick = onClick)
                .padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            cover(Modifier.size(coverSize).clip(coverShape))
            Column(Modifier.weight(1f)) {
                BasicText(
                    title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = on, fontFamily = family,
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                    )
                )
                BasicText(
                    artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(color = muted, fontFamily = family, fontSize = 12.sp)
                )
            }
            Box(Modifier.size(38.dp).tap(onClick = onNext), contentAlignment = Alignment.Center) {
                NextGlyph(on)
            }
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (style == NavStyle.MATERIAL) ringBg else Color.Transparent)
                    .tap(onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                ProgressRing(
                    progress = progress,
                    ringColor = if (style == NavStyle.MATERIAL) accent else on.copy(alpha = .55f),
                    trackColor = on.copy(alpha = .12f)
                )
                PlayPauseGlyph(isPlaying, on, 15.dp)
            }
        }
    }

    when (style) {
        NavStyle.IOS -> GlassPanel(shape = shape, modifier = modifier) { body() }
        NavStyle.XVOX -> GlassPanel(shape = shape, modifier = modifier) { body() }
        NavStyle.MATERIAL -> SolidPanel(shape = shape, fill = solidFill, elevation = 0.dp, modifier = modifier) { body() }
    }
}

/* ───────────────────────── glyphs ───────────────────────── */

@Composable
private fun PlayPauseGlyph(playing: Boolean, tint: Color, boxSize: Dp = 20.dp) {
    Canvas(Modifier.size(boxSize)) {
        val w = this.size.width
        val h = this.size.height
        if (playing) {
            val bw = w * 0.26f
            drawRoundRect(tint, Offset(w * 0.14f, h * 0.12f), Size(bw, h * 0.76f), CornerRadius(bw * 0.3f))
            drawRoundRect(tint, Offset(w * 0.60f, h * 0.12f), Size(bw, h * 0.76f), CornerRadius(bw * 0.3f))
        } else {
            val path = Path().apply {
                moveTo(w * 0.22f, h * 0.10f); lineTo(w * 0.22f, h * 0.90f); lineTo(w * 0.88f, h * 0.50f); close()
            }
            drawPath(path, tint)
        }
    }
}

@Composable
private fun NextGlyph(tint: Color, boxSize: Dp = 20.dp) {
    Canvas(Modifier.size(boxSize)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.18f); lineTo(w * 0.10f, h * 0.82f); lineTo(w * 0.68f, h * 0.50f); close()
        }
        drawPath(path, tint)
        drawRoundRect(tint, Offset(w * 0.74f, h * 0.18f), Size(w * 0.14f, h * 0.64f), CornerRadius(w * 0.05f))
    }
}

@Composable
private fun ProgressRing(
    progress: () -> Float,
    ringColor: Color,
    trackColor: Color,
    boxSize: Dp = 40.dp,
    stroke: Dp = 2.2.dp
) {
    Canvas(Modifier.size(boxSize)) {
        val inset = stroke.toPx() / 2f
        val diameter = size.minDimension - 2 * inset
        drawArc(
            color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false,
            topLeft = Offset(inset, inset), size = Size(diameter, diameter),
            style = Stroke(stroke.toPx())
        )
        drawArc(
            color = ringColor, startAngle = -90f,
            sweepAngle = 360f * progress().coerceIn(0f, 1f), useCenter = false,
            topLeft = Offset(inset, inset), size = Size(diameter, diameter),
            style = Stroke(stroke.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun bottomChromePadding(style: NavStyle, hasMiniPlayer: Boolean): Dp {
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return inset + 12.dp + barH(style) + (if (hasMiniPlayer) miniH(style) + ChromeGap else 0.dp) + 16.dp
}
