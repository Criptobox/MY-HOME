package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.SelfEcoGreen
import com.example.ui.theme.SolarGold
import java.util.Locale

@Composable
fun DevicesScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenEnergy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = uiState.telemetry
    val isInPreview = LocalInspectionMode.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("devices_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Router,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Dispositivos",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 1. Hybrid Inverter DTU WBS1-V001
        item {
            DeviceAssetCard(
                imageRes = R.drawable.img_device_inverter,
                isPreview = isInPreview,
                title = uiState.dtuConfig.deviceName,
                metric = uiState.dtuConfig.dtuModel,
                subtitle = if (t != null) {
                    if (t.isDemoData) "Vista previa · ${t.inverterTempC} °C" else "En línea · ${t.inverterTempC} °C"
                } else "Sin conexión",
                accentColor = EmeraldGlow,
                statusDotColor = if (t != null) EmeraldGlow else CriticalRed,
                onClick = onOpenSync
            )
        }

        // 2. Solar panels
        item {
            DeviceAssetCard(
                imageRes = R.drawable.img_device_solar_panel,
                isPreview = isInPreview,
                title = "Paneles solares",
                metric = if (t != null) "${String.format(Locale("es"), "%,d", t.pvPowerW).replace(',', ' ')} W" else "— W",
                subtitle = if (t != null) "${formatDecimalEs(t.pvVoltageV)} V · ${formatDecimalEs(t.pvCurrentA)} A" else "Sin lectura fotovoltaica",
                accentColor = SolarGold,
                statusDotColor = if (t != null && t.pvPowerW > 0) SolarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onOpenEnergy
            )
        }

        // 3. Battery bank
        item {
            DeviceAssetCard(
                imageRes = R.drawable.img_device_battery,
                isPreview = isInPreview,
                title = "Batería",
                metric = if (t != null) "${formatDecimalEs(t.batteryVoltageV)} V" else "— V",
                subtitle = if (t != null) "${t.batterySocPercent}% · ${t.batteryTempC} °C" else "Sin lectura de batería",
                accentColor = SelfEcoGreen,
                statusDotColor = if (t != null) SelfEcoGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onOpenBattery
            )
        }

        // 4. Utility Grid
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                borderColor = GridBlue.copy(alpha = 0.55f),
                tintColor = GridBlue,
                onClick = onOpenEnergy
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(GridBlue.copy(alpha = 0.25f), GridBlue.copy(alpha = 0.08f))
                                )
                            )
                            .border(1.dp, GridBlue.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ElectricalServices,
                            contentDescription = "Red eléctrica",
                            tint = GridBlue,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Red eléctrica",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (t != null) "${t.gridPowerW} W" else "— W",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        val gridColor = if (t?.gridOnline == true) EmeraldGlow else CriticalRed
                        Surface(
                            shape = CircleShape,
                            color = gridColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, gridColor.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(gridColor))
                                Text(
                                    text = when {
                                        t == null -> "Sin lectura"
                                        t.gridOnline -> "Conectada · ${formatDecimalEs(t.gridVoltageV)} V"
                                        else -> "Sin conexión"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gridColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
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
private fun DeviceAssetCard(
    imageRes: Int,
    isPreview: Boolean,
    title: String,
    metric: String,
    subtitle: String,
    accentColor: Color,
    statusDotColor: Color,
    onClick: () -> Unit
) {
    val placeholder = if (isPreview) painterResource(imageRes) else null
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        borderColor = accentColor.copy(alpha = 0.55f),
        tintColor = accentColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = imageRes,
                contentDescription = title,
                placeholder = placeholder,
                error = placeholder,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = metric,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = CircleShape,
                    color = statusDotColor.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, statusDotColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusDotColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
