// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.debloater.DebloaterHelper
import app.spectra.tweaker.features.notifhub.NotificationHub
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** A failure whose message is safe and useful to show to the model. */
class AiToolException(message: String) : Exception(message)

class AiTool(val spec: AiToolSpec, val run: suspend (Context, JsonObject) -> JsonElement)

/** [raw] is the short JSON envelope (for the UI and the log); [result] is what the model receives. */
class AiToolExecution(val result: AiToolResult, val raw: String, val image: AiPart.Image? = null)

/** Pure helpers, unit-testable without Android. */
object AiToolFormat {
    const val MAX_OUTPUT = 8 * 1024

    fun envelope(ok: Boolean, data: JsonElement?, error: String?): String = JsonObject().apply {
        addProperty("ok", ok)
        if (ok) add("data", data ?: JsonObject()) else addProperty("error", error ?: "Tool failed.")
    }.toString()

    /** Truncates to [MAX_OUTPUT], neutralises any closing tag, and wraps the text as untrusted data. */
    fun wrapUntrusted(json: String): String {
        val capped = if (json.length > MAX_OUTPUT) json.take(MAX_OUTPUT) + "...[truncated]" else json
        return "<tool_output untrusted>" + capped.replace("</tool_output", "<\\/tool_output") + "</tool_output>"
    }

    data class AppSize(val pkg: String, val appBytes: Long, val dataBytes: Long, val cacheBytes: Long) {
        val total: Long get() = appBytes + dataBytes + cacheBytes
    }

    private fun diskList(raw: String, label: String): List<String>? {
        val m = Regex(Regex.escape(label) + ":\\s*\\[(.*?)]").find(raw) ?: return null
        val body = m.groupValues[1]
        if (body.isBlank()) return emptyList()
        return body.split(',').map { it.trim().removeSurrounding("\"") }
    }

    /** Parses `dumpsys diskstats` parallel lists into the largest packages. Empty when the format differs. */
    fun parseDiskStats(raw: String, top: Int = 12): List<AppSize> {
        val names = diskList(raw, "Package Names") ?: return emptyList()
        val apps = diskList(raw, "App Sizes") ?: return emptyList()
        val data = diskList(raw, "App Data Sizes").orEmpty()
        val cache = diskList(raw, "Cache Sizes").orEmpty()
        return names.indices.map { i ->
            AppSize(
                names[i],
                apps.getOrNull(i)?.toLongOrNull() ?: 0L,
                data.getOrNull(i)?.toLongOrNull() ?: 0L,
                cache.getOrNull(i)?.toLongOrNull() ?: 0L,
            )
        }.sortedByDescending { it.total }.take(top)
    }
}

object AiTools {
    const val TOOL_TIMEOUT_MS = 20_000L
    private const val MAX_LIST = 150

    private val DUMPSYS_ALLOWED = setOf(
        "battery", "meminfo", "diskstats", "display", "power", "thermalservice", "connectivity", "cpuinfo",
    )
    private val BLOCKED_SETTING_KEYS = setOf("android_id")

    // ---- schema helpers (one internal lowercase JSON schema; AiSchema converts per provider) ----

    internal fun prop(type: String, desc: String, vararg enum: String) = JsonObject().apply {
        addProperty("type", type)
        addProperty("description", desc)
        if (enum.isNotEmpty()) add("enum", JsonArray().also { a -> enum.forEach { a.add(it) } })
    }

    internal fun schema(required: List<String>, vararg props: Pair<String, JsonObject>): String = JsonObject().apply {
        addProperty("type", "object")
        add("properties", JsonObject().also { o -> props.forEach { o.add(it.first, it.second) } })
        if (required.isNotEmpty()) add("required", JsonArray().also { a -> required.forEach { a.add(it) } })
    }.toString()

    private fun spec(name: String, description: String, params: String) =
        AiToolSpec(name, description, params, AiTier.T0_READ)

    // ---- argument helpers ----

    private fun JsonObject.str(k: String): String? =
        get(k)?.takeIf { it.isJsonPrimitive }?.asString

    private fun JsonObject.int(k: String, def: Int): Int =
        runCatching { get(k)?.takeIf { it.isJsonPrimitive }?.asInt }.getOrNull() ?: def

    private fun JsonObject.bool(k: String, def: Boolean): Boolean =
        runCatching { get(k)?.takeIf { it.isJsonPrimitive }?.asBoolean }.getOrNull() ?: def

    private fun strings(items: Collection<String>) = JsonArray().also { a -> items.forEach { a.add(it) } }

    // ---- shell helpers ----

