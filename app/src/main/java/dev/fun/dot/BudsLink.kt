package dev.`fun`.dot

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.UUID
import kotlin.concurrent.thread

/** One part of the set: its charge, and whether it is charging right now. */
data class Charge(val level: Int, val charging: Boolean)

/** What the buds say about themselves. A part they do not report is null. */
data class BudsState(val left: Charge?, val right: Charge?, val case: Charge?) {
    /**
     * The buds only know the case's battery while one of them is in the open
     * case. The charging mark alone is not enough: these buds often leave it off.
     */
    val inCase get() = case != null || left?.charging == true || right?.charging == true

    /** The lower of the two buds, the one that will run out first. */
    val buds get() = listOfNotNull(left, right).minByOrNull { it.level }
}

/**
 * Asks Nothing and CMF buds for their battery over their own serial channel.
 * Android itself only passes on one number. Only the battery is ever requested;
 * nothing on the buds is changed.
 */
class BudsLink(private val device: BluetoothDevice, private val onState: (BudsState) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var open = true
    private var socket: BluetoothSocket? = null

    init {
        thread(name = "buds-link") { run() }
    }

    fun close() {
        open = false
        runCatching { socket?.close() }
    }

    /** The link drops when the buds move in or out of the case, so keep taking it back. */
    @SuppressLint("MissingPermission")
    private fun run() {
        while (open) {
            try {
                val link = device.createRfcommSocketToServiceRecord(SERVICE)
                socket = link
                link.connect()
                ask(link)
                read(link)
            } catch (e: Exception) {
                if (open) Log.w("Dot", "Battery link to the buds dropped: ${e.message}")
            } finally {
                runCatching { socket?.close() }
            }
            if (open) Thread.sleep(RETRY_MS)
        }
    }

    /** The buds push changes by themselves; asking now and then covers a missed one. */
    private fun ask(link: BluetoothSocket) = thread(name = "buds-ask") {
        var number = 0
        runCatching {
            while (open && link.isConnected) {
                number = number % 255 + 1
                link.outputStream.write(batteryRequest(number))
                link.outputStream.flush()
                Thread.sleep(ASK_EVERY_MS)
            }
        }
    }

    private fun read(link: BluetoothSocket) {
        var pending = ByteArray(0)
        val chunk = ByteArray(1024)
        while (open) {
            val count = link.inputStream.read(chunk)
            if (count < 0) return
            pending += chunk.copyOf(count)
            while (true) {
                val start = pending.indexOf(SYNC)
                if (start < 0) {
                    pending = ByteArray(0)
                    break
                }
                pending = pending.copyOfRange(start, pending.size)
                if (pending.size < HEADER) break
                val length = pending.byte(5) or (pending.byte(6) shl 8)
                if (length > MAX_PAYLOAD) {
                    pending = pending.copyOfRange(1, pending.size)
                    continue
                }
                val total = HEADER + length + if (pending.byte(1) and HAS_CRC != 0) 2 else 0
                if (pending.size < total) break
                val command = (pending.byte(3) or (pending.byte(4) shl 8)) and 0x7FFF
                if (command == BATTERY_REPLY || command == BATTERY_PUSH) {
                    parse(pending.copyOfRange(HEADER, HEADER + length))?.let { state ->
                        main.post { if (open) onState(state) }
                    }
                }
                pending = pending.copyOfRange(total, pending.size)
            }
        }
    }

    /** A count, then pairs of part and status: the top bit is charging, the rest the level. */
    private fun parse(payload: ByteArray): BudsState? {
        if (payload.isEmpty()) return null
        val parts = mutableMapOf<Int, Charge>()
        for (i in 0 until payload.byte(0)) {
            if (2 + i * 2 >= payload.size) break
            val status = payload.byte(2 + i * 2)
            parts[payload.byte(1 + i * 2)] = Charge(status and 0x7F, status and 0x80 != 0)
        }
        return BudsState(parts[LEFT], parts[RIGHT], parts[CASE])
    }

    private fun batteryRequest(number: Int): ByteArray {
        val body = byteArrayOf(SYNC, 0x60, 0x01, 0x07, 0xC0.toByte(), 0, 0, number.toByte())
        var crc = 0xFFFF
        for (b in body) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) { crc = if (crc and 1 != 0) (crc shr 1) xor 0xA001 else crc shr 1 }
        }
        return body + byteArrayOf(crc.toByte(), (crc shr 8).toByte())
    }

    private fun ByteArray.byte(index: Int) = this[index].toInt() and 0xFF

    private companion object {
        val SERVICE: UUID = UUID.fromString("aeac4a03-dff5-498f-843a-34487cf133eb")
        const val SYNC: Byte = 0x55
        const val HEADER = 8
        const val HAS_CRC = 0x20
        const val MAX_PAYLOAD = 1024
        const val BATTERY_REPLY = 0x4007
        const val BATTERY_PUSH = 0x6001
        const val LEFT = 0x02
        const val RIGHT = 0x03
        const val CASE = 0x04
        const val ASK_EVERY_MS = 3000L
        const val RETRY_MS = 1500L
    }
}
