package com.zapps.store.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val Black = Color(0xFF040A12)
val PanelColor = Color(0xFF08141F)
val Blue = Color(0xFF19E3FF)
val Ink = Color(0xFFD6F8FF)
val Muted = Color(0xFF6BA6B5)
val Accent = Color(0xFFFFB000)
val Danger = Color(0xFFFF5252)
val Good = Color(0xFF3DDC84)
val Line = Color(0xFF12414E)

private fun cut(size: Dp) = CutCornerShape(topStart = size, bottomEnd = size)

private val mono: Typography = Typography().let { base ->
    fun TextStyle.m() = copy(fontFamily = FontFamily.Monospace)
    Typography(
        displayLarge = base.displayLarge.m(), displayMedium = base.displayMedium.m(), displaySmall = base.displaySmall.m(),
        headlineLarge = base.headlineLarge.m(), headlineMedium = base.headlineMedium.m(), headlineSmall = base.headlineSmall.m(),
        titleLarge = base.titleLarge.m(), titleMedium = base.titleMedium.m(), titleSmall = base.titleSmall.m(),
        bodyLarge = base.bodyLarge.m(), bodyMedium = base.bodyMedium.m(), bodySmall = base.bodySmall.m(),
        labelLarge = base.labelLarge.m(), labelMedium = base.labelMedium.m(), labelSmall = base.labelSmall.m()
    )
}

@Composable
fun StoreTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue, onPrimary = Black,
            secondary = Blue, onSecondary = Black,
            secondaryContainer = Line, onSecondaryContainer = Ink,
            background = Black, onBackground = Ink,
            surface = Black, onSurface = Ink,
            surfaceVariant = PanelColor, onSurfaceVariant = Muted,
            surfaceContainer = PanelColor, surfaceContainerHigh = PanelColor,
            surfaceContainerHighest = PanelColor, surfaceContainerLow = PanelColor,
            outline = Blue.copy(alpha = 0.5f), outlineVariant = Line,
            error = Danger
        ),
        typography = mono,
        shapes = Shapes(extraSmall = cut(8.dp), small = cut(6.dp), medium = cut(10.dp), large = cut(12.dp), extraLarge = cut(16.dp)),
        content = content
    )
}

/** Grid with a slowly turning reticle behind every screen. */
@Composable
fun HudBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val angle by rememberInfiniteTransition(label = "background").animateFloat(
        0f, 360f, infiniteRepeatable(tween(40000, easing = LinearEasing)), label = "angle"
    )
    Box(
        modifier.background(Black).drawBehind {
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(Blue.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Blue.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }
            val center = Offset(size.width * 0.82f, size.height * 0.18f)
            val radius = minOf(size.width, size.height) * 0.35f
            drawCircle(Blue.copy(alpha = 0.07f), radius * 0.8f, center, style = Stroke(1.dp.toPx()))
            rotate(angle, center) {
                val corner = Offset(center.x - radius, center.y - radius)
                val box = Size(radius * 2, radius * 2)
                drawArc(Blue.copy(alpha = 0.14f), 0f, 80f, false, corner, box, style = Stroke(3.dp.toPx()))
                drawArc(Accent.copy(alpha = 0.12f), 140f, 50f, false, corner, box, style = Stroke(3.dp.toPx()))
            }
        },
        content = content
    )
}

/** Animated emblem for the sign in screens. */
@Composable
fun Reticle(size: Dp = 108.dp) {
    val angle by rememberInfiniteTransition(label = "reticle").animateFloat(
        0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "angle"
    )
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(Blue.copy(alpha = 0.25f), r - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
        drawCircle(Blue.copy(alpha = 0.6f), r * 0.55f, style = Stroke(2.dp.toPx()))
        drawCircle(Blue, r * 0.14f)
        fun ring(scale: Float, turn: Float, color: Color, sweep: Float) = rotate(turn) {
            val rr = r * scale
            val corner = Offset(center.x - rr, center.y - rr)
            listOf(0f, 180f).forEach {
                drawArc(color, it, sweep, false, corner, Size(rr * 2, rr * 2), style = Stroke(3.dp.toPx()))
            }
        }
        ring(0.9f, angle, Blue, 70f)
        ring(0.75f, -angle * 1.5f, Accent, 40f)
    }
}
