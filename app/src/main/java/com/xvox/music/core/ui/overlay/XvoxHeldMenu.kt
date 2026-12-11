// NAYI FILE BANAO (poori file) - koi extra kaam nahi. Path: app/src/main/java/com/xvox/music/core/ui/overlay/XvoxHeldMenu.kt
package com.xvox.music.core.ui.overlay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.xvox.music.core.ui.blur.xvoxGlassRim
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import com.xvox.music.core.ui.effects.XvoxHeldItem
import com.xvox.music.core.ui.effects.XvoxLongPressOrigin
import kotlin.math.roundToInt
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.blur.XvoxBlurLevel
import com.xvox.music.player.nowplaying.xvoxCardLive
import com.xvox.music.core.ui.blur.xvoxLiveBlur

/**
 * "Held item" presentation (the way BitChord / Apple Music open a long-press): the page behind is
 * blurred and dimmed, the held song lifts off the page with a small spring pop and its actions hang
 * under it. There is no sheet card, handle or footer; tapping outside or Back closes it.
 */
@Composable
fun XvoxHeldMenuHost(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    closeSignal: Int = 0,
    liveScrim: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = XvoxTheme.colors
    val scrimColor = if (colors.isLight) colors.primaryText else colors.background
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val dismiss by rememberUpdatedState(onDismiss)
    val ctl = LocalXvoxOverlayController.current

    val held = remember { XvoxLongPressOrigin.consume() }
    // A held card always blurs the live page behind it, like BitChord's held menu.
    val pageBackdrop = com.xvox.music.core.ui.effects.XvoxPageBackdrop.haze
    val cardOnly = pageBackdrop != null && com.xvox.music.core.ui.effects.XvoxPageBackdrop.cardOnly
    // With the page recorded, a held card blurs it through Glasmio's backdrop pipeline; the
    // app-level blur is only the fallback when there is no recorded page.
    if ((liveScrim && !cardOnly) || (held != null && pageBackdrop == null)) {
        LaunchedEffect(closing) { ctl.sheetBlurActive = !closing }
        DisposableEffect(Unit) { onDispose { ctl.sheetBlurActive = false } }
    }

    LaunchedEffect(closing) {
        if (!closing) {
            // Under-damped on purpose: the small overshoot is the "pop" of the item coming off the page.
            progress.animateTo(1f, spring(dampingRatio = .8f, stiffness = 760f))
        } else {
            progress.animateTo(0f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            dismiss()
        }
    }
    fun close() { if (!closing) closing = true }

    BackHandler(onBack = ::close)
    val initialCloseSignal = remember { closeSignal }
    LaunchedEffect(closeSignal) { if (closeSignal != initialCloseSignal) close() }

    // A held card: lift it out of the list. A three-dot open has no held card and falls through
    // to the centred layout below.
    // The original steps aside only once the lifted copy has its picture, so there is never a
    // frame with neither (that gap was the flicker).
    val heldImage = held?.image
    androidx.compose.runtime.DisposableEffect(held, heldImage != null) {
        XvoxLongPressOrigin.lifted = if (heldImage != null) held?.bounds else null
        onDispose { XvoxLongPressOrigin.lifted = null }
    }
    if (held != null) {
        XvoxLiftedMenu(
            held = held,
            progress = { progress.value },
            pageBackdrop = pageBackdrop,
            scrimColor = scrimColor,
            onScrimClick = ::close,
            modifier = modifier,
            content = content
        )
        return
    }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .then(
                    if (cardOnly) Modifier else Modifier.xvoxLiveBlur(
                        shape = RoundedCornerShape(0.dp),
                        level = XvoxBlurLevel.SheetBackdrop,
                        baseColor = scrimColor,
                        // Host-level sibling of the captured app layer, so it may sample the page.
                        sky = null,
                        borderWidth = 0.dp
                    )
                )
                .drawBehind { drawRect(scrimColor, alpha = .30f) }
                .clickable(remember { MutableInteractionSource() }, indication = null) { close() }
        )
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .graphicsLayer {
                    val p = progress.value
                    val s = lerp(.86f, 1f, p)
                    scaleX = s
                    scaleY = s
                    alpha = p.coerceIn(0f, 1f)
                }
                // Taps on empty space inside the content area still dismiss; content consumes its own.
                .clickable(remember { MutableInteractionSource() }, indication = null) { close() },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.pointerInput(Unit) {}) { content() }
        }
    }
}


/** True inside a lifted menu: the content then draws only its actions, not its own cover card. */
val LocalXvoxHeldLifted = compositionLocalOf { false }

private val MenuPlateRadius = 30.dp
private val LiftMenuWidth = 256.dp

/**
 * BitChord's HeldContextMenu: the held card, exactly as it was drawn, pops out of its list onto a
 * frosted plate while the page behind blurs; the actions hang off it, below by preference and above
 * when the card is low on screen. Under-damped spring = the small overshoot is the "pop".
 */
