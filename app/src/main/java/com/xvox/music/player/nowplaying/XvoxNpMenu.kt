package com.xvox.music.player.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.using
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.effects.rememberXvoxPlate
import com.xvox.music.core.ui.effects.xvoxPlateShape
import com.xvox.music.core.ui.icons.painterResource
import kotlinx.coroutines.launch

/**
 * One row of the Now Playing three-dot menu. [group] 0 is the large button at the top; a divider
 * separates the following groups. A row with [choices] unfolds them in place.
 */
class XvoxNpMenuRow(
    val iconRes: Int,
    val label: String,
    val group: Int,
    val active: Boolean = false,
    val subtitle: String? = null,
    val choices: List<Pair<String, () -> Unit>> = emptyList(),
    /** Set on the Sleep timer row: tapping it opens the timer pages inside the card. */
    val onSleep: ((Int?) -> Unit)? = null,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit = {}
)

/** Which Now Playing surface owns the open three-dot menu (iOS and Material share the plate). */
@Stable
class XvoxNpMenuState {
    var open by mutableStateOf(false)
        private set

    fun show() {
        open = true
    }

    fun hide() {
        open = false
    }
}

/**
 * A tall glass panel that grows out of the bottom-right corner, live-blurring the player behind it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XvoxNpMenu(
    state: XvoxNpMenuState,
    rows: List<XvoxNpMenuRow>,
    accent: Color,
    backdrop: PrismalBackdrop,
    material: Boolean,
    modifier: Modifier = Modifier
) {
    if (!state.open) return
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var unfolded by remember { mutableStateOf<String?>(null) }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(150, easing = FastOutSlowInEasing))
            state.hide()
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = .76f, stiffness = 520f))
    }
    BackHandler(onBack = ::close)

    val theme = com.xvox.music.core.design.theme.XvoxTheme.colors
    val radius = if (material) 28.dp else 34.dp
    val ink = if (material) theme.primaryText else Color.White
    val tint = if (material) theme.background.copy(alpha = .78f) else Color.Black.copy(alpha = .46f)
    val line = ink.copy(alpha = .14f)
    val iosPlate = rememberXvoxPlate()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { close() } }
            .then(
                if (material) Modifier.background(Color.Black.copy(alpha = .22f * progress.value.coerceIn(0f, 1f)))
                else Modifier
            )
    ) {
        if (!material) XvoxCardScrim(progress = { progress.value })
        val tallest = maxHeight * .78f
        val plateModifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 10.dp)
            .width(260.dp)
            .graphicsLayer {
                val v = progress.value
                transformOrigin = TransformOrigin(1f, 1f)
                scaleX = .6f + .4f * v
                scaleY = .6f + .4f * v
                alpha = v.coerceIn(0f, 1f)
            }
            // Taps inside the panel must not reach the dismiss layer.
            .pointerInput(Unit) { detectTapGestures { } }
        if (material) {
            PrismalGlassSurface(
                backdrop = backdrop,
                modifier = plateModifier.border(.5.dp, line, RoundedCornerShape(radius)),
                shape = { PrismalRoundedRectangle(radius) },
                blurRadius = 22.dp,
                surfaceColor = tint,
                refractionHeightPx = with(density) { 14.dp.toPx() },
                refractionAmountPx = with(density) { 24.dp.toPx() }
            ) {
                NpMenuBody(rows, ink, accent, ink.copy(alpha = .10f), unfolded, tallest, ::close) { label -> unfolded = label }
            }
        } else {
            // iOS: the Player behind this plate is already blurred for real (the same render
            // effect the settings sheets use), so sampling it again through a shader only
            // re-projects the pixels and makes the page look like it is sliding away under the
            // finger. A plain tint over that live blur keeps the cover and the page locked to
            // their real positions.
            Box(
                plateModifier
                    .clip(xvoxPlateShape)
                    .xvoxCardLive()
                    .background(iosPlate.plate)
                    .xvoxGlassRim(
                        xvoxPlateShape,
                        hairlineColor = iosPlate.hairline
                    )
            ) {
                NpMenuBody(rows, iosPlate.ink, accent, iosPlate.pressed, unfolded, tallest, ::close) { label -> unfolded = label }
            }
        }
    }
}

private enum class NpPage { ROOT, SLEEP, CUSTOM }

private fun sleepLabel(minutes: Int): String =
    if (minutes < 60) "${minutes}m" else "${minutes / 60}h" + (minutes % 60).let { if (it > 0) " ${it}m" else "" }

/**
 * The plate's content. The main list and the Sleep timer pages live in one card: the card changes
 * height to fit the page, the old page slides out to the left and the new one comes in from the
 * right (and back the other way).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NpMenuBody(
    rows: List<XvoxNpMenuRow>,
    ink: Color,
    accent: Color,
    pressed: Color,
    unfolded: String?,
    maxHeight: androidx.compose.ui.unit.Dp,
    onClose: () -> Unit,
    onUnfold: (String?) -> Unit
) {
    var page by remember { mutableStateOf(NpPage.ROOT) }
    var customMinutes by remember { mutableStateOf(90) }
    val sleepRow = rows.firstOrNull { it.onSleep != null }
    val onSleep = sleepRow?.onSleep
    BackHandler(enabled = page != NpPage.ROOT) {
        page = if (page == NpPage.CUSTOM) NpPage.SLEEP else NpPage.ROOT
    }
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            val ease = tween<androidx.compose.ui.unit.IntOffset>(280, easing = FastOutSlowInEasing)
            (slideInHorizontally(ease) { w -> if (forward) w else -w / 3 } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(ease) { w -> if (forward) -w / 3 else w } + fadeOut(tween(140))) using
                SizeTransform(clip = true) { _, _ -> spring(dampingRatio = .9f, stiffness = 420f) }
        },
        label = "npMenuPage"
    ) { shown ->
        when (shown) {
            NpPage.ROOT -> NpMenuRoot(
                rows, ink, accent, pressed, unfolded, maxHeight, onClose,
                onOpenSleep = { page = NpPage.SLEEP }, onUnfold = onUnfold
            )
            NpPage.SLEEP -> NpSleepPage(
                ink = ink, pressed = pressed,
                running = sleepRow?.subtitle != null,
                onBack = { page = NpPage.ROOT },
                onCustom = { page = NpPage.CUSTOM },
                onPick = { minutes -> onClose(); onSleep?.invoke(minutes) }
            )
            NpPage.CUSTOM -> NpCustomSleepPage(
                ink = ink, pressed = pressed,
                minutes = customMinutes,
                onMinutes = { customMinutes = it },
                onBack = { page = NpPage.SLEEP },
                onStart = { onClose(); onSleep?.invoke(customMinutes) }
            )
        }
    }
}

@Composable
private fun NpPageHeader(ink: Color, title: String, subtitle: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onBack
                )
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(com.xvox.music.R.drawable.ic_xvox_arrow_left), "Back", tint = ink, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = ink, fontSize = 17.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp)
                Text(subtitle, color = ink.copy(alpha = .62f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .10f)))
    }
}

@Composable
private fun NpPageRow(ink: Color, pressed: Color, icon: Int?, label: String, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isPressed) pressed else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (icon != null) Icon(painterResource(icon), null, tint = ink, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(label, color = ink, fontSize = 17.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp, maxLines = 1)
    }
}

@Composable
private fun NpSleepPage(
    ink: Color,
    pressed: Color,
    running: Boolean,
    onBack: () -> Unit,
    onCustom: () -> Unit,
    onPick: (Int?) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        NpPageHeader(ink, "Sleep timer", if (running) "A timer is running" else "Pause playback after a while", onBack)
        Spacer(Modifier.height(6.dp))
        listOf(15 to "15 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "1 hour").forEach { (m, label) ->
            NpPageRow(ink, pressed, null, label) { onPick(m) }
        }
        NpPageRow(ink, pressed, null, "Custom", onCustom)
        Box(Modifier.fillMaxWidth().height(17.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .10f)))
        }
        NpPageRow(ink, pressed, com.xvox.music.R.drawable.ic_xvox_close, "Turn off timer") { onPick(null) }
    }
}

@Composable
private fun NpCustomSleepPage(
    ink: Color,
    pressed: Color,
    minutes: Int,
    onMinutes: (Int) -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        NpPageHeader(ink, "Custom", "Pause playback after a while", onBack)
        Text(
            sleepLabel(minutes), color = ink, fontSize = 30.sp, letterSpacing = (-0.5).sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "−", color = ink, fontSize = 26.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onMinutes((minutes - 5).coerceAtLeast(1)) }
                    .padding(horizontal = 10.dp)
            )
            androidx.compose.material3.Slider(
                value = minutes.toFloat(),
                onValueChange = { onMinutes(it.toInt().coerceIn(1, 480)) },
                valueRange = 1f..480f,
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = ink.copy(alpha = .25f)
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                "+", color = ink, fontSize = 26.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onMinutes((minutes + 5).coerceAtMost(480)) }
                    .padding(horizontal = 10.dp)
            )
        }
        Box(Modifier.fillMaxWidth().height(17.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .10f)))
        }
        NpPageRow(ink, pressed, com.xvox.music.R.drawable.ic_xvox_timer, "Start timer", onStart)
    }
}

/** The plate's rows. Shared by the shader plate (Material) and the tinted plate (iOS). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NpMenuRoot(
    rows: List<XvoxNpMenuRow>,
    ink: Color,
    accent: Color,
    pressed: Color,
    unfolded: String?,
    maxHeight: androidx.compose.ui.unit.Dp,
    onClose: () -> Unit,
    onOpenSleep: () -> Unit,
    onUnfold: (String?) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        // Group 0: the wide icon tiles along the top of the plate.
        Row(
            Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.filter { it.group == 0 }.forEach { row ->
                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val isPressed by interaction.collectIsPressedAsState()
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isPressed) pressed else Color.Transparent)
                        .clickable(interactionSource = interaction, indication = null) {
                            onClose(); row.onClick()
                        }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painterResource(row.iconRes), row.label, tint = ink,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
        }
        var group = 0
        rows.filter { it.group != 0 }.forEach { row ->
            if (row.group != group) {
                group = row.group
                // Hairline inset from the plate's edges, with air either side (17 dp tall).
                Box(
                    Modifier.fillMaxWidth().height(17.dp).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = .10f)))
                }
            }
            val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val isPressed by interaction.collectIsPressedAsState()
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isPressed) pressed else Color.Transparent)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onLongClick = row.onLongClick?.let { long -> { onClose(); long() } },
                        onClick = {
                            if (row.onSleep != null) {
                                onOpenSleep()
                            } else if (row.choices.isNotEmpty()) {
                                onUnfold(if (unfolded == row.label) null else row.label)
                            } else {
                                onClose()
                                row.onClick()
                            }
                        }
                    )
                    .heightIn(min = 44.dp)
                    .padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(row.iconRes), null,
                        tint = if (row.active) accent else ink,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        row.label, color = if (row.active) accent else ink,
                        fontSize = 17.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    row.subtitle?.let {
                        Text(
                            it, color = ink.copy(alpha = .62f), fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (unfolded == row.label) {
                row.choices.forEach { (label, action) ->
                    Text(
                        label, color = ink.copy(alpha = .82f), fontSize = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(pressed)
                            .clickable { onClose(); action() }
                            .padding(start = 42.dp, top = 10.dp, bottom = 10.dp, end = 12.dp)
                    )
                }
            }
        }
    }

}
