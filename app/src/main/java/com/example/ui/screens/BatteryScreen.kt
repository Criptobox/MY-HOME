package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import com.example.ui.components.BatteryCircularGauge
import com.example.ui.components.GlassCard
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.SelfEcoGreen
import com.example.ui.theme.SolarGold
import com.example.ui.theme.TempOrange
import java.util.Locale

@Composable
fun BatteryScreen(
    uiState: MainUiState,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = uiState.telemetry
    val isOnline = t != null
    val autonomyText = if (t != null) {
        val h = t.estimatedAutonomyMinutes / 60
        val m = t.estimatedAutonomyMinutes % 60
        "$h h $m min"
    } else "—"

    val chargePowerText = if (t != null) {
        val sign = if (t.batteryPowerW >= 0) "+" else ""
        "$sign${String.format(Locale("es"), "%,d", t.batteryPowerW).replace(',', ' ')} W"
    } else "— W"

    val healthLabel = when {
        t == null -> "Sin datos"
        t.batteryTempC > 45 -> "Atención"
        t.batterySocPercent > 20 -> "Excelente"
        else -> "Carga baja"
    }

    val healthFraction = when {
        t == null -> 0f
        t.batteryTempC > 45 -> 0.6f
        else -> 0.94f
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BatteryChargingFull,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Batería",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                if (uiState.demoPreviewEnabled) {
                    Text(
                        text = "MODO DEMO",
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SolarGold.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = EmeraldGlow.copy(alpha = 0.55f),
                tintColor = EmeraldGlow,
                cornerRadius = 30.dp,
                contentPadding = 12.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BatteryCircularGauge(
                        percent = t?.batterySocPercent ?: 0,
                        statusLabel = when {
                            t == null -> "Sin conexión"
                            t.isCharging -> "Cargando"
                            else -> "Descargando"
                        },
                        isOnline = isOnline,
                        isCharging = t?.isCharging == true
                    )
                }
            }
        }

        item {
            BatteryDetailCard(
                icon = Icons.Filled.Schedule,
                iconTint = MaterialTheme.colorScheme.onSurface,
                label = "Autonomía estimada",
                value = autonomyText
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BatteryCompactStatCard(
                    icon = Icons.Filled.Bolt,
                    iconTint = GridBlue,
                    label = "Voltaje",
                    value = if (t != null) "${formatDecimalEs(t.batteryVoltageV)} V" else "— V",
                    modifier = Modifier.weight(1f)
                )
                BatteryCompactStatCard(
                    icon = Icons.Filled.DeviceThermostat,
                    iconTint = TempOrange,
                    label = "Temperatura",
                    value = if (t != null) "${t.batteryTempC} °C" else "— °C",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            BatteryDetailCard(
                icon = Icons.Filled.Power,
                iconTint = SelfEcoGreen,
                label = "Potencia de carga",
                value = chargePowerText,
                accentValue = if (t != null) SelfEcoGreen else null
            )
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                tintColor = EmeraldGlow,
                borderColor = EmeraldGlow.copy(alpha = 0.35f)
            ) {
                Text(
                    text = "Estado de la batería",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(healthFraction)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFF0284C7), EmeraldGlow, Color(0xFF67E8F9)))
                                )
                        )
                    }
                    Text(
                        text = healthLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (t != null) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("battery_open_devices"),
                borderColor = EmeraldGlow.copy(alpha = 0.55f),
                tintColor = EmeraldGlow,
                cornerRadius = 24.dp,
                onClick = onOpenDevices
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EmeraldGlow.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Router,
                            contentDescription = "Dispositivos",
                            tint = EmeraldGlow,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ver todos los dispositivos",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Inversor DTU WBS1-V001, paneles, batería y red",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryDetailCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    accentValue: Color? = null
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        tintColor = accentValue ?: iconTint
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    color = accentValue ?: MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun BatteryCompactStatCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        tintColor = iconTint,
        borderColor = iconTint.copy(alpha = 0.55f)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}
