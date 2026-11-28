// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.features.tiles

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.features.soundscapes.SoundscapesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// ─── FLIP TO DND TILE ────────────────────────────────────────────────────────
class FlipDndTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override fun onStartListening() { qsTile?.refresh() }
    override fun onClick() {
        scope.launch {
            val current = AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first()
            val next = !current
            AppPreferences.set(AppPreferences.FLIP_DND_ENABLED, next)
            qsTile?.apply {
                state = if (next) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = "Flip to DND"
                updateTile()
            }
        }
    }
    private fun Tile.refresh() {
        scope.launch {
            val on = AppPreferences.get(AppPreferences.FLIP_DND_ENABLED, false).first()
            label = "Flip to DND"
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// ─── VOLUME BOOST TILE ───────────────────────────────────────────────────────
class VolumeBoostTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override fun onStartListening() { qsTile?.refresh() }
    override fun onClick() {
        scope.launch {
            val current = AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED, false).first()
            val next = !current
            AppPreferences.set(AppPreferences.VOLUME_BOOST_ENABLED, next)
            qsTile?.apply {
                state = if (next) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = "Volume Boost"
                updateTile()
            }
        }
    }
    private fun Tile.refresh() {
        scope.launch {
            val on = AppPreferences.get(AppPreferences.VOLUME_BOOST_ENABLED, false).first()
            label = "Volume Boost"
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// ─── FOCUS SOUNDSCAPES TILE ──────────────────────────────────────────────────
class SoundscapesTileService : TileService() {
    override fun onStartListening() { qsTile?.refresh() }
    override fun onClick() {
        if (SoundscapesManager.isPlaying.value) {
            SoundscapesManager.stop()
        } else {
            SoundscapesManager.start(SoundscapesManager.currentMode.value)
        }
        qsTile?.refresh()
    }
    private fun Tile.refresh() {
        val active = SoundscapesManager.isPlaying.value
        label = if (active) SoundscapesManager.currentMode.value.label else "Soundscapes"
        state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        updateTile()
    }
}
