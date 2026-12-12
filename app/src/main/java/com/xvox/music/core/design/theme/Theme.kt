package com.xvox.music.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

enum class XvoxThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

private val LocalXvoxPalette =
    staticCompositionLocalOf {
        XvoxDarkPalette
    }

object XvoxTheme {
    val colors: XvoxPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalXvoxPalette.current
}

/**
 * Keeps the caller shape stable while preserving the user's selected transparent card treatment
 * inside Now Playing. The player backdrop remains a separate adaptive-cover layer.
 */
@Composable
fun ProvideXvoxNowPlayingChrome(content: @Composable () -> Unit) {
    content()
}

@Composable
fun XvoxTheme(
    mode: XvoxThemeMode = XvoxThemeMode.SYSTEM,
    accent: String = "Red",
    background: String = "Default",
    cardTransparency: Float = 0f,
    cardBorder: String = "",
    cardBorderAlpha: Float = 1f,
    /** Persisted app text family. Branded logo/personalization marks remain intentionally fixed. */
    uiFontFamily: FontFamily = XvoxUiFont,
    content: @Composable () -> Unit
) {
    val ordinaryDark = when (mode) {
        XvoxThemeMode.LIGHT -> false
        XvoxThemeMode.DARK, XvoxThemeMode.AMOLED -> true
        XvoxThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val dark = ordinaryDark

    val ordinaryBasePalette = when (mode) {
        XvoxThemeMode.LIGHT -> XvoxWhitePalette
        XvoxThemeMode.DARK -> XvoxDarkPalette
        XvoxThemeMode.AMOLED -> XvoxAmoledPalette

        XvoxThemeMode.SYSTEM -> {
            if (ordinaryDark) {
                XvoxDarkPalette
            } else {
                XvoxWhitePalette
            }
        }
    }
    val basePalette = ordinaryBasePalette

    val palette = basePalette
        .withAccent(accent, light = !dark)
        .withBackdrop(background, light = !dark, transparency = cardTransparency)
        .let { p ->
            val chosen = com.xvox.music.core.ui.chrome.parseHexColor(cardBorder) ?: p.cardBorder
            // Default cards retain a visible themed edge in every palette, including old saved
            // chrome records whose border slider was previously allowed to reach zero.
            val alpha = cardBorderAlpha.coerceIn(.42f, 1f)
            p.copy(cardBorder = chosen.copy(alpha = chosen.alpha * alpha))
        }

    val isLight = palette.isLight

    val materialColors = if (isLight) {
        lightColorScheme(
                primary = palette.primaryAccent,
                onPrimary = palette.background,
                background = palette.background,
                onBackground = palette.primaryText,
                surface = palette.surface,
                onSurface = palette.primaryText,
                outline = palette.cardBorder
            )
        } else {
            darkColorScheme(
                primary = palette.primaryAccent,
                onPrimary = palette.background,
                background = palette.background,
                onBackground = palette.primaryText,
                surface = palette.surface,
                onSurface = palette.primaryText,
                outline = palette.cardBorder
            )
        }

    CompositionLocalProvider(
        LocalXvoxPalette provides palette,
        LocalXvoxUiFont provides uiFontFamily
    ) {
        // The Material design language is Material 3 Expressive: the expressive motion scheme drives
        // every component's springs, and the expressive component set (button groups, split buttons,
        // wavy progress, loading indicators) reads this theme.
        val expressive = LocalXvoxDesign.current.language == XvoxDesignLanguage.MATERIAL
        if (expressive) {
            androidx.compose.material3.MaterialExpressiveTheme(
                colorScheme = materialColors,
                motionScheme = androidx.compose.material3.MotionScheme.expressive(),
                typography = xvoxTypographyFor(uiFontFamily),
                shapes = XvoxShapes
            ) {
                ProvideTextStyle(
                    value = TextStyle(fontFamily = uiFontFamily),
                    content = content
                )
            }
        } else {
            MaterialTheme(
                colorScheme = materialColors,
                typography = xvoxTypographyFor(uiFontFamily),
                shapes = XvoxShapes
            ) {
                ProvideTextStyle(
                    value = TextStyle(fontFamily = uiFontFamily),
                    content = content
                )
            }
        }
    }
}
