package com.lxzrvi.xvox.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalGlassSurface
import com.xvox.music.R
import com.xvox.music.core.ui.icons.painterResource
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.xvox.music.core.design.kit.xvoxNavBlurRadius
import com.xvox.music.core.design.kit.xvoxPrismalSurface
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs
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

/** Everything the chrome needs to draw the mini player itself, so it can travel and morph. */
class XvoxMini(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val timeText: String,
    val progress: () -> Float,
    val onToggle: () -> Unit,
    val onNext: () -> Unit,
    val onClick: () -> Unit,
    val cover: @Composable (Modifier) -> Unit,
    val onPrevious: () -> Unit = {},
    /** Puts Now Playing back down when a swipe-up is released too early. */
    val onDismiss: () -> Unit = {},
)

/* ───────────────────────── scroll behaviour ───────────────────────── */

@Stable
class BottomBarScroll(private val rangePx: Float = 420f) {
    /** 0 = dock expanded, 1 = dock folded into the bar */
    var hidden by mutableFloatStateOf(0f)
        private set

    val connection = object : NestedScrollConnection {
        // Only what the page really scrolled counts, so a page whose content fits the screen
        // never folds the bar.
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed.y != 0f) hidden = (hidden - consumed.y / rangePx).coerceIn(0f, 1f)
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

private fun barH(s: NavStyle): Dp = if (s == NavStyle.IOS) 64.dp else 62.dp

private fun miniH(s: NavStyle): Dp = when (s) {
    NavStyle.XVOX -> 60.dp
    NavStyle.IOS -> 58.dp
    NavStyle.MATERIAL -> 58.dp
}

private val BarInset = 5.dp
private val ChromeGap = 8.dp

/** 0 before [from], 1 after [to]. */
private fun ramp(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun Modifier.at(x: Dp, y: Dp, w: Dp, h: Dp): Modifier = this.offset(x, y).size(w, h)

/* ───────────────────────── surfaces ───────────────────────── */

@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    elevated: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    PrismalGlassSurface(
        backdrop = xvoxClearGlassBackdrop(),
        modifier = if (elevated) modifier.shadow(10.dp, shape, clip = false) else modifier,
        shape = { shape },
        onClick = onClick,
        blurRadius = xvoxNavBlurRadius(),
        surfaceColor = xvoxPrismalSurface(),
        refractionHeightPx = with(density) { 16.dp.toPx() },
        refractionAmountPx = with(density) { 28.dp.toPx() },
        content = content
    )
}

@Composable
private fun Modifier.tap(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
    )

/** Spring press-scale for the mini player's own buttons. */
@Composable
private fun PressBox(modifier: Modifier, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(source) {
        source.interactions.collect { event ->
            val down = event is androidx.compose.foundation.interaction.PressInteraction.Press
            scale.animateTo(if (down) .84f else 1f, spring(dampingRatio = .55f, stiffness = 700f))
        }
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/* ───────────────────────── sliding pill ───────────────────────── */

/** Position of the pill in tab units; follows the selection from outside. */
@Composable
private fun rememberPill(selected: Int): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val pill = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { pill.animateTo(selected.toFloat(), spring(dampingRatio = .78f, stiffness = 380f)) }
    return pill
}

/**
 * Tap or drag anywhere on the strip. While dragging, the pill stays centred under the finger; on
 * release it glides to the nearest tab (a flick carries it one further).
 */
@Composable
private fun Modifier.pillGestures(
    count: Int,
    pill: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    selected: Int,
    onSelect: (Int) -> Unit,
    insetPx: Float,
    stepPx: Float,
    pillPx: Float,
    slotAt: (Float) -> Int,
): Modifier {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val slop = LocalViewConfiguration.current.touchSlop * .5f
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val hit by rememberUpdatedState(slotAt)
    return this.pointerInput(count, insetPx, stepPx, pillPx) {
        fun positionFor(x: Float) = ((x - insetPx - pillPx / 2f) / stepPx).coerceIn(0f, count - 1f)
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var dragging = false
            var finger = positionFor(down.position.x)
            var lastIndex = current
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                tracker.addPosition(change.uptimeMillis, change.position)
                if (!change.pressed) {
                    change.consume()
                    break
                }
                if (!dragging && abs(change.position.x - down.position.x) > slop) dragging = true
                if (dragging) {
                    change.consume()
                    finger = positionFor(change.position.x)
                    val goal = finger
                    scope.launch { pill.animateTo(goal, spring(dampingRatio = 1f, stiffness = 2400f)) }
                    val index = finger.roundToInt()
                    if (index != lastIndex) {
                        lastIndex = index
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
            val target = if (!dragging) hit(down.position.x)
            else (finger + tracker.calculateVelocity().x / stepPx * .08f).roundToInt().coerceIn(0, count - 1)
            scope.launch { pill.animateTo(target.toFloat(), spring(dampingRatio = .78f, stiffness = 380f)) }
            if (target != current) select(target)
        }
    }
}

private fun slotIndex(x: Float, widths: List<Float>, inset: Float, gap: Float): Int {
    var end = inset
    widths.forEachIndexed { index, width ->
        end += width + gap
        if (x <= end - gap / 2f) return index
    }
    return widths.lastIndex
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
 * XVOX: the selected slot is two units wide and shows its label. The pill is a capsule with the
 * same gap to the bar on every side, and its size never changes while it travels.
 */
@Composable
private fun XvoxStrip(
    items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean,
    accent: Color, modifier: Modifier,
) {
    val off = if (dark) Color(0xFF9A9AA0) else Color(0xFF111114)
    val family = LocalTextStyle.current.fontFamily
    val pill = rememberPill(selected)
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val barHeight = maxHeight
        val unit = (maxWidth - BarInset * 2) / (items.size + 1)
        val pos = pill.value.coerceIn(0f, items.size - 1f)
        val closeness = List(items.size) { max(0f, 1f - abs(pos - it)) }
        val unitPx = with(density) { unit.toPx() }
        val insetPx = with(density) { BarInset.toPx() }
        Box(
            Modifier
                .fillMaxSize()
                .pillGestures(items.size, pill, selected, onSelect, insetPx, unitPx, unitPx * 2f) { x ->
                    slotIndex(x, closeness.map { unitPx * (1f + it) }, insetPx, 0f)
                }
        ) {
            Box(
                Modifier
                    .offset(x = BarInset + unit * pos, y = BarInset)
                    .size(unit * 2, barHeight - BarInset * 2)
                    .background(if (dark) Color.White.copy(.18f) else Color.Black.copy(.07f), CircleShape)
            )
            Row(Modifier.fillMaxSize().padding(BarInset)) {
                items.forEachIndexed { i, nav ->
                    val c = closeness[i]
                    Row(
                        Modifier.weight(1f + c).fillMaxHeight().clipToBounds(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        nav.icon(lerpColor(off, accent, c), c > .5f)
                        Box(Modifier.revealWidth(c)) {
                            BasicText(
                                nav.label,
                                modifier = Modifier.padding(start = BarInset),
                                style = TextStyle(color = accent, fontFamily = family, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                maxLines = 1, softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * iOS: the real Prismal bar. The index provider must be ONE stable lambda: Prismal keys its state
 * on it, so a new lambda per selection leaves the droplet stuck on the old tab.
 */
@Composable
private fun IosStrip(
    items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, dark: Boolean,
    accent: Color, modifier: Modifier,
) {
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val indexProvider = remember { { current } }
    val idle = if (dark) Color.White.copy(0.78f) else Color(0xFF111114)
    val family = LocalTextStyle.current.fontFamily
    val slop = LocalViewConfiguration.current.touchSlop
    // Prismal drags only from the droplet itself. This lets a swipe that starts anywhere else on
    // the bar carry the droplet too.
    val swipe = Modifier.pointerInput(items.size) {
        val edge = 4.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val tabWidth = (size.width - edge * 2f) / items.size
            fun tabAt(x: Float) = ((x - edge) / tabWidth).toInt().coerceIn(0, items.size - 1)
            if (tabAt(down.position.x) == current) return@awaitEachGesture
            var dragging = false
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (abs(change.position.x - down.position.x) > slop) dragging = true
                if (dragging) {
                    change.consume()
                    val tab = tabAt(change.position.x)
                    if (tab != current) select(tab)
                }
            }
        }
    }
    val baseConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val themed = remember(baseConfig, dark) {
        android.content.res.Configuration(baseConfig).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (dark) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides themed) {
    Box(modifier.then(swipe), contentAlignment = Alignment.Center) {
        PrismalGlassBottomTabs(
            selectedTabIndex = indexProvider,
            onTabSelected = { index -> if (index != current) select(index) },
            backdrop = xvoxClearGlassBackdrop(),
            tabsCount = items.size,
            modifier = Modifier.fillMaxWidth(),
            blurRadius = xvoxNavBlurRadius(),
            dropletContentTint = accent
        ) {
            items.forEachIndexed { index, nav ->
                PrismalGlassBottomTab(onClick = { if (index != current) select(index) }) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        nav.icon(if (index == current) accent else idle, index == current)
                        BasicText(
                            nav.label,
                            style = TextStyle(
                                color = if (index == current) accent else idle,
                                fontFamily = family, fontSize = 10.sp, fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
    }
}

/* ───────────────────────── chrome ───────────────────────── */

@Composable
fun XvoxBottomChrome(
    style: NavStyle,
    miniStyle: NavStyle,
    dark: Boolean,
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    scroll: BottomBarScroll,
    modifier: Modifier = Modifier,
    iosAccent: Color = Color(0xFF0A84FF),
    materialAccent: Color = Color(0xFF8E9EFE),
    onSearch: () -> Unit = {},
    searchIcon: @Composable (tint: Color) -> Unit = {},
    mini: XvoxMini? = null,
    /** The colour Now Playing is painting; the Material mini bar uses it verbatim. */
    sheetColor: Color = Color.Unspecified,
    /** The page's haze source, so the Material bar can blur what scrolls under it. */
    blurState: dev.chrisbanes.haze.HazeState? = null,
) {
    if (style == NavStyle.MATERIAL) {
        // Prototype chrome: the mini bar is the top of the player sheet, painted in the exact
        // colour Now Playing is painting, over a translucent flat navigation bar.
        MaterialProtoChrome(
            items = items,
            selected = selected,
            onSelect = onSelect,
            mini = mini,
            sheetColor = sheetColor,
            accent = materialAccent,
            blurState = blurState,
            modifier = modifier
        )
        return
    }
    val folded = scroll.hidden > .5f && (style != NavStyle.MATERIAL || mini != null)
    val raw by animateFloatAsState(
        targetValue = if (folded) 1f else 0f,
        animationSpec = spring(dampingRatio = .84f, stiffness = 320f),
        label = "chromeFold"
    )
    // A spring may overshoot; negative sizes would crash, so the layout only sees 0..1.
    val t = raw.coerceIn(0f, 1f)
    val side = if (style == NavStyle.MATERIAL) 10.dp else 16.dp
    BoxWithConstraints(
        modifier.liftOverSheet().fillMaxWidth().navigationBarsPadding().padding(start = side, end = side, bottom = 12.dp)
    ) {
        if (style == NavStyle.MATERIAL) {
            MaterialDock(maxWidth, t, miniStyle, dark, items, selected, onSelect, materialAccent, mini)
        } else {
            PillChrome(
                maxWidth, t, style, miniStyle, dark, items, selected, onSelect, iosAccent, materialAccent,
                onExpand = { scroll.show() }, onSearch = onSearch, searchIcon = searchIcon, mini = mini
            )
        }
    }
}

/** Colours of the Material dock: tints over live glass, text following the theme. */
private class DockColors(val chip: Color, val strong: Color, val onStrong: Color, val ink: Color)

private fun dockColors(accent: Color, dark: Boolean): DockColors {
    val strong = if (accent.luminance() > .6f) lerpColor(accent, Color.Black, .3f) else accent
    val ink = if (dark) Color.White else Color(0xFF111114)
    return DockColors(
        chip = strong.copy(alpha = if (dark) .26f else .20f),
        strong = strong,
        onStrong = if (strong.luminance() > .55f) Color.Black else Color.White,
        ink = ink
    )
}

/**
 * Material dock. At rest: a wide mini player above a compact bar of round chips with a sliding
 * pill. On scroll the mini player travels down into the bar and becomes its first chip.
 */
@Composable
private fun MaterialDock(
    width: Dp,
    t: Float,
    miniStyle: NavStyle,
    dark: Boolean,
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    accent: Color,
    mini: XvoxMini?,
) {
    val colors = dockColors(accent, dark)
    // Reference proportions, scaled down together on narrow screens.
    val fit = (width / 341.dp).coerceAtMost(1f)
    val chip = 48.dp * fit
    val gap = 4.dp * fit
    val inset = 5.dp * fit
    val media = 75.dp * fit
    val navH = 56.dp * fit
    val navW = chip * (items.size + 1) + gap * (items.size - 1) + inset * 2
    val miniHeight = miniH(NavStyle.MATERIAL)
    val total = if (mini != null) miniHeight + 12.dp + navH else navH
    val navY = total - navH
    val stripW = lerpDp(navW, navW - chip, t)
    val shellW = lerpDp(navW, navW - chip + media + gap, t)
    val shellX = (width - shellW) / 2
    val pill = rememberPill(selected)
    val density = LocalDensity.current

    Box(Modifier.fillMaxWidth().height(total)) {
        GlassPanel(modifier = Modifier.at(shellX, navY, shellW, navH)) {}

        val pos = pill.value.coerceIn(0f, items.size - 1f)
        val closeness = List(items.size) { max(0f, 1f - abs(pos - it)) }
        val chipPx = with(density) { chip.toPx() }
        val gapPx = with(density) { gap.toPx() }
        val insetPx = with(density) { inset.toPx() }
        val chipY = (navH - chip) / 2
        Box(
            Modifier
                .at(shellX + (media + gap) * t, navY, stripW, navH)
                .pillGestures(items.size, pill, selected, onSelect, insetPx, chipPx + gapPx, chipPx * (2f - t)) { x ->
                    slotIndex(x, closeness.map { chipPx * (1f + it * (1f - t)) }, insetPx, gapPx)
                }
        ) {
            Row(Modifier.offset(inset, chipY), horizontalArrangement = Arrangement.spacedBy(gap)) {
                closeness.forEach { c ->
                    Box(Modifier.size(chip * (1f + c * (1f - t)), chip).alpha(1f - c).background(colors.chip, CircleShape))
                }
            }
            Box(
                Modifier
                    .offset(x = inset + (chip + gap) * pos, y = chipY)
                    .size(chip * (2f - t), chip)
                    .background(colors.strong, CircleShape)
            )
            Row(Modifier.offset(inset, chipY), horizontalArrangement = Arrangement.spacedBy(gap)) {
                items.forEachIndexed { i, nav ->
                    val c = closeness[i]
                    Box(Modifier.size(chip * (1f + c * (1f - t)), chip), contentAlignment = Alignment.Center) {
                        nav.icon(lerpColor(colors.ink, colors.onStrong, c), c > .5f)
                    }
                }
            }
        }

        if (mini != null) {
            val x = lerpDp(0.dp, (width - (navW - chip + media + gap)) / 2 + inset, t)
            val y = lerpDp(0.dp, navY + chipY, t)
            val w = lerpDp(width, media, t)
            val h = lerpDp(miniHeight, chip, t)
            if (miniStyle == NavStyle.MATERIAL) {
                MaterialMini(mini, colors, t, w, h, Modifier.offset(x, y))
            } else {
                GlassMini(mini, dark, w, h, Modifier.offset(x, y), squircle = miniStyle == NavStyle.IOS)
            }
        }
    }
}

/**
 * XVOX and iOS. At rest: mini player above, tab bar plus search circle below. On scroll the tab
 * bar glides into a circle and the mini player travels down beside it:
 * XVOX  [mini player][tabs][search]      iOS  [tabs][mini player][search]
 */
@Composable
private fun PillChrome(
    width: Dp,
    t: Float,
    style: NavStyle,
    miniStyle: NavStyle,
    dark: Boolean,
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    accent: Color,
    materialAccent: Color,
    onExpand: () -> Unit,
    onSearch: () -> Unit,
    searchIcon: @Composable (tint: Color) -> Unit,
    mini: XvoxMini?,
) {
    val navH = barH(style)
    val miniHeight = miniH(miniStyle)
    val circle = miniH(style)
    val iconTint = if (dark) Color.White else Color.Black
    val total = if (mini != null) miniHeight + ChromeGap + navH else navH
    // The tab bar is a little narrower than the row, and bar + search sit centred together.
    val sideInset = 14.dp
    val fullW = width - navH - ChromeGap - sideInset * 2

    val bar = ramp(t, 0f, .72f)
    val travel = ramp(t, .12f, 1f)
    val shellW = lerpDp(fullW, circle, bar)
    val shellH = lerpDp(navH, circle, bar)
    val shellX = lerpDp(sideInset, if (style == NavStyle.XVOX) width - circle * 2 - ChromeGap else 0.dp, bar)
    val search = lerpDp(navH, circle, t)
    val searchEdge = sideInset * (1f - t)

    // Sheet progress: the card rides up with Now Playing while the bar sinks away beneath it.
    val sheetP = XvoxSheetLink.progress.coerceIn(0f, 1f)
    var rootTop by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().height(total).onGloballyPositioned { rootTop = it.positionInRoot().y }) {
      Box(
        Modifier.fillMaxSize().graphicsLayer {
            translationY = (navH + 60.dp).toPx() * sheetP
            alpha = (1f - sheetP * 1.6f).coerceIn(0f, 1f)
        }
      ) {
        if (bar > 0f) {
            GlassPanel(
                modifier = Modifier.at(shellX, total - shellH, shellW, shellH)
                    .graphicsLayer { alpha = (bar * 3f).coerceIn(0f, 1f) },
                onClick = onExpand,
                // A shadow under translucent glass shows through as a box while it morphs.
                elevated = false
            ) {
                val current = items[selected.coerceIn(0, items.lastIndex)]
                Box(
                    Modifier.fillMaxSize().graphicsLayer { alpha = ramp(bar, .5f, 1f) },
                    contentAlignment = Alignment.Center
                ) { current.icon(accent, true) }
            }
        }
        if (bar < .4f) {
            val layer = Modifier
                .at(0.dp, total - navH, fullW, navH)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 1f)
                    translationX = shellX.toPx()
                    scaleX = shellW / fullW
                    alpha = 1f - ramp(bar, 0f, .4f)
                }
            if (style == NavStyle.IOS) {
                IosStrip(items, selected, onSelect, dark, accent, layer)
            } else {
                GlassPanel(modifier = layer) {
                    XvoxStrip(items, selected, onSelect, dark, accent, Modifier.fillMaxSize())
                }
            }
        }

        GlassPanel(modifier = Modifier.at(width - search - searchEdge, total - search, search, search), onClick = onSearch) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { searchIcon(iconTint) }
        }
      }

        if (mini != null) {
            val foldedW = width - circle * 2 - ChromeGap * 2
            val x = lerpDp(0.dp, if (style == NavStyle.XVOX) 0.dp else circle + ChromeGap, t)
            val y = lerpDp(0.dp, total - miniHeight, travel)
            val w = lerpDp(width, foldedW, t)
            if (miniStyle == NavStyle.MATERIAL) {
                MaterialMini(mini, dockColors(materialAccent, dark), 0f, w, miniHeight, Modifier.offset(x, y))
            } else {
                val yPx = with(density) { y.toPx() }
                GlassMini(
                    mini, dark, w, miniHeight,
                    Modifier.offset(x, y).graphicsLayer {
                        translationY = -(rootTop + yPx) * sheetP
                        alpha = (1f - sheetP * 1.8f).coerceIn(0f, 1f)
                    },
                    squircle = miniStyle == NavStyle.IOS,
                    fold = t,
                    pull = Modifier.miniSheetPull(mini) { rootTop + yPx }
                )
            }
        }
    }
}

/* ───────────────────────── mini players ───────────────────────── */

/**
 * Glass card used by the XVOX and iOS styles.
 * iOS: a squircle that rounds into a circle as the bar folds, cover following it, progress as a
 * thin line glued to the top edge. XVOX: almost square, cover inset by the same gap so the two
 * radii stay parallel, progress as a border around the cover, and a sideways swipe that stretches
 * the content and steps to the next or previous song. Play sits before next in both.
 */
@Composable
private fun GlassMini(
    mini: XvoxMini,
    dark: Boolean,
    width: Dp,
    height: Dp,
    modifier: Modifier,
    squircle: Boolean = false,
    fold: Float = 0f,
    pull: Modifier = Modifier
) {
    val on = if (dark) Color.White else Color(0xFF0B0B0B)
    val muted = if (dark) Color(0xFF9A9AA0) else Color(0xFF6E6E73)
    val family = LocalTextStyle.current.fontFamily
    val text = width > 150.dp
    val cardRadius = if (squircle) lerpDp(22.dp, height / 2, fold) else lerpDp(16.dp, 22.dp, fold)
    val cardShape = RoundedCornerShape(cardRadius)
    val gap = if (squircle) 7.dp else 6.dp
    val cover = (height - gap * 2).coerceAtLeast(24.dp)
    val coverRadius = if (squircle) lerpDp((cardRadius - gap).coerceAtLeast(0.dp), cover / 2, fold)
    else (cardRadius - gap).coerceAtLeast(2.dp)
    val scope = rememberCoroutineScope()
    val stretch = remember { androidx.compose.animation.core.Animatable(0f) }
    val step = with(LocalDensity.current) { 56.dp.toPx() }
    GlassPanel(modifier = modifier.size(width, height), shape = cardShape) {
        if (squircle) {
            Canvas(Modifier.fillMaxSize().clip(cardShape)) {
                val p = mini.progress().coerceIn(0f, 1f)
                val h = 2.5.dp.toPx()
                drawRect(on.copy(alpha = .7f), Offset(0f, 0f), Size(size.width * p, h))
            }
        }
        Row(
            Modifier.fillMaxSize().tap(mini.onClick).then(pull)
                .then(
                    if (squircle) Modifier else Modifier.pointerInput(mini) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val d = stretch.value
                                if (d <= -step) mini.onNext() else if (d >= step) mini.onPrevious()
                                scope.launch { stretch.animateTo(0f, spring(dampingRatio = .6f, stiffness = 380f)) }
                            },
                            onDragCancel = { scope.launch { stretch.animateTo(0f, spring(dampingRatio = .6f, stiffness = 380f)) } }
                        ) { change, dx ->
                            change.consume()
                            scope.launch { stretch.snapTo((stretch.value + dx * .6f).coerceIn(-step * 2f, step * 2f)) }
                        }
                    }
                )
                .graphicsLayer {
                    val s = stretch.value
                    translationX = s * .35f
                    scaleX = 1f + kotlin.math.abs(s) / (size.width.coerceAtLeast(1f)) * .6f
                }
                .padding(horizontal = gap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (text) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween,
        ) {
            Box(Modifier.size(cover).clip(RoundedCornerShape(coverRadius))) {
                mini.cover(Modifier.fillMaxSize())
                if (!squircle) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 3.dp.toPx()
                        val half = stroke / 2f
                        val round = coverRadius.toPx().coerceAtLeast(1f)
                        val path = androidx.compose.ui.graphics.Path().apply {
                            addRoundRect(
                                androidx.compose.ui.geometry.RoundRect(
                                    half, half, size.width - half, size.height - half,
                                    androidx.compose.ui.geometry.CornerRadius(round, round)
                                )
                            )
                        }
                        val measure = androidx.compose.ui.graphics.PathMeasure()
                        measure.setPath(path, false)
                        val part = androidx.compose.ui.graphics.Path()
                        measure.getSegment(0f, measure.length * mini.progress().coerceIn(0f, 1f), part, true)
                        drawPath(part, Color.White, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
            }
            if (text) {
                Column(Modifier.weight(1f)) {
                    BasicText(
                        mini.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = on, fontFamily = family, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    )
                    BasicText(
                        mini.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = muted, fontFamily = family, fontSize = 12.sp)
                    )
                }
            }
            PressBox(Modifier.size((height - 18.dp).coerceIn(28.dp, 40.dp)), mini.onToggle) {
                PlayPauseGlyph(mini.isPlaying, on, 18.dp)
            }
            if (width > 270.dp) {
                PressBox(Modifier.size(36.dp), mini.onNext) { NextGlyph(on) }
            }
        }
    }
}

/**
 * Material mini player. [t] = 0: ringed cover, three text lines and a tinted pill with play and
 * forward. [t] = 1: the dock's first chip (cover with progress ring, play beside it). The cover and
 * the play button are the same objects all the way, so they travel instead of cross-fading.
 */
@Composable
private fun MaterialMini(
    mini: XvoxMini,
    colors: DockColors,
    t: Float,
    width: Dp,
    height: Dp,
    modifier: Modifier,
) {
    val family = LocalTextStyle.current.fontFamily
    val narrow = width < 270.dp
    val open = 1f - ramp(t, 0f, .45f)
    val pillW = if (narrow) 48.dp else 96.dp
    val pillH = (height - 10.dp).coerceAtLeast(24.dp)
    val pillX = (width - pillW - 5.dp).coerceAtLeast(0.dp)
    val art = lerpDp((height - 10.dp).coerceAtLeast(24.dp), (height - 8.dp).coerceAtLeast(24.dp), t)
    val artX = lerpDp(5.dp, 3.dp, t)
    val play = lerpDp(40.dp, 28.dp, t)
    val playX = lerpDp(pillX + 4.dp, (width - 30.dp).coerceAtLeast(0.dp), t)

    Box(modifier.size(width, height)) {
        if (t < 1f) {
            GlassPanel(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 1f - t }) {}
        }
        Box(Modifier.fillMaxSize().clip(CircleShape).background(colors.chip.copy(alpha = colors.chip.alpha * t)).tap(mini.onClick))

        if (open > 0f) {
            Box(
                Modifier.at(pillX, (height - pillH) / 2, pillW, pillH)
                    .alpha(open)
                    .background(colors.chip, CircleShape)
            )
        }

        mini.cover(Modifier.at(artX, (height - art) / 2, art, art).clip(CircleShape))

        val textX = artX + art + 10.dp
        val textW = (pillX - textX - 6.dp).coerceAtLeast(0.dp)
        if (open > 0f && textW > 24.dp) {
            Column(
                Modifier.at(textX, 0.dp, textW, height).alpha(open),
                verticalArrangement = Arrangement.Center
            ) {
                BasicText(
                    mini.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(color = colors.ink, fontFamily = family, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
                )
                BasicText(
                    mini.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(color = colors.ink.copy(alpha = .78f), fontFamily = family, fontSize = 12.sp, lineHeight = 15.sp)
                )
                BasicText(
                    mini.timeText, maxLines = 1,
                    style = TextStyle(color = colors.ink.copy(alpha = .55f), fontFamily = family, fontSize = 9.sp, lineHeight = 12.sp)
                )
            }
        }

        PressBox(Modifier.at(playX, (height - play) / 2, play, play), mini.onToggle) {
            if (open > 0f) {
                ProgressRing(mini.progress, colors.strong, colors.ink.copy(alpha = .16f), Modifier.fillMaxSize().alpha(open), stroke = 2.5.dp)
            }
            PlayPauseGlyph(mini.isPlaying, colors.ink, 18.dp)
        }

        if (!narrow && open > 0f) {
            PressBox(
                Modifier.at(pillX + pillW - 46.dp, (height - 40.dp) / 2, 40.dp, 40.dp).alpha(open),
                mini.onNext
            ) { NextGlyph(colors.ink, 22.dp) }
        }
    }
}

/* ───────────────────────── glyphs ───────────────────────── */

@Composable
private fun PlayPauseGlyph(playing: Boolean, tint: Color, boxSize: Dp = 20.dp) {
    Icon(
        painterResource(if (playing) R.drawable.ic_xvox_pause else R.drawable.ic_xvox_play),
        contentDescription = if (playing) "Pause" else "Play",
        tint = tint,
        modifier = Modifier.size(boxSize)
    )
}

@Composable
private fun NextGlyph(tint: Color, boxSize: Dp = 20.dp) {
    Icon(
        painterResource(R.drawable.ic_xvox_skip_next),
        contentDescription = "Next",
        tint = tint,
        modifier = Modifier.size(boxSize)
    )
}

@Composable
private fun ProgressRing(
    progress: () -> Float,
    ringColor: Color,
    trackColor: Color,
    modifier: Modifier,
    stroke: Dp = 2.2.dp
) {
    Canvas(modifier) {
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
