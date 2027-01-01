// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.themepatcher

import app.spectra.tweaker.i18n.trText
import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.spectra.tweaker.R
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ThemePatcherService : Service() {

    private val zeroByDefault = listOf(
        "persist.sys.trial.theme",
        "persist.sys.trial_theme",
        "persist.sys.trial.font",
        "persist.sys.trial.live_wp",
    )
    private val negativeOneByDefault = listOf(
        "persist.sys.oplus.theme_uuid",
        "persist.sys.oppo.theme.uuid",
        "persist.sys.oppo.theme_uuid",
    )
    private val otherDefaults = mapOf(
        "persist.sys.oplus.live_wp_uuid" to "default_live_wp_package_name",
        "persist.sys.oppo.live_wp_uuid" to "default_live_wp_package_name",
    )

    @Volatile
    private var running = true
    private var workerThread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        _isRunningFlow.value = true

        val builder = NotificationCompat.Builder(this, SpectraApp.CHANNEL_FOREGROUND)
            .setContentTitle(trText("Theme Patcher"))
            .setContentText(trText("Waiting for trial theme/font/wallpaper..."))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            // shortService FGS is stopped by the system after about 3 minutes (see onTimeout)
            .setTimeoutAfter(3 * 60 * 1000L)
            .setWhen(System.currentTimeMillis() + 3 * 60 * 1000L)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTI_ID, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            startForeground(NOTI_ID, builder.build())
        }

        val stores = findThemeStores(this)
        workerThread = Thread {
            runPatchLoop(stores)
        }.apply { start() }
    }

    override fun onDestroy() {
        running = false
        isRunning = false
        _isRunningFlow.value = false
        workerThread?.interrupt()
        workerThread = null
        super.onDestroy()
    }

    override fun onTimeout(startId: Int) {
        stopSelf()
        super.onTimeout(startId)
    }

    private fun runPatchLoop(stores: List<ApplicationInfo>) {
        if (trialItems()[3].isNotEmpty()) {
            patchAll()
        }
        var trialStates = trialItems()
        while (running && trialStates[3].isEmpty()) {
            try {
                Thread.sleep(3500)
            } catch (_: InterruptedException) {
                return
            }
            if (!running) return
            trialStates = trialItems()
        }
        if (!running) return

        val summary = trialStates.take(3).filter { it.isNotEmpty() }.joinToString(", ")
        postAlert("Theme Patcher", "Applying on $summary")

        try {
            Thread.sleep(12_000)
            if (!running) return
            killStores(stores)
            Thread.sleep(3_000)
            if (!running) return
            killStores(stores)
            val allOk = patchAll()
            postAlert(
                "Theme Patcher",
                if (allOk) "Patched $summary" else "Patch failed — check Shizuku permission",
            )
            Thread.sleep(5_000)
        } catch (_: InterruptedException) {
            return
        }
        stopSelf()
    }

    private fun killStores(stores: List<ApplicationInfo>) {
        stores.forEach { store ->
            ShizukuProcessHelper.runCommand("am force-stop ${store.packageName}")
        }
    }

    private fun patchAll(): Boolean {
        var anyOk = false
        val tables = listOf("system", "secure")
        tables.forEach { table ->
            zeroByDefault.forEach { key ->
                if (ShizukuProcessHelper.runCommand("settings put $table $key 0")) anyOk = true
            }
            negativeOneByDefault.forEach { key ->
                if (ShizukuProcessHelper.runCommand("settings put $table $key -1")) anyOk = true
            }
            otherDefaults.forEach { (key, value) ->
                if (ShizukuProcessHelper.runCommand("settings put $table $key $value")) anyOk = true
            }
        }
        return anyOk
    }

    private fun trialItems(): Array<String> {
        val items = Array(4) { "" }
        zeroByDefault.forEach { key ->
            val sys = Settings.System.getInt(contentResolver, key, 0)
            val sec = Settings.Secure.getInt(contentResolver, key, 0)
            if (sys != 0 || sec != 0) {
                items[3] = "Trial"
                when {
                    key.contains("theme") -> items[0] = "Theme: ${extractNameFor(isFont = false)}"
                    key.contains("font") -> items[1] = "Font: ${extractNameFor(isFont = true)}"
                    key.contains("live_wp") -> items[2] = "Live Wallpaper"
                }
            }
        }
        negativeOneByDefault.forEach { key ->
            val sys = Settings.System.getInt(contentResolver, key, -1)
            val sec = Settings.Secure.getInt(contentResolver, key, -1)
            if (sys != -1 || sec != -1) items[3] = "Trial"
        }
        otherDefaults.forEach { (key, defaultVal) ->
            val sys = Settings.System.getString(contentResolver, key)
            val sec = Settings.Secure.getString(contentResolver, key)
            if ((sys != null && sys != defaultVal) || (sec != null && sec != defaultVal)) {
                items[3] = "Trial"
            }
        }
        return items
    }

    private fun extractNameFor(isFont: Boolean): String {
        val raw = if (isFont) {
            Settings.System.getString(contentResolver, "current_typeface_name")
        } else {
            Settings.System.getString(contentResolver, "current_wallpaper_name")
                ?.split(";")?.firstOrNull()?.replace("InnerTheme:", "")
        }
        return raw?.trim().orEmpty().ifBlank { "Active Item" }
    }

    private fun postAlert(title: String, message: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val noti = NotificationCompat.Builder(this, SpectraApp.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(trText(title))
            .setContentText(trText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(this).notify(NOTI_ID * 10, noti)
    }

    companion object {
        const val NOTI_ID = 4102
        private val KNOWN_THEME_STORES = setOf(
            "com.heytap.themestore",
            "com.oplus.themestore",
            "com.coloros.themestore",
            "com.nearme.themestore",
            "com.android.thememanager",
        )
        private val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        @Volatile
        var isRunning = false
            private set

        fun findThemeStores(context: Context): List<ApplicationInfo> {
            val pm = context.packageManager
            val all = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
            val known = all.filter { it.packageName in KNOWN_THEME_STORES }
            if (known.isNotEmpty()) return known
            return all.filter {
                it.packageName.contains("theme", ignoreCase = true) &&
                    it.packageName.contains("store", ignoreCase = true)
            }
        }
    }
}
