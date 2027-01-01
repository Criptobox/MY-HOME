package com.example.data

import android.content.Context
import com.example.data.bluetooth.BleConnectionStatus
import com.example.data.bluetooth.BleDtuClient
import com.example.data.bluetooth.BleScannedDevice
import com.example.data.local.AlertEntity
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.TelemetryEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertItem
import com.example.data.model.AlertSettings
import com.example.data.model.AlertSeverity
import com.example.data.model.ChargeParameters
import com.example.data.model.DtuConnectionConfig
import com.example.data.model.EnergyChartPoint
import com.example.data.model.HistoryRange
import com.example.data.model.StatsRange
import com.example.data.model.SyncProtocol
import com.example.data.model.SyncResult
import com.example.data.model.TelemetrySnapshot
import com.example.data.model.ThemeMode
import com.example.data.model.TimeRange
import com.example.data.model.WorkMode
import com.example.data.network.DiscoveredDevice
import com.example.data.network.DtuHttpClient
import com.example.data.network.DtuModbusClient
import com.example.data.network.LanDeviceScanner
import com.example.data.notifications.InverterSyncWorker
import com.example.data.notifications.NotificationHelper
import com.example.widget.MyHomeEnergyWidget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class EnergyRepository private constructor(private val appContext: Context) {

    private val db = AppDatabase.getInstance(appContext)
    private val dao = db.energyDao()
    val prefs = PreferencesManager(appContext)
    private val modbusClient = DtuModbusClient()
    private val httpClient = DtuHttpClient()
    private val lanScanner = LanDeviceScanner()
    private val bleClient = BleDtuClient(appContext)

    val bleStatus: StateFlow<BleConnectionStatus> = bleClient.status
    val bleScannedDevices: StateFlow<List<BleScannedDevice>> = bleClient.scannedDevices

    val dtuConfig: Flow<DtuConnectionConfig> = prefs.dtuConfig
    val workMode: Flow<WorkMode> = prefs.workMode
    val themeMode: Flow<ThemeMode> = prefs.themeMode
    val demoPreviewEnabled: Flow<Boolean> = prefs.demoPreviewEnabled
    val regionLabel: Flow<String> = prefs.regionLabel
    val alertSettings: Flow<AlertSettings> = prefs.alertSettings
    val chargeParameters: Flow<ChargeParameters> = prefs.chargeParameters

    val latestTelemetry: Flow<TelemetrySnapshot?> = dao.observeLatestTelemetry().map { it?.toSnapshot() }
    val recentTelemetryRecords: Flow<List<TelemetrySnapshot>> = dao.observeTelemetrySince(
        System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
    ).map { list -> list.map { it.toSnapshot() } }

    val alerts: Flow<List<AlertItem>> = dao.observeAlerts().map { list ->
        list.map { it.toModel() }
    }
    val unreadAlertCount: Flow<Int> = dao.observeUnreadAlertCount()

    suspend fun syncOnce(overrideConfig: DtuConnectionConfig? = null): SyncResult {
        val config = overrideConfig ?: prefs.dtuConfig.first()
        val settings = prefs.alertSettings.first()
        val previous = dao.getLatestTelemetry()?.toSnapshot()

        val result = when (config.protocol) {
            SyncProtocol.BLUETOOTH_BLE -> bleClient.readTelemetry(config)
            SyncProtocol.MODBUS_TCP, SyncProtocol.DTU_RTU_OVER_TCP -> modbusClient.readTelemetry(config)
            SyncProtocol.HTTP_JSON_API -> httpClient.fetchTelemetry(config)
        }

        if (result.success && result.snapshot != null) {
            val snap = result.snapshot
            dao.insertTelemetry(snap.toEntity())
            evaluateAlerts(previous, snap, settings, config)
            MyHomeEnergyWidget.updateFromSnapshot(appContext, snap, "En línea")
        } else if (!result.success && settings.disconnectAlert && previous?.inverterOnline == true) {
            addAndNotifyAlert(
                title = "Conexión perdida (${config.dtuModel})",
                message = result.message,
                category = AlertCategory.SYSTEM,
                severity = AlertSeverity.WARNING,
                push = settings.pushEnabled,
                notificationId = 2001
            )
        }

        return result
    }

    suspend fun syncFromBackgroundWorker(): Boolean {
        val config = prefs.dtuConfig.first()
        if (!config.autoSyncEnabled || !config.isConfigured) return true
        return syncOnce(config).success
    }

    suspend fun saveDtuConfig(config: DtuConnectionConfig) {
        prefs.saveDtuConfig(config)
        InverterSyncWorker.schedule(
            context = appContext,
            enabled = config.autoSyncEnabled && config.isConfigured,
            requireNetwork = config.protocol != SyncProtocol.BLUETOOTH_BLE
        )
    }

    fun bleRequiredPermissions(): Array<String> = bleClient.requiredPermissions()

    fun hasBlePermissions(): Boolean = bleClient.hasPermissions()

    fun refreshBleState() = bleClient.refreshAdapterState()

    fun startBleScan(): String? = bleClient.startScan()

    fun stopBleScan() = bleClient.stopScan()

    suspend fun connectBle(address: String, name: String): Boolean = bleClient.connect(address, name)

    fun disconnectBle() = bleClient.disconnect()

    fun selectBleCharacteristic(uuid: String, asWrite: Boolean) = bleClient.selectCharacteristic(uuid, asWrite)

    fun clearBleLog() = bleClient.clearLog()

    suspend fun sendBleRawHex(hex: String): SyncResult {
        val result = bleClient.sendRawHex(hex)
        if (result.success && result.snapshot != null) {
            dao.insertTelemetry(result.snapshot.toEntity())
            MyHomeEnergyWidget.updateFromSnapshot(appContext, result.snapshot, "En línea")
        }
        return result
    }

    suspend fun probeInv8851(isConfig: Boolean = false): SyncResult {
        val result = bleClient.probeInv8851(isConfig)
        if (result.success && result.snapshot != null) {
            dao.insertTelemetry(result.snapshot.toEntity())
            MyHomeEnergyWidget.updateFromSnapshot(appContext, result.snapshot, "En línea")
        }
        return result
    }

    suspend fun readBleCharacteristic(uuid: String): SyncResult = bleClient.readCharacteristicByUuid(uuid)

    suspend fun autoProbeBle(): SyncResult {
        val config = prefs.dtuConfig.first()
        val result = bleClient.autoProbeAll(config)
        if (result.success && result.snapshot != null) {
            dao.insertTelemetry(result.snapshot.toEntity())
            MyHomeEnergyWidget.updateFromSnapshot(appContext, result.snapshot, "En línea")
        }
        return result
    }

    suspend fun probeBleHolding(startAddr: Int): SyncResult {
        val config = prefs.dtuConfig.first()
        val result = bleClient.probeReadHolding(config, startAddr)
        if (result.success && result.snapshot != null) {
            dao.insertTelemetry(result.snapshot.toEntity())
            MyHomeEnergyWidget.updateFromSnapshot(appContext, result.snapshot, "En línea")
        }
        return result
    }

    suspend fun scanLanDevices(onProgress: (Float) -> Unit): List<DiscoveredDevice> {
        return lanScanner.scanLocalSubnet(appContext, onProgress)
    }

    suspend fun writeModbusRegister(registerAddress: Int, value: Int): SyncResult {
        val config = prefs.dtuConfig.first()
        val result = when (config.protocol) {
            SyncProtocol.BLUETOOTH_BLE -> bleClient.writeSingleRegister(config, registerAddress, value)
            SyncProtocol.MODBUS_TCP, SyncProtocol.DTU_RTU_OVER_TCP -> modbusClient.writeSingleRegister(config, registerAddress, value)
            SyncProtocol.HTTP_JSON_API -> SyncResult(
                success = false,
                message = "La escritura Modbus FC 0x06 solo está disponible por Bluetooth BLE, Modbus TCP o DTU TCP."
            )
        }
        if (result.success) {
            addAndNotifyAlert(
                title = "Comando remoto enviado",
                message = result.message,
                category = AlertCategory.SYSTEM,
                severity = AlertSeverity.SUCCESS,
                push = false,
                notificationId = 2010
            )
        }
        return result
    }

    suspend fun setDemoPreview(enabled: Boolean) {
        prefs.setDemoPreviewEnabled(enabled)
        if (enabled) {
            MyHomeEnergyWidget.updateFromSnapshot(appContext, buildDemoSnapshot(), "Modo Demo")
        } else {
            val latest = dao.getLatestTelemetry()?.toSnapshot()
            MyHomeEnergyWidget.updateFromSnapshot(appContext, latest, if (latest != null) "En línea" else "Sin vincular")
        }
        if (enabled) {
            val existingAlerts = dao.observeAlerts().first()
            if (existingAlerts.isEmpty()) {
                val now = System.currentTimeMillis()
                dao.insertAlert(
                    AlertEntity(
                        title = "Sistema estable (Vista previa)",
                        message = "Mostrando datos ilustrativos de referencia mientras vinculas tu DTU WBS1-V001.",
                        timestampMs = now - 35 * 60_000L,
                        category = AlertCategory.SYSTEM.name,
                        severity = AlertSeverity.SUCCESS.name,
                        isRead = false
                    )
                )
                dao.insertAlert(
                    AlertEntity(
                        title = "Batería al 78%",
                        message = "Cargando con excedente solar (+1 690 W). Temperatura óptima de 32 °C.",
                        timestampMs = now - 95 * 60_000L,
                        category = AlertCategory.BATTERY.name,
                        severity = AlertSeverity.WARNING.name,
                        isRead = false
                    )
                )
                dao.insertAlert(
                    AlertEntity(
                        title = "Modo solar activado",
                        message = "Autoconsumo optimizado al 98% para la jornada.",
                        timestampMs = now - 160 * 60_000L,
                        category = AlertCategory.SYSTEM.name,
                        severity = AlertSeverity.INFO.name,
                        isRead = true
                    )
                )
            }
        }
    }

    suspend fun saveWorkMode(mode: WorkMode) {
        prefs.saveWorkMode(mode)
        addAndNotifyAlert(
            title = "${mode.label} activado",
            message = mode.subtitle,
            category = AlertCategory.SYSTEM,
            severity = AlertSeverity.INFO,
            push = false,
            notificationId = 1004
        )
    }

    suspend fun markAllAlertsRead() = dao.markAllAlertsRead()

    suspend fun triggerTestNotification(title: String, message: String): Boolean {
        dao.insertAlert(
            AlertEntity(
                title = title,
                message = message,
                timestampMs = System.currentTimeMillis(),
                category = AlertCategory.SYSTEM.name,
                severity = AlertSeverity.INFO.name,
                isRead = false
            )
        )
        return NotificationHelper.showEnergyAlert(
            context = appContext,
            notificationId = (System.currentTimeMillis() and 0x7FFF).toInt(),
            title = title,
            message = message
        )
    }

    suspend fun resetAllData() {
        dao.clearTelemetry()
        dao.clearAlerts()
        prefs.resetAllSettings()
        InverterSyncWorker.schedule(appContext, false)
    }

    private suspend fun evaluateAlerts(
        prev: TelemetrySnapshot?,
        curr: TelemetrySnapshot,
        settings: AlertSettings,
        config: DtuConnectionConfig
    ) {
        if (prev != null && prev.batterySocPercent > settings.lowBatteryThreshold &&
            curr.batterySocPercent <= settings.lowBatteryThreshold
        ) {
            addAndNotifyAlert(
                title = "Batería baja (${curr.batterySocPercent}%)",
                message = "La batería bajó del umbral configurado (${settings.lowBatteryThreshold}%).",
                category = AlertCategory.BATTERY,
                severity = AlertSeverity.WARNING,
                push = settings.pushEnabled,
                notificationId = 2002
            )
        }

        if (settings.highBatteryNotify && prev != null &&
            prev.batterySocPercent < 98 && curr.batterySocPercent >= 98
        ) {
            addAndNotifyAlert(
                title = "Batería casi llena (${curr.batterySocPercent}%)",
                message = "Tu sistema ${config.dtuModel} alcanzó la carga óptima.",
                category = AlertCategory.BATTERY,
                severity = AlertSeverity.SUCCESS,
                push = settings.pushEnabled,
                notificationId = 2003
            )
        }

        if (curr.batteryTempC >= settings.highTempThreshold &&
            (prev == null || prev.batteryTempC < settings.highTempThreshold)
        ) {
            addAndNotifyAlert(
                title = "Temperatura elevada (${curr.batteryTempC} °C)",
                message = "Revisa la ventilación del inversor y del banco de baterías.",
                category = AlertCategory.BATTERY,
                severity = AlertSeverity.CRITICAL,
                push = settings.pushEnabled,
                notificationId = 2004
            )
        }

        if (settings.gridOutageAlert && prev != null && prev.gridOnline && !curr.gridOnline) {
            addAndNotifyAlert(
                title = "Corte de red eléctrica",
                message = "MY HOME cambió a respaldo por batería (${curr.batterySocPercent}%).",
                category = AlertCategory.SYSTEM,
                severity = AlertSeverity.CRITICAL,
                push = settings.pushEnabled,
                notificationId = 2005
            )
        }

        if (prev == null || !prev.inverterOnline) {
            addAndNotifyAlert(
                title = "Equipo sincronizado",
                message = "Conectado con ${config.dtuModel}. Batería al ${curr.batterySocPercent}%.",
                category = AlertCategory.SYSTEM,
                severity = AlertSeverity.SUCCESS,
                push = false,
                notificationId = 2006
            )
        }
    }

    private suspend fun addAndNotifyAlert(
        title: String,
        message: String,
        category: AlertCategory,
        severity: AlertSeverity,
        push: Boolean,
        notificationId: Int
    ) {
        dao.insertAlert(
            AlertEntity(
                title = title,
                message = message,
                timestampMs = System.currentTimeMillis(),
                category = category.name,
                severity = severity.name,
                isRead = false
            )
        )
        if (push) {
            NotificationHelper.showEnergyAlert(
                context = appContext,
                notificationId = notificationId,
                title = title,
                message = message
            )
        }
    }

    // Explicit illustrative preview snapshot ONLY used when the user explicitly turns on Vista Previa / Modo Demo
    fun buildDemoSnapshot(): TelemetrySnapshot = TelemetrySnapshot(
        timestampMs = System.currentTimeMillis(),
        generatedTodayKwh = 21.0f,
        consumedTodayKwh = 6.1f,
        gridImportTodayKwh = 0.1f,
        selfConsumptionPercent = 98,
        pvPowerW = 2550,
        pvVoltageV = 321f,
        pvCurrentA = 7.9f,
        loadPowerW = 860,
        gridPowerW = 0,
        gridVoltageV = 0f,
        gridOnline = false,
        batterySocPercent = 78,
        batteryVoltageV = 52.7f,
        batteryPowerW = 1690,
        batteryTempC = 32,
        estimatedAutonomyMinutes = 261, // 4 h 21 min
        isCharging = true,
        inverterOnline = true,
        inverterTempC = 38,
        isDemoData = true
    )

    fun buildDemoSeries(range: TimeRange): List<EnergyChartPoint> = when (range) {
        TimeRange.DAY -> listOf(
            EnergyChartPoint("6am", 0.35f, 0.55f),
            EnergyChartPoint("8am", 0.90f, 0.65f),
            EnergyChartPoint("10am", 1.75f, 1.15f),
            EnergyChartPoint("12pm", 2.45f, 1.90f),
            EnergyChartPoint("2pm", 2.25f, 1.70f),
            EnergyChartPoint("4pm", 1.85f, 1.45f),
            EnergyChartPoint("6pm", 1.15f, 1.50f),
            EnergyChartPoint("9pm", 0.45f, 1.05f),
            EnergyChartPoint("12am", 0.18f, 0.80f)
        )
        TimeRange.WEEK -> listOf(
            EnergyChartPoint("Lun", 18.4f, 11.2f),
            EnergyChartPoint("Mar", 21.0f, 12.6f),
            EnergyChartPoint("Mié", 16.5f, 10.8f),
            EnergyChartPoint("Jue", 22.8f, 13.4f),
            EnergyChartPoint("Vie", 19.6f, 12.1f),
            EnergyChartPoint("Sáb", 24.1f, 14.9f),
            EnergyChartPoint("Dom", 25.4f, 17.4f)
        )
        TimeRange.MONTH -> listOf(
            EnergyChartPoint("Sem 1", 142f, 88f),
            EnergyChartPoint("Sem 2", 158f, 94f),
            EnergyChartPoint("Sem 3", 149f, 91f),
            EnergyChartPoint("Sem 4", 171f, 102f)
        )
    }

    fun buildDemoHistory(range: HistoryRange): List<EnergyChartPoint> = when (range) {
        HistoryRange.DAY -> listOf(
            EnergyChartPoint("Lun", 16.2f, 7.8f),
            EnergyChartPoint("Mar", 15.1f, 6.4f),
            EnergyChartPoint("Mié", 12.8f, 14.6f),
            EnergyChartPoint("Jue", 14.9f, 7.2f),
            EnergyChartPoint("Vie", 13.2f, 10.5f),
            EnergyChartPoint("Sáb", 15.8f, 8.9f),
            EnergyChartPoint("Dom", 16.8f, 11.1f)
        )
        HistoryRange.WEEK -> listOf(
            EnergyChartPoint("S1", 112f, 68f),
            EnergyChartPoint("S2", 138f, 84f),
            EnergyChartPoint("S3", 147f, 92f),
            EnergyChartPoint("S4", 129f, 78f)
        )
        HistoryRange.MONTH -> listOf(
            EnergyChartPoint("Ene", 498f, 342f),
            EnergyChartPoint("Feb", 542f, 360f),
            EnergyChartPoint("Mar", 588f, 378f),
            EnergyChartPoint("Abr", 620f, 395f)
        )
    }

    fun buildDemoStats(range: StatsRange): List<EnergyChartPoint> = when (range) {
        StatsRange.MONTHLY -> listOf(
            EnergyChartPoint("Ene", 420f, 290f),
            EnergyChartPoint("Feb", 510f, 310f),
            EnergyChartPoint("Mar", 480f, 305f),
            EnergyChartPoint("Abr", 620.5f, 340f)
        )
        StatsRange.ANNUAL -> listOf(
            EnergyChartPoint("2023", 4820f, 3140f),
            EnergyChartPoint("2024", 5460f, 3290f),
            EnergyChartPoint("2025", 6180f, 3410f),
            EnergyChartPoint("2026", 6940f, 3550f)
        )
    }

    companion object {
        @Volatile
        private var instance: EnergyRepository? = null

        fun getInstance(context: Context): EnergyRepository {
            return instance ?: synchronized(this) {
                instance ?: EnergyRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}

private fun TelemetryEntity.toSnapshot() = TelemetrySnapshot(
    timestampMs = timestampMs,
    generatedTodayKwh = generatedTodayKwh,
    consumedTodayKwh = consumedTodayKwh,
    gridImportTodayKwh = gridImportTodayKwh,
    selfConsumptionPercent = selfConsumptionPercent,
    pvPowerW = pvPowerW,
    pvVoltageV = pvVoltageV,
    pvCurrentA = pvCurrentA,
    loadPowerW = loadPowerW,
    gridPowerW = gridPowerW,
    gridVoltageV = gridVoltageV,
    gridOnline = gridOnline,
    batterySocPercent = batterySocPercent,
    batteryVoltageV = batteryVoltageV,
    batteryPowerW = batteryPowerW,
    batteryTempC = batteryTempC,
    estimatedAutonomyMinutes = estimatedAutonomyMinutes,
    isCharging = isCharging,
    inverterOnline = true,
    inverterTempC = inverterTempC,
    isDemoData = false
)

private fun TelemetrySnapshot.toEntity() = TelemetryEntity(
    timestampMs = timestampMs,
    generatedTodayKwh = generatedTodayKwh,
    consumedTodayKwh = consumedTodayKwh,
    gridImportTodayKwh = gridImportTodayKwh,
    selfConsumptionPercent = selfConsumptionPercent,
    pvPowerW = pvPowerW,
    pvVoltageV = pvVoltageV,
    pvCurrentA = pvCurrentA,
    loadPowerW = loadPowerW,
    gridPowerW = gridPowerW,
    gridVoltageV = gridVoltageV,
    gridOnline = gridOnline,
    batterySocPercent = batterySocPercent,
    batteryVoltageV = batteryVoltageV,
    batteryPowerW = batteryPowerW,
    batteryTempC = batteryTempC,
    estimatedAutonomyMinutes = estimatedAutonomyMinutes,
    isCharging = isCharging,
    inverterTempC = inverterTempC
)

private fun AlertEntity.toModel() = AlertItem(
    id = id,
    title = title,
    message = message,
    timestampMs = timestampMs,
    category = runCatching { AlertCategory.valueOf(category) }.getOrDefault(AlertCategory.SYSTEM),
    severity = runCatching { AlertSeverity.valueOf(severity) }.getOrDefault(AlertSeverity.INFO),
    isRead = isRead
)
