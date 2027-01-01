package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = MandirMaroon,
    onPrimary = MandirOnPrimary,
    primaryContainer = MandirPrimaryContainer,
    onPrimaryContainer = MandirOnPrimaryContainer,
    secondary = BrassGold,
    onSecondary = BrassOnSecondary,
    secondaryContainer = BrassSecondaryContainer,
    onSecondaryContainer = BrassOnSecondaryContainer,
    tertiary = SacredTeal,
    onTertiary = SacredOnTertiary,
    tertiaryContainer = SacredTertiaryContainer,
    onTertiaryContainer = SacredOnTertiaryContainer,
    background = SandstoneBackground,
    onBackground = SandstoneOnSurface,
    surface = SandstoneSurface,
    onSurface = SandstoneOnSurface,
    surfaceVariant = SandstoneSurfaceVariant,
    onSurfaceVariant = SandstoneOnSurfaceVariant,
    surfaceContainerLow = SandstoneSurface,
    surfaceContainer = SandstoneSurfaceVariant,
    surfaceContainerHigh = SandstoneSurfaceHigh,
    outline = SandstoneOutline,
    outlineVariant = SandstoneOutlineVariant,
    error = MandirError,
    onError = MandirOnPrimary,
    errorContainer = MandirErrorContainer
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkSurfaceVariant,
    error = DarkPrimary,
    onError = DarkOnPrimary,
    errorContainer = DarkPrimaryContainer
)

val MandirShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SGVMandirTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MandirTypography,
        shapes = MandirShapes,
        content = content
    )
}
