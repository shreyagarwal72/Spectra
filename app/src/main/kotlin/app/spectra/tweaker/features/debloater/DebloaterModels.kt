// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

/** UAD removal rating, in the order the list is sorted and filtered. */
enum class RemovalTier(val label: String) {
    RECOMMENDED("Recommended"),
    ADVANCED("Advanced"),
    EXPERT("Expert"),
    UNSAFE("Unsafe"),
    UNLISTED("Unlisted");

    /** Expert and Unsafe removals can break calls, boot or the UI. */
    val isRisky: Boolean get() = this == EXPERT || this == UNSAFE

    companion object {
        fun parse(raw: String?): RemovalTier =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNLISTED
    }
}

/** One entry of the Universal Android Debloater list. */
data class UadEntry(
    val list: String = "",
    val description: String = "",
    val dependencies: List<String> = emptyList(),
    val neededBy: List<String> = emptyList(),
    val labels: List<String> = emptyList(),
    val removal: String = "",
)

/** What can be done to a package for the current user. */
enum class DebloatAction(val verb: String, val past: String) {
    DISABLE("Disable", "Disabled"),
    ENABLE("Enable", "Enabled"),
    UNINSTALL("Uninstall", "Uninstalled"),
    RESTORE("Restore", "Restored");

    val inverse: DebloatAction
        get() = when (this) {
            DISABLE -> ENABLE
            ENABLE -> DISABLE
            UNINSTALL -> RESTORE
            RESTORE -> UNINSTALL
        }

    /** Actions that take something away and so are refused for protected packages. */
    val isDestructive: Boolean get() = this == DISABLE || this == UNINSTALL

    companion object {
        fun parse(raw: String?): DebloatAction? = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

/** A package on the device, merged with its UAD rating. */
data class PackageEntry(
    val packageName: String,
    val label: String,
    val versionName: String = "",
    val apkSize: Long = 0,
    val isSystem: Boolean = false,
    /** Installed for the current user (false = removed for the user but still on the device). */
    val installed: Boolean = true,
    val disabled: Boolean = false,
    val hasSystemUpdate: Boolean = false,
    val tier: RemovalTier = RemovalTier.UNLISTED,
    val listCategory: String = "",
    val description: String = "",
    val dependencies: List<String> = emptyList(),
    val neededBy: List<String> = emptyList(),
) {
    val canResetToFactory: Boolean get() = isSystem && hasSystemUpdate
    val inUadList: Boolean get() = tier != RemovalTier.UNLISTED || description.isNotBlank() || listCategory.isNotBlank()
    val links: List<String> by lazy { URL_REGEX.findAll(description).map { it.value }.distinct().toList() }

    /** True when [action] makes sense for the package's current state. */
    fun isEligibleFor(action: DebloatAction): Boolean = when (action) {
        DebloatAction.DISABLE -> installed && !disabled
        DebloatAction.ENABLE -> installed && disabled
        DebloatAction.UNINSTALL -> installed
        DebloatAction.RESTORE -> !installed
    }

    private companion object {
        val URL_REGEX = Regex("""https?://[^\s)\]>]+""")
    }
}

/** Outcome of one package operation. */
data class OpResult(
    val packageName: String,
    val success: Boolean,
    val message: String = "",
    val status: Int = STATUS_NONE,
) {
    companion object {
        const val STATUS_NONE = 0

        /** The installer didn't answer within the time limit. */
        const val STATUS_NO_RESULT = -1000

        /** The call threw before the installer ran (missing hidden API, dead binder, ...). */
        const val STATUS_EXCEPTION = -1001
    }
}

data class BatchItem(val packageName: String, val action: DebloatAction)

/** A finished batch, kept so it can be undone later. */
data class BatchRecord(
    val id: Long,
    val time: Long,
    val title: String,
    val items: List<BatchItem>,
)

enum class StateFilter(val label: String) {
    ANY("Any"),
    ENABLED("Enabled"),
    DISABLED("Disabled"),
    REMOVED("Removed"),
}

data class FilterState(
    val query: String = "",
    /** Null = every tier. */
    val tier: RemovalTier? = RemovalTier.RECOMMENDED,
    val state: StateFilter = StateFilter.ANY,
    /** Null = every UAD list (Google, Oem, Carrier, ...). */
    val listName: String? = null,
)

data class DependencyWarning(val packageName: String, val neededBy: List<String>)

/** A batch waiting for the user's confirmation. */
data class PendingAction(
    val action: DebloatAction,
    val packages: List<String>,
    val riskyCount: Int,
    val unsafeCount: Int,
    val skippedProtected: Int,
    val canResetToFactory: Boolean,
    val dependencyWarnings: List<DependencyWarning>,
)

data class BatchProgress(val done: Int, val total: Int, val current: String)

data class BatchSummary(
    val title: String,
    val total: Int,
    val succeeded: Int,
    val failed: List<OpResult>,
    val stopped: Boolean,
)

data class BackupItem(val packageName: String, val state: BackupState)

enum class BackupState { DISABLED, UNINSTALLED }

data class ImportPreview(
    val ops: List<BatchItem>,
    val alreadyDone: Int,
    val notOnDevice: Int,
    val skippedProtected: Int,
    val format: String,
)

enum class UadSource { NETWORK, CACHE, NONE }

data class UadSnapshot(
    val entries: Map<String, UadEntry>,
    val source: UadSource,
    val fetchedAt: Long,
    /** Why the list could not be refreshed, or null. */
    val error: String? = null,
)
