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
                Color(0xFF030B08),
                Color(0xFF05130E),
                Color(0xFF030A0C),
                Color(0xFF040D0A)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFEAF7F0),
                Color(0xFFF3FAF7),
                Color(0xFFE8F4FA),
                Color(0xFFECF8F2)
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

            // 1. Vivid upper-right emerald nebula orb (shines through glass KPIs)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x5A00E676) else Color(0x3800C853),
                        if (ext.isDark) Color(0x2200A85E) else Color(0x1400C853),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.86f, h * 0.16f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.86f, h * 0.16f)
            )

            // 2. Upper-left warm solar amber ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x2CFFCA28) else Color(0x20F59E0B),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.08f, h * 0.28f),
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = Offset(w * 0.08f, h * 0.28f)
            )

            // 3. Mid-right electric cyan-blue depth orb behind glass cards
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x4238BDF8) else Color(0x240284C7),
                        if (ext.isDark) Color(0x1A2563EB) else Color(0x0D0284C7),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.52f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.92f, h * 0.52f)
            )

            // 4. Mid-left emerald-teal luminous orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x4800D68F) else Color(0x2400B85A),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.14f, h * 0.66f),
                    radius = w * 0.70f
                ),
                radius = w * 0.70f,
                center = Offset(w * 0.14f, h * 0.66f)
            )

            // 5. Soft violet refraction orb (creates authentic prism depth under glass)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x288B5CF6) else Color(0x187C3AED),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.78f, h * 0.36f),
                    radius = w * 0.45f
                ),
                radius = w * 0.45f,
                center = Offset(w * 0.78f, h * 0.36f)
            )

            // 6. Bottom aurora glow lifting the floating glass navigation dock
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (ext.isDark) Color(0x5200E676) else Color(0x2C00C853),
                        if (ext.isDark) Color(0x240EA5E9) else Color(0x160284C7),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.95f),
                    radius = w * 0.76f
                ),
                radius = w * 0.76f,
                center = Offset(w * 0.50f, h * 0.95f)
            )

            // 7. Delicate luminous silk aurora wave sweeping diagonally
            val wave1 = Path().apply {
                moveTo(-w * 0.1f, h * 0.24f)
                cubicTo(w * 0.28f, h * 0.08f, w * 0.62f, h * 0.34f, w * 1.1f, h * 0.18f)
            }
            drawPath(
                path = wave1,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        if (ext.isDark) Color(0x2600E676) else Color(0x1E00C853),
                        if (ext.isDark) Color(0x2038BDF8) else Color(0x160284C7),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 72f, cap = StrokeCap.Round)
            )

            val wave2 = Path().apply {
                moveTo(-w * 0.1f, h * 0.78f)
                cubicTo(w * 0.30f, h * 0.64f, w * 0.72f, h * 0.88f, w * 1.1f, h * 0.70f)
            }
            drawPath(
                path = wave2,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        if (ext.isDark) Color(0x2400E676) else Color(0x1A00C853),
                        if (ext.isDark) Color(0x1E00BFA5) else Color(0x140D9488),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 88f, cap = StrokeCap.Round)
            )

            // 8. Architectural subtle micro-dot grid (gives high-tech precision feel)
            val dotColor = if (ext.isDark) Color(0x12FFFFFF) else Color(0x10082118)
            val step = w / 10f
            var y = step * 0.5f
            while (y < h) {
                var x = step * 0.5f
                while (x < w) {
                    drawCircle(color = dotColor, radius = 1.4f, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        content()
    }
}

