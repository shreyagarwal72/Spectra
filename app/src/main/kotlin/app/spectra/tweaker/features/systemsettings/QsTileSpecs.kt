// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.systemsettings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.service.quicksettings.TileService

/** One entry of Settings.Secure sysui_qs_tiles: a stock spec ("wifi") or custom(pkg/cls). */
data class QsTileEntry(val spec: String, val label: String) {
    val isCustom: Boolean get() = spec.startsWith("custom(")
}

/** Stock Pixel / AOSP tile spec names and readable labels. */
object QsTileSpecs {
    val STOCK: Map<String, String> = linkedMapOf(
        "internet" to "Internet", "wifi" to "Wi-Fi", "cell" to "Mobile data", "bt" to "Bluetooth",
        "flashlight" to "Flashlight", "dnd" to "Do Not Disturb", "modes" to "Modes", "alarm" to "Alarm",
        "airplane" to "Airplane mode", "rotation" to "Auto-rotate", "location" to "Location",
        "hotspot" to "Hotspot", "saver" to "Battery saver", "battery" to "Battery saver (old)",
        "dark" to "Dark theme", "night" to "Night Light", "nfc" to "NFC", "cast" to "Screen cast",
        "screenrecord" to "Screen record", "mictoggle" to "Microphone access", "cameratoggle" to "Camera access",
        "qr_code_scanner" to "QR code scanner", "wallet" to "Wallet", "controls" to "Device controls",
        "color_correction" to "Color correction", "inversion" to "Color inversion", "reduce_brightness" to "Extra dim",
        "onehanded" to "One-handed mode", "font_scaling" to "Font size", "hearing_devices" to "Hearing devices",
        "dream" to "Screen saver", "work" to "Work apps", "data_saver" to "Data saver", "location_tile" to "Location (old)",
        "record_issue" to "Record issue", "screenshot" to "Screenshot", "dataSaver" to "Data saver (old)",
        "user" to "User switcher",
    )

    fun label(spec: String, pm: PackageManager? = null): String {
        STOCK[spec]?.let { return it }
        if (spec.startsWith("custom(") && spec.endsWith(")")) {
            val comp = spec.removePrefix("custom(").removeSuffix(")")
            val pkg = comp.substringBefore('/')
            val appLabel = pm?.let { runCatching { it.getApplicationLabel(it.getApplicationInfo(pkg, 0)).toString() }.getOrNull() }
            val cls = comp.substringAfter('/').substringAfterLast('.')
            return (appLabel ?: pkg) + " · " + cls.removeSuffix("TileService").removeSuffix("Tile").ifBlank { cls }
        }
        return spec
    }

    fun parse(raw: String?, pm: PackageManager? = null): List<QsTileEntry> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().map { QsTileEntry(it, label(it, pm)) }

    fun serialize(entries: List<QsTileEntry>): String = entries.joinToString(",") { it.spec }

    /** Every app tile installed on the phone, as custom(pkg/cls) entries. */
    fun installedCustomTiles(context: Context): List<QsTileEntry> = runCatching {
        val pm = context.packageManager
        pm.queryIntentServices(Intent(TileService.ACTION_QS_TILE), 0).mapNotNull { ri ->
            val si = ri.serviceInfo ?: return@mapNotNull null
            val spec = "custom(${si.packageName}/${si.name})"
            val label = (runCatching { si.loadLabel(pm).toString() }.getOrNull() ?: si.name) +
                " · " + (runCatching { pm.getApplicationLabel(si.applicationInfo).toString() }.getOrNull() ?: si.packageName)
            QsTileEntry(spec, label)
        }.sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())
}
