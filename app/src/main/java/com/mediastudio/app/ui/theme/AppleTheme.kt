package com.mediastudio.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.mediastudio.app.model.ThemeMode

@Immutable
data class IosColors(
    val isDark: Boolean,
    val groupedBackground: Color,
    val cardBackground: Color,
    val elevatedBackground: Color,
    val secondaryFill: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val separator: Color,
    val blue: Color,
    val indigo: Color,
    val green: Color,
    val orange: Color,
    val pink: Color,
    val purple: Color,
    val teal: Color,
    val red: Color,
    val navBarBackground: Color,
)

val LightIosColors = IosColors(
    isDark = false,
    groupedBackground = Color(0xFFF2F2F7),
    cardBackground = Color(0xFFFFFFFF),
    elevatedBackground = Color(0xFFFFFFFF),
    secondaryFill = Color(0xFFE5E5EA),
    labelPrimary = Color(0xFF000000),
    labelSecondary = Color(0xFF6C6C70),
    labelTertiary = Color(0xFFAEAEB2),
    separator = Color(0xFFD1D1D6),
    blue = Color(0xFF007AFF),
    indigo = Color(0xFF5856D6),
    green = Color(0xFF34C759),
    orange = Color(0xFFFF9500),
    pink = Color(0xFFFF2D55),
    purple = Color(0xFFAF52DE),
    teal = Color(0xFF30B0C7),
    red = Color(0xFFFF3B30),
    navBarBackground = Color(0xEBF9F9FB),
)

val DarkIosColors = IosColors(
    isDark = true,
    groupedBackground = Color(0xFF000000),
    cardBackground = Color(0xFF1C1C1E),
    elevatedBackground = Color(0xFF2C2C2E),
    secondaryFill = Color(0xFF3A3A3C),
    labelPrimary = Color(0xFFFFFFFF),
    labelSecondary = Color(0xFF98989F),
    labelTertiary = Color(0xFF636366),
    separator = Color(0xFF38383A),
    blue = Color(0xFF0A84FF),
    indigo = Color(0xFF5E5CE6),
    green = Color(0xFF30D158),
    orange = Color(0xFFFF9F0A),
    pink = Color(0xFFFF375F),
    purple = Color(0xFFBF5AF2),
    teal = Color(0xFF40C8E0),
    red = Color(0xFFFF453A),
    navBarBackground = Color(0xEB161618),
)

val LocalIosColors = staticCompositionLocalOf { LightIosColors }

object IosTheme {
    val colors: IosColors
        @Composable get() = LocalIosColors.current
}

private val AppleTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
    ),
)

@Composable
fun AppleMediaStudioTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val iosColors = if (dark) DarkIosColors else LightIosColors
    val m3Scheme = if (dark) {
        darkColorScheme(
            primary = iosColors.blue,
            secondary = iosColors.indigo,
            background = iosColors.groupedBackground,
            surface = iosColors.cardBackground,
            surfaceVariant = iosColors.elevatedBackground,
            onPrimary = Color.White,
            onBackground = iosColors.labelPrimary,
            onSurface = iosColors.labelPrimary,
            onSurfaceVariant = iosColors.labelSecondary,
            outline = iosColors.separator,
            error = iosColors.red,
        )
    } else {
        lightColorScheme(
            primary = iosColors.blue,
            secondary = iosColors.indigo,
            background = iosColors.groupedBackground,
            surface = iosColors.cardBackground,
            surfaceVariant = iosColors.elevatedBackground,
            onPrimary = Color.White,
            onBackground = iosColors.labelPrimary,
            onSurface = iosColors.labelPrimary,
            onSurfaceVariant = iosColors.labelSecondary,
            outline = iosColors.separator,
            error = iosColors.red,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }
    }

    CompositionLocalProvider(LocalIosColors provides iosColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = AppleTypography,
            content = content,
        )
    }
}
