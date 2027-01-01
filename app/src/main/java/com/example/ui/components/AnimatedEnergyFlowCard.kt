package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TelemetrySnapshot
import com.example.ui.theme.ConsumptionViolet
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.LocalMyHomeColors
import com.example.ui.theme.SolarGold
import java.util.Locale
import kotlin.math.abs

@Composable
fun AnimatedEnergyFlowCard(
    telemetry: TelemetrySnapshot?,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    val transition = rememberInfiniteTransition(label = "energy_flow_particles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flow_phase"
    )

    val pvW = telemetry?.pvPowerW ?: 0
    val loadW = telemetry?.loadPowerW ?: 0
    val battW = telemetry?.batteryPowerW ?: 0
    val gridW = telemetry?.gridPowerW ?: 0
    val gridOn = telemetry?.gridOnline == true
    val isCharging = telemetry?.isCharging == true

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        borderColor = EmeraldGlow.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Flujo energético en vivo",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (telemetry == null) "Sin conexión" else if (telemetry.isDemoData) "Demo" else "Live",
                style = MaterialTheme.typography.labelSmall,
                color = if (telemetry == null) MaterialTheme.colorScheme.onSurfaceVariant else EmeraldGlow,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background((if (telemetry == null) MaterialTheme.colorScheme.outline else EmeraldGlow).copy(alpha = 0.16f))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(224.dp)
        ) {
            // Animated curved flow pipes + glowing moving particles
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val center = Offset(w * 0.5f, h * 0.5f)
                val solarNode = Offset(w * 0.2f, h * 0.18f)
                val gridNode = Offset(w * 0.8f, h * 0.18f)
                val battNode = Offset(w * 0.2f, h * 0.82f)
                val homeNode = Offset(w * 0.8f, h * 0.82f)

                fun drawFlowPipe(
                    start: Offset,
                    end: Offset,
                    color: Color,
                    active: Boolean,
                    reverse: Boolean = false
                ) {
                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        val ctrlY = (start.y + end.y) / 2f
                        cubicTo(start.x, ctrlY, end.x, ctrlY, end.x, end.y)
                    }
                    // Base dim rail
                    drawPath(
                        path = path,
                        color = if (active) color.copy(alpha = 0.3f) else ext.cardBorder.copy(alpha = 0.45f),
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (!active) PathEffect.dashPathEffect(floatArrayOf(10f, 10f)) else null
                        )
                    )
                    if (active) {
                        val pm = PathMeasure()
                        pm.setPath(path, false)
                        val totalLen = pm.length
                        for (i in 0..2) {
                            val rawT = (phase + i * 0.33f) % 1f
                            val t = if (reverse) 1f - rawT else rawT
                            val pos = pm.getPosition(totalLen * t)
                            drawCircle(color = color.copy(alpha = 0.32f), radius = 8.dp.toPx(), center = pos)
                            drawCircle(color = color, radius = 4.dp.toPx(), center = pos)
                        }
                    }
                }

                // Solar -> Inverter
                drawFlowPipe(solarNode, center, SolarGold, active = pvW > 10)
                // Grid -> Inverter
                drawFlowPipe(gridNode, center, GridBlue, active = gridOn && gridW > 10)
                // Inverter <-> Battery
                drawFlowPipe(
                    center,
                    battNode,
                    EmeraldGlow,
                    active = abs(battW) > 10,
                    reverse = !isCharging
                )
                // Inverter -> Home Load
                drawFlowPipe(center, homeNode, ConsumptionViolet, active = loadW > 10)
            }

            // Corner nodes + center Inverter hub
            FlowNodeBadge(
                icon = Icons.Filled.WbSunny,
                label = "Paneles",
                value = if (telemetry != null) formatFlowPower(pvW) else "—",
                accent = SolarGold,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 10.dp)
            )
            FlowNodeBadge(
                icon = Icons.Filled.ElectricalServices,
                label = "Red",
                value = if (telemetry != null) {
                    if (gridOn) formatFlowPower(gridW) else "Offline"
                } else "—",
                accent = GridBlue,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 10.dp)
            )
            FlowNodeBadge(
                icon = Icons.Filled.Bolt,
                label = "DTU WBS1",
                value = if (telemetry != null) "${telemetry.inverterTempC} °C" else "—",
                accent = EmeraldGlow,
                isCenter = true,
                modifier = Modifier.align(Alignment.Center)
            )
            FlowNodeBadge(
                icon = Icons.Filled.BatteryChargingFull,
                label = if (telemetry != null) "Batería ${telemetry.batterySocPercent}%" else "Batería",
                value = if (telemetry != null) formatFlowPower(abs(battW)) else "—",
                accent = EmeraldGlow,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp)
            )
            FlowNodeBadge(
                icon = Icons.Filled.Home,
                label = "Hogar",
                value = if (telemetry != null) formatFlowPower(loadW) else "—",
                accent = ConsumptionViolet,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 10.dp)
            )
        }
    }
}

@Composable
private fun FlowNodeBadge(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    isCenter: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    val shape = RoundedCornerShape(if (isCenter) 22.dp else 18.dp)
    val bg = if (ext.isDark) {
        if (isCenter) {
            Brush.linearGradient(
                listOf(accent.copy(alpha = 0.28f), Color(0x99081E17), Color(0x8805130E))
            )
        } else {
            Brush.linearGradient(
                listOf(accent.copy(alpha = 0.16f), Color(0x80091B16))
            )
        }
    } else {
        Brush.linearGradient(listOf(Color(0xE8FFFFFF), accent.copy(alpha = 0.10f)))
    }

    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (ext.isDark) 0.58f else 0.95f),
            accent.copy(alpha = if (isCenter) 0.85f else 0.60f),
            Color.White.copy(alpha = if (ext.isDark) 0.15f else 0.50f)
        )
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(if (isCenter) 1.5.dp else 1.dp, rimBrush, shape)
            .padding(horizontal = if (isCenter) 15.dp else 11.dp, vertical = if (isCenter) 10.dp else 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(if (isCenter) 30.dp else 24.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = if (ext.isDark) 0.22f else 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(if (isCenter) 18.dp else 14.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = if (isCenter) 12.sp else 11.sp),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatFlowPower(watts: Int): String {
    return if (watts >= 1000) {
        "${String.format(Locale("es"), "%.2f", watts / 1000f)} kW"
    } else {
        "$watts W"
    }
}
