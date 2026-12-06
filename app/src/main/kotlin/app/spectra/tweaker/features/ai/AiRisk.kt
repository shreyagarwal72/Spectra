// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

/** Pure risk rules: when a call needs the user, which settings are off-limits, which paths may be touched. */
object AiRisk {
    /** T0 never asks. T1 asks unless a Trust Session is active. T2 always asks. */
    fun needsConfirm(tier: AiTier, sessionActive: Boolean): Boolean = when (tier) {
        AiTier.T0_READ -> false
        AiTier.T1_REVERSIBLE -> !sessionActive
        AiTier.T2_DESTRUCTIVE -> true
    }

    /** Settings the assistant may never write (debugging, accessibility, input, lock, location, DNS has its own tool). */
    private val BLOCKED_KEYS = setOf(
        "adb_enabled", "adb_wifi_enabled", "development_settings_enabled", "device_provisioned", "user_setup_complete",
        "install_non_market_apps", "accessibility_enabled", "enabled_accessibility_services", "enabled_notification_listeners",
        "enabled_input_methods", "default_input_method", "location_mode", "location_providers_allowed",
        "private_dns_mode", "private_dns_specifier", "lockscreen_disabled", "lock_screen_lock_after_timeout",
        "airplane_mode_on", "package_verifier_enable", "verifier_verify_adb_installs", "global_http_proxy_host",
        "global_http_proxy_port", "zen_mode",
    )

    fun isBlockedSetting(key: String): Boolean {
        val k = key.trim().lowercase()
        return k in BLOCKED_KEYS || k.startsWith("lock_") || k.startsWith("lockscreen")
    }

    fun isValidSettingValue(v: String): Boolean = v.length <= 200 && v.none { it == '\n' || it == '\r' || it == '\u0000' }

    private val PATH_REGEX = Regex("^/(sdcard|storage/emulated/0)/[^\\u0000\\n\\r]+$")

    /**
     * Returns the cleaned shared-storage path, or null when it is not allowed. The path must sit at least
     * two levels below the storage root (so /sdcard/Download is refused but /sdcard/Download/a.zip is not),
     * have no ".." and no trailing slash.
     */
    fun cleanStoragePath(raw: String): String? {
        val p = raw.trim().trimEnd('/')
        if (!PATH_REGEX.matches(p)) return null
        val rel = p.removePrefix("/sdcard/").removePrefix("/storage/emulated/0/")
        val parts = rel.split('/')
        if (parts.any { it.isEmpty() || it == ".." || it == "." }) return null
        if (parts.size < 2) return null
        return p
    }
}
