// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persistent Flows run history (plan phase 1). One JSON object per line in a private file, newest last on disk.
 *
 * Why a file and not Room: the project has no Room/KSP setup yet and this log is append-only with a hard cap, so a
 * line file is enough and adds no build dependency. The public surface is small on purpose, so it can move to a
 * Room table later without touching callers.
 *
 * Privacy: records hold step results, timing and non-sensitive variables only (see [persistableVariables]).
 * Reasons and labels are length-limited so one bad step cannot bloat the file.
 */
class FlowRunHistory(
    private val file: File,
    private val maxRuns: Int = DEFAULT_MAX_RUNS,
) {
    fun append(record: FlowRunRecord) {
        synchronized(fileLock) {
            runCatching {
                file.parentFile?.mkdirs()
                file.appendText(encodeRecord(record).toString() + "\n")
                if (file.length() > COMPACT_ABOVE_BYTES) compactLocked()
            }
        }
    }

    /** Newest first. Lines that cannot be read are skipped, never thrown. */
    fun load(limit: Int = maxRuns): List<FlowRunRecord> = synchronized(fileLock) {
        if (!file.exists()) return emptyList()
        val lines = runCatching { file.readLines() }.getOrDefault(emptyList())
        lines.asReversed().asSequence()
            .mapNotNull { decodeRecord(it) }
            .take(limit)
            .toList()
    }

    fun clear() {
        synchronized(fileLock) { runCatching { file.delete() } }
    }

    private fun compactLocked() {
        val keep = file.readLines().filter { it.isNotBlank() }.takeLast(maxRuns)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(keep.joinToString("\n", postfix = "\n"))
        if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
    }

    companion object {
        /** Shared by every instance, since a temporary engine for a manual run opens the same file. */
        private val fileLock = Any()
        const val DEFAULT_MAX_RUNS = 200
        private const val COMPACT_ABOVE_BYTES = 256 * 1024L
        private const val MAX_STEPS_PER_RECORD = 100
        private const val MAX_TEXT = 200

        internal fun encodeRecord(r: FlowRunRecord): JSONObject {
            val steps = JSONArray()
            r.steps.take(MAX_STEPS_PER_RECORD).forEach { s ->
                steps.put(
                    JSONObject()
                        .put("i", s.index)
                        .put("id", s.stepId)
                        .put("a", s.actionName)
                        .put("l", s.label.take(MAX_TEXT))
                        .put("s", s.status.name)
                        .put("r", s.reason.take(MAX_TEXT))
                        .put("n", s.attempts)
                        .put("ms", s.durationMs),
                )
            }
            val vars = JSONObject()
            r.variables.forEach { (k, v) -> vars.put(k, v) }
            return JSONObject()
                .put("id", r.id)
                .put("rule", r.ruleId)
                .put("name", r.ruleName.take(MAX_TEXT))
                .put("trigger", r.triggerLabel.take(MAX_TEXT))
                .put("at", r.startedAtMs)
                .put("ms", r.durationMs)
                .put("status", r.status.name)
                .put("summary", r.summary.take(MAX_TEXT * 2))
                .put("steps", steps)
                .put("vars", vars)
        }

        internal fun decodeRecord(line: String): FlowRunRecord? {
            if (line.isBlank()) return null
            return try {
                val o = JSONObject(line)
                val steps = mutableListOf<StepRecord>()
                o.optJSONArray("steps")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val s = arr.optJSONObject(i) ?: continue
                        steps += StepRecord(
                            index = s.optInt("i"),
                            stepId = s.optString("id"),
                            actionName = s.optString("a"),
                            label = s.optString("l"),
                            status = runCatching { StepStatus.valueOf(s.optString("s")) }.getOrDefault(StepStatus.FAILED),
                            reason = s.optString("r"),
                            attempts = s.optInt("n", 1),
                            durationMs = s.optLong("ms"),
                        )
                    }
                }
                val vars = linkedMapOf<String, String>()
                o.optJSONObject("vars")?.let { vo -> vo.keys().forEach { k -> vars[k] = vo.optString(k) } }
                FlowRunRecord(
                    id = o.getString("id"),
                    ruleId = o.optString("rule"),
                    ruleName = o.optString("name"),
                    triggerLabel = o.optString("trigger"),
                    startedAtMs = o.optLong("at"),
                    durationMs = o.optLong("ms"),
                    status = runCatching { RunStatus.valueOf(o.optString("status")) }.getOrDefault(RunStatus.PARTIAL),
                    summary = o.optString("summary"),
                    steps = steps,
                    variables = vars,
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
