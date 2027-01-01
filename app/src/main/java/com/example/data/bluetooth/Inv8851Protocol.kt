package com.example.data.bluetooth

import com.example.data.model.TelemetrySnapshot
import kotlin.math.abs

/**
 * Protocol handler for hybrid inverters using the binary 0x8851 framing
 * (DTU WBS1-V001 / PowMr 4.5K-6.5K / Sumry HGX / inv_8851 family).
 *
 * Frame layout:
 *   [0..1]   Magic header: 0x88 0x51
 *   [2..N-3] Command & payload bytes
 *   [N-2..N-1] Modbus CRC-16 checksum (Little-Endian: low byte first, high byte second)
 *
 * Default state query (10 bytes): 88 51 00 03 00 00 00 00 4D 08
 * Default config query (10 bytes): 88 51 00 03 02 00 00 00 4C B0
 */
object Inv8851Protocol {

    const val HEADER_HI: Byte = 0x88.toByte()
    const val HEADER_LO: Byte = 0x51.toByte()
    const val HEADER_LENGTH: Int = 8

    val STATE_REQUEST_PAYLOAD = byteArrayOf(0x00, 0x03, 0x00, 0x00, 0x00, 0x00)
    val CONFIG_REQUEST_PAYLOAD = byteArrayOf(0x00, 0x03, 0x02, 0x00, 0x00, 0x00)

    fun buildFrame(payload: ByteArray): ByteArray {
        val body = ByteArray(2 + payload.size)
        body[0] = HEADER_HI
        body[1] = HEADER_LO
        payload.copyInto(body, destinationOffset = 2)
        val crc = crc16Modbus(body)
        return body + byteArrayOf((crc and 0xFF).toByte(), ((crc shr 8) and 0xFF).toByte())
    }

    /** Exact 10-byte state query: 88 51 00 03 00 00 00 00 4D 08 */
    fun buildStateRequestFrame(): ByteArray = buildFrame(STATE_REQUEST_PAYLOAD)

    /** Exact 10-byte config query: 88 51 00 03 02 00 00 00 4C B0 */
    fun buildConfigRequestFrame(): ByteArray = buildFrame(CONFIG_REQUEST_PAYLOAD)

    /** Returns the index of the first 0x88 0x51 header in [bytes], or -1 if absent. */
    fun findHeaderIndex(bytes: ByteArray): Int {
        for (i in 0 until bytes.size - 1) {
            if (bytes[i] == HEADER_HI && bytes[i + 1] == HEADER_LO) return i
        }
        return -1
    }

    /** Checks whether [bytes] contains a complete 0x8851 frame whose trailing CRC-16 matches. */
    fun extractValidatedFrame(bytes: ByteArray): ByteArray? {
        val start = findHeaderIndex(bytes)
        if (start < 0) return null
        val frame = bytes.copyOfRange(start, bytes.size)
        if (frame.size < HEADER_LENGTH + 2) return null

        val computed = crc16Modbus(frame, frame.size - 2)
        val lo = frame[frame.size - 2].toInt() and 0xFF
        val hi = frame[frame.size - 1].toInt() and 0xFF
        val crcLe = lo or (hi shl 8)
        val crcBe = (lo shl 8) or hi
        return if (computed == crcLe || computed == crcBe) frame else null
    }

    fun isChecksumValid(frame: ByteArray): Boolean {
        if (frame.size < 4 || frame[0] != HEADER_HI || frame[1] != HEADER_LO) return false
        val computed = crc16Modbus(frame, frame.size - 2)
        val lo = frame[frame.size - 2].toInt() and 0xFF
        val hi = frame[frame.size - 1].toInt() and 0xFF
        return computed == (lo or (hi shl 8)) || computed == ((lo shl 8) or hi)
    }

