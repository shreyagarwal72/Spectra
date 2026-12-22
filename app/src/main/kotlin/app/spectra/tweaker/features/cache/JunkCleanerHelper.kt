// SPDX-License-Identifier: GPL-3.0-or-later
//
// Scan rules (generic log/temp filters, auto-whitelist names, junk/ad folder patterns and the
// empty-folder / orphan-folder ideas) are adapted from LTE Cleaner FOSS
// (https://github.com/mdp43140/LTECleanerFOSS, GPL-3.0-or-later,
// (c) 2020-2023 Hunter J Drum, (c) 2024-2025 MDP43140). See THIRD_PARTY.md.
package app.spectra.tweaker.features.cache

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Environment
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

enum class JunkCategory(val title: String, val description: String) {
    LOGS_TEMP("Logs & temp files", "*.log, *.tmp and logs/temp folders"),
    EMPTY("Empty files & folders", "Zero-byte files and folders with nothing in them"),
    ADS("Ad & tracker leftovers", "Known ad SDK, analytics and thumbnail junk"),
    APK("Installer files", "Downloaded .apk / .apks / .apkm / .aab packages"),
    ORPHANS("Orphaned app folders", "Android/data and obb folders of uninstalled apps (needs Shizuku)"),
    CUSTOM("Custom rules", "Items matched by your own regex rules"),
}

data class JunkItem(
    val path: String,
    val sizeBytes: Long,
    val category: JunkCategory,
    val isDirectory: Boolean,
    /** Must be deleted with shell privileges (Android/data, Android/obb). */
    val viaShell: Boolean = false,
)

data class JunkScanOptions(
    val categories: Set<JunkCategory>,
    val whitelist: Set<String> = emptySet(),
    val customRules: List<Regex> = emptyList(),
)

data class JunkCleanResult(val deleted: Int, val failed: Int, val freedBytes: Long)

object JunkRules {
    val genericFileExt = listOf(".tmp", ".log")
    val genericFolders = setOf("logs", "temp", "temporary")
    val apkExt = listOf(".apk", ".apks", ".apkm", ".aab")

    /** Folders whose name contains one of these are never touched. */
    val protectedNames = listOf("backup", "copy", "copies", "important", "do_not_edit", ".stfolder")

    /** Files that are meaningful even though they are zero bytes. */
    val keepEmptyFiles = setOf(".nomedia", ".gitkeep", ".keep", ".stignore")

    /** Paths relative to the storage root; matched against the whole relative path. */
    val adAndJunkPatterns: List<String> = listOf(
        """Android/data/.*/fastbot""",
        """Android/data/.*/files/tombstone_.*""",
        """Android/data/.*/files/il2cpp""",
        """Android/data/.*/files/supersonicads""",
        """Android/data/.*/files/Unity/.*/Analytics""",
        """Android/data/.*/files/UnityServicesCachedMetrics""",
        """Android/data/.*/files/.*\.pangled""",
        """Android/data/.*/files/\..*\.vguard""",
        """Android/data/.*/files/.*mobvista""",
        """Android/data/.*/files/.*splashad""",
        """Android/data/.*/files/.*UnityAdsVideoCache""",
        """Android/\..*\.vguard""",
        """ApkEditor/tmp""",
        """DCIM/Camera/\.escheck\.tmp""",
        """DCIM/Camera/thumbnails""",
        """DCIM/\.thumbnails""",
        """Download/AppMonitorSDKLogs""",
        """Download/MGC_CRASH_LOG""",
        """MIUI/debug_log""",
        """MIUI/BugReportCache""",
        """UnityAdsVideoCache""",
        """\.chartboost""",
        """\.DataStorage""",
        """\.Uc2DataStorage""",
        """\.UTSystemConfig""",
        """\.Uc2UTSystemConfig""",
        """\.sstmp""",
        """\.estrongs""",
        """com\.UCMobile\.intl""",
        """UCShare""",
        """Download/UCDownloads""",
        """gltools_crashlog\.txt""",
        """.*/\.thumbnails?""",
        """.*thumbs?\.db""",
        """.*/desktop\.ini""",
        """.*/\.DS_Store""",
        """.*/\.Trash""",
        """.*/\.spotlight-V100""",
        """.*/fseventd""",
        """.*/leakcanary""",
        """.*/bugreports""",
        """.*/LOST\.DIR""",
    )

    val compiledAdPatterns: List<Regex> by lazy { adAndJunkPatterns.map { Regex(it, RegexOption.IGNORE_CASE) } }

