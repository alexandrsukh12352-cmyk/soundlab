package com.alexandrsukh.soundlab.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Track(val uri: String, val name: String)

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("soundlab", Context.MODE_PRIVATE)

    // ---------- простые настройки ----------

    var systemPresetId: String
        get() = prefs.getString("system_preset", "loudspeaker") ?: "loudspeaker"
        set(v) = prefs.edit().putString("system_preset", v).apply()

    var playerPresetId: String
        get() = prefs.getString("player_preset", "flat") ?: "flat"
        set(v) = prefs.edit().putString("player_preset", v).apply()

    var systemEqEnabled: Boolean
        get() = prefs.getBoolean("system_eq_enabled", true)
        set(v) = prefs.edit().putBoolean("system_eq_enabled", v).apply()

    var playerDspEnabled: Boolean
        get() = prefs.getBoolean("player_dsp_enabled", true)
        set(v) = prefs.edit().putBoolean("player_dsp_enabled", v).apply()

    var backgroundEnabled: Boolean
        get() = prefs.getBoolean("bg_enabled", false)
        set(v) = prefs.edit().putBoolean("bg_enabled", v).apply()

    var dpLimiter: Boolean
        get() = prefs.getBoolean("dp_limiter", false)
        set(v) = prefs.edit().putBoolean("dp_limiter", v).apply()

    var dpCompressor: Boolean
        get() = prefs.getBoolean("dp_compressor", false)
        set(v) = prefs.edit().putBoolean("dp_compressor", v).apply()

    // ---------- пользовательские пресеты ----------

    fun loadCustomPresets(): List<Preset> {
        val raw = prefs.getString("custom_presets", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { presetFromJson(it) }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveCustomPresets(list: List<Preset>) {
        val arr = JSONArray()
        list.forEach { arr.put(presetToJson(it)) }
        prefs.edit().putString("custom_presets", arr.toString()).apply()
    }

    // ---------- профили устройств ----------

    fun loadProfiles(): List<DeviceProfile> {
        val raw = prefs.getString("profiles", null) ?: return DeviceProfiles.builtin
        return try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { profileFromJson(it) }
            }
            if (list.isEmpty()) DeviceProfiles.builtin else DeviceProfiles.mergeWithBuiltin(list)
        } catch (_: Throwable) {
            DeviceProfiles.builtin
        }
    }

    fun saveProfiles(list: List<DeviceProfile>) {
        val arr = JSONArray()
        list.forEach { arr.put(profileToJson(it)) }
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    // ---------- пресеты по приложениям (package -> presetId) ----------

    fun loadAppPresets(): Map<String, String> {
        val raw = prefs.getString("app_presets", null) ?: return emptyMap()
        return try {
            val o = JSONObject(raw)
            val map = LinkedHashMap<String, String>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) map[k] = v
            }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun saveAppPresets(map: Map<String, String>) {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        prefs.edit().putString("app_presets", o.toString()).apply()
    }

    // ---------- треки плеера ----------

    fun loadTracks(): List<Track> {
        val raw = prefs.getString("tracks", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val uri = o.optString("uri")
                if (uri.isBlank()) null else Track(uri, o.optString("name", "Аудио"))
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveTracks(list: List<Track>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("uri", t.uri)
                put("name", t.name)
            })
        }
        prefs.edit().putString("tracks", arr.toString()).apply()
    }

    // ---------- JSON helpers ----------

    private fun presetToJson(p: Preset): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("category", p.category)
        put("description", p.description)
        put("bassBoost", p.bassBoost.toDouble())
        put("virtualizer", p.virtualizer.toDouble())
        put("loudness", p.loudness.toDouble())
        put("builtin", p.builtin)
        put("gains", JSONArray().apply { p.gains.forEach { put(it.toDouble()) } })
    }

    private fun presetFromJson(o: JSONObject): Preset {
        val gains = ArrayList<Float>()
        val arr = o.optJSONArray("gains")
        if (arr != null) {
            for (i in 0 until arr.length()) gains.add(arr.optDouble(i, 0.0).toFloat())
        }
        while (gains.size < BANDS_HZ.size) gains.add(0f)
        return Preset(
            id = o.optString("id", "custom_" + System.currentTimeMillis()),
            name = o.optString("name", "Мой пресет"),
            category = o.optString("category", "Мои"),
            gains = gains.take(BANDS_HZ.size),
            bassBoost = o.optDouble("bassBoost", 0.0).toFloat(),
            virtualizer = o.optDouble("virtualizer", 0.0).toFloat(),
            loudness = o.optDouble("loudness", 0.0).toFloat(),
            description = o.optString("description", ""),
            builtin = o.optBoolean("builtin", false)
        )
    }

    private fun profileToJson(p: DeviceProfile): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("presetId", p.presetId)
        put("autoApply", p.autoApply)
        put("builtin", p.builtin)
        put("description", p.description)
        put("keywords", JSONArray().apply { p.keywords.forEach { put(it) } })
    }

    private fun profileFromJson(o: JSONObject): DeviceProfile {
        val keywords = ArrayList<String>()
        val arr = o.optJSONArray("keywords")
        if (arr != null) {
            for (i in 0 until arr.length()) keywords.add(arr.optString(i, ""))
        }
        return DeviceProfile(
            id = o.optString("id", "custom_" + System.currentTimeMillis()),
            name = o.optString("name", "Устройство"),
            keywords = keywords.filter { it.isNotBlank() },
            presetId = o.optString("presetId", "flat"),
            autoApply = o.optBoolean("autoApply", true),
            builtin = o.optBoolean("builtin", false),
            description = o.optString("description", "")
        )
    }
}
