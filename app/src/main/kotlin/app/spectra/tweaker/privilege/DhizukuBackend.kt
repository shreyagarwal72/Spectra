// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.privilege

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Dhizuku backend exposing DEVICE_OWNER capability only (no shell).
 * Activation is strictly opt-in because device-owner status is hard to undo and
 * requires no accounts or secondary users (clone profiles / Private Space).
 */
class DhizukuBackend(private val context: Context) : PrivilegeBackend {
    override val id: BackendId = BackendId.DHIZUKU
    override val displayName: String = "Dhizuku"
    override val capabilities: Set<PrivilegeCapability> = setOf(PrivilegeCapability.DEVICE_OWNER)

    override fun state(): BackendState {
        val installed = runCatching {
            context.packageManager.getPackageInfo(PACKAGE_NAME, 0)
            true
        }.getOrDefault(false)
        if (!installed) return BackendState.NOT_INSTALLED

        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val isOwner = runCatching { dpm?.isDeviceOwnerApp(PACKAGE_NAME) == true }.getOrDefault(false)
        if (!isOwner) return BackendState.NOT_ACTIVATED

        // Until io.github.iamr0s:Dhizuku-API is bundled, report PERMISSION_NEEDED when active.
        return BackendState.PERMISSION_NEEDED
    }

    override fun runCommandDetailed(command: String): PrivilegeCommandResult =
        PrivilegeCommandResult(-1, "", "Dhizuku does not provide a shell backend")

    companion object {
        const val PACKAGE_NAME = "com.rosan.dhizuku"
        const val RECEIVER_COMPONENT = "com.rosan.dhizuku/.server.DhizukuDAReceiver"
        const val ACTIVATION_COMMAND = "dpm set-device-owner --user 0 $RECEIVER_COMPONENT"

        val ACTIVATION_WARNINGS = listOf(
            "Remove all Google/work accounts and secondary users (including Private Space / app clones) before activation.",
            "Device-owner status persists across reboots and is difficult to undo without removing Dhizuku properly.",
            "Some OEM devices report freezes or lost work profiles after activation — proceed only if you understand the risk.",
        )

        fun receiverComponent(): ComponentName =
            ComponentName(PACKAGE_NAME, "com.rosan.dhizuku.server.DhizukuDAReceiver")
    }
}
