// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

/**
 * Unified privilege layer selecting the best ready backend for a requested capability.
 * Backends are evaluated in [backendOrder] (default: SHIZUKU -> ADB -> DHIZUKU).
 */
class PrivilegeManager(
    private val backends: List<PrivilegeBackend>,
    @Volatile var backendOrder: List<BackendId> = DEFAULT_ORDER,
) {
    fun orderedBackends(): List<PrivilegeBackend> {
        val byId = backends.associateBy { it.id }
        return backendOrder.mapNotNull { byId[it] } +
            backends.filter { it.id !in backendOrder }
    }

    fun bestFor(capability: PrivilegeCapability): PrivilegeBackend? =
        orderedBackends().firstOrNull { it.isReady() && capability in it.capabilities }

    fun has(capability: PrivilegeCapability): Boolean = bestFor(capability) != null

    fun hasShell(): Boolean = has(PrivilegeCapability.SHELL)
    fun hasBinder(): Boolean = has(PrivilegeCapability.BINDER)
    fun hasUserService(): Boolean = has(PrivilegeCapability.USER_SERVICE)
    fun hasDeviceOwner(): Boolean = has(PrivilegeCapability.DEVICE_OWNER)

    fun backendNameFor(capability: PrivilegeCapability): String =
        bestFor(capability)?.displayName ?: "Unavailable"

    fun runCommandDetailed(command: String): PrivilegeCommandResult {
        val backend = bestFor(PrivilegeCapability.SHELL)
            ?: return PrivilegeCommandResult(-1, "", "No shell-capable privilege backend is ready")
        return backend.runCommandDetailed(command)
    }

    companion object {
        val DEFAULT_ORDER = listOf(BackendId.SHIZUKU, BackendId.ADB, BackendId.DHIZUKU)

        @Volatile
        private var instance: PrivilegeManager? = null

        fun default(context: android.content.Context): PrivilegeManager =
            instance ?: synchronized(this) {
                instance ?: PrivilegeManager(
                    listOf(
                        ShizukuBackend(),
                        AdbBackend(),
                        DhizukuBackend(context.applicationContext),
                    ),
                ).also { instance = it }
            }
    }
}
