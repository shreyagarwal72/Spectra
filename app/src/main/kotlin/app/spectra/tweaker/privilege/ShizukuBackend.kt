// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

/** Thin wrapper exposing the existing Shizuku integration as a [PrivilegeBackend]. */
class ShizukuBackend : PrivilegeBackend {
    override val id: BackendId = BackendId.SHIZUKU
    override val displayName: String = "Shizuku"
    override val capabilities: Set<PrivilegeCapability> = setOf(
        PrivilegeCapability.SHELL,
        PrivilegeCapability.BINDER,
        PrivilegeCapability.USER_SERVICE,
    )

    override fun state(): BackendState =
        if (ShizukuManager.isReady() && ShizukuManager.backendName().contains("Shizuku", ignoreCase = true)) {
            BackendState.READY
        } else {
            BackendState.DISCONNECTED
        }

    override fun runCommandDetailed(command: String): PrivilegeCommandResult {
        val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(command)
        return PrivilegeCommandResult(code, out, err)
    }
}
