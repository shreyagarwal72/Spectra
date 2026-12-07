// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector

const val CC_STYLE_15 = "android15"
const val CC_STYLE_17 = "android17"

/** A toggle has an on/off state; an action just does something when tapped. */
enum class CcKind { TOGGLE, ACTION }

class CcTileSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val iconOff: ImageVector = icon,
    val kind: CcKind = CcKind.TOGGLE,
    val defaultWide: Boolean = false,
    /** Tiles with a details page show a chevron in the Android 15 style. */
    val hasDetails: Boolean = false,
)

/** One slot in the grid: a tile id and whether it spans two of the four columns. */
data class CcLayoutItem(val id: String, val wide: Boolean)

object CcTiles {
    const val INTERNET = "internet"
    const val DATA = "data"
    const val BLUETOOTH = "bluetooth"
    const val DND = "dnd"
    const val FLASHLIGHT = "flashlight"
    const val AIRPLANE = "airplane"
    const val ROTATE = "rotate"
    const val LOCATION = "location"
    const val HOTSPOT = "hotspot"
    const val SAVER = "saver"
    const val DARK = "dark"
    const val NFC = "nfc"
    const val CAST = "cast"
    const val ALARM = "alarm"
    const val SCREENSHOT = "screenshot"
    const val FONT = "font"
    const val LOCK = "lock"
    const val POWER = "power"

    val all: List<CcTileSpec> = listOf(
        CcTileSpec(INTERNET, "Internet", Icons.Rounded.Wifi, Icons.Rounded.WifiOff, defaultWide = true, hasDetails = true),
        CcTileSpec(BLUETOOTH, "Bluetooth", Icons.Rounded.Bluetooth, Icons.Rounded.BluetoothDisabled, defaultWide = true, hasDetails = true),
        CcTileSpec(DND, "Do Not Disturb", Icons.Rounded.DoNotDisturbOn, defaultWide = true, hasDetails = true),
        CcTileSpec(DARK, "Dark theme", Icons.Rounded.DarkMode, defaultWide = true),
        CcTileSpec(FLASHLIGHT, "Flashlight", Icons.Rounded.FlashlightOn, Icons.Rounded.FlashlightOff),
        CcTileSpec(AIRPLANE, "Airplane mode", Icons.Rounded.AirplanemodeActive),
        CcTileSpec(ROTATE, "Auto-rotate", Icons.Rounded.ScreenRotation),
        CcTileSpec(SAVER, "Battery Saver", Icons.Rounded.BatterySaver),
        CcTileSpec(LOCATION, "Location", Icons.Rounded.LocationOn, Icons.Rounded.LocationOff),
        CcTileSpec(DATA, "Mobile data", Icons.Rounded.SignalCellularAlt),
        CcTileSpec(HOTSPOT, "Hotspot", Icons.Rounded.WifiTethering, hasDetails = true),
        CcTileSpec(NFC, "NFC", Icons.Rounded.Nfc),
        CcTileSpec(CAST, "Cast", Icons.Rounded.Cast, kind = CcKind.ACTION),
        CcTileSpec(ALARM, "Alarm", Icons.Rounded.Alarm, kind = CcKind.ACTION),
        CcTileSpec(SCREENSHOT, "Screenshot", Icons.Rounded.Screenshot, kind = CcKind.ACTION),
        CcTileSpec(FONT, "Font size", Icons.Rounded.TextFields, kind = CcKind.ACTION),
        CcTileSpec(LOCK, "Lock screen", Icons.Rounded.Lock, kind = CcKind.ACTION),
        CcTileSpec(POWER, "Power menu", Icons.Rounded.PowerSettingsNew, kind = CcKind.ACTION),
    )

    private val byId: Map<String, CcTileSpec> = all.associateBy { it.id }

    fun get(id: String): CcTileSpec? = byId[id]

    /** Android 17 follows the new look: two rows of wide pills, then rows of four small tiles. */
    private val default17 = listOf(
        CcLayoutItem(INTERNET, true), CcLayoutItem(BLUETOOTH, true),
        CcLayoutItem(DND, true), CcLayoutItem(DARK, true),
        CcLayoutItem(FLASHLIGHT, false), CcLayoutItem(AIRPLANE, false),
        CcLayoutItem(ROTATE, false), CcLayoutItem(SAVER, false),
        CcLayoutItem(CAST, false), CcLayoutItem(ALARM, false),
        CcLayoutItem(LOCATION, false), CcLayoutItem(SCREENSHOT, false),
    )

    /** Android 15 follows the classic look: every tile is wide, two per row. */
    private val default15 = listOf(
        CcLayoutItem(INTERNET, true), CcLayoutItem(BLUETOOTH, true),
        CcLayoutItem(FLASHLIGHT, true), CcLayoutItem(DND, true),
        CcLayoutItem(ALARM, true), CcLayoutItem(AIRPLANE, true),
        CcLayoutItem(SAVER, true), CcLayoutItem(HOTSPOT, true),
    )

    fun defaultLayout(style: String): List<CcLayoutItem> = if (style == CC_STYLE_15) default15 else default17

    /** "internet:w,flashlight:s" -> list. Unknown ids and duplicates are dropped. */
    fun parse(raw: String, style: String): List<CcLayoutItem> {
        if (raw.isBlank()) return defaultLayout(style)
        val seen = HashSet<String>()
        val out = ArrayList<CcLayoutItem>()
        for (part in raw.split(',')) {
            val bits = part.split(':')
            val id = bits.getOrNull(0)?.trim().orEmpty()
            if (id.isEmpty() || get(id) == null || !seen.add(id)) continue
            out += CcLayoutItem(id, bits.getOrNull(1)?.trim() == "w")
        }
        return out
    }

    fun serialize(items: List<CcLayoutItem>): String =
        items.joinToString(",") { it.id + ":" + if (it.wide) "w" else "s" }

    /** Splits the list into rows of at most four columns (wide = 2, small = 1). */
    fun packRows(items: List<CcLayoutItem>): List<List<CcLayoutItem>> {
        val rows = ArrayList<List<CcLayoutItem>>()
        var current = ArrayList<CcLayoutItem>()
        var used = 0
        for (item in items) {
            val span = if (item.wide) 2 else 1
            if (used + span > 4) {
                rows += current
                current = ArrayList()
                used = 0
            }
            current += item
            used += span
        }
        if (current.isNotEmpty()) rows += current
        return rows
    }
}
