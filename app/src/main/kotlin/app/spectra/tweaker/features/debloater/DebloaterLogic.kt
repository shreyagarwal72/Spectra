// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import app.spectra.tweaker.shizuku.ShellInputValidator
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

/**
 * Pure debloater logic: filtering, dependency checks, UAD/backup parsing and the batch history.
 * No Android dependencies, so all of it is unit-tested on the JVM. JSON is read through Gson's tree
 * API instead of reflection, so it keeps working with R8 and with null/missing fields.
 */
object DebloaterLogic {

    fun applyFilters(items: List<PackageEntry>, f: FilterState): List<PackageEntry> {
        val q = f.query.trim()
        return items.filter { item ->
            val tierOk = f.tier == null || item.tier == f.tier
            val stateOk = when (f.state) {
                StateFilter.ANY -> true
                StateFilter.ENABLED -> item.installed && !item.disabled
                StateFilter.DISABLED -> item.installed && item.disabled
                StateFilter.REMOVED -> !item.installed
            }
            val listOk = f.listName == null || item.listCategory.equals(f.listName, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                item.label.contains(q, ignoreCase = true) ||
                item.packageName.contains(q, ignoreCase = true)
            tierOk && stateOk && listOk && queryOk
        }
    }

    /** Installed apps first, then by tier (safest first), then by name. */
    fun sortEntries(items: List<PackageEntry>): List<PackageEntry> =
        items.sortedWith(
            compareBy<PackageEntry>({ !it.installed }, { it.tier.ordinal }, { it.label.lowercase() }, { it.packageName }),
        )

    fun listCategories(items: List<PackageEntry>): List<String> =
        items.map { it.listCategory }.filter { it.isNotBlank() }.distinct().sorted()

    /**
     * For every package about to be taken away, the still-active packages that UAD says need it and
     * that are not part of the same batch.
     */
    fun dependencyWarnings(selected: Collection<String>, byPackage: Map<String, PackageEntry>): List<DependencyWarning> {
        val selectedSet = selected.toSet()
        return selected.mapNotNull { pkg ->
            val needers = byPackage[pkg]?.neededBy.orEmpty().filter { other ->
                other !in selectedSet && byPackage[other]?.let { it.installed && !it.disabled } == true
            }
            if (needers.isEmpty()) null else DependencyWarning(pkg, needers)
        }
    }

    // ---- UAD list ----------------------------------------------------------------------------

    /** Parses uad_lists.json. Invalid package names are dropped; null/missing fields become empty. */
    fun parseUadJson(json: String): Map<String, UadEntry> {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull()
        if (root == null || !root.isJsonObject) return emptyMap()
        val out = LinkedHashMap<String, UadEntry>()
        for ((pkg, el) in root.asJsonObject.entrySet()) {
            if (!ShellInputValidator.isValidPackageName(pkg) || !el.isJsonObject) continue
            val o = el.asJsonObject
            out[pkg] = UadEntry(
                list = o.str("list"),
                description = o.str("description"),
                dependencies = o.strList("dependencies"),
                neededBy = o.strList("neededBy"),
                labels = o.strList("labels"),
                removal = o.str("removal"),
            )
        }
        return out
    }

    // ---- Backup files ------------------------------------------------------------------------

    fun encodeBackup(items: List<PackageEntry>, now: Long): String {
        val arr = JsonArray()
        items.filter { it.disabled || !it.installed }.forEach {
            arr.add(
                JsonObject().apply {
                    addProperty("package", it.packageName)
                    addProperty("state", if (!it.installed) "uninstalled" else "disabled")
                },
            )
        }
        val root = JsonObject().apply {
            addProperty("app", "spectra-debloater")
            addProperty("version", 2)
            addProperty("exportedAt", now)
            add("packages", arr)
        }
        return root.toString()
    }

    data class DecodedBackup(val items: List<BackupItem>, val format: String)

    /**
     * Reads Spectra's v2 backup, Spectra's older plain array, and Canta presets
     * (`{"apps": ["pkg", ...]}` or `{"apps": [{"packageName": "pkg"}]}`). Imported files are untrusted:
     * anything that is not a valid package name is dropped.
     */
    fun decodeBackup(json: String): DecodedBackup? {
        val root = runCatching { JsonParser.parseString(json) }.getOrNull() ?: return null
        val items = LinkedHashMap<String, BackupState>()
        val format: String
        when {
            root.isJsonArray -> {
                format = "Spectra backup (v1)"
                readSpectraEntries(root.asJsonArray, items)
            }
            root.isJsonObject && root.asJsonObject.get("packages")?.isJsonArray == true -> {
                format = "Spectra backup"
                readSpectraEntries(root.asJsonObject.getAsJsonArray("packages"), items)
            }
            root.isJsonObject && root.asJsonObject.get("apps")?.isJsonArray == true -> {
                format = "Canta preset"
                for (el in root.asJsonObject.getAsJsonArray("apps")) {
                    val pkg = when {
                        el.isJsonPrimitive -> el.asString
                        el.isJsonObject -> el.asJsonObject.str("packageName")
                        else -> ""
                    }.trim()
                    if (ShellInputValidator.isValidPackageName(pkg)) items[pkg] = BackupState.UNINSTALLED
                }
            }
            else -> return null
        }
        return DecodedBackup(items.map { BackupItem(it.key, it.value) }, format)
    }

    private fun readSpectraEntries(arr: JsonArray, into: MutableMap<String, BackupState>) {
        for (el in arr) {
            if (!el.isJsonObject) continue
            val o = el.asJsonObject
            val pkg = o.str("package").trim()
            if (!ShellInputValidator.isValidPackageName(pkg)) continue
            into[pkg] = if (o.str("state").equals("uninstalled", ignoreCase = true)) BackupState.UNINSTALLED else BackupState.DISABLED
        }
    }

    /**
     * Turns a decoded backup into operations for what is on the device right now. Packages that are
     * already in the wanted state, missing from the device or protected are counted, not queued.
     */
    fun planImport(decoded: DecodedBackup, byPackage: Map<String, PackageEntry>, protectedSet: Set<String>): ImportPreview {
        val ops = mutableListOf<BatchItem>()
        var already = 0
        var missing = 0
        var protectedSkipped = 0
        for ((pkg, state) in decoded.items) {
            val entry = byPackage[pkg]
            when {
                entry == null -> missing++
                pkg in protectedSet -> protectedSkipped++
                state == BackupState.UNINSTALLED ->
                    if (entry.installed) ops += BatchItem(pkg, DebloatAction.UNINSTALL) else already++
                else ->
                    if (!entry.installed || entry.disabled) already++ else ops += BatchItem(pkg, DebloatAction.DISABLE)
            }
        }
        return ImportPreview(ops, already, missing, protectedSkipped, decoded.format)
    }

    // ---- JSON helpers ------------------------------------------------------------------------

    private fun JsonObject.str(key: String): String {
        val el: JsonElement? = get(key)
        return if (el != null && el.isJsonPrimitive) el.asString else ""
    }

    private fun JsonObject.strList(key: String): List<String> {
        val el = get(key)
        if (el == null || !el.isJsonArray) return emptyList()
        return el.asJsonArray.mapNotNull { if (it.isJsonPrimitive) it.asString.takeIf(String::isNotBlank) else null }
    }
}

/**
 * The last batches, newest first, so more than the most recent one can be undone. Also migrates the
 * old single-batch undo file of earlier versions.
 */
class BatchHistoryStore(
    private val file: File,
    private val legacyUndoFile: File? = null,
    private val max: Int = 20,
) {
    @Synchronized
    fun all(): List<BatchRecord> {
        migrateLegacy()
        return read()
    }

    @Synchronized
    fun add(record: BatchRecord) {
        migrateLegacy()
        write((listOf(record) + read().filterNot { it.id == record.id }).take(max))
    }

    @Synchronized
    fun remove(id: Long) {
        write(read().filterNot { it.id == id })
    }

    private fun migrateLegacy() {
        val legacy = legacyUndoFile ?: return
        if (!legacy.exists()) return
        runCatching {
            val arr = JsonParser.parseString(legacy.readText()).asJsonArray
            val items = arr.mapNotNull { el ->
                val o = el.asJsonObject
                val pkg = o.get("package")?.asString ?: return@mapNotNull null
                val action = DebloatAction.parse(o.get("action")?.asString) ?: DebloatAction.DISABLE
                if (ShellInputValidator.isValidPackageName(pkg)) BatchItem(pkg, action) else null
            }
            if (items.isNotEmpty()) {
                val time = legacy.lastModified()
                write((listOf(BatchRecord(time, time, "Previous batch", items)) + read()).take(max))
            }
        }
        legacy.delete()
    }

    private fun read(): List<BatchRecord> {
        if (!file.exists()) return emptyList()
        return runCatching {
            JsonParser.parseString(file.readText()).asJsonArray.mapNotNull { el ->
                val o = el.asJsonObject
                val items = o.getAsJsonArray("items").mapNotNull { i ->
                    val io = i.asJsonObject
                    val pkg = io.get("package")?.asString ?: return@mapNotNull null
                    val action = DebloatAction.parse(io.get("action")?.asString) ?: return@mapNotNull null
                    if (ShellInputValidator.isValidPackageName(pkg)) BatchItem(pkg, action) else null
                }
                if (items.isEmpty()) null
                else BatchRecord(o.get("id").asLong, o.get("time").asLong, o.get("title")?.asString.orEmpty(), items)
            }
        }.getOrDefault(emptyList())
    }

    private fun write(records: List<BatchRecord>) {
        val arr = JsonArray()
        records.forEach { r ->
            arr.add(
                JsonObject().apply {
                    addProperty("id", r.id)
                    addProperty("time", r.time)
                    addProperty("title", r.title)
                    add(
                        "items",
                        JsonArray().also { ja ->
                            r.items.forEach { i ->
                                ja.add(
                                    JsonObject().apply {
                                        addProperty("package", i.packageName)
                                        addProperty("action", i.action.name)
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(arr.toString())
                tmp.delete()
            }
        }
    }
}
