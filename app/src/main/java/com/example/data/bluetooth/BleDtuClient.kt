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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val isLikelyInverter: Boolean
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
 * Connects directly without Wi-Fi or internet, auto-discovers serial/vendor GATT characteristics,
 * sends Modbus RTU frames over BLE, parses telemetry responses, and records raw HEX/ASCII diagnostics.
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
    private val rxBuffer = ByteArrayOutputStream()
    private val pendingReadQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var pendingReadDeferred: CompletableDeferred<ByteArray>? = null
    private var pendingConnectDeferred: CompletableDeferred<Boolean>? = null
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val preferredServicePrefixes = listOf(
        "6e400001", // Nordic UART Service (NUS)
        "0000ffe0", // Transparent Serial UART
        "0000fff0", // Custom vendor UART (PowMr/SRNE/HY)
        "0000ae00", // Common ESP/BK BLE module
        "0000abf0"  // Espressif custom serial
    )

    private val cccdUuid: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private val inverterNameHints = listOf(
        "wbs", "dtu", "hy", "inv", "srne", "pow", "solar", "wf-", "esp", "ble", "bt", "energy", "smart"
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
                val isLikely = inverterNameHints.any { trimmed.lowercase().contains(it) } ||
                    macLikeNameRegex.matches(trimmed)

                foundMap[addr] = BleScannedDevice(
                    name = rawName,
                    address = addr,
                    rssi = result.rssi,
                    isLikelyInverter = isLikely
                )

                _scannedDevices.value = foundMap.values
                    .sortedWith(compareByDescending<BleScannedDevice> { it.isLikelyInverter }.thenByDescending { it.rssi })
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

        val deferred = CompletableDeferred<Boolean>()
        pendingConnectDeferred = deferred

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

        val ok = withTimeoutOrNull(12_000L) { deferred.await() } ?: false
        pendingConnectDeferred = null
        if (!ok) {
            _status.value = _status.value.copy(
                isConnected = false,
                statusText = "No se pudo establecer enlace GATT con $address"
            )
            appendLog("Tiempo agotado conectando a $address")
        }
        ok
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
        synchronized(logLock) {
            pendingReadQueue.clear()
        }
        pendingReadDeferred?.cancel()
        pendingReadDeferred = null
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

        val tx = writeChar
        val gatt = activeGatt
        if (tx == null || gatt == null) {
            return@withContext SyncResult(
                false,
                message = "Conectado por BLE, pero no se detectó característica de escritura. Revisa el Diagnóstico GATT."
            )
        }

        val startAddr = if (config.registerPreset == RegisterPreset.CUSTOM) {
            config.customStartAddress
        } else {
            config.registerPreset.startAddress
        }
        val count = if (config.registerPreset == RegisterPreset.CUSTOM) 16 else config.registerPreset.registerCount

        val frame = buildReadHoldingRtuFrame(config.slaveId, startAddr, count)
        val startTime = System.currentTimeMillis()
        synchronized(logLock) { rxBuffer.reset() }
        val deferred = CompletableDeferred<ByteArray>()
        pendingReadDeferred = deferred

        val wrote = writeBytes(gatt, tx, frame)
        if (!wrote) {
            pendingReadDeferred = null
            return@withContext SyncResult(false, message = "Error enviando trama Modbus RTU por Bluetooth.")
        }
        appendLog("TX (0x${startAddr.toString(16).uppercase()}) → ${frame.toHexString()}")

        val response = withTimeoutOrNull(4500L) { deferred.await() }
        pendingReadDeferred = null
        val latency = System.currentTimeMillis() - startTime

        if (response == null || response.isEmpty()) {
            return@withContext SyncResult(
                false,
                latencyMs = latency,
                message = "Conectado por BLE sin respuesta Modbus RTU. Revisa el log GATT (algunos firmwares WBS1-V001 usan trama propietaria)."
            )
        }

        val registers = parseRtuHoldingResponse(response)
        if (registers.isEmpty()) {
            return@withContext SyncResult(
                false,
                latencyMs = latency,
                message = "Se recibieron ${response.size} bytes por BLE (ver Log HEX). Formato no es Modbus RTU estándar."
            )
        }

        val snapshot = mapRegisters(registers, config.registerPreset)
        SyncResult(
            success = true,
            snapshot = snapshot,
            latencyMs = latency,
            message = "Sincronizado por Bluetooth sin internet (${latency} ms)"
        )
    }

    @SuppressLint("MissingPermission")
    suspend fun probeReadHolding(config: DtuConnectionConfig, startAddr: Int, count: Int = 16): SyncResult =
        withContext(Dispatchers.IO) {
            stopScan()
            val tx = writeChar ?: return@withContext SyncResult(false, message = "Conecta primero y elige un canal TX.")
            val gatt = activeGatt ?: return@withContext SyncResult(false, message = "Sin enlace Bluetooth activo.")

            val frame = buildReadHoldingRtuFrame(config.slaveId, startAddr, count)
            val startTime = System.currentTimeMillis()
            synchronized(logLock) { rxBuffer.reset() }
            val deferred = CompletableDeferred<ByteArray>()
            pendingReadDeferred = deferred

            val wrote = writeBytes(gatt, tx, frame)
            if (!wrote) {
                pendingReadDeferred = null
                return@withContext SyncResult(false, message = "No se pudo escribir trama 0x${startAddr.toString(16).uppercase()}.")
            }
            appendLog("PROBE 0x${startAddr.toString(16).uppercase()} → ${frame.toHexString()}")

            val response = withTimeoutOrNull(3500L) { deferred.await() }
            pendingReadDeferred = null
            val latency = System.currentTimeMillis() - startTime

            if (response == null || response.isEmpty()) {
                return@withContext SyncResult(
                    false,
                    latencyMs = latency,
                    message = "Sin respuesta en 0x${startAddr.toString(16).uppercase()} (${latency} ms)."
                )
            }
            val regs = parseRtuHoldingResponse(response)
            if (regs.isNotEmpty()) {
                SyncResult(
                    success = true,
                    snapshot = mapRegisters(regs, config.registerPreset),
                    latencyMs = latency,
                    message = "Respuesta Modbus válida en 0x${startAddr.toString(16).uppercase()} (${latency} ms)"
                )
            } else {
                SyncResult(
                    false,
                    latencyMs = latency,
                    message = "Recibidos ${response.size} bytes en 0x${startAddr.toString(16).uppercase()} (ver Log HEX)."
                )
            }
        }

    @SuppressLint("MissingPermission")
    suspend fun sendRawHex(hexInput: String): SyncResult = withContext(Dispatchers.IO) {
        stopScan()
        val tx = writeChar ?: return@withContext SyncResult(false, message = "Conecta primero a un equipo BLE con canal TX.")
        val gatt = activeGatt ?: return@withContext SyncResult(false, message = "GATT desconectado.")

        val bytes = parseHexString(hexInput)
        if (bytes == null || bytes.isEmpty()) {
            return@withContext SyncResult(false, message = "Formato HEX inválido. Ej: 01 03 01 00 00 10 45 F6")
        }

        val startTime = System.currentTimeMillis()
        synchronized(logLock) { rxBuffer.reset() }
        val deferred = CompletableDeferred<ByteArray>()
        pendingReadDeferred = deferred

        val wrote = writeBytes(gatt, tx, bytes)
        if (!wrote) {
            pendingReadDeferred = null
            return@withContext SyncResult(false, message = "Error enviando bytes por BLE.")
        }
        appendLog("TX RAW → ${bytes.toHexString()}  |  ${bytes.toPrintableAscii()}")

        val response = withTimeoutOrNull(3500L) { deferred.await() }
        pendingReadDeferred = null
        val latency = System.currentTimeMillis() - startTime

        if (response == null || response.isEmpty()) {
            SyncResult(false, latencyMs = latency, message = "Enviados ${bytes.size} B sin respuesta RX (${latency} ms).")
        } else {
            SyncResult(true, latencyMs = latency, message = "RX ${response.size} B: ${response.take(12).toByteArray().toHexString()}")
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
            val wrote = writeBytes(gatt, tx, frame)
            appendLog("TX (0x06) → ${frame.toHexString()}")
            val latency = System.currentTimeMillis() - start

            if (wrote) {
                SyncResult(true, latencyMs = latency, message = "Trama Modbus 0x06 enviada por BLE (${latency} ms)")
            } else {
                SyncResult(false, latencyMs = latency, message = "Error escribiendo comando por Bluetooth.")
            }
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
            var bestScore = -1

            for (service in gatt.services) {
                val sUuid = service.uuid.toString().lowercase()
                // Skip generic GAP/GATT system services when auto-picking serial channel
                val isSystemService = sUuid.startsWith("00001800") || sUuid.startsWith("00001801")
                val preferredBonus = if (preferredServicePrefixes.any { sUuid.startsWith(it) }) 100 else 0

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
                        val score = preferredBonus + (if (canWrite) 10 else 0) + (if (canNotify) 10 else 0)
                        if (canWrite && score > bestScore) {
                            bestWrite = ch
                            bestScore = score
                        }
                        if (canNotify && bestNotify == null) {
                            bestNotify = ch
                        } else if (canNotify && preferredBonus > 0) {
                            bestNotify = ch
                        }
                    }
                }
            }

            writeChar = bestWrite
            notifyChar = bestNotify
            synchronized(logLock) {
                pendingReadQueue.clear()
                for (service in gatt.services) {
                    val sUuid = service.uuid.toString().lowercase()
                    if (sUuid.startsWith("00001800") || sUuid.startsWith("00001801")) continue
                    for (ch in service.characteristics) {
                        val canRead = (ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                        if (canRead && pendingReadQueue.size < 4) {
                            pendingReadQueue.addLast(ch)
                        }
                    }
                }
            }
            bestNotify?.let { enableNotifications(gatt, it) }

            appendLog("Servicios: ${gatt.services.size} • Características: ${allInfos.size}")
            allInfos.take(12).forEach { c ->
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
            // Start reading non-system passive characteristics if no CCCD write was kicked off
            if (bestNotify == null) {
                readNextQueuedCharacteristic(gatt)
            }
            pendingConnectDeferred?.complete(true)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            appendLog("Notify CCCD status=$status")
            readNextQueuedCharacteristic(gatt)
        }

        // Android 13+ read callback
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS && value.isNotEmpty()) {
                val id = characteristic.uuid.toString().take(8).uppercase()
                appendLog("RD $id ← ${value.toHexString()} | ${value.toPrintableAscii()}")
            }
            readNextQueuedCharacteristic(gatt)
        }

        // Android 7–12 read callback
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                @Suppress("DEPRECATION")
                val value = characteristic.value
                if (value != null && value.isNotEmpty()) {
                    val id = characteristic.uuid.toString().take(8).uppercase()
                    appendLog("RD $id ← ${value.toHexString()} | ${value.toPrintableAscii()}")
                }
            }
            readNextQueuedCharacteristic(gatt)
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

    @SuppressLint("MissingPermission")
    private fun readNextQueuedCharacteristic(gatt: BluetoothGatt) {
        if (!hasPermissions()) return
        val next = synchronized(logLock) {
            if (pendingReadQueue.isEmpty()) null else pendingReadQueue.removeFirst()
        } ?: return
        runCatching { gatt.readCharacteristic(next) }
    }

    private fun handleIncomingBytes(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        appendLog("RX ← ${bytes.toHexString()}  |  ${bytes.toPrintableAscii()}")
        val accumulated = synchronized(logLock) {
            rxBuffer.write(bytes)
            rxBuffer.toByteArray()
        }
        // Wait until full Modbus RTU frame arrives or complete when header + byteCount + CRC matches
        if (accumulated.size >= 5 && (accumulated[1].toInt() and 0xFF) == 0x03) {
            val expectedLen = 3 + (accumulated[2].toInt() and 0xFF) + 2
            if (accumulated.size >= expectedLen) {
                pendingReadDeferred?.complete(accumulated.copyOfRange(0, expectedLen))
                return
            }
        }
        // Fallback complete if device sends a non-Modbus single packet
        if (accumulated.size >= 16) {
            pendingReadDeferred?.complete(accumulated)
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        runCatching {
            gatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(cccdUuid) ?: return
            val value = if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            } else {
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, value)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = value
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeBytes(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, data: ByteArray): Boolean {
        return runCatching {
            val writeType = if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(characteristic, data, writeType) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                characteristic.writeType = writeType
                @Suppress("DEPRECATION")
                characteristic.value = data
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(characteristic)
            }
        }.getOrDefault(false)
    }

    private fun buildReadHoldingRtuFrame(slaveId: Int, startAddr: Int, count: Int): ByteArray {
        val base = byteArrayOf(
            (slaveId and 0xFF).toByte(),
            0x03,
            ((startAddr shr 8) and 0xFF).toByte(),
            (startAddr and 0xFF).toByte(),
            ((count shr 8) and 0xFF).toByte(),
            (count and 0xFF).toByte()
        )
        val crc = crc16Modbus(base)
        return base + byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte())
    }

    private fun parseRtuHoldingResponse(bytes: ByteArray): IntArray {
        if (bytes.size < 5) return IntArray(0)
        if ((bytes[1].toInt() and 0xFF) != 0x03) return IntArray(0)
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
