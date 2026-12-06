package com.xvox.music.core.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.prismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.specular.PrismalSpecular

/**
 * The page layer the chrome samples. Prismal refracts real pixels, so every glass surface needs one
 * backdrop owned by the shell instead of each component capturing its own.
 */
val LocalXvoxPrismalBackdrop = staticCompositionLocalOf<PrismalGlassLayer?> { null }

/**
 * The live UI (the Stage scaffold) publishes its backdrop here while it composes, so the chrome —
 * bar, search, profile, mini player — can pick it up even though it is composed in a different
 * subtree than the page that owns the layer.
 */
object XvoxPrismalHolder {
    var layer: PrismalGlassLayer? = null
}

/** The layer the chrome should refract: the nearest provider, else the published one. */
@Composable
internal fun xvoxPrismalLayer(): PrismalGlassLayer? =
    LocalXvoxPrismalBackdrop.current ?: XvoxPrismalHolder.layer

/**
 * Clear glass with a dynamic specular border, the Prismal recipe: the edge highlight follows the
 * light in the sampled backdrop, so the border is never a flat drawn line.
 *
 * [radius] null means a capsule; otherwise a continuous rounded rectangle of that radius.
 */
@Composable
fun Modifier.xvoxClearGlass(radius: Dp? = null, specular: Boolean = true): Modifier {
    val backdrop = xvoxPrismalLayer() ?: return this
    val density = LocalDensity.current
    return this.drawPrismalGlass(
        backdrop = backdrop,
        shape = { if (radius == null) PrismalCapsule() else PrismalRoundedRectangle(radius) },
        effects = prismalGlassEffects(density),
        specular = { if (specular) PrismalSpecular.Default else null }
    )
}
