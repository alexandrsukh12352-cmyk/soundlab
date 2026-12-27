package com.alexandrsukh.soundlab.audio

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Экспериментальный пробник управления Xiaomi-колонкой (без Xiaomi Home).
 * 1) Пытается открыть SDP-сервис mico (UUID 6d69636f), secure + insecure.
 * 2) Перебирает RFCOMM-каналы 1..24 и слушает приветствие каждого.
 * 3) На канале 1 (там колонка шлёт AT+RINGS=38) пробует безобидные AT-команды.
 * Только чтение + AT-запросы; настройки колонки не меняем.
 */
object SpeakerProbe {

    val MICO_UUID: UUID = UUID.fromString("6d69636f-0000-1000-8000-00805f9b34fb")

    data class BondedDevice(val name: String, val address: String)

    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BondedDevice> = try {
        BluetoothAdapter.getDefaultAdapter()?.bondedDevices.orEmpty().map {
            BondedDevice(it.name ?: "—", it.address)
        }
    } catch (_: Throwable) {
        emptyList()
    }

    @SuppressLint("MissingPermission")
    suspend fun probe(address: String, listenMs: Int = 1200): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        val adapter = try { BluetoothAdapter.getDefaultAdapter() } catch (_: Throwable) { null }
        val device = try { adapter?.getRemoteDevice(address) } catch (_: Throwable) { null }
        if (device == null) return@withContext "Устройство не найдено"
        try { if (adapter?.isDiscovering == true) adapter.cancelDiscovery() } catch (_: Throwable) {}
        try { sb.appendLine("Устройство: ${device.name ?: address}, bond=${device.bondState}") } catch (_: Throwable) {}

        // 1) SDP-сервис mico: secure + insecure
        for (secure in listOf(true, false)) {
            val tag = if (secure) "SDP secure" else "SDP insecure"
            try {
                val s = if (secure) {
                    device.createRfcommSocketToServiceRecord(MICO_UUID)
                } else {
                    device.createInsecureRfcommSocketToServiceRecord(MICO_UUID)
                }
                s.connect()
                sb.appendLine("$tag: ОТКРЫТ")
                readSome(s, listenMs, sb)
                try { s.close() } catch (_: Throwable) {}
            } catch (t: Throwable) {
                sb.appendLine("$tag: ${t.javaClass.simpleName}: ${t.message}")
            }
        }

        // 2) Перебор RFCOMM-каналов + AT-проба на канале 1
        sb.appendLine("--- Перебор RFCOMM-каналов 1..24 ---")
        for (ch in 1..24) {
            val s = tryOpenChannel(device, ch) ?: continue
            sb.appendLine("Канал $ch: ОТКРЫТ")
            readSome(s, listenMs, sb)
            if (ch == 1) {
                sendAndRead(s, "AT\r", "AT", sb)
                sendAndRead(s, "AT+NAME?\r", "AT+NAME?", sb)
                sendAndRead(s, "AT+VER?\r", "AT+VER?", sb)
                sendAndRead(s, "AT+RINGS?\r", "AT+RINGS?", sb)
                sendAndRead(s, "AT+HELP?\r", "AT+HELP?", sb)
            }
            try { s.close() } catch (_: Throwable) {}
        }
        sb.toString()
    }

    private fun tryOpenChannel(device: BluetoothDevice, ch: Int): BluetoothSocket? {
        return try {
            val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            val s = m.invoke(device, ch) as BluetoothSocket
            s.connect()
            s
        } catch (_: Throwable) {
            null
        }
    }

    private fun readSome(s: BluetoothSocket, listenMs: Int, sb: StringBuilder) {
        try {
            val input = s.inputStream
            val deadline = System.currentTimeMillis() + listenMs
            val buf = ByteArray(512)
            var total = 0
            while (System.currentTimeMillis() < deadline) {
                val avail = try { input.available() } catch (_: Throwable) { 0 }
                if (avail > 0) {
                    val n = input.read(buf, 0, minOf(avail, buf.size))
                    if (n > 0) {
                        appendRx(sb, buf, n)
                        total += n
                    }
                } else {
                    try { Thread.sleep(50) } catch (_: InterruptedException) {}
                }
            }
            if (total > 0) sb.appendLine("  (принято байт: $total)")
        } catch (t: Throwable) {
            sb.appendLine("  ошибка чтения: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun sendAndRead(s: BluetoothSocket, cmd: String, label: String, sb: StringBuilder) {
        try {
            sb.appendLine("TX [$label]: ${cmd.trim()}")
            s.outputStream.write(cmd.toByteArray(Charsets.US_ASCII))
            s.outputStream.flush()
            val input = s.inputStream
            val deadline = System.currentTimeMillis() + 1200
            val buf = ByteArray(1024)
            var total = 0
            while (System.currentTimeMillis() < deadline) {
                val avail = try { input.available() } catch (_: Throwable) { 0 }
                if (avail > 0) {
                    val n = input.read(buf, 0, minOf(avail, buf.size))
                    if (n > 0) {
                        appendRx(sb, buf, n)
                        total += n
                    }
                } else {
                    try { Thread.sleep(50) } catch (_: InterruptedException) {}
                }
            }
            if (total == 0) sb.appendLine("  (ответа нет)")
        } catch (t: Throwable) {
            sb.appendLine("  TX [$label] ошибка: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun appendRx(sb: StringBuilder, buf: ByteArray, n: Int) {
        sb.appendLine("  RX ($n): ${toHex(buf, n)}")
        sb.appendLine("  ASCII: ${toAscii(buf, n)}")
    }

    private fun toHex(b: ByteArray, len: Int): String =
        (0 until len).joinToString(" ") { String.format("%02X", b[it]) }

    private fun toAscii(b: ByteArray, len: Int): String =
        (0 until len).joinToString("") { i ->
            val v = b[i].toInt() and 0xFF
            if (v in 32..126) v.toChar().toString() else "."
        }
}
