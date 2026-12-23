package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import com.example.data.ThemeMode

@Immutable
data class ChoreDuelColors(
    val partnerA: Color,
    val partnerAContainer: Color,
    val onPartnerAContainer: Color,
    val partnerB: Color,
    val partnerBContainer: Color,
    val onPartnerBContainer: Color,
    val victoryGold: Color,
    val victoryGoldContainer: Color,
    val onVictoryGoldContainer: Color,
    val isDark: Boolean
)

val LocalChoreDuelColors = staticCompositionLocalOf {
    ChoreDuelColors(
        partnerA = PartnerACoral,
        partnerAContainer = PartnerACoralContainerLight,
        onPartnerAContainer = PartnerACoral,
        partnerB = PartnerBTeal,
        partnerBContainer = PartnerBTealContainerLight,
        onPartnerBContainer = PartnerBTeal,
        victoryGold = VictoryGold,
        victoryGoldContainer = VictoryGoldContainerLight,
        onVictoryGoldContainer = Color(0xFF7A5000),
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = PartnerACoral,
    onPrimary = Color.White,
    primaryContainer = PartnerACoralContainerLight,
    onPrimaryContainer = Color(0xFF6B1E0D),
    secondary = PartnerBTeal,
    onSecondary = Color.White,
    secondaryContainer = PartnerBTealContainerLight,
    onSecondaryContainer = Color(0xFF0A4742),
    tertiary = VictoryGold,
    onTertiary = Color(0xFF2E1E00),
    tertiaryContainer = VictoryGoldContainerLight,
    onTertiaryContainer = Color(0xFF694300),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDFBF7),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFE0D7CA),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = PartnerACoralDark,
    onPrimary = Color(0xFF3E1006),
    primaryContainer = PartnerACoralContainerDark,
    onPrimaryContainer = Color(0xFFFFD9D0),
    secondary = PartnerBTealDark,
    onSecondary = Color(0xFF003733),
    secondaryContainer = PartnerBTealContainerDark,
    onSecondaryContainer = Color(0xFFB3F0EA),
    tertiary = VictoryGoldDark,
    onTertiary = Color(0xFF3D2700),
    tertiaryContainer = VictoryGoldContainerDark,
    onTertiaryContainer = Color(0xFFFFE5AD),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0D0D11),
    surfaceContainerLow = Color(0xFF17171D),
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF383846),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ChoreDuelTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val duelColors = if (darkTheme) {
        ChoreDuelColors(
            partnerA = PartnerACoralDark,
            partnerAContainer = PartnerACoralContainerDark,
            onPartnerAContainer = Color(0xFFFFC8BA),
            partnerB = PartnerBTealDark,
            partnerBContainer = PartnerBTealContainerDark,
            onPartnerBContainer = Color(0xFF9EEAE4),
            victoryGold = VictoryGoldDark,
            victoryGoldContainer = VictoryGoldContainerDark,
            onVictoryGoldContainer = Color(0xFFFFDF99),
            isDark = true
        )
    } else {
        ChoreDuelColors(
            partnerA = PartnerACoral,
            partnerAContainer = PartnerACoralContainerLight,
            onPartnerAContainer = Color(0xFF8C2812),
            partnerB = PartnerBTeal,
            partnerBContainer = PartnerBTealContainerLight,
            onPartnerBContainer = Color(0xFF0D5B55),
            victoryGold = VictoryGold,
            victoryGoldContainer = VictoryGoldContainerLight,
            onVictoryGoldContainer = Color(0xFF7A4E00),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalChoreDuelColors provides duelColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
