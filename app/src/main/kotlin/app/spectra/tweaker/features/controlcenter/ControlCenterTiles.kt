// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Work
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
    /** Shorter name for the narrow wide-tile text column. */
    val shortLabel: String = label,
)

/**
 * One slot in the grid: a tile id and its size. Small = 1x1, wide = 2x1, large = 2x2 (Android 17
 * only; a large tile is always also wide).
 */
data class CcLayoutItem(val id: String, val wide: Boolean, val large: Boolean = false) {
    /** Small -> wide -> large -> small, used by the editor. */
    fun nextSize(allowLarge: Boolean): CcLayoutItem = when {
        large -> copy(wide = false, large = false)
        wide -> if (allowLarge) copy(large = true) else copy(wide = false)
        else -> copy(wide = true, large = false)
    }
}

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
    const val PRIVATE_DNS = "private_dns"
    const val INVERSION = "inversion"
    const val NIGHT_LIGHT = "night"
    const val EXTRA_DIM = "reduce_brightness"
    const val ONE_HANDED = "onehanded"
    const val MIC_ACCESS = "mictoggle"
    const val CAMERA_ACCESS = "cameratoggle"
    const val DEVICE_CONTROLS = "controls"
    const val QR_SCANNER = "qr_code_scanner"
    const val SCREEN_RECORD = "screenrecord"
    const val WORK_PROFILE = "work"

    /** Tiles of other apps (from the system tile list) are ids like "c!pkg!cls". */
    const val CUSTOM_PREFIX = "c!"

    val all: List<CcTileSpec> = listOf(
        CcTileSpec(INTERNET, "Internet", Icons.Rounded.Wifi, Icons.Rounded.WifiOff, defaultWide = true, hasDetails = true),
        CcTileSpec(BLUETOOTH, "Bluetooth", Icons.Rounded.Bluetooth, Icons.Rounded.BluetoothDisabled, defaultWide = true, hasDetails = true),
        CcTileSpec(DND, "Do Not Disturb", Icons.Rounded.DoNotDisturbOn, defaultWide = true, hasDetails = true, shortLabel = "DND"),
        CcTileSpec(DARK, "Dark theme", Icons.Rounded.DarkMode, defaultWide = true, shortLabel = "Dark"),
        CcTileSpec(FLASHLIGHT, "Flashlight", Icons.Rounded.FlashlightOn, Icons.Rounded.FlashlightOff, hasDetails = true),
        CcTileSpec(AIRPLANE, "Airplane mode", Icons.Rounded.AirplanemodeActive, shortLabel = "Airplane"),
        CcTileSpec(ROTATE, "Auto-rotate", Icons.Rounded.ScreenRotation),
        CcTileSpec(SAVER, "Battery Saver", Icons.Rounded.BatterySaver, shortLabel = "Saver"),
        CcTileSpec(LOCATION, "Location", Icons.Rounded.LocationOn, Icons.Rounded.LocationOff),
        CcTileSpec(DATA, "Mobile data", Icons.Rounded.SignalCellularAlt),
        CcTileSpec(HOTSPOT, "Hotspot", Icons.Rounded.WifiTethering, hasDetails = true),
        CcTileSpec(NFC, "NFC", Icons.Rounded.Nfc),
        CcTileSpec(PRIVATE_DNS, "Private DNS", Icons.Rounded.Dns, shortLabel = "DNS"),
        CcTileSpec(INVERSION, "Color inversion", Icons.Rounded.InvertColors, shortLabel = "Invert"),
        CcTileSpec(NIGHT_LIGHT, "Night Light", Icons.Rounded.NightlightRound, shortLabel = "Night"),
        CcTileSpec(EXTRA_DIM, "Extra dim", Icons.Rounded.BrightnessLow, shortLabel = "Extra dim"),
        CcTileSpec(ONE_HANDED, "One-handed", Icons.Rounded.Smartphone, shortLabel = "1-handed"),
        CcTileSpec(MIC_ACCESS, "Mic access", Icons.Rounded.Mic, Icons.Rounded.MicOff, shortLabel = "Mic"),
        CcTileSpec(CAMERA_ACCESS, "Camera access", Icons.Rounded.Videocam, Icons.Rounded.VideocamOff, shortLabel = "Camera"),
        CcTileSpec(DEVICE_CONTROLS, "Device controls", Icons.Rounded.DevicesOther, kind = CcKind.ACTION, shortLabel = "Controls"),
        CcTileSpec(QR_SCANNER, "QR scanner", Icons.Rounded.QrCodeScanner, kind = CcKind.ACTION, shortLabel = "QR scan"),
        CcTileSpec(SCREEN_RECORD, "Screen record", Icons.Rounded.FiberManualRecord, kind = CcKind.ACTION, shortLabel = "Record"),
        CcTileSpec(WORK_PROFILE, "Work profile", Icons.Rounded.Work, kind = CcKind.ACTION, shortLabel = "Work"),
        CcTileSpec(CAST, "Cast", Icons.Rounded.Cast, kind = CcKind.ACTION),
        CcTileSpec(ALARM, "Alarm", Icons.Rounded.Alarm, kind = CcKind.ACTION),
        CcTileSpec(SCREENSHOT, "Screenshot", Icons.Rounded.Screenshot, kind = CcKind.ACTION),
        CcTileSpec(FONT, "Font size", Icons.Rounded.TextFields, kind = CcKind.ACTION),
        CcTileSpec(LOCK, "Lock screen", Icons.Rounded.Lock, kind = CcKind.ACTION),
        CcTileSpec(POWER, "Power menu", Icons.Rounded.PowerSettingsNew, kind = CcKind.ACTION),
    )

    private val byId: Map<String, CcTileSpec> = all.associateBy { it.id }

    /** Section titles of the "Add tiles" area in the editor, in display order. */
    val categories = listOf("Connectivity", "Display", "Privacy", "Utilities")

    fun categoryOf(id: String): String = when (id) {
        INTERNET, DATA, BLUETOOTH, HOTSPOT, NFC, AIRPLANE, CAST, PRIVATE_DNS -> "Connectivity"
        DARK, NIGHT_LIGHT, EXTRA_DIM, INVERSION, ROTATE, FONT, ONE_HANDED -> "Display"
        DND, LOCATION, MIC_ACCESS, CAMERA_ACCESS -> "Privacy"
        else -> "Utilities"
    }

    /** Set by the controller so other apps' tiles can show their real name. */
    @Volatile var labelResolver: ((pkg: String, cls: String) -> String?)? = null

    private val customCache = java.util.concurrent.ConcurrentHashMap<String, CcTileSpec>()

    fun isCustom(id: String) = id.startsWith(CUSTOM_PREFIX)

    /** "c!pkg!cls" -> component name "pkg/cls", or null. */
    fun customComponent(id: String): String? {
        if (!isCustom(id)) return null
        val bits = id.removePrefix(CUSTOM_PREFIX).split('!')
        if (bits.size != 2 || bits[0].isBlank() || bits[1].isBlank()) return null
        return bits[0] + "/" + bits[1]
    }

    fun get(id: String): CcTileSpec? {
        byId[id]?.let { return it }
        val comp = customComponent(id) ?: return null
        customCache[id]?.let { return it }
        val (pkg, cls) = comp.split('/')
        val label = labelResolver?.invoke(pkg, cls) ?: cls.substringAfterLast('.').removeSuffix("TileService").removeSuffix("Tile").ifBlank { pkg }
        val spec = CcTileSpec(id, label, Icons.Rounded.Extension, kind = CcKind.ACTION)
        if (labelResolver != null) customCache[id] = spec
        return spec
    }

    /** Maps the phone's own tile list (Settings.Secure sysui_qs_tiles) onto Spectra tiles, in order. */
    fun fromSystemSpecs(raw: String?, style: String): List<CcLayoutItem> =
        fromSystemSpecsOrNull(raw, style) ?: defaultLayout(style)

    /**
     * Maps the phone's own tile list (Settings.Secure sysui_qs_tiles) onto Spectra tiles without
     * falling back to the default layout. Returns null if nothing could be mapped.
     */
    fun fromSystemSpecsOrNull(raw: String?, style: String): List<CcLayoutItem>? {
        val ids = ArrayList<String>()
        for (spec in raw.orEmpty().split(',')) {
            val t = spec.trim()
            if (t.isEmpty() || t == "null") continue
            val id = when {
                t == "wifi" || t == "internet" -> INTERNET
                t == "cell" || t == "mobile_data" -> DATA
                t == "bt" || t == "bluetooth" -> BLUETOOTH
                t == "dnd" || t == "modes" -> DND
                t == "screenshot" -> SCREENSHOT
                t == "location_tile" -> LOCATION
                t == "flashlight" -> FLASHLIGHT
                t == "airplane" -> AIRPLANE
                t == "rotation" -> ROTATE
                t == "location" -> LOCATION
                t == "hotspot" -> HOTSPOT
                t == "battery" || t == "saver" -> SAVER
                t == "dark" -> DARK
                t == "nfc" -> NFC
                t == "cast" -> CAST
                t == "alarm" -> ALARM
                t == "controls" -> DEVICE_CONTROLS
                t == "inversion" -> INVERSION
                t == "night" -> NIGHT_LIGHT
                t == "reduce_brightness" -> EXTRA_DIM
                t == "qr_code_scanner" -> QR_SCANNER
                t == "screenrecord" -> SCREEN_RECORD
                t == "onehanded" -> ONE_HANDED
                t == "font_scaling" -> FONT
                t == "work" -> WORK_PROFILE
                t == "mictoggle" -> MIC_ACCESS
                t == "cameratoggle" -> CAMERA_ACCESS
                t.startsWith("custom(") && t.endsWith(")") -> {
                    val comp = t.removePrefix("custom(").removeSuffix(")")
                    val pkg = comp.substringBefore('/')
                    var cls = comp.substringAfter('/', "")
                    if (cls.startsWith(".")) cls = pkg + cls
                    if (pkg.isBlank() || cls.isBlank()) null else CUSTOM_PREFIX + pkg + "!" + cls
                }
                else -> null
            } ?: continue
            if (id !in ids) ids += id
        }
        if (ids.isEmpty()) return null
        return ids.mapIndexed { i, id ->
            val wide = if (style == CC_STYLE_15) true else i < 4
            CcLayoutItem(id, wide)
        }
    }

    /** System tile specs from sysui_qs_tiles that have no Spectra tile (shown to the user after a copy). */
    fun unmappedSystemSpecs(raw: String?): List<String> {
        val mapped = setOf(
            "wifi", "internet", "cell", "mobile_data", "bt", "bluetooth", "dnd", "modes", "battery", "font_scaling",
            "screenshot", "location_tile", "flashlight", "airplane", "rotation", "location", "hotspot", "saver",
            "dark", "nfc", "cast", "alarm", "controls", "inversion", "night", "reduce_brightness",
            "qr_code_scanner", "screenrecord", "onehanded", "work", "mictoggle", "cameratoggle",
        )
        return raw.orEmpty().split(',').map { it.trim() }
            .filter { it.isNotEmpty() && it !in mapped && !(it.startsWith("custom(") && it.endsWith(")")) }
    }

    /**
     * Spectra layout -> sysui_qs_tiles. Spectra-only tiles (lock, power, private DNS) have no stock
     * system tile and are skipped; app tiles go back as custom(pkg/cls).
     */
    fun toSystemSpecs(items: List<CcLayoutItem>): String = items.mapNotNull { item ->
        when (item.id) {
            INTERNET -> "internet"
            DATA -> "cell"
            BLUETOOTH -> "bt"
            DND -> "dnd"
            FLASHLIGHT -> "flashlight"
            AIRPLANE -> "airplane"
            ROTATE -> "rotation"
            LOCATION -> "location"
            HOTSPOT -> "hotspot"
            SAVER -> "saver"
            DARK -> "dark"
            NFC -> "nfc"
            CAST -> "cast"
            ALARM -> "alarm"
            FONT -> "font_scaling"
            INVERSION, NIGHT_LIGHT, EXTRA_DIM, ONE_HANDED, MIC_ACCESS, CAMERA_ACCESS,
            DEVICE_CONTROLS, QR_SCANNER, SCREEN_RECORD, WORK_PROFILE -> item.id // same name as the system spec
            else -> if (item.id.startsWith(CUSTOM_PREFIX)) {
                val rest = item.id.removePrefix(CUSTOM_PREFIX)
                val pkg = rest.substringBefore('!')
                val cls = rest.substringAfter('!', "")
                if (pkg.isBlank() || cls.isBlank()) null else "custom($pkg/$cls)"
            } else null
        }
    }.distinct().joinToString(",")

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
            val size = bits.getOrNull(1)?.trim()
            val large = size == "l" && style != CC_STYLE_15
            out += CcLayoutItem(id, wide = size == "w" || size == "l", large = large)
        }
        return out
    }

    fun serialize(items: List<CcLayoutItem>): String =
        items.joinToString(",") { it.id + ":" + when { it.large -> "l"; it.wide -> "w"; else -> "s" } }

    /** Greedy packing of non-large items into rows of [columns] (wide = 2, small = 1). */
    fun packInto(items: List<CcLayoutItem>, columns: Int): List<List<CcLayoutItem>> {
        val rows = ArrayList<List<CcLayoutItem>>()
        var current = ArrayList<CcLayoutItem>()
        var used = 0
        for (item in items) {
            val span = if (item.wide) 2 else 1
            if (used + span > columns && current.isNotEmpty()) {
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

    /**
     * Splits the list into rows of four columns. A large (2x2) tile starts its own double-height
     * row: it takes the left half and the tiles after it fill a 2x2 area on its right.
     */
    fun packRows(items: List<CcLayoutItem>): List<List<CcLayoutItem>> {
        val rows = ArrayList<List<CcLayoutItem>>()
        val plain = ArrayList<CcLayoutItem>()
        var large: CcLayoutItem? = null
        val side = ArrayList<CcLayoutItem>()

        fun flushPlain() {
            if (plain.isNotEmpty()) { rows += packInto(plain, 4); plain.clear() }
        }
        fun flushLarge() {
            large?.let { rows += listOf(it) + side }
            large = null
            side.clear()
        }

        for (item in items) {
            if (item.large) {
                flushLarge(); flushPlain()
                large = item
                continue
            }
            if (large != null) {
                if (packInto(side + item, 2).size <= 2) { side += item; continue }
                flushLarge()
            }
            plain += item
        }
        flushLarge(); flushPlain()
        return rows
    }

    /** True when a packed row is a double-height row led by a large tile. */
    fun isLargeRow(row: List<CcLayoutItem>): Boolean = row.firstOrNull()?.large == true

    /** Rows per quick settings page, like the stock Android 17 shade (a large row counts twice). */
    const val ROWS_PER_PAGE = 4

    /** Splits the packed rows into pages of [rowsPerPage] row-heights each (at least one page). */
    fun packPages(items: List<CcLayoutItem>, rowsPerPage: Int = ROWS_PER_PAGE): List<List<List<CcLayoutItem>>> {
        val rows = packRows(items)
        if (rows.isEmpty()) return listOf(emptyList())
        val pages = ArrayList<List<List<CcLayoutItem>>>()
        var page = ArrayList<List<CcLayoutItem>>()
        var used = 0
        for (row in rows) {
            val h = if (isLargeRow(row)) 2 else 1
            if (used + h > rowsPerPage && page.isNotEmpty()) {
                pages += page
                page = ArrayList()
                used = 0
            }
            page += row
            used += h
        }
        if (page.isNotEmpty()) pages += page
        return pages
    }
}
