package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HistoryRange
import com.example.ui.MainUiState
import com.example.ui.components.ChartLegendDot
import com.example.ui.components.GlassCard
import com.example.ui.components.PairedBarEnergyChart
import com.example.ui.components.SegmentedEmeraldTabs
import com.example.ui.theme.ConsumptionViolet
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.SelfEcoGreen
import com.example.ui.theme.SolarGold
import java.util.Locale

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSelectRange: (HistoryRange) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalGen = uiState.historySeries.sumOf { it.generated.toDouble() }.toFloat()
    val totalCons = uiState.historySeries.sumOf { it.consumed.toDouble() }.toFloat()
    val estSavings = totalGen * uiState.chargeParameters.energyTariffPerKwh
    val currency = uiState.chargeParameters.currencySymbol

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Historial",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            SegmentedEmeraldTabs(
                items = HistoryRange.entries,
                selected = uiState.selectedHistoryRange,
                labelProvider = { it.label },
                onSelect = onSelectRange
            )
        }

        // Compact 3-column KPI strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HistoryMiniKpi("Generado", "${formatDecimalEs(totalGen)} kWh", SolarGold, Modifier.weight(1f))
                HistoryMiniKpi("Consumido", "${formatDecimalEs(totalCons)} kWh", ConsumptionViolet, Modifier.weight(1f))
                HistoryMiniKpi("Ahorro", "$currency ${String.format(Locale("es"), "%.0f", estSavings)}", EmeraldGlow, Modifier.weight(1f))
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Text(
                    text = "Consumo y generación",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    ChartLegendDot(color = EmeraldGlow, label = "Generado")
                    ChartLegendDot(color = GridBlue, label = "Consumido")
                }
                Spacer(modifier = Modifier.height(14.dp))
                if (uiState.historySeries.isEmpty()) {
                    Text(
                        text = "Aún no hay registros históricos almacenados en este dispositivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                } else {
                    PairedBarEnergyChart(points = uiState.historySeries)
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Text(
                    text = "Detalle acumulado",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WbSunny, null, tint = SolarGold, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Generado total", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    Text("${formatDecimalEs(totalGen)} kWh", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Home, null, tint = ConsumptionViolet, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Consumido total", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    Text("${formatDecimalEs(totalCons)} kWh", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Eco, null, tint = SelfEcoGreen, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Ahorro estimado", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "$currency ${String.format(Locale("es"), "%.2f", estSavings)}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldGlow
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryMiniKpi(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        borderColor = accent.copy(alpha = 0.4f)
    ) {
        Box(
            modifier = Modifier
                .width(22.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(accent)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
