package com.zapps.store.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Black = Color(0xFF050A10)
val PanelColor = Color(0xFF0B1622)
val Blue = Color(0xFF20BFFF)
val Muted = Color(0xFF8DA5B8)
val Danger = Color(0xFFFF6B75)
val Good = Color(0xFF3DDC97)
val Line = Color(0xFF17344A)

@Composable
fun StoreTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue, onPrimary = Black,
            secondary = Blue, onSecondary = Black,
            secondaryContainer = Line, onSecondaryContainer = Color.White,
            background = Black, onBackground = Color.White,
            surface = Black, onSurface = Color.White,
            surfaceVariant = PanelColor, onSurfaceVariant = Muted,
            surfaceContainer = PanelColor, surfaceContainerHigh = PanelColor,
            surfaceContainerHighest = PanelColor, surfaceContainerLow = PanelColor,
            outline = Line, outlineVariant = Line,
            error = Danger
        ),
        content = content
    )
}
