package app.spectra.tweaker.features.flows

import org.junit.Assert.assertEquals
import org.junit.Test

class FlowVariablesTest {
    private val vars = mapOf("APP" to "com.example", "BATTERY" to "82", "NOTIF_TITLE" to "Hello")

    @Test
    fun `legacy percent forms expand with and without closing percent`() {
        assertEquals("com.example at 82%", expandFlowVariables("%APP% at %BATTERY%%", vars))
        assertEquals("com.example/82", expandFlowVariables("%APP/%BATTERY", vars))
    }

    @Test
    fun `new double brace form expands and ignores inner spaces`() {
        assertEquals("82 and com.example", expandFlowVariables("{{BATTERY}} and {{ APP }}", vars))
    }

    @Test
    fun `a name is never read as a prefix of a longer name`() {
        // Only APP is defined; %APP_NAME must not become "com.example_NAME".
        assertEquals("%APP_NAME", expandFlowVariables("%APP_NAME", vars))
        assertEquals("com.example/com.example_NAME", expandFlowVariables("%APP/%APP%_NAME", vars))
    }

    @Test
    fun `adding a longer built-in does not corrupt the shorter one`() {
        val more = vars + ("APP_NAME" to "Maps")
        assertEquals("Maps and com.example", expandFlowVariables("%APP_NAME and %APP", more))
    }

    @Test
    fun `unknown names stay literal and do not swallow the next variable`() {
        assertEquals("%NOPE{{NOPE}}", expandFlowVariables("%NOPE{{NOPE}}", vars))
        assertEquals("%NOPE82", expandFlowVariables("%NOPE%BATTERY%", vars))
    }

    @Test
    fun `lone percent signs and numbers are plain text`() {
        assertEquals("50% done, 100% sure, %5", expandFlowVariables("50% done, 100% sure, %5", vars))
        assertEquals("82%", expandFlowVariables("%BATTERY%%", vars))
    }

    @Test
    fun `values are not scanned again`() {
        val v = mapOf("A" to "%B%", "B" to "bad", "C" to "{{B}}")
        assertEquals("%B% {{B}}", expandFlowVariables("%A% %C%", v))
    }

    @Test
    fun `unclosed or empty braces are plain text`() {
        assertEquals("{{ BATTERY", expandFlowVariables("{{ BATTERY", vars))
        assertEquals("{{}} {{  }}", expandFlowVariables("{{}} {{  }}", vars))
    }

    @Test
    fun `variable keys may be stored with surrounding percent signs`() {
        assertEquals("82", expandFlowVariables("%BATTERY%", mapOf("%BATTERY%" to "82")))
    }

    @Test
    fun `braces allow names the percent form cannot express`() {
        assertEquals("x", expandFlowVariables("{{my.var-1}}", mapOf("my.var-1" to "x")))
    }

    @Test
    fun `shell expansion quotes every value`() {
        assertEquals("echo 'hi; rm -rf /' 'a'\\''b'", expandShellVariables("echo %T% {{Q}}", mapOf("T" to "hi; rm -rf /", "Q" to "a'b")))
    }

    @Test
    fun `findUnknownFlowVariables lists each unknown name once in order`() {
        val unknown = findUnknownFlowVariables("%APP% %FOO {{BAR}} %FOO% {{ APP }} %BAZ", setOf("APP"))
        assertEquals(listOf("FOO", "BAR", "BAZ"), unknown)
    }

    @Test
    fun `templates without markers are returned untouched`() {
        assertEquals("plain text", expandFlowVariables("plain text", vars))
        assertEquals("%APP%", expandFlowVariables("%APP%", emptyMap()))
    }
}
