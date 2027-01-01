package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EnergyRepository
import com.example.data.bluetooth.BleConnectionStatus
import com.example.data.bluetooth.BleScannedDevice
import com.example.data.model.AlertCategory
import com.example.data.model.AlertItem
import com.example.data.model.AlertSettings
import com.example.data.model.ChargeParameters
import com.example.data.model.ConnectionState
import com.example.data.model.DtuConnectionConfig
import com.example.data.model.EnergyChartPoint
import com.example.data.model.HistoryRange
import com.example.data.model.StatsRange
import com.example.data.model.SyncProtocol
import com.example.data.model.TelemetrySnapshot
import com.example.data.model.ThemeMode
import com.example.data.model.TimeRange
import com.example.data.model.WorkMode
import com.example.data.network.DiscoveredDevice
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MainUiState(
    val dtuConfig: DtuConnectionConfig = DtuConnectionConfig(),
    val workMode: WorkMode = WorkMode.SOLAR,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val regionLabel: String = "Español (Latam / ES)",
    val alertSettings: AlertSettings = AlertSettings(),
    val chargeParameters: ChargeParameters = ChargeParameters(),
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val isSyncing: Boolean = false,
    val demoPreviewEnabled: Boolean = false,
    val lastSyncMessage: String? = null,
    val lastLatencyMs: Long = 0L,
    val telemetry: TelemetrySnapshot? = null,
    val alerts: List<AlertItem> = emptyList(),
    val unreadAlertCount: Int = 0,
    val selectedTimeRange: TimeRange = TimeRange.DAY,
    val selectedHistoryRange: HistoryRange = HistoryRange.DAY,
    val selectedStatsRange: StatsRange = StatsRange.MONTHLY,
    val selectedAlertCategory: AlertCategory = AlertCategory.ALL,
    val energySeries: List<EnergyChartPoint> = emptyList(),
    val historySeries: List<EnergyChartPoint> = emptyList(),
    val statsSeries: List<EnergyChartPoint> = emptyList(),
    val isScanningLan: Boolean = false,
    val lanScanProgress: Float = 0f,
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val bleStatus: BleConnectionStatus = BleConnectionStatus(),
    val bleDevices: List<BleScannedDevice> = emptyList(),
    val isLivePolling: Boolean = false,
    val toastMessage: String? = null
)

private data class BaseSyncState(
    val isSyncing: Boolean,
    val lastSyncMessage: String?,
    val lastLatencyMs: Long,
    val errorFlag: Boolean,
    val toastMessage: String?,
    val isScanningLan: Boolean = false,
    val lanScanProgress: Float = 0f,
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val isLivePolling: Boolean = false
)

