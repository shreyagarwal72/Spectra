// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.activitystudio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import org.json.JSONArray

data class AppEntry(val packageName: String, val label: String, val isSystem: Boolean)

data class ActivityEntry(
    val packageName: String,
    val className: String,
    val label: String,
    val exported: Boolean,
    val enabled: Boolean,
    val permission: String?,
) {
    val component: String get() = "$packageName/$className"
    /** True when a normal third-party app can start it without Shizuku. */
    val directlyLaunchable: Boolean get() = exported && enabled && permission == null
}

/** Optional launch details. extras are simple string extras. */
data class LaunchSpec(
    val packageName: String,
    val className: String,
    val action: String = "",
    val data: String = "",
    val extras: List<Pair<String, String>> = emptyList(),
    val mimeType: String = "",
    val category: String = "",
)

sealed interface LaunchResult {
    data object Launched : LaunchResult
    data object LaunchedViaShizuku : LaunchResult
    data class Failed(val message: String) : LaunchResult
}

object ActivityStudioHelper {

    const val ACTION_PROXY_LAUNCH = "app.spectra.tweaker.action.LAUNCH_ACTIVITY"
    const val EXTRA_PKG = "pkg"
    const val EXTRA_CLS = "cls"
    const val EXTRA_ACTION = "act"
    const val EXTRA_DATA = "dat"
    const val EXTRA_TYPE = "typ"
    const val EXTRA_CATEGORY = "cat"
    const val EXTRA_EXTRAS = "ext" // flat array: key1, value1, key2, value2 …

    private val CLASS_REGEX = Regex("""^[A-Za-z0-9_.$]+$""")
    private val KEY_REGEX = Regex("""^[A-Za-z0-9_.\-]+$""")

    // ---- discovery ---------------------------------------------------------------------------

