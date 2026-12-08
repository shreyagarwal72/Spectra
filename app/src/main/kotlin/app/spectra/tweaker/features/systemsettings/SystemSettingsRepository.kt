// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.systemsettings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.adb.SpectraAdb
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** The three Android settings tables. [shell] is the name `settings get|put` uses. */
enum class SettingsNamespace(val shell: String) {
    SYSTEM("system"), SECURE("secure"), GLOBAL("global");

    companion object {
        fun fromShell(raw: String): SettingsNamespace? = entries.firstOrNull { it.shell == raw.trim().lowercase() }
    }
}

/** Which rung of the privilege ladder handled a read or write. */
enum class PrivilegePath(val label: String) {
    PUBLIC_API("Android API"),
    SECURE_PERMISSION("WRITE_SECURE_SETTINGS"),
    SHIZUKU("Shizuku shell"),
    ADB("Wireless ADB shell"),
    ROOT("Root shell"),
    NONE("No access"),
}

/** Outcome of a write. Every write returns one of these; nothing fails silently. */
sealed class SettingWriteResult {
    abstract val message: String

    /** Stored and read back with the same value. */
    data class Applied(val path: PrivilegePath, val value: String?) : SettingWriteResult() {
        override val message get() = "Applied via ${path.label}"
    }

    /** Stored, but the phone immediately changed it back or to something else. */
    data class Ignored(val path: PrivilegePath, val wanted: String?, val actual: String?) : SettingWriteResult() {
        override val message get() = "Your phone ignored it (now ${actual ?: "unset"}, wanted ${wanted ?: "unset"})"
    }

    /** No rung of the ladder could write the key. */
    data class Blocked(val reason: String) : SettingWriteResult() {
        override val message get() = "Blocked: $reason"
    }

    val ok: Boolean get() = this is Applied
}

/** One key's backup: the value before Spectra first touched it, and the value before the latest write. */
data class SettingBackup(
    val namespace: SettingsNamespace,
    val key: String,
    val original: String?,
    val previous: String?,
    val changedAt: Long,
) {
    val id: String get() = "${namespace.shell}/$key"
}

/**
 * Shared Settings.System / Secure / Global layer for the whole app.
 *
 * Reads and writes walk a privilege ladder:
 *  1. the public API (works for public System keys with WRITE_SETTINGS),
 *  2. the API with WRITE_SECURE_SETTINGS (granted once through Shizuku or ADB),
 *  3. `settings get|put|delete` through Shizuku, Spectra's own wireless ADB, or root.
 * Apps that target SDK 36+ cannot read non-public secure keys through the API, so reads fall
 * through to the shell whenever the API throws or returns nothing.
 *
 * Every public call is guarded: it never throws (except coroutine cancellation), so it is safe
 * to call from the accessibility service, tiles, workers and receivers.
 */
object SystemSettingsRepository {
    private const val TAG = "SystemSettingsRepo"
    private const val BACKUP_FILE = "system_tuner_backups.json"
    private const val SHELL_TIMEOUT_S = 6L
    private const val MAX_VALUE_LEN = 4000

    val KEY_REGEX = Regex("^[A-Za-z0-9_.:\\-]{1,128}$")

    private val fileLock = Mutex()
    private lateinit var appContext: Context

    private val _backups = MutableStateFlow<Map<String, SettingBackup>>(emptyMap())
    /** Live map of "namespace/key" -> backup, for the UI's undo and restore buttons. */
    val backups: StateFlow<Map<String, SettingBackup>> = _backups.asStateFlow()

    @Volatile private var rootChecked = false
    @Volatile private var rootAvailable = false

    fun init(context: Context) {
        appContext = context.applicationContext
        runCatching { _backups.value = loadBackups() }
            .onFailure { SpectraLog.w(TAG, "backup load failed: ${it.message}") }
    }

    private fun ctx(context: Context?): Context = context?.applicationContext ?: appContext

    // ---------------------------------------------------------------- privilege

