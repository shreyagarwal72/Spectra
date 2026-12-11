// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.cache

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.util.Log
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CacheEntry(
    val packageName: String,
    val appName: String,
    val cacheSizeBytes: Long,
    val isSystem: Boolean = false,
)

data class CacheCleanResult(
    val requested: Int,
    val succeeded: Int,
    /** Free-space delta measured on /data around the clean (0 if the system reported no change). */
    val measuredFreedBytes: Long,
    /** Sum of the sizes we listed for the apps that were cleaned. */
    val estimatedFreedBytes: Long,
    val errors: List<String> = emptyList(),
) {
    val freedBytes: Long get() = if (measuredFreedBytes > 0L) measuredFreedBytes else estimatedFreedBytes
}

/**
 * App cache cleaner.
 *
 * Every shell call goes through [ShizukuProcessHelper] so it really runs with shell privileges.
 * (The previous implementation used `Runtime.exec`, which runs as Spectra's own UID and could neither
 * read nor delete other apps' data, and called a `pm clear-cache` command that does not exist.)
 *
 * - Sizes:   `dumpsys diskstats` (one call for every app) with a StorageStatsManager fallback.
 * - Per app: `pm clear --cache-only --user 0 <pkg>` (Android 13+).
 * - Clean all: `pm trim-caches <huge>` which asks the system to free every app cache.
 */
object CacheCleanerHelper {

    private const val TAG = "CacheCleanerHelper"
    private const val TRIM_ALL_ARG = "1024G"

    // Shizuku state
    fun isShizukuReady(): Boolean = ShizukuManager.isReady()

    fun isShizukuRunningButNotGranted(): Boolean =
        ShizukuManager.isRunning() && !ShizukuManager.hasPermission()

    fun requestShizukuPermissionIfNeeded(@Suppress("UNUSED_PARAMETER") requestCode: Int = 1001) =
        ShizukuManager.requestPermission()

    /** Per-package cache clearing needs `pm clear --cache-only`, added in Android 13. */
    val supportsPerAppClear: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    // ---------------------------------------------------------------- listing

    suspend fun listCacheEntries(context: Context): List<CacheEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val apps = try { pm.getInstalledApplications(0) } catch (_: Exception) { emptyList() }

        val sizes: Map<String, Long> = readCacheSizes(context, apps)

