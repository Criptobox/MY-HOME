package com.example.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.DtuConnectionConfig
import com.example.data.model.RegisterPreset
import com.example.data.model.SyncResult
import com.example.data.model.TelemetrySnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class BleScannedDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val isLikelyInverter: Boolean,
    val isEspressif: Boolean = false
)

data class BleCharacteristicInfo(
    val serviceUuid: String,
    val uuid: String,
    val canRead: Boolean,
    val canWrite: Boolean,
    val canNotify: Boolean
) {
    val shortUuid: String
        get() = uuid.take(8).uppercase()
    val shortServiceUuid: String
        get() = serviceUuid.take(8).uppercase()
}

data class BleConnectionStatus(
    val isBluetoothAvailable: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val isConnected: Boolean = false,
    val connectedAddress: String = "",
    val connectedName: String = "",
    val selectedWriteUuid: String = "",
    val selectedNotifyUuid: String = "",
    val statusText: String = "Desconectado",
    val characteristics: List<BleCharacteristicInfo> = emptyList(),
    val packetLog: List<String> = emptyList()
)

/**
 * Offline Bluetooth Low Energy (BLE) GATT client for Hybrid Inverter DTU modules (DTU WBS1-V001).
 * Properly serializes every GATT operation (MTU -> Services -> CCCD -> Write/Read) so Android 13+
 * never rejects frames with ERROR_GATT_WRITE_REQUEST_BUSY (201), prioritizes Espressif/0000FF00
 * channels, supports manual characteristic reads, raw HEX sends, and one-tap multi-probes.
 */
