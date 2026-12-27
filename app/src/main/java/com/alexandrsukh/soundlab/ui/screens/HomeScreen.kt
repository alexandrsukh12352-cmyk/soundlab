package com.alexandrsukh.soundlab.ui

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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(vm: AppViewModel, onOpenTab: (Tab) -> Unit, onOpenSettings: () -> Unit) {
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
                Text(
                    "Профиль: ${vm.activeProfile?.name ?: "—"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                val preset = vm.allPresets.firstOrNull { it.id == vm.activeProfile?.presetId }
                Text(
                    "Автопресет профиля: ${preset?.name ?: "—"}${if (vm.activeProfile?.autoApply == true) "" else " (авто выкл.)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Системный EQ", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Все приложения · динамик и провод",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = vm.systemEqEnabled,
                        onCheckedChange = { vm.updateSystemEqEnabled(it) }
                    )
                }
                val sp = vm.allPresets.firstOrNull { it.id == vm.systemPresetId }
                Text("Пресет: ${sp?.name ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { onOpenTab(Tab.EQ) }) { Text("Открыть настройку →") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Плеер с DSP", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Любой выход, включая Bluetooth",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = vm.playerDspEnabled,
                        onCheckedChange = { vm.updatePlayerDspEnabled(it) }
                    )
                }
                val pp = vm.allPresets.firstOrNull { it.id == vm.playerPresetId }
                Text("Пресет: ${pp?.name ?: "—"}", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { onOpenTab(Tab.PLAYER) }) { Text("Открыть плеер →") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Как это работает", style = MaterialTheme.typography.titleSmall)
                Text(
                    "• Динамик телефона и провод — системный EQ действует на звук любых приложений.\n" +
                        "• Bluetooth: на Redmi Note 13 Pro+ (HyperOS 3) системные эффекты сессии 0 включены в цепочку A2DP-выхода — EQ работает и на колонке/наушниках. На части других прошивок BT идёт мимо системного EQ — там для BT используй «Плеер с DSP».\n" +
                        "• Режим «Кино» для проектора: подключил колонку проектора → профиль «Проектор» автоматически ставит пресет «Кино».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
