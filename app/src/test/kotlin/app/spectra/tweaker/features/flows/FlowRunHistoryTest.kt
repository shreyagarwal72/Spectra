package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FlowRunHistoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun record(n: Int, status: RunStatus = RunStatus.OK) = FlowRunRecord(
        id = "id$n", ruleId = "r", ruleName = "Rule $n", triggerLabel = "Manual", startedAtMs = n.toLong(),
        durationMs = 12, status = status, summary = "Completed 1 step(s)",
        steps = listOf(StepRecord(0, "s", "TORCH_ON", "Turn flashlight on", StepStatus.OK, "", 1, 3)),
        variables = mapOf("BATTERY" to "80"),
    )

    private fun history(max: Int = 200) = FlowRunHistory(File(tmp.root, "flows/run_history.jsonl"), max)

    @Test
    fun `load is empty before anything was written`() {
        assertTrue(history().load().isEmpty())
    }

    @Test
    fun `records survive a new instance and come back newest first`() {
        val h = history()
        h.append(record(1)); h.append(record(2)); h.append(record(3, RunStatus.PARTIAL))
        val loaded = history().load()
        assertEquals(listOf("id3", "id2", "id1"), loaded.map { it.id })
        val r = loaded.first()
        assertEquals(RunStatus.PARTIAL, r.status)
        assertEquals("Turn flashlight on", r.steps.single().label)
        assertEquals(mapOf("BATTERY" to "80"), r.variables)
        assertEquals(3, r.steps.single().durationMs)
    }

    @Test
    fun `load honours the limit`() {
        val h = history()
        (1..10).forEach { h.append(record(it)) }
        assertEquals(listOf("id10", "id9", "id8"), h.load(3).map { it.id })
    }

    @Test
    fun `a corrupt line is skipped without losing its neighbours`() {
        val h = history()
        h.append(record(1))
        File(tmp.root, "flows/run_history.jsonl").appendText("{broken\n\n")
        h.append(record(2))
        assertEquals(listOf("id2", "id1"), h.load().map { it.id })
    }

    @Test
    fun `the file is compacted to the cap once it grows large`() {
        val h = history(max = 50)
        val big = record(0).copy(summary = "x".repeat(400))
        (1..1500).forEach { h.append(big.copy(id = "id$it")) }
        val file = File(tmp.root, "flows/run_history.jsonl")
        assertTrue("file should be compacted, was ${file.length()}", file.length() < 300 * 1024L)
        val loaded = h.load(1000)
        assertTrue(loaded.size <= 1500 && loaded.size >= 50)
        assertEquals("id1500", loaded.first().id)
    }

    @Test
    fun `clear removes the file`() {
        val h = history()
        h.append(record(1))
        h.clear()
        assertFalse(File(tmp.root, "flows/run_history.jsonl").exists())
        assertTrue(h.load().isEmpty())
    }
}
