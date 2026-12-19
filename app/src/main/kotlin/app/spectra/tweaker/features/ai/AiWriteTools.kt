// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.app.NotificationManager
import android.content.Context
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import app.spectra.tweaker.features.cache.CacheCleanerHelper
import app.spectra.tweaker.features.debloater.DebloaterHelper
import app.spectra.tweaker.features.temppermissions.TempPermissions
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.utils.FlashlightUtil
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a T1/T2 call will do, built and validated BEFORE anything runs. [display] is shown on the confirm card. */
class AiPlan(
    val display: String,
    val undo: AiUndo? = null,
    /** Set by tools that hand an image back to the model (screenshot). Filled in while [run] executes. */
    val attachment: AiAttachment? = null,
    /** Max characters of [run]'s result kept for the model and the log. */
    val outputLimit: Int = 2000,
    val run: suspend (Context) -> String,
)

class AiAttachment {
    @Volatile
    var image: AiPart.Image? = null
}

/** Inverse action, stored in the action log as a tool name plus arguments. */
data class AiUndo(val tool: String, val argsJson: String) {
    fun toLogJson(): String = JsonObject().also {
        it.addProperty("tool", tool)
        it.add("args", JsonParser.parseString(argsJson))
    }.toString()
}

/** [hidden] tools exist only as undo targets; the model is never told about them and cannot call them. */
class AiWriteTool(val spec: AiToolSpec, val hidden: Boolean = false, val build: suspend (Context, JsonObject) -> AiPlan)

object AiWriteTools {
    private fun prop(type: String, desc: String, vararg enum: String) = AiTools.prop(type, desc, *enum)
    private fun schema(required: List<String>, vararg props: Pair<String, JsonObject>) = AiTools.schema(required, *props)

    private fun JsonObject.str(k: String): String? = get(k)?.takeIf { it.isJsonPrimitive }?.asString
    private fun JsonObject.int(k: String, def: Int): Int =
        runCatching { get(k)?.takeIf { it.isJsonPrimitive }?.asInt }.getOrNull() ?: def
    private fun JsonObject.bool(k: String, def: Boolean): Boolean =
        runCatching { get(k)?.takeIf { it.isJsonPrimitive }?.asBoolean }.getOrNull() ?: def

    private fun undo(tool: String, vararg kv: Pair<String, Any>) =
        AiUndo(tool, JsonObject().also { o -> kv.forEach { (k, v) -> when (v) { is Boolean -> o.addProperty(k, v); is Number -> o.addProperty(k, v); else -> o.addProperty(k, v.toString()) } } }.toString())

    private val PKG_ARG = "package" to prop("string", "Package name, e.g. com.example.app.")

    private fun pkgOf(a: JsonObject): String {
        val pkg = a.str("package").orEmpty().trim()
        ShellInputValidator.requireValidPackage(pkg)
        return pkg
    }

    private fun q(pkg: String) = ShellInputValidator.quote(pkg)

    private fun notProtected(ctx: Context, pkg: String) {
        if (pkg in DebloaterHelper.protectedPackages(ctx)) throw AiToolException("$pkg is protected (system core, Spectra, Shizuku, launcher or keyboard).")
    }

    private fun looksFailed(text: String) =
        text.contains("Failure") || text.contains("Error:") || text.contains("Exception") || text.contains("Unknown command")

    private fun shellPlan(cmds: List<String>, undo: AiUndo? = null) = AiPlan(cmds.joinToString("\n"), undo) { _ ->
        val sb = StringBuilder()
        for (c in cmds) {
            val r = AiShell.run(c)
            if (r.unavailable) throw AiToolException(r.err)
            if (r.timedOut) throw AiToolException("The command timed out.")
            val text = r.out.ifBlank { r.err }
            if (r.code != 0 || looksFailed(text)) throw AiToolException("Failed (exit ${r.code}): ${text.take(300)}")
            if (text.isNotBlank()) sb.appendLine(text)
        }
        sb.toString().trim().ifEmpty { "done" }
    }

