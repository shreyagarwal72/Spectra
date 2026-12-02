// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.shizuku.ShellInputValidator
import java.net.HttpURLConnection
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.net.URL

data class UadEntry(
    val list: String = "",
    val description: String = "",
    val dependencies: List<String> = emptyList(),
    val neededBy: List<String> = emptyList(),
    val labels: List<String> = emptyList(),
    val removal: String = "",
)

data class DebloatAppItem(
    val packageName: String,
    val appName: String,
    val listCategory: String,
    val description: String,
    val removalTier: String,
    val isDisabled: Boolean,
    val isInstalled: Boolean,
    val links: List<String>,
)

object DebloaterHelper {
    private const val UAD_URL =
        "https://cdn.jsdelivr.net/gh/Universal-Debloater-Alliance/universal-android-debloater-next-generation@main/resources/assets/uad_lists.json"
    private const val CACHE_FILE = "uad_lists.json"
    private val URL_REGEX = Regex("""https?://[^\s)\]>]+""")

    fun loadDatabase(context: Context, forceRefresh: Boolean = false): Map<String, UadEntry> {
        val file = File(context.filesDir, CACHE_FILE)
        val rawJson = if (!forceRefresh && file.exists() && file.length() > 100) {
            file.readText()
        } else {
            runCatching {
                val conn = (URL(UAD_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                }
                val downloaded = conn.inputStream.bufferedReader().use { it.readText() }
                file.writeText(downloaded)
                downloaded
            }.getOrElse {
                if (file.exists()) file.readText() else "{}"
            }
        }
        val type = object : TypeToken<Map<String, UadEntry>>() {}.type
        val rawMap = runCatching {
            Gson().fromJson<Map<String, UadEntry>>(rawJson, type) ?: emptyMap()
        }.getOrDefault(emptyMap())

        // Filter and reject entries that do not pass strict package validation
        return rawMap.filterKeys { ShellInputValidator.isValidPackageName(it) }
    }

    fun loadPackages(context: Context, uadMap: Map<String, UadEntry>): List<DebloatAppItem> {
        val pm = context.packageManager
        val installedInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }.associateBy { it.packageName }

        val (_, disabledOut, _) = ShizukuProcessHelper.runCommandDetailed("pm list packages -d")
        val disabledSet = disabledOut.lines()
            .mapNotNull { it.removePrefix("package:").trim().takeIf(String::isNotBlank) }
            .toSet()

        val (_, allUserOut, _) = ShizukuProcessHelper.runCommandDetailed("pm list packages -u")
        val allUserPkgs = allUserOut.lines()
            .mapNotNull { it.removePrefix("package:").trim().takeIf(String::isNotBlank) }
            .toSet()

        val combinedPkgs = (installedInfos.keys + allUserPkgs).distinct()
        return combinedPkgs.map { pkg ->
            val info = installedInfos[pkg]
            val uad = uadMap[pkg]
            val label = info?.loadLabel(pm)?.toString() ?: pkg
            val desc = uad?.description.orEmpty()
            val tier = uad?.removal?.ifBlank { "Unlisted" } ?: "Unlisted"
            DebloatAppItem(
                packageName = pkg,
                appName = label,
                listCategory = uad?.list.orEmpty(),
                description = desc,
                removalTier = tier,
                isDisabled = pkg in disabledSet,
                isInstalled = pkg in installedInfos,
                links = URL_REGEX.findAll(desc).map { it.value }.distinct().toList(),
            )
        }.sortedWith(
            compareBy<DebloatAppItem> { tierOrder(it.removalTier) }
                .thenBy { it.appName.lowercase() }
        )
    }

    private fun tierOrder(tier: String): Int = when (tier) {
        "Recommended" -> 0
        "Advanced" -> 1
        "Expert" -> 2
        "Unsafe" -> 3
        else -> 4
    }

    /**
     * Enable / disable for the current user. Disabling uses `pm disable-user` (what UAD and Canta use);
     * plain `pm disable` is rejected for system apps on modern Android and `-k` is not a valid option
     * for it, which is why the old command failed.
     */
    fun setPackageEnabled(packageName: String, enable: Boolean): Pair<Boolean, String> {
        if (!ShellInputValidator.isValidPackageName(packageName)) {
            return false to "Invalid package name: $packageName"
        }
        val safePkg = ShellInputValidator.quote(packageName)
        val cmd = if (enable) "pm enable --user 0 $safePkg" else "pm disable-user --user 0 $safePkg"
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed(cmd)
        val msg = out.ifBlank { err }
        return (msg.contains("new state", ignoreCase = true) || msg.contains("Success", ignoreCase = true)) to msg
    }

