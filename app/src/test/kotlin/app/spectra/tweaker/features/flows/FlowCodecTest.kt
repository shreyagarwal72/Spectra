package app.spectra.tweaker.features.flows

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowCodecTest {

    private val rule = FlowRule(
        id = "r1",
        name = "Night",
        trigger = FlowTrigger.BATTERY_LEVEL_BELOW,
        triggerParam = "25",
        conditions = listOf(FlowCondition(FlowConditionType.NOT_CHARGING)),
        steps = listOf(
            FlowStep(id = "s1", action = FlowAction.WIFI_OFF, onError = StepErrorMode.RETRY, retries = 3),
            FlowStep(id = "s2", action = FlowAction.NOTIFY, param = "Low {{BATTERY}}", onError = StepErrorMode.STOP),
            FlowStep(id = "s3", action = FlowAction.TORCH_OFF),
        ),
        cooldownSec = 30,
    )

    @Test
    fun `encode writes the schema wrapper and decode round-trips step error settings`() {
        val json = FlowCodec.encode(listOf(rule))
        val root = JSONObject(json)
        assertEquals(FlowCodec.SCHEMA, root.getInt("schema"))
        assertEquals(1, root.getJSONArray("rules").length())

        val result = FlowCodec.decodeResult(json)
        assertEquals(0, result.skippedRules)
        assertFalse(result.isLegacyShape)
        assertFalse(result.needsBackupBeforeSave)
        val steps = result.rules.single().steps
        assertEquals(StepErrorMode.RETRY, steps[0].onError)
        assertEquals(3, steps[0].retries)
        assertEquals(StepErrorMode.STOP, steps[1].onError)
        assertEquals(StepErrorMode.CONTINUE, steps[2].onError)
        assertEquals("Low {{BATTERY}}", steps[1].param)
    }

    @Test
    fun `default error settings are not written`() {
        val step = JSONObject(FlowCodec.encode(listOf(rule.copy(steps = listOf(FlowStep(id = "a", action = FlowAction.TORCH_ON))))))
            .getJSONArray("rules").getJSONObject(0).getJSONArray("steps").getJSONObject(0)
        assertFalse(step.has("onError"))
        assertFalse(step.has("retries"))
    }

    @Test
    fun `bare array stored by earlier builds still decodes and is flagged for backup`() {
        val old = """[{"id":"a","name":"Old","trigger":"CHARGER_CONNECTED","triggerParam":"","conditions":[],
            "steps":[{"id":"s","action":"DND_ON","param":""}],"cooldownSec":2,"enabled":true}]"""
        val r = FlowCodec.decodeResult(old)
        assertEquals(1, r.rules.size)
        assertEquals(StepErrorMode.CONTINUE, r.rules[0].steps[0].onError)
        assertTrue(r.isLegacyShape)
        assertTrue(r.needsBackupBeforeSave)
        assertEquals(0, r.skippedRules)
    }

    @Test
    fun `an empty bare array needs no backup`() {
        assertFalse(FlowCodec.decodeResult("[]").needsBackupBeforeSave)
        assertFalse(FlowCodec.decodeResult("").needsBackupBeforeSave)
        assertFalse(FlowCodec.decodeResult(null).needsBackupBeforeSave)
    }

    @Test
    fun `v1 single action rules migrate`() {
        val v1 = """[{"id":"l","name":"Legacy","trigger":"CHARGER_CONNECTED","action":"BRIGHTNESS_SET","param":"200","enabled":false}]"""
        val r = FlowCodec.decodeResult(v1)
        assertEquals(1, r.schema)
        assertEquals(FlowAction.BRIGHTNESS_SET, r.rules.single().steps.single().action)
        assertFalse(r.rules.single().enabled)
    }

    @Test
    fun `rules and steps from a newer build are counted so a save can back up first`() {
        val newer = """{"schema":2,"rules":[
            {"id":"a","name":"Keep","trigger":"CHARGER_CONNECTED","steps":[
               {"id":"s1","action":"DND_ON"},{"id":"s2","action":"FUTURE_ACTION"}]},
            {"id":"b","name":"Future trigger","trigger":"FUTURE_TRIGGER","steps":[{"action":"DND_ON"}]}]}"""
        val r = FlowCodec.decodeResult(newer)
        assertEquals(1, r.rules.size)
        assertEquals(1, r.rules[0].steps.size)
        assertEquals(1, r.skippedRules)
        assertEquals(1, r.skippedParts)
        assertTrue(r.needsBackupBeforeSave)
    }

    @Test
    fun `a higher schema number is reported`() {
        val r = FlowCodec.decodeResult("""{"schema":9,"rules":[]}""")
        assertTrue(r.fromNewerSchema)
        assertTrue(r.needsBackupBeforeSave)
    }

    @Test
    fun `garbage never throws and is treated as something to back up`() {
        val r = FlowCodec.decodeResult("{not json")
        assertTrue(r.rules.isEmpty())
        assertTrue(r.needsBackupBeforeSave)
        assertTrue(FlowCodec.decode("123").isEmpty())
    }

    @Test
    fun `out of range values are clamped`() {
        val j = """{"schema":2,"rules":[{"id":"a","name":"n","trigger":"SCREEN_ON","cooldownSec":999999999,
            "steps":[{"action":"TORCH_ON","onError":"RETRY","retries":99},{"action":"TORCH_OFF","onError":"WAT"}]}]}"""
        val r = FlowCodec.decode(j).single()
        assertEquals(86400, r.cooldownSec)
        assertEquals(MAX_STEP_RETRIES, r.steps[0].retries)
        assertEquals(StepErrorMode.CONTINUE, r.steps[1].onError)
    }

    @Test
    fun `every bundled template survives a round trip`() {
        val back = FlowCodec.decode(FlowCodec.encode(FlowTemplates.all))
        assertEquals(FlowTemplates.all.size, back.size)
        assertEquals(FlowTemplates.all.map { it.name }, back.map { it.name })
        assertEquals(FlowTemplates.all.map { it.steps.map { s -> s.action } }, back.map { it.steps.map { s -> s.action } })
    }
}
