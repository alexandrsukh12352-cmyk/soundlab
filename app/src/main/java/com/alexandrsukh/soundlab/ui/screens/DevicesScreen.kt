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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.alexandrsukh.soundlab.data.Preset

@Composable
fun DevicesScreen(vm: AppViewModel) {
    var pickerFor by remember { mutableStateOf<String?>(null) }
    var appPickerFor by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val dev = vm.activeDevice
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Сейчас подключено",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(dev?.name ?: "—", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${dev?.kindLabel ?: ""} · профиль: ${vm.activeProfile?.name ?: "—"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text("Профили устройств", style = MaterialTheme.typography.titleSmall)
        Text(
            "При подключении устройства приложение автоматически включает назначенный пресет (если включено «Авто»).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val ordered = remember(vm.profiles, vm.activeProfile?.id) {
            val a = vm.profiles.firstOrNull { it.id == vm.activeProfile?.id }
            if (a != null) listOf(a) + vm.profiles.filter { it.id != a.id } else vm.profiles
        }
        ordered.forEach { profile ->
            val presetName = vm.allPresets.firstOrNull { it.id == profile.presetId }?.name ?: "—"
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.titleSmall)
                            if (profile.description.isNotBlank()) {
                                Text(
                                    profile.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (profile.keywords.isNotEmpty()) {
                                Text(
                                    "Слова: ${profile.keywords.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!profile.builtin) {
                            TextButton(onClick = { vm.deleteProfile(profile.id) }) { Text("✕") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Пресет: $presetName",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = { pickerFor = profile.id }) { Text("Сменить") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Автоприменение",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = profile.autoApply,
                            onCheckedChange = { vm.updateProfileAutoApply(profile.id, it) }
                        )
                    }
                }
            }
        }

        OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
            Text("+ Добавить устройство")
        }

        Text("Пресеты по приложениям", style = MaterialTheme.typography.titleSmall)
        Text(
            "Когда в приложении заиграет музыка, SoundLab автоматически включит назначенный пресет.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val knownApps = appList()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                knownApps.forEach { (pkg, label) ->
                    val presetId = vm.appPresets[pkg]
                    val presetName = presetId?.let { id -> vm.allPresets.firstOrNull { it.id == id }?.name } ?: "—"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                label + if (pkg == vm.playingPackage) "  ● играет" else "",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                presetName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (presetId != null) {
                            TextButton(onClick = { vm.clearAppPreset(pkg) }) { Text("✕") }
                        }
                        TextButton(onClick = { appPickerFor = pkg }) { Text("Сменить") }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    pickerFor?.let { id ->
        PresetPickerDialog(
            title = "Пресет для устройства",
            presets = vm.allPresets,
            selectedId = vm.profiles.firstOrNull { it.id == id }?.presetId ?: "",
            onSelect = { vm.updateProfilePreset(id, it) },
            onDismiss = { pickerFor = null }
        )
    }

    appPickerFor?.let { pkg ->
        PresetPickerDialog(
            title = "Пресет для приложения",
            presets = vm.devicePresets,
            selectedId = vm.appPresets[pkg] ?: "",
            onSelect = { vm.setAppPreset(pkg, it) },
            onDismiss = { appPickerFor = null }
        )
    }

    if (showAdd) {
        AddDeviceDialog(
            presets = vm.allPresets,
            onDismiss = { showAdd = false },
            onAdd = { name, keywords, presetId ->
                vm.addCustomProfile(name, keywords, presetId)
                showAdd = false
            }
        )
    }
}

@Composable
private fun AddDeviceDialog(
    presets: List<Preset>,
    onDismiss: () -> Unit,
    onAdd: (String, List<String>, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var presetId by remember { mutableStateOf(presets.firstOrNull()?.id ?: "flat") }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новое устройство") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Слова из имени BT-устройства (через запятую)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Пресет: ${presets.firstOrNull { it.id == presetId }?.name ?: "—"}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = { showPicker = true }) { Text("Выбрать") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, keywords.split(","), presetId) }) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )

    if (showPicker) {
        PresetPickerDialog(
            title = "Пресет",
            presets = presets,
            selectedId = presetId,
            onSelect = { presetId = it },
            onDismiss = { showPicker = false }
        )
    }
}


private fun appList(): List<Pair<String, String>> = listOf(
    "com.vkontakte.android" to "VK",
    "com.uma.musicvk" to "VK Музыка",
    "com.google.android.youtube" to "YouTube",
    "com.google.android.apps.youtube.music" to "YouTube Music",
    "ru.yandex.music" to "Яндекс Музыка",
    "com.spotify.music" to "Spotify",
    "com.apple.android.music" to "Apple Music",
    "com.soundcloud.android" to "SoundCloud"
)