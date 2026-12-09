package com.lxzrvi.xvox.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.ui.icons.painterResource

/**
 * The colour Now Playing is currently painting its canvas with (the song's own colour). The mini
 * player reads it, so both surfaces are always literally the same colour.
 */
object XvoxPlayerTint {
    var color by mutableStateOf(Color.Unspecified)
}

private val SheetRadius = 26.dp
private val SheetMiniHeight = 76.dp
private val NavHeight = 76.dp

/**
 * Material bottom chrome, built to the prototype: a song-coloured sheet bar (76 dp, 26 dp top
 * corners, circle cover, three round controls) sitting on a translucent 76 dp bar whose active
 * tab icon grows and fills in the same song colour.
 */
@Composable
internal fun MaterialProtoChrome(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    mini: XvoxMini?,
    sheetColor: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = XvoxTheme.colors
    val sheet = if (sheetColor == Color.Unspecified) deepAccent(accent, palette.isLight) else sheetColor
    val ink = if (sheet.luminance() < .5f) Color(0xFFFDE8D7) else Color(0xFF2B180C)
    val playChip = lerp(sheet, Color.White, if (sheet.luminance() < .5f) .74f else .58f)
    val playInk = lerp(sheet, Color.Black, if (sheet.luminance() < .5f) .42f else .22f)
    val activeTint = if (sheet.luminance() > .45f) lerp(sheet, Color.Black, .5f) else sheet
    val navBg = if (palette.isLight) Color.White.copy(alpha = .78f) else palette.surface.copy(alpha = .88f)
    val hairline = palette.primaryText.copy(alpha = .08f)
    val idleTint = palette.primaryText.copy(alpha = .62f)

    Column(modifier.fillMaxWidth()) {
        if (mini != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(SheetMiniHeight)
                    .background(sheet, RoundedCornerShape(topStart = SheetRadius, topEnd = SheetRadius))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = mini.onClick
                    )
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
