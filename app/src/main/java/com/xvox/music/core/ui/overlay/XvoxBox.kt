// EXACT CODE REPLACE KARO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/core/ui/overlay/XvoxBox.kt
package com.xvox.music.core.ui.overlay

import com.xvox.music.core.ui.blur.LocalXvoxOverlaySky
import com.xvox.music.core.ui.blur.xvoxLiveBlur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.xvox.music.core.ui.icons.painterResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxContinuousShape
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.blur.XvoxBlurLevel
import com.xvox.music.core.ui.blur.xvoxOverlayBlur
import com.xvox.music.core.ui.effects.xvoxPressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val XvoxBoxEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
/** Ease-out-expo: the sheet lands fast and settles softly, like a physical glass panel. */
val XvoxSheetEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
const val XvoxSheetEnterMs = 340
const val XvoxSheetExitMs = 240

/**
 * A bridge installed around scrollable sheet content.  It gives vertical space back to the sheet
 * before the child begins consuming an upward gesture, and contracts the sheet at content top on
 * the way down.  This keeps expansion attached to real content instead of revealing blank space.
 */
private class XvoxSheetScrollBridge(
    private val sheetHeight: () -> Float,
    private val measuredHeight: () -> Float,
    private val maxHeight: () -> Float,
    private val setSheetHeight: (Float) -> Unit,
    private val dismiss: () -> Unit,
    private val dismissDistancePx: Float
) {
    private var continuedDownwardPx = 0f

    fun consume(availableY: Float, atTop: Boolean): Float {
        if (!atTop) {
            continuedDownwardPx = 0f
            return 0f
        }
        val max = maxHeight()
        if (max <= 0f) return 0f
        val current = maxOf(sheetHeight(), measuredHeight())
        if (availableY < 0f && current < max) {
            continuedDownwardPx = 0f
            val grow = minOf(-availableY, max - current)
            if (grow > 0f) {
                setSheetHeight(current + grow)
                return -grow
            }
        }
        if (availableY > 0f) {
            // Content-led downward motion can compact a long sheet as far as 20% of the usable
            // screen before its continued pull closes it.
            val floor = minOf(current, max * .20f)
            if (current > floor) {
                val shrink = minOf(availableY, current - floor)
                setSheetHeight(current - shrink)
                // Preserve the finger's remaining motion after contraction. This makes one
                // continuous downward pull contract to ~20% and then close, rather than forcing
                // the user to lift and start a second gesture.
                val remainder = availableY - shrink
                continuedDownwardPx = remainder.coerceAtLeast(0f)
                if (continuedDownwardPx >= dismissDistancePx) dismiss()
                return if (remainder > 0f) availableY else shrink
            }
            continuedDownwardPx += availableY
            if (continuedDownwardPx >= dismissDistancePx) dismiss()
            return availableY
        } else {
            continuedDownwardPx = 0f
        }
        return 0f
    }
}

private val LocalXvoxSheetScrollBridge = staticCompositionLocalOf<XvoxSheetScrollBridge?> { null }
/** True only after an overflowing body has asked the sheet to grow from its measured content. */
val LocalXvoxSheetGrowthActive = staticCompositionLocalOf { false }

/**
 * A scroll body may report its natural maximum height. The sheet uses this to stop growth exactly
 * when the last real row and its bottom inset fit, rather than creating a blank expanded viewport.
 * The value is in pixels and is deliberately body-only (header/footer remain owned by XvoxSheet).
 */
val LocalXvoxSheetGrowthLimitReporter = staticCompositionLocalOf<((Float) -> Unit)?> { null }

/**
 * Backwards-compatible name for the application-wide option sheet.  Every overlay deliberately
 * routes through [XvoxSheet] so Profile, pickers, confirmations, Song Options, and Equalizer all
 * share the same full-width, bottom-touching behaviour.
 */
