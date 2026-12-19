package com.example.lotuspondreader.theme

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

private val DarkColorScheme = darkColorScheme(
    primary = LotusDarkPrimary,
    onPrimary = LotusDarkOnPrimary,
    primaryContainer = LotusDarkPrimaryContainer,
    onPrimaryContainer = LotusDarkOnPrimaryContainer,
    secondary = LotusDarkSecondary,
    onSecondary = LotusDarkOnSecondary,
    secondaryContainer = LotusDarkSecondaryContainer,
    onSecondaryContainer = LotusDarkOnSecondaryContainer,
    tertiary = LotusDarkTertiary,
    onTertiary = LotusDarkOnTertiary,
    tertiaryContainer = LotusDarkTertiaryContainer,
    onTertiaryContainer = LotusDarkOnTertiaryContainer,
    background = LotusDarkBackground,
    onBackground = LotusDarkOnBackground,
    surface = LotusDarkSurface,
    onSurface = LotusDarkOnSurface,
    surfaceVariant = LotusDarkSurfaceVariant,
    onSurfaceVariant = LotusDarkOnSurfaceVariant,
    surfaceContainerLowest = LotusDarkSurfaceContainerLowest,
    surfaceContainerLow = LotusDarkSurfaceContainerLow,
    surfaceContainer = LotusDarkSurfaceContainer,
    surfaceContainerHigh = LotusDarkSurfaceContainerHigh,
    surfaceContainerHighest = LotusDarkSurfaceContainerHighest,
    outline = LotusDarkOutline,
    outlineVariant = LotusDarkOutlineVariant,
    error = LotusDarkError,
    onError = LotusDarkOnError,
    errorContainer = LotusDarkErrorContainer,
    onErrorContainer = LotusDarkOnErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = LotusLightPrimary,
    onPrimary = LotusLightOnPrimary,
    primaryContainer = LotusLightPrimaryContainer,
    onPrimaryContainer = LotusLightOnPrimaryContainer,
    secondary = LotusLightSecondary,
    onSecondary = LotusLightOnSecondary,
    secondaryContainer = LotusLightSecondaryContainer,
    onSecondaryContainer = LotusLightOnSecondaryContainer,
    tertiary = LotusLightTertiary,
    onTertiary = LotusLightOnTertiary,
    tertiaryContainer = LotusLightTertiaryContainer,
    onTertiaryContainer = LotusLightOnTertiaryContainer,
    background = LotusLightBackground,
    onBackground = LotusLightOnBackground,
    surface = LotusLightSurface,
    onSurface = LotusLightOnSurface,
    surfaceVariant = LotusLightSurfaceVariant,
    onSurfaceVariant = LotusLightOnSurfaceVariant,
    surfaceContainerLowest = LotusLightSurfaceContainerLowest,
    surfaceContainerLow = LotusLightSurfaceContainerLow,
    surfaceContainer = LotusLightSurfaceContainer,
    surfaceContainerHigh = LotusLightSurfaceContainerHigh,
    surfaceContainerHighest = LotusLightSurfaceContainerHighest,
    outline = LotusLightOutline,
    outlineVariant = LotusLightOutlineVariant,
    error = LotusLightError,
    onError = LotusLightOnError,
    errorContainer = LotusLightErrorContainer,
    onErrorContainer = LotusLightOnErrorContainer
)

val LotusShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Default to Kaohsiung Lotus Dusk brand palette; users can opt into Dynamic Color in Settings
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = LotusShapes,
        typography = Typography,
        content = content
    )
}
