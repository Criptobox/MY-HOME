package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TimeRange
import com.example.ui.MainUiState
import com.example.ui.components.AnimatedEnergyFlowCard
import com.example.ui.components.ChartLegendDot
import com.example.ui.components.DualAreaEnergyChart
import com.example.ui.components.GlassCard
import com.example.ui.components.SegmentedEmeraldTabs
import com.example.ui.theme.ConsumptionViolet
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.SelfEcoGreen
import com.example.ui.theme.SolarGold

@Composable
fun EnergyScreen(
    uiState: MainUiState,
    onSelectRange: (TimeRange) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSync: () -> Unit,
    onEnableDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = uiState.telemetry

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Energía",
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
            AnimatedEnergyFlowCard(telemetry = t)
        }

        item {
            SegmentedEmeraldTabs(
                items = TimeRange.entries,
                selected = uiState.selectedTimeRange,
                labelProvider = { it.label },
                onSelect = onSelectRange
            )
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                borderColor = EmeraldGlow.copy(alpha = 0.38f),
                tintColor = EmeraldGlow
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Producción vs Consumo",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (uiState.energySeries.isNotEmpty()) {
                        Text(
                            text = "Toca la curva",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendDot(color = EmeraldGlow, label = "Generado")
                    ChartLegendDot(color = GridBlue, label = "Consumido")
                }
                Spacer(modifier = Modifier.height(14.dp))

                if (uiState.energySeries.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Sin lecturas registradas todavía",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Conecta tu DTU WBS1-V001 o activa la vista previa para visualizar curvas en tiempo real.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onOpenSync,
                                border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.6f))
                            ) {
                                Text("Conectar DTU", color = EmeraldGlow)
                            }
                            OutlinedButton(onClick = onEnableDemo) {
                                Text("Vista previa", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                } else {
                    DualAreaEnergyChart(points = uiState.energySeries)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Text(
                    text = "Resumen de hoy",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                SummaryMetricRow(
                    icon = Icons.Filled.WbSunny,
                    iconColor = SolarGold,
                    label = "Generado",
                    value = if (t != null) "${formatDecimalEs(t.generatedTodayKwh)} kWh" else "— kWh"
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                SummaryMetricRow(
                    icon = Icons.Filled.Home,
                    iconColor = ConsumptionViolet,
                    label = "Consumido",
                    value = if (t != null) "${formatDecimalEs(t.consumedTodayKwh)} kWh" else "— kWh"
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                SummaryMetricRow(
                    icon = Icons.Filled.ElectricalServices,
                    iconColor = GridBlue,
                    label = "De la red",
                    value = if (t != null) "${formatDecimalEs(t.gridImportTodayKwh)} kWh" else "— kWh"
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                SummaryMetricRow(
                    icon = Icons.Filled.Eco,
                    iconColor = SelfEcoGreen,
                    label = "Autoconsumo",
                    value = if (t != null) "${t.selfConsumptionPercent}%" else "—%"
                )
            }
        }

        // Quick access rows to Historial & Estadísticas
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickEnergyShortcutCard(
                    title = "Historial",
                    subtitle = "Barras por día y mes",
                    icon = Icons.Filled.CalendarMonth,
                    accent = EmeraldGlow,
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f).testTag("energy_open_history")
                )
                QuickEnergyShortcutCard(
                    title = "Estadísticas",
                    subtitle = "Ahorro estimado",
                    icon = Icons.Filled.Insights,
                    accent = GridBlue,
                    onClick = onOpenStats,
                    modifier = Modifier.weight(1f).testTag("energy_open_stats")
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricRow(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun QuickEnergyShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        borderColor = accent.copy(alpha = 0.55f),
        tintColor = accent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
