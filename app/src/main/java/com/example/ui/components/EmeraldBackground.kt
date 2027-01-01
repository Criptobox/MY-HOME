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
import com.example.ui.theme.LocalMyHomeColors

@Composable
fun EmeraldAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val ext = LocalMyHomeColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Top-right soft emerald aurora wave
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ext.auroraTop, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.14f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.88f, h * 0.14f)
            )

            // Mid-left subtle teal-green depth wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ext.auroraTop.copy(alpha = ext.auroraTop.alpha * 0.55f), Color.Transparent),
                    center = Offset(w * 0.1f, h * 0.52f),
                    radius = w * 0.7f
                ),
                radius = w * 0.7f,
                center = Offset(w * 0.1f, h * 0.52f)
            )

            // Bottom emerald ambient glow behind navigation bar
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ext.auroraBottom, Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.96f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.5f, h * 0.96f)
            )
        }
        content()
    }
}
