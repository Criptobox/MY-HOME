package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EnergyChartPoint
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.GridBlueBright
import com.example.ui.theme.LocalMyHomeColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun DualAreaEnergyChart(
    points: List<EnergyChartPoint>,
    showConsumed: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val maxVal = max(
        points.maxOfOrNull { max(it.generated, if (showConsumed) it.consumed else 0f) } ?: 1f,
        0.5f
    ) * 1.15f

    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val activePoint = selectedIndex?.let { points.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Interactive tooltip pill when user taps or drags across the chart
        if (activePoint != null) {
            Row(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clip(CircleShape)
                    .background(if (ext.isDark) Color(0x7A102B23) else Color(0xDDFFFFFF))
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(Color.White.copy(alpha = if (ext.isDark) 0.45f else 0.9f), EmeraldGlow.copy(alpha = 0.6f))
                        ),
                        CircleShape
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = activePoint.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Gen: ${String.format(Locale("es"), "%.1f", activePoint.generated)} kWh",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGlow,
                    fontWeight = FontWeight.SemiBold
                )
                if (showConsumed) {
                    Text(
                        text = "Con: ${String.format(Locale("es"), "%.1f", activePoint.consumed)} kWh",
                        style = MaterialTheme.typography.labelSmall,
                        color = GridBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            // Y-axis ticks
            Column(
                modifier = Modifier
                    .width(38.dp)
                    .height(175.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                for (i in 4 downTo 0) {
                    val v = (maxVal / 4f) * i
                    Text(
                        text = if (maxVal < 10f) String.format(Locale("es"), "%.1f", v) else v.toInt().toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(175.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.size >= 2) {
                                val idx = ((offset.x / size.width.coerceAtLeast(1)) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                                selectedIndex = if (selectedIndex == idx) null else idx
                            }
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures(
                            onDragEnd = { },
                            onHorizontalDrag = { change, _ ->
                                if (points.size >= 2) {
                                    val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (points.size - 1))
                                        .roundToInt()
                                        .coerceIn(0, points.lastIndex)
                                    selectedIndex = idx
                                }
                            }
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 10.dp.toPx()
                val bottomPad = 6.dp.toPx()
                val chartH = h - topPad - bottomPad

                // Horizontal grid lines
                for (i in 0..4) {
                    val y = topPad + chartH * (i / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (points.size < 2) return@Canvas

                fun xAt(idx: Int): Float = w * (idx.toFloat() / (points.size - 1).toFloat())
                fun yAt(value: Float): Float = topPad + chartH * (1f - (value / maxVal).coerceIn(0f, 1f))

                fun buildSmoothPaths(values: List<Float>): Pair<Path, Path> {
                    val line = Path()
                    val fill = Path()
                    values.forEachIndexed { idx, v ->
                        val x = xAt(idx)
                        val y = yAt(v)
                        if (idx == 0) {
                            line.moveTo(x, y)
                            fill.moveTo(x, h - bottomPad)
                            fill.lineTo(x, y)
                        } else {
                            val prevX = xAt(idx - 1)
                            val prevY = yAt(values[idx - 1])
                            val midX = (prevX + x) / 2f
                            line.cubicTo(midX, prevY, midX, y, x, y)
                            fill.cubicTo(midX, prevY, midX, y, x, y)
                        }
                    }
                    fill.lineTo(xAt(values.lastIndex), h - bottomPad)
                    fill.close()
                    return line to fill
                }

                if (showConsumed) {
                    val (consLine, consFill) = buildSmoothPaths(points.map { it.consumed })
                    drawPath(
                        path = consFill,
                        brush = Brush.verticalGradient(
                            colors = listOf(GridBlue.copy(alpha = 0.30f), Color.Transparent),
                            startY = topPad,
                            endY = h
                        )
                    )
                    drawPath(
                        path = consLine,
                        color = GridBlue.copy(alpha = 0.28f),
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = consLine,
                        color = GridBlue,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                val (genLine, genFill) = buildSmoothPaths(points.map { it.generated })
                drawPath(
                    path = genFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(EmeraldGlow.copy(alpha = 0.42f), Color.Transparent),
                        startY = topPad,
                        endY = h
                    )
                )
                drawPath(
                    path = genLine,
                    color = EmeraldGlow.copy(alpha = 0.28f),
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = genLine,
                    color = EmeraldGlow,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active scrub crosshair or latest point marker
                val focusIdx = selectedIndex ?: points.lastIndex
                val fx = xAt(focusIdx)
                val fyGen = yAt(points[focusIdx].generated)

                if (selectedIndex != null) {
                    drawLine(
                        color = EmeraldGlow.copy(alpha = 0.55f),
                        start = Offset(fx, topPad),
                        end = Offset(fx, h - bottomPad),
                        strokeWidth = 1.4.dp.toPx()
                    )
                    if (showConsumed) {
                        val fyCon = yAt(points[focusIdx].consumed)
                        drawCircle(color = GridBlue.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = Offset(fx, fyCon))
                        drawCircle(color = GridBlue, radius = 4.dp.toPx(), center = Offset(fx, fyCon))
                    }
                }

                drawCircle(color = EmeraldGlow.copy(alpha = 0.35f), radius = 9.5.dp.toPx(), center = Offset(fx, fyGen))
                drawCircle(color = EmeraldGlow, radius = 4.8.dp.toPx(), center = Offset(fx, fyGen))
            }
        }

        // X-axis labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 46.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = if (points.size > 5) 2 else 1
            points.forEachIndexed { idx, p ->
                if (idx % step == 0 || idx == points.lastIndex) {
                    Text(
                        text = p.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedIndex == idx) EmeraldGlow else labelColor,
                        fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun PairedBarEnergyChart(
    points: List<EnergyChartPoint>,
    modifier: Modifier = Modifier
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val maxVal = max(points.maxOfOrNull { max(it.generated, it.consumed) } ?: 1f, 1f) * 1.15f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(34.dp)
                    .height(165.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                for (i in 4 downTo 0) {
                    Text(
                        text = ((maxVal / 4f) * i).toInt().toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(165.dp)
            ) {
                val w = size.width
                val h = size.height
                for (i in 0..4) {
                    val y = h * (i / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                if (points.isEmpty()) return@Canvas

                val groupW = w / points.size
                val barW = (groupW * 0.28f).coerceAtMost(14.dp.toPx())
                val gap = 3.dp.toPx()

                points.forEachIndexed { idx, p ->
                    val centerX = groupW * idx + groupW / 2f
                    val genH = ((p.generated / maxVal) * h).coerceIn(4f, h)
                    val consH = ((p.consumed / maxVal) * h).coerceIn(4f, h)

                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(EmeraldGlow, Color(0xFF00A852))),
                        topLeft = Offset(centerX - barW - gap / 2f, h - genH),
                        size = Size(barW, genH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(GridBlue, GridBlueBright)),
                        topLeft = Offset(centerX + gap / 2f, h - consH),
                        size = Size(barW, consH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
            }
        }
    }
}

@Composable
fun BatteryCircularGauge(
    percent: Int,
    statusLabel: String,
    isOnline: Boolean,
    isCharging: Boolean = false,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "battery_gauge"
    )
    val pulseTransition = rememberInfiniteTransition(label = "charge_aura")
    val auraAlpha by pulseTransition.animateFloat(
        initialValue = if (isOnline && isCharging) 0.14f else 0.08f,
        targetValue = if (isOnline && isCharging) 0.30f else 0.14f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "aura_alpha"
    )

    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val activeColor = when {
        !isOnline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        percent <= 20 -> Color(0xFFFF5252)
        percent <= 40 -> Color(0xFFFBBF24)
        else -> EmeraldGlow
    }

    val ext = LocalMyHomeColors.current
    Box(
        modifier = modifier.size(246.dp),
        contentAlignment = Alignment.Center
    ) {
        // Frosted inner glass disc floating behind the readout
        Box(
            modifier = Modifier
                .size(162.dp)
                .clip(CircleShape)
                .background(
                    if (ext.isDark) {
                        Brush.radialGradient(
                            colors = listOf(
                                activeColor.copy(alpha = if (isOnline) 0.16f else 0.05f),
                                Color(0x660A1E18),
                                Color(0x8804100C)
                            )
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(Color(0xE8FFFFFF), Color(0xB8EAF7F0))
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.42f else 0.9f),
                            activeColor.copy(alpha = if (isOnline) 0.35f else 0.12f),
                            Color.White.copy(alpha = if (ext.isDark) 0.08f else 0.4f)
                        )
                    ),
                    shape = CircleShape
                )
        )
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val stroke = 20.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val center = Offset(size.width / 2f, size.height / 2f)
            val tickOuter = (size.width / 2f) - stroke - 8.dp.toPx()
            val tickInner = tickOuter - 5.dp.toPx()

            // Ambient radial tick marks inside gauge ring
            for (i in 0 until 36) {
                val angleDeg = i * 10.0 - 90.0
                val rad = angleDeg * (PI / 180.0)
                val isLit = (i / 36f) <= animatedProgress && isOnline
                drawLine(
                    color = if (isLit) activeColor.copy(alpha = 0.55f) else trackColor.copy(alpha = 0.35f),
                    start = Offset(center.x + (cos(rad) * tickInner).toFloat(), center.y + (sin(rad) * tickInner).toFloat()),
                    end = Offset(center.x + (cos(rad) * tickOuter).toFloat(), center.y + (sin(rad) * tickOuter).toFloat()),
                    strokeWidth = if (i % 9 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Soft pulsing outer glow ring
            drawArc(
                color = activeColor.copy(alpha = auraAlpha),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke + 18.dp.toPx(), cap = StrokeCap.Round)
            )

            // Track ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )

            // Active glowing progress arc
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(activeColor.copy(alpha = 0.85f), activeColor, Color(0xFF4ADE80))
                ),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isOnline) "$percent%" else "—%",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 50.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = if (isOnline) 0.14f else 0.08f))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                if (isOnline && isCharging) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = activeColor,
                        modifier = Modifier.size(16.dp).alpha(if (auraAlpha > 0.2f) 1f else 0.7f)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isOnline) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ChartLegendDot(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
        )
    }
}
