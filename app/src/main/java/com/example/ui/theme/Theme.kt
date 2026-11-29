package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.AppColorPalette
import com.example.domain.ThemeMode

/**
 * Extra brand accent tokens synchronized with the selected [AppColorPalette]
 * so gradients, glow effects, and quaternary badges adapt cleanly without hardcoded colors.
 */
@Immutable
data class EShopAccentTokens(
    val primaryGradientEnd: Color,
    val quaternaryAccent: Color,
    val ambientGlowAlpha: Float
)

val LocalEShopAccentTokens = staticCompositionLocalOf {
    EShopAccentTokens(
        primaryGradientEnd = EmberGradientEndDark,
        quaternaryAccent = EmberQuaternaryDark,
        ambientGlowAlpha = 0.16f
    )
}

object EShopRadarThemeTokens {
    val accents: EShopAccentTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalEShopAccentTokens.current
}

private fun darkSchemeFor(palette: AppColorPalette): Pair<ColorScheme, EShopAccentTokens> =
    when (palette) {
        AppColorPalette.CONSOLE_EMBER -> darkColorScheme(
            primary = EmberPrimaryDark,
            onPrimary = Color.White,
            primaryContainer = EmberPrimaryContainerDark,
            onPrimaryContainer = EmberOnPrimaryContainerDark,
            secondary = EmberSecondaryDark,
            onSecondary = Color(0xFF002420),
            secondaryContainer = EmberSecondaryContainerDark,
            onSecondaryContainer = EmberOnSecondaryContainerDark,
            tertiary = EmberTertiaryDark,
            onTertiary = Color(0xFF2B1900),
            tertiaryContainer = EmberTertiaryContainerDark,
            onTertiaryContainer = EmberOnTertiaryContainerDark,
            background = EmberDarkBg,
            onBackground = EmberDarkOnBg,
            surface = EmberDarkSurface,
            onSurface = EmberDarkOnSurface,
            surfaceVariant = EmberDarkSurfaceVariant,
            onSurfaceVariant = EmberDarkOnSurfaceVariant,
            surfaceContainerLowest = EmberDarkContainerLowest,
            surfaceContainerLow = EmberDarkContainerLow,
            surfaceContainer = EmberDarkContainer,
            surfaceContainerHigh = EmberDarkContainerHigh,
            surfaceContainerHighest = EmberDarkContainerHighest,
            outline = EmberDarkOutline,
            outlineVariant = EmberDarkOutlineVariant,
            error = StatusErrorDark,
            onError = Color(0xFF3A070D),
            errorContainer = StatusErrorContainerDark,
            onErrorContainer = Color(0xFFFFDAD9)
        ) to EShopAccentTokens(
            primaryGradientEnd = EmberGradientEndDark,
            quaternaryAccent = EmberQuaternaryDark,
            ambientGlowAlpha = 0.15f
        )

        AppColorPalette.CYBER_EMERALD -> darkColorScheme(
            primary = EmeraldPrimaryDark,
            onPrimary = Color(0xFF002418),
            primaryContainer = EmeraldPrimaryContainerDark,
            onPrimaryContainer = EmeraldOnPrimaryContainerDark,
            secondary = EmeraldSecondaryDark,
            onSecondary = Color(0xFF002233),
            secondaryContainer = EmeraldSecondaryContainerDark,
            onSecondaryContainer = EmeraldOnSecondaryContainerDark,
            tertiary = EmeraldTertiaryDark,
            onTertiary = Color(0xFF2B1C00),
            tertiaryContainer = EmeraldTertiaryContainerDark,
            onTertiaryContainer = EmeraldOnTertiaryContainerDark,
            background = EmeraldDarkBg,
            onBackground = EmberDarkOnBg,
            surface = EmeraldDarkSurface,
            onSurface = EmberDarkOnSurface,
            surfaceVariant = EmeraldDarkSurfaceVariant,
            onSurfaceVariant = Color(0xFF9EBDB8),
            surfaceContainerLowest = EmeraldDarkContainerLowest,
            surfaceContainerLow = EmeraldDarkContainerLow,
            surfaceContainer = EmeraldDarkContainer,
            surfaceContainerHigh = EmeraldDarkContainerHigh,
            surfaceContainerHighest = EmeraldDarkContainerHighest,
            outline = EmeraldDarkOutline,
            outlineVariant = EmeraldDarkOutlineVariant,
            error = StatusErrorDark,
            onError = Color(0xFF3A070D),
            errorContainer = StatusErrorContainerDark,
            onErrorContainer = Color(0xFFFFDAD9)
        ) to EShopAccentTokens(
            primaryGradientEnd = EmeraldGradientEndDark,
            quaternaryAccent = EmeraldQuaternaryDark,
            ambientGlowAlpha = 0.14f
        )

        AppColorPalette.MIDNIGHT_SAPPHIRE -> darkColorScheme(
            primary = SapphirePrimaryDark,
            onPrimary = Color.White,
            primaryContainer = SapphirePrimaryContainerDark,
            onPrimaryContainer = SapphireOnPrimaryContainerDark,
            secondary = SapphireSecondaryDark,
            onSecondary = Color(0xFF00232B),
            secondaryContainer = SapphireSecondaryContainerDark,
            onSecondaryContainer = SapphireOnSecondaryContainerDark,
            tertiary = SapphireTertiaryDark,
            onTertiary = Color(0xFF360614),
            tertiaryContainer = SapphireTertiaryContainerDark,
            onTertiaryContainer = SapphireOnTertiaryContainerDark,
            background = SapphireDarkBg,
            onBackground = EmberDarkOnBg,
            surface = SapphireDarkSurface,
            onSurface = EmberDarkOnSurface,
            surfaceVariant = SapphireDarkSurfaceVariant,
            onSurfaceVariant = Color(0xFFA5B0D1),
            surfaceContainerLowest = SapphireDarkContainerLowest,
            surfaceContainerLow = SapphireDarkContainerLow,
            surfaceContainer = SapphireDarkContainer,
            surfaceContainerHigh = SapphireDarkContainerHigh,
            surfaceContainerHighest = SapphireDarkContainerHighest,
            outline = SapphireDarkOutline,
            outlineVariant = SapphireDarkOutlineVariant,
            error = StatusErrorDark,
            onError = Color(0xFF3A070D),
            errorContainer = StatusErrorContainerDark,
            onErrorContainer = Color(0xFFFFDAD9)
        ) to EShopAccentTokens(
            primaryGradientEnd = SapphireGradientEndDark,
            quaternaryAccent = SapphireQuaternaryDark,
            ambientGlowAlpha = 0.16f
        )

        AppColorPalette.SOLAR_GOLD -> darkColorScheme(
            primary = GoldPrimaryDark,
            onPrimary = Color(0xFF2B1600),
            primaryContainer = GoldPrimaryContainerDark,
            onPrimaryContainer = GoldOnPrimaryContainerDark,
            secondary = GoldSecondaryDark,
            onSecondary = Color(0xFF00241F),
            secondaryContainer = GoldSecondaryContainerDark,
            onSecondaryContainer = GoldOnSecondaryContainerDark,
            tertiary = GoldTertiaryDark,
            onTertiary = Color(0xFF380614),
            tertiaryContainer = GoldTertiaryContainerDark,
            onTertiaryContainer = GoldOnTertiaryContainerDark,
            background = GoldDarkBg,
            onBackground = Color(0xFFFFF8F2),
            surface = GoldDarkSurface,
            onSurface = Color(0xFFF9EFE8),
            surfaceVariant = GoldDarkSurfaceVariant,
            onSurfaceVariant = Color(0xFFC4B1A8),
            surfaceContainerLowest = GoldDarkContainerLowest,
            surfaceContainerLow = GoldDarkContainerLow,
            surfaceContainer = GoldDarkContainer,
            surfaceContainerHigh = GoldDarkContainerHigh,
            surfaceContainerHighest = GoldDarkContainerHighest,
            outline = GoldDarkOutline,
            outlineVariant = GoldDarkOutlineVariant,
            error = StatusErrorDark,
            onError = Color(0xFF3A070D),
            errorContainer = StatusErrorContainerDark,
            onErrorContainer = Color(0xFFFFDAD9)
        ) to EShopAccentTokens(
            primaryGradientEnd = GoldGradientEndDark,
            quaternaryAccent = GoldQuaternaryDark,
            ambientGlowAlpha = 0.15f
        )
    }

