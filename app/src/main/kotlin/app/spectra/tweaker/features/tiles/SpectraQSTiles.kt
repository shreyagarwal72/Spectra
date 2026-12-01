// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.tiles

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.privatedns.PrivateDnsHelper
import app.spectra.tweaker.features.privatedns.PrivateDnsMode
import app.spectra.tweaker.features.soundscapes.SoundscapesManager
import app.spectra.tweaker.features.universalpip.PipHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// FLIP TO DND TILE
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

// VOLUME BOOST TILE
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

// FOCUS SOUNDSCAPES TILE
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

// SHAKE FOR TORCH TILE
class ShakeTorchTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override fun onStartListening() { qsTile?.refresh() }
    override fun onClick() {
        scope.launch {
            val current = AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first()
            val next = !current
            AppPreferences.set(AppPreferences.SHAKE_TORCH_ENABLED, next)
            qsTile?.apply {
                state = if (next) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = "Shake Torch"
                updateTile()
            }
        }
    }
    private fun Tile.refresh() {
        scope.launch {
            val on = AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).first()
            label = "Shake Torch"
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// TWIST FOR CAMERA TILE
class TwistCameraTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override fun onStartListening() { qsTile?.refresh() }
    override fun onClick() {
        scope.launch {
            val current = AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED, false).first()
            val next = !current
            AppPreferences.set(AppPreferences.TWIST_CAMERA_ENABLED, next)
            qsTile?.apply {
                state = if (next) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = "Twist Camera"
                updateTile()
            }
        }
    }
    private fun Tile.refresh() {
        scope.launch {
            val on = AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED, false).first()
            label = "Twist Camera"
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// UNIVERSAL PIP TILE (SHIZUKU)
class UniversalPipTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onStartListening() {
        scope.launch {
            val active = ShizukuManager.isReady() && PipHelper.isPipActive()
            qsTile?.apply {
                label = "Universal PiP"
                state = if (!ShizukuManager.isReady()) Tile.STATE_UNAVAILABLE
                else if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }
    override fun onClick() {
        if (!ShizukuManager.isReady()) return
        scope.launch {
            PipHelper.toggleOrShowControls(applicationContext)
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// MONO AUDIO TILE (SHIZUKU)
class MonoAudioTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onStartListening() {
        scope.launch {
            val on = android.provider.Settings.System.getInt(contentResolver, "master_mono", 0) == 1
            qsTile?.apply {
                label = "Mono Audio"
                state = if (!ShizukuManager.isReady()) Tile.STATE_UNAVAILABLE
                else if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }
    override fun onClick() {
        if (!ShizukuManager.isReady()) return
        scope.launch {
            val next = if (android.provider.Settings.System.getInt(contentResolver, "master_mono", 0) == 1) 0 else 1
            ShizukuProcessHelper.runCommand("settings put system master_mono $next")
            qsTile?.apply {
                label = "Mono Audio"
                state = if (next == 1) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// SHOW TAPS TILE (SHIZUKU)
class ShowTapsTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onStartListening() {
        scope.launch {
            val on = android.provider.Settings.System.getInt(contentResolver, "show_touches", 0) == 1
            qsTile?.apply {
                label = "Show Taps"
                state = if (!ShizukuManager.isReady()) Tile.STATE_UNAVAILABLE
                else if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }
    override fun onClick() {
        if (!ShizukuManager.isReady()) return
        scope.launch {
            val next = if (android.provider.Settings.System.getInt(contentResolver, "show_touches", 0) == 1) 0 else 1
            ShizukuProcessHelper.runCommand("settings put system show_touches $next")
            qsTile?.apply {
                label = "Show Taps"
                state = if (next == 1) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// CLEAN CACHES TILE (SHIZUKU)
class CleanCacheTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onStartListening() {
        qsTile?.apply {
            label = "Clean Caches"
            state = if (ShizukuManager.isReady()) Tile.STATE_INACTIVE else Tile.STATE_UNAVAILABLE
            updateTile()
        }
    }
    override fun onClick() {
        if (!ShizukuManager.isReady()) return
        scope.launch {
            val ok = ShizukuProcessHelper.runCommand("pm trim-caches 999G")
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                Toast.makeText(
                    applicationContext,
                    if (ok) "App caches trimmed" else "Cache trim failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    override fun onDestroy() { scope.cancel() }
}


// PRIVATE DNS TILE (ADNS)
class PrivateDnsTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onStartListening() {
        val stateObj = PrivateDnsHelper.readState(applicationContext)
        qsTile?.apply {
            label = if (stateObj.mode == PrivateDnsMode.HOSTNAME) stateObj.hostname.ifBlank { "Private DNS" } else "Private DNS"
            state = if (stateObj.mode == PrivateDnsMode.HOSTNAME) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }
    override fun onClick() {
        scope.launch {
            val cur = PrivateDnsHelper.readState(applicationContext)
            if (cur.mode == PrivateDnsMode.HOSTNAME) {
                PrivateDnsHelper.applyMode(applicationContext, PrivateDnsMode.AUTOMATIC)
            } else {
                val target = cur.hostname.ifBlank {
                    AppPreferences.get(AppPreferences.PRIVATE_DNS_HOSTNAME, "dns.adguard-dns.com").first()
                }
                PrivateDnsHelper.applyHostname(applicationContext, target)
            }
            val next = PrivateDnsHelper.readState(applicationContext)
            qsTile?.apply {
                label = if (next.mode == PrivateDnsMode.HOSTNAME) next.hostname.ifBlank { "Private DNS" } else "Private DNS"
                state = if (next.mode == PrivateDnsMode.HOSTNAME) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }
    override fun onDestroy() { scope.cancel() }
}

// GPU RENDERER TILE (SHIZUKU) — one-tap Vulkan <-> OpenGL toggle, verified by read-back
class RendererTileService : TileService() {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onStartListening() {
        scope.launch {
            val ready = ShizukuManager.isReady()
            val active = if (ready) app.spectra.tweaker.features.renderer.RendererHelper.readSnapshot().active else null
            render(ready, active, busy = false)
        }
    }

    override fun onClick() {
        if (!ShizukuManager.isReady()) return
        scope.launch {
            val helper = app.spectra.tweaker.features.renderer.RendererHelper
            val current = helper.readSnapshot().active
            val target = if (current == app.spectra.tweaker.features.renderer.GpuRenderer.VULKAN)
                app.spectra.tweaker.features.renderer.GpuRenderer.OPENGL
            else app.spectra.tweaker.features.renderer.GpuRenderer.VULKAN
            render(true, current, busy = true)
            val result = helper.apply(target, restartSystemUi = false)
            if (result is app.spectra.tweaker.features.renderer.RendererApplyResult.Success) {
                helper.saveChoice(target)
                render(true, target, busy = false)
            } else {
                render(true, current, busy = false, failed = true)
            }
        }
    }

    private fun render(
        ready: Boolean,
        active: app.spectra.tweaker.features.renderer.GpuRenderer?,
        busy: Boolean,
        failed: Boolean = false,
    ) {
        qsTile?.apply {
            label = "GPU Renderer"
            state = when {
                !ready -> Tile.STATE_UNAVAILABLE
                active == app.spectra.tweaker.features.renderer.GpuRenderer.VULKAN -> Tile.STATE_ACTIVE
                else -> Tile.STATE_INACTIVE
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                subtitle = when {
                    !ready -> "Shizuku not running"
                    busy -> "Switching…"
                    failed -> "Failed – tap to retry"
                    active == app.spectra.tweaker.features.renderer.GpuRenderer.VULKAN -> "Vulkan · tap for OpenGL"
                    active == app.spectra.tweaker.features.renderer.GpuRenderer.OPENGL -> "OpenGL · tap for Vulkan"
                    else -> "System default · tap for Vulkan"
                }
            }
            updateTile()
        }
    }

    override fun onDestroy() { scope.cancel() }
}
