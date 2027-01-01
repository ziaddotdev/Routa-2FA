package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AccentPreset
import com.example.data.preferences.ThemeMode

val RoutaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private fun buildLightScheme(accent: AccentPreset): ColorScheme {
    val (primary, primaryContainer, onPrimaryContainer) = when (accent) {
        AccentPreset.BLUE -> Triple(BlueLightPrimary, BlueLightPrimaryContainer, BlueLightOnPrimaryContainer)
        AccentPreset.TEAL -> Triple(TealLightPrimary, TealLightPrimaryContainer, TealLightOnPrimaryContainer)
        AccentPreset.LAVENDER -> Triple(LavenderLightPrimary, LavenderLightPrimaryContainer, LavenderLightOnPrimaryContainer)
        AccentPreset.SLATE -> Triple(SlateLightPrimary, SlateLightPrimaryContainer, SlateLightOnPrimaryContainer)
        AccentPreset.SAGE -> Triple(SageLightPrimary, SageLightPrimaryContainer, SageLightOnPrimaryContainer)
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = TealLightPrimary,
        onSecondary = Color.White,
        secondaryContainer = TealLightPrimaryContainer,
        onSecondaryContainer = TealLightOnPrimaryContainer,
        tertiary = LavenderLightPrimary,
        onTertiary = Color.White,
        tertiaryContainer = LavenderLightPrimaryContainer,
        onTertiaryContainer = LavenderLightOnPrimaryContainer,
        background = LightBackground,
        onBackground = LightOnSurface,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceContainer,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = LightError,
        onError = LightOnError,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer
    )
}

private fun buildDarkScheme(accent: AccentPreset): ColorScheme {
    val (primary, primaryContainer, onPrimaryContainer) = when (accent) {
        AccentPreset.BLUE -> Triple(BlueDarkPrimary, BlueDarkPrimaryContainer, BlueDarkOnPrimaryContainer)
        AccentPreset.TEAL -> Triple(TealDarkPrimary, TealDarkPrimaryContainer, TealDarkOnPrimaryContainer)
        AccentPreset.LAVENDER -> Triple(LavenderDarkPrimary, LavenderDarkPrimaryContainer, LavenderDarkOnPrimaryContainer)
        AccentPreset.SLATE -> Triple(SlateDarkPrimary, SlateDarkPrimaryContainer, SlateDarkOnPrimaryContainer)
        AccentPreset.SAGE -> Triple(SageDarkPrimary, SageDarkPrimaryContainer, SageDarkOnPrimaryContainer)
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF102030),
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = TealDarkPrimary,
        onSecondary = Color(0xFF0E2928),
        secondaryContainer = TealDarkPrimaryContainer,
        onSecondaryContainer = TealDarkOnPrimaryContainer,
        tertiary = LavenderDarkPrimary,
        onTertiary = Color(0xFF211A38),
        tertiaryContainer = LavenderDarkPrimaryContainer,
        onTertiaryContainer = LavenderDarkOnPrimaryContainer,
        background = DarkBackground,
        onBackground = DarkOnSurface,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceContainer,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkError,
        onError = DarkOnError,
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer
    )
}

@Composable
fun RoutaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    accentPreset: AccentPreset = AccentPreset.BLUE,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> buildDarkScheme(accentPreset)
        else -> buildLightScheme(accentPreset)
    }

    CompositionLocalProvider(LocalIsDarkTheme provides useDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RoutaTypography,
            shapes = RoutaShapes,
            content = content
        )
    }
}
