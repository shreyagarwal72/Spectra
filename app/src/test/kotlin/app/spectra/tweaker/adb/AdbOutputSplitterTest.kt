// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.adb

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbOutputSplitterTest {

    private fun run(chunks: List<String>): Triple<String, Int, String> {
        val out = ByteArrayOutputStream()
        val sp = AdbOutputSplitter { out.write(it) }
        chunks.forEach { sp.feed(it.toByteArray(Charsets.ISO_8859_1)) }
        sp.finish()
        return Triple(out.toString("ISO-8859-1"), sp.exitCode, String(sp.stderr, Charsets.ISO_8859_1))
    }

    @Test
    fun splitsPidStdoutExitAndStderr() {
        val (o, c, e) = run(listOf("__SPX_PID_123__hello\nworld\n__SPX_EXIT_0__oops\n"))
        assertEquals("hello\nworld\n", o)
        assertEquals(0, c)
        assertEquals("oops\n", e)
    }

    @Test
    fun survivesOneByteChunks() {
        val raw = "__SPX_PID_77__abc__SPX_EXIT_12__err"
        val (o, c, e) = run(raw.map { it.toString() })
        assertEquals("abc", o)
        assertEquals(12, c)
        assertEquals("err", e)
    }

    @Test
    fun pidIsReported() {
        val sp = AdbOutputSplitter { }
        sp.feed("__SPX_PID_4242__x".toByteArray())
        assertEquals(4242, sp.pid)
    }

    @Test
    fun missingMarkerKeepsOutputAndReportsMinusOne() {
        val (o, c, e) = run(listOf("__SPX_PID_5__partial output"))
        assertEquals("partial output", o)
        assertEquals(-1, c)
        assertEquals("", e)
    }

    @Test
    fun outputWithoutPidHeadIsStillDelivered() {
        val (o, c, _) = run(listOf("plain__SPX_EXIT_3__"))
        assertEquals("plain", o)
        assertEquals(3, c)
    }

    @Test
    fun scriptQuotesArgumentsAndAnnouncesPid() {
        val s = AdbScript.build(arrayOf("echo", "it's"), null, null)
        assertTrue(s.startsWith("printf '__SPX_PID_%d__'"))
        assertTrue(s.contains("'it'\\''s'"))
        assertTrue(s.contains("__SPX_EXIT_%d__"))
    }
}
