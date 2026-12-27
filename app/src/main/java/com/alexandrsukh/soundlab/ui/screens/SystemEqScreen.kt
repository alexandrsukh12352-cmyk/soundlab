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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SystemEqScreen(vm: AppViewModel) {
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
                        Text("РЎРёСЃС‚РµРјРЅС‹Р№ СЌРєРІР°Р»Р°Р№Р·РµСЂ", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (vm.systemEqAvailable) {
                                "Р”РµР№СЃС‚РІСѓРµС‚ РЅР° РІСЃРµ РїСЂРёР»РѕР¶РµРЅРёСЏ: РґРёРЅР°РјРёРє Рё РїСЂРѕРІРѕРґ"
                            } else {
                                "РќРµРґРѕСЃС‚СѓРїРµРЅ: ${vm.systemEqError ?: "РѕС€РёР±РєР°"}"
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
                            "РЎРµР№С‡Р°СЃ РїРѕРґРєР»СЋС‡С‘РЅ Bluetooth (${dev.name}). РЎРёСЃС‚РµРјРЅС‹Р№ EQ РЅР° Bluetooth РЅРµ РґРµР№СЃС‚РІСѓРµС‚ вЂ” РґР»СЏ BT РёСЃРїРѕР»СЊР·СѓР№ В«РџР»РµРµСЂ СЃ DSPВ».",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                val bands = vm.systemEqBands
                if (bands.isNotEmpty()) {
                    Text(
                        "РђРїРїР°СЂР°С‚РЅС‹Р№ СЌРєРІР°Р»Р°Р№Р·РµСЂ: ${bands.size} РїРѕР»РѕСЃ (${bands.joinToString(", ") { it.toInt().toString() }} Р“С†), РґРёР°РїР°Р·РѕРЅ ${vm.systemEqRange.first.toInt()}вЂ¦${vm.systemEqRange.second.toInt()} РґР‘",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text("РџСЂРµСЃРµС‚", style = MaterialTheme.typography.titleSmall)
        PresetChips(
            presets = vm.allPresets,
            selectedId = vm.systemPresetId,
            onSelect = { vm.selectSystemPreset(it) }
        )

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
                Text("РЎР±СЂРѕСЃРёС‚СЊ РєСЂРёРІСѓСЋ")
            }
            Button(onClick = { showSave = true }, modifier = Modifier.weight(1f)) {
                Text("РЎРѕС…СЂР°РЅРёС‚СЊ РїСЂРµСЃРµС‚")
            }
        }

        Text("Р”РѕРї. СЌС„С„РµРєС‚С‹ (СЃРёСЃС‚РµРјРЅС‹Рµ)", style = MaterialTheme.typography.titleSmall)
        ParamSlider("Bass Boost", vm.systemBass) { vm.updateSystemBass(it) }
        ParamSlider("Virtualizer (РѕР±СЉС‘Рј)", vm.systemVirt) { vm.updateSystemVirt(it) }
        ParamSlider("Loudness (РіСЂРѕРјРєРѕСЃС‚СЊ)", vm.systemLoud) { vm.updateSystemLoud(it) }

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
