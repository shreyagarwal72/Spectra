// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.soundmaster

import app.spectra.tweaker.i18n.trText
import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes.ALLOW_CAPTURE_BY_NONE
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import app.spectra.tweaker.R
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.data.AppPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class SoundMasterService : Service() {

    private val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private var mediaProjection: MediaProjection? = null
    private var fgsStarted = false
    private val packageThreads = ConcurrentHashMap<String, PlayBackThread>()
    private val serviceScope = CoroutineScope(Dispatchers.IO)

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (mediaProjection == null) return
            addedDevices?.forEach { dev ->
                activeConfigs.filter { it.outputId == dev.id }.forEach { cfg ->
                    onDynamicAttach(cfg, dev)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val builder = NotificationCompat.Builder(this, SpectraApp.CHANNEL_FOREGROUND)
            .setContentTitle(trText("SoundMaster Active"))
            .setContentText(trText("Routing per-app audio streams"))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)

        // The mediaProjection FGS type needs the user's screen-capture consent first. After the system
        // restarts this service (process death) that consent is gone and startForeground throws.
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTI_ID, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            } else {
                startForeground(NOTI_ID, builder.build())
            }
            fgsStarted = true
        } catch (_: Exception) {
            stopSelf()
            return
        }

        audioManager.allowedCapturePolicy = ALLOW_CAPTURE_BY_NONE
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))

        onDynamicAttach = { config, device ->
            val proj = mediaProjection
            if (proj != null) {
                if (activeConfigs.none { it.pkg == config.pkg && it.outputId == config.outputId }) {
                    activeConfigs.add(config)
                }
                val thread = packageThreads.getOrPut(config.pkg) {
                    PlayBackThread(applicationContext, config.pkg, proj).also { it.start() }
                }
                if (!thread.hasOutput(config.outputId)) {
                    thread.createOutput(device = device, outputKey = config.outputId, startVolume = config.volume)
                }
                persistProfiles()
            }
        }

        onDynamicDetach = { key ->
            activeConfigs.removeAll { it.pkg == key.pkg && it.outputId == key.outputId }
            val thread = packageThreads[key.pkg]
            thread?.deleteOutput(key.outputId)
            if (thread?.mPlayers?.isEmpty() == true) {
                packageThreads.remove(key.pkg)
            }
            persistProfiles()
        }

        setVolumeOf = { key, vol ->
            activeConfigs.find { it.pkg == key.pkg && it.outputId == key.outputId }?.volume = vol
            packageThreads[key.pkg]?.setVolume(key.outputId, vol)
            persistProfiles()
        }

        getVolumeOf = { key ->
            packageThreads[key.pkg]?.getVolume(key.outputId)
                ?: activeConfigs.find { it.pkg == key.pkg && it.outputId == key.outputId }?.volume
                ?: 100f
        }

        setBalanceOf = { key, bal -> packageThreads[key.pkg]?.setBalance(key.outputId, bal) }
        getBalanceOf = { key -> packageThreads[key.pkg]?.getBalance(key.outputId) ?: 0f }
        setBandValueOf = { key, band, v -> packageThreads[key.pkg]?.setBand(key.outputId, band, v) }
        getBandValueOf = { key, band -> packageThreads[key.pkg]?.getBand(key.outputId, band) ?: 50f }
        getRmsSummary = { packageThreads.entries.map { "${it.key}: ${"%.1f".format(it.value.calculateRMS())}" } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!fgsStarted) {
            stopSelf()
            return START_NOT_STICKY
        }
        val data = projectionData
        if (data != null && mediaProjection == null) {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjection = mgr.getMediaProjection(Activity.RESULT_OK, data)
            running = true
            restoreProfiles()
        }
        // Not sticky: a restarted service has no projection consent and could not run anyway.
        return START_NOT_STICKY
    }

    private fun persistProfiles() {
        val snapshot = activeConfigs.toList()
        serviceScope.launch {
            runCatching {
                AppPreferences.set(AppPreferences.SOUNDMASTER_PROFILES_JSON, Gson().toJson(snapshot))
            }
        }
    }

    private fun restoreProfiles() {
        serviceScope.launch {
            runCatching {
                val json = AppPreferences.get(AppPreferences.SOUNDMASTER_PROFILES_JSON, "").first()
                if (json.isBlank()) return@launch
                val type = object : TypeToken<List<AudioOutputConfig>>() {}.type
                val saved = Gson().fromJson<List<AudioOutputConfig>>(json, type) ?: return@launch
                val outputs = getAvailableOutputs(applicationContext)
                saved.forEach { cfg ->
                    val device = if (cfg.outputId == -1) null else outputs.find { it?.id == cfg.outputId }
                    if (cfg.outputId == -1 || device != null) {
                        onDynamicAttach(cfg, device)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        running = false
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        packageThreads.values.forEach { it.interrupt() }
        packageThreads.clear()
        activeConfigs.clear()
        mediaProjection?.stop()
        mediaProjection = null
        super.onDestroy()
    }

    companion object {
        const val NOTI_ID = 4105
        @Volatile
        var running = false
        var projectionData: Intent? = null
        val activeConfigs = CopyOnWriteArrayList<AudioOutputConfig>()

        var onDynamicAttach: (AudioOutputConfig, AudioDeviceInfo?) -> Unit = { _, _ -> }
        var onDynamicDetach: (AudioOutputKey) -> Unit = { _ -> }
        var setVolumeOf: (AudioOutputKey, Float) -> Unit = { _, _ -> }
        var getVolumeOf: (AudioOutputKey) -> Float = { 100f }
        var setBalanceOf: (AudioOutputKey, Float) -> Unit = { _, _ -> }
        var getBalanceOf: (AudioOutputKey) -> Float = { 0f }
        var setBandValueOf: (AudioOutputKey, Int, Float) -> Unit = { _, _, _ -> }
        var getBandValueOf: (AudioOutputKey, Int) -> Float = { _, _ -> 50f }
        var getRmsSummary: () -> List<String> = { emptyList() }

        fun getAvailableOutputs(context: Context): List<AudioDeviceInfo?> {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            var devs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
                it.type !in arrayOf(1, 7, 18, 25)
            }
            if (devs.any { it.type in 3..4 }) devs = devs.filter { it.type != 2 }
            return listOf<AudioDeviceInfo?>(null) + devs
        }
    }
}