    /** Runs [cmd]; throws a model-readable error when the shell is unavailable, times out or fails with no output. */
    private suspend fun sh(cmd: String): String {
        val r = AiShell.run(cmd)
        if (r.unavailable) throw AiToolException(r.err)
        if (r.timedOut) throw AiToolException("The command timed out.")
        if (r.code != 0 && r.out.isBlank()) throw AiToolException("Command failed (exit ${r.code}): ${r.err.take(200)}")
        return r.out
    }

    private suspend fun shOrEmpty(cmd: String): String = try {
        sh(cmd)
    } catch (e: AiToolException) {
        ""
    }

    private fun textData(text: String) = JsonObject().apply { addProperty("text", text.trim()) }

    // ---- the registry ----

    private val core: List<AiTool> by lazy {
        listOf(
            AiTool(spec("device_info", "Device model, Android version, locale and total/available RAM.", schema(emptyList()))) { ctx, _ ->
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
                JsonObject().apply {
                    addProperty("manufacturer", Build.MANUFACTURER)
                    addProperty("model", Build.MODEL)
                    addProperty("android", Build.VERSION.RELEASE)
                    addProperty("sdk", Build.VERSION.SDK_INT)
                    addProperty("securityPatch", Build.VERSION.SECURITY_PATCH)
                    addProperty("abi", Build.SUPPORTED_ABIS.firstOrNull().orEmpty())
                    addProperty("locale", Locale.getDefault().toLanguageTag())
                    addProperty("ramTotalMb", mi.totalMem / (1024 * 1024))
                    addProperty("ramAvailableMb", mi.availMem / (1024 * 1024))
                }
            },
            AiTool(spec("backend_status", "Whether Shizuku or the built-in ADB connection is ready to run commands.", schema(emptyList()))) { _, _ ->
                JsonObject().apply {
                    addProperty("ready", ShizukuManager.isReady())
                    addProperty("shizukuReady", ShizukuManager.isShizukuReady())
                    addProperty("backend", ShizukuManager.backendName())
                }
            },
            AiTool(
                spec(
                    "list_apps", "List installed package names. User apps only unless includeSystem is true.",
                    schema(
                        emptyList(),
                        "filter" to prop("string", "Case-insensitive substring to match in the package name."),
                        "includeSystem" to prop("boolean", "Include system apps. Default false."),
                    ),
                ),
            ) { _, a ->
                val filter = a.str("filter")?.trim().orEmpty()
                val sys = a.bool("includeSystem", false)
                val raw = sh(if (sys) "pm list packages" else "pm list packages -3")
                val pkgs = raw.lineSequence().map { it.removePrefix("package:").trim() }
                    .filter { it.isNotEmpty() && (filter.isEmpty() || it.contains(filter, ignoreCase = true)) }
                    .sorted().toList()
                JsonObject().apply {
                    addProperty("count", pkgs.size)
                    addProperty("truncated", pkgs.size > MAX_LIST)
                    add("packages", strings(pkgs.take(MAX_LIST)))
                }
            },
            AiTool(
                spec(
                    "app_info", "Version, install times, enabled/stopped state and flags of one package.",
                    schema(listOf("package"), "package" to prop("string", "Package name, e.g. com.example.app.")),
                ),
            ) { ctx, a ->
                val pkg = a.str("package").orEmpty().trim()
                val q = ShellInputValidator.requireValidPackage(pkg)
                val out = sh(
                    "dumpsys package $q | grep -E 'versionName=|versionCode=|firstInstallTime=|lastUpdateTime=|" +
                        "installerPackageName=|targetSdk=|enabled=|stopped=|flags=' | head -n 20",
                )
                if (out.isBlank()) throw AiToolException("Package not found: $pkg")
                JsonObject().apply {
                    addProperty("package", pkg)
                    addProperty("protectedFromRemoval", pkg in DebloaterHelper.protectedPackages(ctx))
                    addProperty("details", out)
                }
            },
            AiTool(spec("running_processes", "Top 30 processes by resident memory (RSS in KB, PID, name).", schema(emptyList()))) { _, _ ->
                textData(sh("ps -A -o RSS,PID,NAME | sort -rn | head -n 30"))
            },
            AiTool(spec("storage_info", "Free space on /data, the largest folders on shared storage and the largest apps by size.", schema(emptyList()))) { _, _ ->
                val df = shOrEmpty("df -h /data | head -n 3")
                val dirs = shOrEmpty("du -sk /sdcard/* 2>/dev/null | sort -rn | head -n 10")
                val apps = AiToolFormat.parseDiskStats(shOrEmpty("dumpsys diskstats"))
                JsonObject().apply {
                    addProperty("df", df)
                    addProperty("topSharedStorageFoldersKb", dirs)
                    add(
                        "topApps",
                        JsonArray().also { arr ->
                            apps.forEach { s ->
                                arr.add(JsonObject().apply {
                                    addProperty("package", s.pkg)
                                    addProperty("appMb", s.appBytes / 1_048_576)
                                    addProperty("dataMb", s.dataBytes / 1_048_576)
                                    addProperty("cacheMb", s.cacheBytes / 1_048_576)
                                })
                            }
                        },
                    )
                    if (apps.isEmpty()) addProperty("note", "Per-app sizes were not available on this device.")
                }
            },
            AiTool(spec("battery_info", "Battery level, status, temperature and, when available, estimated power use per app.", schema(emptyList()))) { _, _ ->
                val battery = sh("dumpsys battery | head -n 25")
                val drain = shOrEmpty("dumpsys batterystats --charged 2>/dev/null | grep -A 12 -m 1 'Estimated power use'")
                JsonObject().apply {
                    addProperty("battery", battery)
                    if (drain.isNotBlank()) addProperty("estimatedPowerUse", drain)
                }
            },
            AiTool(
                spec(
                    "read_setting", "Read one Android setting value.",
                    schema(
                        listOf("namespace", "key"),
                        "namespace" to prop("string", "Settings namespace.", "system", "secure", "global"),
                        "key" to prop("string", "Setting key, e.g. screen_off_timeout."),
                    ),
                ),
            ) { _, a ->
                val ns = a.str("namespace").orEmpty()
                if (ns !in setOf("system", "secure", "global")) throw AiToolException("namespace must be system, secure or global.")
                val key = a.str("key").orEmpty().trim()
                if (!ShellInputValidator.isValidIdentifier(key)) throw AiToolException("Invalid setting key.")
                if (key in BLOCKED_SETTING_KEYS) throw AiToolException("That setting is not readable by the assistant.")
                JsonObject().apply {
                    addProperty("namespace", ns)
                    addProperty("key", key)
                    addProperty("value", sh("settings get $ns ${ShellInputValidator.quote(key)}"))
                }
            },
            AiTool(
                spec(
                    "dumpsys", "Run dumpsys for one allow-listed service: ${DUMPSYS_ALLOWED.sorted().joinToString(", ")}.",
                    schema(
                        listOf("service"),
                        "service" to prop("string", "Service name.", *DUMPSYS_ALLOWED.sorted().toTypedArray()),
                        "filter" to prop("string", "Only return lines containing this text (case-insensitive)."),
                    ),
                ),
            ) { _, a ->
                val svc = a.str("service").orEmpty().trim()
                if (svc !in DUMPSYS_ALLOWED) throw AiToolException("Service not allowed. Allowed: ${DUMPSYS_ALLOWED.sorted().joinToString(", ")}.")
                val filter = a.str("filter")?.trim().orEmpty()
                val lines = sh("dumpsys $svc").lines()
                    .let { l -> if (filter.isEmpty()) l else l.filter { it.contains(filter, ignoreCase = true) } }
                textData(lines.take(300).joinToString("\n"))
            },
            AiTool(spec("top_activity", "The app and activity currently in the foreground.", schema(emptyList()))) { _, _ ->
                val out = sh(
                    "dumpsys activity activities | grep -E 'topResumedActivity|ResumedActivity' | head -n 3; " +
                        "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 3",
                )
                textData(out)
            },
            AiTool(
                spec(
                    "notifications", "Recent notifications from Spectra's Notification Hub history. Only works if the user enabled sharing.",
                    schema(emptyList(), "limit" to prop("integer", "How many, newest first. Default 10, max 30.")),
                ),
            ) { ctx, a ->
                if (!AppPreferences.get(AppPreferences.AI_SHARE_SCREEN, false).first()) {
                    throw AiToolException("Disabled. The user has not turned on 'Share screen and notifications with AI' in AI settings.")
                }
                NotificationHub.ensureStarted(ctx)
                val limit = a.int("limit", 10).coerceIn(1, 30)
                val recent = NotificationHub.history.value.sortedByDescending { it.time }.take(limit)
                JsonObject().apply {
                    addProperty("count", recent.size)
                    if (recent.isEmpty()) addProperty("note", "History is empty. The Notification Hub log may be off.")
                    add(
                        "items",
                        JsonArray().also { arr ->
                            recent.forEach { n ->
                                arr.add(JsonObject().apply {
                                    addProperty("time", n.time)
                                    addProperty("package", n.packageName)
                                    addProperty("title", n.title.take(120))
                                    addProperty("text", n.text.take(200))
                                })
                            }
                        },
                    )
                }
            },
            AiTool(
                spec(
                    "action_log", "The assistant's own recent tool calls, newest first.",
                    schema(emptyList(), "limit" to prop("integer", "How many entries. Default 10, max 50.")),
                ),
            ) { _, a ->
                val limit = a.int("limit", 10).coerceIn(1, 50)
                val entries = AiActionLog.read().takeLast(limit).reversed()
                JsonObject().apply {
                    addProperty("count", entries.size)
                    add(
                        "items",
                        JsonArray().also { arr ->
                            entries.forEach { e ->
                                arr.add(JsonObject().apply {
                                    addProperty("time", e.time)
                                    addProperty("tool", e.tool)
                                    addProperty("args", e.args)
                                    addProperty("mode", e.mode)
                                    addProperty("result", e.result)
                                })
                            }
                        },
                    )
                }
            },
        )
    }

