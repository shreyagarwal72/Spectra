// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

import app.spectra.tweaker.adb.SpectraAdb

/** Thin wrapper exposing the built-in wireless ADB client as a SHELL-only [PrivilegeBackend]. */
class AdbBackend : PrivilegeBackend {
    override val id: BackendId = BackendId.ADB
    override val displayName: String = "Wireless ADB"
    override val capabilities: Set<PrivilegeCapability> = setOf(PrivilegeCapability.SHELL)

    override fun state(): BackendState =
        if (SpectraAdb.isConnected()) {
            BackendState.READY
        } else {
            BackendState.DISCONNECTED
        }

    override fun runCommandDetailed(command: String): PrivilegeCommandResult {
        return try {
            val p = SpectraAdb.newProcess(arrayOf("sh", "-c", command))
                ?: return PrivilegeCommandResult(-1, "", "Wireless ADB is not connected")
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            PrivilegeCommandResult(p.waitFor(), out.trim(), err.trim())
        } catch (e: Exception) {
            PrivilegeCommandResult(-1, "", e.message ?: "Command failed")
        }
    }
}
