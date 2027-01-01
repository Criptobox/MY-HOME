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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.ReportExporter
import com.example.data.model.StatsRange
import com.example.ui.MainUiState
import com.example.ui.components.DualAreaEnergyChart
import com.example.ui.components.GlassCard
import com.example.ui.components.SegmentedEmeraldTabs
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.SelfEcoGreen
import com.example.ui.theme.SolarGold
import java.util.Locale

@Composable
fun StatisticsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSelectRange: (StatsRange) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestEnergy = uiState.statsSeries.lastOrNull()?.generated ?: 0f
    val totalEnergy = uiState.statsSeries.sumOf { it.generated.toDouble() }.toFloat()
    val estSavings = latestEnergy * uiState.chargeParameters.energyTariffPerKwh
    val co2SavedKg = ReportExporter.calculateCo2SavedKg(totalEnergy)
    val eqTrees = ReportExporter.calculateEquivalentTrees(co2SavedKg)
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
                IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Insights,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Estadísticas",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            SegmentedEmeraldTabs(
                items = StatsRange.entries,
                selected = uiState.selectedStatsRange,
                labelProvider = { it.label },
                onSelect = onSelectRange
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                Text(
                    text = if (uiState.selectedStatsRange == StatsRange.MONTHLY) "Energía del mes" else "Energía del año",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (uiState.statsSeries.isNotEmpty()) "${formatDecimalEs(latestEnergy)} kWh" else "— kWh",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    if (uiState.statsSeries.size >= 2) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Icon(Icons.Filled.ArrowUpward, null, tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                        Text("12%", color = EmeraldGlow, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                if (uiState.statsSeries.isEmpty()) {
                    Text(
                        text = "Conecta tu DTU WBS1-V001 para acumular estadísticas de generación.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    DualAreaEnergyChart(points = uiState.statsSeries, showConsumed = false)
                }
            }
        }

        // Savings + CO2 Impact
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Text(
                    text = "Ahorro estimado",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(SolarGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Savings,
                            contentDescription = "Ahorro",
                            tint = SolarGold,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (uiState.statsSeries.isNotEmpty()) {
                            "$currency ${String.format(Locale("es"), "%.2f", estSavings)}"
                        } else "$currency —",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                borderColor = SelfEcoGreen.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SelfEcoGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Eco,
                            contentDescription = "CO₂ evitado",
                            tint = SelfEcoGreen,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CO₂ evitado acumulado",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (uiState.statsSeries.isNotEmpty()) {
                                "${String.format(Locale("es"), "%.1f", co2SavedKg)} kg CO₂"
                            } else "— kg CO₂",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SelfEcoGreen,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.statsSeries.isNotEmpty()) {
                            Text(
                                text = "Equivalente a ~${String.format(Locale("es"), "%.1f", eqTrees)} árboles/año",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Export PDF & CSV Report buttons
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                Text(
                    text = "Exportar reportes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Genera y comparte tu balance solar con ahorro y CO₂ evitado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (uiState.statsSeries.isEmpty()) {
                                onToast("No hay datos para exportar aún")
                                return@Button
                            }
                            val ok = ReportExporter.exportAndSharePdf(
                                context = context,
                                periodLabel = uiState.selectedStatsRange.label,
                                dtuModel = uiState.dtuConfig.dtuModel,
                                points = uiState.statsSeries,
                                tariffPerKwh = uiState.chargeParameters.energyTariffPerKwh,
                                currency = currency,
                                isDemoData = uiState.demoPreviewEnabled
                            )
                            if (!ok) onToast("Error al generar PDF")
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("stats_export_pdf_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (uiState.statsSeries.isEmpty()) {
                                onToast("No hay datos para exportar aún")
                                return@OutlinedButton
                            }
                            val ok = ReportExporter.exportAndShareCsv(
                                context = context,
                                periodLabel = uiState.selectedStatsRange.label,
                                points = uiState.statsSeries,
                                tariffPerKwh = uiState.chargeParameters.energyTariffPerKwh,
                                currency = currency
                            )
                            if (!ok) onToast("Error al generar CSV")
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("stats_export_csv_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Filled.TableChart, null, tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV", color = EmeraldGlow, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = EmeraldGlow.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldGlow,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = if (uiState.telemetry != null) {
                            "Tu sistema está funcionando de forma óptima."
                        } else {
                            "Vincula tu equipo para monitorear el rendimiento óptimo."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
