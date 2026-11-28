package com.example.template.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * AppTheme: Material 3 theme with Light/Dark + Dynamic Color (Material You).
 *
 * Legacy mapping: replaces res/values/themes.xml `<style parent="Theme.MaterialComponents...">` with
 * colorPrimary/colorSecondary attributes. In Compose, colours/typography/shapes are plain Kotlin
 * objects provided down the tree via `MaterialTheme`; read them with `MaterialTheme.colorScheme.primary`.
 *
 * ```kotlin
 * setContent { AppTheme { MyScreen() } }
 * ```
 *
 * @param darkTheme follows the system setting by default.
 * @param dynamicColor use wallpaper-derived colours (always available at minSdk 34; Android 12+ feature).
 */
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && darkTheme -> dynamicDarkColorScheme(LocalContext.current)
        dynamicColor -> dynamicLightColorScheme(LocalContext.current)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography(), content = content)
}

// Brand fallback palettes (used when dynamicColor = false). Swap these hex values for your brand.
private val LightColors = lightColorScheme(
    primary = Color(0xFF3F51B5),
    secondary = Color(0xFF00897B),
    tertiary = Color(0xFF8E24AA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9FA8DA),
    secondary = Color(0xFF80CBC4),
    tertiary = Color(0xFFCE93D8),
)
