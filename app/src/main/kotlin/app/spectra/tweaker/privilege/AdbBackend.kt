// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

/** Thin wrapper exposing the built-in wireless ADB client as a SHELL-only [PrivilegeBackend]. */
class AdbBackend : PrivilegeBackend {
    override val id: BackendId = BackendId.ADB
    override val displayName: String = "Wireless ADB"
    override val capabilities: Set<PrivilegeCapability> = setOf(PrivilegeCapability.SHELL)

    override fun state(): BackendState =
        if (ShizukuManager.isReady() && ShizukuManager.backendName().contains("ADB", ignoreCase = true)) {
            BackendState.READY
        } else {
            BackendState.DISCONNECTED
        }

    override fun runCommandDetailed(command: String): PrivilegeCommandResult {
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(command)
        return PrivilegeCommandResult(code, out, err)
    }
}
