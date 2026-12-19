// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

enum class PrivilegeCapability {
    SHELL,
    BINDER,
    USER_SERVICE,
    DEVICE_OWNER,
}

enum class BackendId {
    SHIZUKU,
    ADB,
    DHIZUKU,
}

enum class BackendState {
    NOT_INSTALLED,
    NOT_ACTIVATED,
    PERMISSION_NEEDED,
    DISCONNECTED,
    READY,
}

data class PrivilegeCommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
)

interface PrivilegeBackend {
    val id: BackendId
    val displayName: String
    val capabilities: Set<PrivilegeCapability>
    fun state(): BackendState
    fun isReady(): Boolean = state() == BackendState.READY
    fun runCommandDetailed(command: String): PrivilegeCommandResult
}
