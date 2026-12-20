package com.example.ui.theme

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
import com.example.data.ProfThemeMode

@Immutable
data class ProfPalette(
    val bgApp: Color,
    val bgSidebar: Color,
    val bgCard: Color,
    val bgMuted: Color,
    val textMain: Color,
    val textMuted: Color,
    val borderMain: Color,
    val isDark: Boolean
)

val LightProfPalette = ProfPalette(
    bgApp = LightBgApp,
    bgSidebar = LightBgSidebar,
    bgCard = LightBgCard,
    bgMuted = LightBgMuted,
    textMain = LightTextMain,
    textMuted = LightTextMuted,
    borderMain = LightBorderMain,
    isDark = false
)

val DarkProfPalette = ProfPalette(
    bgApp = DarkBgApp,
    bgSidebar = DarkBgSidebar,
    bgCard = DarkBgCard,
    bgMuted = DarkBgMuted,
    textMain = DarkTextMain,
    textMuted = DarkTextMuted,
    borderMain = DarkBorderMain,
    isDark = true
)

val BlackProfPalette = ProfPalette(
    bgApp = BlackBgApp,
    bgSidebar = BlackBgSidebar,
    bgCard = BlackBgCard,
    bgMuted = BlackBgMuted,
    textMain = BlackTextMain,
    textMuted = BlackTextMuted,
    borderMain = BlackBorderMain,
    isDark = true
)

val LocalProfPalette = staticCompositionLocalOf { DarkProfPalette }

private val ProfShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ProfTheme(
    themeMode: ProfThemeMode = ProfThemeMode.DARK,
    accentColor: Color = AccentDev,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        ProfThemeMode.LIGHT -> LightProfPalette
        ProfThemeMode.DARK -> DarkProfPalette
        ProfThemeMode.BLACK -> BlackProfPalette
    }

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = accentColor,
            onPrimary = Color.White,
            primaryContainer = accentColor.copy(alpha = 0.20f),
            onPrimaryContainer = palette.textMain,
            secondary = AccentPhil,
            onSecondary = Color.White,
            tertiary = AccentRic,
            background = palette.bgApp,
            onBackground = palette.textMain,
            surface = palette.bgCard,
            onSurface = palette.textMain,
            surfaceVariant = palette.bgMuted,
            onSurfaceVariant = palette.textMuted,
            outline = palette.borderMain,
            outlineVariant = palette.borderMain.copy(alpha = 0.6f),
            error = StatusAgain
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            onPrimary = Color.White,
            primaryContainer = accentColor.copy(alpha = 0.14f),
            onPrimaryContainer = palette.textMain,
            secondary = AccentPhil,
            onSecondary = Color.White,
            tertiary = AccentRic,
            background = palette.bgApp,
            onBackground = palette.textMain,
            surface = palette.bgCard,
            onSurface = palette.textMain,
            surfaceVariant = palette.bgMuted,
            onSurfaceVariant = palette.textMuted,
            outline = palette.borderMain,
            outlineVariant = palette.borderMain.copy(alpha = 0.6f),
            error = StatusAgain
        )
    }

    CompositionLocalProvider(LocalProfPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ProfTypography,
            shapes = ProfShapes,
            content = content
        )
    }
}

object ProfColors {
    val current: ProfPalette
        @Composable get() = LocalProfPalette.current
}
