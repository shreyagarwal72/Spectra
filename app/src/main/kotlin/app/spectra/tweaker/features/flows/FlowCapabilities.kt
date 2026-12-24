// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.flows

/** Distribution flavor availability for a flow trigger, condition, or action. */
enum class FlowFlavor {
    BOTH,
    GITHUB_ONLY,
    PLAY_SAFE,
}

/** Capability and requirement declaration for any flow element (trigger, condition, or action). */
data class FlowCapabilitySpec(
    val id: String,
    val permissions: List<String> = emptyList(),
    val needsShizuku: Boolean = false,
    val needsAccessibility: Boolean = false,
    val needsNotificationListener: Boolean = false,
    val minSdk: Int = 26,
    val flavor: FlowFlavor = FlowFlavor.BOTH,
    val dangerous: Boolean = false,
)

/** Spectra-owned feature exposed to Flows as triggers, conditions, and/or actions. */
data class SpectraFeatureEntry(
    val id: String,
    val displayName: String,
    val triggers: List<String> = emptyList(),
    val conditions: List<String> = emptyList(),
    val actions: List<String> = emptyList(),
    val needsShizuku: Boolean = false,
    val needsAccessibility: Boolean = false,
    val needsNotificationListener: Boolean = false,
)

/**
 * Pure Kotlin capability registry for triggers, conditions, and actions.
 * Drives flavor gating (e.g. Play Store excludes SMS/call-log/dangerous shell),
 * per-flow dangerous-action approval, and onboarding requirement checks.
 */
object FlowCapabilityRegistry {
    private val dangerousActionKeywords = listOf(
        "SHELL", "UNINSTALL", "CLEAR_DATA", "DELETE_FILE", "SMS", "CALL", "REBOOT", "SHUTDOWN",
    )

    private val githubOnlyKeywords = listOf(
        "SMS", "CALL_LOG", "CALL_PHONE", "SEND_SMS",
    )

    private val shizukuKeywords = listOf(
        "SHELL", "FREEZE", "UNFREEZE", "UNINSTALL", "CLEAR_DATA", "GRANT_PERM", "REVOKE_PERM",
        "TEMP_PERM", "CHARGE_LIMIT", "DISPLAY_SCALING", "PRIVATE_DNS", "MOBILE_DATA", "AIRPLANE",
        "NFC_TOGGLE", "HOTSPOT", "FORCE_STOP", "DISABLE_APP", "ENABLE_APP",
    )

    private val accessibilityKeywords = listOf(
        "BACK_TAP", "TWIST_GESTURE", "APP_OPENED", "APP_CLOSED", "CLICK_UI", "LOCK_SCREEN",
        "GLOBAL_ACTION", "SCREENSHOT", "TAKE_SCREENSHOT", "POWER_MENU",
    )

    private val notifListenerKeywords = listOf(
        "NOTIFICATION_POSTED", "NOTIFICATION_HUB", "DISMISS_NOTIFICATION", "MEDIA_STARTED", "MEDIA_STOPPED",
    )

    fun forTrigger(name: String): FlowCapabilitySpec = FlowCapabilitySpec(
        id = "trigger:$name",
        needsShizuku = shizukuKeywords.any { name.contains(it, ignoreCase = true) },
        needsAccessibility = accessibilityKeywords.any { name.contains(it, ignoreCase = true) },
        needsNotificationListener = notifListenerKeywords.any { name.contains(it, ignoreCase = true) },
        flavor = if (githubOnlyKeywords.any { name.contains(it, ignoreCase = true) }) FlowFlavor.GITHUB_ONLY else FlowFlavor.BOTH,
    )

    fun forCondition(name: String): FlowCapabilitySpec = FlowCapabilitySpec(
        id = "condition:$name",
        needsShizuku = name.contains("SHIZUKU", ignoreCase = true) || name.contains("FROZEN", ignoreCase = true),
        needsAccessibility = name.contains("FOREGROUND_APP", ignoreCase = true),
        needsNotificationListener = name.contains("MEDIA_IS_PLAYING", ignoreCase = true),
        flavor = if (githubOnlyKeywords.any { name.contains(it, ignoreCase = true) }) FlowFlavor.GITHUB_ONLY else FlowFlavor.BOTH,
    )

    fun forAction(name: String): FlowCapabilitySpec = FlowCapabilitySpec(
        id = "action:$name",
        needsShizuku = shizukuKeywords.any { name.contains(it, ignoreCase = true) },
        needsAccessibility = accessibilityKeywords.any { name.contains(it, ignoreCase = true) },
        needsNotificationListener = notifListenerKeywords.any { name.contains(it, ignoreCase = true) },
        flavor = if (githubOnlyKeywords.any { name.contains(it, ignoreCase = true) }) FlowFlavor.GITHUB_ONLY else FlowFlavor.BOTH,
        dangerous = dangerousActionKeywords.any { name.contains(it, ignoreCase = true) },
    )

    fun isDangerousAction(name: String): Boolean = forAction(name).dangerous

    fun isAllowedInFlavor(spec: FlowCapabilitySpec, isPlayStore: Boolean): Boolean =
        !isPlayStore || spec.flavor != FlowFlavor.GITHUB_ONLY

    fun allTriggers(): List<FlowCapabilitySpec> = FlowTrigger.entries.map { forTrigger(it.name) }
    fun allConditions(): List<FlowCapabilitySpec> = FlowConditionType.entries.map { forCondition(it.name) }
    fun allActions(): List<FlowCapabilitySpec> = FlowAction.entries.map { forAction(it.name) }
}

/** Registry of Spectra's own built-in features exposed to Flows. */
object SpectraFeatureRegistry {
    val features: List<SpectraFeatureEntry> = listOf(
        SpectraFeatureEntry("back_tap", "Back Tap", triggers = listOf("BACK_TAP"), needsAccessibility = true),
        SpectraFeatureEntry("flip_to_dnd", "Flip to DND", triggers = listOf("FLIP_TO_DND")),
        SpectraFeatureEntry("motion_alert", "Motion Alert", triggers = listOf("SHAKE_DETECTED", "PROXIMITY_WAVE")),
        SpectraFeatureEntry("intruder_selfie", "Intruder Selfie", triggers = listOf("WRONG_UNLOCK_ATTEMPT")),
        SpectraFeatureEntry("sos", "SOS Emergency", actions = listOf("SOS_TRIGGER")),
        SpectraFeatureEntry("notification_hub", "Notification Hub", triggers = listOf("NOTIFICATION_POSTED"), needsNotificationListener = true),
        SpectraFeatureEntry("freezer", "App Freezer", conditions = listOf("APP_IS_FROZEN"), needsShizuku = true),
        SpectraFeatureEntry("temp_permissions", "Temp Permissions", needsShizuku = true),
        SpectraFeatureEntry("charge_limit", "Charge Alarm", triggers = listOf("CHARGE_LIMIT_REACHED"), needsShizuku = true),
        SpectraFeatureEntry("universal_pip", "Universal PiP"),
        SpectraFeatureEntry("volume_panel", "Volume Panel"),
        SpectraFeatureEntry("display_scaling", "Display Scaling", needsShizuku = true),
        SpectraFeatureEntry("power_menu", "Power Menu", needsAccessibility = true),
    )

    fun byId(id: String): SpectraFeatureEntry? = features.firstOrNull { it.id == id }
}
