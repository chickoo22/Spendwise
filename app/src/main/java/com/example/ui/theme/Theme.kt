package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = GoldAccent,
    onPrimary = PremiumBlack,
    primaryContainer = Color(0xFF1C1600),
    onPrimaryContainer = GoldAccent,
    secondary = GoldAccent,
    onSecondary = PremiumBlack,
    secondaryContainer = PremiumDarkGray,
    onSecondaryContainer = GoldAccent,
    tertiary = PremiumLightGray,
    onTertiary = PremiumBlack,
    background = PremiumBlack,
    onBackground = PremiumWhite,
    surface = PremiumCharcoal,
    onSurface = PremiumWhite,
    surfaceVariant = PremiumDarkGray,
    onSurfaceVariant = PremiumLightGray,
    outline = PremiumMediumGray,
    error = MonochromeError,
    onError = PremiumBlack,
    errorContainer = MonochromeErrorContainer,
    onErrorContainer = PremiumWhite
)

private val LightColorScheme = lightColorScheme(
    primary = GoldAccentDim,
    onPrimary = PremiumWhite,
    primaryContainer = Color(0xFFFDF3D0),
    onPrimaryContainer = Color(0xFF3A2800),
    secondary = GoldAccentDim,
    onSecondary = PremiumWhite,
    secondaryContainer = PremiumOffWhite,
    onSecondaryContainer = PremiumBlack,
    tertiary = PremiumDarkGray,
    onTertiary = PremiumWhite,
    background = PremiumWhite,
    onBackground = PremiumBlack,
    surface = PremiumOffWhite,
    onSurface = PremiumBlack,
    surfaceVariant = PremiumLightGray,
    onSurfaceVariant = PremiumDarkGray,
    outline = PremiumMediumGray,
    error = MonochromeError,
    onError = PremiumWhite,
    errorContainer = PremiumLightGray,
    onErrorContainer = PremiumBlack
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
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
        typography = Typography,
        content = content
    )
}

@Composable
fun SpendWiseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) = MyApplicationTheme(darkTheme, dynamicColor, content)
