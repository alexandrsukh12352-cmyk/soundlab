package com.alexandrsukh.soundlab

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alexandrsukh.soundlab.data.SettingsStore

/** Автозапуск фонового сервиса EQ после перезагрузки (если включено в настройках приложения). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            try {
                if (SettingsStore(context).backgroundEnabled) EqService.start(context)
            } catch (_: Throwable) {
            }
        }
    }
}
