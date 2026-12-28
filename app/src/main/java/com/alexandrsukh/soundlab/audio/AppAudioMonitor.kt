package com.alexandrsukh.soundlab.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper

/**
 * Мониторинг: какое приложение сейчас воспроизводит медиа.
 * Использует AudioManager.getActivePlaybackConfigurations() + reflection к скрытым
 * getClientUid()/isActive() (на части версий Android они недоступны — тогда метод вернёт null).
 */
class AppAudioMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val pm = appContext.packageManager
    private var callback: AudioManager.AudioPlaybackCallback? = null

    /** packageName приложения, которое сейчас играет медиа, либо null. */
    fun currentPlayingPackage(): String? {
        return try {
            val list: List<AudioPlaybackConfiguration> = audioManager.activePlaybackConfigurations ?: return null
            for (cfg in list) {
                val usage = try { cfg.audioAttributes?.usage ?: 0 } catch (_: Throwable) { 0 }
                if (usage != AudioAttributes.USAGE_MEDIA && usage != AudioAttributes.USAGE_GAME) continue
                val active = try {
                    val m = cfg.javaClass.getMethod("isActive")
                    m.invoke(cfg) as? Boolean ?: true
                } catch (_: Throwable) {
                    try {
                        val m = cfg.javaClass.getMethod("getPlayerState")
                        (m.invoke(cfg) as? Int) == 2
                    } catch (_: Throwable) {
                        true
                    }
                }
                if (!active) continue
                val uid: Int? = try {
                    val m = cfg.javaClass.getMethod("getClientUid")
                    m.invoke(cfg) as? Int
                } catch (_: Throwable) {
                    null
                }
                if (uid != null && uid > 0) {
                    val pkgs = try { pm.getPackagesForUid(uid) } catch (_: Throwable) { null }
                    if (!pkgs.isNullOrEmpty()) return pkgs[0]
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun start(onChange: () -> Unit) {
        stop()
        try {
            val cb = object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                    onChange()
                }
            }
            callback = cb
            audioManager.registerAudioPlaybackCallback(cb, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) {
        }
    }

    fun stop() {
        callback?.let {
            try { audioManager.unregisterAudioPlaybackCallback(it) } catch (_: Throwable) {}
        }
        callback = null
    }
}
