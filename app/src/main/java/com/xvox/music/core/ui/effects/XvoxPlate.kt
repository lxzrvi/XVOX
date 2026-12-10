package com.xvox.music.core.ui.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xvox.music.core.design.theme.XvoxContinuousShape
import com.xvox.music.core.design.theme.XvoxTheme

/**
 * The long-press plate's colour system.
 *
 * Taken from the held song menu ([com.xvox.music.features.home.SongOptionsBox]) unchanged: the
 * plate is the theme's black or white at [XvoxGlassLevel.plateAlpha], edged by a theme hairline,
 * with the page's own ink, hairline separators and a soft pressed fill. Nothing here paints a
 * colour of its own, so the plate follows light/dark exactly like the menu it came from.
 *
 * [body] exists only because a card floating over the blurred Now Playing needs more body than a
 * menu that hangs off a lifted cover; the ingredients and the rim stay identical.
 */
class XvoxPlateColors(val dark: Boolean, body: Float = XvoxGlassLevel.plateAlpha) {
    val plate: Color = (if (dark) Color.Black else Color.White).copy(alpha = body)
    val hairline: Color = if (dark) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .08f)
    val ink: Color = if (dark) Color.White.copy(alpha = .92f) else Color(0xFF1A1A1A)
    val secondary: Color = if (dark) Color.White.copy(alpha = .62f) else Color.Black.copy(alpha = .58f)
    val separator: Color = if (dark) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .09f)
    val pressed: Color = if (dark) Color.White.copy(alpha = .10f) else Color.Black.copy(alpha = .07f)
    /** Soft fill for icon badges, one step under [pressed]. */
    val badge: Color = if (dark) Color.White.copy(alpha = .11f) else Color.Black.copy(alpha = .06f)
}

/** The plate for the current theme. [body] overrides the plate's opacity for cards. */
@Composable
fun rememberXvoxPlate(body: Float = XvoxGlassLevel.plateAlpha): XvoxPlateColors {
    val light = XvoxTheme.colors.isLight
    return remember(light, body) { XvoxPlateColors(dark = !light, body = body) }
}

/** The menu's continuous-corner shape. */
val xvoxPlateShape: androidx.compose.ui.graphics.Shape get() = XvoxContinuousShape(30.dp)
