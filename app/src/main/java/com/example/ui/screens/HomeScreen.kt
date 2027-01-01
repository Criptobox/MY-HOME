package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ConnectionState
import com.example.ui.MainUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.MetricGlowCard
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.BatteryEmeraldBottom
import com.example.ui.theme.BatteryEmeraldTop
import com.example.ui.theme.ConsumptionViolet
import com.example.ui.theme.ConsumptionVioletBorder
import com.example.ui.theme.ConsumptionVioletDarkBottom
import com.example.ui.theme.ConsumptionVioletDarkTop
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.GridBlueBorder
import com.example.ui.theme.GridBlueDarkBottom
import com.example.ui.theme.GridBlueDarkTop
import com.example.ui.theme.LocalMyHomeColors
import com.example.ui.theme.SelfEcoBorder
import com.example.ui.theme.SelfEcoDarkBottom
import com.example.ui.theme.SelfEcoDarkTop
import com.example.ui.theme.SelfEcoGreen
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SolarGoldBorder
import com.example.ui.theme.SolarGoldDarkBottom
import com.example.ui.theme.SolarGoldDarkTop
import com.example.ui.theme.WarningAmber
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onOpenMenu: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenEnergy: () -> Unit,
    onOpenSync: () -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    val t = uiState.telemetry

    val (statusText, statusDotColor, shouldPulse) = when (uiState.connectionState) {
        ConnectionState.ONLINE -> Triple("Sistema en línea", EmeraldGlow, true)
        ConnectionState.DEMO_PREVIEW -> Triple("Vista previa • Modo demo", WarningAmber, true)
        ConnectionState.CONNECTING -> Triple("Sincronizando equipo...", GridBlue, true)
        ConnectionState.ERROR -> Triple("Error de conexión DTU", CriticalRed, false)
        ConnectionState.DISCONNECTED -> Triple("DTU WBS1-V001 sin vincular", WarningAmber, false)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (ext.isDark) Color(0xEC131E30) else Color(0xF5FFFFFF))
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (ext.isDark) 0.48f else 0.9f),
                                    Color.White.copy(alpha = if (ext.isDark) 0.12f else 0.4f)
                                )
                            ),
                            CircleShape
                        )
                        .clickable(onClick = onOpenMenu)
                        .testTag("home_menu_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Abrir menú",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    )
                                )
                            )
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "MY HOME logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "MY HOME",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Control inteligente",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (ext.isDark) Color(0xEC131E30) else Color(0xF5FFFFFF))
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (ext.isDark) 0.48f else 0.9f),
                                    Color.White.copy(alpha = if (ext.isDark) 0.12f else 0.4f)
                                )
                            ),
                            CircleShape
                        )
                        .clickable(onClick = onOpenAlerts)
                        .testTag("home_alerts_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Alertas",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                    if (uiState.unreadAlertCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(CriticalRed)
                                .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = uiState.unreadAlertCount.coerceAtMost(9).toString(),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            // Compact system status bar (replaces hero house photo to maximize above-the-fold data)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPillBadge(
                    text = statusText,
                    dotColor = statusDotColor,
                    pulseDot = shouldPulse,
                    onClick = onOpenSync,
                    modifier = Modifier.testTag("home_status_pill")
                )

                if (uiState.dtuConfig.isConfigured && !uiState.demoPreviewEnabled) {
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !uiState.isSyncing, onClick = onSyncNow),
                        shape = CircleShape,
                        color = if (ext.isDark) Color(0xF0111D30) else Color(0xF5FFFFFF),
                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.5f))
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = EmeraldGlow
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = "Sincronizar ahora",
                                    tint = EmeraldGlow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Honest connection CTA bar OR live energy flow telemetry strip
        if (uiState.connectionState == ConnectionState.DISCONNECTED ||
            uiState.connectionState == ConnectionState.ERROR
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenSync,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_connect_dtu_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Conectar DTU", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = { onToggleDemo(true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_preview_demo_button"),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Vista previa",
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        } else if (t != null) {
            item {
                // Sleek live power flow cockpit strip
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    cornerRadius = 22.dp,
                    borderColor = EmeraldGlow.copy(alpha = 0.45f),
                    tintColor = EmeraldGlow
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniFlowStat(Icons.Filled.WbSunny, SolarGold, "Solar", "${formatKw(t.pvPowerW)}")
                        FlowArrowDivider()
                        MiniFlowStat(Icons.Filled.Home, ConsumptionViolet, "Casa", "${formatKw(t.loadPowerW)}")
                        FlowArrowDivider()
                        MiniFlowStat(
                            Icons.Filled.BatteryChargingFull,
                            EmeraldGlow,
                            if (t.isCharging) "Carga" else "Batería",
                            "${formatKw(kotlin.math.abs(t.batteryPowerW))}"
                        )
                        FlowArrowDivider()
                        MiniFlowStat(
                            Icons.Filled.ElectricalServices,
                            GridBlue,
                            "Red",
                            if (t.gridOnline) formatKw(t.gridPowerW) else "Off"
                        )
                    }
                }
            }
        } else {
            item { Spacer(modifier = Modifier.height(14.dp)) }
        }

        // 2x2 Metric Grid with subtle badges
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricGlowCard(
                        title = "Generado hoy",
                        value = if (t != null) formatDecimalEs(t.generatedTodayKwh) else "—",
                        unit = "kWh",
                        subtitle = if (t != null) "${t.pvPowerW} W" else null,
                        icon = Icons.Filled.WbSunny,
                        accentColor = SolarGold,
                        gradientTop = SolarGoldDarkTop,
                        gradientBottom = SolarGoldDarkBottom,
                        borderColor = SolarGoldBorder,
                        modifier = Modifier.weight(1f).height(152.dp),
                        testTag = "card_generated_today",
                        onClick = onOpenEnergy
                    )
                    MetricGlowCard(
                        title = "Consumido hoy",
                        value = if (t != null) formatDecimalEs(t.consumedTodayKwh) else "—",
                        unit = "kWh",
                        subtitle = if (t != null) "${t.loadPowerW} W" else null,
                        icon = Icons.Filled.Home,
                        accentColor = ConsumptionViolet,
                        gradientTop = ConsumptionVioletDarkTop,
                        gradientBottom = ConsumptionVioletDarkBottom,
                        borderColor = ConsumptionVioletBorder,
                        modifier = Modifier.weight(1f).height(152.dp),
                        testTag = "card_consumed_today",
                        onClick = onOpenEnergy
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricGlowCard(
                        title = "Tomado de la red",
                        value = if (t != null) formatDecimalEs(t.gridImportTodayKwh) else "—",
                        unit = "kWh",
                        subtitle = if (t != null) {
                            if (t.gridOnline) "Activa" else "Offline"
                        } else null,
                        icon = Icons.Filled.ElectricalServices,
                        accentColor = GridBlue,
                        gradientTop = GridBlueDarkTop,
                        gradientBottom = GridBlueDarkBottom,
                        borderColor = GridBlueBorder,
                        modifier = Modifier.weight(1f).height(152.dp),
                        testTag = "card_grid_import",
                        onClick = onOpenEnergy
                    )
                    MetricGlowCard(
                        title = "Autoconsumo",
                        value = if (t != null) t.selfConsumptionPercent.toString() else "—",
                        unit = "%",
                        subtitle = when {
                            t == null -> null
                            t.selfConsumptionPercent >= 80 -> "Óptimo"
                            t.selfConsumptionPercent >= 50 -> "Alto"
                            else -> "Normal"
                        },
                        icon = Icons.Filled.Eco,
                        accentColor = SelfEcoGreen,
                        gradientTop = SelfEcoDarkTop,
                        gradientBottom = SelfEcoDarkBottom,
                        borderColor = SelfEcoBorder,
                        modifier = Modifier.weight(1f).height(152.dp),
                        testTag = "card_self_consumption",
                        onClick = onOpenEnergy
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }

        // Enhanced Frosted Glass Battery Hero Card with integrated SOC progress bar
        item {
            val battStatus = when {
                t == null -> "Sin conexión al equipo"
                t.isCharging -> "Cargando · +${String.format(Locale("es"), "%,d", t.batteryPowerW).replace(',', ' ')} W"
                else -> "Descargando · ${String.format(Locale("es"), "%,d", t.batteryPowerW).replace(',', ' ')} W"
            }

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("home_battery_card"),
                borderColor = EmeraldGlow.copy(alpha = 0.72f),
                tintColor = EmeraldGlow,
                cornerRadius = 28.dp,
                contentPadding = 18.dp,
                onClick = onOpenBattery
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        EmeraldGlow.copy(alpha = 0.34f),
                                        EmeraldGlow.copy(alpha = 0.10f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (ext.isDark) 0.58f else 0.9f),
                                        EmeraldGlow.copy(alpha = 0.55f)
                                    )
                                ),
                                RoundedCornerShape(18.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BatteryChargingFull,
                            contentDescription = "Batería",
                            tint = EmeraldGlow,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Batería",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (t != null) "${t.batterySocPercent}%" else "—%",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = 36.sp,
                                    lineHeight = 38.sp,
                                    letterSpacing = (-0.8).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            if (t != null) {
                                Text(
                                    text = "${formatDecimalEs(t.batteryVoltageV)} V",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldGlow,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(bottom = 6.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldGlow.copy(alpha = 0.18f))
                                        .border(0.8.dp, EmeraldGlow.copy(alpha = 0.45f), CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 2.5.dp)
                                )
                            }
                        }
                        Text(
                            text = battStatus,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (t != null) EmeraldGlow else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (ext.isDark) 0.08f else 0.55f))
                            .border(0.8.dp, Color.White.copy(alpha = if (ext.isDark) 0.22f else 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Ver batería",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (t != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = if (ext.isDark) 0.36f else 0.08f))
                            .border(0.8.dp, Color.White.copy(alpha = if (ext.isDark) 0.16f else 0.5f), CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((t.batterySocPercent / 100f).coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFF0284C7), EmeraldGlow, Color(0xFF67E8F9)))
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniFlowStat(
    icon: ImageVector,
    color: Color,
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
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

@Composable
private fun FlowArrowDivider() {
    Box(
        modifier = Modifier
            .width(12.dp)
            .height(2.dp)
            .clip(CircleShape)
            .background(EmeraldGlow.copy(alpha = 0.45f))
    )
}

private fun formatKw(watts: Int): String {
    return if (watts >= 1000) {
        "${String.format(Locale("es"), "%.1f", watts / 1000f)} kW"
    } else {
        "$watts W"
    }
}

fun formatDecimalEs(value: Float): String {
    return String.format(Locale("es"), "%.1f", value)
}
