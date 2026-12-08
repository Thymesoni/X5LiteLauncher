package com.x5lite.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object X5Palette {
    val CanvasBg = Color(0xFF141416)
    val DarkSurface = Color(0xFF1E1E22)
    val DarkPill = Color(0xFF2B2B30)
    val DarkNavDock = Color(0xFF101012)
    val BorderSubtle = Color(0xFF323238)

    val InkBlack = Color(0xFF141416)
    val InkMutedOnLight = Color(0xFF3A3A40)
    val TextWhite = Color(0xFFF6F6F8)
    val TextMutedOnDark = Color(0xFF9C9CA6)

    // Vibrant card & sheet accents inspired by the reference design
    val CardLime = Color(0xFFD4EE79)
    val CardYellow = Color(0xFFFAD865)
    val CardCoral = Color(0xFFFA6957)
    val CardMist = Color(0xFFECECE8)

    val CardColors = listOf(CardLime, CardYellow, CardCoral, CardMist)
    val CardColorNames = listOf("Lime", "Gold", "Coral", "Mist")

    fun cardColorFor(index: Int): Color = CardColors[index.mod(CardColors.size)]
}

private val X5DarkColorScheme = darkColorScheme(
    primary = X5Palette.CardYellow,
    onPrimary = X5Palette.InkBlack,
    primaryContainer = X5Palette.DarkPill,
    onPrimaryContainer = X5Palette.CardYellow,
    secondary = X5Palette.CardLime,
    onSecondary = X5Palette.InkBlack,
    tertiary = X5Palette.CardCoral,
    onTertiary = X5Palette.InkBlack,
    background = X5Palette.CanvasBg,
    onBackground = X5Palette.TextWhite,
    surface = X5Palette.DarkSurface,
    onSurface = X5Palette.TextWhite,
    surfaceVariant = X5Palette.DarkPill,
    onSurfaceVariant = X5Palette.TextMutedOnDark,
    outline = X5Palette.BorderSubtle,
    error = X5Palette.CardCoral,
    onError = X5Palette.InkBlack,
)

@Composable
fun X5LiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = X5DarkColorScheme,
        content = content,
    )
}
