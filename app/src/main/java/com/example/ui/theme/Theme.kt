package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = PineTeal,
    onPrimary = Color.White,
    primaryContainer = PineTealContainer,
    onPrimaryContainer = OnPineTealContainer,
    secondary = AmberOchre,
    onSecondary = Color.White,
    secondaryContainer = AmberOchreContainer,
    onSecondaryContainer = OnAmberOchreContainer,
    tertiary = Terracotta,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = AlabasterBg,
    onBackground = InkText,
    surface = LinenSurface,
    onSurface = InkText,
    surfaceVariant = WarmSurfaceLow,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = LinenSurface,
    surfaceContainerLow = WarmSurfaceLow,
    surfaceContainer = WarmSurfaceLow,
    surfaceContainerHigh = WarmSurfaceHigh,
    surfaceContainerHighest = WarmSurfaceHighest,
    outline = HairlineStrong,
    outlineVariant = HairlineBorder,
    error = ErrorRed,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPineTeal,
    onPrimary = DarkOnPineTeal,
    primaryContainer = DarkPineTealContainer,
    onPrimaryContainer = DarkOnPineTealContainer,
    secondary = DarkAmber,
    onSecondary = DarkOnAmber,
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = DarkOnAmberContainer,
    tertiary = DarkTerracotta,
    onTertiary = DarkOnTerracotta,
    tertiaryContainer = DarkTerracottaContainer,
    onTertiaryContainer = DarkOnTerracottaContainer,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkHairlineStrong,
    outlineVariant = DarkHairline,
    error = DarkErrorRed,
    onError = Color(0xFF690005),
)

val KlasorumShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KlasorumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KlasorumTypography,
        shapes = KlasorumShapes,
        content = content
    )
}
