package com.xvox.music.core.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.prismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalMergedSource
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
    /** Page content recorded by the Stage (lists, headers, ambient glow). */
    var layer: PrismalGlassLayer? = null

    /**
     * The literal app backdrop (wallpaper / gradient / theme fill) recorded at the root. Prismal
     * chrome that must frost what is *behind* the page — the bottom bar, the mini player — merges
     * this with [layer] via [xvoxPrismalChromeSource].
     */
    var wallpaper: PrismalGlassLayer? = null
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
    val backdrop = xvoxClearGlassBackdrop() ?: return this
    val density = LocalDensity.current
    return this.drawPrismalGlass(
        backdrop = backdrop,
        shape = { if (radius == null) PrismalCapsule() else PrismalRoundedRectangle(radius) },
        effects = prismalGlassEffects(density),
        specular = { if (specular) PrismalSpecular.Default else null }
    )
}

/**
 * Wallpaper + page as one Prismal source, for chrome that floats over both (nav bar, mini player,
 * the search capsule). Falls back to whichever layer has published so far.
 */
@Composable
internal fun xvoxClearGlassBackdrop(): PrismalBackdrop {
    val page = xvoxPrismalLayer()
    val wallpaper = XvoxPrismalHolder.wallpaper
    return when {
        page != null && wallpaper != null -> rememberPrismalMergedSource(wallpaper, page)
        page != null -> page
        wallpaper != null -> wallpaper
        else -> XvoxEmptyPrismalBackdrop
    }
}

/** Type-safe no-op source so glass surfaces can always bind on the first frame. */
private object XvoxEmptyPrismalBackdrop : PrismalBackdrop {
    override val isCoordinatesDependent: Boolean = false
    override fun DrawScope.drawPrismalGlass(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?
    ) {}
}

/** Same recipe as the Prismal tab bar: blur, edge lens, specular rim and a light surface tint. */
@Composable
fun Modifier.xvoxLiquidGlass(radius: Dp, surface: androidx.compose.ui.graphics.Color): Modifier {
    val backdrop = xvoxClearGlassBackdrop()
    val density = LocalDensity.current
    return this.drawPrismalGlass(
        backdrop = backdrop,
        shape = { PrismalRoundedRectangle(radius) },
        effects = {
            applyPrismalGlassEffects(
                density = density,
                adaptiveLuminance = false,
                luminance = .5f,
                blurRadiusPx = with(density) { 4.dp.toPx() },
                refractionHeightPx = with(density) { 16.dp.toPx() },
                refractionAmountPx = with(density) { 28.dp.toPx() }
            )
        },
        specular = { PrismalSpecular.Default },
        onDrawSurface = { drawRect(surface) }
    )
}
