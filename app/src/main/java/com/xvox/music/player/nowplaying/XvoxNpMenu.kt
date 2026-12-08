package com.xvox.music.player.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.icons.painterResource
import kotlinx.coroutines.launch

/** One row of the Now Playing three-dot menu. Label on the left, glyph on the right (BitChord). */
class XvoxNpMenuRow(
    val iconRes: Int,
    val label: String,
    val active: Boolean = false,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit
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
 * BitChord-style Now Playing menu: the live player behind is blurred and dimmed, then one frosted
 * plate of rows pops up from its own centre with a light spring. Rows fly in one after another,
 * the label sits on the left and the glyph on the right, and long-pressing Shuffle / Repeat still
 * reaches their own sheets. There is no sheet card, no handle and no footer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun XvoxNpMenu(
    state: XvoxNpMenuState,
    rows: List<XvoxNpMenuRow>,
    accent: Color,
    modifier: Modifier = Modifier,
    scrimColor: Color = Color.Black,
    /** Material You look: a themed sheet of grouped, separately shaped rows. */
    material: Boolean = false
) {
    if (!state.open) return
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(140, easing = FastOutSlowInEasing))
            state.hide()
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = .78f, stiffness = 640f))
    }
    BackHandler(onBack = ::close)

    val lift = progress.value
    val theme = com.xvox.music.core.design.theme.XvoxTheme.colors
    val plateShape = RoundedCornerShape(if (material) 30.dp else 26.dp)
    val plate = if (material) theme.background else Color.Black.copy(alpha = .58f)
    val hairline = Color.White.copy(alpha = .10f)
    val ink = if (material) theme.primaryText else Color.White
    val rowFill = androidx.compose.ui.graphics.lerp(theme.background, theme.primaryText, .08f)

    Box(
        modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { close() } }
            .background(scrimColor.copy(alpha = .28f * lift)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(300.dp)
                .graphicsLayer {
                    val s = .9f + .1f * lift
                    scaleX = s
                    scaleY = s
                    alpha = lift.coerceIn(0f, 1f)
                }
                // The plate is inert: taps between rows must not fall through to the dismiss scrim.
                .pointerInput(Unit) { detectTapGestures { } }
                .shadow(22.dp, plateShape, clip = false)
                .clip(plateShape)
                .background(plate)
                .xvoxGlassRim(plateShape, hairlineColor = hairline)
                .padding(if (material) 8.dp else 0.dp)
                .padding(vertical = if (material) 0.dp else 6.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(if (material) 3.dp else 0.dp)
        ) {
            rows.forEachIndexed { index, row ->
                // Staggered entrance: each row rises a few pixels behind the plate's own pop.
                val rowLift = (lift * 1.6f - index * .09f).coerceIn(0f, 1f)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = rowLift
                            translationY = (1f - rowLift) * 12.dp.toPx()
                        }
                        .heightIn(min = 50.dp)
                        .padding(horizontal = if (material) 0.dp else 8.dp)
                        .clip(
                            if (!material) RoundedCornerShape(15.dp) else {
                                val top = if (index == 0) 24.dp else 6.dp
                                val bottom = if (index == rows.lastIndex) 24.dp else 6.dp
                                RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
                            }
                        )
                        .background(
                            if (!material) Color.Transparent
                            else if (row.active) accent.copy(alpha = .22f) else rowFill
                        )
                        .combinedClickable(
                            onLongClick = row.onLongClick?.let { long -> { close(); long() } },
                            onClick = { close(); row.onClick() }
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.label,
                        color = if (row.active) accent else ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        painterResource(row.iconRes),
                        contentDescription = null,
                        tint = if (row.active) accent else ink.copy(alpha = .92f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (!material && index != rows.lastIndex) HairlineRule(hairline)
            }
        }
    }
}

/** Thin BitChord separator inset from the plate's rounded edges. */
@Composable
private fun HairlineRule(color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(.5.dp)
            .background(color)
    )
}