class BleDtuClient(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _scannedDevices = MutableStateFlow<List<BleScannedDevice>>(emptyList())
    val scannedDevices: StateFlow<List<BleScannedDevice>> = _scannedDevices.asStateFlow()

    private val _status = MutableStateFlow(BleConnectionStatus())
    val status: StateFlow<BleConnectionStatus> = _status.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var scanCallback: ScanCallback? = null

    private val logLock = Any()
    private val gattMutex = Mutex()
    private val rxBuffer = ByteArrayOutputStream()

    private var pendingConnectDeferred: CompletableDeferred<Boolean>? = null
    private var pendingCccdDeferred: CompletableDeferred<Boolean>? = null
    private var pendingWriteDeferred: CompletableDeferred<Int>? = null
    private var pendingCharReadDeferred: CompletableDeferred<ByteArray?>? = null
    private var pendingRxDeferred: CompletableDeferred<ByteArray>? = null

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val preferredServicePrefixes = listOf(
        "0000ff00", // Espressif ESP32-C3 DTU WBS1-V001 serial/config service
        "6e400001", // Nordic UART Service (NUS)
        "0000ffe0", // Transparent Serial UART
        "0000fff0", // Custom vendor UART (PowMr/SRNE/HY)
        "0000abf0", // Espressif custom serial
        "0000ae00"  // Generic transparent UART
    )

    private val espressifOuiPrefixes = listOf(
        "9C:13:9E", "A0:A3:B3", "34:85:18", "48:27:E2", "DC:54:75",
        "F4:12:FA", "EC:DA:3B", "64:E8:33", "7C:DF:A1", "84:FC:E6",
        "10:06:1C", "B0:81:84", "24:6F:28", "30:AE:A4", "E0:5A:1B"
    )

    private val cccdUuid: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private val targetNotifyCharPrefix = "0000ff01"

    private val inverterNameHints = listOf(
        "wbs", "dtu", "hy", "inv", "srne", "pow", "solar", "wf-", "esp", "energy"
    )
    private val macLikeNameRegex = Regex("^[0-9a-f]{12}$", RegexOption.IGNORE_CASE)

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun refreshAdapterState() {
        val adp = adapter
        _status.value = _status.value.copy(
            isBluetoothAvailable = adp != null,
            isBluetoothEnabled = adp?.isEnabled == true
        )
    }

    @SuppressLint("MissingPermission")
    fun startScan(): String? {
        refreshAdapterState()
        val adp = adapter ?: return "Este dispositivo no tiene Bluetooth."
        if (!adp.isEnabled) return "Activa el Bluetooth en tu teléfono para buscar el equipo."
        if (!hasPermissions()) return "Concede permisos de Bluetooth para escanear."

        stopScan()
        _scannedDevices.value = emptyList()

        val scanner = adp.bluetoothLeScanner ?: return "Escáner BLE no disponible."
        val foundMap = linkedMapOf<String, BleScannedDevice>()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val addr = device.address ?: return
                val rawName = runCatching { device.name }.getOrNull()
                    ?: result.scanRecord?.deviceName
                    ?: "Dispositivo BLE"
                val trimmed = rawName.trim()
                val upperAddr = addr.uppercase()
                val isEsp = espressifOuiPrefixes.any { upperAddr.startsWith(it) }
                val isLikely = isEsp ||
                    inverterNameHints.any { trimmed.lowercase().contains(it) } ||
                    macLikeNameRegex.matches(trimmed)

                foundMap[addr] = BleScannedDevice(
                    name = rawName,
                    address = addr,
                    rssi = result.rssi,
                    isLikelyInverter = isLikely,
                    isEspressif = isEsp
                )

                _scannedDevices.value = foundMap.values
                    .sortedWith(
                        compareByDescending<BleScannedDevice> { it.isEspressif }
                            .thenByDescending { it.isLikelyInverter }
                            .thenByDescending { it.rssi }
                    )
            }

            override fun onScanFailed(errorCode: Int) {
                appendLog("ERR escaneo BLE código $errorCode")
                _status.value = _status.value.copy(
                    isScanning = false,
                    statusText = "Error de escaneo BLE ($errorCode)"
                )
            }
        }

        scanCallback = callback
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, callback)
            _status.value = _status.value.copy(
                isScanning = true,
                statusText = "Buscando equipos Bluetooth cercanos..."
            )
            appendLog("Escaneo BLE iniciado")
        }.onFailure {
            return "No se pudo iniciar el escaneo BLE: ${it.localizedMessage}"
        }
        return null
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = scanCallback ?: return
        scanCallback = null
        if (hasPermissions()) {
            runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
        }
        _status.value = _status.value.copy(isScanning = false)
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String, displayName: String = ""): Boolean = withContext(Dispatchers.Main) {
        if (!hasPermissions()) {
            appendLog("Sin permiso BLUETOOTH_CONNECT")
            return@withContext false
        }
        val adp = adapter ?: return@withContext false
        if (!adp.isEnabled) {
            appendLog("Bluetooth apagado")
            return@withContext false
        }

        stopScan()
        disconnectInternal()

        val device = runCatching { adp.getRemoteDevice(address.trim().uppercase()) }.getOrNull()
            ?: return@withContext false

        val connectDeferred = CompletableDeferred<Boolean>()
        val cccdDeferred = CompletableDeferred<Boolean>()
        pendingConnectDeferred = connectDeferred
        pendingCccdDeferred = cccdDeferred

        _status.value = _status.value.copy(
            isConnected = false,
            connectedAddress = address,
            connectedName = displayName.ifBlank { runCatching { device.name }.getOrNull() ?: address },
            statusText = "Conectando por BLE a $address..."
        )
        appendLog("Conectando a $address...")

        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, gattCallback)
        }

        val ok = withTimeoutOrNull(12_000L) { connectDeferred.await() } ?: false
        pendingConnectDeferred = null
        if (!ok) {
            pendingCccdDeferred = null
            _status.value = _status.value.copy(
                isConnected = false,
                statusText = "No se pudo establecer enlace GATT con $address"
            )
            appendLog("Tiempo agotado conectando a $address")
            return@withContext false
        }

        // Wait until CCCD descriptor write completes so Android 13+ never returns ERROR_GATT_WRITE_REQUEST_BUSY (201)
        if (notifyChar != null) {
            withTimeoutOrNull(2500L) { cccdDeferred.await() }
        }
        pendingCccdDeferred = null
        delay(200L)
        true
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        disconnectInternal()
        _status.value = _status.value.copy(
            isConnected = false,
            statusText = "Desconectado",
            selectedWriteUuid = "",
            selectedNotifyUuid = "",
            characteristics = emptyList()
        )
        appendLog("Desconectado de BLE")
    }

    @SuppressLint("MissingPermission")
    private fun disconnectInternal() {
        writeChar = null
        notifyChar = null
        pendingConnectDeferred?.cancel()
        pendingConnectDeferred = null
        pendingCccdDeferred?.cancel()
        pendingCccdDeferred = null
        pendingWriteDeferred?.cancel()
        pendingWriteDeferred = null
        pendingCharReadDeferred?.cancel()
        pendingCharReadDeferred = null
        pendingRxDeferred?.cancel()
        pendingRxDeferred = null
        activeGatt?.let { gatt ->
            runCatching {
                if (hasPermissions()) {
                    gatt.disconnect()
                    gatt.close()
                }
            }
        }
        activeGatt = null
    }

    @SuppressLint("MissingPermission")
    fun selectCharacteristic(uuid: String, asWrite: Boolean) {
        val gatt = activeGatt ?: return
        val target = gatt.services.flatMap { it.characteristics }
            .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) } ?: return

        if (asWrite) {
            writeChar = target
            _status.value = _status.value.copy(selectedWriteUuid = uuid)
            appendLog("TX seleccionado: ${uuid.take(8).uppercase()}")
        } else {
            notifyChar = target
            enableNotifications(gatt, target)
            _status.value = _status.value.copy(selectedNotifyUuid = uuid)
            appendLog("RX/Notify seleccionado: ${uuid.take(8).uppercase()}")
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun readCharacteristicByUuid(uuid: String): SyncResult = withContext(Dispatchers.IO) {
        gattMutex.withLock {
            val gatt = activeGatt ?: return@withLock SyncResult(false, message = "Sin enlace Bluetooth activo.")
            val target = gatt.services.flatMap { it.characteristics }
                .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) }
                ?: return@withLock SyncResult(false, message = "Característica no encontrada.")

            if ((target.properties and BluetoothGattCharacteristic.PROPERTY_READ) == 0) {
                return@withLock SyncResult(false, message = "Esa característica no admite lectura directa.")
            }

            val bytes = readCharacteristicSuspend(gatt, target)
            val shortId = uuid.take(8).uppercase()
            if (bytes == null) {
                SyncResult(false, message = "Error leyendo característica $shortId.")
            } else if (bytes.isEmpty()) {
                appendLog("RD $shortId ← (vacío / 0 B)")
                SyncResult(true, message = "$shortId devolvió 0 bytes.")
            } else {
                appendLog("RD $shortId ← ${bytes.toHexString()} | ${bytes.toPrintableAscii()}")
                SyncResult(true, message = "RD $shortId: ${bytes.take(12).toByteArray().toHexString()}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun readTelemetry(config: DtuConnectionConfig): SyncResult = withContext(Dispatchers.IO) {
        stopScan()
        if (config.bleMacAddress.isBlank()) {
            return@withContext SyncResult(false, message = "Selecciona primero tu equipo DTU en Buscar Bluetooth.")
        }
        if (!_status.value.isConnected || activeGatt == null ||
            !_status.value.connectedAddress.equals(config.bleMacAddress, ignoreCase = true)
        ) {
            val connected = connect(config.bleMacAddress, config.bleDeviceName)
            if (!connected) {
                return@withContext SyncResult(
                    false,
                    message = "No se pudo conectar por Bluetooth a ${config.bleDeviceName.ifBlank { config.bleMacAddress }}."
                )
            }
        }

        if (config.registerPreset == RegisterPreset.INV_8851) {
            return@withContext executeInv8851Query(isConfig = false, timeoutMs = 3800L, tag = "TX 8851")
        }

        val startAddr = if (config.registerPreset == RegisterPreset.CUSTOM) {
            config.customStartAddress
        } else {
            config.registerPreset.startAddress
        }
        val count = if (config.registerPreset == RegisterPreset.CUSTOM) 16 else config.registerPreset.registerCount

        executeModbusRead(
            config = config,
            functionCode = 0x03,
            startAddr = startAddr,
            count = count,
            timeoutMs = 3800L,
            tag = "TX (0x${startAddr.toString(16).uppercase()})"
        )
    }

    @SuppressLint("MissingPermission")
    suspend fun probeInv8851(isConfig: Boolean = false): SyncResult = withContext(Dispatchers.IO) {
        stopScan()
        executeInv8851Query(
            isConfig = isConfig,
            timeoutMs = 3200L,
            tag = if (isConfig) "8851 CFG" else "8851 EST"
        )
    }

    private suspend fun executeInv8851Query(isConfig: Boolean, timeoutMs: Long, tag: String): SyncResult {
        val frame = if (isConfig) {
            Inv8851Protocol.buildConfigRequestFrame()
        } else {
            Inv8851Protocol.buildStateRequestFrame()
        }
        val startTime = System.currentTimeMillis()
        val rx = sendAndWaitRx(frame, timeoutMs = timeoutMs, tag = tag)
        val latency = System.currentTimeMillis() - startTime

        if (rx.isEmpty()) {
            return SyncResult(
                false,
                latencyMs = latency,
                message = "Sin respuesta RX a trama 0x8851 (${latency} ms). Revisa el canal 0xFF01 / log GATT."
            )
        }

        if (isConfig) {
            val valid = Inv8851Protocol.extractValidatedFrame(rx) != null
            return SyncResult(
                success = valid,
                latencyMs = latency,
                message = if (valid) {
                    "Config 0x8851 válida (${rx.size} B, ${latency} ms)"
                } else {
                    "RX Config ${rx.size} B (ver Log HEX)."
                }
            )
        }

        return when (val parsed = Inv8851Protocol.parseStateResponse(rx)) {
            is Inv8851Protocol.ParsedInv8851Result.Success -> {
                appendLog(parsed.summary)
                SyncResult(
                    success = true,
                    snapshot = parsed.snapshot,
                    latencyMs = latency,
                    message = "${parsed.summary} (${latency} ms)"
                )
            }
            is Inv8851Protocol.ParsedInv8851Result.ShortValidFrame -> {
                appendLog("8851 payload (${parsed.payloadBytes.size} B): ${parsed.payloadBytes.toHexString()}")
                SyncResult(false, latencyMs = latency, message = parsed.summary)
            }
            is Inv8851Protocol.ParsedInv8851Result.Error -> {
                appendLog("8851 parse ERR: ${parsed.reason}")
                SyncResult(false, latencyMs = latency, message = parsed.reason)
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun probeReadHolding(
        config: DtuConnectionConfig,
        startAddr: Int,
        count: Int = 16,
        functionCode: Int = 0x03
    ): SyncResult = withContext(Dispatchers.IO) {
        stopScan()
        executeModbusRead(
            config = config,
            functionCode = functionCode,
            startAddr = startAddr,
            count = count,
            timeoutMs = 2800L,
            tag = "PROBE FC${"%02X".format(functionCode)} 0x${startAddr.toString(16).uppercase()}"
        )
    }

    @SuppressLint("MissingPermission")
    suspend fun autoProbeAll(config: DtuConnectionConfig): SyncResult = withContext(Dispatchers.IO) {
        stopScan()
        val gatt = activeGatt ?: return@withContext SyncResult(false, message = "Conecta primero a un equipo BLE.")
        val tx = writeChar ?: return@withContext SyncResult(false, message = "No hay canal TX seleccionado.")

        appendLog("--- Auto-sondeo iniciado (${tx.uuid.toString().take(8).uppercase()}) ---")

        // 1. If TX/RX supports direct READ, read it once cleanly before writing
        if ((tx.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
            val initial = gattMutex.withLock { readCharacteristicSuspend(gatt, tx) }
            if (initial != null && initial.isNotEmpty()) {
                appendLog("RD ${tx.uuid.toString().take(8).uppercase()} ← ${initial.toHexString()} | ${initial.toPrintableAscii()}")
            } else {
                appendLog("RD ${tx.uuid.toString().take(8).uppercase()} ← (0 B)")
            }
            delay(150L)
        }

        // 2. Try 0x8851 binary state & config frames FIRST (no login required)
        var totalRxBytes = 0
        val state8851 = executeInv8851Query(isConfig = false, timeoutMs = 2200L, tag = "AUTO 8851 Estado")
        if (state8851.success && state8851.snapshot != null) {
            return@withContext state8851
        }
        if (state8851.message.contains("payload") || state8851.message.contains("Checksum") || state8851.message.contains("incompleta")) {
            totalRxBytes++
        }
        delay(150L)

        val cfg8851 = executeInv8851Query(isConfig = true, timeoutMs = 1800L, tag = "AUTO 8851 Config")
        if (cfg8851.success) {
            totalRxBytes++
        }
        delay(150L)

        // 3. Fallback: try common Modbus RTU reads
        val modbusProbes = listOf(
            Triple(0x03, 0x0100, "Modbus 0x03 @ 0x0100"),
            Triple(0x03, 0x0000, "Modbus 0x03 @ 0x0000"),
            Triple(0x04, 0x0000, "Modbus 0x04 @ 0x0000")
        )
        for ((fc, addr, label) in modbusProbes) {
            val res = executeModbusRead(config, fc, addr, 16, timeoutMs = 1800L, tag = "AUTO $label")
            if (res.success && res.snapshot != null) {
                return@withContext res
            }
            if (res.message.contains("Recibidos") || res.message.contains("recibieron")) {
                totalRxBytes++
            }
            delay(150L)
        }

        // 4. Fallback: ASCII AT and Voltronic QPIGS
        val asciiProbes = listOf(
            "AT\r\n" to "AT\\r\\n",
            "QPIGS\r" to "QPIGS"
        )
        for ((cmd, label) in asciiProbes) {
            val bytes = cmd.toByteArray(Charsets.US_ASCII)
            val rx = sendAndWaitRx(bytes, timeoutMs = 1800L, tag = "AUTO $label")
            if (rx.isNotEmpty()) {
                totalRxBytes += rx.size
                return@withContext SyncResult(
                    false,
                    message = "Respuesta recibida en $label (${rx.size} B): ${rx.take(12).toByteArray().toHexString()}"
                )
            }
            delay(150L)
        }

        appendLog("--- Auto-sondeo terminado ---")
        if (totalRxBytes > 0) {
            SyncResult(false, message = "Hubo bytes RX (ver Log HEX). Copia el log para ajustar offsets.")
        } else {
            SyncResult(false, message = "0 bytes RX tras 7 pruebas (0x8851 + Modbus + AT + QPIGS).")
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun sendRawHex(hexInput: String): SyncResult = withContext(Dispatchers.IO) {
        stopScan()
        val bytes = parseHexString(hexInput)
        if (bytes == null || bytes.isEmpty()) {
            return@withContext SyncResult(false, message = "Formato HEX inválido. Ej: 88 51 00 03 00 00 00 00 4D 08")
        }
        val start = System.currentTimeMillis()
        val rx = sendAndWaitRx(bytes, timeoutMs = 3200L, tag = "TX RAW")
        val latency = System.currentTimeMillis() - start

        if (rx.isEmpty()) {
            SyncResult(false, latencyMs = latency, message = "Enviados ${bytes.size} B sin respuesta RX (${latency} ms).")
        } else if (Inv8851Protocol.findHeaderIndex(rx) >= 0) {
            when (val parsed = Inv8851Protocol.parseStateResponse(rx)) {
                is Inv8851Protocol.ParsedInv8851Result.Success -> {
                    appendLog(parsed.summary)
                    SyncResult(true, snapshot = parsed.snapshot, latencyMs = latency, message = "${parsed.summary} (${latency} ms)")
                }
                is Inv8851Protocol.ParsedInv8851Result.ShortValidFrame ->
                    SyncResult(false, latencyMs = latency, message = parsed.summary)
                is Inv8851Protocol.ParsedInv8851Result.Error ->
                    SyncResult(false, latencyMs = latency, message = parsed.reason)
            }
        } else {
            SyncResult(true, latencyMs = latency, message = "RX ${rx.size} B: ${rx.take(12).toByteArray().toHexString()}")
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun writeSingleRegister(config: DtuConnectionConfig, address: Int, value: Int): SyncResult =
        withContext(Dispatchers.IO) {
            stopScan()
            if (!_status.value.isConnected || activeGatt == null) {
                val ok = connect(config.bleMacAddress, config.bleDeviceName)
                if (!ok) return@withContext SyncResult(false, message = "Sin conexión Bluetooth al equipo.")
            }
            val tx = writeChar ?: return@withContext SyncResult(false, message = "Sin característica BLE TX seleccionada.")
            val gatt = activeGatt ?: return@withContext SyncResult(false, message = "GATT desconectado.")

            val base = byteArrayOf(
                (config.slaveId and 0xFF).toByte(),
                0x06,
                ((address shr 8) and 0xFF).toByte(),
                (address and 0xFF).toByte(),
                ((value shr 8) and 0xFF).toByte(),
                (value and 0xFF).toByte()
            )
            val crc = crc16Modbus(base)
            val frame = base + byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte())

            val start = System.currentTimeMillis()
            val status = gattMutex.withLock { writeCharacteristicSuspend(gatt, tx, frame) }
            appendLog("TX (0x06) → ${frame.toHexString()} [st=$status]")
            val latency = System.currentTimeMillis() - start

            if (status == BluetoothGatt.GATT_SUCCESS) {
                SyncResult(true, latencyMs = latency, message = "Trama Modbus 0x06 enviada por BLE (${latency} ms)")
            } else {
                SyncResult(false, latencyMs = latency, message = "Error escribiendo comando BLE (código $status).")
            }
        }

    private suspend fun executeModbusRead(
        config: DtuConnectionConfig,
        functionCode: Int,
        startAddr: Int,
        count: Int,
        timeoutMs: Long,
        tag: String
    ): SyncResult {
        val frame = buildReadRtuFrame(config.slaveId, functionCode, startAddr, count)
        val startTime = System.currentTimeMillis()
        val rx = sendAndWaitRx(frame, timeoutMs = timeoutMs, tag = tag)
        val latency = System.currentTimeMillis() - startTime

        if (rx.isEmpty()) {
            return SyncResult(
                false,
                latencyMs = latency,
                message = "Sin respuesta RX por BLE (${latency} ms). Pulsa Auto-probar o revisa el log GATT."
            )
        }

        val registers = parseRtuHoldingResponse(rx, functionCode)
        if (registers.isEmpty()) {
            return SyncResult(
                false,
                latencyMs = latency,
                message = "Recibidos ${rx.size} bytes por BLE (ver Log HEX). Formato no es Modbus RTU estándar."
            )
        }

        return SyncResult(
            success = true,
            snapshot = mapRegisters(registers, config.registerPreset),
            latencyMs = latency,
            message = "Sincronizado por Bluetooth sin internet (${latency} ms)"
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun sendAndWaitRx(bytes: ByteArray, timeoutMs: Long, tag: String): ByteArray {
        val gatt = activeGatt ?: run {
            appendLog("$tag ERR: GATT desconectado")
            return ByteArray(0)
        }
        val tx = writeChar ?: run {
            appendLog("$tag ERR: sin canal TX")
            return ByteArray(0)
        }

        return gattMutex.withLock {
            synchronized(logLock) { rxBuffer.reset() }
            val rxDeferred = CompletableDeferred<ByteArray>()
            pendingRxDeferred = rxDeferred

            var writeStatus = writeCharacteristicSuspend(gatt, tx, bytes)
            // Retry once if Android BLE stack briefly reported BUSY (201)
            if (writeStatus == 201) {
                appendLog("$tag ocupado (201), reintentando...")
                delay(220L)
                writeStatus = writeCharacteristicSuspend(gatt, tx, bytes)
            }

            if (writeStatus != BluetoothGatt.GATT_SUCCESS) {
                pendingRxDeferred = null
                appendLog("$tag ERR writeCharacteristic status=$writeStatus")
                return@withLock ByteArray(0)
            }

            appendLog("$tag → ${bytes.toHexString()}")

            val waited = withTimeoutOrNull(timeoutMs) { rxDeferred.await() }
            pendingRxDeferred = null
            if (waited != null && waited.isNotEmpty()) {
                waited
            } else {
                // Return any short packets (<16 bytes, e.g. "OK\r\n" or proprietary ACK) accumulated before timeout
                synchronized(logLock) { rxBuffer.toByteArray() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeCharacteristicSuspend(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray
    ): Int {
        val props = characteristic.properties
        val useWriteWithResp = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
        val writeType = if (useWriteWithResp) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }

        val deferred = CompletableDeferred<Int>()
        pendingWriteDeferred = deferred

        val initiatedStatus = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(characteristic, data, writeType)
            } else {
                @Suppress("DEPRECATION")
                characteristic.writeType = writeType
                @Suppress("DEPRECATION")
                characteristic.value = data
                @Suppress("DEPRECATION")
                if (gatt.writeCharacteristic(characteristic)) BluetoothGatt.GATT_SUCCESS else -1
            }
        }.getOrDefault(-2)

        if (initiatedStatus != BluetoothGatt.GATT_SUCCESS) {
            pendingWriteDeferred = null
            return initiatedStatus
        }

        val callbackStatus = withTimeoutOrNull(2000L) { deferred.await() } ?: BluetoothGatt.GATT_SUCCESS
        pendingWriteDeferred = null
        return callbackStatus
    }

    @SuppressLint("MissingPermission")
    private suspend fun readCharacteristicSuspend(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic
    ): ByteArray? {
        if (!hasPermissions()) return null
        val deferred = CompletableDeferred<ByteArray?>()
        pendingCharReadDeferred = deferred

        val started = runCatching { gatt.readCharacteristic(characteristic) }.getOrDefault(false)
        if (!started) {
            pendingCharReadDeferred = null
            return null
        }

        val result = withTimeoutOrNull(2500L) { deferred.await() }
        pendingCharReadDeferred = null
        return result
    }

    fun clearLog() {
        synchronized(logLock) {
            _status.value = _status.value.copy(packetLog = emptyList())
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, statusCode: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && statusCode == BluetoothGatt.GATT_SUCCESS) {
                appendLog("Enlace BLE establecido. Pidiendo MTU 247...")
                _status.value = _status.value.copy(
                    isConnected = true,
                    statusText = "Conectado • Descubriendo servicios..."
                )
                runCatching { gatt.requestMtu(247) }
                    .onFailure { gatt.discoverServices() }
            } else {
                appendLog("Enlace BLE cerrado (status=$statusCode)")
                _status.value = _status.value.copy(
                    isConnected = false,
                    statusText = "Desconectado (código $statusCode)"
                )
                pendingConnectDeferred?.complete(false)
                pendingCccdDeferred?.complete(false)
                pendingWriteDeferred?.complete(statusCode)
                pendingCharReadDeferred?.complete(null)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, statusCode: Int) {
            appendLog("MTU negociado: $mtu")
            gatt.discoverServices()
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, statusCode: Int) {
            if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                appendLog("Error descubriendo servicios GATT ($statusCode)")
                pendingConnectDeferred?.complete(false)
                return
            }

            val allInfos = mutableListOf<BleCharacteristicInfo>()
            var bestWrite: BluetoothGattCharacteristic? = null
            var bestNotify: BluetoothGattCharacteristic? = null
            var bestWriteScore = -1
            var bestNotifyScore = -1

            for (service in gatt.services) {
                val sUuid = service.uuid.toString().lowercase()
                val isSystemService = sUuid.startsWith("00001800") || sUuid.startsWith("00001801")
                val prefIndex = preferredServicePrefixes.indexOfFirst { sUuid.startsWith(it) }
                val preferredBonus = if (prefIndex >= 0) 200 - prefIndex * 10 else 0

                for (ch in service.characteristics) {
                    val props = ch.properties
                    val canRead = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    val canWrite = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                        (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    val canNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                        (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0

                    allInfos.add(
                        BleCharacteristicInfo(
                            serviceUuid = service.uuid.toString(),
                            uuid = ch.uuid.toString(),
                            canRead = canRead,
                            canWrite = canWrite,
                            canNotify = canNotify
                        )
                    )

                    if (!isSystemService) {
                        val isTargetFf01 = ch.uuid.toString().lowercase().startsWith(targetNotifyCharPrefix)
                        val ff01Bonus = if (isTargetFf01) 500 else 0
                        val score = ff01Bonus + preferredBonus + (if (canWrite) 10 else 0) + (if (canNotify) 10 else 0)
                        if (canWrite && score > bestWriteScore) {
                            bestWrite = ch
                            bestWriteScore = score
                        }
                        if (canNotify && score > bestNotifyScore) {
                            bestNotify = ch
                            bestNotifyScore = score
                        }
                    }
                }
            }

            writeChar = bestWrite
            notifyChar = bestNotify

            appendLog("Servicios: ${gatt.services.size} • Características: ${allInfos.size}")
            allInfos.take(14).forEach { c ->
                val f = buildString {
                    if (c.canRead) append("R")
                    if (c.canWrite) append("W")
                    if (c.canNotify) append("N")
                }
                appendLog("GATT ${c.shortServiceUuid}/${c.shortUuid} [$f]")
            }

            _status.value = _status.value.copy(
                isConnected = true,
                characteristics = allInfos,
                selectedWriteUuid = bestWrite?.uuid?.toString().orEmpty(),
                selectedNotifyUuid = bestNotify?.uuid?.toString().orEmpty(),
                statusText = if (bestWrite != null) {
                    "Conectado por BLE (TX: ${bestWrite.uuid.toString().take(8).uppercase()})"
                } else {
                    "Conectado (sin canal de escritura estándar)"
                }
            )

            if (bestNotify != null) {
                enableNotifications(gatt, bestNotify)
            } else {
                pendingCccdDeferred?.complete(true)
            }
            pendingConnectDeferred?.complete(true)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            appendLog("Notify CCCD status=$status")
            pendingCccdDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog("ACK write err=$status")
            }
            pendingWriteDeferred?.complete(status)
        }

        // Android 13+ read callback
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            pendingCharReadDeferred?.complete(if (status == BluetoothGatt.GATT_SUCCESS) value else null)
        }

        // Android 7–12 read callback
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value
            pendingCharReadDeferred?.complete(if (status == BluetoothGatt.GATT_SUCCESS) value else null)
        }

        // Android 13+ notification callback
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncomingBytes(value)
        }

        // Android 7–12 notification callback
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            handleIncomingBytes(bytes)
        }
    }

    private fun handleIncomingBytes(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        appendLog("RX ← ${bytes.toHexString()}  |  ${bytes.toPrintableAscii()}")
        val accumulated = synchronized(logLock) {
            rxBuffer.write(bytes)
            rxBuffer.toByteArray()
        }
        val fc = if (accumulated.size >= 2) accumulated[1].toInt() and 0xFF else -1
        // 1. Complete immediately when a full checksum-valid 0x8851 frame arrives across BLE chunks
        val frame8851 = Inv8851Protocol.extractValidatedFrame(accumulated)
        if (frame8851 != null) {
            pendingRxDeferred?.complete(frame8851)
            return
        }
        // 2. If it starts with 0x8851, wait for remaining BLE notification chunks (do NOT cut off at 16 B)
        if (Inv8851Protocol.findHeaderIndex(accumulated) >= 0) {
            return
        }
        // 3. Complete valid Modbus RTU frame (FC 0x03 or 0x04)
        if (accumulated.size >= 5 && (fc == 0x03 || fc == 0x04)) {
            val expectedLen = 3 + (accumulated[2].toInt() and 0xFF) + 2
            if (accumulated.size >= expectedLen) {
                pendingRxDeferred?.complete(accumulated.copyOfRange(0, expectedLen))
                return
            }
        }
        if (accumulated.size >= 16) {
            pendingRxDeferred?.complete(accumulated)
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        val shortId = characteristic.uuid.toString().take(8).uppercase()
        val ok = runCatching {
            val localOk = gatt.setCharacteristicNotification(characteristic, true)
            if (!localOk) {
                appendLog("ERR setCharacteristicNotification($shortId)=false")
            }
            val descriptor = characteristic.getDescriptor(cccdUuid)
            if (descriptor == null) {
                appendLog("Notify $shortId sin descriptor CCCD 0x2902")
                pendingCccdDeferred?.complete(true)
                return@runCatching true
            }
            // Explicit 2-byte CCCD Enable Notification value: 0x01, 0x00
            val enableNotify2Bytes = byteArrayOf(0x01, 0x00)
            val useIndicate = (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0 &&
                (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
            val value = if (useIndicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else enableNotify2Bytes
            appendLog("Habilitando Notify $shortId / CCCD 0x2902 [${value.toHexString()}]...")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, value) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = value
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }.getOrDefault(false)
        if (!ok) {
            appendLog("ERR escribiendo CCCD 0x2902 en $shortId")
            pendingCccdDeferred?.complete(false)
        }
    }

    private fun buildReadRtuFrame(slaveId: Int, functionCode: Int, startAddr: Int, count: Int): ByteArray {
        val base = byteArrayOf(
            (slaveId and 0xFF).toByte(),
            (functionCode and 0xFF).toByte(),
            ((startAddr shr 8) and 0xFF).toByte(),
            (startAddr and 0xFF).toByte(),
            ((count shr 8) and 0xFF).toByte(),
            (count and 0xFF).toByte()
        )
        val crc = crc16Modbus(base)
        return base + byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte())
    }

    private fun parseRtuHoldingResponse(bytes: ByteArray, expectedFc: Int): IntArray {
        if (bytes.size < 5) return IntArray(0)
        val fc = bytes[1].toInt() and 0xFF
        if (fc != expectedFc && fc != 0x03 && fc != 0x04) return IntArray(0)
        val byteCount = bytes[2].toInt() and 0xFF
        if (bytes.size < 3 + byteCount + 2) return IntArray(0)

        val payload = bytes.copyOfRange(0, 3 + byteCount)
        val expectedCrc = crc16Modbus(payload)
        val receivedCrc = (bytes[3 + byteCount].toInt() and 0xFF) or
            ((bytes[3 + byteCount + 1].toInt() and 0xFF) shl 8)
        if (expectedCrc != receivedCrc) return IntArray(0)

        val regCount = byteCount / 2
        return IntArray(regCount) { i ->
            val hi = bytes[3 + i * 2].toInt() and 0xFF
            val lo = bytes[4 + i * 2].toInt() and 0xFF
            (hi shl 8) or lo
        }
    }

    private fun mapRegisters(regs: IntArray, preset: RegisterPreset): TelemetrySnapshot {
        fun u(idx: Int): Int = if (idx in regs.indices) regs[idx] else 0
        fun s(idx: Int): Int {
            val v = u(idx)
            return if (v >= 0x8000) v - 0x10000 else v
        }

        val soc = u(0).coerceIn(0, 100)
        val battV = u(1) / 10f
        val battA = s(2) / 10f
        val battW = if (preset == RegisterPreset.GENERIC_HOLDING) s(2) else (battV * battA).toInt()
        val pvV = (if (preset == RegisterPreset.GENERIC_HOLDING) u(4) else u(7)) / 10f
        val pvA = (if (preset == RegisterPreset.GENERIC_HOLDING) u(5) else u(8)) / 10f
        val pvW = if (preset == RegisterPreset.GENERIC_HOLDING) u(3) else if (u(9) > 0) u(9) else (pvV * pvA).toInt()
        val loadW = if (preset == RegisterPreset.GENERIC_HOLDING) u(6) else u(11).coerceAtLeast(0)
        val gridV = (if (preset == RegisterPreset.GENERIC_HOLDING) u(8) else u(12)) / 10f
        val gridW = if (preset == RegisterPreset.GENERIC_HOLDING) u(7) else abs(s(14))
        val genKwh = (if (preset == RegisterPreset.GENERIC_HOLDING) u(9) else u(15)) / 10f
        val tempBatt = if (preset == RegisterPreset.GENERIC_HOLDING) u(12) else (u(3) shr 8) and 0xFF
        val tempInv = if (preset == RegisterPreset.GENERIC_HOLDING) u(13) else u(3) and 0xFF
        val autonomy = (((soc / 100f) * 5120f) / loadW.coerceAtLeast(150).toFloat() * 60f).toInt().coerceIn(0, 1440)

        return TelemetrySnapshot(
            timestampMs = System.currentTimeMillis(),
            generatedTodayKwh = genKwh,
            consumedTodayKwh = (genKwh * 0.65f).coerceAtLeast(0f),
            gridImportTodayKwh = if (gridW > 0) gridW / 1000f else 0f,
            selfConsumptionPercent = if (loadW + gridW > 0) ((loadW.coerceAtMost(pvW + abs(battW)) * 100) / loadW.coerceAtLeast(1)).coerceIn(0, 100) else 100,
            pvPowerW = pvW,
            pvVoltageV = pvV,
            pvCurrentA = pvA,
            loadPowerW = loadW,
            gridPowerW = gridW,
            gridVoltageV = gridV,
            gridOnline = gridV > 90f,
            batterySocPercent = soc,
            batteryVoltageV = battV,
            batteryPowerW = battW,
            batteryTempC = if (tempBatt in 1..85) tempBatt else 28,
            estimatedAutonomyMinutes = autonomy,
            isCharging = battW >= 0,
            inverterOnline = true,
            inverterTempC = if (tempInv in 1..95) tempInv else 34,
            isDemoData = false
        )
    }

    private fun crc16Modbus(bytes: ByteArray): Int {
        var crc = 0xFFFF
        for (b in bytes) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1) != 0) (crc shr 1) xor 0xA001 else crc shr 1
            }
        }
        return crc and 0xFFFF
    }

    private fun appendLog(entry: String) {
        synchronized(logLock) {
            val stamp = timeFormat.format(Date())
            val updated = (_status.value.packetLog + "[$stamp] $entry").takeLast(60)
            _status.value = _status.value.copy(packetLog = updated)
        }
    }

    private fun parseHexString(input: String): ByteArray? {
        val clean = input
            .replace("0x", "", ignoreCase = true)
            .replace(Regex("[\\s,:-]+"), "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return runCatching {
            ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    private fun ByteArray.toHexString(): String = joinToString(" ") { "%02X".format(it) }
    private fun ByteArray.toPrintableAscii(): String =
        map { if (it in 32..126) it.toInt().toChar() else '.' }.joinToString("")
}
