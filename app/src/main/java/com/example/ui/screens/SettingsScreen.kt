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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ConnectionState
import com.example.data.model.ThemeMode
import com.example.data.model.WorkMode
import com.example.ui.MainUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.BatteryEmeraldBottom
import com.example.ui.theme.BatteryEmeraldTop
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.LocalMyHomeColors
import com.example.ui.theme.SolarGold
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onSelectWorkMode: (WorkMode) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectRegion: (String) -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onOpenSync: () -> Unit,
    onOpenChargeParams: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenAbout: () -> Unit,
    onCalibrate: () -> Unit,
    onResetData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalMyHomeColors.current
    var showWorkModeDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val (connLabel, connColor) = when (uiState.connectionState) {
        ConnectionState.ONLINE -> "En línea" to EmeraldGlow
        ConnectionState.DEMO_PREVIEW -> "Modo Demo" to WarningAmber
        ConnectionState.CONNECTING -> "Sincronizando" to GridBlue
        ConnectionState.ERROR -> "Error" to CriticalRed
        ConnectionState.DISCONNECTED -> "Sin vincular" to MaterialTheme.colorScheme.onSurfaceVariant
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Compact hardware status header for DTU WBS1-V001
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                borderColor = connColor.copy(alpha = 0.55f),
                tintColor = connColor,
                onClick = onOpenSync
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(connColor.copy(alpha = 0.16f))
                            .border(1.dp, connColor.copy(alpha = 0.4f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Router, null, tint = connColor, modifier = Modifier.size(23.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.dtuConfig.dtuModel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.dtuConfig.protocol.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = connColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, connColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(connColor))
                            Text(
                                text = connLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = connColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Featured frosted glass Work Mode card with specular glow
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_work_mode_card"),
                borderColor = EmeraldGlow.copy(alpha = 0.72f),
                tintColor = EmeraldGlow,
                cornerRadius = 26.dp,
                contentPadding = 18.dp,
                onClick = { showWorkModeDialog = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(SolarGold.copy(alpha = 0.30f), SolarGold.copy(alpha = 0.10f))
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(Color.White.copy(alpha = if (ext.isDark) 0.55f else 0.9f), SolarGold.copy(alpha = 0.6f))
                                ),
                                RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = null,
                            tint = SolarGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modo de trabajo",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                        )
                        Text(
                            text = uiState.workMode.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.workMode.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGlow
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // System configuration group
        item {
            Text(
                text = "Configuración del sistema",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp
            ) {
                SettingsRowItem(
                    icon = Icons.Filled.Router,
                    iconTint = EmeraldGlow,
                    title = "Sincronizar equipo DTU WBS1-V001",
                    subtitle = if (uiState.dtuConfig.isConfigured) {
                        when (uiState.dtuConfig.protocol) {
                            com.example.data.model.SyncProtocol.BLUETOOTH_BLE ->
                                "BLE: ${uiState.dtuConfig.bleDeviceName.ifBlank { uiState.dtuConfig.bleMacAddress }}"
                            com.example.data.model.SyncProtocol.HTTP_JSON_API -> uiState.dtuConfig.httpUrl
                            else -> uiState.dtuConfig.host
                        }
                    } else "Bluetooth sin internet, LAN y QR",
                    testTag = "settings_sync_dtu",
                    onClick = onOpenSync
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.Tune,
                    iconTint = GridBlue,
                    title = "Parámetros de carga",
                    subtitle = "${uiState.chargeParameters.maxChargeCurrentA} A · ${uiState.chargeParameters.currencySymbol}${uiState.chargeParameters.energyTariffPerKwh}/kWh",
                    onClick = onOpenChargeParams
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.ElectricalServices,
                    iconTint = GridBlue,
                    title = "Red y alimentación",
                    subtitle = "Dispositivos e inversores",
                    onClick = onOpenDevices
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.Notifications,
                    iconTint = EmeraldGlow,
                    title = "Notificaciones push",
                    subtitle = if (uiState.alertSettings.pushEnabled) "Activas · Umbral ${uiState.alertSettings.lowBatteryThreshold}%" else "Pausadas",
                    testTag = "settings_notifications",
                    onClick = onOpenNotifications
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.Language,
                    iconTint = GridBlue,
                    title = "Idioma y región",
                    subtitle = uiState.regionLabel,
                    onClick = { showRegionDialog = true }
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.DarkMode,
                    iconTint = GridBlue,
                    title = "Tema visual",
                    subtitle = uiState.themeMode.label,
                    testTag = "settings_theme",
                    onClick = { showThemeDialog = true }
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.Info,
                    iconTint = GridBlue,
                    title = "Acerca de MY HOME",
                    subtitle = "Versión 1.0.0",
                    onClick = onOpenAbout
                )
            }
        }

        // Vista previa toggle
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                borderColor = if (uiState.demoPreviewEnabled) WarningAmber.copy(alpha = 0.5f) else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vista previa (Modo demo)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Muestra datos ilustrativos mientras conectas tu inversor físico.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = uiState.demoPreviewEnabled,
                        onCheckedChange = onToggleDemo,
                        modifier = Modifier.testTag("settings_demo_switch")
                    )
                }
            }
        }

        // Tools section
        item {
            Text(
                text = "Herramientas",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                SettingsRowItem(
                    icon = Icons.Filled.Build,
                    iconTint = GridBlue,
                    title = "Calibrar sensores",
                    subtitle = "Ejecuta lectura de verificación",
                    onClick = onCalibrate
                )
                SettingsDivider()
                SettingsRowItem(
                    icon = Icons.Filled.Refresh,
                    iconTint = CriticalRed,
                    title = "Restablecer datos",
                    subtitle = "Borra historial local y ajustes",
                    onClick = { showResetDialog = true }
                )
            }
        }
    }

    if (showWorkModeDialog) {
        AlertDialog(
            onDismissRequest = { showWorkModeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Modo de trabajo", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    WorkMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectWorkMode(mode)
                                    showWorkModeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.workMode == mode,
                                onClick = {
                                    onSelectWorkMode(mode)
                                    showWorkModeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(mode.label, fontWeight = FontWeight.SemiBold)
                                Text(mode.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWorkModeDialog = false }) { Text("Cerrar", color = EmeraldGlow) }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Tema visual", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.themeMode == mode,
                                onClick = {
                                    onSelectThemeMode(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode.label, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Cerrar", color = EmeraldGlow) }
            }
        )
    }

    if (showRegionDialog) {
        val options = listOf("Español (Latam / ES)", "Español (México)", "Español (España)", "Español (Colombia)")
        AlertDialog(
            onDismissRequest = { showRegionDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Idioma y región", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    options.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectRegion(opt)
                                    showRegionDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.regionLabel == opt,
                                onClick = {
                                    onSelectRegion(opt)
                                    showRegionDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(opt)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRegionDialog = false }) { Text("Cerrar", color = EmeraldGlow) }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restablecer datos", fontWeight = FontWeight.Bold) },
            text = { Text("Se eliminará el historial local, alertas y la configuración del DTU WBS1-V001 guardada en este dispositivo.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetData()
                    showResetDialog = false
                }) { Text("Restablecer", color = CriticalRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconTint.copy(alpha = 0.14f))
                .border(1.dp, iconTint.copy(alpha = 0.3f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
        modifier = Modifier.padding(start = 50.dp)
    )
}
