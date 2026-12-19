package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowEngineTest {

    @Test
    fun `expandFlowVariables replaces placeholders and preserves unknowns`() {
        val out = expandFlowVariables(
            template = "App=%APP% Bat=%BATTERY% Unknown=%NOPE% Http=%HTTP_RESP%",
            vars = mapOf(
                "APP" to "com.example.app",
                "BATTERY" to "82",
                "HTTP_RESP" to "ok",
            ),
        )
        assertEquals("App=com.example.app Bat=82 Unknown=%NOPE% Http=ok", out)
    }

    @Test
    fun `expandFlowVariables handles prefix-overlapping keys longest-first`() {
        val out = expandFlowVariables(
            template = "%NOTIF_TITLE / %NOTIF",
            vars = mapOf(
                "NOTIF" to "short",
                "NOTIF_TITLE" to "Hello",
            ),
        )
        assertEquals("Hello / short", out)
    }

    @Test
    fun `expandShellVariables quotes values to prevent command injection`() {
        val out = expandShellVariables(
            template = "echo %NOTIF_TITLE%",
            vars = mapOf("NOTIF_TITLE" to "hi; rm -rf /"),
        )
        assertEquals("echo 'hi; rm -rf /'", out)
    }

    @Test
    fun `isTimeInFlowWindow handles same-day and overnight windows`() {
        assertTrue(isTimeInFlowWindow(nowMinutes = 10 * 60 + 30, window = "09:00-17:00"))
        assertFalse(isTimeInFlowWindow(nowMinutes = 18 * 60, window = "09:00-17:00"))

        assertTrue(isTimeInFlowWindow(nowMinutes = 23 * 60 + 15, window = "22:00-07:00"))
        assertTrue(isTimeInFlowWindow(nowMinutes = 6 * 60 + 59, window = "22:00-07:00"))
        assertFalse(isTimeInFlowWindow(nowMinutes = 12 * 60, window = "22:00-07:00"))
        assertFalse(isTimeInFlowWindow(nowMinutes = 12 * 60, window = "bad-window"))
    }

    @Test
    fun `FlowCodec round-trips v2 rules with conditions and multiple steps`() {
        val rules = listOf(
            FlowRule(
                id = "r1",
                name = "Night Sync",
                trigger = FlowTrigger.BATTERY_LEVEL_BELOW,
                triggerParam = "25",
                conditions = listOf(
                    FlowCondition(FlowConditionType.TIME_BETWEEN, "22:00-07:00"),
                    FlowCondition(FlowConditionType.SHIZUKU_READY, ""),
                ),
                steps = listOf(
                    FlowStep(id = "s1", action = FlowAction.DARK_MODE_ON),
                    FlowStep(id = "s2", action = FlowAction.WAIT_SECONDS, param = "2"),
                    FlowStep(id = "s3", action = FlowAction.NOTIFY, param = "Low|%BATTERY%%"),
                ),
                cooldownSec = 10,
                enabled = true,
            ),
        )
        val encoded = FlowCodec.encode(rules)
        val decoded = FlowCodec.decode(encoded)
        assertEquals(1, decoded.size)
        val r = decoded.first()
        assertEquals("r1", r.id)
        assertEquals("Night Sync", r.name)
        assertEquals(FlowTrigger.BATTERY_LEVEL_BELOW, r.trigger)
        assertEquals("25", r.triggerParam)
        assertEquals(2, r.conditions.size)
        assertEquals(FlowConditionType.TIME_BETWEEN, r.conditions[0].type)
        assertEquals("22:00-07:00", r.conditions[0].param)
        assertEquals(3, r.steps.size)
        assertEquals(FlowAction.WAIT_SECONDS, r.steps[1].action)
        assertEquals("2", r.steps[1].param)
        assertEquals(10, r.cooldownSec)
        assertTrue(r.enabled)
    }

    @Test
    fun `FlowCodec decodes legacy single-action v1 rules`() {
        val legacyJson = """
            [
              {
                "id": "legacy-1",
                "name": "Legacy",
                "trigger": "CHARGER_CONNECTED",
                "action": "BRIGHTNESS_SET",
                "param": "200",
                "enabled": false
              }
            ]
        """.trimIndent()
        val decoded = FlowCodec.decode(legacyJson)
        assertEquals(1, decoded.size)
        val r = decoded.first()
        assertEquals("legacy-1", r.id)
        assertEquals(FlowTrigger.CHARGER_CONNECTED, r.trigger)
        assertEquals(1, r.steps.size)
        assertEquals(FlowAction.BRIGHTNESS_SET, r.steps[0].action)
        assertEquals("200", r.steps[0].param)
        assertFalse(r.enabled)
    }
}
