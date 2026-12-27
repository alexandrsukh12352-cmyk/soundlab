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
    private val player get() = playerManager.player

    var customPresets by mutableStateOf(store.loadCustomPresets())
        private set
    var profiles by mutableStateOf(store.loadProfiles())
        private set

    val allPresets: List<Preset> get() = Presets.builtin + customPresets

    // ---------- СЃРёСЃС‚РµРјРЅС‹Р№ EQ ----------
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

    val systemEqAvailable: Boolean get() = systemEq.available
    val systemEqError: String? get() = systemEq.initError
    val systemEqBands: List<Float> get() = systemEq.deviceBandFrequencies()
    val systemEqRange: Pair<Float, Float> get() = systemEq.deviceBandRangeDb()

    // ---------- РїР»РµРµСЂ СЃ DSP ----------
    var playerPresetId by mutableStateOf(store.playerPresetId)
        private set
    var playerGains by mutableStateOf<List<Float>>(List(BANDS_HZ.size) { 0f })
        private set
    var playerDspEnabled by mutableStateOf(store.playerDspEnabled)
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

    // ---------- СѓСЃС‚СЂРѕР№СЃС‚РІРѕ ----------
    var activeDevice by mutableStateOf<OutputInfo?>(null)
        private set
    var activeProfile by mutableStateOf<DeviceProfile?>(null)
        private set
    private var lastDeviceKey: String? = null

    // ---------- РѕР±РЅРѕРІР»РµРЅРёСЏ ----------
    var updateState by mutableStateOf(UpdateUiState())
        private set

    init {
        val sp = allPresets.firstOrNull { it.id == systemPresetId }
        if (sp != null) {
            systemGains = sp.gains
            systemBass = sp.bassBoost
            systemVirt = sp.virtualizer
            systemLoud = sp.loudness
        }
        val pp = allPresets.firstOrNull { it.id == playerPresetId }
        if (pp != null) playerGains = pp.gains

        applySystemToEngine()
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
                playerMessage = "РћС€РёР±РєР° РїР»РµРµСЂР°: ${error.errorCodeName}"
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

        checkForUpdates(silent = true)
    }

    override fun onCleared() {
        deviceMonitor.stop()
        playerManager.release()
        systemEq.release()
        super.onCleared()
    }

    // ==================== СЃРёСЃС‚РµРјРЅС‹Р№ EQ ====================

    private fun applySystemToEngine() {
        systemEq.apply(systemGains, systemBass, systemVirt, systemLoud, systemEqEnabled)
    }

    fun selectSystemPreset(id: String) {
        val p = allPresets.firstOrNull { it.id == id } ?: return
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
        applySystemToEngine()
    }

    fun resetSystemBands() {
        systemGains = List(BANDS_HZ.size) { 0f }
        systemBass = 0f
        systemVirt = 0f
        systemLoud = 0f
        applySystemToEngine()
    }

    fun updateSystemBass(v: Float) {
        systemBass = v.coerceIn(0f, 1f)
        applySystemToEngine()
    }

    fun updateSystemVirt(v: Float) {
        systemVirt = v.coerceIn(0f, 1f)
        applySystemToEngine()
    }

    fun updateSystemLoud(v: Float) {
        systemLoud = v.coerceIn(0f, 1f)
        applySystemToEngine()
    }

    fun updateSystemEqEnabled(on: Boolean) {
        systemEqEnabled = on
        store.systemEqEnabled = on
        applySystemToEngine()
    }

    // ==================== РїР»РµРµСЂ СЃ DSP ====================

    private fun applyPlayerToEngine() {
        playerManager.setDspEnabled(playerDspEnabled)
        playerManager.setGains(playerGains.toFloatArray())
    }

    fun selectPlayerPreset(id: String) {
        val p = allPresets.firstOrNull { it.id == id } ?: return
        playerPresetId = p.id
        playerGains = p.gains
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
            ?: "РђСѓРґРёРѕ"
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
            playerMessage = t.message ?: "РћС€РёР±РєР° РїР»РµРµСЂР°"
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

    // ==================== РїСЂРµСЃРµС‚С‹ ====================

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
            name = name.trim().ifBlank { "РњРѕР№ РїСЂРµСЃРµС‚" },
            category = "РњРѕРё",
            gains = gains.toList(),
            bassBoost = bass.coerceIn(0f, 1f),
            virtualizer = virt.coerceIn(0f, 1f),
            loudness = loud.coerceIn(0f, 1f),
            description = "РџРѕР»СЊР·РѕРІР°С‚РµР»СЊСЃРєРёР№ РїСЂРµСЃРµС‚",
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
            store.playerPresetId = "flat"
            applyPlayerToEngine()
        }
        if (profiles.any { it.presetId == id }) {
            profiles = profiles.map { if (it.presetId == id) it.copy(presetId = "flat") else it }
            store.saveProfiles(profiles)
        }
    }

    // ==================== СѓСЃС‚СЂРѕР№СЃС‚РІР° Рё РїСЂРѕС„РёР»Рё ====================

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
            name = name.trim().ifBlank { "РњРѕС‘ СѓСЃС‚СЂРѕР№СЃС‚РІРѕ" },
            keywords = keywords.map { it.trim() }.filter { it.isNotBlank() },
            presetId = presetId,
            autoApply = true,
            builtin = false,
            description = "РџРѕР»СЊР·РѕРІР°С‚РµР»СЊСЃРєРёР№ РїСЂРѕС„РёР»СЊ"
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

    // ==================== OTA-РѕР±РЅРѕРІР»РµРЅРёСЏ ====================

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
            message = if (silent) null else "РџСЂРѕРІРµСЂСЏСЋ РѕР±РЅРѕРІР»РµРЅРёСЏвЂ¦"
        )
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { Updater.fetchLatest() } }
            val info = result.getOrNull()
            val cur = currentVersionName()
            if (info == null) {
                val err = result.exceptionOrNull()?.message ?: "Р РµР»РёР·С‹ РЅРµ РЅР°Р№РґРµРЅС‹"
                updateState = updateState.copy(
                    checking = false,
                    error = if (silent) null else err,
                    message = if (silent) null else "РќРµ СѓРґР°Р»РѕСЃСЊ РїСЂРѕРІРµСЂРёС‚СЊ: $err"
                )
            } else {
                val newer = Updater.isNewer(info.versionName, cur)
                updateState = updateState.copy(
                    checking = false,
                    latest = info,
                    hasUpdate = newer,
                    message = if (silent) null else if (newer) "Р”РѕСЃС‚СѓРїРЅРѕ РѕР±РЅРѕРІР»РµРЅРёРµ ${info.tag}" else "РЈСЃС‚Р°РЅРѕРІР»РµРЅР° РїРѕСЃР»РµРґРЅСЏСЏ РІРµСЂСЃРёСЏ ($cur)"
                )
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = updateState.latest ?: return
        if (updateState.downloading) return
        val ctx = getApplication<Application>()
        val file = File(ctx.cacheDir, "update.apk")
        updateState = updateState.copy(downloading = true, progress = 0, error = null, message = "РЎРєР°С‡РёРІР°СЋ РѕР±РЅРѕРІР»РµРЅРёРµвЂ¦")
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
                    error = result.exceptionOrNull()?.message ?: "РћС€РёР±РєР° Р·Р°РіСЂСѓР·РєРё",
                    message = "РќРµ СѓРґР°Р»РѕСЃСЊ СЃРєР°С‡Р°С‚СЊ РѕР±РЅРѕРІР»РµРЅРёРµ"
                )
                return@launch
            }
            updateState = updateState.copy(downloading = false, progress = 100)
            if (!ctx.packageManager.canRequestPackageInstalls()) {
                updateState = updateState.copy(
                    needPermission = true,
                    message = "Р Р°Р·СЂРµС€Рё СѓСЃС‚Р°РЅРѕРІРєСѓ РѕР±РЅРѕРІР»РµРЅРёР№ РґР»СЏ SoundLab"
                )
            } else {
                Updater.installApk(ctx, file) { status ->
                    updateState = updateState.copy(
                        message = when {
                            status == "NO_PERMISSION" -> "РќСѓР¶РЅРѕ СЂР°Р·СЂРµС€РµРЅРёРµ РЅР° СѓСЃС‚Р°РЅРѕРІРєСѓ"
                            status.startsWith("ERROR") -> status
                            else -> "Р—Р°РїСѓСЃРєР°СЋ СѓСЃС‚Р°РЅРѕРІС‰РёРєвЂ¦"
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
            updateState = updateState.copy(message = "Р¤Р°Р№Р» РѕР±РЅРѕРІР»РµРЅРёСЏ РЅРµ РЅР°Р№РґРµРЅ вЂ” СЃРєР°С‡Р°Р№ Р·Р°РЅРѕРІРѕ", needPermission = false)
            return
        }
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            updateState = updateState.copy(needPermission = true, message = "Р Р°Р·СЂРµС€Рё СѓСЃС‚Р°РЅРѕРІРєСѓ РѕР±РЅРѕРІР»РµРЅРёР№ РґР»СЏ SoundLab")
            return
        }
        updateState = updateState.copy(needPermission = false, message = "Р—Р°РїСѓСЃРєР°СЋ СѓСЃС‚Р°РЅРѕРІС‰РёРєвЂ¦")
        Updater.installApk(ctx, file) { status ->
            updateState = updateState.copy(
                message = if (status == "NO_PERMISSION") "РќСѓР¶РЅРѕ СЂР°Р·СЂРµС€РµРЅРёРµ РЅР° СѓСЃС‚Р°РЅРѕРІРєСѓ" else status,
                needPermission = status == "NO_PERMISSION"
            )
        }
    }

    fun clearUpdateMessage() {
        updateState = updateState.copy(message = null, error = null)
    }
}
