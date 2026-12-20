// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

import kotlinx.coroutines.delay

/** One line in the Logs tab. */
data class FlowLogEntry(
    val timestampMs: Long,
    val ruleName: String,
    val triggerLabel: String,
    val ok: Boolean,
    val detail: String,
)

/** What a step does when it fails. [CONTINUE] matches how Flows behaved before per-step settings existed. */
enum class StepErrorMode(val label: String) {
    CONTINUE("Continue"),
    STOP("Stop flow"),
    RETRY("Retry, then continue"),
    ;

    companion object {
        fun fromName(name: String?): StepErrorMode = entries.firstOrNull { it.name == name } ?: CONTINUE
    }
}

/** Steps whose outcome cannot meaningfully fail, so the editor hides the error setting for them. */
internal fun FlowAction.hasErrorSetting(): Boolean = this != FlowAction.WAIT_SECONDS && this != FlowAction.STOP_FLOW

private const val EDITOR_RETRIES = 2

/** Editor tap target: Continue, then Stop flow, then Retry (2 extra tries), then back to Continue. */
internal fun FlowStep.withNextErrorSetting(): FlowStep = when (onError) {
    StepErrorMode.CONTINUE -> copy(onError = StepErrorMode.STOP, retries = 0)
    StepErrorMode.STOP -> copy(onError = StepErrorMode.RETRY, retries = EDITOR_RETRIES)
    StepErrorMode.RETRY -> copy(onError = StepErrorMode.CONTINUE, retries = 0)
}

internal fun FlowStep.describeErrorSetting(): String = when (onError) {
    StepErrorMode.CONTINUE -> "Log it and carry on"
    StepErrorMode.STOP -> "Stop the flow"
    StepErrorMode.RETRY -> "Retry up to ${retries.coerceIn(1, MAX_STEP_RETRIES)} more time(s), then carry on"
}

enum class StepStatus { OK, SKIPPED, FAILED }

/** Result of one step attempt. SKIPPED means a prerequisite is missing, so the step never ran. */
data class StepResult(val status: StepStatus, val reason: String = "") {
    val isOk: Boolean get() = status == StepStatus.OK

    companion object {
        val OK = StepResult(StepStatus.OK)
        fun skipped(reason: String) = StepResult(StepStatus.SKIPPED, reason)
        fun failed(reason: String) = StepResult(StepStatus.FAILED, reason)
    }
}

/** A step outcome after the error policy ran: the final result plus how many attempts it took. */
data class StepOutcome(val result: StepResult, val attempts: Int)

const val MAX_STEP_RETRIES = 5
private const val BACKOFF_BASE_MS = 500L
private const val BACKOFF_CAP_MS = 8_000L

/** Delay before retry number [retryIndex] (0-based): 500 ms, 1 s, 2 s, 4 s, then capped at 8 s. */
internal fun retryBackoffMs(retryIndex: Int): Long =
    (BACKOFF_BASE_MS shl retryIndex.coerceIn(0, 10)).coerceAtMost(BACKOFF_CAP_MS)

/**
 * Runs [attempt] under a step's error settings. Only FAILED results are retried; a SKIPPED step is missing a
 * prerequisite that a retry seconds later will not fix. [sleep] is a parameter so tests do not wait.
 *
 * Deliberately no default value for [sleep]: a suspend-typed parameter with a default lambda crashes the Kotlin
 * 2.4.x backend (AddContinuationLowering) depending on file order, so [runStepWithPolicy] is the production entry.
 */
internal suspend fun runStepWithPolicy(
    mode: StepErrorMode,
    retries: Int,
    attempt: suspend () -> StepResult,
): StepOutcome = runStepWithPolicy(mode, retries, ::delayMs, attempt)

private suspend fun delayMs(ms: Long) = delay(ms)