    fun loadApps(context: Context, includeSystem: Boolean): List<AppEntry> {
        val pm = context.packageManager
        val flags = PackageManager.MATCH_DISABLED_COMPONENTS.toLong()
        return (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(flags))
        } else {
            @Suppress("DEPRECATION") pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS)
        })
            .asSequence()
            .map { ai ->
                val system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                AppEntry(ai.packageName, ai.loadLabel(pm).toString(), system)
            }
            .filter { includeSystem || !it.isSystem }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun loadActivities(context: Context, packageName: String): List<ActivityEntry> {
        val pm = context.packageManager
        return try {
            val flags = PackageManager.GET_ACTIVITIES or PackageManager.MATCH_DISABLED_COMPONENTS
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION") pm.getPackageInfo(packageName, flags)
            }
            (info.activities ?: emptyArray()).map { ai ->
                ActivityEntry(
                    packageName = packageName,
                    className = ai.name,
                    label = ai.loadLabel(pm).toString().takeIf { it.isNotBlank() && it != ai.name }
                        ?: ai.name.substringAfterLast('.'),
                    exported = ai.exported,
                    enabled = ai.isEnabled,
                    permission = ai.permission,
                )
            }.sortedBy { it.label.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- launching ---------------------------------------------------------------------------

    /** Parses "pkg/.Cls", "pkg/com.pkg.Cls" or "pkg/Cls" into a spec. */
    fun parseComponent(text: String): LaunchSpec? {
        val t = text.trim()
        val slash = t.indexOf('/')
        if (slash <= 0 || slash == t.lastIndex) return null
        val pkg = t.substring(0, slash)
        var cls = t.substring(slash + 1)
        if (cls.startsWith(".")) cls = pkg + cls
        else if (!cls.contains('.')) cls = "$pkg.$cls"
        if (!ShellInputValidator.isValidPackageName(pkg) || !CLASS_REGEX.matches(cls)) return null
        return LaunchSpec(pkg, cls)
    }

    fun launch(context: Context, spec: LaunchSpec): LaunchResult {
        val app = context.applicationContext
        if (!ShellInputValidator.isValidPackageName(spec.packageName) || !CLASS_REGEX.matches(spec.className)) {
            return LaunchResult.Failed("Invalid component name")
        }
        if (spec.extras.any { !KEY_REGEX.matches(it.first.replaceFirst(Regex("^(int|long|bool):"), "")) }) {
            return LaunchResult.Failed("Extra keys may only use letters, digits, . _ -")
        }
        // 1) Try a normal start first (works for exported activities, no Shizuku needed).
        try {
            app.startActivity(buildIntent(spec).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return LaunchResult.Launched
        } catch (_: SecurityException) {
            // not exported / permission protected → fall through to Shizuku
        } catch (_: android.content.ActivityNotFoundException) {
            // may still be reachable through the shell (e.g. disabled-for-us), try below
        } catch (e: Exception) {
            return LaunchResult.Failed(e.message ?: "Could not start activity")
        }
        // 2) Shizuku: `am start` runs with shell privileges and can start private activities.
        if (!ShizukuManager.isReady()) {
            return LaunchResult.Failed("This activity is private. Grant Shizuku to launch it.")
        }
        val (ok, out) = ShizukuProcessHelper.runCommandWithOutput(buildShellCommand(spec))
        // `am start` exits 0 even on some errors, so also inspect its output.
        val failed = !ok || out.contains("Error", ignoreCase = true) || out.contains("Exception")
        return if (failed) LaunchResult.Failed(out.lineSequence().firstOrNull { it.isNotBlank() } ?: "am start failed")
        else LaunchResult.LaunchedViaShizuku
    }

    private fun buildIntent(spec: LaunchSpec): Intent = Intent().apply {
        component = ComponentName(spec.packageName, spec.className)
        if (spec.action.isNotBlank()) action = spec.action.trim()
        // setData and setType clear each other, so set both together.
        val uri = spec.data.trim().takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }
        val type = spec.mimeType.trim().takeIf { it.isNotEmpty() }
        if (uri != null || type != null) setDataAndType(uri, type)
        if (spec.category.isNotBlank()) addCategory(spec.category.trim())
        spec.extras.forEach { (rawKey, v) ->
            when {
                rawKey.startsWith("int:") -> v.toIntOrNull()?.let { putExtra(rawKey.removePrefix("int:"), it) } ?: putExtra(rawKey.removePrefix("int:"), v)
                rawKey.startsWith("long:") -> v.toLongOrNull()?.let { putExtra(rawKey.removePrefix("long:"), it) } ?: putExtra(rawKey.removePrefix("long:"), v)
                rawKey.startsWith("bool:") -> putExtra(rawKey.removePrefix("bool:"), v.equals("true", ignoreCase = true))
                else -> putExtra(rawKey, v)
            }
        }
    }

    fun buildShellCommand(spec: LaunchSpec): String = buildString {
        append("am start -n ").append(ShellInputValidator.quote("${spec.packageName}/${spec.className}"))
        if (spec.action.isNotBlank()) append(" -a ").append(ShellInputValidator.quote(spec.action.trim()))
        if (spec.data.isNotBlank()) append(" -d ").append(ShellInputValidator.quote(spec.data.trim()))
        if (spec.mimeType.isNotBlank()) append(" -t ").append(ShellInputValidator.quote(spec.mimeType.trim()))
        if (spec.category.isNotBlank()) append(" -c ").append(ShellInputValidator.quote(spec.category.trim()))
        spec.extras.forEach { (rawKey, v) ->
            when {
                rawKey.startsWith("int:") && v.toIntOrNull() != null ->
                    append(" --ei ").append(ShellInputValidator.quote(rawKey.removePrefix("int:"))).append(' ').append(v.toInt())
                rawKey.startsWith("long:") && v.toLongOrNull() != null ->
                    append(" --el ").append(ShellInputValidator.quote(rawKey.removePrefix("long:"))).append(' ').append(v.toLong())
                rawKey.startsWith("bool:") ->
                    append(" --ez ").append(ShellInputValidator.quote(rawKey.removePrefix("bool:"))).append(' ').append(v.equals("true", ignoreCase = true))
                else ->
                    append(" --es ").append(ShellInputValidator.quote(rawKey)).append(' ').append(ShellInputValidator.quote(v))
            }
        }
    }

    /** "key=value" per line → list of pairs. Lines without '=' or with a blank key are ignored. */
    fun parseExtras(text: String): List<Pair<String, String>> =
        text.lineSequence().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1)
        }.filter { it.first.isNotEmpty() }.toList()

    // ---- shortcuts ---------------------------------------------------------------------------

    fun canPinShortcuts(context: Context) = ShortcutManagerCompat.isRequestPinShortcutSupported(context)

    /**
     * Pins a home-screen shortcut. Directly launchable activities get a plain explicit intent;
     * private ones go through [LaunchProxyActivity], which starts them with Shizuku.
     */
    fun pinShortcut(context: Context, entry: ActivityEntry, spec: LaunchSpec, name: String = entry.label): Boolean {
        val app = context.applicationContext
        if (!canPinShortcuts(app)) return false
        val intent = if (entry.directlyLaunchable) {
            buildIntent(spec).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (action == null) action = Intent.ACTION_MAIN
            }
        } else {
            Intent(app, LaunchProxyActivity::class.java).apply {
                action = ACTION_PROXY_LAUNCH
                putExtra(EXTRA_PKG, spec.packageName)
                putExtra(EXTRA_CLS, spec.className)
                putExtra(EXTRA_ACTION, spec.action)
                putExtra(EXTRA_DATA, spec.data)
                putExtra(EXTRA_TYPE, spec.mimeType)
                putExtra(EXTRA_CATEGORY, spec.category)
                putExtra(EXTRA_EXTRAS, spec.extras.flatMap { listOf(it.first, it.second) }.toTypedArray())
            }
        }
        val icon = try {
            IconCompat.createWithBitmap(app.packageManager.getApplicationIcon(spec.packageName).toBitmap(192, 192))
        } catch (_: Exception) {
            IconCompat.createWithResource(app, android.R.drawable.sym_def_app_icon)
        }
        val uniqueKey = "${spec.packageName}/${spec.className}|${spec.action}|${spec.data}|${spec.extras.joinToString()}|${spec.mimeType}|${spec.category}|$name"
        val info = ShortcutInfoCompat.Builder(app, "as_${uniqueKey.hashCode()}")
            .setShortLabel(name.ifBlank { entry.label }.take(24))
            .setLongLabel("${entry.label} (${spec.packageName})".take(60))
            .setIcon(icon)
            .setIntent(intent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(app, info, null)
    }

    // ---- favorites ---------------------------------------------------------------------------

    fun encodeFavorites(list: List<String>): String = JSONArray(list).toString()

    fun decodeFavorites(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.getString(it) }.filter { parseComponent(it) != null }
        } catch (_: Exception) { emptyList() }
    }
}
