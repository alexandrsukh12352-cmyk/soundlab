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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Открывает встроенные звуковые эффекты (MiSound / Dolby Atmos), иначе — системные настройки звука. */
fun openSystemSoundEffects(context: Context) {
    for (pkg in listOf("com.miui.misound", "com.dolby.dax")) {
        try {
            val i = context.packageManager.getLaunchIntentForPackage(pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return
            }
        } catch (_: Throwable) {
        }
    }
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
                    "Доступно обновление ${vm.updateState.latest?.tag ?: ""} — нажми, чтобы установить",
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        // Активное устройство + EQ
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Активное устройство",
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
                        val sp = vm.allPresets.firstOrNull { it.id == vm.systemPresetId }
                        Text(
                            "Пресет: ${sp?.name ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = vm.systemEqEnabled,
                        onCheckedChange = { vm.updateSystemEqEnabled(it) }
                    )
                }
                TextButton(onClick = { onOpenTab(Tab.EQ) }) { Text("Открыть эквалайзер →") }
            }
        }

        // Фоновая работа
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Работать в фоне", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "EQ остаётся активным после закрытия приложения (уведомление + автозапуск)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = vm.backgroundEnabled,
                        onCheckedChange = { vm.updateBackgroundEnabled(it) }
                    )
                }
                if (vm.backgroundEnabled) {
                    Text(
                        "Если система всё равно выгружает приложение — разреши автозапуск и сними ограничение батареи для SoundLab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Dolby Atmos
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dolby Atmos (встроенный)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Наш EQ и встроенный Dolby работают вместе — оба эффекта в системной цепочке. Управлять Dolby из стороннего приложения Android не даёт: открой его настройки кнопкой ниже (профили/эквалайзер Dolby), а наш EQ будет добавляться поверх.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { openSystemSoundEffects(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Открыть звуковые эффекты Dolby")
                }
            }
        }

        // Пресеты
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Пресеты и AutoEq", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${vm.allPresets.size} пресетов: рок, панк, гранж, кино, ночь, бас, AutoEq для Nothing Ear (a) и JBL Tune 770NC…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onOpenPresets) { Text("Открыть каталог →") }
            }
        }

        // Как это работает
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Как это работает", style = MaterialTheme.typography.titleSmall)
                Text(
                    "• Системный EQ действует на звук всех приложений: динамик, провод и (на Redmi Note 13 Pro+) Bluetooth.\n" +
                        "• Профиль устройства автоматически включает свой пресет при подключении (колонка, наушники, проектор → «Кино»).\n" +
                        "• Фоновая работа держит EQ включённым, пока приложение не выгружено системой.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