internal suspend fun runStepWithPolicy(
    mode: StepErrorMode,
    retries: Int,
    sleep: suspend (Long) -> Unit,
    attempt: suspend () -> StepResult,
): StepOutcome {
    val maxRetries = if (mode == StepErrorMode.RETRY) retries.coerceIn(0, MAX_STEP_RETRIES) else 0
    var attempts = 1
    var result = attempt()
    while (result.status == StepStatus.FAILED && attempts <= maxRetries) {
        sleep(retryBackoffMs(attempts - 1))
        attempts++
        result = attempt()
    }
    return StepOutcome(result, attempts)
}

enum class StepPrerequisite(val reason: String) {
    SHIZUKU("Shizuku is not running"),
    ACCESSIBILITY("The Spectra accessibility service is not enabled"),
}

/**
 * Prerequisites that make a step impossible, derived from the action's own label and category so the list cannot
 * drift from the model. Actions with a fallback (Settings API) are deliberately not listed here.
 */
internal fun prerequisiteFor(action: FlowAction): StepPrerequisite? = when {
    action.label.contains("(Shizuku)") -> StepPrerequisite.SHIZUKU
    action == FlowAction.GLOBAL_LOCK_SCREEN ||
        action == FlowAction.GLOBAL_HOME ||
        action == FlowAction.GLOBAL_BACK ||
        action == FlowAction.GLOBAL_RECENTS ||
        action == FlowAction.GLOBAL_SCREENSHOT ||
        action == FlowAction.TAP_SCREEN ||
        action == FlowAction.SWIPE_SCREEN -> StepPrerequisite.ACCESSIBILITY
    else -> null
}

enum class RunStatus {
    /** Every step ran fine (or the flow ended with Stop this flow). */
    OK,

    /** The flow reached its last step, but at least one step failed or was skipped. */
    PARTIAL,

    /** A step set to "Stop flow" failed, so the rest did not run. */
    ABORTED,
}

data class StepRecord(
    val index: Int,
    val stepId: String,
    val actionName: String,
    val label: String,
    val status: StepStatus,
    val reason: String,
    val attempts: Int,
    val durationMs: Long,
)

data class FlowRunRecord(
    val id: String,
    val ruleId: String,
    val ruleName: String,
    val triggerLabel: String,
    val startedAtMs: Long,
    val durationMs: Long,
    val status: RunStatus,
    val summary: String,
    val steps: List<StepRecord>,
    /** Variable values at the start of the run, without sensitive built-ins (see [SENSITIVE_VARIABLES]). */
    val variables: Map<String, String>,
) {
    fun toLogEntry() = FlowLogEntry(
        timestampMs = startedAtMs,
        ruleName = ruleName,
        triggerLabel = triggerLabel,
        ok = status == RunStatus.OK,
        detail = summary,
    )
}

/** Built-ins that carry other apps' content. They are expanded at run time but never written to disk. */
internal val SENSITIVE_VARIABLES = setOf("NOTIF_TITLE", "NOTIF_TEXT", "HTTP_RESP", "HTTP_JSON", "CLIPBOARD", "SMS_BODY", "NFC_PAYLOAD")
private const val MAX_PERSISTED_VALUE = 120

internal fun persistableVariables(vars: Map<String, String>): Map<String, String> =
    vars.filterKeys { it !in SENSITIVE_VARIABLES }
        .mapValues { (_, v) -> if (v.length > MAX_PERSISTED_VALUE) v.take(MAX_PERSISTED_VALUE) + "…" else v }
        .toSortedMap()

/** One-line description of a finished run for the Logs tab. */
internal fun summarizeRun(stepCount: Int, steps: List<StepRecord>, status: RunStatus, stoppedByFlow: Boolean): String {
    if (status == RunStatus.OK) return if (stoppedByFlow) "Stopped by STOP_FLOW" else "Completed $stepCount step(s)"
    val bad = steps.filter { it.status != StepStatus.OK }
    val first = bad.first()
    val what = if (first.status == StepStatus.SKIPPED) "skipped" else "failed"
    val why = first.reason.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
    val more = if (bad.size > 1) " (+${bad.size - 1} more)" else ""
    val head = "Step ${first.index + 1} '${first.label}' $what$why$more"
    return if (status == RunStatus.ABORTED) "$head. Flow stopped." else head
}
