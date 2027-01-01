package com.example.data.model

enum class SyncProtocol(val label: String, val defaultPort: Int, val description: String) {
    BLUETOOTH_BLE(
        label = "Bluetooth BLE (Sin internet)",
        defaultPort = 0,
        description = "Conexión directa por Bluetooth Low Energy al módulo DTU WBS1-V001 sin necesitar Wi-Fi ni internet"
    ),
    MODBUS_TCP(
        label = "Modbus TCP",
        defaultPort = 502,
        description = "Lectura directa vía gateway RS485-WiFi/Ethernet en tu red local (puerto 502)"
    ),
    DTU_RTU_OVER_TCP(
        label = "DTU TCP (8899)",
        defaultPort = 8899,
        description = "Trama Modbus RTU transparente sobre TCP para módulos Wi-Fi DTU compatibles (puerto 8899)"
    ),
    HTTP_JSON_API(
        label = "API HTTP / ESPHome",
        defaultPort = 80,
        description = "Endpoint local JSON (ej. puente ESPHome, Node-RED o servidor local)"
    )
}

enum class RegisterPreset(val label: String, val startAddress: Int, val registerCount: Int) {
    INV_8851(
        label = "Protocolo 0x8851 (DTU WBS1-V001 / PowMr)",
        startAddress = 0x0000,
        registerCount = 0
    ),
    HYBRID_SRNE_POWMR(
        label = "Híbrido SRNE / PowMr Modbus (0x0100)",
        startAddress = 0x0100,
        registerCount = 16
    ),
    GENERIC_HOLDING(
        label = "Genérico 48V Modbus (0x0000)",
        startAddress = 0x0000,
        registerCount = 20
    ),
    CUSTOM(
        label = "Dirección personalizada",
        startAddress = 0x0100,
        registerCount = 16
    )
}

enum class WorkMode(val label: String, val subtitle: String) {
    SOLAR("Modo solar", "Prioriza energía fotovoltaica y batería"),
    HYBRID("Modo híbrido", "Combina solar, batería y red eléctrica"),
    BATTERY_BACKUP("Respaldo batería", "Mantiene carga para cortes eléctricos")
}

enum class ThemeMode(val label: String) {
    DARK("Oscuro esmeralda"),
    LIGHT("Claro solar"),
    SYSTEM("Seguir sistema")
}

enum class TimeRange(val label: String) {
    DAY("Hoy"),
    WEEK("Semana"),
    MONTH("Mes")
}

enum class HistoryRange(val label: String) {
    DAY("Día"),
    WEEK("Semana"),
    MONTH("Mes")
}

enum class StatsRange(val label: String) {
    MONTHLY("Mensual"),
    ANNUAL("Anual")
}

enum class AlertCategory(val label: String) {
    ALL("Todas"),
    SYSTEM("Sistema"),
    BATTERY("Batería")
}

enum class AlertSeverity {
    SUCCESS, WARNING, INFO, CRITICAL
}

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    ONLINE,
    ERROR,
    DEMO_PREVIEW
}

data class DtuConnectionConfig(
    val deviceName: String = "Inversor Híbrido",
    val dtuModel: String = "DTU WBS1-V001",
    val protocol: SyncProtocol = SyncProtocol.BLUETOOTH_BLE,
    val registerPreset: RegisterPreset = RegisterPreset.INV_8851,
    val bleMacAddress: String = "",
    val bleDeviceName: String = "",
    val host: String = "",
    val port: Int = 502,
    val slaveId: Int = 1,
    val customStartAddress: Int = 0x0100,
    val httpUrl: String = "",
    val apiToken: String = "",
    val pollIntervalSeconds: Int = 4,
    val autoSyncEnabled: Boolean = true
) {
    val isConfigured: Boolean
        get() = when (protocol) {
            SyncProtocol.BLUETOOTH_BLE -> bleMacAddress.isNotBlank()
            SyncProtocol.HTTP_JSON_API -> httpUrl.isNotBlank()
            SyncProtocol.MODBUS_TCP, SyncProtocol.DTU_RTU_OVER_TCP -> host.isNotBlank() && port in 1..65535
        }
}

data class AlertSettings(
    val pushEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val highBatteryNotify: Boolean = true,
    val highTempThreshold: Int = 45,
    val gridOutageAlert: Boolean = true,
    val disconnectAlert: Boolean = true
)

data class ChargeParameters(
    val maxChargeCurrentA: Int = 60,
    val bulkVoltageV: Float = 56.4f,
    val floatVoltageV: Float = 54.0f,
    val lowCutoffVoltageV: Float = 44.0f,
    val gridFrequencyHz: Int = 60,
    val energyTariffPerKwh: Float = 0.22f,
    val currencySymbol: String = "$"
)

data class TelemetrySnapshot(
    val timestampMs: Long = System.currentTimeMillis(),
    val generatedTodayKwh: Float = 0f,
    val consumedTodayKwh: Float = 0f,
    val gridImportTodayKwh: Float = 0f,
    val selfConsumptionPercent: Int = 0,
    val pvPowerW: Int = 0,
    val pvVoltageV: Float = 0f,
    val pvCurrentA: Float = 0f,
    val loadPowerW: Int = 0,
    val gridPowerW: Int = 0,
    val gridVoltageV: Float = 0f,
    val gridOnline: Boolean = false,
    val batterySocPercent: Int = 0,
    val batteryVoltageV: Float = 0f,
    val batteryPowerW: Int = 0,
    val batteryTempC: Int = 0,
    val estimatedAutonomyMinutes: Int = 0,
    val isCharging: Boolean = false,
    val inverterOnline: Boolean = false,
    val inverterTempC: Int = 0,
    val isDemoData: Boolean = false
)

data class EnergyChartPoint(
    val label: String,
    val generated: Float,
    val consumed: Float
)

data class AlertItem(
    val id: Long = 0,
    val title: String,
    val message: String,
    val timestampMs: Long,
    val category: AlertCategory,
    val severity: AlertSeverity,
    val isRead: Boolean = false
)

data class SyncResult(
    val success: Boolean,
    val snapshot: TelemetrySnapshot? = null,
    val message: String,
    val latencyMs: Long = 0L
)
