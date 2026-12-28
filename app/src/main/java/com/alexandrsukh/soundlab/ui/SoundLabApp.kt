package com.alexandrsukh.soundlab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.alexandrsukh.soundlab.ui.theme.SoundLabTheme

enum class Tab(val title: String, val emoji: String) {
    HOME("Главная", "🏠"),
    EQ("Эквалайзер", "🎚"),
    DEVICES("Устройства", "📡")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundLabApp(vm: AppViewModel) {
    SoundLabTheme {
        var tab by remember { mutableStateOf(Tab.HOME) }
        var showSettings by remember { mutableStateOf(false) }
        var showPresets by remember { mutableStateOf(false) }

        when {
            showSettings -> {
                BackHandler { showSettings = false }
                SettingsScreen(vm = vm, onBack = { showSettings = false })
            }

            showPresets -> {
                BackHandler { showPresets = false }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = { Text("Каталог пресетов") },
                            navigationIcon = {
                                IconButton(onClick = { showPresets = false }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        PresetsScreen(vm, onApplied = { showPresets = false })
                    }
                }
            }

            else -> {
                BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        CenterAlignedTopAppBar(
                            title = { Text(if (tab == Tab.HOME) "SoundLab" else tab.title) },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            actions = {
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(Icons.Default.Settings, contentDescription = "Настройки")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            Tab.entries.forEach { t ->
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t },
                                    icon = { Text(t.emoji, fontSize = 18.sp) },
                                    label = { Text(t.title, fontSize = 11.sp, maxLines = 1) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        when (tab) {
                            Tab.HOME -> HomeScreen(
                                vm,
                                onOpenTab = { tab = it },
                                onOpenSettings = { showSettings = true },
                                onOpenPresets = { showPresets = true }
                            )
                            Tab.EQ -> SystemEqScreen(vm, onOpenPresets = { showPresets = true })
                            Tab.DEVICES -> DevicesScreen(vm)
                        }
                    }
                }
            }
        }
    }
}
