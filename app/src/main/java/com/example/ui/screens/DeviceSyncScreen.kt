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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ConnectionState
import com.example.data.model.DtuConnectionConfig
import com.example.data.model.RegisterPreset
import com.example.data.model.SyncProtocol
import com.example.ui.MainUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GridBlue
import com.example.ui.theme.WarningAmber
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
fun DeviceSyncScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSaveConfig: (DtuConnectionConfig) -> Unit,
    onTestAndSync: (DtuConnectionConfig) -> Unit,
    onToggleDemo: (Boolean) -> Unit,
    onStartLanScan: () -> Unit,
    onSendRemoteModbus: (Int, Int, String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initial = uiState.dtuConfig
    var deviceName by remember(initial) { mutableStateOf(initial.deviceName) }
    var protocol by remember(initial) { mutableStateOf(initial.protocol) }
    var preset by remember(initial) { mutableStateOf(initial.registerPreset) }
    var host by remember(initial) { mutableStateOf(initial.host) }
    var portText by remember(initial) { mutableStateOf(initial.port.toString()) }
    var slaveIdText by remember(initial) { mutableStateOf(initial.slaveId.toString()) }
    var startAddrText by remember(initial) { mutableStateOf("0x${initial.customStartAddress.toString(16).uppercase()}") }
    var httpUrl by remember(initial) { mutableStateOf(initial.httpUrl) }
    var apiToken by remember(initial) { mutableStateOf(initial.apiToken) }
    var intervalText by remember(initial) { mutableStateOf(initial.pollIntervalSeconds.toString()) }
    var autoSync by remember(initial) { mutableStateOf(initial.autoSyncEnabled) }

    var pendingCommand by remember { mutableStateOf<Triple<Int, Int, String>?>(null) }
    var remoteRegText by remember { mutableStateOf("0xE204") }
    var remoteValText by remember { mutableStateOf("2") }

    fun launchQrScanner() {
        runCatching {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_CODE_128)
                .build()
            val scanner = GmsBarcodeScanning.getClient(context, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val raw = barcode.rawValue?.trim().orEmpty()
                    if (raw.isEmpty()) {
                        onToast("Código QR vacío")
                    } else if (raw.startsWith("http://") || raw.startsWith("https://")) {
                        protocol = SyncProtocol.HTTP_JSON_API
                        httpUrl = raw
                        onToast("URL detectada desde QR")
                    } else if (raw.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?$"))) {
                        val parts = raw.split(":")
                        host = parts[0]
                        if (parts.size == 2) portText = parts[1]
                        onToast("IP detectada desde QR: $host")
                    } else {
                        deviceName = "DTU ${raw.take(18)}"
                        onToast("ID/Serial leído: ${raw.take(28)}")
                    }
                }
                .addOnFailureListener {
                    onToast("Escáner QR no disponible en este dispositivo")
                }
        }.onFailure {
            onToast("Escáner QR no disponible en este dispositivo")
        }
    }

    fun buildConfig(): DtuConnectionConfig {
        val parsedAddr = startAddrText.trim().removePrefix("0x").removePrefix("0X")
            .toIntOrNull(16) ?: initial.customStartAddress
        return DtuConnectionConfig(
            deviceName = deviceName.trim().ifEmpty { "Inversor Híbrido" },
            dtuModel = "DTU WBS1-V001",
            protocol = protocol,
            registerPreset = preset,
            host = host.trim(),
            port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: protocol.defaultPort,
            slaveId = slaveIdText.toIntOrNull()?.coerceIn(1, 247) ?: 1,
            customStartAddress = parsedAddr,
            httpUrl = httpUrl.trim(),
            apiToken = apiToken.trim(),
            pollIntervalSeconds = intervalText.toIntOrNull()?.coerceIn(5, 300) ?: 15,
            autoSyncEnabled = autoSync
        )
    }

    val previewInverter = if (LocalInspectionMode.current) painterResource(R.drawable.img_device_inverter) else null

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("sync_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Sincronizar Equipo",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Hybrid Inverter Wi-Fi DTU WBS1-V001",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldGlow
                    )
                }
            }
        }

        // Device identification header matching user's photo
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = EmeraldGlow.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_device_inverter,
                        contentDescription = "Inversor híbrido con módulo Wi-Fi DTU WBS1-V001",
                        placeholder = previewInverter,
                        error = previewInverter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "DTU WBS1-V001",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Interfaz ① • Puerto RJ-45 COMM • Guía V2.0.1",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val dotColor = when (uiState.connectionState) {
                                ConnectionState.ONLINE -> EmeraldGlow
                                ConnectionState.DEMO_PREVIEW -> WarningAmber
                                ConnectionState.ERROR -> CriticalRed
                                ConnectionState.CONNECTING -> GridBlue
                                ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = uiState.lastSyncMessage ?: when (uiState.connectionState) {
                                    ConnectionState.ONLINE -> "En línea"
                                    ConnectionState.DEMO_PREVIEW -> "Vista previa activa (demo)"
                                    else -> "Listo para vincular en tu red local"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = dotColor
                            )
                        }
                    }
                }
            }
        }

        // Quick Auto-Discovery Tools: LAN Scanner + QR Scanner
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = GridBlue.copy(alpha = 0.4f)
            ) {
                Text(
                    text = "Detección rápida",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartLanScan,
                        enabled = !uiState.isScanningLan,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("sync_scan_lan_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GridBlue,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Filled.Radar, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isScanningLan) "Buscando..." else "Escanear LAN", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = ::launchQrScanner,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("sync_scan_qr_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, null, tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Escanear QR", color = EmeraldGlow, maxLines = 1)
                    }
                }

                if (uiState.isScanningLan) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { uiState.lanScanProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                        color = GridBlue
                    )
                    Text(
                        text = "Explorando puertos 502 / 8899 / 80 en tu red Wi-Fi (${(uiState.lanScanProgress * 100).toInt()}%)...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (uiState.discoveredDevices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Equipos detectados (toca para usar):",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldGlow
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    uiState.discoveredDevices.forEach { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldGlow.copy(alpha = 0.1f))
                                .border(1.dp, EmeraldGlow.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clickable {
                                    protocol = dev.protocol
                                    if (dev.protocol == SyncProtocol.HTTP_JSON_API) {
                                        httpUrl = "http://${dev.host}/status"
                                    } else {
                                        host = dev.host
                                        portText = dev.port.toString()
                                    }
                                    onToast("Seleccionado ${dev.host}:${dev.port}")
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${dev.host}:${dev.port}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${dev.protocol.label} • ${dev.latencyMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("Usar", color = EmeraldGlow, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Honest hardware protocol notice
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = WarningAmber.copy(alpha = 0.45f)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Nota importante sobre DTU WBS1-V001",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "El firmware de fábrica (app HY POWER) envía datos cifrados a su nube propietaria. Para sincronizar localmente usa tu pasarela RS485→WiFi/Ethernet (Modbus TCP 502 / TCP 8899) o un puente local HTTP/ESPHome.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Protocol selector
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Protocolo de conexión",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                SyncProtocol.entries.forEach { option ->
                    val selected = protocol == option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) EmeraldGlow.copy(alpha = 0.1f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) EmeraldGlow.copy(alpha = 0.5f) else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                protocol = option
                                portText = option.defaultPort.toString()
                            }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                protocol = option
                                portText = option.defaultPort.toString()
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Connection fields
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Parámetros de red",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = { Text("Nombre del equipo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (protocol == SyncProtocol.HTTP_JSON_API) {
                    OutlinedTextField(
                        value = httpUrl,
                        onValueChange = { httpUrl = it },
                        label = { Text("URL API local (ej. http://192.168.1.50/status)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sync_http_url_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = apiToken,
                        onValueChange = { apiToken = it },
                        label = { Text("Token Bearer (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("IP local") },
                            singleLine = true,
                            modifier = Modifier.weight(1.7f).testTag("sync_host_input")
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit) },
                            label = { Text("Puerto") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f).testTag("sync_port_input")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = slaveIdText,
                            onValueChange = { slaveIdText = it.filter(Char::isDigit) },
                            label = { Text("ID Esclavo") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = intervalText,
                            onValueChange = { intervalText = it.filter(Char::isDigit) },
                            label = { Text("Intervalo (seg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Mapa de registros Modbus",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    RegisterPreset.entries.forEach { rp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { preset = rp }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = preset == rp, onClick = { preset = rp })
                            Text(rp.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (preset == RegisterPreset.CUSTOM) {
                        OutlinedTextField(
                            value = startAddrText,
                            onValueChange = { startAddrText = it },
                            label = { Text("Dirección inicial HEX (ej. 0x0100)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sincronización automática",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Monitorea y envía alertas push en segundo plano",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoSync,
                        onCheckedChange = { autoSync = it },
                        modifier = Modifier.testTag("sync_auto_switch")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        val cfg = buildConfig()
                        onSaveConfig(cfg)
                        onTestAndSync(cfg)
                    },
                    enabled = !uiState.isSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sync_test_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Conectando con equipo...")
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Guardar y probar conexión", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onSaveConfig(buildConfig()) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text("Solo guardar configuración", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // Remote Modbus FC 0x06 Control Panel
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = EmeraldGlow.copy(alpha = 0.4f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Tune, null, tint = EmeraldGlow, modifier = Modifier.size(22.dp))
                    Text(
                        text = "Control remoto Modbus (FC 0x06)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Envía comandos de escritura de registro directo a tu pasarela Modbus TCP / 8899.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pendingCommand = Triple(0xE204, 2, "Prioridad Solar") },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Solar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { pendingCommand = Triple(0xE204, 1, "Prioridad Híbrida") },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Híbrido", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { pendingCommand = Triple(0xE204, 0, "Prioridad Red") },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Red", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = remoteRegText,
                        onValueChange = { remoteRegText = it },
                        label = { Text("Registro HEX") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = remoteValText,
                        onValueChange = { remoteValText = it.filter(Char::isDigit) },
                        label = { Text("Valor") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val reg = remoteRegText.trim().removePrefix("0x").removePrefix("0X").toIntOrNull(16)
                        val v = remoteValText.toIntOrNull()
                        if (reg == null || v == null) {
                            onToast("Ingresa un registro HEX y valor numérico válidos")
                        } else {
                            pendingCommand = Triple(reg, v, "Escritura 0x${reg.toString(16).uppercase()}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sync_remote_write_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Enviar comando Modbus")
                }
            }
        }

        // Physical LED diagnostic reference from the user's manual photo
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Indicadores LED del DTU WBS1-V001",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                LedGuideRow(
                    icon = Icons.Filled.CheckCircle,
                    color = EmeraldGlow,
                    title = "Energía (☀ / ⚠) fijo",
                    desc = "Inversor encendido correctamente y alimentando el DTU."
                )
                Spacer(modifier = Modifier.height(8.dp))
                LedGuideRow(
                    icon = Icons.Filled.Wifi,
                    color = GridBlue,
                    title = "Wi-Fi (📶) encendido",
                    desc = "El módulo DTU inició y está conectado al router local."
                )
                Spacer(modifier = Modifier.height(8.dp))
                LedGuideRow(
                    icon = Icons.Filled.Cable,
                    color = WarningAmber,
                    title = "Comunicación (ψ) parpadeando",
                    desc = "Intercambio activo de datos por el puerto RJ-45 COMM."
                )
            }
        }

        // Optional demo toggle
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Usar vista previa ilustrativa",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Desactiva esto cuando tu equipo local responda.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.demoPreviewEnabled,
                        onCheckedChange = onToggleDemo
                    )
                }
            }
        }
    }

    pendingCommand?.let { (reg, value, label) ->
        AlertDialog(
            onDismissRequest = { pendingCommand = null },
            title = { Text("Confirmar escritura Modbus") },
            text = {
                Text(
                    "Se enviará función 0x06 al registro 0x${reg.toString(16).uppercase()} con valor $value ($label). Verifica el mapa de registros de tu inversor antes de continuar."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingCommand = null
                    onSendRemoteModbus(reg, value, label)
                }) { Text("Enviar", color = EmeraldGlow, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCommand = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun LedGuideRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    title: String,
    desc: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
