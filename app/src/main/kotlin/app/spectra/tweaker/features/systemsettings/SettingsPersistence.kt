// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.systemsettings

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** A value the user asked Spectra to keep applied. */
data class PinnedSetting(val namespace: SettingsNamespace, val key: String, val value: String?) {
    val id: String get() = "${namespace.shell}/$key"
}

/**
 * Keeps chosen values applied: after reboot (boot receiver -> one-time work), every 15 minutes
 * (periodic work, Android's minimum), and right away when SystemUI has restarted since the
 * last check (its pid changed), because a SystemUI crash often resets tuner keys.
 */
object SettingsPersistence {
    private const val TAG = "SettingsPersistence"
    private const val FILE = "system_tuner_pinned.json"
    private const val PERIODIC = "spectra_settings_persist_periodic"
    private const val ONESHOT = "spectra_settings_persist_now"

    private val lock = Mutex()
    private lateinit var appContext: Context

    private val _pinned = MutableStateFlow<Map<String, PinnedSetting>>(emptyMap())
    val pinned: StateFlow<Map<String, PinnedSetting>> = _pinned.asStateFlow()

    private val _lastReport = MutableStateFlow("")
    /** Short human summary of the last re-apply pass. */
    val lastReport: StateFlow<String> = _lastReport.asStateFlow()

    @Volatile private var lastSystemUiPid: String? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        runCatching { _pinned.value = load() }.onFailure { SpectraLog.w(TAG, "load failed: ${it.message}") }
    }

    suspend fun isEnabled(): Boolean =
        runCatching { AppPreferences.get(AppPreferences.SYSTEM_TUNER_PERSIST_ENABLED, true).first() }.getOrDefault(false)

    suspend fun setEnabled(context: Context, enabled: Boolean) {
        AppPreferences.set(AppPreferences.SYSTEM_TUNER_PERSIST_ENABLED, enabled)
        schedule(context)
    }

    suspend fun pin(context: Context, namespace: SettingsNamespace, key: String, value: String?) {
        mutate { it[PinnedSetting(namespace, key, value).id] = PinnedSetting(namespace, key, value) }
        schedule(context)
    }

    suspend fun unpin(context: Context, namespace: SettingsNamespace, key: String) {
        mutate { it.remove("${namespace.shell}/$key") }
        schedule(context)
    }

    fun isPinned(namespace: SettingsNamespace, key: String): Boolean = _pinned.value.containsKey("${namespace.shell}/$key")

    /** Updates the stored value of a pinned key after the user changes it in the UI. */
    suspend fun updateIfPinned(namespace: SettingsNamespace, key: String, value: String?) {
        if (!isPinned(namespace, key)) return
        mutate { it["${namespace.shell}/$key"] = PinnedSetting(namespace, key, value) }
    }

    /** Unpins everything and restores every backed-up key to its original value. */
    suspend fun restoreAll(context: Context): Map<String, SettingWriteResult> {
        mutate { it.clear() }
        schedule(context)
        return SystemSettingsRepository.restoreAll(context)
    }

    /** Enqueues periodic work when something is pinned and the master switch is on; cancels it otherwise. */
    suspend fun schedule(context: Context) {
        try {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (isEnabled() && _pinned.value.isNotEmpty()) {
                val req = PeriodicWorkRequestBuilder<SettingsPersistenceWorker>(15, TimeUnit.MINUTES).build()
                wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
            } else {
                wm.cancelUniqueWork(PERIODIC)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpectraLog.w(TAG, "schedule failed: ${e.message}")
        }
    }

    /** Called from BootReceiver after the first unlock. */
    fun onBoot(context: Context) {
        runCatching {
            val req = OneTimeWorkRequestBuilder<SettingsPersistenceWorker>()
                .setInitialDelay(20, TimeUnit.SECONDS) // let Shizuku / SystemUI come up
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(ONESHOT, ExistingWorkPolicy.REPLACE, req)
        }.onFailure { SpectraLog.w(TAG, "boot enqueue failed: ${it.message}") }
    }

    /** True when SystemUI's pid differs from the last pass (it crashed or was restarted). */
    suspend fun systemUiRestarted(): Boolean = withContext(Dispatchers.IO) {
        val pid = runCatching {
            if (!SystemSettingsRepository.hasShell()) null
            else SystemSettingsRepository.runShell("pidof com.android.systemui")
                ?.takeIf { it.first == 0 }?.second?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
        val restarted = pid != null && lastSystemUiPid != null && pid != lastSystemUiPid
        if (pid != null) lastSystemUiPid = pid
        restarted
    }

    /** One re-apply pass. Never throws. Returns how many keys were re-applied. */
    suspend fun reapplyAll(context: Context): Int = withContext(Dispatchers.IO) {
        try {
            if (!isEnabled()) return@withContext 0
            val uiRestarted = systemUiRestarted()
            var fixed = 0
            val failed = ArrayList<String>()
            for (p in _pinned.value.values.toList()) {
                val current = SystemSettingsRepository.read(p.namespace, p.key, context)
                if (current?.trim() == p.value?.trim()) continue
                val res = SystemSettingsRepository.write(p.namespace, p.key, p.value, context, recordBackup = false)
                if (res.ok) fixed++ else failed += "${p.id}: ${res.message}"
            }
            _lastReport.value = buildString {
                append("Re-applied $fixed of ${_pinned.value.size} kept settings")
                if (uiRestarted) append(" after a SystemUI restart")
                if (failed.isNotEmpty()) append(". Failed: ").append(failed.joinToString("; "))
            }
            fixed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SpectraLog.e(TAG, "reapply failed: ${e.message}", e)
            0
        }
    }

    private suspend fun mutate(block: (MutableMap<String, PinnedSetting>) -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            val map = _pinned.value.toMutableMap()
            block(map)
            _pinned.value = map
            runCatching { save(map) }.onFailure { SpectraLog.w(TAG, "save failed: ${it.message}") }
        }
    }

    private fun file(): File = File(appContext.filesDir, FILE)

    private fun load(): Map<String, PinnedSetting> {
        val f = file()
        if (!f.exists()) return emptyMap()
        val root = JSONObject(f.readText())
        val out = LinkedHashMap<String, PinnedSetting>()
        for (id in root.keys()) {
            val o = root.optJSONObject(id) ?: continue
            val ns = SettingsNamespace.fromShell(o.optString("ns")) ?: continue
            val key = o.optString("key")
            if (!SystemSettingsRepository.KEY_REGEX.matches(key)) continue
            out[id] = PinnedSetting(ns, key, if (o.isNull("value")) null else o.optString("value"))
        }
        return out
    }

    private fun save(map: Map<String, PinnedSetting>) {
        val root = JSONObject()
        for ((id, p) in map) root.put(id, JSONObject().apply {
            put("ns", p.namespace.shell); put("key", p.key); put("value", p.value ?: JSONObject.NULL)
        })
        file().writeText(root.toString())
    }
}

class SettingsPersistenceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            AppPreferences.init(applicationContext)
            SystemSettingsRepository.init(applicationContext)
            SettingsPersistence.init(applicationContext)
            SettingsPersistence.reapplyAll(applicationContext)
            SettingsPersistence.schedule(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success() // never retry-loop; the next periodic pass tries again
        }
    }
}
