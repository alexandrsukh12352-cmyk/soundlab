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
                    "Р”РѕСЃС‚СѓРїРЅРѕ РѕР±РЅРѕРІР»РµРЅРёРµ ${vm.updateState.latest?.tag ?: ""} вЂ” РЅР°Р¶РјРё, С‡С‚РѕР±С‹ СѓСЃС‚Р°РЅРѕРІРёС‚СЊ",
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "РђРєС‚РёРІРЅРѕРµ СѓСЃС‚СЂРѕР№СЃС‚РІРѕ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(vm.activeDevice?.name ?: "вЂ”", style = MaterialTheme.typography.headlineSmall)
                Text(
                    vm.activeDevice?.kindLabel ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text(
                    "РџСЂРѕС„РёР»СЊ: ${vm.activeProfile?.name ?: "вЂ”"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                val preset = vm.allPresets.firstOrNull { it.id == vm.activeProfile?.presetId }
                Text(
                    "РђРІС‚РѕРїСЂРµСЃРµС‚ РїСЂРѕС„РёР»СЏ: ${preset?.name ?: "вЂ”"}${if (vm.activeProfile?.autoApply == true) "" else " (Р°РІС‚Рѕ РІС‹РєР».)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("РЎРёСЃС‚РµРјРЅС‹Р№ EQ", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Р’СЃРµ РїСЂРёР»РѕР¶РµРЅРёСЏ В· РґРёРЅР°РјРёРє Рё РїСЂРѕРІРѕРґ",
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
                Text("РџСЂРµСЃРµС‚: ${sp?.name ?: "вЂ”"}", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { onOpenTab(Tab.EQ) }) { Text("РћС‚РєСЂС‹С‚СЊ РЅР°СЃС‚СЂРѕР№РєСѓ в†’") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("РџР»РµРµСЂ СЃ DSP", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Р›СЋР±РѕР№ РІС‹С…РѕРґ, РІРєР»СЋС‡Р°СЏ Bluetooth",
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
                Text("РџСЂРµСЃРµС‚: ${pp?.name ?: "вЂ”"}", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { onOpenTab(Tab.PLAYER) }) { Text("РћС‚РєСЂС‹С‚СЊ РїР»РµРµСЂ в†’") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("РљР°Рє СЌС‚Рѕ СЂР°Р±РѕС‚Р°РµС‚", style = MaterialTheme.typography.titleSmall)
                Text(
                    "вЂў Р”РёРЅР°РјРёРє С‚РµР»РµС„РѕРЅР° Рё РїСЂРѕРІРѕРґ вЂ” СЃРёСЃС‚РµРјРЅС‹Р№ EQ РґРµР№СЃС‚РІСѓРµС‚ РЅР° Р·РІСѓРє Р»СЋР±С‹С… РїСЂРёР»РѕР¶РµРЅРёР№.\n" +
                        "вЂў Bluetooth (РєРѕР»РѕРЅРєР°, РЅР°СѓС€РЅРёРєРё, РїСЂРѕРµРєС‚РѕСЂ) вЂ” Android РїСѓСЃРєР°РµС‚ BT РјРёРјРѕ СЃРёСЃС‚РµРјРЅРѕРіРѕ EQ, РїРѕСЌС‚РѕРјСѓ РЅР° BT СЌРєРІР°Р»Р°Р№Р·РµСЂ СЂР°Р±РѕС‚Р°РµС‚ С‚РѕР»СЊРєРѕ РІ РЅР°С€РµРј РїР»РµРµСЂРµ СЃ DSP.\n" +
                        "вЂў Р РµР¶РёРј В«РљРёРЅРѕВ» РґР»СЏ РїСЂРѕРµРєС‚РѕСЂР°: РїРѕРґРєР»СЋС‡РёР» РєРѕР»РѕРЅРєСѓ РїСЂРѕРµРєС‚РѕСЂР° в†’ РїСЂРѕС„РёР»СЊ В«РџСЂРѕРµРєС‚РѕСЂВ» Р°РІС‚РѕРјР°С‚РёС‡РµСЃРєРё СЃС‚Р°РІРёС‚ РїСЂРµСЃРµС‚ В«РљРёРЅРѕВ».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
