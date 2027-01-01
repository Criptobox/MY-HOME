package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.theme.LocalMyHomeColors

@Composable
fun EmeraldAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val ext = LocalMyHomeColors.current

    val baseBrush = if (ext.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF060A13),
                Color(0xFF0A1120),
                Color(0xFF080E1B),
                Color(0xFF060A12)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF0F5FC),
                Color(0xFFF6F9FD),
                Color(0xFFEEF3FA)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .background(baseBrush)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft upper-right electric cyan glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x2822D3EE) else Color(0x1E0284C7),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.90f, h * 0.12f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.90f, h * 0.12f)
            )

            // Soft mid-left indigo ambient depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x246366F1) else Color(0x166366F1),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.08f, h * 0.44f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.08f, h * 0.44f)
            )

            // Subtle lower-center sapphire sheen behind dock
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x220EA5E9) else Color(0x140EA5E9),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.94f),
                    radius = w * 0.70f
                ),
                radius = w * 0.70f,
                center = Offset(w * 0.50f, h * 0.94f)
            )

            // Clean architectural micro-dot texture
            val dotColor = if (ext.isDark) Color(0x0BFFFFFF) else Color(0x0C0F172A)
            val step = w / 10f
            var y = step * 0.5f
            while (y < h) {
                var x = step * 0.5f
                while (x < w) {
                    drawCircle(color = dotColor, radius = 1.2f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        content()
    }
}

