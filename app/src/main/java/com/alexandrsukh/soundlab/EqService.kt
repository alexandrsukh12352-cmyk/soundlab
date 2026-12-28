package com.alexandrsukh.soundlab

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Foreground-сервис: держит процесс живым, чтобы системный EQ (AudioEffect на сессии 0)
 * продолжал работать после закрытия UI. Уведомление — low importance.
 */
class EqService : Service() {

    override fun onCreate() {
        super.onCreate()
        running = true
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(
            CHANNEL_ID,
            "SoundLab — эквалайзер",
            NotificationManager.IMPORTANCE_LOW
        )
        ch.description = "Фоновая работа эквалайзера"
        nm.createNotificationChannel(ch)
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SoundLab")
            .setContentText("Эквалайзер работает в фоне")
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "soundlab_eq"
        const val NOTIF_ID = 1001

        @Volatile
        private var running = false

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, EqService::class.java))
            } catch (_: Throwable) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, EqService::class.java))
            } catch (_: Throwable) {
            }
        }

        /** Обновляет текст уведомления под реальное состояние эквалайзера (если сервис запущен). */
        fun update(context: Context, enabled: Boolean) {
            if (!running) return
            try {
                val nm = context.getSystemService(NotificationManager::class.java)
                val pi = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val n = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("SoundLab")
                    .setContentText(if (enabled) "Эквалайзер включён" else "Эквалайзер выключен")
                    .setOngoing(true)
                    .setContentIntent(pi)
                    .build()
                nm.notify(NOTIF_ID, n)
            } catch (_: Throwable) {
            }
        }
    }
}
