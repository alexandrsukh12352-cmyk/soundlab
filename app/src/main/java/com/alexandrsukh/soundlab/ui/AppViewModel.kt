package com.alexandrsukh.soundlab.ui

import android.app.Application
import android.content.ContentResolver
import android.content.Intent
import android.media.AudioDeviceInfo
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.alexandrsukh.soundlab.EqService
import com.alexandrsukh.soundlab.audio.AppAudioMonitor
import com.alexandrsukh.soundlab.audio.AudioPlayerManager
import com.alexandrsukh.soundlab.audio.DeviceMonitor
import com.alexandrsukh.soundlab.audio.OutputInfo
import com.alexandrsukh.soundlab.audio.SystemEqualizer
import com.alexandrsukh.soundlab.data.BANDS_HZ
import com.alexandrsukh.soundlab.data.DeviceProfile
import com.alexandrsukh.soundlab.data.DeviceProfiles
import com.alexandrsukh.soundlab.data.GAIN_MAX
import com.alexandrsukh.soundlab.data.GAIN_MIN
import com.alexandrsukh.soundlab.data.Preset
import com.alexandrsukh.soundlab.data.Presets
import com.alexandrsukh.soundlab.data.SettingsStore
import com.alexandrsukh.soundlab.data.Track
import com.alexandrsukh.soundlab.ota.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UpdateUiState(
    val checking: Boolean = false,
    val latest: Updater.ReleaseInfo? = null,
    val hasUpdate: Boolean = false,
    val error: String? = null,
    val downloading: Boolean = false,
    val progress: Int = 0,
    val message: String? = null,
    val needPermission: Boolean = false
)

