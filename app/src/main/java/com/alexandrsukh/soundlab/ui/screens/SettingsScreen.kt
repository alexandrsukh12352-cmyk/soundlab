package com.alexandrsukh.soundlab.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.alexandrsukh.soundlab.ota.Updater

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onOpenProbe: () -> Unit = {}) {
    val context = LocalContext.current
    val versionName = remember {
        try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (_: Throwable) {
            "?"
        }
    }
    val st = vm.updateState

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Обновления по воздуху (OTA)", style = MaterialTheme.typography.titleMedium)
                    Text("Версия приложения: $versionName", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Приложение проверяет GitHub Releases репозитория ${Updater.OWNER}/${Updater.REPO}, скачивает новый APK и устанавливает его само (нужно разрешение «Установка неизвестных приложений» для SoundLab).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { vm.checkForUpdates() },
                        enabled = !st.checking && !st.downloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (st.checking) "Проверяю…" else "Проверить обновления")
                    }
                    if (st.checking || st.downloading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            progress = { if (st.downloading) st.progress / 100f else 0f }
                        )
                    }
                    val latest = st.latest
                    if (latest != null && st.hasUpdate) {
                        Text(
                            "Доступно: ${latest.tag} (у вас $versionName)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        if (latest.notes.isNotBlank()) {
                            Text(
                                latest.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (st.downloading) {
                            Text("Загрузка: ${st.progress}%", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Button(
                                onClick = { vm.downloadAndInstallUpdate() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Скачать и установить ${latest.tag}")
                            }
                        }
                        if (st.needPermission) {
                            Text(
                                "Нужно разрешить установку обновлений для SoundLab",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                            Uri.parse("package:" + context.packageName)
                                        )
                                        context.startActivity(intent)
                                    } catch (_: Throwable) {
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Разрешить установку")
                            }
                            OutlinedButton(
                                onClick = { vm.installDownloadedUpdate() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Продолжить установку")
                            }
                        }
                    }
                    st.message?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    st.error?.let {
                        Text(
                            "Ошибка: $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Эксперимент: проба колонки", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Попытка достучаться до проприетарного сервиса Xiaomi-колонки (UUID 6d69636f, «mico») напрямую, без Xiaomi Home. Пока только чтение: подключение и лог входящих байтов.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onOpenProbe, modifier = Modifier.fillMaxWidth()) {
                        Text("Открыть пробник")
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("О приложении", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "SoundLab — гибкое управление звуком: системный эквалайзер (динамик/провод), плеер с DSP-эквалайзером (работает и через Bluetooth), профили устройств и пресеты.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Bluetooth: на Redmi Note 13 Pro+ (HyperOS 3) системные эффекты сессии 0 включены в цепочку A2DP-выхода, поэтому системный EQ работает и на Bluetooth. На части других прошивок BT идёт мимо системного EQ — там эквалайзер работает в нашем плеере с DSP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
