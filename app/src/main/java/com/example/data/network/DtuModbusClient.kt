package com.example.data.network

import com.example.data.model.DtuConnectionConfig
import com.example.data.model.RegisterPreset
import com.example.data.model.SyncProtocol
import com.example.data.model.SyncResult
import com.example.data.model.TelemetrySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

/**
 * Real Modbus TCP (port 502) and Modbus RTU-over-TCP (port 8899) client designed for
 * local RS485-to-WiFi/Ethernet gateways attached to Hybrid Inverters using the DTU WBS1-V001 ecosystem.
 */
class DtuModbusClient {

    suspend fun readTelemetry(config: DtuConnectionConfig): SyncResult = withContext(Dispatchers.IO) {
        if (config.host.isBlank()) {
            return@withContext SyncResult(
                success = false,
                message = "Ingresa la dirección IP o host local del equipo."
            )
        }

        val startTime = System.currentTimeMillis()
        val startAddress = when (config.registerPreset) {
            RegisterPreset.CUSTOM -> config.customStartAddress
            else -> config.registerPreset.startAddress
        }
        val registerCount = when (config.registerPreset) {
            RegisterPreset.CUSTOM -> 16
            else -> config.registerPreset.registerCount
        }

        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(config.host.trim(), config.port), 4000)
                socket.soTimeout = 4000

                val out = socket.getOutputStream()
                val input = DataInputStream(socket.getInputStream())

                val registers = if (config.protocol == SyncProtocol.MODBUS_TCP) {
                    readHoldingModbusTcp(out, input, config.slaveId, startAddress, registerCount)
                } else {
                    readHoldingRtuOverTcp(out, input, config.slaveId, startAddress, registerCount)
                }

                val latency = System.currentTimeMillis() - startTime
                if (registers.isEmpty()) {
                    return@withContext SyncResult(
                        success = false,
                        latencyMs = latency,
                        message = "Puerto ${config.port} abierto, pero el equipo no devolvió registros Modbus válidos."
                    )
                }