    fun hasSecurePermission(context: Context? = null): Boolean = runCatching {
        ctx(context).checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun hasShell(): Boolean = ShizukuManager.isReady() || isRootAvailable()

    /** Best available rung, for status cards. */
    fun bestPath(context: Context? = null): PrivilegePath = when {
        ShizukuManager.isShizukuReady() -> PrivilegePath.SHIZUKU
        SpectraAdb.isConnected() -> PrivilegePath.ADB
        isRootAvailable() -> PrivilegePath.ROOT
        hasSecurePermission(context) -> PrivilegePath.SECURE_PERMISSION
        else -> PrivilegePath.PUBLIC_API
    }

    /** Grants WRITE_SECURE_SETTINGS to Spectra through the shell so later writes need no shell. */
    suspend fun grantSecurePermission(context: Context? = null): Boolean = guarded(false) {
        if (hasSecurePermission(context)) return@guarded true
        val pkg = ShellInputValidator.requireValidPackage(ctx(context).packageName)
        shell("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")?.first == 0 && hasSecurePermission(context)
    }

    fun isRootAvailable(): Boolean {
        if (rootChecked) return rootAvailable
        rootChecked = true
        rootAvailable = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val done = p.waitFor(3, TimeUnit.SECONDS)
            if (!done) { p.destroy(); false } else p.exitValue() == 0
        }.getOrDefault(false)
        return rootAvailable
    }

    /** Runs one shell command on Shizuku/ADB, else root. Returns (exitCode, stdout) or null. */
    private fun shell(command: String): Pair<Int, String>? {
        val path = when {
            ShizukuManager.isReady() -> null
            isRootAvailable() -> PrivilegePath.ROOT
            else -> return null
        }
        val process = runCatching {
            if (path == PrivilegePath.ROOT) Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            else ShizukuProcessHelper.newProcess(arrayOf("sh", "-c", command))
        }.getOrNull() ?: return null
        return try {
            var out = ""
            val reader = Thread { out = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("") }
            reader.isDaemon = true
            reader.start()
            val finished = process.waitFor(SHELL_TIMEOUT_S, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                SpectraLog.w(TAG, "shell timeout: ${command.take(60)}")
                return null
            }
            reader.join(1000)
            process.exitValue() to out.trim()
        } catch (e: Exception) {
            SpectraLog.w(TAG, "shell failed: ${e.message}")
            null
        }
    }

    /** Public blocking shell for other tuner features: Shizuku/ADB first, then root. Never throws. */
    fun runShell(command: String): Pair<Int, String>? = runCatching { shell(command) }.getOrNull()

    private fun shellPath(): PrivilegePath = when {
        ShizukuManager.isShizukuReady() -> PrivilegePath.SHIZUKU
        SpectraAdb.isConnected() -> PrivilegePath.ADB
        isRootAvailable() -> PrivilegePath.ROOT
        else -> PrivilegePath.NONE
    }

    // ---------------------------------------------------------------- read

    /** Current value, or null if unset or unreadable. Blocking; call from IO. */
    fun readBlocking(namespace: SettingsNamespace, key: String, context: Context? = null): String? {
        if (!KEY_REGEX.matches(key)) return null
        val viaApi = runCatching {
            val cr = ctx(context).contentResolver
            when (namespace) {
                SettingsNamespace.SYSTEM -> Settings.System.getString(cr, key)
                SettingsNamespace.SECURE -> Settings.Secure.getString(cr, key)
                SettingsNamespace.GLOBAL -> Settings.Global.getString(cr, key)
            }
        }.getOrNull()
        if (viaApi != null) return viaApi
        if (!hasShell()) return null
        val (code, out) = shell("settings get ${namespace.shell} $key") ?: return null
        if (code != 0 || out == "null") return null
        return out
    }

    suspend fun read(namespace: SettingsNamespace, key: String, context: Context? = null): String? =
        guarded(null) { readBlocking(namespace, key, context) }

    /** Every key in a table, via the shell (`settings list`). Null when no shell is available. */
    suspend fun list(namespace: SettingsNamespace): Map<String, String>? = guarded(null) {
        val (code, text) = shell("settings list ${namespace.shell}") ?: return@guarded null
        if (code != 0) return@guarded null
        val out = LinkedHashMap<String, String>()
        var last: String? = null
        for (line in text.lines()) {
            val eq = line.indexOf('=')
            if (eq > 0 && KEY_REGEX.matches(line.substring(0, eq))) {
                last = line.substring(0, eq)
                out[last] = line.substring(eq + 1)
            } else if (last != null) {
                out[last] = out[last] + "\n" + line
            }
        }
        out
    }

    // ---------------------------------------------------------------- write

