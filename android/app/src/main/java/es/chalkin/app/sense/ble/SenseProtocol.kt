// Chalkin Sense — protocolo BLE (port de sdk/js/protocol.js)
// Licencia: GPL-3.0
package es.chalkin.app.sense.ble

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

object SenseProtocol {
    const val PROTOCOL_VERSION = "1.0.0"
    const val DEVICE_NAME = "ChalkinSense"

    val SERVICE_UUID: UUID = UUID.fromString("8f3a2b1e-5c4a-4d6e-9f20-4a1b2c3d4e5f")
    val FORCE_CHAR_UUID: UUID = UUID.fromString("8f3a2b1e-5c4a-4d6e-9f20-4a1b2c3d4e60")
    val CTRL_CHAR_UUID: UUID = UUID.fromString("8f3a2b1e-5c4a-4d6e-9f20-4a1b2c3d4e61")

    const val SAMPLES_PER_BATCH = 8
    const val FRAME_HEADER_BYTES = 3
    const val SAMPLE_BYTES = 8

    const val CMD_TARE = "TARA"
    const val CMD_CAL = "CAL"
    const val CMD_GET_CAL = "GETCAL"
    const val CMD_STATS = "STATS"
    const val CMD_RESET = "RESET"
    const val CMD_SIM_PULL = "SIM_PULL"
    const val CMD_SIM_AUTO = "SIM_AUTO"

    data class ForceSample(val tsMs: Long, val kg: Double)
    data class ForceFrame(
        val seq: Int,
        val samples: List<ForceSample>,
        val gap: Int = 0,
    )

    class ProtocolException(message: String) : Exception(message)

    /**
     * Parsea una notificación de la característica de fuerza.
     *
     * Formato little-endian:
     *   uint16 seq · uint8 count · count × (uint32 ts_ms · float32 kg)
     */
    fun parseForceFrame(data: ByteArray): ForceFrame {
        if (data.size < FRAME_HEADER_BYTES) {
            throw ProtocolException(
                "Trama demasiado corta: ${data.size} bytes (mínimo $FRAME_HEADER_BYTES)",
            )
        }

        val buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val seq = buffer.short.toInt() and 0xFFFF
        val count = buffer.get().toInt() and 0xFF

        if (count > SAMPLES_PER_BATCH) {
            throw ProtocolException(
                "count=$count supera SAMPLES_PER_BATCH=$SAMPLES_PER_BATCH",
            )
        }

        val needed = FRAME_HEADER_BYTES + count * SAMPLE_BYTES
        if (data.size < needed) {
            throw ProtocolException(
                "Trama truncada: ${data.size} bytes, se esperaban $needed para count=$count",
            )
        }

        val samples = ArrayList<ForceSample>(count)
        repeat(count) {
            val ts = buffer.int.toLong() and 0xFFFFFFFFL
            val kg = buffer.float.toDouble()
            samples += ForceSample(ts, kg)
        }
        return ForceFrame(seq, samples)
    }

    /** Construye una trama de fuerza. Útil para tests y para el modo demo. */
    fun encodeForceFrame(seq: Int, samples: List<ForceSample>): ByteArray {
        if (samples.size > SAMPLES_PER_BATCH) {
            throw ProtocolException(
                "${samples.size} muestras superan SAMPLES_PER_BATCH=$SAMPLES_PER_BATCH",
            )
        }
        val bytes = ByteArray(FRAME_HEADER_BYTES + samples.size * SAMPLE_BYTES)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort((seq and 0xFFFF).toShort())
        buffer.put(samples.size.toByte())
        samples.forEach { sample ->
            buffer.putInt((sample.tsMs and 0xFFFFFFFFL).toInt())
            buffer.putFloat(sample.kg.toFloat())
        }
        return bytes
    }

    /** Nº de frames perdidos entre [prevSeq] y [seq], con vuelta de 16 bits. */
    fun sequenceGap(prevSeq: Int?, seq: Int): Int {
        if (prevSeq == null) return 0
        val expected = (prevSeq + 1) and 0xFFFF
        return (seq - expected) and 0xFFFF
    }

    /** Codifica un comando de control añadiendo el terminador `\n`. */
    fun encodeCommand(cmd: String): ByteArray =
        (cmd.trimEnd('\r', '\n') + "\n").toByteArray(Charsets.UTF_8)

    /** Decodifica la respuesta de texto de la característica de control. */
    fun decodeResponse(data: ByteArray): String =
        data.toString(Charsets.UTF_8).trim()
}
