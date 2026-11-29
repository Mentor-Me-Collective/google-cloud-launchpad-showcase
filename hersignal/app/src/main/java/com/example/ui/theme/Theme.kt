package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class HerSignalExtendedColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textLight: Color,
    val border: Color,
    val teal: Color,
    val tealDark: Color,
    val tealContainer: Color,
    val tealSubtle: Color,
    val shieldGreen: Color,
    val shieldGreenBg: Color,
    val citationBlue: Color,
    val citationBlueBg: Color,
    val emergencyRed: Color,
    val emergencyRedBg: Color,
    val warningAmber: Color,
    val warningAmberBg: Color,
    val errorText: Color,
    val errorBorder: Color,
    val severityMild: Color,
    val severityMildBg: Color,
    val severityModerate: Color,
    val severityModerateBg: Color,
    val severitySevere: Color,
    val severitySevereBg: Color,
    val calendarBg: Color,
    val calendarBorder: Color,
    val calendarChipBg: Color,
    val calendarChipText: Color
)

val LightExtendedColors = HerSignalExtendedColors(
    isDark = false,
    background = ClinicalBackground,
    surface = ClinicalSurface,
    surfaceVariant = ClinicalSurfaceVariant,
    textPrimary = SlateDark,
    textSecondary = SlateMedium,
    textMuted = SlateMuted,
    textLight = SlateLight,
    border = SlateBorder,
    teal = TealPrimary,
    tealDark = TealDark,
    tealContainer = TealContainer,
    tealSubtle = TealSubtle,
    shieldGreen = VaultShieldGreen,
    shieldGreenBg = VaultShieldGreenBg,
    citationBlue = CitationBlue,
    citationBlueBg = CitationBlueBg,
    emergencyRed = EmergencyRed,
    emergencyRedBg = EmergencyRedBg,
    warningAmber = Color(0xFF92400E),
    warningAmberBg = Color(0xFFFEF3C7),
    errorText = Color(0xFF991B1B),
    errorBorder = Color(0xFFFCA5A5),
    severityMild = SeverityMild,
    severityMildBg = SeverityMildBg,
    severityModerate = Color(0xFFD97706),
    severityModerateBg = SeverityModerateBg,
    severitySevere = SeveritySevere,
    severitySevereBg = SeveritySevereBg,
    calendarBg = Color(0xFFEFF6FF),
    calendarBorder = Color(0xFF93C5FD),
    calendarChipBg = Color(0xFFDBEAFE),
    calendarChipText = Color(0xFF1E40AF)
)

val DarkExtendedColors = HerSignalExtendedColors(
    isDark = true,
    background = Color(0xFF0B1220),
    surface = Color(0xFF131D2E),
    surfaceVariant = Color(0xFF1E293B),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    textLight = Color(0xFF64748B),
    border = Color(0xFF293548),
    teal = Color(0xFF2DD4BF),
    tealDark = Color(0xFF5EEAD4),
    tealContainer = Color(0xFF134E4A),
    tealSubtle = Color(0xFF0F2E2C),
    shieldGreen = Color(0xFF4ADE80),
    shieldGreenBg = Color(0xFF0F2E1E),
    citationBlue = Color(0xFF60A5FA),
    citationBlueBg = Color(0xFF172554),
    emergencyRed = Color(0xFFF87171),
    emergencyRedBg = Color(0xFF3B1219),
    warningAmber = Color(0xFFFBBF24),
    warningAmberBg = Color(0xFF3B2A0C),
    errorText = Color(0xFFFCA5A5),
    errorBorder = Color(0xFF7F1D1D),
    severityMild = Color(0xFF2DD4BF),
    severityMildBg = Color(0xFF134E4A),
    severityModerate = Color(0xFFFBBF24),
    severityModerateBg = Color(0xFF3B2A0C),
    severitySevere = Color(0xFFF87171),
    severitySevereBg = Color(0xFF45121B),
    calendarBg = Color(0xFF12203A),
    calendarBorder = Color(0xFF1D4ED8),
    calendarChipBg = Color(0xFF1E3A8A),
    calendarChipText = Color(0xFF93C5FD)
)

val LocalHerSignalColors = staticCompositionLocalOf { LightExtendedColors }

object HerSignalThemeColors {
    val current: HerSignalExtendedColors
        @Composable
        get() = LocalHerSignalColors.current
}

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF14B8A6),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    background = Color(0xFF0B1220),
    surface = Color(0xFF131D2E),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF293548)
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = OnTealContainer,
    secondary = TealDark,
    onSecondary = Color.White,
    background = ClinicalBackground,
    surface = ClinicalSurface,
    surfaceVariant = ClinicalSurfaceVariant,
    onBackground = SlateDark,
    onSurface = SlateDark,
    onSurfaceVariant = SlateMedium,
    outline = SlateBorder
)

@Composable
fun HerSignalTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            activity?.window?.let { window ->
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalHerSignalColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