    /**
     * Writes [value] (null deletes the key). Backs up the original on first touch unless
     * [recordBackup] is false (used when restoring). Reads the value back to report whether
     * the phone kept it.
     */
    suspend fun write(
        namespace: SettingsNamespace,
        key: String,
        value: String?,
        context: Context? = null,
        recordBackup: Boolean = true,
    ): SettingWriteResult = guarded(SettingWriteResult.Blocked("unexpected error")) {
        if (!KEY_REGEX.matches(key)) return@guarded SettingWriteResult.Blocked("invalid key name")
        if (value != null && value.length > MAX_VALUE_LEN) return@guarded SettingWriteResult.Blocked("value too long")
        val before = readBlocking(namespace, key, context)
        val path = writeBlocking(namespace, key, value, context)
            ?: return@guarded SettingWriteResult.Blocked(
                "needs Shizuku, wireless ADB, root or WRITE_SECURE_SETTINGS for ${namespace.shell}/$key",
            )
        if (recordBackup && before != value) recordBackup(namespace, key, before)
        val after = readBlocking(namespace, key, context)
        if (normalize(after) == normalize(value)) SettingWriteResult.Applied(path, after)
        else SettingWriteResult.Ignored(path, value, after)
    }

    private fun writeBlocking(namespace: SettingsNamespace, key: String, value: String?, context: Context?): PrivilegePath? {
        val cr = ctx(context).contentResolver
        // Rungs 1 + 2: the API. Settings has no public delete, so deletes always use the shell.
        if (value != null) {
            val apiAllowed = when (namespace) {
                SettingsNamespace.SYSTEM -> true
                else -> hasSecurePermission(context)
            }
            if (apiAllowed) {
                val ok = runCatching {
                    when (namespace) {
                        SettingsNamespace.SYSTEM -> Settings.System.putString(cr, key, value)
                        SettingsNamespace.SECURE -> Settings.Secure.putString(cr, key, value)
                        SettingsNamespace.GLOBAL -> Settings.Global.putString(cr, key, value)
                    }
                }.getOrDefault(false)
                if (ok) return if (namespace == SettingsNamespace.SYSTEM && !hasSecurePermission(context))
                    PrivilegePath.PUBLIC_API else PrivilegePath.SECURE_PERMISSION
            }
        }
        // Rung 3: shell.
        if (!hasShell()) return null
        val path = shellPath()
        val cmd = if (value == null) "settings delete ${namespace.shell} $key"
        else "settings put ${namespace.shell} $key ${ShellInputValidator.quote(value)}"
        val res = shell(cmd) ?: return null
        return if (res.first == 0) path else null
    }