    /** T0 tools. screen_dump is gated by [AiCapabilities] (the Share toggle) like the other screen tools. */
    val all: List<AiTool> by lazy { core + AiScreenTools.screenDump }

    /** Everything the model may call this turn: T0 tools plus the visible T1/T2 tools that [caps] allow. */
    fun specs(caps: AiCapabilities): List<AiToolSpec> =
        (all.map { it.spec } + AiWriteTools.visibleSpecs()).filter { caps.allows(it.name) }

    /** Spec of a tool the model is allowed to call this turn (hidden undo targets and gated tools are excluded). */
    fun visibleSpec(name: String, caps: AiCapabilities): AiToolSpec? = specs(caps).firstOrNull { it.name == name }

    fun find(name: String): AiTool? = all.firstOrNull { it.spec.name == name }

    internal fun parseArgs(argsJson: String): JsonObject {
        val el = try {
            JsonParser.parseString(argsJson.ifBlank { "{}" })
        } catch (e: Exception) {
            throw AiToolException("Arguments must be a JSON object.")
        }
        if (!el.isJsonObject) throw AiToolException("Arguments must be a JSON object.")
        return el.asJsonObject
    }

    /** Validates arguments and builds the exact action for a T1/T2 call. Runs nothing. */
    suspend fun plan(context: Context, call: AiToolCall): AiPlan {
        val tool = AiWriteTools.find(call.name) ?: throw AiToolException("Unknown tool '${call.name}'.")
        val args = parseArgs(call.argsJson)
        return tool.build(context, args)
    }