@UnstableApi
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SettingsStore(app)
    private val systemEq = SystemEqualizer(app)
    private val playerManager = AudioPlayerManager(app)
    private val deviceMonitor = DeviceMonitor(app)
    private val appAudio = AppAudioMonitor(app)
    private val player get() = playerManager.player

    var customPresets by mutableStateOf(store.loadCustomPresets())
        private set
    var profiles by mutableStateOf(store.loadProfiles())
        private set

    val allPresets: List<Preset> get() = Presets.builtin + customPresets

    // ---------- системный EQ ----------
    var systemPresetId by mutableStateOf(store.systemPresetId)
        private set
    var systemGains by mutableStateOf<List<Float>>(List(BANDS_HZ.size) { 0f })
        private set
    var systemBass by mutableStateOf(0f)
        private set
    var systemVirt by mutableStateOf(0f)
        private set
    var systemLoud by mutableStateOf(0f)
        private set
    var systemEqEnabled by mutableStateOf(store.systemEqEnabled)
        private set
    var systemModified by mutableStateOf(false)
        private set

    val systemEqAvailable: Boolean get() = systemEq.available
    val systemEqError: String? get() = systemEq.initError
    val systemEqBands: List<Float> get() = systemEq.deviceBandFrequencies()
    val systemEqRange: Pair<Float, Float> get() = systemEq.deviceBandRangeDb()

    // ---------- плеер с DSP ----------
    var playerPresetId by mutableStateOf(store.playerPresetId)
        private set
    var playerGains by mutableStateOf<List<Float>>(List(BANDS_HZ.size) { 0f })
        private set
    var playerDspEnabled by mutableStateOf(store.playerDspEnabled)
        private set
    var playerVirt by mutableStateOf(0f)
        private set
    var playerLoud by mutableStateOf(0f)
        private set
    var tracks by mutableStateOf(store.loadTracks())
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var currentIndex by mutableStateOf(-1)
        private set
    var positionMs by mutableStateOf(0L)
        private set
    var durationMs by mutableStateOf(0L)
        private set
    var playerMessage by mutableStateOf<String?>(null)
        private set

    // ---------- устройство ----------
    var activeDevice by mutableStateOf<OutputInfo?>(null)
        private set
    var activeProfile by mutableStateOf<DeviceProfile?>(null)
        private set
    private var lastDeviceKey: String? = null

    // ---------- обновления ----------
    var updateState by mutableStateOf(UpdateUiState())
        private set

    // ---------- фоновая работа ----------
    var backgroundEnabled by mutableStateOf(store.backgroundEnabled)
        private set

    // ---------- эксперименты: системный лимитер DynamicsProcessing ----------
    var dpLimiter by mutableStateOf(store.dpLimiter)
        private set
    var dpCompressor by mutableStateOf(store.dpCompressor)
        private set

    // ---------- пресеты по приложениям ----------
    var appPresets by mutableStateOf(store.loadAppPresets())
        private set
    var playingPackage by mutableStateOf<String?>(null)
        private set
    private var lastAppliedApp: String? = null

    init {
        val sp = allPresets.firstOrNull { it.id == systemPresetId }
        if (sp != null) {
            systemGains = sp.gains
            systemBass = sp.bassBoost
            systemVirt = sp.virtualizer
            systemLoud = sp.loudness
        }
        val pp = allPresets.firstOrNull { it.id == playerPresetId }
        if (pp != null) {
            playerGains = pp.gains
            playerVirt = pp.virtualizer
            playerLoud = pp.loudness
        }

        applySystemToEngine()
        if (dpLimiter) systemEq.setDynamicLimiter(true)
        if (dpCompressor) systemEq.setDynamicCompressor(true)
        applyPlayerToEngine()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                durationMs = player.duration.coerceAtLeast(0L)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = player.currentMediaItemIndex
                durationMs = player.duration.coerceAtLeast(0L)
                playerMessage = null
            }

            override fun onPlayerError(error: PlaybackException) {
                playerMessage = "Ошибка плеера: ${error.errorCodeName}"
            }
        })

        viewModelScope.launch {
            while (true) {
                delay(500)
                if (isPlaying) {
                    positionMs = player.currentPosition.coerceAtLeast(0L)
                    durationMs = player.duration.coerceAtLeast(0L)
                }
            }
        }

        deviceMonitor.start { refreshDevice() }
        refreshDevice()

        appAudio.start { onAudioPlaybackChanged() }
        onAudioPlaybackChanged()

        if (backgroundEnabled) EqService.start(app)

        checkForUpdates(silent = true)
    }

    override fun onCleared() {
        deviceMonitor.stop()
        appAudio.stop()
        playerManager.release()
        // Системный EQ намеренно НЕ освобождаем: эффект должен жить в процессе,
        // пока его держит foreground-сервис EqService (работа в фоне после закрытия UI).
        super.onCleared()
    }

    // ==================== системный EQ ====================

    private fun applySystemToEngine() {
        systemEq.apply(systemGains, systemBass, systemVirt, systemLoud, systemEqEnabled)
    }

    fun selectSystemPreset(id: String) {
        val p = allPresets.firstOrNull { it.id == id } ?: return
        systemModified = false
        systemPresetId = p.id
        systemGains = p.gains
        systemBass = p.bassBoost
        systemVirt = p.virtualizer
        systemLoud = p.loudness
        store.systemPresetId = p.id
        applySystemToEngine()
    }

    fun setSystemBand(index: Int, value: Float) {
        if (index !in 0 until BANDS_HZ.size) return
        systemGains = systemGains.toMutableList().also { it[index] = value.coerceIn(GAIN_MIN, GAIN_MAX) }
        systemModified = true
        applySystemToEngine()
    }

    fun resetSystemBands() {
        systemGains = List(BANDS_HZ.size) { 0f }
        systemBass = 0f
        systemVirt = 0f
        systemLoud = 0f
        systemModified = false
        applySystemToEngine()
    }

    fun updateSystemBass(v: Float) {
        systemBass = v.coerceIn(0f, 1f)
        systemModified = true
        applySystemToEngine()
    }

    fun updateSystemVirt(v: Float) {
        systemVirt = v.coerceIn(0f, 1f)
        systemModified = true
        applySystemToEngine()
    }

    fun updateSystemLoud(v: Float) {
        systemLoud = v.coerceIn(0f, 1f)
        systemModified = true
        applySystemToEngine()
    }

    fun updateSystemEqEnabled(on: Boolean) {
        systemEqEnabled = on
        store.systemEqEnabled = on
        applySystemToEngine()
        EqService.update(getApplication(), on)
    }

    fun updateBackgroundEnabled(on: Boolean) {
        backgroundEnabled = on
        store.backgroundEnabled = on
        val app = getApplication<Application>()
        if (on) {
            EqService.start(app)
            EqService.update(app, systemEqEnabled)
        } else {
            EqService.stop(app)
        }
    }

    fun updateDpLimiter(on: Boolean) {
        dpLimiter = on
        store.dpLimiter = on
        systemEq.setDynamicLimiter(on)
    }

    fun updateDpCompressor(on: Boolean) {
        dpCompressor = on
        store.dpCompressor = on
        systemEq.setDynamicCompressor(on)
    }

    // ==================== пресеты по приложениям ====================

    private fun onAudioPlaybackChanged() {
        val pkg = appAudio.currentPlayingPackage()
        playingPackage = pkg
        if (pkg == null) {
            lastAppliedApp = null
            return
        }
        if (pkg == lastAppliedApp) return
        lastAppliedApp = pkg
        val presetId = appPresets[pkg] ?: return
        val p = allPresets.firstOrNull { it.id == presetId } ?: return
        systemModified = false
        systemPresetId = p.id
        systemGains = p.gains
        systemBass = p.bassBoost
        systemVirt = p.virtualizer
        systemLoud = p.loudness
        store.systemPresetId = p.id
        applySystemToEngine()
    }

    fun setAppPreset(pkg: String, presetId: String) {
        appPresets = appPresets + (pkg to presetId)
        store.saveAppPresets(appPresets)
        lastAppliedApp = null
        onAudioPlaybackChanged()
    }

    fun clearAppPreset(pkg: String) {
        appPresets = appPresets - pkg
        store.saveAppPresets(appPresets)
    }

    /** Пресеты, релевантные текущему устройству: скрываем AutoEq/спец-пресеты других устройств. */
    val devicePresets: List<Preset>
        get() {
            val pid = activeProfile?.id ?: ""
            val devName = (activeDevice?.name ?: "").lowercase()
            return allPresets.filter { p ->
                when {
                    p.id.startsWith("nothing_") -> pid == DeviceProfiles.NOTHING_EAR || devName.contains("nothing")
                    p.id.startsWith("jbl_") -> pid == DeviceProfiles.JBL_TUNE || devName.contains("jbl")
                    p.id == "loudspeaker" -> pid == DeviceProfiles.PHONE_SPEAKER
                    p.id == "speaker_boost" || p.id == "speaker_maxbass" ->
                        pid == DeviceProfiles.XIAOMI_SPEAKER || pid == DeviceProfiles.MI_PORTABLE ||
                            pid == DeviceProfiles.GENERIC_BT || pid == DeviceProfiles.PROJECTOR
                    else -> true
                }
            }
        }

    /** Синхронизация состояния свитча EQ с настройками (например, после плитки в шторке). */
    fun refreshSystemEqEnabledFromStore() {
        val v = store.systemEqEnabled
        if (v != systemEqEnabled) {
            systemEqEnabled = v
            applySystemToEngine()
        }
    }

    // ==================== плеер с DSP ====================

    private fun applyPlayerToEngine() {
        playerManager.setDspEnabled(playerDspEnabled)
        playerManager.setGains(playerGains.toFloatArray())
        playerManager.setEffects(playerVirt, playerLoud)
    }

    fun selectPlayerPreset(id: String) {
        val p = allPresets.firstOrNull { it.id == id } ?: return
        playerPresetId = p.id
        playerGains = p.gains
        playerVirt = p.virtualizer
        playerLoud = p.loudness
        store.playerPresetId = p.id
        applyPlayerToEngine()
    }

    fun setPlayerBand(index: Int, value: Float) {
        if (index !in 0 until BANDS_HZ.size) return
        playerGains = playerGains.toMutableList().also { it[index] = value.coerceIn(GAIN_MIN, GAIN_MAX) }
        applyPlayerToEngine()
    }

    fun resetPlayerBands() {
        playerGains = List(BANDS_HZ.size) { 0f }
        applyPlayerToEngine()
    }

    fun updatePlayerDspEnabled(on: Boolean) {
        playerDspEnabled = on
        store.playerDspEnabled = on
        applyPlayerToEngine()
    }

    fun addTracks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        val added = uris.mapNotNull { uri ->
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Throwable) {
            }
            Track(uri.toString(), queryDisplayName(resolver, uri))
        }
        if (added.isEmpty()) return
        tracks = (tracks + added).distinctBy { it.uri }
        store.saveTracks(tracks)
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String {
        var name: String? = null
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx)
                }
            }
        } catch (_: Throwable) {
        }
        return name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Аудио"
    }

    fun removeTrack(index: Int) {
        if (index !in tracks.indices) return
        if (index == currentIndex) {
            try { player.stop() } catch (_: Throwable) {}
            currentIndex = -1
            positionMs = 0L
            durationMs = 0L
        } else if (index < currentIndex) {
            currentIndex -= 1
        }
        tracks = tracks.toMutableList().also { it.removeAt(index) }
        store.saveTracks(tracks)
    }

    fun playTrack(index: Int) {
        val list = tracks
        if (index !in list.indices) return
        currentIndex = index
        playerMessage = null
        val items = list.map { MediaItem.fromUri(Uri.parse(it.uri)) }
        player.setMediaItems(items, index, 0L)
        player.prepare()
        player.play()
    }

    fun togglePlay() {
        try {
            if (player.isPlaying) {
                player.pause()
            } else if (player.mediaItemCount == 0) {
                if (tracks.isNotEmpty()) playTrack(0)
            } else {
                player.play()
            }
        } catch (t: Throwable) {
            playerMessage = t.message ?: "Ошибка плеера"
        }
    }

    fun nextTrack() {
        if (tracks.isEmpty()) return
        if (currentIndex < 0) {
            playTrack(0)
            return
        }
        if (player.hasNextMediaItem()) player.seekToNextMediaItem() else {
            player.seekTo(0, 0L)
            player.play()
        }
    }

    fun prevTrack() {
        if (tracks.isEmpty()) return
        if (currentIndex < 0) {
            playTrack(0)
            return
        }
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else {
            player.seekTo(tracks.size - 1, 0L)
            player.play()
        }
    }

    fun seekTo(ms: Long) {
        try {
            player.seekTo(ms.coerceAtLeast(0L))
            positionMs = ms.coerceAtLeast(0L)
        } catch (_: Throwable) {
        }
    }

    // ==================== пресеты ====================

    fun saveCustomPreset(
        name: String,
        gains: List<Float>,
        bass: Float,
        virt: Float,
        loud: Float,
        applyToSystem: Boolean,
        applyToPlayer: Boolean
    ) {
        val id = "custom_" + System.currentTimeMillis()
        val preset = Preset(
            id = id,
            name = name.trim().ifBlank { "Мой пресет" },
            category = "Мои",
            gains = gains.toList(),
            bassBoost = bass.coerceIn(0f, 1f),
            virtualizer = virt.coerceIn(0f, 1f),
            loudness = loud.coerceIn(0f, 1f),
            description = "Пользовательский пресет",
            builtin = false
        )
        customPresets = customPresets + preset
        store.saveCustomPresets(customPresets)
        if (applyToSystem) {
            systemPresetId = id
            systemGains = preset.gains
            systemBass = preset.bassBoost
            systemVirt = preset.virtualizer
            systemLoud = preset.loudness
            store.systemPresetId = id
            applySystemToEngine()
        }
        if (applyToPlayer) {
            playerPresetId = id
            playerGains = preset.gains
            playerVirt = preset.virtualizer
            playerLoud = preset.loudness
            store.playerPresetId = id
            applyPlayerToEngine()
        }
    }

    fun deleteCustomPreset(id: String) {
        val p = customPresets.firstOrNull { it.id == id } ?: return
        if (p.builtin) return
        customPresets = customPresets.filterNot { it.id == id }
        store.saveCustomPresets(customPresets)
        if (systemPresetId == id) {
            systemPresetId = "flat"
            systemGains = List(BANDS_HZ.size) { 0f }
            systemBass = 0f
            systemVirt = 0f
            systemLoud = 0f
            store.systemPresetId = "flat"
            applySystemToEngine()
        }
        if (playerPresetId == id) {
            playerPresetId = "flat"
            playerGains = List(BANDS_HZ.size) { 0f }
            playerVirt = 0f
            playerLoud = 0f
            store.playerPresetId = "flat"
            applyPlayerToEngine()
        }
        if (profiles.any { it.presetId == id }) {
            profiles = profiles.map { if (it.presetId == id) it.copy(presetId = "flat") else it }
            store.saveProfiles(profiles)
        }
    }

    // ==================== устройства и профили ====================

    private fun refreshDevice() {
        val dev = deviceMonitor.currentOutput()
        val key = "${dev.type}|${dev.name}"
        val profile = resolveProfile(dev)
        activeDevice = dev
        activeProfile = profile
        if (lastDeviceKey != null && lastDeviceKey != key) {
            if (profile.autoApply) {
                val preset = allPresets.firstOrNull { it.id == profile.presetId }
                if (preset != null) {
                    systemPresetId = preset.id
                    systemGains = preset.gains
                    systemBass = preset.bassBoost
                    systemVirt = preset.virtualizer
                    systemLoud = preset.loudness
                    store.systemPresetId = preset.id
                    applySystemToEngine()

                    playerPresetId = preset.id
                    playerGains = preset.gains
                    playerVirt = preset.virtualizer
                    playerLoud = preset.loudness
                    store.playerPresetId = preset.id
                    applyPlayerToEngine()
                }
            }
        }
        lastDeviceKey = key
    }

    private fun resolveProfile(dev: OutputInfo): DeviceProfile {
        val id = when {
            dev.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> DeviceProfiles.PHONE_SPEAKER
            dev.isWired -> DeviceProfiles.WIRED
            dev.isBluetooth -> {
                val lower = dev.name.lowercase()
                profiles.firstOrNull { p ->
                    p.id != DeviceProfiles.GENERIC_BT &&
                        p.keywords.any { it.isNotBlank() && lower.contains(it.lowercase()) }
                }?.id ?: DeviceProfiles.GENERIC_BT
            }
            else -> DeviceProfiles.GENERIC_BT
        }
        return profiles.firstOrNull { it.id == id } ?: profiles.firstOrNull() ?: DeviceProfiles.builtin.first()
    }

    fun updateProfilePreset(profileId: String, presetId: String) {
        profiles = profiles.map { if (it.id == profileId) it.copy(presetId = presetId) else it }
        store.saveProfiles(profiles)
        if (activeProfile?.id == profileId) {
            activeProfile = profiles.firstOrNull { it.id == profileId }
        }
    }

    fun updateProfileAutoApply(profileId: String, auto: Boolean) {
        profiles = profiles.map { if (it.id == profileId) it.copy(autoApply = auto) else it }
        store.saveProfiles(profiles)
        if (activeProfile?.id == profileId) {
            activeProfile = profiles.firstOrNull { it.id == profileId }
        }
    }

    fun addCustomProfile(name: String, keywords: List<String>, presetId: String) {
        val p = DeviceProfile(
            id = "custom_" + System.currentTimeMillis(),
            name = name.trim().ifBlank { "Моё устройство" },
            keywords = keywords.map { it.trim() }.filter { it.isNotBlank() },
            presetId = presetId,
            autoApply = true,
            builtin = false,
            description = "Пользовательский профиль"
        )
        profiles = profiles + p
        store.saveProfiles(profiles)
    }

    fun deleteProfile(profileId: String) {
        val p = profiles.firstOrNull { it.id == profileId } ?: return
        if (p.builtin) return
        profiles = profiles.filterNot { it.id == profileId }
        store.saveProfiles(profiles)
    }

    // ==================== OTA-обновления ====================

    private fun currentVersionName(): String = try {
        val ctx = getApplication<Application>()
        @Suppress("DEPRECATION")
        (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0")
    } catch (_: Throwable) {
        "0"
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (updateState.checking) return
        updateState = updateState.copy(
            checking = true,
            error = null,
            message = if (silent) null else "Проверяю обновления…"
        )
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { Updater.fetchLatest() } }
            val info = result.getOrNull()
            val cur = currentVersionName()
            if (info == null) {
                val err = result.exceptionOrNull()?.message ?: "Релизы не найдены"
                updateState = updateState.copy(
                    checking = false,
                    error = if (silent) null else err,
                    message = if (silent) null else "Не удалось проверить: $err"
                )
            } else {
                val newer = Updater.isNewer(info.versionName, cur)
                updateState = updateState.copy(
                    checking = false,
                    latest = info,
                    hasUpdate = newer,
                    message = if (silent) null else if (newer) "Доступно обновление ${info.tag}" else "Установлена последняя версия ($cur)"
                )
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = updateState.latest ?: return
        if (updateState.downloading) return
        val ctx = getApplication<Application>()
        val file = File(ctx.cacheDir, "update.apk")
        updateState = updateState.copy(downloading = true, progress = 0, error = null, message = "Скачиваю обновление…")
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    Updater.download(info.apkUrl, file) { p ->
                        updateState = updateState.copy(progress = p)
                    }
                }
            }
            if (result.isFailure) {
                updateState = updateState.copy(
                    downloading = false,
                    error = result.exceptionOrNull()?.message ?: "Ошибка загрузки",
                    message = "Не удалось скачать обновление"
                )
                return@launch
            }
            updateState = updateState.copy(downloading = false, progress = 100)
            if (!ctx.packageManager.canRequestPackageInstalls()) {
                updateState = updateState.copy(
                    needPermission = true,
                    message = "Разреши установку обновлений для SoundLab"
                )
            } else {
                Updater.installApk(ctx, file) { status ->
                    updateState = updateState.copy(
                        message = when {
                            status == "NO_PERMISSION" -> "Нужно разрешение на установку"
                            status.startsWith("ERROR") -> status
                            else -> "Запускаю установщик…"
                        },
                        needPermission = status == "NO_PERMISSION"
                    )
                }
            }
        }
    }

    fun installDownloadedUpdate() {
        val ctx = getApplication<Application>()
        val file = File(ctx.cacheDir, "update.apk")
        if (!file.exists()) {
            updateState = updateState.copy(message = "Файл обновления не найден — скачай заново", needPermission = false)
            return
        }
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            updateState = updateState.copy(needPermission = true, message = "Разреши установку обновлений для SoundLab")
            return
        }
        updateState = updateState.copy(needPermission = false, message = "Запускаю установщик…")
        Updater.installApk(ctx, file) { status ->
            updateState = updateState.copy(
                message = if (status == "NO_PERMISSION") "Нужно разрешение на установку" else status,
                needPermission = status == "NO_PERMISSION"
            )
        }
    }

    fun clearUpdateMessage() {
        updateState = updateState.copy(message = null, error = null)
    }
}
