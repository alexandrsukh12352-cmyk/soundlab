package com.alexandrsukh.soundlab.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.alexandrsukh.soundlab.audio.SpeakerProbe
import com.alexandrsukh.soundlab.ota.GitHubLogSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakerProbeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var devices by remember { mutableStateOf<List<SpeakerProbe.BondedDevice>>(emptyList()) }
    var log by remember {
        mutableStateOf("Выбери устройство и нажми «Проба». Это эксперимент: колонка может не ответить на незнакомое подключение.")
    }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences("soundlab", Context.MODE_PRIVATE) }
    var token by remember { mutableStateOf(prefs.getString("gh_token", "") ?: "") }
    var sendState by remember { mutableStateOf("") }

    fun loadDevices() {
        devices = SpeakerProbe.bondedDevices()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadDevices() else log = "Нет разрешения BLUETOOTH_CONNECT — устройства не видны."
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 31) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) loadDevices() else permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            loadDevices()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Проба колонки") },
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Эксперимент: подключаемся к проприетарному сервису колонки mico (UUID 6d69636f) по RFCOMM и слушаем, что она присылает. Только чтение, ничего не отправляем.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (devices.isEmpty()) {
                Text("Спаренных Bluetooth-устройств нет (или нет разрешения).", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { loadDevices() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Обновить список")
                }
            }
            devices.forEach { d ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name)
                            Text(
                                d.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                log = "Проба ${d.name} (${d.address})…"
                                scope.launch {
                                    log = SpeakerProbe.probe(context, d.address)
                                    busy = false
                                }
                            }
                        ) { Text("Проба") }
                    }
                }
            }
            if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text("Лог:", style = MaterialTheme.typography.titleSmall)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        log,
                        modifier = Modifier
                            .padding(10.dp)
                            .horizontalScroll(rememberScrollState()),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(log))
                    Toast.makeText(context, "Лог скопирован", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Копировать лог")
            }
            OutlinedTextField(
                value = token,
                onValueChange = {
                    token = it
                    prefs.edit().putString("gh_token", it).apply()
                },
                label = { Text("GitHub token (fine-grained, Issues: Read and write)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = !busy && log.isNotBlank(),
                onClick = {
                    if (token.isBlank()) {
                        sendState = "Сначала вставь токен (fine-grained, только soundlab, Issues: RW)"
                    } else {
                        busy = true
                        sendState = "Отправляю в GitHub…"
                        scope.launch {
                            try {
                                val stamp = SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date())
                                val url = withContext(Dispatchers.IO) {
                                    GitHubLogSender.sendIssue(
                                        token,
                                        "Phone log: $stamp",
                                        "```\n$log\n```"
                                    )
                                }
                                sendState = "Отправлено: $url"
                            } catch (t: Throwable) {
                                sendState = "Ошибка: ${t.message ?: t.javaClass.simpleName}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Отправить лог в GitHub")
            }
            if (sendState.isNotBlank()) {
                Text(
                    sendState,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
