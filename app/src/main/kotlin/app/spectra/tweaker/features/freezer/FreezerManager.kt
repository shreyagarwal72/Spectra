// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import app.spectra.tweaker.features.debloater.DebloaterHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object FreezerManager {

    data class Result(val pkg: String, val ok: Boolean, val message: String, val skipped: Boolean = false)

    fun isFrozen(context: Context, pkg: String): Boolean {
        val pm = context.packageManager
        val disabled = runCatching {
            pm.getApplicationEnabledSetting(pkg) in setOf(
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            )
        }.getOrDefault(false)
        val suspended = runCatching { pm.isPackageSuspended(pkg) }.getOrDefault(false)
        return disabled || suspended
    }

    private fun defaultApps(context: Context): Set<String> {
        val out = HashSet<String>()
        runCatching { Telephony.Sms.getDefaultSmsPackage(context)?.let { out += it } }
        runCatching {
            val tm = context.getSystemService(android.telecom.TelecomManager::class.java)
            tm?.defaultDialerPackage?.let { out += it }
        }
        runCatching {
            android.provider.Settings.Secure.getString(context.contentResolver, "assistant")
                ?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let { out += it }
        }
        runCatching {
            android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let { out += it }
        }
        runCatching {
            val homeIntent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
            context.packageManager.resolveActivity(homeIntent, 0)?.activityInfo?.packageName?.let { out += it }
        }
        return out
    }

    fun refusal(context: Context, pkg: String): String? =
        FreezerSafety.refusalReason(pkg, DebloaterHelper.protectedPackages(context), defaultApps(context))

    suspend fun freeze(context: Context, pkg: String, mode: FreezeMode, forceStop: Boolean = true): Result =
        withContext(Dispatchers.IO) {
            refusal(context, pkg)?.let { return@withContext Result(pkg, false, it, skipped = true) }
            if (!ShizukuManager.isReady()) return@withContext Result(pkg, false, "Shizuku or ADB is not ready")
            val cmds = FreezerCommands.freeze(pkg, mode, forceStop)
                ?: return@withContext Result(pkg, false, "Invalid package name", skipped = true)
            var last = ""
            for (c in cmds) {
                val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(c)
                last = out.ifBlank { err }
                // force-stop output is empty on success; only the final command decides success
                if (c !== cmds.last() && code != 0) return@withContext Result(pkg, false, last.ifBlank { "force-stop failed" })
            }
            val ok = FreezerCommands.isSuccess(last, mode, freezing = true) && isFrozen(context, pkg)
            if (ok) FreezerStore.record(pkg, mode)
            Result(pkg, ok, last.ifBlank { if (ok) "Frozen" else "Failed" })
        }

    suspend fun unfreeze(context: Context, pkg: String): Result = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isReady()) return@withContext Result(pkg, false, "Shizuku or ADB is not ready")
        val mode = FreezerStore.load().frozen.firstOrNull { it.pkg == pkg }?.mode
        val cmd = FreezerCommands.unfreeze(pkg, mode)
            ?: return@withContext Result(pkg, false, "Invalid package name", skipped = true)
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed(cmd)
        val msg = out.ifBlank { err }
        var ok = FreezerCommands.isSuccess(msg, mode, freezing = false) && !isFrozen(context, pkg)
        // Unknown mode and still frozen? It may have been suspended by another tool.
        if (!ok && mode == null && isFrozen(context, pkg)) {
            val (_, o2, e2) = ShizukuProcessHelper.runCommandDetailed(FreezerCommands.unfreeze(pkg, FreezeMode.SUSPEND)!!)
            ok = !isFrozen(context, pkg)
            if (ok) { FreezerStore.forget(pkg); return@withContext Result(pkg, true, o2.ifBlank { e2 }) }
        }
        if (ok) FreezerStore.forget(pkg)
        Result(pkg, ok, msg.ifBlank { if (ok) "Unfrozen" else "Failed" })
    }

    /** Stops at the first Shizuku/ADB drop so stored state matches what actually happened. */
    suspend fun freezeBatch(
        context: Context,
        packages: Collection<String>,
        mode: FreezeMode,
        forceStop: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<Result> {
        val list = packages.toList()
        val results = mutableListOf<Result>()
        for ((i, pkg) in list.withIndex()) {
            if (!ShizukuManager.isReady()) {
                results += Result(pkg, false, "Connection lost, batch stopped")
                break
            }
            results += freeze(context, pkg, mode, forceStop)
            onProgress(i + 1, list.size)
        }
        return results
    }

    suspend fun unfreezeBatch(
        context: Context,
        packages: Collection<String>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<Result> {
        val list = packages.toList()
        val results = mutableListOf<Result>()
        for ((i, pkg) in list.withIndex()) {
            if (!ShizukuManager.isReady()) {
                results += Result(pkg, false, "Connection lost, batch stopped")
                break
            }
            results += unfreeze(context, pkg)
            onProgress(i + 1, list.size)
        }
        return results
    }

    /** Syncs the store with `pm list packages -d` (user-disabled apps). Suspended apps are checked per package. */
    suspend fun reconcile(context: Context) = withContext(Dispatchers.IO) {
        val (code, out, _) = ShizukuProcessHelper.runCommandDetailed("pm list packages -d")
        if (code != 0) return@withContext
        val disabled = FreezerCommands.parseDisabledList(out)
        val stored = FreezerStore.load().frozen
        FreezerStore.reconcile(stored.filter { it.pkg in disabled || isFrozen(context, it.pkg) }.map { it.pkg }.toSet())
    }
}
