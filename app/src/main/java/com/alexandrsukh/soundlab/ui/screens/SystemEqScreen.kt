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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemEqScreen(vm: AppViewModel, onOpenPresets: () -> Unit = {}) {
    var showSave by remember { mutableStateOf(false) }
    var fineMode by remember { mutableStateOf(false) }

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
                            "Подключён Bluetooth (${dev.name}). Поддержка системного EQ на Bluetooth зависит от устройства — на Redmi Note 13 Pro+ работает.",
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

        Row(verticalAlignment = Alignment.CenterVertically) {
            val presetName = vm.allPresets.firstOrNull { it.id == vm.systemPresetId }?.name ?: "—"
            Text(
                if (vm.systemModified) "Ручная настройка · изменён" else "Пресет: $presetName",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenPresets) { Text("Сменить →") }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                EqCurve(
                    gains = vm.systemGains,
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Полосы:",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !fineMode,
                onClick = { fineMode = false },
                label = { Text("10 полос") }
            )
            FilterChip(
                selected = fineMode,
                onClick = { fineMode = true },
                label = { Text("5+5 точно") }
            )
        }
        if (fineMode) {
            BandSliders(
                gains = vm.systemGains,
                onChange = { i, v -> vm.setSystemBand(i, v) },
                indices = 0..4,
                big = true
            )
            Spacer(Modifier.height(6.dp))
            BandSliders(
                gains = vm.systemGains,
                onChange = { i, v -> vm.setSystemBand(i, v) },
                indices = 5..9,
                big = true
            )
        } else {
            BandSliders(gains = vm.systemGains, onChange = { i, v -> vm.setSystemBand(i, v) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.resetSystemBands() }, modifier = Modifier.weight(1f)) {
                Text("Сбросить всё")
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
