package app.spectra.tweaker.features.flows

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowRunModelsTest {

    private fun policy(mode: StepErrorMode, retries: Int, results: List<StepResult>): Triple<StepOutcome, Int, List<Long>> {
        var calls = 0
        val sleeps = mutableListOf<Long>()
        val outcome = runBlocking {
            runStepWithPolicy(mode, retries, sleep = { sleeps += it }) { results[minOf(calls++, results.lastIndex)] }
        }
        return Triple(outcome, calls, sleeps)
    }

    @Test
    fun `a passing step runs once`() {
        val (o, calls, sleeps) = policy(StepErrorMode.RETRY, 3, listOf(StepResult.OK))
        assertTrue(o.result.isOk)
        assertEquals(1, calls)
        assertEquals(1, o.attempts)
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `continue and stop modes never retry`() {
        for (mode in listOf(StepErrorMode.CONTINUE, StepErrorMode.STOP)) {
            val (o, calls, _) = policy(mode, 4, listOf(StepResult.failed("no")))
            assertEquals(StepStatus.FAILED, o.result.status)
            assertEquals(1, calls)
        }
    }

    @Test
    fun `retry mode retries failures with doubling backoff then succeeds`() {
        val (o, calls, sleeps) = policy(
            StepErrorMode.RETRY, 3,
            listOf(StepResult.failed("a"), StepResult.failed("b"), StepResult.OK),
        )
        assertTrue(o.result.isOk)
        assertEquals(3, calls)
        assertEquals(3, o.attempts)
        assertEquals(listOf(500L, 1000L), sleeps)
    }

    @Test
    fun `retry mode gives up after the configured retries and keeps the last reason`() {
        val (o, calls, sleeps) = policy(StepErrorMode.RETRY, 2, listOf(StepResult.failed("still no")))
        assertEquals(StepStatus.FAILED, o.result.status)
        assertEquals("still no", o.result.reason)
        assertEquals(3, calls)
        assertEquals(2, sleeps.size)
    }

    @Test
    fun `skipped steps are not retried`() {
        val (o, calls, _) = policy(StepErrorMode.RETRY, 5, listOf(StepResult.skipped("Shizuku is not running")))
        assertEquals(StepStatus.SKIPPED, o.result.status)
        assertEquals(1, calls)
    }

    @Test
    fun `retries are capped`() {
        val (_, calls, _) = policy(StepErrorMode.RETRY, 99, listOf(StepResult.failed("x")))
        assertEquals(MAX_STEP_RETRIES + 1, calls)
    }

    @Test
    fun `backoff doubles and is capped`() {
        assertEquals(listOf(500L, 1000L, 2000L, 4000L, 8000L, 8000L), (0..5).map { retryBackoffMs(it) })
    }

    @Test
    fun `shizuku labelled actions need shizuku and gesture actions need accessibility`() {
        assertEquals(StepPrerequisite.SHIZUKU, prerequisiteFor(FlowAction.WIFI_ON))
        assertEquals(StepPrerequisite.SHIZUKU, prerequisiteFor(FlowAction.SHELL))
        assertEquals(StepPrerequisite.SHIZUKU, prerequisiteFor(FlowAction.INPUT_TEXT))
        assertEquals(StepPrerequisite.ACCESSIBILITY, prerequisiteFor(FlowAction.TAP_SCREEN))
        assertEquals(StepPrerequisite.ACCESSIBILITY, prerequisiteFor(FlowAction.GLOBAL_HOME))
    }

    @Test
    fun `actions with a settings fallback have no prerequisite`() {
        assertNull(prerequisiteFor(FlowAction.BRIGHTNESS_SET))
        assertNull(prerequisiteFor(FlowAction.ROTATE_ON))
        assertNull(prerequisiteFor(FlowAction.NOTIFY))
        assertNull(prerequisiteFor(FlowAction.HTTP_GET))
        assertNull(prerequisiteFor(FlowAction.WAIT_SECONDS))
    }

    private fun rec(i: Int, label: String, st: StepStatus, why: String = "") =
        StepRecord(i, "s$i", "A$i", label, st, why, 1, 5)

    @Test
    fun `summary of a clean run and a stop-flow run`() {
        assertEquals("Completed 3 step(s)", summarizeRun(3, emptyList(), RunStatus.OK, false))
        assertEquals("Stopped by STOP_FLOW", summarizeRun(3, emptyList(), RunStatus.OK, true))
    }

    @Test
    fun `summary names the first bad step, its reason and the rest`() {
        val steps = listOf(
            rec(0, "Dark theme on", StepStatus.OK),
            rec(1, "Turn Wi-Fi on", StepStatus.SKIPPED, "Shizuku is not running"),
            rec(2, "Toast", StepStatus.FAILED, "boom"),
        )
        assertEquals(
            "Step 2 'Turn Wi-Fi on' skipped: Shizuku is not running (+1 more)",
            summarizeRun(3, steps, RunStatus.PARTIAL, false),
        )
        assertEquals(
            "Step 3 'Toast' failed: boom. Flow stopped.",
            summarizeRun(3, listOf(steps[2]), RunStatus.ABORTED, false),
        )
    }

    @Test
    fun `log entry is ok only for fully clean runs`() {
        fun entry(s: RunStatus) = FlowRunRecord("i", "r", "Rule", "Manual", 1L, 2L, s, "x", emptyList(), emptyMap()).toLogEntry()
        assertTrue(entry(RunStatus.OK).ok)
        assertFalse(entry(RunStatus.PARTIAL).ok)
        assertFalse(entry(RunStatus.ABORTED).ok)
    }

    @Test
    fun `persisted variables drop other apps' content and truncate long values`() {
        val out = persistableVariables(
            mapOf("BATTERY" to "80", "NOTIF_TITLE" to "secret", "HTTP_RESP" to "body", "LONG" to "x".repeat(500)),
        )
        assertEquals(setOf("BATTERY", "LONG"), out.keys)
        assertEquals(121, out.getValue("LONG").length)
    }

    @Test
    fun `editor cycles continue then stop then retry then continue`() {
        var step = FlowStep(action = FlowAction.WIFI_ON)
        step = step.withNextErrorSetting()
        assertEquals(StepErrorMode.STOP, step.onError)
        assertEquals(0, step.retries)
        step = step.withNextErrorSetting()
        assertEquals(StepErrorMode.RETRY, step.onError)
        assertEquals(2, step.retries)
        assertEquals("Retry up to 2 more time(s), then carry on", step.describeErrorSetting())
        step = step.withNextErrorSetting()
        assertEquals(StepErrorMode.CONTINUE, step.onError)
        assertEquals(0, step.retries)
    }

    @Test
    fun `error setting is hidden for wait and stop steps`() {
        assertFalse(FlowAction.WAIT_SECONDS.hasErrorSetting())
        assertFalse(FlowAction.STOP_FLOW.hasErrorSetting())
        assertTrue(FlowAction.HTTP_GET.hasErrorSetting())
    }
}
