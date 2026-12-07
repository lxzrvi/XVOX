package com.lxzrvi.xvox.ui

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
    /** 0 = bar visible, 1 = bar folded away */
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
    NavStyle.XVOX -> 64.dp
    NavStyle.IOS -> 66.dp
    NavStyle.MATERIAL -> 66.dp
}

private fun miniH(s: NavStyle): Dp = when (s) {
    NavStyle.XVOX -> 62.dp
    NavStyle.IOS -> 58.dp
    NavStyle.MATERIAL -> 62.dp
}

/** Inner padding every style keeps between the bar edge and its content. */
private val BarInset = 7.dp

/* ───────────────────────── surfaces ───────────────────────── */

/** Prismal glass, clipped to the shape: iOS uses this for everything. */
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

/** Opaque surface: Material You never blurs, it sits solid on the content. */
@Composable
private fun SolidPanel(
    shape: Shape,
    modifier: Modifier = Modifier,
    fill: Color,
    elevation: Dp = 8.dp,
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
 * Equal slots (extra = 0) or one growing slot (extra > 0, XVOX). The indicator keeps the same
 * inset on all four sides as it travels and as it grows, so the pill never touches the bar edge
 * and the gap above and below it always matches the gap left and right.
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
    val spec = remember { spring<Float>(dampingRatio = 0.78f, stiffness = 650f) }
    val curSelected by rememberUpdatedState(selected)
    val curOnSelect by rememberUpdatedState(onSelect)

    val anim = remember { Animatable(selected.toFloat()) }
    var touching by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(selected.toFloat()) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val pos = if (touching) dragPos else anim.value
    val pressed by animateFloatAsState(if (touching) 1f else 0f, spring(0.6f, 450f), label = "press")

    LaunchedEffect(selected) { if (!touching) anim.animateTo(selected.toFloat(), spec) }

    // The track the slots live on: equal inset on every side of the strip.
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
    val rawLeft = lerp(left(lo, pos), left(hi, pos), t) * unit
    val rawWidth = lerp(w(lo, pos), w(hi, pos), t) * unit
    // Clamp so the whole pill stays inside the track with the same inset on both sides.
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
                dragPos = (dragPos + dx / stepPx).coerceIn(0f, count - 1f)
                val idx = dragPos.roundToInt()
                if (idx != lastIdx) {
                    lastIdx = idx
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (abs(totalDx) > touchSlop) change.consume()
            }

            val moved = abs(totalDx) > touchSlop
            val vx = tracker.calculateVelocity().x
            val target = if (!moved) tapIdx
            else (dragPos + vx / stepPx * 0.12f).roundToInt().coerceIn(0, count - 1)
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

/**
 * XVOX: the selected slot grows to show its label. Everything inside keeps the same inset, so the
 * growing pill stays centred between the bar edges instead of sticking to one side.
 */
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
                    if (dark) Color.White.copy(0.18f) else Color.Black.copy(0.08f), CircleShape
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
                nav.icon(lerpColor(off, on, c), c > 0.5f)
                Box(Modifier.revealWidth(c)) {
                    BasicText(
                        nav.label,
                        modifier = Modifier.padding(start = BarInset),
                        style = TextStyle(
                            color = if (c > 0.5f) accent else on,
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

/** Material: equal slots, tonal pill, badge. Solid — nothing grows on its own. */
@Composable
private fun MaterialStrip(
    items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean,
    accent: Color, onAccent: Color, enabled: Boolean, modifier: Modifier,
) {
    val base = if (dark) Color.White else Color(0xFF0B0B0B)
    val family = LocalTextStyle.current.fontFamily
    SlidingStrip(
        count = items.size, selected = selected, onSelect = onSelect, modifier = modifier,
        extra = 0f, inset = BarInset, enabled = enabled,
        indicator = { Box(Modifier.fillMaxSize().background(accent, CircleShape)) },
        item = { i, c ->
            val nav = items[i]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                BasicText(
                    nav.label,
                    style = TextStyle(
                        color = lerpColor(base, onAccent, c),
                        fontFamily = family,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
                )
                if (nav.badge > 0) {
                    Box(Modifier.size(22.dp).background(onAccent, CircleShape), contentAlignment = Alignment.Center) {
                        BasicText(
                            nav.badge.toString(),
                            style = TextStyle(
                                color = accent, fontFamily = family,
                                fontSize = 12.sp, fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    )
}

/** iOS: straight Prismal — the droplet tab bar draws its own glass, lens and stretch. */
@Composable
private fun IosStrip(
    items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean,
    accent: Color, modifier: Modifier,
) {
    val indexProvider = remember(selected) { { selected } }
    val idle = if (dark) Color.White.copy(0.75f) else Color(0xCC3C3C43)
    val family = LocalTextStyle.current.fontFamily
    PrismalGlassBottomTabs(
        selectedTabIndex = indexProvider,
        onTabSelected = { index -> if (index != selected) onSelect(index) },
        backdrop = xvoxClearGlassBackdrop(),
        tabsCount = items.size,
        modifier = modifier,
        blurRadius = xvoxNavBlurRadius(),
        dropletContentTint = accent
    ) {
        items.forEachIndexed { index, nav ->
            PrismalGlassBottomTab(onClick = { if (index != selected) onSelect(index) }) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    nav.icon(if (index == selected) accent else idle, index == selected)
                    BasicText(
                        nav.label,
                        style = TextStyle(
                            color = if (index == selected) accent else idle,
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

/**
 * XVOX     : glass pill beside a glass search circle. On scroll the pill folds into a circle next
 *            to search and the mini player takes the room beside it.
 * iOS      : pure Prismal — droplet bar, glass search circle and a glass mini player. On scroll the
 *            tabs become a glass circle on the left with the mini player centred beside it.
 * MATERIAL : solid dock — one card holding the mini player and the tabs, with a solid search
 *            circle beside it. Scrolling folds the tabs away and a compact mini capsule takes the
 *            lead, mirroring the dock reference.
 */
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
    val navH = barH(style)
    val gap = 8.dp
    val p = scroll.hidden.coerceIn(0f, 1f)
    val interactive = p < 0.85f
    val collapsed = p > 0.5f
    val iconTint = if (dark) Color.White else Color.Black
    val current = items[selected.coerceIn(0, items.lastIndex)]
    val solidFill = if (dark) Color(0xFF1C1C1E) else Color.White

    Column(
        modifier.fillMaxWidth().navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        when (style) {
            // ── Material: solid dock. Mini player and tabs share one card; scrolling folds the
            // tabs away, leaving the mini player and a compact capsule beside it.
            NavStyle.MATERIAL -> {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.Bottom
                ) {
                    SolidPanel(
                        shape = RoundedCornerShape(28.dp),
                        fill = solidFill,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            if (miniPlayer != null) {
                                Box(Modifier.fillMaxWidth().height(miniH(style))) {
                                    miniPlayer(Modifier.fillMaxWidth())
                                }
                            }
                            val stripH by animateDpAsState(
                                targetValue = if (collapsed) 0.dp else navH,
                                animationSpec = spring(dampingRatio = .86f, stiffness = Spring.StiffnessMediumLow),
                                label = "materialStrip"
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(stripH)
                                    .clipToBounds()
                                    .graphicsLayer { alpha = 1f - p }
                            ) {
                                MaterialStrip(
                                    items, selected, onSelect, dark, materialAccent, materialOnAccent,
                                    interactive, Modifier.fillMaxWidth().height(navH)
                                )
                            }
                        }
                    }
                    SolidPanel(shape = CircleShape, fill = solidFill) {
                        Box(
                            Modifier.size(navH).tap(onClick = onSearch),
                            contentAlignment = Alignment.Center
                        ) { searchIcon(iconTint) }
                    }
                }
            }

            // ── XVOX and iOS: pill + search circle, then a compact row on scroll.
            NavStyle.XVOX, NavStyle.IOS -> {
                val pillShape: Shape = CircleShape
                if (!collapsed) {
                    if (miniPlayer != null) {
                        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = 1f - p * 2f }) {
                            miniPlayer(Modifier.fillMaxWidth())
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(navH),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (style == NavStyle.IOS) {
                            // Prismal already draws the capsule; no second glass layer on top.
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                IosStrip(
                                    items, selected, onSelect, dark, iosAccent,
                                    Modifier.fillMaxWidth().height(navH)
                                )
                            }
                        } else {
                            GlassPanel(shape = pillShape, modifier = Modifier.weight(1f).fillMaxHeight()) {
                                Box(Modifier.fillMaxSize()) {
                                    XvoxStrip(
                                        items, selected, onSelect, dark, interactive,
                                        iosAccent, Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        if (style == NavStyle.IOS) {
                            GlassCircle(size = navH, onClick = onSearch) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    searchIcon(iconTint)
                                }
                            }
                        } else {
                            GlassCircle(size = navH, onClick = onSearch) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    searchIcon(iconTint)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().height(navH),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // XVOX: mini player first, then the tab circle, then search.
                        // iOS: the tab circle leads, with the mini player centred beside it.
                        val miniFirst = style == NavStyle.XVOX
                        if (miniFirst && miniPlayer != null) {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                Box(Modifier.align(Alignment.Center).fillMaxWidth()) {
                                    miniPlayer(Modifier.fillMaxWidth())
                                }
                            }
                        }
                        GlassCircle(size = navH, onClick = { scroll.show() }) {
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
                        GlassCircle(size = navH, onClick = onSearch) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                searchIcon(iconTint)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ───────────────────────── mini player ───────────────────────── */

/**
 * The mini player in the language of the bar it sits in: glass for XVOX and iOS, a solid card for
 * Material. Cover on the left, title and artist in the middle, progress ring and next on the right.
 */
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
    val shape: Shape = if (style == NavStyle.MATERIAL) RoundedCornerShape(26.dp) else CircleShape
    val coverSize = when (style) { NavStyle.XVOX -> 46.dp; NavStyle.IOS -> 42.dp; NavStyle.MATERIAL -> 46.dp }
    val coverShape: Shape = when (style) {
        NavStyle.XVOX -> CircleShape
        NavStyle.IOS -> RoundedCornerShape(10.dp)
        NavStyle.MATERIAL -> CircleShape
    }
    val solidFill = if (dark) Color(0xFF232326) else Color.White
    val ringBg = if (dark) Color(0xFF38383B) else Color(0xFFEDEDEF)

    val body: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .height(miniH(style))
                .tap(onClick = onClick)
                .padding(horizontal = 9.dp),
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
            Box(Modifier.size(40.dp).tap(onClick = onNext), contentAlignment = Alignment.Center) {
                NextGlyph(on)
            }
            Box(
                Modifier
                    .size(42.dp)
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
                PlayPauseGlyph(isPlaying, on, 16.dp)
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

/** Thin progress arc, like the dock reference's ring. */
@Composable
private fun ProgressRing(
    progress: () -> Float,
    ringColor: Color,
    trackColor: Color,
    boxSize: Dp = 42.dp,
    stroke: Dp = 2.2.dp
) {
    Canvas(Modifier.size(boxSize)) {
        val inset = stroke.toPx() / 2f
        val diameter = size.minDimension - 2 * inset
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(diameter, diameter),
            style = Stroke(stroke.toPx())
        )
        drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = 360f * progress().coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(diameter, diameter),
            style = Stroke(stroke.toPx(), cap = StrokeCap.Round)
        )
    }
}

/** Use as LazyColumn/LazyVerticalGrid bottom contentPadding so last item clears the bar. */
@Composable
fun bottomChromePadding(style: NavStyle, hasMiniPlayer: Boolean): Dp {
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return inset + 12.dp + barH(style) + (if (hasMiniPlayer) miniH(style) + 8.dp else 0.dp) + 16.dp
}
