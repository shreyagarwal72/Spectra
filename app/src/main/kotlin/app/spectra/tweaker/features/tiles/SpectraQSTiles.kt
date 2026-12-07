// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.tiles

import app.spectra.tweaker.utils.SpectraSounds
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.DrawableRes
import app.spectra.tweaker.R
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.privatedns.PrivateDnsHelper
import app.spectra.tweaker.features.privatedns.PrivateDnsMode
import app.spectra.tweaker.features.privatedns.PrivateDnsPresetStore
import app.spectra.tweaker.features.privatedns.PrivateDnsSwitcher
import app.spectra.tweaker.features.renderer.GpuRenderer
import app.spectra.tweaker.features.renderer.RendererApplyResult
import app.spectra.tweaker.features.renderer.RendererHelper
import app.spectra.tweaker.features.soundscapes.SoundscapesManager
import app.spectra.tweaker.features.universalpip.PipHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a tile should currently show. */
data class TileUi(
    val state: Int,
    val label: String,
    val subtitle: String? = null,
    @DrawableRes val iconRes: Int? = null,
)

/**
 * Shared base for Spectra's quick settings tiles.
 *
 *  - Always sets the tile icon (tintable vector), label, state and subtitle together.
 *  - Reads state off the main thread, applies it on the main thread.
 *  - Shizuku tiles that can't run yet open Spectra instead of doing nothing.
 *  - Any failure inside a toggle is logged and the tile re-syncs to the real state.
 */
abstract class SpectraTileService : TileService() {

    protected val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    @get:DrawableRes
    protected abstract val iconRes: Int
    protected open val requiresShizuku: Boolean = false

    /** Compute the current tile content. Runs on a background thread. */
    protected abstract suspend fun currentUi(): TileUi

    /** Perform the tap action. Runs on a background thread. */
    protected abstract suspend fun onToggle()

    override fun onTileAdded() { refresh() }
    override fun onStartListening() { refresh() }

    override fun onClick() {
        if (requiresShizuku && !ShizukuManager.isReady()) {
            openSpectra()
            return
        }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { onToggle() }
            } catch (t: Throwable) {
                SpectraLog.w(javaClass.simpleName, "Tile action failed", t)
            }
            refresh()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    protected fun refresh() {
        scope.launch {
            val ui = try {
                withContext(Dispatchers.IO) { currentUi() }
            } catch (t: Throwable) {
                SpectraLog.w(javaClass.simpleName, "Tile refresh failed", t)
                return@launch
            }
            show(ui)
        }
    }

    protected suspend fun show(ui: TileUi) = withContext(Dispatchers.Main.immediate) {
        val tile = qsTile ?: return@withContext
        tile.icon = Icon.createWithResource(this@SpectraTileService, ui.iconRes ?: iconRes)
        tile.label = ui.label
        tile.state = ui.state
        tile.subtitle = ui.subtitle
        tile.updateTile()
    }