    private fun normalize(v: String?): String? = v?.trim()?.takeUnless { it.isEmpty() || it == "null" }?.let {
        // "1.0" and "1" are the same float to the system.
        it.toDoubleOrNull()?.let { d -> if (d == Math.floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString() } ?: it
    }

    // ---------------------------------------------------------------- backup / undo / restore

    /** Records the pre-change value. Other features call this before writing on their own. */
    suspend fun recordBackup(namespace: SettingsNamespace, key: String, before: String?) = guarded(Unit) {
        fileLock.withLock {
            val map = _backups.value.toMutableMap()
            val id = "${namespace.shell}/$key"
            val existing = map[id]
            map[id] = SettingBackup(
                namespace = namespace,
                key = key,
                original = if (existing != null) existing.original else before,
                previous = before,
                changedAt = System.currentTimeMillis(),
            )
            _backups.value = map
            saveBackups(map)
        }
    }

    /** Puts back the value from just before the latest change. */
    suspend fun undo(namespace: SettingsNamespace, key: String, context: Context? = null): SettingWriteResult {
        val b = _backups.value["${namespace.shell}/$key"] ?: return SettingWriteResult.Blocked("nothing to undo")
        val res = write(namespace, key, b.previous, context, recordBackup = false)
        if (res !is SettingWriteResult.Blocked) {
            if (b.previous == b.original) forget(b.id) else updateBackup(b.copy(previous = b.original))
        }
        return res
    }

    /** Puts back the value from before Spectra first changed this key, and forgets the backup. */
    suspend fun restore(namespace: SettingsNamespace, key: String, context: Context? = null): SettingWriteResult {
        val b = _backups.value["${namespace.shell}/$key"] ?: return SettingWriteResult.Blocked("no backup for this key")
        val res = write(namespace, key, b.original, context, recordBackup = false)
        if (res !is SettingWriteResult.Blocked) forget(b.id)
        return res
    }

    /** Restores every backed-up key. Returns key id -> result. */
    suspend fun restoreAll(context: Context? = null): Map<String, SettingWriteResult> {
        val out = LinkedHashMap<String, SettingWriteResult>()
        for (b in _backups.value.values.toList()) out[b.id] = restore(b.namespace, b.key, context)
        return out
    }

    /** Drops a key's backup without writing (another feature already put the original back). */
    suspend fun dropBackup(namespace: SettingsNamespace, key: String) = forget("${namespace.shell}/$key")

    private suspend fun forget(id: String) = guarded(Unit) {
        fileLock.withLock {
            val map = _backups.value.toMutableMap()
            map.remove(id)
            _backups.value = map
            saveBackups(map)
        }
    }

    private suspend fun updateBackup(b: SettingBackup) = guarded(Unit) {
        fileLock.withLock {
            val map = _backups.value.toMutableMap()
            map[b.id] = b
            _backups.value = map
            saveBackups(map)
        }
    }

    private fun backupFile(): File = File(appContext.filesDir, BACKUP_FILE)

    private fun loadBackups(): Map<String, SettingBackup> {
        val f = backupFile()
        if (!f.exists()) return emptyMap()
        val root = JSONObject(f.readText())
        val out = LinkedHashMap<String, SettingBackup>()
        for (id in root.keys()) {
            val o = root.optJSONObject(id) ?: continue
            val ns = SettingsNamespace.fromShell(o.optString("ns")) ?: continue
            val key = o.optString("key")
            if (!KEY_REGEX.matches(key)) continue
            out[id] = SettingBackup(
                namespace = ns,
                key = key,
                original = if (o.isNull("orig")) null else o.optString("orig"),
                previous = if (o.isNull("prev")) null else o.optString("prev"),
                changedAt = o.optLong("ts"),
            )
        }
        return out
    }

    private fun saveBackups(map: Map<String, SettingBackup>) {
        val root = JSONObject()
        for ((id, b) in map) {
            root.put(id, JSONObject().apply {
                put("ns", b.namespace.shell)
                put("key", b.key)
                put("orig", b.original ?: JSONObject.NULL)
                put("prev", b.previous ?: JSONObject.NULL)
                put("ts", b.changedAt)
            })
        }
        val f = backupFile()
        val tmp = File(f.parentFile, "$BACKUP_FILE.tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(f)) { f.writeText(root.toString()); tmp.delete() }
    }

    // ---------------------------------------------------------------- shell-command bridge

    private val SETTINGS_CMD = Regex("""^\s*settings\s+(put|get|delete)\s+(system|secure|global)\s+([A-Za-z0-9_.:\-]+)(?:\s+(.*?))?\s*$""")

    /** A parsed `settings put|get|delete ns key [value]` command, or null if it is anything else. */
    data class SettingsCommand(val verb: String, val namespace: SettingsNamespace, val key: String, val value: String?)

    fun parseCommand(command: String): SettingsCommand? {
        // Anything with shell syntax (chains, pipes, substitution, redirects) is not a plain settings call.
        if (command.any { it in ";&|`$()<>\n\\" }) return null
        val m = SETTINGS_CMD.matchEntire(command) ?: return null
        val ns = SettingsNamespace.fromShell(m.groupValues[2]) ?: return null
        val raw = m.groups[4]?.value?.trim()
        val value = raw?.let {
            if (it.length >= 2 && ((it.startsWith("'") && it.endsWith("'")) || (it.startsWith("\"") && it.endsWith("\""))))
                it.substring(1, it.length - 1) else it
        }
        return SettingsCommand(m.groupValues[1], ns, m.groupValues[3], value)
    }

    /**
     * Records backups for every `settings put|delete` inside a compound shell command
     * (`a && b ; c`) so features that still run their own commands show up in Restore all.
     */
    suspend fun backupBeforeCommand(command: String, context: Context? = null) = guarded(Unit) {
        for (part in command.split("&&", ";")) {
            val c = parseCommand(part) ?: continue
            if (c.verb == "get") continue
            val before = readBlocking(c.namespace, c.key, context)
            val target = if (c.verb == "delete") null else c.value
            if (before != target) recordBackup(c.namespace, c.key, before)
        }
    }

    // ---------------------------------------------------------------- guard

    private suspend inline fun <T> guarded(fallback: T, crossinline block: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                SpectraLog.e(TAG, "guarded call failed: ${t.message}", t)
                fallback
            }
        }
}
