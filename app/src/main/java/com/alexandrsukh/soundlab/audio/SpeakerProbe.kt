package com.alexandrsukh.soundlab.audio

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.reflect.Method
import java.util.UUID

/**
 * Экспериментальный пробник управления Xiaomi-колонкой (без Xiaomi Home).
 * 1) Показывает закешированные UUID устройства.
 * 2) Пытается открыть SDP-сервис mico (UUID 6d69636f), secure + insecure.
 * 3) Перебирает RFCOMM-каналы 1..24 и слушает приветствие каждого.
 * 4) Перебирает L2CAP PSM 1..30 (через скрытый createL2capSocket) — вдруг mico там.
 * Только чтение; ничего не отправляем и не меняем.
 */
object SpeakerProbe {

    // Реальный 128-битный UUID сервиса mico из кеша SDP колонки Xiaomi Speaker-6823
    // (НЕ base-UUID 6d69636f-0000-1000-8000-00805f9b34fb — из-за него SDP и падал)
    val MICO_UUID: UUID = UUID.fromString("6d69636f-b6d4-871f-40ac-7f0548477f0e")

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
    suspend fun probe(context: Context, address: String, listenMs: Int = 1000): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        try {
            val cr = context.applicationContext.contentResolver
            val h1 = Settings.Global.getInt(cr, "hidden_api_policy", -1)
            val h2 = Settings.Global.getInt(cr, "hidden_api_policy_pre_p_apps", -1)
            val h3 = Settings.Global.getInt(cr, "hidden_api_policy_p_apps", -1)
            sb.appendLine("hidden_api_policy=$h1 pre_p=$h2 p_apps=$h3 (1 = снят)")
        } catch (_: Throwable) {}
        val adapter = try { BluetoothAdapter.getDefaultAdapter() } catch (_: Throwable) { null }
        val device = try { adapter?.getRemoteDevice(address) } catch (_: Throwable) { null }
        if (device == null) return@withContext "Устройство не найдено"
        try { if (adapter?.isDiscovering == true) adapter.cancelDiscovery() } catch (_: Throwable) {}
        try { sb.appendLine("Устройство: ${device.name ?: address}, bond=${device.bondState}") } catch (_: Throwable) {}
        try {
            val uuids = device.uuids.orEmpty().joinToString(", ") { it.uuid.toString() }
            sb.appendLine("UUIDs (кеш): ${uuids.ifBlank { "нет" }}")
        } catch (t: Throwable) {
            sb.appendLine("UUIDs: ошибка ${t.javaClass.simpleName}: ${t.message}")
        }

        // 1) SDP-сервис mico: secure + insecure
        var micoOpened = false
        for (secure in listOf(true, false)) {
            val tag = if (secure) "SDP secure" else "SDP insecure"
            try {
                val s = if (secure) {
                    device.createRfcommSocketToServiceRecord(MICO_UUID)
                } else {
                    device.createInsecureRfcommSocketToServiceRecord(MICO_UUID)
                }
                s.connect()
                micoOpened = true
                sb.appendLine("$tag: ОТКРЫТ (mico!)")
                readSome(s, maxOf(listenMs, 3000), sb)
                try { s.close() } catch (_: Throwable) {}
            } catch (t: Throwable) {
                sb.appendLine("$tag: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
        if (micoOpened) {
            sb.appendLine("mico открыт по SDP — перебор каналов/L2CAP пропущен.")
            return@withContext sb.toString()
        }

        // 2) RFCOMM-каналы 1..24
        sb.appendLine("--- RFCOMM каналы 1..24 ---")
        val rfStart = System.currentTimeMillis()
        for (ch in 1..24) {
            if (System.currentTimeMillis() - rfStart > 60_000) {
                sb.appendLine("  (стоп по времени на канале $ch)")
                break
            }
            val s = tryOpenRfcomm(device, ch) ?: continue
            sb.appendLine("Канал $ch: ОТКРЫТ")
            readSome(s, listenMs, sb)
            try { s.close() } catch (_: Throwable) {}
        }

        // 3) L2CAP PSM 1..30 (скрытый API createL2capSocket / createInsecureL2capSocket)
        var l2capMethod: Method? = null
        var l2capErr: String? = null
        for (name in listOf("createL2capSocket", "createInsecureL2capSocket")) {
            try {
                l2capMethod = device.javaClass.getMethod(name, Int::class.javaPrimitiveType)
                sb.appendLine("L2CAP: найден метод $name")
                break
            } catch (t: Throwable) {
                l2capErr = "${t.javaClass.simpleName}: ${t.message}"
            }
        }
        if (l2capMethod == null) {
            sb.appendLine("L2CAP: методы недоступны ($l2capErr)")
            sb.appendLine("Подсказка: на ПК запусти Enable-HiddenApi.bat (adb), затем перезапусти SoundLab.")
        } else {
            val l2Method = l2capMethod
            sb.appendLine("--- L2CAP PSM 1..30 ---")
            val l2Start = System.currentTimeMillis()
            for (psm in 1..30) {
                if (System.currentTimeMillis() - l2Start > 90_000) {
                    sb.appendLine("  (стоп по времени на PSM $psm)")
                    break
                }
                val s = tryOpenL2cap(device, l2Method, psm) ?: continue
                sb.appendLine("PSM $psm: ОТКРЫТ")
                readSome(s, listenMs, sb)
                try { s.close() } catch (_: Throwable) {}
            }
        }
        sb.toString()
    }

    private fun tryOpenRfcomm(device: BluetoothDevice, ch: Int): BluetoothSocket? {
        return try {
            val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            val s = m.invoke(device, ch) as BluetoothSocket
            s.connect()
            s
        } catch (_: Throwable) {
            null
        }
    }

    private fun tryOpenL2cap(device: BluetoothDevice, method: Method, psm: Int): BluetoothSocket? {
        return try {
            val s = method.invoke(device, psm) as BluetoothSocket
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
            if (total == 0) sb.appendLine("  (тишина)")
        } catch (t: Throwable) {
            sb.appendLine("  ошибка чтения: ${t.javaClass.simpleName}: ${t.message}")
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