/** Sheets composed inline (e.g. inside Now Playing) opt into a live scrim by providing this plus their own overlay sky. */
val LocalXvoxLiveScrim = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun XvoxBox(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "XVOX",
    presentation: XvoxBoxPresentation = XvoxBoxPresentation.DEFAULT,
    mini: Boolean = false,
    onAddClick: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    onUndoClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    isEditing: Boolean = false,
    headerLeadingContent: (@Composable () -> Unit)? = null,
    headerTitleContent: (@Composable () -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    closeSignal: Int = 0,
    liveScrim: Boolean = false,
    content: @Composable () -> Unit
) = XvoxSheet(
    onDismiss = onDismiss,
    modifier = modifier,
    title = title,
    presentation = presentation,
    mini = mini,
    onAddClick = onAddClick,
    onBack = onBack,
    onSettingsClick = onSettingsClick,
    onUndoClick = onUndoClick,
    onEditClick = onEditClick,
    isEditing = isEditing,
    headerLeadingContent = headerLeadingContent,
    headerTitleContent = headerTitleContent,
    bottomAction = bottomAction,
    closeSignal = closeSignal,
    liveScrim = liveScrim,
    content = content
)

/**
 * Universal XVOX option sheet.
 *
 * It deliberately owns only the sheet chrome and a bounded content viewport. Existing pages keep
 * their own LazyColumn/verticalScroll state, which means they scroll internally once the sheet
 * has reached the status-bar boundary rather than leaking an unbounded vertical constraint.
 */
@Composable
fun XvoxSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "XVOX",
    presentation: XvoxBoxPresentation = XvoxBoxPresentation.DEFAULT,
    /** Retained for source compatibility; compact boxes are sheets too. */
    mini: Boolean = false,
    onAddClick: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    onUndoClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    isEditing: Boolean = false,
    headerLeadingContent: (@Composable () -> Unit)? = null,
    headerTitleContent: (@Composable () -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    closeSignal: Int = 0,
    liveScrim: Boolean = false,
    content: @Composable () -> Unit
) {
    if (presentation == XvoxBoxPresentation.HELD) {
        XvoxHeldMenuHost(
            onDismiss = onDismiss,
            modifier = modifier,
            closeSignal = closeSignal,
            liveScrim = liveScrim,
            content = content
        )
        return
    }
    if (presentation == XvoxBoxPresentation.CENTERED) {
        XvoxCenteredBox(
            onDismiss = onDismiss,
            modifier = modifier,
            title = title,
            onAddClick = onAddClick,
            onBack = onBack,
            onSettingsClick = onSettingsClick,
            onUndoClick = onUndoClick,
            onEditClick = onEditClick,
            isEditing = isEditing,
            headerLeadingContent = headerLeadingContent,
            headerTitleContent = headerTitleContent,
            bottomAction = bottomAction,
            closeSignal = closeSignal,
            liveScrim = liveScrim,
            content = content
        )
        return
    }

    val colors = XvoxTheme.colors
    val chrome = com.xvox.music.core.ui.chrome.LocalXvoxChromeStyle.current
    val optionSurface = colors.card.copy(alpha = colors.card.alpha * chrome.optionBoxBgAlpha.coerceIn(0f, 1f))
    // Bottom sheets are edge-attached materials: retain rounded top corners only, never a
    // floating side/bottom outline that makes the sheet look detached from the screen.
    val scrimColor = if (colors.isLight) colors.primaryText else colors.background
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    // Target the entrance before the first composition frame. A post-composition LaunchedEffect
    // added a visible beat before every sheet began its upward entrance.
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    run {
        val ctl = LocalXvoxOverlayController.current
        if (liveScrim) {
            androidx.compose.runtime.LaunchedEffect(closing) { ctl.sheetBlurActive = !closing }
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { ctl.sheetBlurActive = false } }
        }
    }
    // The scrim is immediately opaque on open, then fades independently as the sheet closes.
    // This leaves the sheet as the only travelling layer while the host owns one dim layer.
    val scrimAlpha by animateFloatAsState(
        // The live sheet backdrop now carries the visual separation; retain only a quiet dim
        // veil so the page is recognizably present through the stronger blur above the sheet.
        targetValue = if (closing) 0f else .24f,
        animationSpec = tween(
            durationMillis = if (closing) XvoxSheetExitMs + 60 else XvoxSheetEnterMs + 80,
            easing = XvoxBoxEasing
        ),
        label = "sheetScrim"
    )
    val swallowInteraction = remember { MutableInteractionSource() }

    fun close() {
        if (closing) return
        closing = true
        visibility.targetState = false
        scope.launch {
            // Keep the host mounted through the sheet's complete downward exit and its matching
            // scrim fade, so the host never unmounts before either motion completes.
            delay(XvoxSheetExitMs + 20L)
            dismiss()
        }
    }

    BackHandler(onBack = ::close)
    // Content X / Done buttons call overlays.hideBox(); route them through the same animated close.
    val initialCloseSignal = remember { closeSignal }
    LaunchedEffect(closeSignal) { if (closeSignal != initialCloseSignal) close() }
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                // The light scrim blur fades in/out with the dim layer instead of popping.
                .graphicsLayer { alpha = (scrimAlpha / .24f).coerceIn(0f, 1f) }
                // This is a sibling of the live app capture in XvoxAppRoot, so the empty space
                // above a sheet blurs the actual page instead of merely applying a dark scrim.
                .xvoxLiveBlur(
                    shape = RoundedCornerShape(0.dp),
                    level = XvoxBlurLevel.SheetBackdrop,
                    baseColor = scrimColor,
                    // Only the host-level sheet (a sibling OUTSIDE the captured app layer) may
                    // sample the app. A sheet composed INSIDE the captured layer (Now Playing,
                    // Settings) would sample itself recursively and crash natively.
                    sky = null,
                    borderWidth = 0.dp
                )
                .drawBehind { drawRect(scrimColor, alpha = scrimAlpha) }
                .clickable(remember { MutableInteractionSource() }, indication = null) { close() }
        )

        BoxWithConstraints(
            // Keep every bottom-sheet action above the keyboard instead of letting the IME
            // cover its lower controls or the active text field.
            modifier = Modifier.matchParentSize().imePadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            val statusTopPx = WindowInsets.statusBars.getTop(density)
            val maxSheetHeight = with(density) {
                (constraints.maxHeight - statusTopPx).coerceAtLeast(1).toDp()
            }
            val maxSheetHeightPx = with(density) { maxSheetHeight.toPx() }
            val songOptionsPresentation = presentation == XvoxBoxPresentation.SONG_OPTIONS

            // A sheet now always opens at its measured content height.  No presentation is
            // allowed to claim a speculative half screen: the max bound is only reached when
            // its real body cannot physically fit above the status bar.
            val contentContractFloorPx = maxSheetHeightPx * .20f
            val pillCloseHeightPx = maxSheetHeightPx * .40f
            var requestedHeightPx by remember(presentation) { mutableFloatStateOf(0f) }
            var measuredHeightPx by remember { mutableIntStateOf(0) }
            // Equalizer begins at exactly its real content height—never an empty oversized
            // panel. Once that compact height is measured, enabling Bands grows the *body*
            // beneath the fixed sheet chrome; the listener can scroll upward to expand the
            // sheet deliberately, then scroll the remaining content inside it.
            var equalizerBaseHeightPx by remember(presentation, maxSheetHeightPx) { mutableFloatStateOf(0f) }
            var bodyViewportHeightPx by remember { mutableFloatStateOf(0f) }
            // Default to no content cap. Scroll bodies such as Queue report their real
            // natural list height so bottom-anchored growth ends on the last row, not blank.
            val reportedBodyGrowthLimitPx = remember { mutableFloatStateOf(Float.POSITIVE_INFINITY) }
            val reportBodyGrowthLimit = remember {
                { naturalBodyHeightPx: Float ->
                    reportedBodyGrowthLimitPx.floatValue = naturalBodyHeightPx.coerceAtLeast(0f)
                }
            }
            var dragStartHeightPx by remember { mutableFloatStateOf(0f) }
            var dragDeltaPx by remember { mutableFloatStateOf(0f) }

            fun contentBoundedMaxHeightPx(): Float {
                val naturalBodyLimit = reportedBodyGrowthLimitPx.floatValue
                val contentBound = if (
                    naturalBodyLimit.isFinite() && measuredHeightPx > 0 && bodyViewportHeightPx > 0f
                ) {
                    // Header/chrome stays fixed while the body grows upward from the screen
                    // bottom. Cap precisely at the final real body row and its inset.
                    measuredHeightPx.toFloat() - bodyViewportHeightPx + naturalBodyLimit
                } else {
                    maxSheetHeightPx
                }
                return minOf(maxSheetHeightPx, contentBound).coerceAtLeast(1f)
            }

            LaunchedEffect(
                maxSheetHeightPx,
                reportedBodyGrowthLimitPx.floatValue,
                bodyViewportHeightPx,
                measuredHeightPx
            ) {
                val cap = contentBoundedMaxHeightPx()
                if (requestedHeightPx > cap) requestedHeightPx = cap
            }
            val contentScrollBridge = remember(maxSheetHeightPx, density) {
                XvoxSheetScrollBridge(
                    sheetHeight = { requestedHeightPx },
                    measuredHeight = { measuredHeightPx.toFloat() },
                    maxHeight = { contentBoundedMaxHeightPx() },
                    setSheetHeight = { next ->
                        requestedHeightPx = next.coerceIn(1f, contentBoundedMaxHeightPx())
                    },
                    dismiss = ::close,
                    dismissDistancePx = with(density) { 52.dp.toPx() }
                )
            }
            // Body scrolling is intentionally delegated to xvoxBoxScroll. It knows whether
            // a ScrollState/Lazy list really has overflow and is at its top; a universal
            // parent interceptor cannot know that and used to steal ordinary body scrolls.

            val requestedHeight: Dp? = requestedHeightPx
                .takeIf { it > 0f }
                ?.let { with(density) { it.coerceIn(1f, contentBoundedMaxHeightPx()).toDp() } }
            val sheetShape = com.xvox.music.core.design.theme.XvoxContinuousShape(30.dp)
            val lockedEqualizerHeight = equalizerBaseHeightPx
                .takeIf { presentation == XvoxBoxPresentation.EQUALIZER && requestedHeight == null && it > 0f }
                ?.let { with(density) { it.toDp() } }
            val sheetSizing = when {
                requestedHeight != null -> Modifier.height(requestedHeight)
                // Preserve the naturally measured compact EQ frame when rows are toggled on.
                // It never creates blank space at open, and only expands in response to a
                // real upward scroll gesture from the body/drag handle.
                lockedEqualizerHeight != null -> Modifier.height(lockedEqualizerHeight)
                else -> Modifier.heightIn(max = maxSheetHeight)
            }

            AnimatedVisibility(
                visibleState = visibility,
                // The dim canvas is already full-screen and stationary. Only this material
                // sheet travels from the bottom, which eliminates the old illusion that the
                // faded backdrop itself was sliding upward with the content.
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(XvoxSheetEnterMs, easing = XvoxSheetEnterEasing)
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(XvoxSheetExitMs, easing = XvoxBoxEasing)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(sheetSizing)
                        .xvoxOverlayBlur(
                            shape = sheetShape,
                            level = XvoxBlurLevel.Sheet,
                            baseColor = optionSurface,
                            borderAlpha = .72f
                        )
                        .clickable(swallowInteraction, indication = null) { }
                        .onGloballyPositioned { layout ->
                            measuredHeightPx = layout.size.height
                            if (
                                presentation == XvoxBoxPresentation.EQUALIZER &&
                                equalizerBaseHeightPx <= 0f && layout.size.height > 0
                            ) {
                                equalizerBaseHeightPx = layout.size.height.toFloat()
                            }
                        }
                        .semantics { paneTitle = title }
                ) {
                    // This is a real drag pill, not a decorative handle. Downward release
                    // closes from wherever the sheet is currently expanded; upward movement
                    // grows the sheet and leaves the bounded body to scroll at its maximum.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            // Never key this gesture detector to the measured/requested
                            // height: those values change while dragging and used to restart
                            // the handler beneath the user's finger.
                            .pointerInput(maxSheetHeightPx, presentation) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        dragDeltaPx = 0f
                                        dragStartHeightPx = maxOf(
                                            measuredHeightPx.toFloat(),
                                            requestedHeightPx
                                        )
                                    },
                                    onVerticalDrag = { change, amount ->
                                        change.consume()
                                        dragDeltaPx += amount
                                        if (dragDeltaPx < 0f) {
                                            // A short/intrinsic sheet has already measured all
                                            // of its content. Do not turn a pill pull into
                                            // empty extra viewport; only an overflowing (or
                                            // previously contracted) sheet may grow.
                                            val canGrow = requestedHeightPx > 0f ||
                                                measuredHeightPx >= maxSheetHeightPx - 2f
                                            if (canGrow) {
                                                requestedHeightPx = (dragStartHeightPx - dragDeltaPx)
                                                    .coerceIn(1f, contentBoundedMaxHeightPx())
                                            }
                                        } else if (dragStartHeightPx > contentContractFloorPx) {
                                            // A pill drag can compact continuously; it only
                                            // closes after the sheet has crossed 40% height.
                                            requestedHeightPx = (dragStartHeightPx - dragDeltaPx)
                                                .coerceAtLeast(contentContractFloorPx)
                                        }
                                    },
                                    onDragEnd = {
                                        val dismissThreshold = with(density) { 52.dp.toPx() }
                                        val currentHeight = requestedHeightPx.takeIf { it > 0f }
                                            ?: measuredHeightPx.toFloat()
                                        // A direct pill drag only dismisses after crossing
                                        // the requested ~40% visible-height point.
                                        if (dragDeltaPx > dismissThreshold && currentHeight <= pillCloseHeightPx + 2f) {
                                            close()
                                        } else if (dragDeltaPx < 0f) {
                                            requestedHeightPx = requestedHeightPx.coerceAtMost(contentBoundedMaxHeightPx())
                                        }
                                        dragDeltaPx = 0f
                                    },
                                    onDragCancel = { dragDeltaPx = 0f }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.secondaryText.copy(alpha = .42f))
                        )
                    }

                    XvoxSheetHeader(
                        title = title,
                        songOptionsPresentation = songOptionsPresentation,
                        onBack = onBack,
                        onAddClick = onAddClick,
                        onSettingsClick = onSettingsClick,
                        onUndoClick = onUndoClick,
                        onEditClick = onEditClick,
                        isEditing = isEditing,
                        headerLeadingContent = headerLeadingContent,
                        headerTitleContent = headerTitleContent,
                        onClose = ::close
                    )

                    // All sheets are deliberately line-free beneath the Header. The clipped
                    // body begins directly after Header's own touch-safe lower inset.
                    val bodyHorizontal = when {
                        // Profile supplies 16dp inner padding to ordinary form fields itself;
                        // the shared viewport stays edge-to-edge for the avatar carousel.
                        presentation == XvoxBoxPresentation.PROFILE -> 0.dp
                        songOptionsPresentation -> 12.dp
                        presentation == XvoxBoxPresentation.EQUALIZER -> 16.dp
                        else -> 16.dp
                    }
                    // The body always owns the flexible sheet lane. With fill=false a compact
                    // sheet still wraps its content, while an IME can only shrink this viewport
                    // instead of pushing the fixed footer below the keyboard.
                    val bodyViewport = if (
                        requestedHeight != null ||
                        (presentation == XvoxBoxPresentation.EQUALIZER && equalizerBaseHeightPx > 0f)
                    ) Modifier.weight(1f) else Modifier.weight(1f, fill = false)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(bodyViewport)
                            .heightIn(min = 0.dp)
                            .onGloballyPositioned { bodyViewportHeightPx = it.size.height.toFloat() }
                            // The viewport stays clipped beneath Header/footer. Keep a small
                            // content-safe inset, but deliberately draw no separator line.
                            .clipToBounds()
                            .padding(
                                start = bodyHorizontal,
                                top = 6.dp,
                                end = bodyHorizontal,
                                // Profile's final Brightness slider belongs visually close to
                                // its fixed transaction footer; other sheet bodies retain the
                                // normal breathing room.
                                bottom = if (presentation == XvoxBoxPresentation.PROFILE) 2.dp else 10.dp
                            )
                    ) {
                        CompositionLocalProvider(
                            LocalXvoxSheetScrollBridge provides contentScrollBridge,
                            LocalXvoxSheetGrowthActive provides (requestedHeight != null),
                            LocalXvoxSheetGrowthLimitReporter provides reportBodyGrowthLimit
                        ) {
                            androidx.compose.runtime.CompositionLocalProvider(com.xvox.music.core.ui.blur.LocalXvoxInSheet provides true) { content() }
                        }
                    }

                    bottomAction?.let { footer ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Nested IME insets are consumed by the outer sheet when it
                                // already moved; otherwise this is the final guarantee that
                                // Okay / Cancel / Reset stay above an opened keyboard.
                                .imePadding()
                                // Keep transactional buttons close to the body while still
                                // lifting the whole footer above the keyboard.
                                .padding(
                                    horizontal = 16.dp,
                                    // Keep Profile's three fixed-size actions near its body,
                                    // while imePadding above moves the entire footer rather
                                    // than compressing individual buttons.
                                    vertical = if (presentation == XvoxBoxPresentation.PROFILE) 4.dp else 7.dp
                                )
                        ) {
                            androidx.compose.runtime.CompositionLocalProvider(com.xvox.music.core.ui.blur.LocalXvoxInSheet provides true) { footer() }
                        }
                    }
                }
            }
        }
    }
}


