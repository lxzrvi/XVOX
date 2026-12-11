package com.xvox.music.features.home

import com.xvox.music.player.nowplaying.xvoxCardLive
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.core.design.theme.XvoxContinuousShape
import com.xvox.music.core.design.theme.XvoxRed
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.effects.xvoxPressScale
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.core.ui.overlay.xvoxBoxScroll

/** One row of a held-style menu: leading icon column, BitChord label metrics. */
class XvoxHeldAction(
    val label: String,
    val icon: Int,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Held-item menu for collections (playlist / artist / album) in BitChord's HeldContextMenu
 * language: the item lifts as a cover card, actions hang beneath in one frosted plate with
 * 44.dp rows, a 28.dp icon lane, 17.sp labels and 17.dp hairline separators.
 * Shown through XvoxBoxPresentation.HELD.
 */
@Composable
fun XvoxHeldActionsBox(
    title: String,
    subtitle: String,
    cover: @Composable (Modifier) -> Unit,
    actions: List<XvoxHeldAction>,
    onCoverClick: (() -> Unit)? = null,
    coverCircle: Boolean = false
) {
    val colors = XvoxTheme.colors
    val dark = !colors.isLight
    val plate = (if (dark) Color.Black else Color.White).copy(alpha = com.xvox.music.core.ui.effects.XvoxGlassLevel.plateAlpha)
    // BitChord iOS menu colours.
    val label = if (dark) Color.White.copy(alpha = .92f) else Color(0xFF1A1A1A)
    val separator = if (dark) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .09f)
    val pressedFill = if (dark) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .07f)
    val menuShape = XvoxContinuousShape(30.dp)
    val cardShape = XvoxContinuousShape(18.dp)
    val coverShape = if (coverCircle) RoundedCornerShape(98.dp) else RoundedCornerShape(15.dp)

    Column(
        modifier = Modifier.width(300.dp).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .clip(cardShape)
                .xvoxCardLive()
                .background(plate)
                .xvoxGlassRim(cardShape, hairlineColor = separator)
                .then(if (onCoverClick != null) Modifier.xvoxPressScale(onClick = onCoverClick) else Modifier)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            cover(Modifier.size(196.dp).clip(coverShape))
            Spacer(Modifier.height(8.dp))
            Text(
                title, color = colors.primaryText, fontSize = 15.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.width(196.dp)
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle, color = colors.secondaryText, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.width(196.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
        }

        Spacer(Modifier.height(12.dp))

        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(menuShape)
                .xvoxCardLive()
                .background(plate)
                .xvoxGlassRim(menuShape, hairlineColor = separator)
                .heightIn(max = 330.dp)
                .verticalScroll(scroll)
                .xvoxBoxScroll(scroll)
                .padding(vertical = 8.dp)
        ) {
            actions.forEachIndexed { index, action ->
                val ink = if (action.destructive) XvoxRed else label
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (pressed) pressedFill else Color.Transparent)
                        .clickable(interactionSource = interaction, indication = null, onClick = action.onClick)
                        .heightIn(min = 44.dp)
                        .padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(action.icon), null, tint = ink, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        action.label, color = ink, fontSize = 17.sp, lineHeight = 21.sp,
                        letterSpacing = (-0.3).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (index != actions.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(17.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(separator))
                    }
                }
            }
        }
    }
}
