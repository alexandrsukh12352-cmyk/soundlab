package com.alexandrsukh.soundlab.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

data class OutputInfo(val name: String, val type: Int) {
    val isBluetooth: Boolean
        get() = type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            type == AudioDeviceInfo.TYPE_BLE_SPEAKER

    val isWired: Boolean
        get() = type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            type == AudioDeviceInfo.TYPE_AUX_LINE

    val isSpeaker: Boolean
        get() = type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER

    val kindLabel: String
        get() = when {
            isBluetooth -> "Bluetooth"
            isWired -> "Провод"
            isSpeaker -> "Динамик телефона"
            else -> "Другое"
        }
}

class DeviceMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var callback: AudioDeviceCallback? = null

    fun currentOutput(): OutputInfo {
        val devices = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        } catch (_: Throwable) {
            emptyList()
        }
        fun find(vararg types: Int) = devices.firstOrNull { d -> types.any { it == d.type } }

        val bt = find(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        )
        val wired = find(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_AUX_LINE
        )
        val speaker = find(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        val chosen = bt ?: wired ?: speaker
        return if (chosen != null) {
            val name = chosen.productName?.toString()?.trim().takeUnless { it.isNullOrBlank() } ?: "Устройство"
            OutputInfo(name, chosen.type)
        } else {
            OutputInfo("Динамик телефона", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        }
    }

    fun start(onChange: () -> Unit) {
        stop()
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                onChange()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                onChange()
            }
        }
        callback = cb
        try {
            audioManager.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) {}
    }

    fun stop() {
        callback?.let {
            try {
                audioManager.unregisterAudioDeviceCallback(it)
            } catch (_: Throwable) {}
        }
        callback = null
    }
}