/** A compact centred surface reserved for a secondary picker, confirmation, or deeper choice. */
@Composable
private fun XvoxCenteredBox(
    onDismiss: () -> Unit,
    modifier: Modifier,
    title: String,
    onAddClick: (() -> Unit)?,
    onBack: (() -> Unit)?,
    onSettingsClick: (() -> Unit)?,
    onUndoClick: (() -> Unit)?,
    onEditClick: (() -> Unit)?,
    isEditing: Boolean,
    headerLeadingContent: (@Composable () -> Unit)?,
    headerTitleContent: (@Composable () -> Unit)?,
    bottomAction: (@Composable () -> Unit)?,
    closeSignal: Int = 0,
    liveScrim: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = XvoxTheme.colors
    val chrome = com.xvox.music.core.ui.chrome.LocalXvoxChromeStyle.current
    val optionSurface = colors.card.copy(alpha = colors.card.alpha * chrome.optionBoxBgAlpha.coerceIn(0f, 1f))
    val optionEdgeBase = com.xvox.music.core.ui.chrome.parseHexColor(chrome.optionBoxBorder) ?: colors.cardBorder
    val optionEdge = optionEdgeBase.copy(alpha = optionEdgeBase.alpha * chrome.optionBoxBorderAlpha.coerceIn(0f, 1f))
    val showOptionBorder = true
    val scrimColor = if (colors.isLight) colors.primaryText else colors.background
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    // Set the target before first draw so centered choices have the same no-delay entrance as
    // bottom sheets while still fading smoothly.
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    run {
        val ctl = LocalXvoxOverlayController.current
        if (liveScrim) {
            androidx.compose.runtime.LaunchedEffect(closing) { ctl.sheetBlurActive = !closing }
            androidx.compose.runtime.DisposableEffect(Unit) { onDispose { ctl.sheetBlurActive = false } }
        }
    }
    // Centered choices paint their dim layer immediately and fade it only while closing.
    val scrimAlpha by animateFloatAsState(
        targetValue = if (closing) 0f else .4f,
        animationSpec = tween(
            durationMillis = if (closing) XvoxSheetExitMs else XvoxSheetEnterMs,
            easing = XvoxBoxEasing
        ),
        label = "centeredScrim"
    )
    val swallowInteraction = remember { MutableInteractionSource() }

    fun close() {
        if (closing) return
        closing = true
        visibility.targetState = false
        scope.launch {
            // Match the compact surface's downward travel and its synchronized scrim fade before
            // unmounting the overlay.
            delay(XvoxSheetExitMs + 20L)
            dismiss()
        }
    }

    BackHandler(onBack = ::close)
    // Content X / Done buttons call overlays.hideBox(); route them through the same animated close.
    val initialCloseSignal = remember { closeSignal }
    LaunchedEffect(closeSignal) { if (closeSignal != initialCloseSignal) close() }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            // Centered secondary sheets need the same keyboard-safe viewport contract as
            // bottom sheets; this shifts their footer controls above the IME as it opens.
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        // Centered secondary sheets share the same content-led height contract as bottom
        // sheets. They remain compact for short choices and can grow to the status-bar limit
        // when an attached body scroll reports real overflow.
        val density = LocalDensity.current
        val statusTopPx = WindowInsets.statusBars.getTop(density)
        val maxCenteredHeight = with(density) {
            (constraints.maxHeight - statusTopPx).coerceAtLeast(1).toDp()
        }
        val maxCenteredHeightPx = with(density) { maxCenteredHeight.toPx() }
        var requestedHeightPx by remember { mutableFloatStateOf(0f) }
        var measuredHeightPx by remember { mutableIntStateOf(0) }
        LaunchedEffect(maxCenteredHeightPx) {
            if (requestedHeightPx > maxCenteredHeightPx) requestedHeightPx = maxCenteredHeightPx
        }
        val contentScrollBridge = remember(maxCenteredHeightPx, density) {
            XvoxSheetScrollBridge(
                sheetHeight = { requestedHeightPx },
                measuredHeight = { measuredHeightPx.toFloat() },
                maxHeight = { maxCenteredHeightPx },
                setSheetHeight = { next -> requestedHeightPx = next.coerceIn(1f, maxCenteredHeightPx) },
                dismiss = ::close,
                dismissDistancePx = with(density) { 52.dp.toPx() }
            )
        }
        val requestedHeight: Dp? = requestedHeightPx
            .takeIf { it > 0f }
            ?.let { with(density) { it.coerceIn(1f, maxCenteredHeightPx).toDp() } }
        val centeredShape = XvoxContinuousShape(14.dp)
        val centeredSizing = if (requestedHeight != null) {
            Modifier.height(requestedHeight)
        } else {
            Modifier.heightIn(max = maxCenteredHeight)
        }

        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = (scrimAlpha / .4f).coerceIn(0f, 1f) }
                .xvoxLiveBlur(
                    shape = RoundedCornerShape(0.dp),
                    level = XvoxBlurLevel.SheetBackdrop,
                    baseColor = scrimColor,
                    // Only the host-level sheet (a sibling OUTSIDE the captured app layer) may
                    // sample the app. A sheet composed INSIDE the captured layer (Now Playing,
                    // Settings) would sample itself recursively and crash natively.
                    sky = null,
                    borderWidth = 0.dp
                )
                .drawBehind { drawRect(scrimColor, alpha = scrimAlpha) }
                .clickable(remember { MutableInteractionSource() }, indication = null) { close() }
        )
        AnimatedVisibility(
            visibleState = visibility,
            // Preserve one stationary dim layer for compact pickers too. The picker itself
            // rises and falls independently; no background pixel participates in that motion.
            enter = slideInVertically(
                initialOffsetY = { (constraints.maxHeight + it) / 2 },
                animationSpec = tween(XvoxSheetEnterMs, easing = XvoxSheetEnterEasing)
            ),
            exit = slideOutVertically(
                targetOffsetY = { (constraints.maxHeight + it) / 2 },
                animationSpec = tween(XvoxSheetExitMs, easing = XvoxBoxEasing)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 320.dp)
                    .then(centeredSizing)
                    .xvoxOverlayBlur(
                        shape = centeredShape,
                        level = XvoxBlurLevel.Sheet,
                        baseColor = optionSurface,
                        borderColor = optionEdge,
                        borderAlpha = if (showOptionBorder) 1f else 0f,
                        borderWidth = if (showOptionBorder) .7.dp else 0.dp
                    )
                    .clickable(swallowInteraction, indication = null) { }
                    .onGloballyPositioned { measuredHeightPx = it.size.height }
                    .semantics { paneTitle = title }
            ) {
                XvoxSheetHeader(
                    title = title,
                    songOptionsPresentation = false,
                    onBack = onBack,
                    onAddClick = onAddClick,
                    onSettingsClick = onSettingsClick,
                    onUndoClick = onUndoClick,
                    onEditClick = onEditClick,
                    isEditing = isEditing,
                    headerLeadingContent = headerLeadingContent,
                    headerTitleContent = headerTitleContent,
                    onClose = ::close
                )
                val bodyViewport = if (requestedHeight != null) Modifier.weight(1f) else Modifier.weight(1f, fill = false)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(bodyViewport)
                        .heightIn(min = 0.dp)
                        .clipToBounds()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    CompositionLocalProvider(
                        LocalXvoxSheetScrollBridge provides contentScrollBridge,
                        LocalXvoxSheetGrowthActive provides (requestedHeight != null)
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(com.xvox.music.core.ui.blur.LocalXvoxInSheet provides true) { content() }
                    }
                }
                bottomAction?.let { footer ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) { androidx.compose.runtime.CompositionLocalProvider(com.xvox.music.core.ui.blur.LocalXvoxInSheet provides true) { footer() } }
                }
            }
        }
    }
}

