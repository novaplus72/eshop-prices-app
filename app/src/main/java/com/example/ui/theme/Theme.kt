package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.ThemeMode

private val EShopRadarDarkColorScheme = darkColorScheme(
    primary = NeonCoral,
    onPrimary = Color.White,
    primaryContainer = NeonCoralContainerDark,
    onPrimaryContainer = Color(0xFFFFD8E1),
    secondary = ElectricMint,
    onSecondary = Color(0xFF00241D),
    secondaryContainer = ElectricMintContainerDark,
    onSecondaryContainer = Color(0xFFA9F9E6),
    tertiary = RadarGold,
    onTertiary = Color(0xFF281900),
    tertiaryContainer = RadarGoldContainerDark,
    onTertiaryContainer = Color(0xFFFFE2B3),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = StatusErrorDark,
    onError = Color(0xFF3A070D),
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD9)
)

private val EShopRadarLightColorScheme = lightColorScheme(
    primary = NeonCoralLightMode,
    onPrimary = Color.White,
    primaryContainer = NeonCoralContainerLight,
    onPrimaryContainer = Color(0xFF420013),
    secondary = ElectricMintLightMode,
    onSecondary = Color.White,
    secondaryContainer = ElectricMintContainerLight,
    onSecondaryContainer = Color(0xFF002B25),
    tertiary = RadarGoldLightMode,
    onTertiary = Color.White,
    tertiaryContainer = RadarGoldContainerLight,
    onTertiaryContainer = Color(0xFF331D00),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusErrorLight,
    onError = Color.White,
    errorContainer = StatusErrorContainerLight,
    onErrorContainer = Color(0xFF410002)
)

val EShopRadarShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Draws a vibrant 3-point neo-console radial ambient backdrop behind native screens.
 */
@Composable
fun Modifier.radarAtmosphereBackground(): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
    val violetGlow = ElectricViolet.copy(alpha = 0.11f)
    return this.drawBehind {
        drawRect(color = bg)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryGlow, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.05f),
                radius = size.width * 0.92f
            ),
            radius = size.width * 0.92f,
            center = Offset(size.width * 0.92f, size.height * 0.05f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryGlow, Color.Transparent),
                center = Offset(size.width * 0.06f, size.height * 0.30f),
                radius = size.width * 0.82f
            ),
            radius = size.width * 0.82f,
            center = Offset(size.width * 0.06f, size.height * 0.30f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(violetGlow, Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.72f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.85f, size.height * 0.72f)
        )
    }
}

@Composable
fun EShopRadarTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) EShopRadarDarkColorScheme else EShopRadarLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EShopRadarTypography,
        shapes = EShopRadarShapes,
        content = content
    )
}
