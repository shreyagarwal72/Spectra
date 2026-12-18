// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import org.junit.Assert.*
import org.junit.Test

class FreezerCoreTest {
    @Test fun disableCommandsForceStopFirst() {
        assertEquals(
            listOf("am force-stop 'com.a.b'", "pm disable-user --user 0 'com.a.b'"),
            FreezerCommands.freeze("com.a.b", FreezeMode.DISABLE),
        )
    }
    @Test fun suspendCommandWithoutForceStop() {
        assertEquals(listOf("pm suspend --user 0 'com.a.b'"), FreezerCommands.freeze("com.a.b", FreezeMode.SUSPEND, forceStop = false))
    }
    @Test fun invalidPackagesRejected() {
        assertNull(FreezerCommands.freeze("com.a; rm -rf /", FreezeMode.DISABLE))
        assertNull(FreezerCommands.unfreeze("x'y.z", FreezeMode.DISABLE))
        assertNull(FreezerCommands.freeze("nodots", FreezeMode.SUSPEND))
    }
    @Test fun unfreezeUsesSameModeAndFallsBack() {
        assertEquals("pm unsuspend --user 0 'com.a.b'", FreezerCommands.unfreeze("com.a.b", FreezeMode.SUSPEND))
        assertEquals("pm enable --user 0 'com.a.b'", FreezerCommands.unfreeze("com.a.b", FreezeMode.DISABLE))
        assertEquals("pm enable --user 0 'com.a.b'", FreezerCommands.unfreeze("com.a.b", null))
    }
    @Test fun outputParsing() {
        assertTrue(FreezerCommands.isSuccess("Package com.a.b new state: disabled-user", FreezeMode.DISABLE, true))
        assertTrue(FreezerCommands.isSuccess("Package com.a.b new suspended state: true", FreezeMode.SUSPEND, true))
        assertFalse(FreezerCommands.isSuccess("Package com.a.b new suspended state: false", FreezeMode.SUSPEND, true))
        assertFalse(FreezerCommands.isSuccess("Exception occurred while executing", FreezeMode.DISABLE, true))
        assertFalse(FreezerCommands.isSuccess("", FreezeMode.DISABLE, true))
    }
    @Test fun disabledListParsing() {
        assertEquals(setOf("a.b", "c.d"), FreezerCommands.parseDisabledList("package:a.b\npackage:c.d\n\n"))
    }
    @Test fun protectedRefusals() {
        val prot = setOf("android", "app.spectra.tweaker")
        assertNotNull(FreezerSafety.refusalReason("android.x", setOf("android.x"), emptySet()))
        assertNotNull(FreezerSafety.refusalReason("app.spectra.tweaker", prot, emptySet()))
        assertNotNull(FreezerSafety.refusalReason("app.spectra.tweaker.captions", emptySet(), emptySet()))
        assertNotNull(FreezerSafety.refusalReason("com.dialer.app", emptySet(), setOf("com.dialer.app")))
        assertNotNull(FreezerSafety.refusalReason("bad pkg", emptySet(), emptySet()))
        assertNull(FreezerSafety.refusalReason("com.social.app", prot, emptySet()))
    }
    @Test fun codecRoundTrip() {
        val s = FreezerState(
            listOf(FrozenEntry("a.b", FreezeMode.SUSPEND, 5L)),
            listOf(FreezerGroup("g1", "Social", 3, "snowflake", listOf("a.b"))),
            FreezerSettings(mode = FreezeMode.SUSPEND, autoFreeze = true, autoFreezeDelayMin = 15, autoFreezePackages = listOf("a.b")),
        )
        assertEquals(s, FreezerCodec.decode(FreezerCodec.encode(s)))
    }
    @Test fun codecDefaultsAndBadInput() {
        assertEquals(FreezerState(), FreezerCodec.decode(""))
        assertEquals(FreezerState(), FreezerCodec.decode("not json"))
        val d = FreezerCodec.decode("""{"frozen":[{"pkg":"a.b"}],"settings":{"autoFreezeDelayMin":7}}""")
        assertEquals(FreezeMode.DISABLE, d.frozen[0].mode)
        assertEquals(5, d.settings.autoFreezeDelayMin)
        assertTrue(d.settings.forceStop)
    }
}
