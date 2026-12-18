package com.xvox.music.prototype

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.setup.R

internal val XvoxSans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold)
)

internal val XvoxMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

internal val XvoxSerif = FontFamily(Font(R.font.inter_semibold, FontWeight.SemiBold))

internal val LocalAppBg = compositionLocalOf { Color(0xFF000000) }
internal val LocalAccent = compositionLocalOf { Color(0xFFE6E6E6) }
internal val LocalAppLight = compositionLocalOf { false }
internal val LocalBodyFont = compositionLocalOf { XvoxSans }
internal val LocalCorners = compositionLocalOf { 24.dp }
internal val LocalRowPad = compositionLocalOf { 16.dp }
internal val LocalWide = compositionLocalOf { false }
internal val LocalTitleSize = compositionLocalOf { 22.sp }

internal fun bodyFontOf(key: String): FontFamily = when (key) {
    "mono" -> XvoxMono
    "serif" -> XvoxSerif
    else -> XvoxSans
}

internal fun cornersOf(key: String) = when (key) {
    "Soft" -> 14.dp
    "Sharp" -> 6.dp
    else -> 24.dp
}

internal fun rowPadOf(key: String) = when (key) {
    "Compact" -> 12.dp
    "Dense" -> 22.dp
    else -> 16.dp
}

internal fun appBgOf(surface: String): Color = Color(0xFF000000)

internal val SurfacesDark = listOf("OLED Black", "Pitch Dark", "Studio Grey")
internal val SurfacesLight = listOf("Pure White", "Soft White", "Paper Grey")

internal fun surfaceOptions(light: Boolean) = if (light) SurfacesLight else SurfacesDark

private fun surfaceIndex(name: String): Int =
    SurfacesDark.indexOf(name).takeIf { it >= 0 } ?: SurfacesLight.indexOf(name).coerceAtLeast(0)

internal fun surfaceFor(name: String, light: Boolean): String = surfaceOptions(light)[surfaceIndex(name)]

internal fun surfaceLevel(name: String, light: Boolean): Float =
    (if (light) listOf(0f, 9f, 20f) else listOf(0f, 10f, 22f))[surfaceIndex(name)]

internal fun surfaceColor(name: String, light: Boolean): Color {
    val level = surfaceLevel(name, light) / 255f
    val v = if (light) 1f - level else level
    return Color(v, v, v)
}

internal val AccentPresets = listOf(
    "Frost" to Color(0xFFE6E6E6),
    "Blue" to Color(0xFF60A5FA),
    "Violet" to Color(0xFFA78BFA),
    "Pink" to Color(0xFFF472B6),
    "Orange" to Color(0xFFFB923C),
    "Green" to Color(0xFF4ADE80),
    "Teal" to Color(0xFF2DD4BF)
)

private val LegacyAccents = mapOf(
    "Pure" to Color(0xFFFFFFFF),
    "Silver" to Color(0xFFBDBDBD),
    "Red" to Color(0xFFF87171),
    "Amber" to Color(0xFFFBBF24)
)

internal fun accentOf(key: String): Color {
    if (key.startsWith("#")) {
        key.drop(1).toLongOrNull(16)?.let { return Color(0xFF000000 or it) }
    }
    return AccentPresets.firstOrNull { it.first == key }?.second
        ?: LegacyAccents[key]
        ?: Color(0xFFE6E6E6)
}