@OptIn(ExperimentalHazeApi::class, ExperimentalHazeMaterialsApi::class)
@Composable
private fun XvoxLiftedMenu(
    held: XvoxHeldItem,
    progress: () -> Float,
    pageBackdrop: dev.chrisbanes.haze.HazeState?,
    scrimColor: Color,
    onScrimClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    val colors = XvoxTheme.colors
    val dark = !colors.isLight
    val plate = (if (dark) Color.Black else Color.White).copy(alpha = com.xvox.music.core.ui.effects.XvoxGlassLevel.plateAlpha)
    val hairline = if (dark) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .06f)
    val platePadding = 4.dp
    val cardShape = RoundedCornerShape(held.corner + platePadding)
    val pictureShape = RoundedCornerShape(held.corner)
    val insets = WindowInsets.safeDrawing
    var overlayOffset by remember { mutableStateOf(Offset.Zero) }

    Layout(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOffset = it.positionInWindow() },
        content = {
            // 0: the page, pushed back (blur sibling + dim).
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                    .then(
                        if (pageBackdrop != null && com.xvox.music.core.ui.effects.XvoxPageBackdrop.cardOnly) {
                            Modifier
                        } else if (pageBackdrop != null) {
                            // BitChord's held-menu blur, unchanged: Haze ultra-thin over the live page.
                            Modifier.hazeEffect(
                                state = pageBackdrop,
                                style = HazeMaterials.ultraThin(colors.background)
                            ) {
                                inputScale = HazeInputScale.Fixed(0.33f)
                            }
                        } else {
                            Modifier.xvoxLiveBlur(
                                shape = RoundedCornerShape(0.dp),
                                level = XvoxBlurLevel.SheetBackdrop,
                                baseColor = scrimColor,
                                sky = null,
                                borderWidth = 0.dp
                            )
                        }
                    )
                    .drawBehind { drawRect(scrimColor, alpha = if (dark) .30f else .10f) }
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onScrimClick() }
            )
            // 1: the held card on its plate.
            Box(Modifier.pointerInput(Unit) {}) {
                // Only the frosted plate fades in; the picture is opaque from the first frame, so it
                // replaces the original card exactly instead of dipping through transparency.
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                        .clip(cardShape)
                        .xvoxCardLive()
                        .background(plate)
                        .xvoxGlassRim(cardShape, hairlineColor = hairline)
                )
                held.image?.let { image ->
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize().padding(platePadding).clip(pictureShape)
                    )
                }
            }
            // 2: the actions.
            Box(Modifier.pointerInput(Unit) {}) {
                CompositionLocalProvider(LocalXvoxHeldLifted provides true) { content() }
            }
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val margin = 12.dp.roundToPx()
        val gap = 10.dp.roundToPx()
        val pad = platePadding.roundToPx()
        val top = insets.getTop(this) + 8.dp.roundToPx()
        val bottom = height - insets.getBottom(this) - 8.dp.roundToPx()

        val backdrop = measurables[0].measure(Constraints.fixed(width, height))

        val itemBounds = held.bounds.translate(-overlayOffset)
        // Card apne size aur apni jagah par hi rehta hai.
        val plateW = (itemBounds.width.roundToInt() + pad * 2).coerceAtLeast(1)
        val plateH = (itemBounds.height.roundToInt() + pad * 2).coerceAtLeast(1)
        val card = measurables[1].measure(Constraints.fixed(plateW, plateH))
        val visualW = plateW.toFloat()
        val visualH = plateH.toFloat()

        val menuWidth = (width - margin * 2).coerceAtMost(LiftMenuWidth.roundToPx()).coerceAtLeast(0)
        val menuMaxHeight = (bottom - top - visualH.roundToInt() - gap).coerceAtLeast(0)
        val menu = measurables[2].measure(
            Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = menuMaxHeight)
        )

        // Sirf tab khisakta hai jab screen se bahar ho ya menu ki jagah na bache.
        val visualLeft = (itemBounds.left - pad)
            .coerceIn(-pad.toFloat(), (width - plateW + pad).toFloat().coerceAtLeast(-pad.toFloat()))
        var visualTop = (itemBounds.top - pad)
            .coerceIn(top.toFloat(), (bottom - visualH).coerceAtLeast(top.toFloat()))
        val menuBelow: Boolean
        when {
            visualTop + visualH + gap + menu.height <= bottom -> menuBelow = true
            visualTop - gap - menu.height >= top -> menuBelow = false
            else -> {
                val upTop = (bottom - menu.height - gap - visualH).coerceAtLeast(top.toFloat())
                val downTop = (top + menu.height + gap).toFloat()
                    .coerceAtMost((bottom - visualH).coerceAtLeast(top.toFloat()))
                menuBelow = visualTop - upTop <= downTop - visualTop
                visualTop = if (menuBelow) upTop else downTop
            }
        }
        val visualCenterX = visualLeft + visualW / 2f
        val visualCenterY = visualTop + visualH / 2f

        // The menu hangs off the card's nearer edge, so a right-hand column keeps it under itself.
        val alignEnd = visualCenterX > width / 2f
        val menuX = (if (alignEnd) visualLeft + visualW - menuWidth else visualLeft).roundToInt()
            .coerceIn(margin, (width - margin - menuWidth).coerceAtLeast(margin))
        val menuY = if (menuBelow) (visualTop + visualH + gap).roundToInt()
        else (visualTop - gap - menu.height).roundToInt()

        val cardX = (visualCenterX - plateW / 2f).roundToInt()
        val cardY = (visualCenterY - plateH / 2f).roundToInt()
        val fromDx = itemBounds.center.x - visualCenterX
        val fromDy = itemBounds.center.y - visualCenterY

        layout(width, height) {
            backdrop.place(0, 0)
            card.placeWithLayer(cardX, cardY) {
                val p = progress()
                val scale = lerp(1f, 1.02f, p)
                scaleX = scale
                scaleY = scale
                translationX = lerp(fromDx, 0f, p)
                translationY = lerp(fromDy, 0f, p)
            }
            menu.placeWithLayer(menuX, menuY) {
                val p = progress()
                alpha = ((p - .1f) / .9f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(
                    pivotFractionX = if (alignEnd) 1f else 0f,
                    pivotFractionY = if (menuBelow) 0f else 1f
                )
                val scale = lerp(.55f, 1f, p)
                scaleX = scale
                scaleY = scale
                translationX = lerp(fromDx, 0f, p)
                translationY = lerp(fromDy, 0f, p)
            }
        }
    }
}