private data class FilterState(
    val timeRange: TimeRange,
    val historyRange: HistoryRange,
    val statsRange: StatsRange,
    val alertCategory: AlertCategory
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = EnergyRepository.getInstance(application)

    private val syncStatus = MutableStateFlow(
        BaseSyncState(false, null, 0L, false, null)
    )
    private val filters = MutableStateFlow(
        FilterState(TimeRange.DAY, HistoryRange.DAY, StatsRange.MONTHLY, AlertCategory.ALL)
    )

    private val livePollingEnabled = MutableStateFlow(true)
    private var pollingJob: Job? = null

    val uiState: StateFlow<MainUiState> = combine(
        combine(repo.dtuConfig, repo.workMode, repo.themeMode, repo.demoPreviewEnabled, repo.regionLabel) {
                cfg, mode, theme, demo, region ->
            Tuple5(cfg, mode, theme, demo, region)
        },
        combine(repo.alertSettings, repo.chargeParameters, repo.latestTelemetry, repo.recentTelemetryRecords) {
                aSettings, charge, latest, records ->
            Tuple4(aSettings, charge, latest, records)
        },
        combine(repo.alerts, repo.unreadAlertCount, syncStatus, filters) {
                alerts, unread, sync, flt ->
            Tuple4(alerts, unread, sync, flt)
        },
        combine(repo.bleStatus, repo.bleScannedDevices) { bleStatus, bleDevices ->
            bleStatus to bleDevices
        }
    ) { configTuple, dataTuple, metaTuple, blePair ->
        val (cfg, mode, theme, demo, region) = configTuple
        val (aSettings, charge, latestReal, records) = dataTuple
        val (alerts, unread, sync, flt) = metaTuple
        val (bleStatus, bleDevices) = blePair

        val activeTelemetry = when {
            latestReal != null && !demo -> latestReal
            demo -> repo.buildDemoSnapshot()
            else -> latestReal
        }

        val connState = when {
            sync.isSyncing -> ConnectionState.CONNECTING
            demo -> ConnectionState.DEMO_PREVIEW
            sync.errorFlag -> ConnectionState.ERROR
            latestReal != null -> ConnectionState.ONLINE
            else -> ConnectionState.DISCONNECTED
        }

        val energySeries = if (demo) {
            repo.buildDemoSeries(flt.timeRange)
        } else {
            buildRealSeries(records, flt.timeRange)
        }

        val historySeries = if (demo) {
            repo.buildDemoHistory(flt.historyRange)
        } else {
            buildRealHistory(records, flt.historyRange)
        }

        val statsSeries = if (demo) {
            repo.buildDemoStats(flt.statsRange)
        } else {
            buildRealStats(records, flt.statsRange)
        }

        MainUiState(
            dtuConfig = cfg,
            workMode = mode,
            themeMode = theme,
            regionLabel = region,
            alertSettings = aSettings,
            chargeParameters = charge,
            connectionState = connState,
            isSyncing = sync.isSyncing,
            demoPreviewEnabled = demo,
            lastSyncMessage = sync.lastSyncMessage,
            lastLatencyMs = sync.lastLatencyMs,
            telemetry = activeTelemetry,
            alerts = alerts,
            unreadAlertCount = unread,
            selectedTimeRange = flt.timeRange,
            selectedHistoryRange = flt.historyRange,
            selectedStatsRange = flt.statsRange,
            selectedAlertCategory = flt.alertCategory,
            energySeries = energySeries,
            historySeries = historySeries,
            statsSeries = statsSeries,
            isScanningLan = sync.isScanningLan,
            lanScanProgress = sync.lanScanProgress,
            discoveredDevices = sync.discoveredDevices,
            bleStatus = bleStatus,
            bleDevices = bleDevices,
            isLivePolling = sync.isLivePolling,
            toastMessage = sync.toastMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        repo.refreshBleState()
        startAutoPollingObserver()
    }

    private fun startAutoPollingObserver() {
        viewModelScope.launch {
            combine(repo.dtuConfig, repo.bleStatus, livePollingEnabled) { cfg, ble, enabled ->
                Triple(cfg, ble.isConnected, enabled)
            }.collect { (cfg, bleConnected, enabled) ->
                pollingJob?.cancel()
                val shouldPoll = enabled && cfg.autoSyncEnabled && when (cfg.protocol) {
                    SyncProtocol.BLUETOOTH_BLE -> bleConnected && cfg.isConfigured
                    else -> cfg.isConfigured
                }
                syncStatus.value = syncStatus.value.copy(isLivePolling = shouldPoll)
                if (shouldPoll) {
                    pollingJob = viewModelScope.launch {
                        val intervalMs = cfg.pollIntervalSeconds.coerceIn(2, 300) * 1000L
                        while (isActive) {
                            delay(intervalMs)
                            if (!syncStatus.value.isSyncing) {
                                syncNow(cfg, silent = true)
                            }
                        }
                    }
                }
            }
        }
    }

    fun toggleLivePolling() {
        val next = !livePollingEnabled.value
        livePollingEnabled.value = next
        syncStatus.value = syncStatus.value.copy(
            toastMessage = if (next) "Polling automático reanudado" else "Polling automático pausado"
        )
    }

    fun syncNow(overrideConfig: DtuConnectionConfig? = null, silent: Boolean = false) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true, errorFlag = false)
            val result = repo.syncOnce(overrideConfig)
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                errorFlag = !result.success,
                lastSyncMessage = result.message,
                lastLatencyMs = result.latencyMs,
                toastMessage = if (!silent) result.message else syncStatus.value.toastMessage
            )
            if (result.success) {
                repo.setDemoPreview(false)
            }
        }
    }

    fun saveDtuConfig(config: DtuConnectionConfig) {
        viewModelScope.launch {
            repo.saveDtuConfig(config)
            syncStatus.value = syncStatus.value.copy(toastMessage = "Configuración DTU guardada")
        }
    }

    fun setDemoPreview(enabled: Boolean) {
        viewModelScope.launch {
            repo.setDemoPreview(enabled)
            syncStatus.value = syncStatus.value.copy(
                toastMessage = if (enabled) "Vista previa activada (datos ilustrativos)" else "Vista previa desactivada"
            )
        }
    }

    fun setWorkMode(mode: WorkMode) {
        viewModelScope.launch {
            repo.saveWorkMode(mode)
            syncStatus.value = syncStatus.value.copy(toastMessage = "${mode.label} activado")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.prefs.saveThemeMode(mode) }
    }

    fun setRegionLabel(label: String) {
        viewModelScope.launch {
            repo.prefs.saveRegionLabel(label)
            syncStatus.value = syncStatus.value.copy(toastMessage = "Región actualizada")
        }
    }

    fun saveAlertSettings(settings: AlertSettings) {
        viewModelScope.launch { repo.prefs.saveAlertSettings(settings) }
    }

    fun saveChargeParameters(params: ChargeParameters) {
        viewModelScope.launch {
            repo.prefs.saveChargeParameters(params)
            syncStatus.value = syncStatus.value.copy(toastMessage = "Parámetros guardados")
        }
    }

    fun setTimeRange(range: TimeRange) {
        filters.value = filters.value.copy(timeRange = range)
    }

    fun setHistoryRange(range: HistoryRange) {
        filters.value = filters.value.copy(historyRange = range)
    }

    fun setStatsRange(range: StatsRange) {
        filters.value = filters.value.copy(statsRange = range)
    }

    fun setAlertCategory(category: AlertCategory) {
        filters.value = filters.value.copy(alertCategory = category)
    }

    fun markAllAlertsRead() {
        viewModelScope.launch { repo.markAllAlertsRead() }
    }

    fun sendTestPushNotification() {
        viewModelScope.launch {
            val sent = repo.triggerTestNotification(
                title = "MY HOME • Alerta de prueba",
                message = "Notificaciones push activas para tu inversor DTU WBS1-V001."
            )
            syncStatus.value = syncStatus.value.copy(
                toastMessage = if (sent) "Notificación push enviada" else "Concede permiso de notificaciones para recibir alertas push"
            )
        }
    }

    fun calibrateSensors() {
        viewModelScope.launch {
            val cfg = uiState.value.dtuConfig
            if (cfg.isConfigured) {
                syncNow(cfg, silent = false)
            } else {
                syncStatus.value = syncStatus.value.copy(
                    toastMessage = "Vincula tu DTU WBS1-V001 para calibrar lecturas en vivo"
                )
            }
        }
    }

    fun startLanScan() {
        if (syncStatus.value.isScanningLan) return
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(
                isScanningLan = true,
                lanScanProgress = 0f,
                discoveredDevices = emptyList()
            )
            val found = repo.scanLanDevices { progress ->
                syncStatus.value = syncStatus.value.copy(lanScanProgress = progress)
            }
            syncStatus.value = syncStatus.value.copy(
                isScanningLan = false,
                lanScanProgress = 1f,
                discoveredDevices = found,
                toastMessage = if (found.isEmpty()) {
                    "No se detectaron puertos 502/8899/80 en tu red local"
                } else {
                    "Se encontraron ${found.size} equipo(s) en tu red local"
                }
            )
        }
    }

    fun sendRemoteModbusCommand(registerHex: Int, value: Int, label: String) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true)
            val result = repo.writeModbusRegister(registerHex, value)
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                toastMessage = if (result.success) "$label aplicado: ${result.message}" else result.message
            )
        }
    }

    fun bleRequiredPermissions(): Array<String> = repo.bleRequiredPermissions()

    fun hasBlePermissions(): Boolean = repo.hasBlePermissions()

    fun refreshBleState() = repo.refreshBleState()

    fun startBleScan() {
        val err = repo.startBleScan()
        if (err != null) {
            syncStatus.value = syncStatus.value.copy(toastMessage = err)
        }
    }

    fun stopBleScan() = repo.stopBleScan()

    fun connectBleDevice(address: String, name: String) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(
                isSyncing = true,
                errorFlag = false,
                lastSyncMessage = "Conectando a ${name.ifBlank { address }}..."
            )
            val connected = repo.connectBle(address, name)
            val updatedConfig = uiState.value.dtuConfig.copy(
                protocol = SyncProtocol.BLUETOOTH_BLE,
                bleMacAddress = address,
                bleDeviceName = name
            )
            repo.saveDtuConfig(updatedConfig)
            if (connected) {
                syncNow(updatedConfig, silent = false)
            } else {
                syncStatus.value = syncStatus.value.copy(
                    isSyncing = false,
                    errorFlag = true,
                    lastSyncMessage = "No se pudo conectar por Bluetooth a ${name.ifBlank { address }}",
                    toastMessage = "No se pudo establecer enlace BLE con ${name.ifBlank { address }}"
                )
            }
        }
    }

    fun disconnectBle() {
        repo.disconnectBle()
        syncStatus.value = syncStatus.value.copy(
            errorFlag = false,
            lastSyncMessage = null,
            toastMessage = "Desconectado de Bluetooth BLE"
        )
    }

    fun selectBleCharacteristic(uuid: String, asWrite: Boolean) {
        repo.selectBleCharacteristic(uuid, asWrite)
        syncStatus.value = syncStatus.value.copy(
            toastMessage = if (asWrite) {
                "Canal TX asignado: ${uuid.take(8).uppercase()}"
            } else {
                "Canal RX/Notify asignado: ${uuid.take(8).uppercase()}"
            }
        )
    }

    fun clearBleLog() = repo.clearBleLog()

    fun sendBleRawHex(hex: String) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true)
            val result = repo.sendBleRawHex(hex)
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                errorFlag = !result.success,
                lastSyncMessage = result.message,
                lastLatencyMs = result.latencyMs,
                toastMessage = result.message
            )
            if (result.success && result.snapshot != null) {
                repo.setDemoPreview(false)
            }
        }
    }

    fun probeInv8851(isConfig: Boolean = false) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true, errorFlag = false)
            val result = repo.probeInv8851(isConfig)
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                errorFlag = !result.success,
                lastSyncMessage = result.message,
                lastLatencyMs = result.latencyMs,
                toastMessage = result.message
            )
            if (result.success && result.snapshot != null) {
                val cfg = uiState.value.dtuConfig
                if (cfg.registerPreset != com.example.data.model.RegisterPreset.INV_8851) {
                    repo.saveDtuConfig(cfg.copy(registerPreset = com.example.data.model.RegisterPreset.INV_8851))
                }
                repo.setDemoPreview(false)
            }
        }
    }

    fun readBleCharacteristic(uuid: String) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true)
            val result = repo.readBleCharacteristic(uuid)
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                toastMessage = result.message
            )
        }
    }

    fun autoProbeBle() {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true, errorFlag = false)
            val result = repo.autoProbeBle()
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                errorFlag = !result.success,
                lastSyncMessage = result.message,
                lastLatencyMs = result.latencyMs,
                toastMessage = result.message
            )
            if (result.success && result.snapshot != null) {
                val cfg = uiState.value.dtuConfig
                if (result.message.startsWith("0x8851") &&
                    cfg.registerPreset != com.example.data.model.RegisterPreset.INV_8851
                ) {
                    repo.saveDtuConfig(cfg.copy(registerPreset = com.example.data.model.RegisterPreset.INV_8851))
                }
                repo.setDemoPreview(false)
            }
        }
    }

    fun probeBleHolding(startAddr: Int) {
        viewModelScope.launch {
            syncStatus.value = syncStatus.value.copy(isSyncing = true)
            val result = repo.probeBleHolding(startAddr)
            syncStatus.value = syncStatus.value.copy(
                isSyncing = false,
                errorFlag = !result.success,
                lastSyncMessage = result.message,
                lastLatencyMs = result.latencyMs,
                toastMessage = result.message
            )
            if (result.success) {
                repo.setDemoPreview(false)
            }
        }
    }

    fun showToast(message: String) {
        syncStatus.value = syncStatus.value.copy(toastMessage = message)
    }

    fun resetAllData() {
        viewModelScope.launch {
            repo.resetAllData()
            syncStatus.value = BaseSyncState(false, null, 0L, false, "Datos restablecidos correctamente")
        }
    }

    fun clearToast() {
        syncStatus.value = syncStatus.value.copy(toastMessage = null)
    }

    private fun buildRealSeries(records: List<TelemetrySnapshot>, range: TimeRange): List<EnergyChartPoint> {
        if (records.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val windowMs = when (range) {
            TimeRange.DAY -> 24L * 3600_000L
            TimeRange.WEEK -> 7L * 24L * 3600_000L
            TimeRange.MONTH -> 30L * 24L * 3600_000L
        }
        val sdf = SimpleDateFormat(
            when (range) {
                TimeRange.DAY -> "HH:mm"
                TimeRange.WEEK -> "EEE"
                TimeRange.MONTH -> "d/M"
            },
            Locale("es")
        )
        return records.filter { it.timestampMs >= now - windowMs }
            .takeLast(12)
            .map {
                EnergyChartPoint(
                    label = sdf.format(Date(it.timestampMs)),
                    generated = if (range == TimeRange.DAY) it.pvPowerW / 1000f else it.generatedTodayKwh,
                    consumed = if (range == TimeRange.DAY) it.loadPowerW / 1000f else it.consumedTodayKwh
                )
            }
    }

    private fun buildRealHistory(records: List<TelemetrySnapshot>, range: HistoryRange): List<EnergyChartPoint> {
        val mappedRange = when (range) {
            HistoryRange.DAY -> TimeRange.DAY
            HistoryRange.WEEK -> TimeRange.WEEK
            HistoryRange.MONTH -> TimeRange.MONTH
        }
        return buildRealSeries(records, mappedRange)
    }

    private fun buildRealStats(records: List<TelemetrySnapshot>, range: StatsRange): List<EnergyChartPoint> {
        if (records.isEmpty()) return emptyList()
        val sdf = SimpleDateFormat(if (range == StatsRange.MONTHLY) "MMM" else "yyyy", Locale("es"))
        return records.groupBy { sdf.format(Date(it.timestampMs)) }
            .entries
            .toList()
            .takeLast(6)
            .map { (label, group) ->
                EnergyChartPoint(
                    label = label.replaceFirstChar { it.uppercase() },
                    generated = group.maxOf { it.generatedTodayKwh },
                    consumed = group.maxOf { it.consumedTodayKwh }
                )
            }
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}
