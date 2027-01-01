package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AlertSettings
import com.example.data.model.ChargeParameters
import com.example.data.model.DtuConnectionConfig
import com.example.data.model.RegisterPreset
import com.example.data.model.SyncProtocol
import com.example.data.model.ThemeMode
import com.example.data.model.WorkMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "my_home_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val PROTOCOL = stringPreferencesKey("sync_protocol")
        val REGISTER_PRESET = stringPreferencesKey("register_preset")
        val BLE_MAC = stringPreferencesKey("ble_mac_address")
        val BLE_NAME = stringPreferencesKey("ble_device_name")
        val HOST = stringPreferencesKey("dtu_host")
        val PORT = intPreferencesKey("dtu_port")
        val SLAVE_ID = intPreferencesKey("dtu_slave_id")
        val CUSTOM_START_ADDR = intPreferencesKey("dtu_custom_start_addr")
        val HTTP_URL = stringPreferencesKey("dtu_http_url")
        val API_TOKEN = stringPreferencesKey("dtu_api_token")
        val POLL_INTERVAL = intPreferencesKey("dtu_poll_interval")
        val AUTO_SYNC = booleanPreferencesKey("dtu_auto_sync")

        val WORK_MODE = stringPreferencesKey("work_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEMO_PREVIEW = booleanPreferencesKey("demo_preview")
        val REGION_LABEL = stringPreferencesKey("region_label")

        val PUSH_ENABLED = booleanPreferencesKey("push_enabled")
        val LOW_BATT_THRESHOLD = intPreferencesKey("low_batt_threshold")
        val HIGH_BATT_NOTIFY = booleanPreferencesKey("high_batt_notify")
        val HIGH_TEMP_THRESHOLD = intPreferencesKey("high_temp_threshold")
        val GRID_OUTAGE_ALERT = booleanPreferencesKey("grid_outage_alert")
        val DISCONNECT_ALERT = booleanPreferencesKey("disconnect_alert")

        val MAX_CHARGE_CURRENT = intPreferencesKey("max_charge_current")
        val BULK_VOLTAGE = floatPreferencesKey("bulk_voltage")
        val FLOAT_VOLTAGE = floatPreferencesKey("float_voltage")
        val CUTOFF_VOLTAGE = floatPreferencesKey("cutoff_voltage")
        val GRID_FREQ_HZ = intPreferencesKey("grid_freq_hz")
        val ENERGY_TARIFF = floatPreferencesKey("energy_tariff")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
    }

    val dtuConfig: Flow<DtuConnectionConfig> = context.dataStore.data.map { prefs ->
        DtuConnectionConfig(
            deviceName = prefs[Keys.DEVICE_NAME] ?: "Inversor Híbrido",
            dtuModel = "DTU WBS1-V001",
            protocol = prefs[Keys.PROTOCOL]?.let { runCatching { SyncProtocol.valueOf(it) }.getOrNull() }
                ?: SyncProtocol.BLUETOOTH_BLE,
            registerPreset = prefs[Keys.REGISTER_PRESET]?.let { runCatching { RegisterPreset.valueOf(it) }.getOrNull() }
                ?: RegisterPreset.INV_8851,
            bleMacAddress = prefs[Keys.BLE_MAC] ?: "",
            bleDeviceName = prefs[Keys.BLE_NAME] ?: "",
            host = prefs[Keys.HOST] ?: "",
            port = prefs[Keys.PORT] ?: 502,
            slaveId = prefs[Keys.SLAVE_ID] ?: 1,
            customStartAddress = prefs[Keys.CUSTOM_START_ADDR] ?: 0x0100,
            httpUrl = prefs[Keys.HTTP_URL] ?: "",
            apiToken = prefs[Keys.API_TOKEN] ?: "",
            pollIntervalSeconds = (prefs[Keys.POLL_INTERVAL] ?: 4).coerceIn(2, 300),
            autoSyncEnabled = prefs[Keys.AUTO_SYNC] ?: true
        )
    }

    val workMode: Flow<WorkMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.WORK_MODE]?.let { runCatching { WorkMode.valueOf(it) }.getOrNull() } ?: WorkMode.SOLAR
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK
    }

    val demoPreviewEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DEMO_PREVIEW] ?: false
    }

    val regionLabel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.REGION_LABEL] ?: "Español (Latam / ES)"
    }

    val alertSettings: Flow<AlertSettings> = context.dataStore.data.map { prefs ->
        AlertSettings(
            pushEnabled = prefs[Keys.PUSH_ENABLED] ?: true,
            lowBatteryThreshold = prefs[Keys.LOW_BATT_THRESHOLD] ?: 20,
            highBatteryNotify = prefs[Keys.HIGH_BATT_NOTIFY] ?: true,
            highTempThreshold = prefs[Keys.HIGH_TEMP_THRESHOLD] ?: 45,
            gridOutageAlert = prefs[Keys.GRID_OUTAGE_ALERT] ?: true,
            disconnectAlert = prefs[Keys.DISCONNECT_ALERT] ?: true
        )
    }

    val chargeParameters: Flow<ChargeParameters> = context.dataStore.data.map { prefs ->
        ChargeParameters(
            maxChargeCurrentA = prefs[Keys.MAX_CHARGE_CURRENT] ?: 60,
            bulkVoltageV = prefs[Keys.BULK_VOLTAGE] ?: 56.4f,
            floatVoltageV = prefs[Keys.FLOAT_VOLTAGE] ?: 54.0f,
            lowCutoffVoltageV = prefs[Keys.CUTOFF_VOLTAGE] ?: 44.0f,
            gridFrequencyHz = prefs[Keys.GRID_FREQ_HZ] ?: 60,
            energyTariffPerKwh = prefs[Keys.ENERGY_TARIFF] ?: 0.22f,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "$"
        )
    }

    suspend fun saveDtuConfig(config: DtuConnectionConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEVICE_NAME] = config.deviceName.trim().ifEmpty { "Inversor Híbrido" }
            prefs[Keys.PROTOCOL] = config.protocol.name
            prefs[Keys.REGISTER_PRESET] = config.registerPreset.name
            prefs[Keys.BLE_MAC] = config.bleMacAddress.trim()
            prefs[Keys.BLE_NAME] = config.bleDeviceName.trim()
            prefs[Keys.HOST] = config.host.trim()
            prefs[Keys.PORT] = config.port.coerceIn(1, 65535)
            prefs[Keys.SLAVE_ID] = config.slaveId.coerceIn(1, 247)
            prefs[Keys.CUSTOM_START_ADDR] = config.customStartAddress.coerceIn(0, 0xFFFF)
            prefs[Keys.HTTP_URL] = config.httpUrl.trim()
            prefs[Keys.API_TOKEN] = config.apiToken.trim()
            prefs[Keys.POLL_INTERVAL] = config.pollIntervalSeconds.coerceIn(2, 300)
            prefs[Keys.AUTO_SYNC] = config.autoSyncEnabled
        }
    }

    suspend fun saveWorkMode(mode: WorkMode) {
        context.dataStore.edit { it[Keys.WORK_MODE] = mode.name }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDemoPreviewEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEMO_PREVIEW] = enabled }
    }

    suspend fun saveRegionLabel(label: String) {
        context.dataStore.edit { it[Keys.REGION_LABEL] = label }
    }

    suspend fun saveAlertSettings(settings: AlertSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PUSH_ENABLED] = settings.pushEnabled
            prefs[Keys.LOW_BATT_THRESHOLD] = settings.lowBatteryThreshold.coerceIn(5, 50)
            prefs[Keys.HIGH_BATT_NOTIFY] = settings.highBatteryNotify
            prefs[Keys.HIGH_TEMP_THRESHOLD] = settings.highTempThreshold.coerceIn(30, 75)
            prefs[Keys.GRID_OUTAGE_ALERT] = settings.gridOutageAlert
            prefs[Keys.DISCONNECT_ALERT] = settings.disconnectAlert
        }
    }

    suspend fun saveChargeParameters(params: ChargeParameters) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MAX_CHARGE_CURRENT] = params.maxChargeCurrentA.coerceIn(10, 140)
            prefs[Keys.BULK_VOLTAGE] = params.bulkVoltageV.coerceIn(12f, 62f)
            prefs[Keys.FLOAT_VOLTAGE] = params.floatVoltageV.coerceIn(12f, 60f)
            prefs[Keys.CUTOFF_VOLTAGE] = params.lowCutoffVoltageV.coerceIn(10f, 52f)
            prefs[Keys.GRID_FREQ_HZ] = if (params.gridFrequencyHz == 50) 50 else 60
            prefs[Keys.ENERGY_TARIFF] = params.energyTariffPerKwh.coerceIn(0.01f, 5.0f)
            prefs[Keys.CURRENCY_SYMBOL] = params.currencySymbol.trim().ifEmpty { "$" }
        }
    }

    suspend fun resetAllSettings() {
        context.dataStore.edit { it.clear() }
    }
}
