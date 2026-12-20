// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Every package on the device, in one PackageManager query that includes apps already removed for the
 * user. Nothing is shelled out: the same call Canta makes.
 */
object PackageLoader {
    private const val WORKERS = 4

    suspend fun load(context: Context, uad: Map<String, UadEntry>): List<PackageEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val infos = allPackages(pm)
        val chunk = maxOf(1, infos.size / WORKERS + 1)
        // Reading labels loads each app's resources, which is slow on a cold start: read in parallel.
        val entries = coroutineScope {
            infos.chunked(chunk)
                .map { part -> async { part.mapNotNull { toEntry(pm, it, uad) } } }
                .awaitAll()
                .flatten()
        }
        DebloaterLogic.sortEntries(entries)
    }

    @Suppress("DEPRECATION")
    private fun allPackages(pm: PackageManager): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong()))
        } else {
            pm.getInstalledPackages(PackageManager.MATCH_UNINSTALLED_PACKAGES)
        }

    /** One unreadable package (broken label resources, ...) is skipped instead of failing the whole list. */
    private fun toEntry(pm: PackageManager, info: PackageInfo, uad: Map<String, UadEntry>): PackageEntry? = try {
        val ai = info.applicationInfo ?: return null
        val installed = (ai.flags and ApplicationInfo.FLAG_INSTALLED) != 0
        val rated = uad[info.packageName]
        PackageEntry(
            packageName = info.packageName,
            label = ai.loadLabel(pm).toString().ifBlank { info.packageName },
            versionName = info.versionName.orEmpty(),
            apkSize = (listOfNotNull(ai.sourceDir) + ai.splitSourceDirs.orEmpty()).sumOf { File(it).length() },
            isSystem = ai.isSystemApp,
            installed = installed,
            disabled = installed && !ai.enabled,
            hasSystemUpdate = ai.hasSystemUpdate,
            tier = if (rated == null) RemovalTier.UNLISTED else RemovalTier.parse(rated.removal),
            listCategory = rated?.list.orEmpty(),
            description = rated?.description.orEmpty(),
            dependencies = rated?.dependencies.orEmpty(),
            neededBy = rated?.neededBy.orEmpty(),
        )
    } catch (_: Exception) {
        null
    }
}

/** App icons rendered on demand for the rows that are on screen, with a small in-memory cache. */
object AppIconCache {
    private const val SIZE_PX = 96
    private val cache = LruCache<String, ImageBitmap>(400)
    private val missing = ConcurrentHashMap.newKeySet<String>()
    private val gate = Semaphore(4)

    fun peek(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun load(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        if (packageName in missing) return null
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                val bitmap = runCatching {
                    val pm = context.packageManager
                    val info = PackageState.info(pm, packageName) ?: return@runCatching null
                    pm.getApplicationIcon(info).toBitmap(SIZE_PX, SIZE_PX).asImageBitmap()
                }.getOrNull()
                if (bitmap != null) cache.put(packageName, bitmap) else missing.add(packageName)
                bitmap
            }
        }
    }
}
