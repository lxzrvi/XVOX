package com.lxzrvi.xvox.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.icons.painterResource
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch

/**
 * One gesture, two surfaces. The mini bar writes the finger's travel here, and Now Playing reads
 * it back to place its own sheet at exactly that spot - so the sheet is attached to the finger
 * instead of starting a second animation once the bar lets go.
 */
class XvoxSheetDragLink {
    private var rawActive by mutableStateOf(false)
    private var lastWrite = 0L

    /** The finger is currently holding the sheet. */
    var active: Boolean
        get() = rawActive
        set(value) {
            rawActive = value
            if (value) lastWrite = System.nanoTime()
        }

    /**
     * True only while a gesture is actually driving the link: the drag flag is up *and* something
     * wrote to it in the last couple of seconds. A release callback that never ran (a cancelled
     * coroutine, a pointer that left) can leave [active] up for good; asking this instead of the
     * flag means a dead gesture can no longer freeze the chrome.
     */
    fun holding(): Boolean = rawActive && System.nanoTime() - lastWrite < 2_500_000_000L

    private var raw by mutableStateOf(0f)

    /**
     * 0 = resting closed (sheet at the bottom), 1 = fully open.
     *
     * Everything laid out from this value (the mini card, the tab bar, Now Playing itself) scales,
     * fades or translates by it, so a single non-finite write used to blank all of them at once and
     * stay that way. The setter is the one place that guarantees it is a real number in range.
     */
    var progress: Float
        get() = raw
        set(value) {
            if (value.isFinite()) {
                raw = value.coerceIn(0f, 1f)
                lastWrite = System.nanoTime()
            }
        }
}

/** The single link the Material chrome and Now Playing share. */
val XvoxSheetLink = XvoxSheetDragLink()

/**
 * The colour Now Playing is currently painting its canvas with (the song's own colour). The mini
 * player reads it, so both surfaces are always literally the same colour.
 */
object XvoxPlayerTint {
    var color by mutableStateOf(Color.Unspecified)
}

/**
 * Draws the chrome over Now Playing only while the sheet is between closed and open, so the tab bar
 * can slide away over it like the prototype; settled either way it sits under it as before.
 */
internal fun Modifier.liftOverSheet(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        val p = XvoxSheetLink.progress
        placeable.place(0, 0, zIndex = if (p > .002f && p < .998f) 25f else 0f)
    }
}

private val SheetRadius = 26.dp
private val SheetMiniHeight = 76.dp
private val NavHeight = 76.dp

