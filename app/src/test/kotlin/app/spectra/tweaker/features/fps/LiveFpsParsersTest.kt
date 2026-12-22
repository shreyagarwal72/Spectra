// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveFpsParsersTest {

    private fun latency(vararg presentMs: Long): String =
        "16666666\n" + presentMs.joinToString("\n") { "0\t${it * 1_000_000L}\t0" }

    @Test fun focusedPackage_parsesWindow() {
        assertEquals("com.foo.bar", FpsParsers.focusedPackage("  mCurrentFocus=Window{1a2b3c u0 com.foo.bar/com.foo.bar.Main}"))
        assertNull(FpsParsers.focusedPackage("  mCurrentFocus=null"))
    }

    @Test fun layerCandidates_prefersSurfaceViewAndSkipsHelpers() {
        val list = """
            Background for SurfaceView - com.g/com.g.Main#0
            com.g/com.g.Main#0
            SurfaceView - com.g/com.g.Main#0
            com.other/com.other.Main#0
        """.trimIndent()
        assertEquals(
            listOf("SurfaceView - com.g/com.g.Main#0", "com.g/com.g.Main#0"),
            FpsParsers.layerCandidates(list, "com.g"),
        )
    }

    @Test fun parseLatency_sixtyFps() {
        val times = LongArray(40) { 10_000L + it * 16L } // ~62.5 fps
        val stats = FpsParsers.parseLatency(latency(*times), nowNs = times.last() * 1_000_000L + 5_000_000L)!!
        assertEquals(63, stats.fps)
        assertEquals(16f, stats.avgFrameMs, 0.01f)
        assertEquals(16f, stats.worstFrameMs, 0.01f)
    }

    @Test fun parseLatency_reportsWorstFrame() {
        val stats = FpsParsers.parseLatency(latency(1000, 1016, 1032, 1132, 1148), nowNs = 1148L * 1_000_000L)!!
        assertEquals(100f, stats.worstFrameMs, 0.01f)
    }

    @Test fun parseLatency_staleLayerIsZero() {
        val stats = FpsParsers.parseLatency(latency(1000, 1016, 1032), nowNs = 5_000L * 1_000_000L)!!
        assertEquals(0, stats.fps)
    }

    @Test fun parseLatency_ignoresPendingFrames() {
        val out = "16666666\n0\t1000000000\t0\n0\t1016000000\t0\n0\t${Long.MAX_VALUE}\t0\n0\t0\t0\n"
        assertTrue(FpsParsers.parseLatency(out, nowNs = 1_020_000_000L) != null)
    }

    @Test fun parseLatency_notEnoughRows() {
        assertNull(FpsParsers.parseLatency("16666666\n0\t0\t0\n", nowNs = 1L))
    }

    @Test fun flipCount_parsesAndHandlesWrap() {
        assertEquals(0x32fL, FpsParsers.parseFlipCount("Result: Parcel(00000000 0000032f '....')"))
        assertEquals(5L, FpsParsers.flipDelta(0xFFFFFFFDL, 2L))
    }

    @Test fun layerName_unwrapsAndroid14Rows() {
        assertEquals("com.g/com.g.Main#7", FpsParsers.layerName("RequestedLayerState{com.g/com.g.Main#7 parentId=3}"))
    }

    @Test fun timeStats_sumsOnlyThePackage() {
        val dump = "layerName = com.g/Main#1\ntotalFrames = 10\nlayerName = com.x/Main#2\ntotalFrames = 99\nlayerName = com.g/Main#1\ntotalFrames = 5"
        assertEquals(mapOf("com.g/Main#1" to 15L), FpsParsers.timeStatsFrames(dump, "com.g"))
    }

    @Test fun shQuote_escapesQuotes() {
        assertEquals("'a'\\''b'", FpsParsers.shQuote("a'b"))
    }
}
