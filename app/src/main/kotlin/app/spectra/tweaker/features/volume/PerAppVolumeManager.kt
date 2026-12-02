// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import rikka.shizuku.Shizuku
import java.util.concurrent.ConcurrentHashMap

data class ActiveAudioApp(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val volume: Float,
)

object PerAppVolumeManager {

    private val appVolumes = ConcurrentHashMap<String, Float>()

    fun isShizukuReady(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun getActiveAudioApps(context: Context): List<ActiveAudioApp> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val pm = context.packageManager

        val configs = runCatching { audioManager.activePlaybackConfigurations }.getOrElse { return emptyList() }
        val pidToPkg = activityManager?.runningAppProcesses
            ?.associate { it.pid to (it.pkgList?.firstOrNull() ?: it.processName) }
            .orEmpty()

        val seen = LinkedHashMap<String, ActiveAudioApp>()
        for (config in configs) {
            val pid = runCatching {
                AudioPlaybackConfiguration::class.java.getMethod("getClientPid").invoke(config) as? Int
            }.getOrNull() ?: continue
            val pkg = pidToPkg[pid] ?: continue
            if (seen.containsKey(pkg)) continue

            val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
            val label = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: pkg
            val icon = appInfo?.let { runCatching { pm.getApplicationIcon(it) }.getOrNull() }
            val vol = appVolumes[pkg] ?: 1.0f

            seen[pkg] = ActiveAudioApp(
                packageName = pkg,
                appName = label,
                icon = icon,
                volume = vol,
            )
        }
        return seen.values.toList()
    }

    fun setAppVolume(context: Context, packageName: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        appVolumes[packageName] = clamped
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !isShizukuReady()) return

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val pidToPkg = activityManager?.runningAppProcesses
            ?.associate { it.pid to (it.pkgList?.firstOrNull() ?: it.processName) }
            .orEmpty()

        val configs = runCatching { audioManager.activePlaybackConfigurations }.getOrElse { return }
        for (config in configs) {
            val pid = runCatching {
                AudioPlaybackConfiguration::class.java.getMethod("getClientPid").invoke(config) as? Int
            }.getOrNull() ?: continue
            if (pidToPkg[pid] != packageName) continue

            runCatching {
                val proxy = AudioPlaybackConfiguration::class.java.getMethod("getPlayerProxy").invoke(config)
                proxy?.javaClass?.getMethod("setVolume", Float::class.javaPrimitiveType)?.invoke(proxy, clamped)
            }
        }
    }
}
