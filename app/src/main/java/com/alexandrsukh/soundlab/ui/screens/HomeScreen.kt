package com.alexandrsukh.soundlab.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Реализация встроенных звуковых эффектов (например, "dolby") из Settings.Global. */
fun systemEffectImplementer(context: Context): String? = try {
    Settings.Global.getString(context.contentResolver, "effect_implementer")?.takeIf { it.isNotBlank() }
} catch (_: Throwable) {
    null
}

/** Открывает встроенные звуковые эффекты (стараемся попасть сразу в Dolby Atmos), иначе — настройки звука. */
fun openSystemSoundEffects(context: Context) {
    val pm = context.packageManager
    // 1) пробуем сразу открыть экран Dolby Atmos внутри MiSound (по имени activity)
    for (pkg in listOf("com.miui.misound", "com.dolby.dax")) {
        try {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkg, android.content.pm.PackageManager.GET_ACTIVITIES)
            val acts = info.activities ?: emptyArray()
            val target = acts.firstOrNull {
                it.exported && (it.name.contains("dolby", ignoreCase = true) || it.name.contains("atmos", ignoreCase = true))
            }
            if (target != null) {
                val i = Intent().setClassName(pkg, target.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return
            }
        } catch (_: Throwable) {
        }
    }
    // 2) обычный запуск приложения звуковых эффектов
    for (pkg in listOf("com.miui.misound", "com.dolby.dax")) {
        try {
            val i = pm.getLaunchIntentForPackage(pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return
            }
        } catch (_: Throwable) {
        }
    }
    // 3) системные настройки звука
    try {
        context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        try {
            context.startActivity(Intent("android.settings.SOUND_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpenTab: (Tab) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPresets: () -> Unit = {}
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (vm.updateState.hasUpdate) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                ),
                modifier = Modifier.fillMaxWidth().clickable { onOpenSettings() }
            ) {
                Text(
                    "Доступно обновление ${vm.updateState.latest?.tag ?: ""} →",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Основная карточка: устройство + эквалайзер + пресет
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Подключено",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(vm.activeDevice?.name ?: "—", style = MaterialTheme.typography.headlineSmall)
                Text(
                    vm.activeDevice?.kindLabel ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Системный эквалайзер", style = MaterialTheme.typography.titleMedium)
                        val presetName = vm.allPresets.firstOrNull { it.id == vm.systemPresetId }?.name ?: "—"
                        Text(
                            if (vm.systemModified) "Пресет: $presetName · изменён" else "Пресет: $presetName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = vm.systemEqEnabled,
                        onCheckedChange = { vm.updateSystemEqEnabled(it) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onOpenTab(Tab.EQ) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Настроить звук") }
                    OutlinedButton(
                        onClick = onOpenPresets,
                        modifier = Modifier.weight(1f)
                    ) { Text("Пресеты") }
                }
            }
        }

        // Компактная строка: работа в фоне
        Card(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Работать в фоне", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (vm.backgroundEnabled) "Включено: EQ не отключается после закрытия" else "Выключено",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = vm.backgroundEnabled,
                    onCheckedChange = { vm.updateBackgroundEnabled(it) }
                )
            }
        }

        // Компактная строка: Dolby Atmos
        Card(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openSystemSoundEffects(context) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Dolby Atmos (встроенный)", style = MaterialTheme.typography.titleMedium)
                    val impl = systemEffectImplementer(context)
                    Text(
                        if (impl != null) "Системные эффекты: $impl · открыть" else "Открыть системные звуковые эффекты",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "›",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (vm.backgroundEnabled) {
            Text(
                "Если система всё равно выгружает приложение — разреши автозапуск и сними ограничение батареи для SoundLab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}
