package com.xvox.music.player.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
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

/** The plate's rows. Shared by the shader plate (Material) and the tinted plate (iOS). */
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
                            if (row.choices.isNotEmpty()) {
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
