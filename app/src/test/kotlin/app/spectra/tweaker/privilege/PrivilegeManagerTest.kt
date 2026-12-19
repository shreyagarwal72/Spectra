// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivilegeManagerTest {

    private class FakeBackend(
        override val id: BackendId,
        override val displayName: String,
        override val capabilities: Set<PrivilegeCapability>,
        var currentState: BackendState,
    ) : PrivilegeBackend {
        var lastCmd: String? = null
        override fun state(): BackendState = currentState
        override fun runCommandDetailed(command: String): PrivilegeCommandResult {
            lastCmd = command
            return PrivilegeCommandResult(0, "ok:$id", "")
        }
    }

    @Test
    fun `adb only exposes SHELL and never claims BINDER or USER_SERVICE`() {
        val shizuku = FakeBackend(
            BackendId.SHIZUKU, "Shizuku",
            setOf(PrivilegeCapability.SHELL, PrivilegeCapability.BINDER, PrivilegeCapability.USER_SERVICE),
            BackendState.DISCONNECTED,
        )
        val adb = FakeBackend(
            BackendId.ADB, "Wireless ADB",
            setOf(PrivilegeCapability.SHELL),
            BackendState.READY,
        )
        val pm = PrivilegeManager(listOf(shizuku, adb))

        assertTrue(pm.hasShell())
        assertFalse(pm.hasBinder())
        assertFalse(pm.hasUserService())
        assertFalse(pm.hasDeviceOwner())
        assertEquals("Wireless ADB", pm.backendNameFor(PrivilegeCapability.SHELL))
        assertNull(pm.bestFor(PrivilegeCapability.BINDER))
        assertEquals("ok:ADB", pm.runCommandDetailed("id").stdout)
        assertEquals("id", adb.lastCmd)
    }

    @Test
    fun `custom backendOrder overrides default priority`() {
        val shizuku = FakeBackend(
            BackendId.SHIZUKU, "Shizuku",
            setOf(PrivilegeCapability.SHELL, PrivilegeCapability.BINDER),
            BackendState.READY,
        )
        val adb = FakeBackend(
            BackendId.ADB, "Wireless ADB",
            setOf(PrivilegeCapability.SHELL),
            BackendState.READY,
        )
        val pm = PrivilegeManager(
            backends = listOf(shizuku, adb),
            backendOrder = listOf(BackendId.ADB, BackendId.SHIZUKU, BackendId.DHIZUKU),
        )

        assertEquals(BackendId.ADB, pm.bestFor(PrivilegeCapability.SHELL)?.id)
        assertEquals(BackendId.SHIZUKU, pm.bestFor(PrivilegeCapability.BINDER)?.id)
    }

    @Test
    fun `dhizuku only exposes DEVICE_OWNER and returns error for shell`() {
        val dhizuku = FakeBackend(
            BackendId.DHIZUKU, "Dhizuku",
            setOf(PrivilegeCapability.DEVICE_OWNER),
            BackendState.READY,
        )
        val pm = PrivilegeManager(listOf(dhizuku))

        assertTrue(pm.hasDeviceOwner())
        assertFalse(pm.hasShell())
        assertEquals(-1, pm.runCommandDetailed("id").exitCode)
    }
}
