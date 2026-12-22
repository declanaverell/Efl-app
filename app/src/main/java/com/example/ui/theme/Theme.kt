package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerGold = androidx.compose.ui.graphics.Color(0xFF3A2906)
private val ColorContainerHighest = androidx.compose.ui.graphics.Color(0xFF22304A)
private val ColorOutlineSoft = androidx.compose.ui.graphics.Color(0xFF1D283D)

private val ChampDarkColorScheme = darkColorScheme(
    primary = FloodlightGold,
    onPrimary = StadiumVoid,
    primaryContainer = ColorContainerGold,
    onPrimaryContainer = RarityIconAccent,
    secondary = PitchEmerald,
    onSecondary = StadiumVoid,
    secondaryContainer = PitchEmeraldDeep,
    onSecondaryContainer = ChalkWhite,
    tertiary = PitchCyan,
    onTertiary = StadiumVoid,
    background = StadiumVoid,
    onBackground = ChalkWhite,
    surface = StadiumNight,
    onSurface = ChalkWhite,
    surfaceVariant = StadiumSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = StadiumVoid,
    surfaceContainerLow = StadiumNight,
    surfaceContainer = StadiumSurface,
    surfaceContainerHigh = StadiumSurfaceHigh,
    surfaceContainerHighest = ColorContainerHighest,
    outline = StadiumStroke,
    outlineVariant = ColorOutlineSoft,
    error = MatchCoral,
    onError = StadiumVoid
)

private val ChampShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ChampXITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChampDarkColorScheme,
        typography = Typography,
        shapes = ChampShapes,
        content = content
    )
}
