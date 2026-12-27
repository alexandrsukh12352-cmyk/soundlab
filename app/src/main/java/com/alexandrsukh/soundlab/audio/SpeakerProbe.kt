package com.alexandrsukh.soundlab.audio

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Экспериментальный пробник проприетарного сервиса Xiaomi-колонки.
 * Сервис mico = 32-битный UUID 0x6D69636F (в SDP колонки: 6d69636f).
 * Подключаемся по RFCOMM (SDP), слушаем входящие байты, ничего не отправляем.
 */
object SpeakerProbe {

    val MICO_UUID: UUID = UUID.fromString("6d69636f-0000-1000-8000-00805f9b34fb")

    data class BondedDevice(val name: String, val address: String)

    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BondedDevice> {
        return try {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return emptyList()
            adapter.bondedDevices.orEmpty().map {
                BondedDevice(it.name ?: "—", it.address)
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun probe(address: String, listenMs: Int = 6000): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        val adapter = try { BluetoothAdapter.getDefaultAdapter() } catch (_: Throwable) { null }
        val device = try { adapter?.getRemoteDevice(address) } catch (_: Throwable) { null }
        if (device == null) return@withContext "Устройство не найдено"

        try { if (adapter?.isDiscovering == true) adapter.cancelDiscovery() } catch (_: Throwable) {}

        var socket: BluetoothSocket? = null
        try {
            sb.appendLine("SDP → UUID $MICO_UUID")
            val s = device.createRfcommSocketToServiceRecord(MICO_UUID)
            s.connect()
            socket = s
            sb.appendLine("Соединение установлено (SDP).")
        } catch (t: Throwable) {
            sb.appendLine("SDP-подключение не удалось: ${t.javaClass.simpleName}: ${t.message}")
            try { socket?.close() } catch (_: Throwable) {}
            socket = null
            try {
                val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                val s = m.invoke(device, 1) as BluetoothSocket
                s.connect()
                socket = s
                sb.appendLine("Соединение установлено через канал 1 (fallback).")
            } catch (t2: Throwable) {
                sb.appendLine("Канал 1 тоже не открылся: ${t2.javaClass.simpleName}: ${t2.message}")
            }
        }

        val s = socket ?: return@withContext sb.toString()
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
                        sb.appendLine("RX ($n): ${toHex(buf, n)}")
                        total += n
                    }
                } else {
                    try { Thread.sleep(100) } catch (_: InterruptedException) {}
                }
            }
            sb.appendLine("Итого принято байт: $total")
        } catch (t: Throwable) {
            sb.appendLine("Ошибка чтения: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            try { s.close() } catch (_: Throwable) {}
        }
        sb.toString()
    }

    private fun toHex(b: ByteArray, len: Int): String =
        (0 until len).joinToString(" ") { String.format("%02X", b[it]) }
}
