// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.timemachine

import android.content.Context
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.utils.SpectraLog
import org.json.JSONObject
import java.io.File

data class SnapshotMeta(val id: String, val label: String, val createdAt: Long, val keyCount: Int, val kind: String = "manual")

/** One setting whose value differs between a snapshot ([before]) and the live device ([after]). */
data class SettingChange(
    val namespace: String,
    val key: String,
    val before: String?,
    val after: String?,
) {
    val id: String get() = "$namespace/$key"
}

/**
 * Settings Time Machine: snapshots every `settings list system|secure|global` entry through
 * Shizuku, diffs a snapshot against the live values and reverts individual keys.
 * Snapshots are plain JSON files in the app's private storage; nothing leaves the device.
 */
object SettingsTimeMachine {
    private const val TAG = "SettingsTimeMachine"
    private const val DIR = "settings_snapshots"
    const val KIND_MANUAL = "manual"
    const val KIND_AUTO = "auto"
    const val KIND_BACKUP = "backup"
    private const val AUTO_INTERVAL_MS = 24 * 60 * 60 * 1000L
    private const val MAX_VALUE_LEN = 2000

    val NAMESPACES = listOf("system", "secure", "global")

    private val KEY_REGEX = Regex("^[A-Za-z0-9_.:\\-]+$")

    // Reverting these could lock the user out of Shizuku/ADB, accessibility, notifications or input.
    private val PROTECTED_KEYS = setOf(
        "adb_enabled",
        "adb_wifi_enabled",
        "development_settings_enabled",
        "accessibility_enabled",
        "enabled_accessibility_services",
        "enabled_notification_listeners",
        "enabled_notification_assistant",
        "enabled_notification_policy_access_packages",
        "default_input_method",
        "enabled_input_methods",
        "android_id",
        "device_provisioned",
        "user_setup_complete",
        "install_non_market_apps",
        "bluetooth_address",
        "bluetooth_name",
    )

    // Values the system rewrites on its own; hidden from diffs by default.
    private val NOISY_KEY = Regex(
        "(_time(stamp)?(_ms|_millis)?$|_timestamp|_elapsed|_count(er)?$|^boot_count$|^last_|_last_|next_alarm|screen_brightness(_float)?$)"
    )

    fun isNoisy(change: SettingChange): Boolean = NOISY_KEY.containsMatchIn(change.key)

    /** Takes a daily automatic snapshot if the newest automatic one is old enough. */
    fun autoSnapshotIfDue(context: Context) {
        val newest = list(context).firstOrNull { it.kind == KIND_AUTO }?.createdAt ?: 0L
        if (System.currentTimeMillis() - newest >= AUTO_INTERVAL_MS) snapshot(context, "Automatic", KIND_AUTO)
    }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { mkdirs() }

    /** Reads every setting from the three namespaces. Keys are "namespace/key". Null if unavailable. */
    fun readLive(): Map<String, String>? {
        if (!ShizukuManager.isReady()) return null
        val out = LinkedHashMap<String, String>()
        var anyOk = false
        for (ns in NAMESPACES) {
            val (code, text, _) = ShizukuProcessHelper.runCommandDetailed("settings list $ns")
            if (code != 0) continue
            anyOk = true
            var lastKey: String? = null
            for (line in text.lines()) {
                val eq = line.indexOf('=')
                if (eq > 0 && KEY_REGEX.matches(line.substring(0, eq))) {
                    val key = line.substring(0, eq)
                    lastKey = key
                    out["$ns/$key"] = line.substring(eq + 1)
                } else if (lastKey != null) {
                    // Continuation of a multi-line value.
                    val full = "$ns/$lastKey"
                    out[full] = (out[full] ?: "") + "\n" + line
                }
            }
        }
        return if (anyOk) out else null
    }