@Composable
private fun XvoxSheetHeader(
    title: String,
    songOptionsPresentation: Boolean,
    onBack: (() -> Unit)?,
    onAddClick: (() -> Unit)?,
    onSettingsClick: (() -> Unit)?,
    onUndoClick: (() -> Unit)?,
    onEditClick: (() -> Unit)?,
    isEditing: Boolean,
    headerLeadingContent: (@Composable () -> Unit)?,
    headerTitleContent: (@Composable () -> Unit)?,
    onClose: () -> Unit
) {
    val colors = XvoxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 1.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        onBack?.let { back ->
            Icon(
                painter = painterResource(R.drawable.ic_xvox_arrow_left),
                contentDescription = "Back",
                tint = colors.primaryText,
                modifier = Modifier
                    .size(40.dp)
                    .xvoxPressScale(onClick = back)
                    .padding(10.dp)
            )
        }
        headerLeadingContent?.let {
            it()
            Spacer(Modifier.width(10.dp))
        }
        if (headerTitleContent != null) {
            Box(modifier = Modifier.weight(1f)) { headerTitleContent() }
        } else {
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            onSettingsClick?.let { XvoxSheetHeaderAction(R.drawable.ic_xvox_settings, "Settings", it) }
            onUndoClick?.let { XvoxSheetHeaderAction(R.drawable.ic_xvox_undo, "Undo", it) }
            onEditClick?.let {
                XvoxSheetHeaderAction(
                    if (isEditing) R.drawable.ic_xvox_check else R.drawable.ic_xvox_edit,
                    if (isEditing) "Save" else "Edit",
                    it
                )
            }
            onAddClick?.let { XvoxSheetHeaderAction(R.drawable.ic_xvox_add, "Add", it) }
            XvoxSheetHeaderAction(
                icon = R.drawable.ic_xvox_close,
                description = "Close $title",
                onClick = onClose,
                tint = if (songOptionsPresentation) colors.secondaryText else colors.primaryText
            )
        }
    }
}

