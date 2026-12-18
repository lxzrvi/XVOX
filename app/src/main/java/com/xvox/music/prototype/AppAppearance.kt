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

internal val AccentPresets = listOf(
    "Frost" to Color(0xFFE6E6E6),
    "Pure" to Color(0xFFFFFFFF),
    "Silver" to Color(0xFFBDBDBD),
    "Blue" to Color(0xFF60A5FA),
    "Violet" to Color(0xFFA78BFA),
    "Pink" to Color(0xFFF472B6),
    "Red" to Color(0xFFF87171),
    "Orange" to Color(0xFFFB923C),
    "Amber" to Color(0xFFFBBF24),
    "Green" to Color(0xFF4ADE80),
    "Teal" to Color(0xFF2DD4BF)
)

internal fun accentOf(key: String): Color {
    if (key.startsWith("#")) {
        key.drop(1).toLongOrNull(16)?.let { return Color(0xFF000000 or it) }
    }
    return AccentPresets.firstOrNull { it.first == key }?.second ?: Color(0xFFE6E6E6)
}