    fun snapshot(context: Context, label: String, kind: String = KIND_MANUAL): SnapshotMeta? {
        val live = readLive() ?: return null
        val id = System.currentTimeMillis().toString()
        return try {
            val values = JSONObject()
            live.forEach { (k, v) -> values.put(k, v) }
            val root = JSONObject()
                .put("label", label)
                .put("kind", kind)
                .put("time", id.toLong())
                .put("values", values)
            File(dir(context), "$id.json").writeText(root.toString())
            prune(context)
            SnapshotMeta(id, label, id.toLong(), live.size, kind)
        } catch (e: Exception) {
            SpectraLog.w(TAG, "Could not save snapshot", e)
            null
        }
    }

    fun list(context: Context): List<SnapshotMeta> =
        (dir(context).listFiles { f -> f.extension == "json" } ?: emptyArray())
            .mapNotNull { f ->
                try {
                    val o = JSONObject(f.readText())
                    SnapshotMeta(
                        id = f.nameWithoutExtension,
                        label = o.optString("label", f.nameWithoutExtension),
                        createdAt = o.optLong("time", f.lastModified()),
                        keyCount = o.optJSONObject("values")?.length() ?: 0,
                        kind = o.optString("kind", KIND_MANUAL),
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .sortedByDescending { it.createdAt }

    fun load(context: Context, id: String): Map<String, String>? {
        if (!id.all { it.isDigit() }) return null
        return try {
            val values = JSONObject(File(dir(context), "$id.json").readText()).optJSONObject("values")
                ?: return null
            val map = LinkedHashMap<String, String>()
            val keys = values.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = values.optString(k)
            }
            map
        } catch (_: Exception) {
            null
        }
    }

    fun delete(context: Context, id: String) {
        if (!id.all { it.isDigit() }) return
        File(dir(context), "$id.json").delete()
    }

    private fun prune(context: Context) {
        // Each kind has its own limit so automatic ones never push out manual snapshots.
        list(context).groupBy { it.kind }.forEach { (kind, items) ->
            items.drop(if (kind == KIND_MANUAL) 12 else 5).forEach { delete(context, it.id) }
        }
    }

    /** Everything that differs between [old] (a snapshot) and [now] (live values). */
    fun diff(old: Map<String, String>, now: Map<String, String>): List<SettingChange> {
        val keys = LinkedHashSet<String>().apply { addAll(old.keys); addAll(now.keys) }
        return keys.mapNotNull { full ->
            val before = old[full]
            val after = now[full]
            if (before == after) return@mapNotNull null
            val slash = full.indexOf('/')
            SettingChange(full.substring(0, slash), full.substring(slash + 1), before, after)
        }.sortedWith(compareBy({ it.namespace }, { it.key }))
    }

    fun isProtected(change: SettingChange): Boolean {
        val before = change.before
        return change.key in PROTECTED_KEYS ||
            !KEY_REGEX.matches(change.key) ||
            (before != null && (before.contains('\n') || before.length > MAX_VALUE_LEN))
    }

    /** Saves a backup, then reverts. Returns the changes that succeeded, or null if the backup failed. */
    fun revertWithBackup(context: Context, changes: List<SettingChange>): List<SettingChange>? {
        snapshot(context, "Before revert", KIND_BACKUP) ?: return null
        return changes.filter { revert(it) }
    }

    /** Restores the values that were live before [reverted] was applied. */
    fun undo(reverted: List<SettingChange>): Int =
        reverted.count { revert(it.copy(before = it.after, after = it.before)) }

    /** Puts the snapshot value back, or deletes the key if it did not exist in the snapshot. */
    fun revert(change: SettingChange): Boolean {
        if (isProtected(change) || !ShizukuManager.isReady()) return false
        if (change.namespace !in NAMESPACES) return false
        val before = change.before
        val command = if (before == null) {
            "settings delete ${change.namespace} ${change.key}"
        } else {
            "settings put ${change.namespace} ${change.key} ${ShellInputValidator.quote(before)}"
        }
        return ShizukuProcessHelper.runCommand(command)
    }
}