    protected suspend fun toast(text: String) = withContext(Dispatchers.Main) {
        SpectraSounds.toastText(applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    protected fun toggleState(on: Boolean) = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE

    protected fun shizukuMissingUi(label: String) =
        TileUi(Tile.STATE_INACTIVE, label, "Tap to set up Shizuku")

    protected fun openSpectra() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

/** Tile that mirrors a boolean preference which some manager observes (see Services.kt). */
abstract class PrefToggleTileService : SpectraTileService() {
    protected abstract val tileLabel: String
    protected abstract val prefKey: androidx.datastore.preferences.core.Preferences.Key<Boolean>

    override suspend fun currentUi(): TileUi {
        val on = AppPreferences.get(prefKey, false).first()
        return TileUi(toggleState(on), tileLabel, if (on) "On" else "Off")
    }

    override suspend fun onToggle() {
        val on = AppPreferences.get(prefKey, false).first()
        AppPreferences.set(prefKey, !on)
    }
}

// FLIP TO DND TILE
class FlipDndTileService : PrefToggleTileService() {
    override val iconRes = R.drawable.ic_tile_dnd
    override val tileLabel = "Flip to DND"
    override val prefKey get() = AppPreferences.FLIP_DND_ENABLED
}

// VOLUME BOOST TILE
class VolumeBoostTileService : PrefToggleTileService() {
    override val iconRes = R.drawable.ic_tile_volume
    override val tileLabel = "Volume Boost"
    override val prefKey get() = AppPreferences.VOLUME_BOOST_ENABLED
}

// SHAKE FOR TORCH TILE
class ShakeTorchTileService : PrefToggleTileService() {
    override val iconRes = R.drawable.ic_tile_torch
    override val tileLabel = "Shake Torch"
    override val prefKey get() = AppPreferences.SHAKE_TORCH_ENABLED
}

// TWIST FOR CAMERA TILE
class TwistCameraTileService : PrefToggleTileService() {
    override val iconRes = R.drawable.ic_tile_camera
    override val tileLabel = "Twist Camera"
    override val prefKey get() = AppPreferences.TWIST_CAMERA_ENABLED
}

// FOCUS SOUNDSCAPES TILE
class SoundscapesTileService : SpectraTileService() {
    override val iconRes = R.drawable.ic_tile_soundscapes

    override suspend fun currentUi(): TileUi {
        val playing = SoundscapesManager.isPlaying.value
        val mode = SoundscapesManager.currentMode.value.label
        return TileUi(
            toggleState(playing),
            "Soundscapes",
            if (playing) mode else "Tap to play",
        )
    }

    override suspend fun onToggle() {
        if (SoundscapesManager.isPlaying.value) {
            SoundscapesManager.stop()
        } else {
            SoundscapesManager.start(SoundscapesManager.currentMode.value)
        }
        delay(120) // let the player flip its state before we re-read it
    }
}

/** Tile that flips a Settings.System int through Shizuku and reads the real value back. */
abstract class ShizukuSystemSettingTile : SpectraTileService() {
    override val requiresShizuku = true
    protected abstract val tileLabel: String
    protected abstract val settingKey: String

    private fun read() = Settings.System.getInt(contentResolver, settingKey, 0) == 1

    override suspend fun currentUi(): TileUi {
        if (!ShizukuManager.isReady()) return shizukuMissingUi(tileLabel)
        val on = read()
        return TileUi(toggleState(on), tileLabel, if (on) "On" else "Off")
    }

    override suspend fun onToggle() {
        val next = if (read()) 0 else 1
        val ok = ShizukuProcessHelper.runCommand("settings put system $settingKey $next")
        if (!ok) toast("Couldn't change $tileLabel")
        delay(150) // settings provider needs a moment before the new value is readable
    }
}

// MONO AUDIO TILE (SHIZUKU)
class MonoAudioTileService : ShizukuSystemSettingTile() {
    override val iconRes = R.drawable.ic_tile_mono
    override val tileLabel = "Mono Audio"
    override val settingKey = "master_mono"
}

// SHOW TAPS TILE (SHIZUKU)
class ShowTapsTileService : ShizukuSystemSettingTile() {
    override val iconRes = R.drawable.ic_tile_touch
    override val tileLabel = "Show Taps"
    override val settingKey = "show_touches"
}

// UNIVERSAL PIP TILE (SHIZUKU)
class UniversalPipTileService : SpectraTileService() {
    override val iconRes = R.drawable.ic_tile_pip
    override val requiresShizuku = true

    override suspend fun currentUi(): TileUi {
        if (!ShizukuManager.isReady()) return shizukuMissingUi("Universal PiP")
        val active = PipHelper.isPipActive()
        return TileUi(toggleState(active), "Universal PiP", if (active) "Active" else "Tap to enter PiP")
    }

    override suspend fun onToggle() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            PipHelper.toggleOrShowControls(applicationContext)
        }
    }
}

// CLEAN CACHES TILE (SHIZUKU)
class CleanCacheTileService : SpectraTileService() {
    override val iconRes = R.drawable.ic_tile_clean
    override val requiresShizuku = true