private fun lightSchemeFor(palette: AppColorPalette): Pair<ColorScheme, EShopAccentTokens> =
    when (palette) {
        AppColorPalette.CONSOLE_EMBER -> lightColorScheme(
            primary = EmberPrimaryLight,
            onPrimary = Color.White,
            primaryContainer = EmberPrimaryContainerLight,
            onPrimaryContainer = EmberOnPrimaryContainerLight,
            secondary = EmberSecondaryLight,
            onSecondary = Color.White,
            secondaryContainer = EmberSecondaryContainerLight,
            onSecondaryContainer = EmberOnSecondaryContainerLight,
            tertiary = EmberTertiaryLight,
            onTertiary = Color.White,
            tertiaryContainer = EmberTertiaryContainerLight,
            onTertiaryContainer = EmberOnTertiaryContainerLight,
            background = FrostLightBg,
            onBackground = FrostLightOnBg,
            surface = FrostLightSurface,
            onSurface = FrostLightOnSurface,
            surfaceVariant = FrostLightSurfaceVariant,
            onSurfaceVariant = FrostLightOnSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = FrostLightContainerLow,
            surfaceContainer = FrostLightContainer,
            surfaceContainerHigh = FrostLightContainerHigh,
            surfaceContainerHighest = FrostLightContainerHighest,
            outline = FrostLightOutline,
            outlineVariant = FrostLightOutlineVariant,
            error = StatusErrorLight,
            onError = Color.White,
            errorContainer = StatusErrorContainerLight,
            onErrorContainer = Color(0xFF410002)
        ) to EShopAccentTokens(
            primaryGradientEnd = EmberGradientEndLight,
            quaternaryAccent = EmberQuaternaryLight,
            ambientGlowAlpha = 0.09f
        )

        AppColorPalette.CYBER_EMERALD -> lightColorScheme(
            primary = EmeraldPrimaryLight,
            onPrimary = Color.White,
            primaryContainer = EmeraldPrimaryContainerLight,
            onPrimaryContainer = EmeraldOnPrimaryContainerLight,
            secondary = EmeraldSecondaryLight,
            onSecondary = Color.White,
            secondaryContainer = EmeraldSecondaryContainerLight,
            onSecondaryContainer = EmeraldOnSecondaryContainerLight,
            tertiary = EmeraldTertiaryLight,
            onTertiary = Color.White,
            tertiaryContainer = EmeraldTertiaryContainerLight,
            onTertiaryContainer = EmeraldOnTertiaryContainerLight,
            background = Color(0xFFF3FAF7),
            onBackground = Color(0xFF0E1D19),
            surface = Color.White,
            onSurface = Color(0xFF122420),
            surfaceVariant = Color(0xFFE3F1EC),
            onSurfaceVariant = Color(0xFF4B645E),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF7FCFA),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color(0xFFE9F4F0),
            surfaceContainerHighest = Color(0xFFDBEBE5),
            outline = Color(0xFFAAC7BE),
            outlineVariant = Color(0xFFD5E6E0),
            error = StatusErrorLight,
            onError = Color.White,
            errorContainer = StatusErrorContainerLight,
            onErrorContainer = Color(0xFF410002)
        ) to EShopAccentTokens(
            primaryGradientEnd = EmeraldGradientEndLight,
            quaternaryAccent = EmeraldQuaternaryLight,
            ambientGlowAlpha = 0.09f
        )

        AppColorPalette.MIDNIGHT_SAPPHIRE -> lightColorScheme(
            primary = SapphirePrimaryLight,
            onPrimary = Color.White,
            primaryContainer = SapphirePrimaryContainerLight,
            onPrimaryContainer = SapphireOnPrimaryContainerLight,
            secondary = SapphireSecondaryLight,
            onSecondary = Color.White,
            secondaryContainer = SapphireSecondaryContainerLight,
            onSecondaryContainer = SapphireOnSecondaryContainerLight,
            tertiary = SapphireTertiaryLight,
            onTertiary = Color.White,
            tertiaryContainer = SapphireTertiaryContainerLight,
            onTertiaryContainer = SapphireOnTertiaryContainerLight,
            background = FrostLightBg,
            onBackground = FrostLightOnBg,
            surface = FrostLightSurface,
            onSurface = FrostLightOnSurface,
            surfaceVariant = FrostLightSurfaceVariant,
            onSurfaceVariant = FrostLightOnSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = FrostLightContainerLow,
            surfaceContainer = FrostLightContainer,
            surfaceContainerHigh = FrostLightContainerHigh,
            surfaceContainerHighest = FrostLightContainerHighest,
            outline = FrostLightOutline,
            outlineVariant = FrostLightOutlineVariant,
            error = StatusErrorLight,
            onError = Color.White,
            errorContainer = StatusErrorContainerLight,
            onErrorContainer = Color(0xFF410002)
        ) to EShopAccentTokens(
            primaryGradientEnd = SapphireGradientEndLight,
            quaternaryAccent = SapphireQuaternaryLight,
            ambientGlowAlpha = 0.09f
        )

        AppColorPalette.SOLAR_GOLD -> lightColorScheme(
            primary = GoldPrimaryLight,
            onPrimary = Color.White,
            primaryContainer = GoldPrimaryContainerLight,
            onPrimaryContainer = GoldOnPrimaryContainerLight,
            secondary = GoldSecondaryLight,
            onSecondary = Color.White,
            secondaryContainer = GoldSecondaryContainerLight,
            onSecondaryContainer = GoldOnSecondaryContainerLight,
            tertiary = GoldTertiaryLight,
            onTertiary = Color.White,
            tertiaryContainer = GoldTertiaryContainerLight,
            onTertiaryContainer = GoldOnTertiaryContainerLight,
            background = Color(0xFFFAF7F4),
            onBackground = Color(0xFF1F1612),
            surface = Color.White,
            onSurface = Color(0xFF241A15),
            surfaceVariant = Color(0xFFF2EAE3),
            onSurfaceVariant = Color(0xFF6B5951),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFDFBF9),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color(0xFFF4EDE7),
            surfaceContainerHighest = Color(0xFFEBE0D7),
            outline = Color(0xFFD1BFB4),
            outlineVariant = Color(0xFFE8DCD4),
            error = StatusErrorLight,
            onError = Color.White,
            errorContainer = StatusErrorContainerLight,
            onErrorContainer = Color(0xFF410002)
        ) to EShopAccentTokens(
            primaryGradientEnd = GoldGradientEndLight,
            quaternaryAccent = GoldQuaternaryLight,
            ambientGlowAlpha = 0.09f
        )
    }