    fun parseCustomRules(raw: String): List<Regex> =
        raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
            .mapNotNull { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() }.toList()
}

object JunkCleanerHelper {

    private const val MAX_DEPTH = 16
    private const val MAX_ITEMS = 20_000

    fun hasAllFilesAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true

    private fun root(): File = Environment.getExternalStorageDirectory()

    // ------------------------------------------------------------------ scan

    suspend fun scan(
        context: Context,
        options: JunkScanOptions,
        onProgress: (itemsFound: Int) -> Unit = {},
    ): List<JunkItem> = withContext(Dispatchers.IO) {
        val found = ArrayList<JunkItem>()
        val rootDir = root()
        if (hasAllFilesAccess() && rootDir.exists()) {
            Scanner(rootDir, options, found, onProgress).walk(rootDir, 0)
        }
        if (JunkCategory.ORPHANS in options.categories && ShizukuManager.isReady()) {
            found += scanOrphans(context, options)
            onProgress(found.size)
        }
        found.sortedByDescending { it.sizeBytes }
    }

    private class Scanner(
        val rootDir: File,
        val opts: JunkScanOptions,
        val out: MutableList<JunkItem>,
        val onProgress: (Int) -> Unit,
    ) {
        private val rootPath = rootDir.absolutePath
        private val whitelistLower = opts.whitelist.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        private fun rel(f: File): String = f.absolutePath.removePrefix(rootPath).trimStart('/')

        private fun isWhitelisted(f: File): Boolean {
            val abs = f.absolutePath.lowercase()
            val name = f.name.lowercase()
            return whitelistLower.any { w -> w == name || abs == w || abs.startsWith("$w/") }
        }

        private fun matchesAds(r: String) = JunkRules.compiledAdPatterns.any { it.matches(r) }
        private fun matchesCustom(r: String) = opts.customRules.any { it.matches(r) || it.matches(rootPath + "/" + r) }

        private fun add(item: JunkItem) {
            if (out.size < MAX_ITEMS) out += item
            if (out.size % 25 == 0) onProgress(out.size)
        }

        /** Returns true when [dir] is (effectively) empty. */
        suspend fun walk(dir: File, depth: Int): Boolean {
            currentCoroutineContext().ensureActive()
            if (depth > MAX_DEPTH) return false
            val children = dir.listFiles() ?: return false
            if (children.isEmpty()) return true

            var allEmpty = true
            val emptyChildren = ArrayList<File>()

            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (isSymlink(child) || isWhitelisted(child)) { allEmpty = false; continue }
                val r = rel(child)

                // Inaccessible on Android 11+, handled by the Shizuku orphan scan instead.
                if (depth == 1 && dir.name == "Android" && (child.name == "data" || child.name == "obb")) {
                    allEmpty = false; continue
                }

                if (child.isDirectory) {
                    val lower = child.name.lowercase()
                    if (JunkRules.protectedNames.any { lower.contains(it) }) { allEmpty = false; continue }

                    val cat = when {
                        matchesCustom(r) -> JunkCategory.CUSTOM
                        JunkCategory.ADS in opts.categories && matchesAds(r) -> JunkCategory.ADS
                        JunkCategory.LOGS_TEMP in opts.categories && lower in JunkRules.genericFolders -> JunkCategory.LOGS_TEMP
                        else -> null
                    }
                    if (cat != null && (cat == JunkCategory.CUSTOM || cat in opts.categories)) {
                        add(JunkItem(child.absolutePath, sizeOf(child), cat, true))
                        allEmpty = false
                        continue
                    }
                    if (walk(child, depth + 1)) emptyChildren += child else allEmpty = false
                } else {
                    val lower = child.name.lowercase()
                    val cat = when {
                        matchesCustom(r) -> JunkCategory.CUSTOM
                        JunkCategory.LOGS_TEMP in opts.categories && JunkRules.genericFileExt.any { lower.endsWith(it) } -> JunkCategory.LOGS_TEMP
                        JunkCategory.APK in opts.categories && JunkRules.apkExt.any { lower.endsWith(it) } -> JunkCategory.APK
                        JunkCategory.ADS in opts.categories && matchesAds(r) -> JunkCategory.ADS
                        JunkCategory.EMPTY in opts.categories && child.length() == 0L && lower !in JunkRules.keepEmptyFiles -> JunkCategory.EMPTY
                        else -> null
                    }
                    if (cat != null) add(JunkItem(child.absolutePath, child.length(), cat, false)) else allEmpty = false
                }
            }

            if (allEmpty && dir != rootDir) return true // let the parent decide (topmost empty dir wins)
            if (JunkCategory.EMPTY in opts.categories) {
                emptyChildren.forEach { add(JunkItem(it.absolutePath, 0L, JunkCategory.EMPTY, true)) }
            }
            return false
        }
    }

    private fun isSymlink(f: File): Boolean = try { Files.isSymbolicLink(f.toPath()) } catch (_: Exception) { true }

    private fun sizeOf(f: File): Long =
        if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    // --------------------------------------------------------------- orphans

    private val ORPHAN_ROOTS = listOf("/storage/emulated/0/Android/data", "/storage/emulated/0/Android/obb")

    private fun scanOrphans(context: Context, options: JunkScanOptions): List<JunkItem> {
        // `pm list packages -u` also lists apps removed with `--user 0 -k` (Debloater) whose data is
        // intentionally kept, so those folders are NOT considered orphans.
        val (_, pkgOut, _) = ShizukuProcessHelper.runCommandDetailed("pm list packages -u")
        val known = pkgOut.lines().map { it.removePrefix("package:").trim() }.filter { it.isNotEmpty() }.toSet()
        if (known.isEmpty()) return emptyList() // never guess

        val whitelist = options.whitelist.map { it.trim().lowercase() }.toSet()
        val result = mutableListOf<JunkItem>()
        for (base in ORPHAN_ROOTS) {
            val (code, out, _) = ShizukuProcessHelper.runCommandDetailed("ls -1 ${ShellInputValidator.quote(base)}")
            if (code != 0) continue
            for (name in out.lines().map { it.trim() }) {
                if (!ShellInputValidator.isValidPackageName(name) || name in known) continue
                val path = "$base/$name"
                if (name.lowercase() in whitelist || path.lowercase() in whitelist) continue
                val (_, du, _) = ShizukuProcessHelper.runCommandDetailed("du -sk ${ShellInputValidator.quote(path)}")
                val kb = du.substringBefore('\t').trim().toLongOrNull() ?: 0L
                result += JunkItem(path, kb * 1024L, JunkCategory.ORPHANS, true, viaShell = true)
            }
        }
        return result
    }

    // ---------------------------------------------------------------- delete

    suspend fun delete(
        items: List<JunkItem>,
        whitelist: Set<String> = emptySet(),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): JunkCleanResult = withContext(Dispatchers.IO) {
        val rootPath = root().absolutePath
        val wl = whitelist.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        var deleted = 0
        var failed = 0
        var freed = 0L
        items.forEachIndexed { i, item ->
            currentCoroutineContext().ensureActive()
            val lowerPath = item.path.lowercase()
            val whitelisted = wl.any { it == lowerPath || lowerPath.startsWith("$it/") || it == File(item.path).name.lowercase() }
            val ok = when {
                whitelisted -> false
                // A flagged folder may hold something the user protected: keep the whole folder.
                !item.viaShell && containsProtected(File(item.path), wl) -> false
                item.viaShell -> deleteViaShell(item.path)
                !item.path.startsWith("$rootPath/") -> false // never leave shared storage
                else -> {
                    val f = File(item.path)
                    if (!f.exists()) true else if (f.isDirectory) f.deleteRecursively() else f.delete()
                }
            }
            if (ok) { deleted++; freed += item.sizeBytes } else failed++
            onProgress(i + 1, items.size)
        }
        JunkCleanResult(deleted, failed, freed)
    }

    private fun containsProtected(dir: File, whitelist: Set<String>): Boolean =
        whitelist.isNotEmpty() && dir.isDirectory && dir.walkTopDown().any {
            it.absolutePath.lowercase() in whitelist || it.name.lowercase() in whitelist
        }

    private fun deleteViaShell(path: String): Boolean {
        val valid = ORPHAN_ROOTS.any { base ->
            path.startsWith("$base/") && ShellInputValidator.isValidPackageName(path.removePrefix("$base/"))
        }
        if (!valid || !ShizukuManager.isReady()) return false
        val (code, _, _) = ShizukuProcessHelper.runCommandDetailed("rm -rf ${ShellInputValidator.quote(path)}")
        return code == 0
    }

    // ------------------------------------------------------------- clipboard

    /** Best effort: Android 10+ may ignore this unless Spectra is in the foreground. */
    fun clearClipboard(context: Context): Boolean = try {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.clearPrimaryClip()
        cm != null
    } catch (_: Exception) { false }
}
