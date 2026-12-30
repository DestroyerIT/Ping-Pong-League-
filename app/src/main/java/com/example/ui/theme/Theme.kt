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

@Immutable
data class PingPongExtendedColors(
    val player1Accent: Color,
    val player2Accent: Color,
    val winPositive: Color,
    val lossNegative: Color,
    val goldLeader: Color,
    val silverMedal: Color,
    val bronzeMedal: Color,
    val cardElevated: Color
)

private val DarkExtended = PingPongExtendedColors(
    player1Accent = CoralPrimary,
    player2Accent = MintSecondary,
    winPositive = MintSecondary,
    lossNegative = ArenaError,
    goldLeader = GoldTertiary,
    silverMedal = SilverMedal,
    bronzeMedal = BronzeMedal,
    cardElevated = EmeraldCardElevated
)

private val LightExtended = PingPongExtendedColors(
    player1Accent = LightCoralPrimary,
    player2Accent = LightMintSecondary,
    winPositive = LightMintSecondary,
    lossNegative = Color(0xFFC62828),
    goldLeader = LightGoldTertiary,
    silverMedal = Color(0xFF78858C),
    bronzeMedal = Color(0xFFAD622A),
    cardElevated = Color(0xFFEAF2EE)
)

val LocalPingPongColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralContainer,
    onPrimaryContainer = OnCoralContainer,
    secondary = MintSecondary,
    onSecondary = Color(0xFF002116),
    secondaryContainer = MintContainer,
    onSecondaryContainer = OnMintContainer,
    tertiary = GoldTertiary,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    background = EmeraldDeep,
    onBackground = ArenaTextPrimary,
    surface = EmeraldSurface,
    onSurface = ArenaTextPrimary,
    surfaceVariant = EmeraldCard,
    onSurfaceVariant = ArenaTextSecondary,
    surfaceContainerLowest = EmeraldDeep,
    surfaceContainerLow = EmeraldSurface,
    surfaceContainer = EmeraldCard,
    surfaceContainerHigh = EmeraldCardElevated,
    outline = EmeraldOutline,
    outlineVariant = Color(0xFF1F3B31),
    error = ArenaError,
    onError = Color(0xFF2E0505),
    errorContainer = ArenaErrorContainer,
    onErrorContainer = Color(0xFFFFDADA)
)

private val LightColorScheme = lightColorScheme(
    primary = LightCoralPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCoralContainer,
    onPrimaryContainer = Color(0xFF3E0F00),
    secondary = LightMintSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightMintContainer,
    onSecondaryContainer = Color(0xFF002116),
    tertiary = LightGoldTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightGoldContainer,
    onTertiaryContainer = Color(0xFF2A1B00),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7FAF8),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFD9E5DF),
    outline = LightOutline,
    outlineVariant = Color(0xFFD5E1DC),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PingPongLigaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalPingPongColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
