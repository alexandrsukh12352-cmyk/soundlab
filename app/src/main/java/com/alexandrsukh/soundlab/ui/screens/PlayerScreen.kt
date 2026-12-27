package com.alexandrsukh.soundlab.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun PlayerScreen(vm: AppViewModel) {
    var showSave by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableStateOf<Float?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addTracks(uris)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---------- РЎРµР№С‡Р°СЃ РёРіСЂР°РµС‚ ----------
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val track = vm.tracks.getOrNull(vm.currentIndex)
                Text(
                    track?.name ?: "РќРёС‡РµРіРѕ РЅРµ РёРіСЂР°РµС‚",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val dur = maxOf(vm.durationMs, 1L).toFloat()
                val pos = (dragPosition ?: vm.positionMs.toFloat()).coerceIn(0f, dur)
                Slider(
                    value = pos,
                    onValueChange = { dragPosition = it },
                    onValueChangeFinished = {
                        dragPosition?.let { vm.seekTo(it.toLong()) }
                        dragPosition = null
                    },
                    valueRange = 0f..dur,
                    enabled = track != null
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        formatMs(pos.toLong()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        formatMs(vm.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { vm.prevTrack() }) { Text("вЏ®", style = MaterialTheme.typography.titleLarge) }
                    Button(onClick = { vm.togglePlay() }, shape = CircleShape) {
                        Text(if (vm.isPlaying) "вЏё РџР°СѓР·Р°" else "в–¶ РРіСЂР°С‚СЊ")
                    }
                    TextButton(onClick = { vm.nextTrack() }) { Text("вЏ­", style = MaterialTheme.typography.titleLarge) }
                }
                vm.playerMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Р”РѕР±Р°РІРёС‚СЊ Р°СѓРґРёРѕС„Р°Р№Р»С‹")
                }
            }
        }

        // ---------- DSP ----------
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DSP-СЌРєРІР°Р»Р°Р№Р·РµСЂ РїР»РµРµСЂР°", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Р Р°Р±РѕС‚Р°РµС‚ СЃ Р»СЋР±С‹Рј РІС‹С…РѕРґРѕРј, РІРєР»СЋС‡Р°СЏ Bluetooth",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = vm.playerDspEnabled, onCheckedChange = { vm.updatePlayerDspEnabled(it) })
                }
                PresetChips(
                    presets = vm.allPresets,
                    selectedId = vm.playerPresetId,
                    onSelect = { vm.selectPlayerPreset(it) }
                )
                EqCurve(
                    gains = vm.playerGains,
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    lineColor = MaterialTheme.colorScheme.secondary
                )
                BandSliders(gains = vm.playerGains, onChange = { i, v -> vm.setPlayerBand(i, v) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.resetPlayerBands() }, modifier = Modifier.weight(1f)) {
                        Text("РЎР±СЂРѕСЃ")
                    }
                    Button(onClick = { showSave = true }, modifier = Modifier.weight(1f)) {
                        Text("РЎРѕС…СЂР°РЅРёС‚СЊ РїСЂРµСЃРµС‚")
                    }
                }
            }
        }

        // ---------- РўСЂРµРєРё ----------
        if (vm.tracks.isNotEmpty()) {
            Text("РўСЂРµРєРё (${vm.tracks.size})", style = MaterialTheme.typography.titleSmall)
            vm.tracks.forEachIndexed { index, track ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { vm.playTrack(index) }
                        ) {
                            Text(
                                track.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (index == vm.currentIndex) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                if (index == vm.currentIndex) "РРіСЂР°РµС‚ СЃРµР№С‡Р°СЃ" else "РќР°Р¶РјРё, С‡С‚РѕР±С‹ РёРіСЂР°С‚СЊ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { vm.removeTrack(index) }) { Text("вњ•") }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showSave) {
        SavePresetDialog(
            onDismiss = { showSave = false },
            onSave = { name ->
                vm.saveCustomPreset(
                    name = name,
                    gains = vm.playerGains,
                    bass = 0f,
                    virt = 0f,
                    loud = 0f,
                    applyToSystem = false,
                    applyToPlayer = true
                )
            }
        )
    }
}