    fun uninstallForUser(packageName: String): Pair<Boolean, String> {
        if (!ShellInputValidator.isValidPackageName(packageName)) {
            return false to "Invalid package name: $packageName"
        }
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed("pm uninstall -k --user 0 ${ShellInputValidator.quote(packageName)}")
        val msg = out.ifBlank { err }
        return msg.contains("Success", ignoreCase = true) to msg
    }

    fun reinstallExisting(packageName: String): Pair<Boolean, String> {
        if (!ShellInputValidator.isValidPackageName(packageName)) {
            return false to "Invalid package name: $packageName"
        }
        val safePkg = ShellInputValidator.quote(packageName)
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed("cmd package install-existing --user 0 $safePkg")
        val msg = out.ifBlank { err }
        return (msg.contains("installed", ignoreCase = true) || msg.contains("Success", ignoreCase = true)) to msg
    }

    fun exportPackagesJson(items: List<DebloatAppItem>): String {
        val disabledOrUninstalled = items
            .filter { it.isDisabled || !it.isInstalled }
            .map {
                mapOf(
                    "package" to it.packageName,
                    "state" to if (!it.isInstalled) "uninstalled" else "disabled",
                )
            }
        return Gson().toJson(disabledOrUninstalled)
    }

    fun parseImportedPackages(json: String): List<Pair<String, String>> = runCatching {
        val type = object : TypeToken<List<Map<String, String>>>() {}.type
        val list = Gson().fromJson<List<Map<String, String>>>(json, type) ?: emptyList()
        list.mapNotNull { entry ->
            val pkg = entry["package"]?.trim()?.takeIf { ShellInputValidator.isValidPackageName(it) } ?: return@mapNotNull null
            val state = entry["state"] ?: "disabled"
            pkg to state
        }
    }.getOrDefault(emptyList())

    // ------------------------------------------------------------------ safety & batch

    enum class Action { DISABLE, UNINSTALL }

    data class OpResult(val packageName: String, val ok: Boolean, val message: String)

    private val ALWAYS_PROTECTED = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.shell",
        "com.android.providers.settings",
        "com.android.providers.contacts",
        "com.android.providers.telephony",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.inputmethod.latin",
        "moe.shizuku.privileged.api",
    )

    /** Packages the Debloater refuses to touch: core system, Spectra, Shizuku, the active launcher and keyboard. */
    fun protectedPackages(context: Context): Set<String> {
        val out = HashSet(ALWAYS_PROTECTED)
        out += context.packageName
        runCatching {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName?.let { out += it }
        }
        runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let { out += it }
        }
        return out
    }

    private const val UNDO_FILE = "debloat_undo.json"

    fun hasUndo(context: Context): Boolean = File(context.filesDir, UNDO_FILE).let { it.exists() && it.length() > 2 }

    /**
     * Applies [action] to every package, skipping protected ones. Only packages that were actually
     * changed are recorded so [undoLastBatch] can revert exactly this batch.
     */
    fun applyBatch(
        context: Context,
        packages: Collection<String>,
        action: Action,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<OpResult> {
        val protectedSet = protectedPackages(context)
        val results = mutableListOf<OpResult>()
        val changed = mutableListOf<Map<String, String>>()
        val list = packages.toList()
        list.forEachIndexed { i, pkg ->
            if (pkg in protectedSet) {
                results += OpResult(pkg, false, "Protected — core system, launcher, keyboard, Shizuku or Spectra")
            } else {
                val (ok, msg) = when (action) {
                    Action.DISABLE -> setPackageEnabled(pkg, enable = false)
                    Action.UNINSTALL -> uninstallForUser(pkg)
                }
                results += OpResult(pkg, ok, msg)
                if (ok) changed += mapOf("package" to pkg, "action" to action.name)
            }
            onProgress(i + 1, list.size)
        }
        if (changed.isNotEmpty()) {
            runCatching { File(context.filesDir, UNDO_FILE).writeText(Gson().toJson(changed)) }
        }
        return results
    }

    fun undoLastBatch(context: Context): List<OpResult> {
        val file = File(context.filesDir, UNDO_FILE)
        if (!file.exists()) return emptyList()
        val type = object : TypeToken<List<Map<String, String>>>() {}.type
        val entries = runCatching { Gson().fromJson<List<Map<String, String>>>(file.readText(), type) }
            .getOrNull().orEmpty()
        val results = entries.mapNotNull { e ->
            val pkg = e["package"]?.takeIf { ShellInputValidator.isValidPackageName(it) } ?: return@mapNotNull null
            val (ok, msg) = when (e["action"]) {
                Action.UNINSTALL.name -> reinstallExisting(pkg)
                else -> setPackageEnabled(pkg, enable = true)
            }
            OpResult(pkg, ok, msg)
        }
        file.delete()
        return results
    }
}
