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

internal fun appBgOf(surface: String): Color = when (surface) {
    "Pitch Dark" -> Color(0xFF070707)
    "Studio Grey" -> Color(0xFF121212)
    else -> Color(0xFF000000)
}

internal fun accentOf(key: String): Color = when (key) {
    "Pure" -> Color(0xFFFFFFFF)
    "Silver" -> Color(0xFFBDBDBD)
    else -> Color(0xFFE6E6E6)
}
