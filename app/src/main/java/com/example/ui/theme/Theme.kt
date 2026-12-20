package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AccentMode
import com.example.data.AppFontChoice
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

fun resolveAccentColor(
    context: android.content.Context,
    isDark: Boolean,
    accentMode: AccentMode,
    customHex: String,
    activeProfAccentHex: String? = null
): Color {
    val systemAccent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
    } else {
        if (isDark) AndroidDefaultAccentDark else AndroidDefaultAccentLight
    }
    return when (accentMode) {
        AccentMode.SYSTEM -> systemAccent
        AccentMode.CUSTOM -> parseProfAccent(customHex, fallback = systemAccent)
        AccentMode.PROF -> parseProfAccent(activeProfAccentHex, fallback = systemAccent)
    }
}

@Composable
fun rememberSystemAccentColor(isDark: Boolean): Color {
    val context = LocalContext.current
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
    } else {
        if (isDark) AndroidDefaultAccentDark else AndroidDefaultAccentLight
    }
}

@Composable
fun ProfTheme(
    themeMode: ProfThemeMode = ProfThemeMode.DARK,
    accentColor: Color? = null,
    fontChoice: AppFontChoice = AppFontChoice.SOURCE_CODE_PRO,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        ProfThemeMode.LIGHT -> LightProfPalette
        ProfThemeMode.DARK -> DarkProfPalette
        ProfThemeMode.BLACK -> BlackProfPalette
    }
    val resolvedAccent = accentColor ?: rememberSystemAccentColor(isDark = palette.isDark)
    val onAccent = contrastOnAccent(resolvedAccent)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = resolvedAccent,
            onPrimary = onAccent,
            primaryContainer = resolvedAccent.copy(alpha = 0.20f),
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
            primary = resolvedAccent,
            onPrimary = onAccent,
            primaryContainer = resolvedAccent.copy(alpha = 0.14f),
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
            typography = profTypography(fontChoice),
            shapes = ProfShapes,
            content = content
        )
    }
}

object ProfColors {
    val current: ProfPalette
        @Composable get() = LocalProfPalette.current
}
