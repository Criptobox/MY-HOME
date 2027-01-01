package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.bluetooth.BleCharacteristicInfo
import com.example.data.bluetooth.BleScannedDevice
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
    onStartBleScan: () -> Unit,
    onStopBleScan: () -> Unit,
    onConnectBle: (String, String) -> Unit,
    onDisconnectBle: () -> Unit,
    onSelectBleCharacteristic: (String, Boolean) -> Unit,
    onClearBleLog: () -> Unit,
    onSendBleRawHex: (String) -> Unit,
    onProbeBleHolding: (Int) -> Unit,
    onReadBleCharacteristic: (String) -> Unit,
    onAutoProbeBle: () -> Unit,
    onProbeInv8851: (Boolean) -> Unit,
    onToggleLivePolling: () -> Unit,
    onRefreshBleState: () -> Unit,
    bleRequiredPermissions: Array<String>,
    hasBlePermissions: () -> Boolean,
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
    var rawHexInput by remember { mutableStateOf("88 51 00 03 00 00 00 00 4D 08") }
    var gattPanelExpanded by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onRefreshBleState()
        onDispose {
            onStopBleScan()
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshBleState()
        val adp = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adp?.isEnabled == true && hasBlePermissions()) {
            onStartBleScan()
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onRefreshBleState()
        if (results.values.all { it }) {
            val adp = context.getSystemService(BluetoothManager::class.java)?.adapter
            if (adp == null) {
                onToast("Este dispositivo no tiene Bluetooth.")
            } else if (!adp.isEnabled) {
                runCatching { enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                    .onFailure { onToast("Activa el Bluetooth en Ajustes del teléfono.") }
            } else {
                onStartBleScan()
            }
        } else {
            onToast("Concede permisos de Bluetooth para buscar el DTU sin internet.")
        }
    }

    fun triggerBleScan() {
        onRefreshBleState()
        val adp = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adp == null) {
            onToast("Este dispositivo no tiene hardware Bluetooth.")
            return
        }
        if (!hasBlePermissions()) {
            blePermissionLauncher.launch(bleRequiredPermissions)
            return
        }
        if (!adp.isEnabled) {
            runCatching { enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                .onFailure { onToast("Activa el Bluetooth en Ajustes del teléfono.") }
            return
        }
        onStartBleScan()
    }

    fun copyDiagnosticLog() {
        val ble = uiState.bleStatus
        val text = buildString {
            appendLine("=== MY HOME • Diagnóstico BLE DTU WBS1-V001 ===")
            appendLine("Dispositivo: ${ble.connectedName.ifBlank { initial.bleDeviceName }} (${ble.connectedAddress.ifBlank { initial.bleMacAddress }})")
            appendLine("TX: ${ble.selectedWriteUuid}")
            appendLine("RX/Notify: ${ble.selectedNotifyUuid}")
            if (ble.characteristics.isNotEmpty()) {
                appendLine("--- Características GATT ---")
                ble.characteristics.forEach { c ->
                    val flags = buildList {
                        if (c.canRead) add("R")
                        if (c.canWrite) add("W")
                        if (c.canNotify) add("N")
                    }.joinToString("/")
                    appendLine("SVC ${c.serviceUuid} | CHR ${c.uuid} [$flags]")
                }
            }
            if (ble.packetLog.isNotEmpty()) {
                appendLine("--- Log HEX/ASCII ---")
                ble.packetLog.forEach { appendLine(it) }
            }
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("MY HOME BLE Log", text))
        onToast("Diagnóstico BLE y log copiados al portapapeles")
    }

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
            bleMacAddress = initial.bleMacAddress,
            bleDeviceName = initial.bleDeviceName,
            host = host.trim(),
            port = portText.toIntOrNull()?.coerceIn(1, 65535) ?: protocol.defaultPort,
            slaveId = slaveIdText.toIntOrNull()?.coerceIn(1, 247) ?: 1,
            customStartAddress = parsedAddr,
            httpUrl = httpUrl.trim(),
            apiToken = apiToken.trim(),
            pollIntervalSeconds = intervalText.toIntOrNull()?.coerceIn(2, 300) ?: 4,
            autoSyncEnabled = autoSync
        )
    }

    val previewInverter = if (LocalInspectionMode.current) painterResource(R.drawable.img_device_inverter) else null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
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
                borderColor = EmeraldGlow.copy(alpha = 0.58f),
                tintColor = EmeraldGlow,
                cornerRadius = 26.dp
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

        // Primary offline Bluetooth BLE card
        if (protocol == SyncProtocol.BLUETOOTH_BLE) {
            item {
                val ble = uiState.bleStatus
                val bleBadgeColor = when {
                    ble.isConnected -> EmeraldGlow
                    ble.isScanning -> GridBlue
                    !ble.isBluetoothEnabled -> WarningAmber
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val bleBadgeLabel = when {
                    ble.isConnected -> "Conectado"
                    ble.isScanning -> "Buscando..."
                    !ble.isBluetoothAvailable -> "No disponible"
                    !ble.isBluetoothEnabled -> "BT apagado"
                    else -> "Desconectado"
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (ble.isConnected) EmeraldGlow.copy(alpha = 0.7f) else GridBlue.copy(alpha = 0.55f),
                    tintColor = if (ble.isConnected) EmeraldGlow else GridBlue,
                    cornerRadius = 26.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                ble.isConnected -> Icons.Filled.BluetoothConnected
                                ble.isScanning -> Icons.Filled.BluetoothSearching
                                else -> Icons.Filled.Bluetooth
                            },
                            contentDescription = "Bluetooth BLE sin internet",
                            tint = bleBadgeColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bluetooth BLE (Sin internet)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ble.statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = bleBadgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, bleBadgeColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(bleBadgeColor)
                                )
                                Text(
                                    text = bleBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bleBadgeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (initial.bleMacAddress.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldGlow.copy(alpha = 0.08f))
                                .border(1.dp, EmeraldGlow.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Equipo guardado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldGlow
                                )
                                Text(
                                    text = "${initial.bleDeviceName.ifBlank { "DTU BLE" }} • ${initial.bleMacAddress}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (ble.isScanning) onStopBleScan() else triggerBleScan()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sync_ble_scan_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (ble.isScanning) WarningAmber else EmeraldGlow,
                            contentColor = Color(0xFF041724)
                        )
                    ) {
                        Icon(
                            imageVector = if (ble.isScanning) Icons.Filled.BluetoothSearching else Icons.Filled.Bluetooth,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (ble.isScanning) "Detener búsqueda" else "Buscar DTU por Bluetooth",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (ble.isConnected) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onTestAndSync(buildConfig()) },
                                enabled = !uiState.isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sync_ble_read_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GridBlue,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Leer datos", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onDisconnectBle,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("sync_ble_disconnect_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CriticalRed.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = "Desconectar", tint = CriticalRed, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salir", color = CriticalRed)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onToggleLivePolling,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sync_ble_polling_toggle"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.isLivePolling) EmeraldGlow.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (uiState.isLivePolling) EmeraldGlow else WarningAmber)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isLivePolling) {
                                    "Polling 0x8851 activo (cada ${initial.pollIntervalSeconds}s) • Pausar"
                                } else {
                                    "Polling en pausa • Reanudar"
                                },
                                color = if (uiState.isLivePolling) EmeraldGlow else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        uiState.telemetry?.takeIf { !it.isDemoData }?.let { snap ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmeraldGlow.copy(alpha = 0.1f))
                                    .border(1.dp, EmeraldGlow.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Bat ${"%.1f".format(snap.batteryVoltageV)}V", style = MaterialTheme.typography.labelSmall, color = EmeraldGlow, fontWeight = FontWeight.Bold)
                                Text("PV ${snap.pvPowerW}W", style = MaterialTheme.typography.labelSmall, color = WarningAmber, fontWeight = FontWeight.Bold)
                                Text("Carga ${snap.loadPowerW}W", style = MaterialTheme.typography.labelSmall, color = GridBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (ble.isScanning) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            color = EmeraldGlow
                        )
                    }
                }
            }

            // GATT Characteristics, Raw HEX Probe & Diagnostic Log (shown above scanned list for immediate visibility)
            if (uiState.bleStatus.isConnected || uiState.bleStatus.packetLog.isNotEmpty()) {
                item {
                    val ble = uiState.bleStatus
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = GridBlue.copy(alpha = 0.48f),
                        tintColor = GridBlue
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { gattPanelExpanded = !gattPanelExpanded }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = GridBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Diagnóstico GATT y Log HEX/ASCII",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (gattPanelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (gattPanelExpanded) "Contraer" else "Expandir",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (gattPanelExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = ::copyDiagnosticLog,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sync_ble_copy_log_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.55f))
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copiar log", color = EmeraldGlow, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onClearBleLog,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("sync_ble_clear_log_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Limpiar log", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Limpiar", maxLines = 1)
                                }
                            }

                            if (ble.isConnected && ble.selectedWriteUuid.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Sondeo rápido / Enviar HEX:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = onAutoProbeBle,
                                    enabled = !uiState.isSyncing,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("sync_ble_auto_probe_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GridBlue,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Auto-probar DTU (0x8851 + Modbus + AT)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onProbeInv8851(false) },
                                        enabled = !uiState.isSyncing,
                                        modifier = Modifier.weight(1.1f).height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.65f)),
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) {
                                        Text("8851 Est", style = MaterialTheme.typography.labelSmall, color = EmeraldGlow, fontFamily = FontFamily.Monospace, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onProbeInv8851(true) },
                                        enabled = !uiState.isSyncing,
                                        modifier = Modifier.weight(1.1f).height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) {
                                        Text("8851 Cfg", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onProbeBleHolding(0x0100) },
                                        enabled = !uiState.isSyncing,
                                        modifier = Modifier.weight(0.95f).height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) {
                                        Text("0x0100", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendBleRawHex("41 54 0D 0A") },
                                        enabled = !uiState.isSyncing,
                                        modifier = Modifier.weight(0.85f).height(48.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) {
                                        Text("AT\\r\\n", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = rawHexInput,
                                        onValueChange = { rawHexInput = it },
                                        label = { Text("Trama HEX") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { onSendBleRawHex(rawHexInput) },
                                        enabled = !uiState.isSyncing && rawHexInput.isNotBlank(),
                                        modifier = Modifier.height(52.dp).testTag("sync_ble_send_hex_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldGlow,
                                            contentColor = Color(0xFF041724)
                                        )
                                    ) {
                                        Text("Enviar", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (ble.characteristics.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Canales GATT detectados (elige TX y RX si hace falta):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ble.characteristics.forEach { info ->
                                        BleCharacteristicRow(
                                            info = info,
                                            isSelectedTx = ble.selectedWriteUuid.equals(info.uuid, ignoreCase = true),
                                            isSelectedRx = ble.selectedNotifyUuid.equals(info.uuid, ignoreCase = true),
                                            onSelectTx = { onSelectBleCharacteristic(info.uuid, true) },
                                            onSelectRx = { onSelectBleCharacteristic(info.uuid, false) },
                                            onRead = { onReadBleCharacteristic(info.uuid) }
                                        )
                                    }
                                }
                            }

                            if (ble.packetLog.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 90.dp, max = 210.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF070E1A))
                                        .border(1.dp, EmeraldGlow.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState())
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        text = ble.packetLog.joinToString("\n"),
                                        color = EmeraldGlow.copy(alpha = 0.94f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.bleDevices.isNotEmpty()) {
                item {
                    val ble = uiState.bleStatus
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Equipos BLE encontrados (${uiState.bleDevices.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Los módulos ESP32/DTU suelen mostrar 12 caracteres hexadecimales (ej. 9c139e5dfce8).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.bleDevices.forEach { dev ->
                                BleDeviceRow(
                                    device = dev,
                                    isActive = ble.isConnected && ble.connectedAddress.equals(dev.address, ignoreCase = true),
                                    onConnect = { onConnectBle(dev.address, dev.name) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Quick Auto-Discovery Tools for Wi-Fi / LAN protocols
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = GridBlue.copy(alpha = 0.4f)
                ) {
                    Text(
                        text = "Detección rápida en red local",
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
                            text = if (protocol == SyncProtocol.BLUETOOTH_BLE) {
                                "El DTU WBS1-V001 (chip ESP32-C3 / app HY POWER) suele anunciarse con su MAC hexadecimal de 12 caracteres (ej. 9c139e5dfce8). Las direcciones A4:C1:39:xx:xx:xx normalmente corresponden a sensores/chips Telink genéricos. Si tu equipo conecta pero no responde Modbus RTU, prueba 0x0100 / 0x0000 o pulsa Copiar log para compartir los UUIDs y bytes HEX."
                            } else {
                                "El firmware de fábrica (app HY POWER) envía datos cifrados a su nube propietaria. Para leer por red local usa una pasarela RS485→WiFi/Ethernet (Modbus TCP 502 / TCP 8899) o un puente local HTTP/ESPHome."
                            },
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
                    text = if (protocol == SyncProtocol.BLUETOOTH_BLE) "Parámetros Bluetooth y Modbus" else "Parámetros de red",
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
                    if (protocol != SyncProtocol.BLUETOOTH_BLE) {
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
                    }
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
                    text = "Envía comandos de escritura de registro directo por Bluetooth BLE, Modbus TCP o DTU 8899.",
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
private fun BleDeviceRow(
    device: BleScannedDevice,
    isActive: Boolean,
    onConnect: () -> Unit
) {
    val accent = when {
        isActive -> EmeraldGlow
        device.isLikelyInverter -> EmeraldGlow.copy(alpha = 0.85f)
        else -> GridBlue
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = if (device.isLikelyInverter || isActive) 0.12f else 0.06f))
            .border(1.dp, accent.copy(alpha = if (isActive) 0.7f else 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onConnect)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isActive) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth,
            contentDescription = device.name,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (device.isEspressif || device.isLikelyInverter) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (device.isEspressif) EmeraldGlow.copy(alpha = 0.24f) else GridBlue.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = if (device.isEspressif) "ESP32 / DTU" else "Posible DTU",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (device.isEspressif) EmeraldGlow else GridBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "${device.address} • ${device.rssi} dBm",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
            onClick = onConnect,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Text(
                text = if (isActive) "Leer" else "Conectar",
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BleCharacteristicRow(
    info: BleCharacteristicInfo,
    isSelectedTx: Boolean,
    isSelectedRx: Boolean,
    onSelectTx: () -> Unit,
    onSelectRx: () -> Unit,
    onRead: () -> Unit
) {
    val flags = buildList {
        if (info.canRead) add("R")
        if (info.canWrite) add("W")
        if (info.canNotify) add("N")
    }.joinToString("·")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            .border(
                1.dp,
                if (isSelectedTx || isSelectedRx) EmeraldGlow.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CHR ${info.shortUuid}  [$flags]",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "SVC ${info.shortServiceUuid}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (info.canRead) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onRead)
                ) {
                    Text(
                        text = "R",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = WarningAmber,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (info.canWrite) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelectedTx) EmeraldGlow else Color.Transparent,
                    border = BorderStroke(1.dp, EmeraldGlow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onSelectTx)
                ) {
                    Text(
                        text = "TX",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelectedTx) Color(0xFF041724) else EmeraldGlow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (info.canNotify) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelectedRx) GridBlue else Color.Transparent,
                    border = BorderStroke(1.dp, GridBlue.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onSelectRx)
                ) {
                    Text(
                        text = "RX",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelectedRx) Color.White else GridBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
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