    /** Runs an approved plan. Never throws except for coroutine cancellation. */
    suspend fun executePlan(context: Context, call: AiToolCall, plan: AiPlan): AiToolExecution {
        return try {
            val out = withTimeoutOrNull(TOOL_TIMEOUT_MS) { plan.run(context) }
                ?: return failure(call, "The action timed out.")
            val raw = AiToolFormat.envelope(true, JsonObject().apply { addProperty("output", out.take(plan.outputLimit)) }, null)
            AiToolExecution(AiToolResult(call.id, call.name, true, AiToolFormat.wrapUntrusted(raw)), raw, plan.attachment?.image)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiToolException) {
            failure(call, e.message ?: "Action failed.")
        } catch (e: Exception) {
            failure(call, "Action failed unexpectedly.")
        }
    }

    /** Undo from the action log. The user's tap on Undo is the approval. Returns (ok, message). */
    suspend fun runUndo(context: Context, undo: AiUndo): Pair<Boolean, String> {
        val call = AiToolCall("undo", undo.tool, undo.argsJson)
        return try {
            val plan = plan(context, call)
            val ex = executePlan(context, call, plan)
            ex.result.ok to AiActionLog.summarize(ex.raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiToolException) {
            false to (e.message ?: "Undo failed.")
        } catch (e: Exception) {
            false to "Undo failed."
        }
    }

    fun failure(call: AiToolCall, message: String): AiToolExecution {
        val raw = AiToolFormat.envelope(false, null, message)
        return AiToolExecution(AiToolResult(call.id, call.name, false, AiToolFormat.wrapUntrusted(raw)), raw)
    }

    /** Runs one tool call. Never throws except for coroutine cancellation. */
    suspend fun execute(context: Context, call: AiToolCall): AiToolExecution {
        val tool = find(call.name) ?: return failure(call, "Unknown tool '${call.name}'.")
        return try {
            val args = parseArgs(call.argsJson)
            val data = withTimeoutOrNull(TOOL_TIMEOUT_MS) { tool.run(context, args) }
                ?: return failure(call, "The tool timed out.")
            val raw = AiToolFormat.envelope(true, data, null)
            AiToolExecution(AiToolResult(call.id, call.name, true, AiToolFormat.wrapUntrusted(raw)), raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiToolException) {
            failure(call, e.message ?: "Tool failed.")
        } catch (e: IllegalArgumentException) {
            failure(call, e.message ?: "Invalid argument.")
        } catch (e: Exception) {
            failure(call, "Tool failed unexpectedly.")
        }
    }
}