/**
 * Material bottom chrome, built to the prototype: a song-coloured sheet bar (76 dp, 26 dp top
 * corners, circle cover, three round controls) sitting on a translucent 76 dp bar whose active
 * tab icon grows and fills in the same song colour.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun MaterialProtoChrome(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    mini: XvoxMini?,
    sheetColor: Color,
    accent: Color,
    /** The page's haze source, so the bar blurs the content that scrolls under it. */
    blurState: dev.chrisbanes.haze.HazeState? = null,
    modifier: Modifier = Modifier
) {
    val palette = XvoxTheme.colors
    val sheet = if (sheetColor == Color.Unspecified) deepAccent(accent, palette.isLight) else sheetColor
    val ink = if (sheet.luminance() < .5f) Color(0xFFFDE8D7) else Color(0xFF2B180C)
    val playChip = lerp(sheet, Color.White, if (sheet.luminance() < .5f) .74f else .58f)
    val playInk = lerp(sheet, Color.Black, if (sheet.luminance() < .5f) .42f else .22f)
    // Tabs follow the accent, not the song.
    val activeTint = if (accent.luminance() > .58f) lerp(accent, Color.Black, .28f) else accent
    // The navigation bar belongs to the theme, not to the song.
    val navBg = if (palette.isLight) Color.White.copy(alpha = .94f) else palette.surface.copy(alpha = .96f)
    val hairline = palette.primaryText.copy(alpha = .08f)
    // Idle tabs are plain ink in light mode; a dimmed ink reads as grey on white.
    val idleTint = if (palette.isLight) Color(0xFF111114) else palette.primaryText.copy(alpha = .62f)

    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val density = LocalDensity.current
    // One progress for everything: 0 = sheet closed, 1 = open. The finger writes it while it drags
    // the bar; Now Playing writes it for taps, swipe-down and back, from its own position.
    val p = XvoxSheetLink.progress.coerceIn(0f, 1f)
    var top by remember { mutableFloatStateOf(0f) }
    val screenPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val miniPx = with(density) { SheetMiniHeight.toPx() }
    val radiusPx = with(density) { SheetRadius.toPx() }
    val navPx = with(density) { NavHeight.toPx() } + WindowInsets.navigationBars.getBottom(density)
    val fallbackTravel = with(density) { 320.dp.toPx() }
    val sheetAlphaDep = (1f - (p - .5f) / .35f).coerceIn(0f, 1f)

    Column(
        modifier
            .liftOverSheet()
            .fillMaxWidth()
            .onGloballyPositioned { top = it.positionInRoot().y }
            .drawBehind {
                if (mini == null) return@drawBehind
                // The sheet itself: its top is the mini bar's top and follows the finger exactly,
                // its bottom reaches Now Playing's top edge, so no gap ever opens between them.
                val sheetTop = -top * p
                val npTop = screenPx * (1f - p) - top
                val sheetBottom = maxOf(sheetTop + miniPx, npTop)
                val r = radiusPx * (1f - p)
                val colour = sheet.copy(alpha = sheetAlphaDep)
                drawRoundRect(colour, Offset(0f, sheetTop), Size(size.width, (sheetBottom - sheetTop).coerceAtLeast(0f)), CornerRadius(r, r))
                // Only the top corners are round.
                drawRect(colour, Offset(0f, sheetTop + r), Size(size.width, (sheetBottom - sheetTop - r).coerceAtLeast(0f)))
                // The song's own progress sits in the strip, so the bar reads as the player's
                // top edge rather than as a separate widget with a widget's own colours.
                val barH = 3f
                val barY = sheetTop + miniPx - barH - 9f
                val barW = size.width - 28f
                if (barW > 0f) {
                    drawRoundRect(
                        ink.copy(alpha = .22f * sheetAlphaDep), Offset(14f, barY),
                        Size(barW, barH), CornerRadius(barH / 2f)
                    )
                    drawRoundRect(
                        ink.copy(alpha = .9f * sheetAlphaDep), Offset(14f, barY),
                        Size(barW * mini.progress().coerceIn(0f, 1f), barH), CornerRadius(barH / 2f)
                    )
                }
            }
    ) {
        if (mini != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(SheetMiniHeight)
                    .graphicsLayer {
                        // The bar is the top of the sheet: it rises to the top edge with the
                        // finger while the cover, the name and the buttons fade and blur out of
                        // the way of the player's own top.
                        translationY = -top * p
                        alpha = (1f - p * 2.4f).coerceIn(0f, 1f)
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            val b = 22f * p
                            renderEffect = if (b > .5f) BlurEffect(b, b, TileMode.Clamp) else null
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = mini.onClick
                    )
                    // One gesture detector for both axes: up/down pulls the sheet, left/right
                    // steps to the previous or next song. The axis is decided by the first move
                    // that beats the other, so a diagonal flick never does both.
                    .pointerInput(mini) {
                        var axis = 0 // 0 = undecided, 1 = vertical (sheet), 2 = horizontal (song)
                        var travel = 0f
                        val step = 56.dp.toPx()
                        var vy = 0f
                        var lastT = 0L
                        fun reset() { axis = 0; travel = 0f; vy = 0f; lastT = 0L }
                        fun settleSheet() {
                            val flick = vy
                            scope.launch {
                                val p0 = XvoxSheetLink.progress
                                // One swipe is enough: a short pull opens, a flick up always opens,
                                // a flick down always closes.
                                val open = when {
                                    flick < -450f -> p0 > .02f
                                    flick > 450f -> false
                                    else -> p0 > .22f
                                }
                                val travelPx = if (top > 100f) top else fallbackTravel
                                // Animate the shared progress itself, so the sheet, the bar and the
                                // tab bar all settle on the very same frame, carrying the finger's speed.
                                androidx.compose.animation.core.animate(
                                    initialValue = p0,
                                    targetValue = if (open) 1f else 0f,
                                    initialVelocity = -flick / travelPx,
                                    animationSpec = spring(dampingRatio = 1f, stiffness = if (open) 420f else Spring.StiffnessMedium)
                                ) { v, _ -> XvoxSheetLink.progress = v.coerceIn(0f, 1f) }
                                drag.snapTo(XvoxSheetLink.progress)
                                XvoxSheetLink.active = false
                                // Open: Now Playing now owns the position and keeps progress at 1.
                                if (!open) mini.onDismiss()
                            }
                        }
                        detectDragGestures(
                            onDragStart = { reset() },
                            onDragEnd = {
                                if (axis == 2) {
                                    when {
                                        travel <= -step -> mini.onNext()
                                        travel >= step -> mini.onPrevious()
                                    }
                                } else if (axis == 1) {
                                    settleSheet()
                                }
                                reset()
                            },
                            onDragCancel = {
                                if (axis == 1) {
                                    scope.launch {
                                        androidx.compose.animation.core.animate(
                                            initialValue = XvoxSheetLink.progress,
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = .85f, stiffness = Spring.StiffnessMedium)
                                        ) { v, _ -> XvoxSheetLink.progress = v }
                                        drag.snapTo(0f)
                                        XvoxSheetLink.active = false
                                        mini.onDismiss()
                                    }
                                }
                                reset()
                            }
                        ) { change, delta ->
                            change.consume()
                            run {
                                val nowT = change.uptimeMillis
                                if (lastT == 0L) lastT = nowT
                                else {
                                    val dtS = (nowT - lastT) / 1000f
                                    if (dtS >= .008f) { vy = vy * .6f + (delta.y / dtS) * .4f; lastT = nowT }
                                }
                            }
                            if (axis == 0) {
                                axis = if (kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)) 2 else 1
                                if (axis == 1) {
                                    // Mount Now Playing held at the bottom, so the very first pixel
                                    // of travel moves the real sheet and nothing is faked.
                                    scope.launch { drag.snapTo(XvoxSheetLink.progress) }
                                    XvoxSheetLink.active = true
                                    mini.onClick()
                                }
                            }
                            if (axis == 1) {
                                // The bar's top follows the finger one to one.
                                val travelPx = if (top > 100f) top else fallbackTravel
                                XvoxSheetLink.progress = (XvoxSheetLink.progress - delta.y / travelPx).coerceIn(0f, 1f)
                            } else {
                                travel += delta.x
                            }
                        }
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape)) { mini.cover(Modifier.fillMaxSize()) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        mini.title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        mini.artist, color = ink.copy(alpha = .72f), fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                SheetControl(R.drawable.ic_xvox_skip_previous, "Previous", Color.Black.copy(alpha = .25f), playChip, 38.dp, 16.dp, mini.onPrevious)
                Spacer(Modifier.width(8.dp))
                SheetControl(if (mini.isPlaying) R.drawable.ic_xvox_pause else R.drawable.ic_xvox_play, "Play", playChip, playInk, 42.dp, 18.dp, mini.onToggle)
                Spacer(Modifier.width(8.dp))
                SheetControl(R.drawable.ic_xvox_skip_next, "Next", Color.Black.copy(alpha = .25f), playChip, 38.dp, 16.dp, mini.onNext)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(NavHeight)
                // The bar retires downwards while the player is pulled up.
                .graphicsLayer { translationY = navPx * p }
                .then(
                    if (blurState != null) {
                        Modifier.hazeEffect(state = blurState, style = HazeMaterials.ultraThin(navBg)) {
                            inputScale = HazeInputScale.Fixed(.5f)
                        }
                    } else Modifier
                )
                .background(navBg)
                .navigationBarsPadding(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                val tint by animateColorAsState(if (active) activeTint else idleTint, label = "navTint")
                val pop by animateFloatAsState(
                    if (active) 1.18f else 1f,
                    spring(dampingRatio = .72f, stiffness = Spring.StiffnessMedium),
                    label = "navScale"
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.size(24.dp).graphicsLayer { scaleX = pop; scaleY = pop }, contentAlignment = Alignment.Center) {
                        item.icon(tint, active)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.label, color = tint, fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** One round control on the sheet bar; both its fill and glyph follow the prototype. */
@Composable
private fun SheetControl(
    icon: Int,
    label: String,
    fill: Color,
    tint: Color,
    size: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, tween(120), label = "ctrlScale")
    Box(
        Modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(fill)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            painter = painterResource(icon),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** The song colour for the sheet when Now Playing has not painted yet. */
private fun deepAccent(accent: Color, light: Boolean): Color =
    lerp(accent, if (light) Color(0xFF3A1A0A) else Color.Black, .45f)


/**
 * Swiping a mini card up opens Now Playing on the finger, exactly like the Material bar: the card
 * rises with the hand while Now Playing follows, and letting go settles both on one progress.
 * [top] is the card's top edge on screen, i.e. how far it travels to reach the top.
 */
internal fun Modifier.miniSheetPull(mini: XvoxMini, top: () -> Float): Modifier = composed {
    val scope = rememberCoroutineScope()
    val fallback = with(LocalDensity.current) { 320.dp.toPx() }
    val vel = remember { FloatArray(1) }
    val lastT = remember { LongArray(1) }
    fun settle(forceClose: Boolean) {
        val flick = vel[0]
        scope.launch {
            val p0 = XvoxSheetLink.progress
            val open = !forceClose && when {
                flick < -450f -> p0 > .02f
                flick > 450f -> false
                else -> p0 > .22f
            }
            val travelPx = top().let { if (it > 100f) it else fallback }
            androidx.compose.animation.core.animate(
                initialValue = p0,
                targetValue = if (open) 1f else 0f,
                initialVelocity = -flick / travelPx,
                animationSpec = spring(dampingRatio = 1f, stiffness = if (open) 420f else Spring.StiffnessMedium)
            ) { v, _ -> XvoxSheetLink.progress = v.coerceIn(0f, 1f) }
            XvoxSheetLink.active = false
            if (!open) mini.onDismiss()
        }
    }
    pointerInput(mini) {
        detectVerticalDragGestures(
            onDragStart = {
                vel[0] = 0f
                lastT[0] = 0L
                XvoxSheetLink.active = true
                mini.onClick()
            },
            onDragEnd = { settle(false) },
            onDragCancel = { settle(true) }
        ) { change, dy ->
            change.consume()
            val nowT = change.uptimeMillis
            if (lastT[0] == 0L) lastT[0] = nowT
            else {
                val dtS = (nowT - lastT[0]) / 1000f
                if (dtS >= .008f) { vel[0] = vel[0] * .6f + (dy / dtS) * .4f; lastT[0] = nowT }
            }
            val travel = top().let { if (it > 100f) it else fallback }
            XvoxSheetLink.progress = (XvoxSheetLink.progress - dy / travel).coerceIn(0f, 1f)
        }
    }
}
