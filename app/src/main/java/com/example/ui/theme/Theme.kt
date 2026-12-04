package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CycleLightColorScheme = lightColorScheme(
    primary = TerracottaRose,
    onPrimary = OnTerracottaRose,
    primaryContainer = BlushPetal,
    onPrimaryContainer = OnBlushPetal,
    secondary = WarmSage,
    onSecondary = OnWarmSage,
    secondaryContainer = MistySage,
    onSecondaryContainer = OnMistySage,
    tertiary = OchreAmber,
    onTertiary = OnOchreAmber,
    tertiaryContainer = WarmHoneyContainer,
    onTertiaryContainer = OnWarmHoneyContainer,
    background = AlabasterLinen,
    onBackground = EspressoInk,
    surface = AlabasterLinen,
    onSurface = EspressoInk,
    surfaceVariant = WarmCreamSurface,
    onSurfaceVariant = WarmSlate,
    surfaceContainerLowest = ElevatedCreamSurface,
    surfaceContainerLow = AlabasterLinen,
    surfaceContainer = WarmCreamSurface,
    outline = SoftRoseOutline
)

private val CycleDarkColorScheme = darkColorScheme(
    primary = TerracottaRoseDark,
    onPrimary = OnTerracottaRoseDark,
    primaryContainer = BlushPetalDark,
    onPrimaryContainer = OnBlushPetalDark,
    secondary = WarmSageDark,
    onSecondary = OnWarmSageDark,
    secondaryContainer = MistySageDark,
    onSecondaryContainer = OnMistySageDark,
    tertiary = OchreAmberDark,
    onTertiary = OnOchreAmberDark,
    tertiaryContainer = WarmHoneyContainerDark,
    onTertiaryContainer = OnWarmHoneyContainerDark,
    background = DeepPlumCharcoal,
    onBackground = WarmIvoryInk,
    surface = DeepPlumCharcoal,
    onSurface = WarmIvoryInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = MutedRoseInk,
    surfaceContainerLowest = DeepPlumCharcoal,
    surfaceContainerLow = DarkSurfaceVariant,
    surfaceContainer = DarkSurfaceVariant,
    outline = DarkRoseOutline
)

val CycleSyncShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CycleSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CycleDarkColorScheme else CycleLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CycleSyncTypography,
        shapes = CycleSyncShapes,
        content = content
    )
}