    private suspend fun readSetting(ns: String, key: String): String =
        AiShell.run("settings get $ns ${ShellInputValidator.quote(key)}").out

    private fun t1(name: String, desc: String, params: String) = AiToolSpec(name, desc, params, AiTier.T1_REVERSIBLE)
    private fun t2(name: String, desc: String, params: String) = AiToolSpec(name, desc, params, AiTier.T2_DESTRUCTIVE)

    private fun settingCmds(ns: String, key: String, value: String?) =
        if (value == null) "settings delete $ns ${q(key)}" else "settings put $ns ${q(key)} ${q(value)}"

    private val core: List<AiWriteTool> by lazy {
        listOf(
            // ---------------- T1 reversible ----------------
            AiWriteTool(
                t1(
                    "write_setting", "Write one Android setting. The previous value is saved so the user can undo it.",
                    schema(
                        listOf("namespace", "key", "value"),
                        "namespace" to prop("string", "Settings namespace.", "system", "secure", "global"),
                        "key" to prop("string", "Setting key."),
                        "value" to prop("string", "New value."),
                    ),
                ),
            ) { _, a ->
                val ns = a.str("namespace").orEmpty()
                if (ns !in setOf("system", "secure", "global")) throw AiToolException("namespace must be system, secure or global.")
                val key = a.str("key").orEmpty().trim()
                if (!ShellInputValidator.isValidIdentifier(key)) throw AiToolException("Invalid setting key.")
                if (AiRisk.isBlockedSetting(key)) throw AiToolException("Writing '$key' is not allowed.")
                val value = a.str("value").orEmpty()
                if (!AiRisk.isValidSettingValue(value)) throw AiToolException("Invalid value.")
                val old = readSetting(ns, key).trim()
                val back = if (old == "null" || old.isEmpty()) undo("restore_setting", "namespace" to ns, "key" to key, "delete" to true)
                else undo("restore_setting", "namespace" to ns, "key" to key, "value" to old)
                shellPlan(listOf(settingCmds(ns, key, value)), back)
            },
            AiWriteTool(t1("restore_setting", "Undo target.", schema(emptyList())), hidden = true) { _, a ->
                val ns = a.str("namespace").orEmpty()
                val key = a.str("key").orEmpty()
                if (ns !in setOf("system", "secure", "global") || !ShellInputValidator.isValidIdentifier(key) || AiRisk.isBlockedSetting(key)) {
                    throw AiToolException("Cannot restore this setting.")
                }
                val value = if (a.bool("delete", false)) null else a.str("value").orEmpty()
                if (value != null && !AiRisk.isValidSettingValue(value)) throw AiToolException("Invalid value.")
                shellPlan(listOf(settingCmds(ns, key, value)))
            },
            AiWriteTool(
                t1("torch", "Turn the flashlight on or off.", schema(listOf("on"), "on" to prop("boolean", "true = on."))),
            ) { _, a ->
                val on = a.bool("on", false)
                AiPlan("CameraManager.setTorchMode(${if (on) "on" else "off"})", undo("torch", "on" to !on)) { ctx ->
                    val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                    val id = FlashlightUtil.getTorchCameraId(ctx) ?: throw AiToolException("No flashlight found.")
                    cm.setTorchMode(id, on)
                    "torch ${if (on) "on" else "off"}"
                }
            },
            AiWriteTool(
                t1("dnd", "Turn Do Not Disturb on or off.", schema(listOf("on"), "on" to prop("boolean", "true = on."))),
            ) { ctx, a ->
                val on = a.bool("on", false)
                val nm = ctx.getSystemService(NotificationManager::class.java)
                    ?: throw AiToolException("Notification service unavailable.")
                if (!nm.isNotificationPolicyAccessGranted) throw AiToolException("Do Not Disturb access is not granted to Spectra.")
                val wasOn = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                AiPlan("NotificationManager.setInterruptionFilter(${if (on) "NONE" else "ALL"})", undo("dnd", "on" to wasOn)) { c ->
                    val m = c.getSystemService(NotificationManager::class.java) ?: throw AiToolException("Notification service unavailable.")
                    m.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_NONE else NotificationManager.INTERRUPTION_FILTER_ALL)
                    "Do Not Disturb ${if (on) "on" else "off"}"
                }
            },
            AiWriteTool(
                t1(
                    "ringer", "Set the ringer mode.",
                    schema(listOf("mode"), "mode" to prop("string", "Ringer mode.", "normal", "vibrate", "silent")),
                ),
            ) { ctx, a ->
                val modes = mapOf("normal" to AudioManager.RINGER_MODE_NORMAL, "vibrate" to AudioManager.RINGER_MODE_VIBRATE, "silent" to AudioManager.RINGER_MODE_SILENT)
                val name = a.str("mode").orEmpty()
                val target = modes[name] ?: throw AiToolException("mode must be normal, vibrate or silent.")
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val prev = modes.entries.firstOrNull { it.value == am.ringerMode }?.key ?: "normal"
                AiPlan("AudioManager.setRingerMode($name)", undo("ringer", "mode" to prev)) { c ->
                    (c.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode = target
                    "ringer $name"
                }
            },
            AiWriteTool(
                t1("media_volume", "Set the media volume as a percentage.", schema(listOf("percent"), "percent" to prop("integer", "0 to 100."))),
            ) { ctx, a ->
                val pct = a.int("percent", -1)
                if (pct !in 0..100) throw AiToolException("percent must be 0 to 100.")
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val prev = am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
                AiPlan("AudioManager.setStreamVolume(MUSIC, $pct%)", undo("media_volume", "percent" to prev)) { c ->
                    val m = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    m.setStreamVolume(AudioManager.STREAM_MUSIC, max * pct / 100, 0)
                    "media volume $pct%"
                }
            },
            AiWriteTool(t1("launch_app", "Open an app by package name.", schema(listOf("package"), PKG_ARG))) { ctx, a ->
                val pkg = pkgOf(a)
                val launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
                if (launch == null) {
                    AiPlan("Cannot open $pkg (no launcher activity)", null) { _ ->
                        throw AiToolException("No launcher activity for $pkg")
                    }
                } else {
                    launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    AiPlan("Open $pkg", null) { _ ->
                        ctx.startActivity(launch)
                        "opened $pkg"
                    }
                }
            },
            AiWriteTool(
                t1(
                    "launch_activity", "Start a specific activity.",
                    schema(listOf("component"), "component" to prop("string", "package/class, e.g. com.android.settings/.Settings")),
                ),
            ) { _, a ->
                val c = a.str("component").orEmpty().trim()
                if (!Regex("^[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+$").matches(c)) throw AiToolException("component must look like package/Class.")
                shellPlan(listOf("am start -n ${ShellInputValidator.quote(c)}"))
            },
            AiWriteTool(t1("freeze_app", "Disable an app for the user (reversible).", schema(listOf("package"), PKG_ARG))) { ctx, a ->
                val pkg = pkgOf(a); notProtected(ctx, pkg)
                shellPlan(listOf("pm disable-user --user 0 ${q(pkg)}"), undo("unfreeze_app", "package" to pkg))
            },
            AiWriteTool(t1("unfreeze_app", "Re-enable a disabled app.", schema(listOf("package"), PKG_ARG))) { _, a ->
                val pkg = pkgOf(a)
                shellPlan(listOf("pm enable ${q(pkg)}"), undo("freeze_app", "package" to pkg))
            },
            AiWriteTool(t1("force_stop", "Force-stop an app.", schema(listOf("package"), PKG_ARG))) { ctx, a ->
                val pkg = pkgOf(a); notProtected(ctx, pkg)
                shellPlan(listOf("am force-stop ${q(pkg)}"))
            },
            AiWriteTool(t1("clear_cache", "Clear one app's cache (Android 13+).", schema(listOf("package"), PKG_ARG))) { _, a ->
                val pkg = pkgOf(a)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) throw AiToolException("Per-app cache clearing needs Android 13+.")
                AiPlan("pm clear --cache-only --user 0 ${q(pkg)}") { _ ->
                    val (ok, msg) = withContext(Dispatchers.IO) { CacheCleanerHelper.clearCacheForPackage(pkg) }
                    if (!ok) throw AiToolException("Failed: ${msg.take(300)}")
                    msg.ifBlank { "cache cleared" }
                }
            },
            AiWriteTool(
                t1(
                    "grant_temp_permission", "Grant a runtime permission that Spectra takes back automatically.",
                    schema(
                        listOf("package", "permission"),
                        PKG_ARG,
                        "permission" to prop("string", "Full permission name, e.g. android.permission.CAMERA."),
                        "minutes" to prop("integer", "Minutes before it is revoked, 1 to 60. Default 10."),
                    ),
                ),
            ) { ctx, a ->
                val pkg = pkgOf(a)
                val perm = a.str("permission").orEmpty().trim()
                val minutes = a.int("minutes", 10).coerceIn(1, 60)
                if (perm !in TempPermissions.grantablePermissions(ctx, pkg)) throw AiToolException("$perm is not a grantable permission for $pkg right now.")
                AiPlan(
                    "pm grant ${q(pkg)} ${q(perm)}   (revoked automatically after $minutes min)",
                    undo("revoke_permission", "package" to pkg, "permission" to perm),
                ) { c ->
                    if (!TempPermissions.grant(c, pkg, pkg, perm, minutes)) throw AiToolException("The grant failed.")
                    "granted for $minutes min"
                }
            },
            AiWriteTool(t1("revoke_permission", "Undo target.", schema(emptyList())), hidden = true) { _, a ->
                val pkg = pkgOf(a)
                val perm = a.str("permission").orEmpty().trim()
                if (!Regex("^[A-Za-z0-9_.]+$").matches(perm)) throw AiToolException("Invalid permission.")
                shellPlan(listOf("pm revoke ${q(pkg)} ${q(perm)}"))
            },
            AiWriteTool(
                t1(
                    "set_app_background", "Allow or restrict an app running in the background.",
                    schema(listOf("package", "allow"), PKG_ARG, "allow" to prop("boolean", "true = allow, false = restrict.")),
                ),
            ) { ctx, a ->
                val pkg = pkgOf(a)
                val allow = a.bool("allow", true)
                if (!allow) notProtected(ctx, pkg)
                val m = if (allow) "allow" else "ignore"
                shellPlan(
                    listOf("cmd appops set ${q(pkg)} RUN_IN_BACKGROUND $m", "cmd appops set ${q(pkg)} RUN_ANY_IN_BACKGROUND $m"),
                    undo("set_app_background", "package" to pkg, "allow" to !allow),
                )
            },
            AiWriteTool(
                t1(
                    "set_doze_exempt", "Add or remove an app from the battery-optimization allow list.",
                    schema(listOf("package", "exempt"), PKG_ARG, "exempt" to prop("boolean", "true = exempt from Doze.")),
                ),
            ) { _, a ->
                val pkg = pkgOf(a)
                val ex = a.bool("exempt", true)
                shellPlan(listOf("cmd deviceidle whitelist ${if (ex) "+" else "-"}${q(pkg)}"), undo("set_doze_exempt", "package" to pkg, "exempt" to !ex))
            },
            // ---------------- T2 destructive ----------------
            AiWriteTool(t2("uninstall_for_user", "Uninstall an app for the current user (keeps its data).", schema(listOf("package"), PKG_ARG))) { ctx, a ->
                val pkg = pkgOf(a); notProtected(ctx, pkg)
                shellPlan(listOf("pm uninstall -k --user 0 ${q(pkg)}"), undo("reinstall_for_user", "package" to pkg))
            },
            AiWriteTool(t1("reinstall_for_user", "Undo target.", schema(emptyList())), hidden = true) { _, a ->
                shellPlan(listOf("cmd package install-existing --user 0 ${q(pkgOf(a))}"))
            },
            AiWriteTool(t2("clear_app_data", "Erase all data of an app. Cannot be undone.", schema(listOf("package"), PKG_ARG))) { ctx, a ->
                val pkg = pkgOf(a); notProtected(ctx, pkg)
                shellPlan(listOf("pm clear --user 0 ${q(pkg)}"))
            },
            AiWriteTool(t2("reboot", "Reboot the device normally.", schema(emptyList()))) { _, _ ->
                shellPlan(listOf("svc power reboot"))
            },
            AiWriteTool(
                t2(
                    "delete_path", "Delete a file or folder on shared storage (/sdcard). Cannot be undone.",
                    schema(listOf("path"), "path" to prop("string", "Absolute path below /sdcard, at least two levels deep.")),
                ),
            ) { _, a ->
                val p = AiRisk.cleanStoragePath(a.str("path").orEmpty()) ?: throw AiToolException("Path not allowed. It must be below /sdcard and at least two levels deep.")
                shellPlan(listOf("rm -rf -- ${ShellInputValidator.quote(p)}"))
            },
            AiWriteTool(
                t2(
                    "install_apk", "Install an APK file from shared storage.",
                    schema(listOf("path"), "path" to prop("string", "Absolute path of a .apk below /sdcard.")),
                ),
            ) { _, a ->
                val p = AiRisk.cleanStoragePath(a.str("path").orEmpty())
                if (p == null || !p.endsWith(".apk", ignoreCase = true)) throw AiToolException("Path must be a .apk below /sdcard.")
                shellPlan(listOf("pm install -r ${ShellInputValidator.quote(p)}"))
            },
            AiWriteTool(
                t2(
                    "set_private_dns", "Change the Private DNS setting.",
                    schema(
                        listOf("mode"),
                        "mode" to prop("string", "DNS mode.", "off", "opportunistic", "hostname"),
                        "hostname" to prop("string", "Required for mode=hostname."),
                    ),
                ),
            ) { _, a ->
                val mode = a.str("mode").orEmpty()
                if (mode !in setOf("off", "opportunistic", "hostname")) throw AiToolException("mode must be off, opportunistic or hostname.")
                val cmds = mutableListOf("settings put global private_dns_mode ${q(mode)}")
                if (mode == "hostname") {
                    val host = a.str("hostname").orEmpty().trim()
                    cmds += "settings put global private_dns_specifier ${ShellInputValidator.requireValidHostname(host)}"
                }
                val oldMode = readSetting("global", "private_dns_mode").trim()
                val oldSpec = readSetting("global", "private_dns_specifier").trim()
                shellPlan(
                    cmds,
                    undo("restore_private_dns", "mode" to oldMode.ifEmpty { "null" }, "hostname" to oldSpec.ifEmpty { "null" }),
                )
            },
            AiWriteTool(t1("restore_private_dns", "Undo target.", schema(emptyList())), hidden = true) { _, a ->
                val mode = a.str("mode").orEmpty()
                val host = a.str("hostname").orEmpty()
                if (mode !in setOf("off", "opportunistic", "hostname", "null")) throw AiToolException("Invalid mode.")
                val cmds = mutableListOf<String>()
                cmds += if (mode == "null") "settings delete global private_dns_mode" else "settings put global private_dns_mode ${q(mode)}"
                cmds += if (host == "null" || host.isEmpty()) "settings delete global private_dns_specifier"
                else "settings put global private_dns_specifier ${ShellInputValidator.requireValidHostname(host)}"
                shellPlan(cmds)
            },
        )
    }

    /** Core T1/T2 tools plus run_shell, input and screenshot (those three are gated by [AiCapabilities]). */
    val all: List<AiWriteTool> by lazy { core + AiScreenTools.writeTools }

    fun find(name: String): AiWriteTool? = all.firstOrNull { it.spec.name == name }

    fun visibleSpecs(): List<AiToolSpec> = all.filterNot { it.hidden }.map { it.spec }

    fun parseUndo(json: String): AiUndo? = try {
        val o = JsonParser.parseString(json).asJsonObject
        AiUndo(o.get("tool").asString, o.get("args")?.toString() ?: "{}")
    } catch (e: Exception) {
        null
    }
}
