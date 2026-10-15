package com.example.imageborder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = FilmAmber,
    onPrimary = Color.Black,
    secondary = FilmAmberDark,
    onSecondary = Color.White,
    background = FilmDarkBg,
    onBackground = FilmTextPrimaryDark,
    surface = FilmSurfaceDark,
    onSurface = FilmTextPrimaryDark,
    surfaceVariant = FilmSurfaceVariantDark,
    onSurfaceVariant = FilmTextSecondaryDark
)

private val LightColorScheme = lightColorScheme(
    primary = FilmAmberDark,
    onPrimary = Color.White,
    secondary = FilmAmber,
    onSecondary = Color.Black,
    background = FilmLightBg,
    onBackground = FilmTextPrimaryLight,
    surface = FilmSurfaceLight,
    onSurface = FilmTextPrimaryLight,
    surfaceVariant = FilmSurfaceVariantLight,
    onSurfaceVariant = FilmTextSecondaryLight
)

@Composable
fun ImageBorderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}