// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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

    fun setPackageEnabled(packageName: String, enable: Boolean): Pair<Boolean, String> {
        if (!ShellInputValidator.isValidPackageName(packageName)) {
            return false to "Invalid package name: $packageName"
        }
        val verb = if (enable) "enable" else "disable"
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed("cmd package $verb -k --user 0 ${ShellInputValidator.quote(packageName)}")
        val msg = out.ifBlank { err }
        return (msg.contains("Success", ignoreCase = true) || msg.contains("new state", ignoreCase = true)) to msg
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
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed("cmd package install-existing $safePkg")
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
}