                val snapshot = mapRegistersToTelemetry(registers, config.registerPreset)
                SyncResult(
                    success = true,
                    snapshot = snapshot,
                    latencyMs = latency,
                    message = "Sincronizado con ${config.host}:${config.port} (${latency} ms)"
                )
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startTime
            SyncResult(
                success = false,
                latencyMs = latency,
                message = "Sin respuesta de ${config.host}:${config.port} — ${e.localizedMessage ?: "Tiempo agotado"}"
            )
        }
    }

    /**
     * Real Modbus Function Code 0x06 (Write Single Register) for remote inverter parameter updates
     * (e.g., output priority mode or max charge current) via Modbus TCP (502) or RTU-over-TCP (8899).
     */
    suspend fun writeSingleRegister(
        config: DtuConnectionConfig,
        registerAddress: Int,
        value: Int
    ): SyncResult = withContext(Dispatchers.IO) {
        if (config.protocol == SyncProtocol.HTTP_JSON_API) {
            return@withContext SyncResult(
                success = false,
                message = "La escritura Modbus directa requiere protocolo Modbus TCP (502) o DTU TCP (8899)."
            )
        }
        if (config.host.isBlank()) {
            return@withContext SyncResult(
                success = false,
                message = "Configura primero la IP del inversor en Sincronizar DTU."
            )
        }

        val startTime = System.currentTimeMillis()
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(config.host.trim(), config.port), 4000)
                socket.soTimeout = 4000
                val out = socket.getOutputStream()
                val input = DataInputStream(socket.getInputStream())

                val ok = if (config.protocol == SyncProtocol.MODBUS_TCP) {
                    val txId = (System.currentTimeMillis() and 0x7FFF).toInt()
                    val req = byteArrayOf(
                        ((txId shr 8) and 0xFF).toByte(),
                        (txId and 0xFF).toByte(),
                        0x00, 0x00,
                        0x00, 0x06,
                        (config.slaveId and 0xFF).toByte(),
                        0x06,
                        ((registerAddress shr 8) and 0xFF).toByte(),
                        (registerAddress and 0xFF).toByte(),
                        ((value shr 8) and 0xFF).toByte(),
                        (value and 0xFF).toByte()
                    )
                    out.write(req)
                    out.flush()
                    val resp = ByteArray(12)
                    input.readFully(resp)
                    (resp[7].toInt() and 0xFF) == 0x06
                } else {
                    val frame = byteArrayOf(
                        (config.slaveId and 0xFF).toByte(),
                        0x06,
                        ((registerAddress shr 8) and 0xFF).toByte(),
                        (registerAddress and 0xFF).toByte(),
                        ((value shr 8) and 0xFF).toByte(),
                        (value and 0xFF).toByte()
                    )
                    val crc = crc16Modbus(frame)
                    out.write(frame + byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte()))
                    out.flush()
                    val resp = ByteArray(8)
                    input.readFully(resp)
                    (resp[1].toInt() and 0xFF) == 0x06
                }

                val latency = System.currentTimeMillis() - startTime
                if (ok) {
                    SyncResult(
                        success = true,
                        latencyMs = latency,
                        message = "Registro 0x${registerAddress.toString(16).uppercase()} actualizado a $value (${latency} ms)"
                    )
                } else {
                    SyncResult(
                        success = false,
                        latencyMs = latency,
                        message = "El inversor rechazó la escritura en 0x${registerAddress.toString(16).uppercase()}."
                    )
                }
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startTime
            SyncResult(
                success = false,
                latencyMs = latency,
                message = "No se pudo escribir en ${config.host}:${config.port} — ${e.localizedMessage ?: "Error"}"
            )
        }
    }

    private fun readHoldingModbusTcp(
        out: OutputStream,
        input: DataInputStream,
        slaveId: Int,
        startAddr: Int,
        count: Int
    ): IntArray {
        val txId = ((System.currentTimeMillis() and 0x7FFF).toInt())
        val request = byteArrayOf(
            ((txId shr 8) and 0xFF).toByte(),
            (txId and 0xFF).toByte(),
            0x00, 0x00, // Protocol ID = Modbus
            0x00, 0x06, // Length = 6 bytes following
            (slaveId and 0xFF).toByte(),
            0x03, // Function Code: Read Holding Registers
            ((startAddr shr 8) and 0xFF).toByte(),
            (startAddr and 0xFF).toByte(),
            ((count shr 8) and 0xFF).toByte(),
            (count and 0xFF).toByte()
        )
        out.write(request)
        out.flush()

        val header = ByteArray(7)
        input.readFully(header)
        val length = ((header[4].toInt() and 0xFF) shl 8) or (header[5].toInt() and 0xFF)
        if (length < 3 || length > 260) return IntArray(0)

        val pdu = ByteArray(length - 1)
        input.readFully(pdu)
        val fn = pdu[0].toInt() and 0xFF
        if (fn != 0x03) return IntArray(0)

        val byteCount = pdu[1].toInt() and 0xFF
        if (pdu.size < 2 + byteCount) return IntArray(0)

        val regCount = byteCount / 2
        return IntArray(regCount) { i ->
            val hi = pdu[2 + i * 2].toInt() and 0xFF
            val lo = pdu[3 + i * 2].toInt() and 0xFF
            (hi shl 8) or lo
        }
    }

    private fun readHoldingRtuOverTcp(
        out: OutputStream,
        input: DataInputStream,
        slaveId: Int,
        startAddr: Int,
        count: Int
    ): IntArray {
        val frame = byteArrayOf(
            (slaveId and 0xFF).toByte(),
            0x03,
            ((startAddr shr 8) and 0xFF).toByte(),
            (startAddr and 0xFF).toByte(),
            ((count shr 8) and 0xFF).toByte(),
            (count and 0xFF).toByte()
        )
        val crc = crc16Modbus(frame)
        val request = frame + byteArrayOf(
            (crc and 0xFF).toByte(),
            ((crc shr 8) and 0xFF).toByte()
        )
        out.write(request)
        out.flush()

        val prefix = ByteArray(3)
        input.readFully(prefix)
        val fn = prefix[1].toInt() and 0xFF
        if (fn != 0x03) return IntArray(0)

        val byteCount = prefix[2].toInt() and 0xFF
        if (byteCount <= 0 || byteCount > 250) return IntArray(0)

        val rest = ByteArray(byteCount + 2)
        input.readFully(rest)

        val fullWithoutCrc = prefix + rest.copyOfRange(0, byteCount)
        val expectedCrc = crc16Modbus(fullWithoutCrc)
        val receivedCrc = (rest[byteCount].toInt() and 0xFF) or
            ((rest[byteCount + 1].toInt() and 0xFF) shl 8)
        if (expectedCrc != receivedCrc) return IntArray(0)

        val regCount = byteCount / 2
        return IntArray(regCount) { i ->
            val hi = rest[i * 2].toInt() and 0xFF
            val lo = rest[i * 2 + 1].toInt() and 0xFF
            (hi shl 8) or lo
        }
    }

    private fun mapRegistersToTelemetry(regs: IntArray, preset: RegisterPreset): TelemetrySnapshot {
        fun u(idx: Int): Int = if (idx in regs.indices) regs[idx] else 0
        fun s(idx: Int): Int {
            val v = u(idx)
            return if (v >= 0x8000) v - 0x10000 else v
        }

        // Standard SRNE / PowMr hybrid inverter mapping starting at 0x0100:
        // 0x0100: Battery SOC (%)
        // 0x0101: Battery Voltage (0.1 V)
        // 0x0102: Battery Current (0.1 A signed)
        // 0x0103: Battery Temp (high byte) / Controller Temp (low byte)
        // 0x0107: PV Voltage (0.1 V)
        // 0x0108: PV Current (0.1 A)
        // 0x0109: PV Power (W)
        // 0x010B: Load Power (W)
        // 0x010C: Grid Voltage (0.1 V)
        // 0x010E: Grid Power (W)
        // 0x010F: Daily Yield (0.1 kWh)
        return if (preset == RegisterPreset.HYBRID_SRNE_POWMR || preset == RegisterPreset.CUSTOM) {
            val soc = u(0).coerceIn(0, 100)
            val battV = u(1) / 10f
            val battA = s(2) / 10f
            val battPower = (battV * battA).toInt()
            val tempHi = (u(3) shr 8) and 0xFF
            val tempLo = u(3) and 0xFF
            val pvV = u(7) / 10f
            val pvA = u(8) / 10f
            val pvW = if (u(9) > 0) u(9) else (pvV * pvA).toInt()
            val loadW = u(11).coerceAtLeast(0)
            val gridV = u(12) / 10f
            val gridW = s(14)
            val genKwh = u(15) / 10f
            val autonomyMin = estimateAutonomyMinutes(soc, loadW)
            val selfPct = if (loadW + abs(gridW) > 0) {
                (((pvW.coerceAtMost(loadW) + if (battPower < 0) abs(battPower) else 0) * 100) /
                    loadW.coerceAtLeast(1)).coerceIn(0, 100)
            } else 100

            TelemetrySnapshot(
                timestampMs = System.currentTimeMillis(),
                generatedTodayKwh = genKwh,
                consumedTodayKwh = (genKwh * 0.65f).coerceAtLeast(0f),
                gridImportTodayKwh = if (gridW > 0) (gridW / 1000f) else 0f,
                selfConsumptionPercent = selfPct,
                pvPowerW = pvW,
                pvVoltageV = pvV,
                pvCurrentA = pvA,
                loadPowerW = loadW,
                gridPowerW = abs(gridW),
                gridVoltageV = gridV,
                gridOnline = gridV > 90f,
                batterySocPercent = soc,
                batteryVoltageV = battV,
                batteryPowerW = battPower,
                batteryTempC = if (tempHi in 1..85) tempHi else 28,
                estimatedAutonomyMinutes = autonomyMin,
                isCharging = battPower >= 0,
                inverterOnline = true,
                inverterTempC = if (tempLo in 1..95) tempLo else 34,
                isDemoData = false
            )
        } else {
            val soc = u(0).coerceIn(0, 100)
            val battV = u(1) / 10f
            val battW = s(2)
            val pvW = u(3)
            val pvV = u(4) / 10f
            val pvA = u(5) / 10f
            val loadW = u(6)
            val gridW = u(7)
            val gridV = u(8) / 10f
            val genKwh = u(9) / 10f
            val consKwh = u(10) / 10f
            val gridKwh = u(11) / 10f
            val battTemp = u(12).coerceIn(0, 90)
            val invTemp = u(13).coerceIn(0, 95)

            TelemetrySnapshot(
                timestampMs = System.currentTimeMillis(),
                generatedTodayKwh = genKwh,
                consumedTodayKwh = consKwh,
                gridImportTodayKwh = gridKwh,
                selfConsumptionPercent = if (consKwh > 0f) {
                    (((consKwh - gridKwh).coerceAtLeast(0f) / consKwh) * 100).toInt().coerceIn(0, 100)
                } else 0,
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
                batteryTempC = battTemp,
                estimatedAutonomyMinutes = estimateAutonomyMinutes(soc, loadW),
                isCharging = battW >= 0,
                inverterOnline = true,
                inverterTempC = invTemp,
                isDemoData = false
            )
        }
    }

    private fun estimateAutonomyMinutes(soc: Int, loadW: Int): Int {
        if (soc <= 5) return 0
        val usableWh = (soc / 100f) * 5120f // Default 5.12 kWh 48V LiFePO4 bank
        val drawW = loadW.coerceAtLeast(150).toFloat()
        return ((usableWh / drawW) * 60f).toInt().coerceIn(0, 24 * 60)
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
}