        apps.map { info ->
            CacheEntry(
                packageName = info.packageName,
                appName = try { pm.getApplicationLabel(info).toString() } catch (_: Exception) { info.packageName },
                cacheSizeBytes = sizes[info.packageName] ?: 0L,
                isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            )
        }.sortedWith(
            compareByDescending<CacheEntry> { it.cacheSizeBytes }.thenBy { it.appName.lowercase() }
        )
    }

    private fun readCacheSizes(context: Context, apps: List<ApplicationInfo>): Map<String, Long> {
        if (isShizukuReady()) {
            val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("dumpsys diskstats")
            if (code == 0) {
                val parsed = parseDiskStats(out)
                if (parsed.isNotEmpty()) return parsed
            } else {
                Log.w(TAG, "dumpsys diskstats failed: $err")
            }
        }
        return readCacheSizesViaStorageStats(context, apps)
    }

    /** Needs Usage Access (already declared); silently returns an empty map when it is not granted. */
    private fun readCacheSizesViaStorageStats(context: Context, apps: List<ApplicationInfo>): Map<String, Long> {
        val ssm = context.getSystemService(StorageStatsManager::class.java) ?: return emptyMap()
        val user = Process.myUserHandle()
        val out = HashMap<String, Long>()
        for (app in apps) {
            try {
                out[app.packageName] = ssm.queryStatsForPackage(app.storageUuid, app.packageName, user).cacheBytes
            } catch (_: SecurityException) {
                return out // usage access missing — stop trying
            } catch (_: Exception) {
                // app-specific failure, skip
            }
        }
        return out
    }

    /**
     * Parses the machine-readable tail of `dumpsys diskstats`:
     *
     *     Package Names: ["com.a","com.b"]
     *     App Sizes: [123,456]
     *     App Data Sizes: [...]
     *     Cache Sizes: [10,20]
     */
    internal fun parseDiskStats(text: String): Map<String, Long> {
        val names = extractList(text, "Package Names") ?: return emptyMap()
        val caches = extractList(text, "Cache Sizes") ?: return emptyMap()
        val pkgs = names.map { it.trim().trim('"') }
        val result = LinkedHashMap<String, Long>(pkgs.size)
        for (i in pkgs.indices) {
            val pkg = pkgs[i]
            if (pkg.isEmpty()) continue
            result[pkg] = caches.getOrNull(i)?.trim()?.toLongOrNull() ?: 0L
        }
        return result
    }

    private fun extractList(text: String, label: String): List<String>? {
        val match = Regex("""(?m)^\s*${Regex.escape(label)}:\s*\[(.*)]\s*$""").find(text) ?: return null
        val body = match.groupValues[1]
        return if (body.isBlank()) emptyList() else body.split(',')
    }

    // --------------------------------------------------------------- cleaning

    /** Clears one app's cache. Returns (ok, message). */
    fun clearCacheForPackage(packageName: String): Pair<Boolean, String> {
        if (!ShellInputValidator.isValidPackageName(packageName)) {
            return false to "Invalid package name"
        }
        if (!supportsPerAppClear) {
            return false to "Per-app cache clearing needs Android 13+. Use Clean All instead."
        }
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(
            "pm clear --cache-only --user 0 ${ShellInputValidator.quote(packageName)}"
        )
        val msg = out.ifBlank { err }
        return (code == 0 && msg.contains("Success", ignoreCase = true)) to msg
    }

    /** Clears the caches of the given packages, one by one. */
    suspend fun clearCacheForPackages(
        context: Context,
        entries: List<CacheEntry>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): CacheCleanResult = withContext(Dispatchers.IO) {
        val before = freeBytes()
        var ok = 0
        var estimated = 0L
        val errors = mutableListOf<String>()
        entries.forEachIndexed { i, entry ->
            val (success, msg) = clearCacheForPackage(entry.packageName)
            if (success) {
                ok++
                estimated += entry.cacheSizeBytes
            } else {
                errors += "${entry.appName}: ${msg.ifBlank { "failed" }}"
            }
            onProgress(i + 1, entries.size)
        }
        CacheCleanResult(
            requested = entries.size,
            succeeded = ok,
            measuredFreedBytes = (freeBytes() - before).coerceAtLeast(0L),
            estimatedFreedBytes = estimated,
            errors = errors,
        )
    }

    /**
     * Clears every app cache with a single `pm trim-caches`. This is much faster than looping over
     * hundreds of packages and also reaches caches `pm clear` cannot (system apps, other users' shared
     * cache quota). Falls back to the per-app loop if the command is rejected.
     */
    suspend fun clearAllCaches(
        context: Context,
        knownEntries: List<CacheEntry>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): CacheCleanResult = withContext(Dispatchers.IO) {
        val before = freeBytes()
        val estimated = knownEntries.sumOf { it.cacheSizeBytes }
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed("pm trim-caches $TRIM_ALL_ARG")
        val msg = out.ifBlank { err }
        val looksFailed = code != 0 || msg.contains("Exception", ignoreCase = true) ||
            msg.contains("Error", ignoreCase = true)
        if (!looksFailed) {
            val total = knownEntries.size.coerceAtLeast(1)
            onProgress(total, total)
            return@withContext CacheCleanResult(
                requested = total,
                succeeded = total,
                measuredFreedBytes = (freeBytes() - before).coerceAtLeast(0L),
                estimatedFreedBytes = estimated,
            )
        }
        Log.w(TAG, "trim-caches failed ($code): $msg")
        if (!supportsPerAppClear) {
            return@withContext CacheCleanResult(
                requested = 1, succeeded = 0, measuredFreedBytes = 0L, estimatedFreedBytes = 0L,
                errors = listOf(msg.ifBlank { "trim-caches failed" }),
            )
        }
        clearCacheForPackages(context, knownEntries.filter { it.cacheSizeBytes > 0L }, onProgress)
    }

    // ----------------------------------------------------------------- storage

    data class StorageInfo(val totalBytes: Long, val usedBytes: Long, val freeBytes: Long)

    fun getStorageInfo(@Suppress("UNUSED_PARAMETER") context: Context): StorageInfo {
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        val total = stat.totalBytes
        val free = stat.availableBytes
        return StorageInfo(total, total - free, free)
    }

    private fun freeBytes(): Long = try {
        StatFs(Environment.getDataDirectory().absolutePath).availableBytes
    } catch (_: Exception) { 0L }
}