    /**
     * Parses a binary 0x8851 state reply frame:
     * 1. Strips any leading bytes before 0x88 0x51
     * 2. Validates trailing CRC-16 checksum
     * 3. Discards the 8-byte header & extracts voltage, current, and power fields
     *    using the standard inv_8851 little-endian word offsets (powmr4500_comm / esphome-inv-8851).
     */
    fun parseStateResponse(rawBytes: ByteArray): ParsedInv8851Result {
        val start = findHeaderIndex(rawBytes)
        if (start < 0) {
            return ParsedInv8851Result.Error("Respuesta sin cabecera 0x8851 (${rawBytes.size} B).")
        }
        val frame = rawBytes.copyOfRange(start, rawBytes.size)
        if (frame.size < HEADER_LENGTH + 2) {
            return ParsedInv8851Result.Error("Trama 0x8851 incompleta (${frame.size} B).")
        }
        val validCrc = isChecksumValid(frame)
        if (!validCrc) {
            val expected = crc16Modbus(frame, frame.size - 2)
            val gotLo = frame[frame.size - 2].toInt() and 0xFF
            val gotHi = frame[frame.size - 1].toInt() and 0xFF
            return ParsedInv8851Result.Error(
                "Checksum 0x8851 inválido (recibido %02X %02X, esperado %02X %02X).".format(
                    gotLo, gotHi, expected and 0xFF, (expected shr 8) and 0xFF
                )
            )
        }

        // Standard inv_8851 full state payload requires bytes up to offset 100..101 (bus voltage)
        // or at least offset 98..99 (PV power).
        if (frame.size < 100) {
            val payload = frame.copyOfRange(HEADER_LENGTH, frame.size - 2)
            return ParsedInv8851Result.ShortValidFrame(
                payloadBytes = payload,
                summary = "Trama 0x8851 válida (${frame.size} B, payload ${payload.size} B). Revisa bytes en log para mapear offsets."
            )
        }

        fun u16Le(byteOffset: Int): Int {
            val lo = frame[byteOffset].toInt() and 0xFF
            val hi = frame[byteOffset + 1].toInt() and 0xFF
            return (hi shl 8) or lo
        }

        fun i16Le(byteOffset: Int): Int {
            val v = u16Le(byteOffset)
            return if (v >= 0x8000) v - 0x10000 else v
        }

        val invVoltageV = u16Le(50) / 10f
        val invCurrentA = u16Le(52) / 100f
        val loadPowerW = u16Le(62).coerceAtLeast(0)
        val gridVoltageV = u16Le(74) / 10f
        val gridCurrentA = u16Le(76) / 100f
        val battVoltageV = u16Le(86) / 100f
        val battCurrentA = i16Le(88) / 10f
        val pvVoltageV = u16Le(94) / 10f
        val pvCurrentA = u16Le(96) / 100f
        val pvPowerW = u16Le(98).coerceAtLeast(0).let { rawW ->
            if (rawW > 0) rawW else (pvVoltageV * pvCurrentA).toInt().coerceAtLeast(0)
        }

        val battPowerW = (battVoltageV * battCurrentA).toInt()
        val gridPowerW = (gridVoltageV * gridCurrentA).toInt().coerceAtLeast(0)
        val gridOnline = gridVoltageV > 80f
        val isCharging = battCurrentA >= 0f
        val soc = estimateSocFromVoltage(battVoltageV)
        val packWh = when {
            battVoltageV >= 38f -> 5120f
            battVoltageV >= 19f -> 2560f
            else -> 1280f
        }
        val effectiveLoadW = loadPowerW.coerceAtLeast((invVoltageV * invCurrentA).toInt()).coerceAtLeast(150)
        val autonomy = (((soc / 100f) * packWh) / effectiveLoadW.toFloat() * 60f).toInt().coerceIn(0, 1440)
        val selfPct = if (loadPowerW + gridPowerW > 0) {
            ((loadPowerW.coerceAtMost(pvPowerW + abs(battPowerW)) * 100) / loadPowerW.coerceAtLeast(1)).coerceIn(0, 100)
        } else {
            100
        }

        val snapshot = TelemetrySnapshot(
            timestampMs = System.currentTimeMillis(),
            generatedTodayKwh = (pvPowerW / 1000f).coerceAtLeast(0f),
            consumedTodayKwh = (loadPowerW / 1000f).coerceAtLeast(0f),
            gridImportTodayKwh = if (gridOnline) (gridPowerW / 1000f).coerceAtLeast(0f) else 0f,
            selfConsumptionPercent = selfPct,
            pvPowerW = pvPowerW,
            pvVoltageV = pvVoltageV,
            pvCurrentA = pvCurrentA,
            loadPowerW = loadPowerW,
            gridPowerW = gridPowerW,
            gridVoltageV = gridVoltageV,
            gridOnline = gridOnline,
            batterySocPercent = soc,
            batteryVoltageV = battVoltageV,
            batteryPowerW = battPowerW,
            batteryTempC = 28,
            estimatedAutonomyMinutes = autonomy,
            isCharging = isCharging,
            inverterOnline = true,
            inverterTempC = 34,
            isDemoData = false
        )

        return ParsedInv8851Result.Success(
            snapshot = snapshot,
            summary = "0x8851 OK • Bat ${"%.2f".format(battVoltageV)}V ${"%.1f".format(battCurrentA)}A • PV ${pvPowerW}W • Carga ${loadPowerW}W"
        )
    }

    private fun estimateSocFromVoltage(voltage: Float): Int {
        if (voltage <= 1f) return 0
        // Auto-detect 48V / 24V / 12V nominal bank
        val cells = when {
            voltage >= 38f -> 4f
            voltage >= 19f -> 2f
            else -> 1f
        }
        val vPer12 = voltage / cells
        // Approximate curve for 12V nominal LiFePO4 / AGM bank
        return (((vPer12 - 11.6f) / (13.6f - 11.6f)) * 100f).toInt().coerceIn(0, 100)
    }

    fun crc16Modbus(bytes: ByteArray, length: Int = bytes.size): Int {
        var crc = 0xFFFF
        val limit = length.coerceAtMost(bytes.size)
        for (i in 0 until limit) {
            crc = crc xor (bytes[i].toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1) != 0) (crc shr 1) xor 0xA001 else crc shr 1
            }
        }
        return crc and 0xFFFF
    }

    sealed class ParsedInv8851Result {
        data class Success(val snapshot: TelemetrySnapshot, val summary: String) : ParsedInv8851Result()
        data class ShortValidFrame(val payloadBytes: ByteArray, val summary: String) : ParsedInv8851Result()
        data class Error(val reason: String) : ParsedInv8851Result()
    }
}