@Composable
private fun XvoxSheetHeaderAction(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    tint: Color = XvoxTheme.colors.primaryText
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .xvoxPressScale(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Attach a normal [ScrollState] to the containing sheet's expand/contract mechanics.  Non-scroll
 * callers remain source-compatible and simply receive their original modifier.
 */
@Composable
fun Modifier.xvoxBoxScroll(scrollState: Any? = null): Modifier {
    val bridge = LocalXvoxSheetScrollBridge.current ?: return this
    // ScrollState, LazyListState, and LazyGridState cover the sheet bodies in this app. Supporting
    // all three keeps the expand → internal-scroll → contract → close model consistent.
    val isAtTop: () -> Boolean
    val hasOverflow: () -> Boolean
    when (scrollState) {
        is ScrollState -> {
            isAtTop = { scrollState.value == 0 }
            hasOverflow = { scrollState.maxValue > 0 }
        }
        is LazyListState -> {
            isAtTop = { scrollState.firstVisibleItemIndex == 0 && scrollState.firstVisibleItemScrollOffset == 0 }
            hasOverflow = { scrollState.canScrollForward || scrollState.firstVisibleItemIndex > 0 }
        }
        is LazyGridState -> {
            isAtTop = { scrollState.firstVisibleItemIndex == 0 && scrollState.firstVisibleItemScrollOffset == 0 }
            hasOverflow = { scrollState.canScrollForward || scrollState.firstVisibleItemIndex > 0 }
        }
        else -> return this
    }
    val connection = remember(bridge, scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Do not grow a compact body that has no hidden content; that would expose empty
                // sheet space. Large/overflowing bodies consume upward movement to grow first.
                if (available.y < 0f && !hasOverflow()) return Offset.Zero
                val consumedY = bridge.consume(available.y, atTop = isAtTop())
                return Offset(0f, consumedY)
            }
        }
    }
    return this.nestedScroll(connection)
}
