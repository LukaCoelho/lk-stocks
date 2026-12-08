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
    primary = CryptoGold,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF382300),
    onPrimaryContainer = CryptoGoldVariant,
    secondary = BinanceYellow,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF332900),
    onSecondaryContainer = Color(0xFFFFE082),
    tertiary = TradingGreen,
    onTertiary = Color.Black,
    tertiaryContainer = TradingGreenContainer,
    onTertiaryContainer = TradingGreen,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = DarkSurfaceHigher,
    error = TradingRed,
    onError = Color.White,
    errorContainer = TradingRedContainer,
    onErrorContainer = TradingRed
)

private val LightColorScheme = lightColorScheme(
    primary = CryptoGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFF3E0),
    onPrimaryContainer = Color(0xFF663C00),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = TradingGreen,
    onTertiary = Color.White,
    tertiaryContainer = TradingGreenLight,
    onTertiaryContainer = Color(0xFF047857),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = Color(0xFFCBD5E1),
    error = TradingRed,
    onError = Color.White,
    errorContainer = TradingRedLight,
    onErrorContainer = Color(0xFFB91C1C)
)

@Composable
fun CryptoAlertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Default to our customized crypto trading aesthetic palette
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
