package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = Terracotta,
    secondary = SoftPeach,
    tertiary = SageGreen,
    background = CreamBg,
    surface = SandCard,
    secondaryContainer = StoneGray,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Charcoal,
    onSurface = Charcoal,
    error = WarningRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = Terracotta,
    secondary = SoftPeach,
    tertiary = DarkMutedSage,
    background = DarkCharcoalBg,
    surface = DarkSandCard,
    secondaryContainer = DarkStoneColor,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
    error = WarningRed,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