    override suspend fun currentUi(): TileUi =
        if (!ShizukuManager.isReady()) shizukuMissingUi("Clean Caches")
        else TileUi(Tile.STATE_INACTIVE, "Clean Caches", "Tap to trim")

    override suspend fun onToggle() {
        show(TileUi(Tile.STATE_ACTIVE, "Clean Caches", "Trimming…"))
        val ok = ShizukuProcessHelper.runCommand("pm trim-caches 999G")
        toast(if (ok) "App caches trimmed" else "Cache trim failed")
    }
}

// PRIVATE DNS TILE — toggle or cycle through providers (see PrivateDnsSwitcher)
class PrivateDnsTileService : SpectraTileService() {
    override val iconRes = R.drawable.ic_tile_dns

    override suspend fun currentUi(): TileUi {
        val s = PrivateDnsHelper.readState(applicationContext)
        val subtitle = when (s.mode) {
            PrivateDnsMode.OFF -> "Off"
            PrivateDnsMode.AUTOMATIC -> "Automatic"
            PrivateDnsMode.HOSTNAME ->
                PrivateDnsPresetStore.nameFor(PrivateDnsPresetStore.load(), s.hostname)
                    ?: s.hostname.ifBlank { "Custom" }
        }
        return TileUi(
            state = if (s.mode == PrivateDnsMode.OFF) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE,
            label = "Private DNS",
            subtitle = subtitle,
            iconRes = if (s.mode == PrivateDnsMode.OFF) R.drawable.ic_tile_dns_off else R.drawable.ic_tile_dns,
        )
    }

    override suspend fun onToggle() {
        if (!PrivateDnsSwitcher.advance(applicationContext)) {
            toast("Private DNS needs WRITE_SECURE_SETTINGS or Shizuku")
            withContext(Dispatchers.Main) { openSpectra() }
        }
    }
}

// GPU RENDERER TILE (SHIZUKU) — one-tap Vulkan <-> OpenGL toggle, verified by read-back
class RendererTileService : SpectraTileService() {
    override val iconRes = R.drawable.ic_tile_gpu
    override val requiresShizuku = true

    private fun ui(active: GpuRenderer?, busy: Boolean = false, failed: Boolean = false) = TileUi(
        state = if (active == GpuRenderer.VULKAN) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE,
        label = "GPU Renderer",
        subtitle = when {
            busy -> "Switching…"
            failed -> "Failed – tap to retry"
            active == GpuRenderer.VULKAN -> "Vulkan · tap for OpenGL"
            active == GpuRenderer.OPENGL -> "OpenGL · tap for Vulkan"
            else -> "System default · tap for Vulkan"
        },
    )

    override suspend fun currentUi(): TileUi {
        if (!ShizukuManager.isReady()) return shizukuMissingUi("GPU Renderer")
        return ui(RendererHelper.readSnapshot().active)
    }

    override suspend fun onToggle() {
        val current = RendererHelper.readSnapshot().active
        val target = if (current == GpuRenderer.VULKAN) GpuRenderer.OPENGL else GpuRenderer.VULKAN
        show(ui(current, busy = true))
        val result = RendererHelper.apply(target, restartSystemUi = false)
        if (result is RendererApplyResult.Success) {
            RendererHelper.saveChoice(target)
            show(ui(target))
        } else {
            show(ui(current, failed = true))
            delay(2500) // keep the failure visible; refresh() re-syncs afterwards
        }
    }
}

// SPECTRA AI TILE: opens the app with the AI sheet. unlockAndRun, so it never opens over the lock screen.
class AiTileService : SpectraTileService() {
    override val iconRes = R.drawable.ic_tile_ai

    override suspend fun currentUi(): TileUi = TileUi(Tile.STATE_INACTIVE, "Spectra AI", "Ask anything")

    override suspend fun onToggle() = Unit

    override fun onClick() {
        unlockAndRun {
            val intent = Intent(this, app.spectra.tweaker.MainActivity::class.java)
                .putExtra(app.spectra.tweaker.EXTRA_OPEN_AI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }
}
