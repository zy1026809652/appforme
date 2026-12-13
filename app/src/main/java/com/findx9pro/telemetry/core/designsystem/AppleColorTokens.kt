package com.findx9pro.telemetry.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppleColors(
    val isDark: Boolean,
    val groupedBackground: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val secondaryFill: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val separator: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val systemBlue: Color,
    val systemGreen: Color,
    val systemOrange: Color,
    val systemRed: Color,
    val systemIndigo: Color,
    val systemPurple: Color,
    val systemTeal: Color
)

val LightAppleColors = AppleColors(
    isDark = false,
    groupedBackground = Color(0xFFF2F2F7),
    cardSurface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFFFFFFF),
    secondaryFill = Color(0xFFE5E5EA),
    labelPrimary = Color(0xFF000000),
    labelSecondary = Color(0x993C3C43),
    separator = Color(0x2E3C3C43),
    glassSurface = Color(0xCCF2F2F7),
    glassBorder = Color(0x14000000),
    systemBlue = Color(0xFF007AFF),
    systemGreen = Color(0xFF34C759),
    systemOrange = Color(0xFFFF9500),
    systemRed = Color(0xFFFF3B30),
    systemIndigo = Color(0xFF5856D6),
    systemPurple = Color(0xFFAF52DE),
    systemTeal = Color(0xFF30B0C7)
)

val DarkAppleColors = AppleColors(
    isDark = true,
    groupedBackground = Color(0xFF000000), // Pure OLED Black
    cardSurface = Color(0xFF1C1C1E),
    elevatedSurface = Color(0xFF2C2C2E),
    secondaryFill = Color(0xFF3A3A3C),
    labelPrimary = Color(0xFFFFFFFF),
    labelSecondary = Color(0x99EBEBF5),
    separator = Color(0x5C545458),
    glassSurface = Color(0xCC1C1C1E),
    glassBorder = Color(0x1FFFFFFF),
    systemBlue = Color(0xFF0A84FF),
    systemGreen = Color(0xFF30D158),
    systemOrange = Color(0xFFFF9F0A),
    systemRed = Color(0xFFFF453A),
    systemIndigo = Color(0xFF5E5CE6),
    systemPurple = Color(0xFFBF5AF2),
    systemTeal = Color(0xFF40C8E0)
)

val LocalAppleColors = staticCompositionLocalOf { LightAppleColors }

object AppleTheme {
    val colors: AppleColors
        @Composable get() = LocalAppleColors.current
}

@Composable
fun FindX9ProAppleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val appleColors = if (darkTheme) DarkAppleColors else LightAppleColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = appleColors.systemBlue,
            secondary = appleColors.systemTeal,
            tertiary = appleColors.systemGreen,
            background = appleColors.groupedBackground,
            surface = appleColors.cardSurface,
            surfaceVariant = appleColors.elevatedSurface,
            onBackground = appleColors.labelPrimary,
            onSurface = appleColors.labelPrimary,
            onSurfaceVariant = appleColors.labelSecondary
        )
    } else {
        lightColorScheme(
            primary = appleColors.systemBlue,
            secondary = appleColors.systemTeal,
            tertiary = appleColors.systemGreen,
            background = appleColors.groupedBackground,
            surface = appleColors.cardSurface,
            surfaceVariant = appleColors.elevatedSurface,
            onBackground = appleColors.labelPrimary,
            onSurface = appleColors.labelPrimary,
            onSurfaceVariant = appleColors.labelSecondary
        )
    }

    CompositionLocalProvider(LocalAppleColors provides appleColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
