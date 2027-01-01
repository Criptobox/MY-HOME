package com.example.data.network

import com.example.data.model.DtuConnectionConfig
import com.example.data.model.SyncResult
import com.example.data.model.TelemetrySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real HTTP JSON client for polling local REST endpoints (ESPHome, Node-RED, Home Assistant bridge,
 * or custom local DTU proxy servers returning solar inverter telemetry JSON).
 */
class DtuHttpClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun fetchTelemetry(config: DtuConnectionConfig): SyncResult = withContext(Dispatchers.IO) {
        val rawUrl = config.httpUrl.trim()
        if (rawUrl.isBlank()) {
            return@withContext SyncResult(
                success = false,
                message = "Ingresa la URL HTTP local del puente o API (ej. http://192.168.1.50/status)."
            )
        }
        val normalizedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "http://$rawUrl"
        }

        val startTime = System.currentTimeMillis()
        try {
            val requestBuilder = Request.Builder().url(normalizedUrl).get()
            if (config.apiToken.isNotBlank()) {
                requestBuilder.header("Authorization", "Bearer ${config.apiToken.trim()}")
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                val latency = System.currentTimeMillis() - startTime
                if (!response.isSuccessful) {
                    return@withContext SyncResult(
                        success = false,
                        latencyMs = latency,
                        message = "Error HTTP ${response.code} desde $normalizedUrl"
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext SyncResult(
                        success = false,
                        latencyMs = latency,
                        message = "Respuesta vacía del endpoint."
                    )
                }
                val snapshot = parseJsonTelemetry(body)
                SyncResult(
                    success = true,
                    snapshot = snapshot,
                    latencyMs = latency,
                    message = "Datos recibidos desde API (${latency} ms)"
                )
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startTime
            SyncResult(
                success = false,
                latencyMs = latency,
                message = "Error al conectar con la API: ${e.localizedMessage ?: "Red inaccesible"}"
            )
        }
    }

    private fun parseJsonTelemetry(rawJson: String): TelemetrySnapshot {
        val json = JSONObject(rawJson)

        fun optFloat(vararg keys: String): Float {
            for (k in keys) {
                if (json.has(k) && !json.isNull(k)) {
                    val v = json.optDouble(k, Double.NaN)
                    if (!v.isNaN()) return v.toFloat()
                }
            }
            return 0f
        }

        fun optInt(vararg keys: String): Int = optFloat(*keys).toInt()

        val soc = optInt("battery_soc", "soc", "batteryPercent", "battery_percent").coerceIn(0, 100)
        val battVoltage = optFloat("battery_voltage", "batt_v", "batteryVoltage")
        val battPower = optInt("battery_power", "batt_w", "batteryPower")
        val battTemp = optInt("battery_temp", "batt_temp", "batteryTemp")
        val pvPower = optInt("pv_power", "solar_power", "pvPower")
        val pvVoltage = optFloat("pv_voltage", "pv_v", "pvVoltage")
        val pvCurrent = optFloat("pv_current", "pv_a", "pvCurrent")
        val loadPower = optInt("load_power", "consumed_power", "loadPower")
        val gridPower = optInt("grid_power", "grid_w", "gridPower")
        val gridVoltage = optFloat("grid_voltage", "grid_v", "gridVoltage")
        val genToday = optFloat("generated_today_kwh", "daily_yield", "pv_today_kwh", "todayKwh")
        val consToday = optFloat("consumed_today_kwh", "load_today_kwh", "consumedTodayKwh")
        val gridToday = optFloat("grid_import_today_kwh", "grid_today_kwh", "gridImportKwh")
        val selfPct = if (json.has("self_consumption")) {
            optInt("self_consumption").coerceIn(0, 100)
        } else if (consToday > 0f) {
            (((consToday - gridToday).coerceAtLeast(0f) / consToday) * 100).toInt().coerceIn(0, 100)
        } else 0
        val gridOnline = if (json.has("grid_online")) {
            json.optBoolean("grid_online")
        } else {
            gridVoltage > 90f || gridPower > 5
        }
        val autonomy = if (json.has("autonomy_minutes")) {
            optInt("autonomy_minutes")
        } else {
            val usableWh = (soc / 100f) * 5120f
            ((usableWh / loadPower.coerceAtLeast(150).toFloat()) * 60f).toInt().coerceIn(0, 1440)
        }

        return TelemetrySnapshot(
            timestampMs = System.currentTimeMillis(),
            generatedTodayKwh = genToday,
            consumedTodayKwh = consToday,
            gridImportTodayKwh = gridToday,
            selfConsumptionPercent = selfPct,
            pvPowerW = pvPower,
            pvVoltageV = pvVoltage,
            pvCurrentA = pvCurrent,
            loadPowerW = loadPower,
            gridPowerW = gridPower,
            gridVoltageV = gridVoltage,
            gridOnline = gridOnline,
            batterySocPercent = soc,
            batteryVoltageV = battVoltage,
            batteryPowerW = battPower,
            batteryTempC = battTemp,
            estimatedAutonomyMinutes = autonomy,
            isCharging = battPower >= 0,
            inverterOnline = true,
            inverterTempC = optInt("inverter_temp", "inv_temp", "temp_c"),
            isDemoData = false
        )
    }
}
