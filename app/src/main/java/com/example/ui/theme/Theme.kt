package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class WinPariExtendedColors(
    val nav: Color,
    val navForeground: Color,
    val gold: Color,
    val goldForeground: Color,
    val live: Color,
    val success: Color,
    val mutedText: Color,
    val border: Color,
    val aviatorBg: Color = AviatorBg,
    val aviatorPanel: Color = AviatorPanel,
    val aviatorControl: Color = AviatorControl,
    val aviatorRed: Color = AviatorRed,
    val aviatorGreen: Color = AviatorGreen,
    val aviatorCyan: Color = AviatorCyan,
    val aviatorViolet: Color = AviatorViolet,
    val aviatorMuted: Color = AviatorMuted,
    val kycBg: Color = KycBg,
    val kycPanel: Color = KycPanel,
    val kycBorder: Color = KycBorder,
    val kycLime: Color = KycLime,
    val kycMuted: Color = KycMuted,
    val accountBg: Color = AccountBg,
    val accountPanel: Color = AccountPanel,
    val accountMuted: Color = AccountMuted
)

val LocalWinPariColors = staticCompositionLocalOf {
    WinPariExtendedColors(
        nav = WinPariRed,
        navForeground = Color.White,
        gold = WinPariGold,
        goldForeground = WinPariGoldDark,
        live = WinPariLiveRed,
        success = WinPariGreenBright,
        mutedText = DarkMutedText,
        border = DarkBorder
    )
}

private val DarkColors = darkColorScheme(
    primary = WinPariGreen,
    onPrimary = Color.White,
    primaryContainer = WinPariGreen.copy(alpha = 0.2f),
    onPrimaryContainer = WinPariGreenBright,
    secondary = DarkSecondary,
    onSecondary = DarkOnSurface,
    tertiary = WinPariGold,
    onTertiary = WinPariGoldDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedText,
    outline = DarkBorder,
    outlineVariant = DarkBorder.copy(alpha = 0.6f),
    error = WinPariLiveRed,
    onError = Color.White
)

private val LightColors = lightColorScheme(
    primary = WinPariGreen,
    onPrimary = Color.White,
    primaryContainer = WinPariGreen.copy(alpha = 0.14f),
    onPrimaryContainer = Color(0xFF0F5132),
    secondary = LightSecondary,
    onSecondary = LightOnSurface,
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMutedText,
    outline = LightBorder,
    outlineVariant = LightBorder.copy(alpha = 0.6f),
    error = WinPariRed,
    onError = Color.White
)

private val WinPariShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun WinPariTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extended = WinPariExtendedColors(
        nav = WinPariRed,
        navForeground = Color.White,
        gold = if (darkTheme) WinPariGold else Color(0xFFB45309),
        goldForeground = if (darkTheme) WinPariGoldDark else Color.White,
        live = WinPariLiveRed,
        success = if (darkTheme) WinPariGreenBright else WinPariGreen,
        mutedText = if (darkTheme) DarkMutedText else LightMutedText,
        border = if (darkTheme) DarkBorder else LightBorder
    )

    CompositionLocalProvider(LocalWinPariColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WinPariTypography,
            shapes = WinPariShapes,
            content = content
        )
    }
}
