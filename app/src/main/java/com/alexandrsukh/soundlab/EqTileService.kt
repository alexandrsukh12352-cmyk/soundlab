package com.alexandrsukh.soundlab

import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.alexandrsukh.soundlab.audio.SystemEqualizer
import com.alexandrsukh.soundlab.data.Presets
import com.alexandrsukh.soundlab.data.SettingsStore

/** Плитка в шторке: вкл/выкл системного EQ + подпись с текущим пресетом. */
class EqTileService : TileService() {

    private var eq: SystemEqualizer? = null

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        try {
            val store = SettingsStore(this)
            store.systemEqEnabled = !store.systemEqEnabled
            applyFromStore(this, store)
            refreshTile()
        } catch (_: Throwable) {
        }
    }

    private fun refreshTile() {
        try {
            val store = SettingsStore(this)
            val tile: Tile = qsTile ?: return
            val enabled = store.systemEqEnabled
            tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = "SoundLab EQ"
            val all = Presets.builtin + store.loadCustomPresets()
            val name = all.firstOrNull { it.id == store.systemPresetId }?.name ?: "—"
            if (Build.VERSION.SDK_INT >= 29) {
                tile.subtitle = name
            }
            tile.updateTile()
        } catch (_: Throwable) {
        }
    }

    private fun applyFromStore(context: Context, store: SettingsStore) {
        try {
            if (eq == null) eq = SystemEqualizer(context)
            val all = Presets.builtin + store.loadCustomPresets()
            val p = all.firstOrNull { it.id == store.systemPresetId } ?: Presets.byId("flat")
            eq?.apply(
                p?.gains ?: List(10) { 0f },
                p?.bassBoost ?: 0f,
                p?.virtualizer ?: 0f,
                p?.loudness ?: 0f,
                store.systemEqEnabled
            )
        } catch (_: Throwable) {
        }
    }
}
