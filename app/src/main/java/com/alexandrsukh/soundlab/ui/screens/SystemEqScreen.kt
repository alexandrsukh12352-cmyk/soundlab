package com.alexandrsukh.soundlab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SystemEqScreen(vm: AppViewModel, onOpenPresets: () -> Unit = {}) {
    var showSave by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Системный эквалайзер", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (vm.systemEqAvailable) {
                                "Действует на все приложения: динамик и провод"
                            } else {
                                "Недоступен: ${vm.systemEqError ?: "ошибка"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = vm.systemEqEnabled, onCheckedChange = { vm.updateSystemEqEnabled(it) })
                }
                val dev = vm.activeDevice
                if (dev?.isBluetooth == true) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Подключён Bluetooth (${dev.name}). На Redmi Note 13 Pro+ системный EQ применяется и к Bluetooth (эффекты сессии 0 в A2DP-выходе). Если изменения не слышны — используй «Плеер с DSP».",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                val bands = vm.systemEqBands
                if (bands.isNotEmpty()) {
                    Text(
                        "Аппаратный эквалайзер: ${bands.size} полос (${bands.joinToString(", ") { it.toInt().toString() }} Гц), диапазон ${vm.systemEqRange.first.toInt()}…${vm.systemEqRange.second.toInt()} дБ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text("Пресет", style = MaterialTheme.typography.titleSmall)
        PresetChips(
            presets = vm.allPresets,
            selectedId = vm.systemPresetId,
            onSelect = { vm.selectSystemPreset(it) }
        )
        TextButton(onClick = onOpenPresets) { Text("Каталог пресетов (с категориями и AutoEq) →") }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                EqCurve(
                    gains = vm.systemGains,
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                )
            }
        }

        BandSliders(gains = vm.systemGains, onChange = { i, v -> vm.setSystemBand(i, v) })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.resetSystemBands() }, modifier = Modifier.weight(1f)) {
                Text("Сбросить кривую")
            }
            Button(onClick = { showSave = true }, modifier = Modifier.weight(1f)) {
                Text("Сохранить пресет")
            }
        }

        Text("Доп. эффекты (системные)", style = MaterialTheme.typography.titleSmall)
        ParamSlider("Bass Boost", vm.systemBass) { vm.updateSystemBass(it) }
        ParamSlider("Virtualizer (объём)", vm.systemVirt) { vm.updateSystemVirt(it) }
        ParamSlider("Loudness (громкость)", vm.systemLoud) { vm.updateSystemLoud(it) }

        Spacer(Modifier.height(8.dp))
    }

    if (showSave) {
        SavePresetDialog(
            onDismiss = { showSave = false },
            onSave = { name ->
                vm.saveCustomPreset(
                    name = name,
                    gains = vm.systemGains,
                    bass = vm.systemBass,
                    virt = vm.systemVirt,
                    loud = vm.systemLoud,
                    applyToSystem = true,
                    applyToPlayer = false
                )
            }
        )
    }
}