/**
 * Preview swatch triple (Primary, Secondary, Dark Backdrop) for Settings palette picker.
 */
fun palettePreviewSwatches(palette: AppColorPalette): Triple<Color, Color, Color> =
    when (palette) {
        AppColorPalette.CONSOLE_EMBER -> Triple(EmberPrimaryDark, EmberSecondaryDark, EmberDarkContainer)
        AppColorPalette.CYBER_EMERALD -> Triple(EmeraldPrimaryDark, EmeraldSecondaryDark, EmeraldDarkContainer)
        AppColorPalette.MIDNIGHT_SAPPHIRE -> Triple(SapphirePrimaryDark, SapphireSecondaryDark, SapphireDarkContainer)
        AppColorPalette.SOLAR_GOLD -> Triple(GoldPrimaryDark, GoldSecondaryDark, GoldDarkContainer)
    }

val EShopRadarShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Draws a refined 3-point ambient radial backdrop synchronized with the active color palette.
 */
@Composable
fun Modifier.radarAtmosphereBackground(): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val accents = EShopRadarThemeTokens.accents
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = accents.ambientGlowAlpha)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = accents.ambientGlowAlpha * 0.78f)
    val quaternaryGlow = accents.quaternaryAccent.copy(alpha = accents.ambientGlowAlpha * 0.72f)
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
                colors = listOf(quaternaryGlow, Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.74f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.85f, size.height * 0.74f)
        )
    }
}

@Composable
fun EShopRadarTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    colorPalette: AppColorPalette = AppColorPalette.CONSOLE_EMBER,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val (colorScheme, accentTokens) = if (isDark) {
        darkSchemeFor(colorPalette)
    } else {
        lightSchemeFor(colorPalette)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalEShopAccentTokens provides accentTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EShopRadarTypography,
            shapes = EShopRadarShapes,
            content = content
        )
    }
}
