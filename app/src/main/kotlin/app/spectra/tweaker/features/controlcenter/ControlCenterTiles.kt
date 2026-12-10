// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.service.quicksettings.TileService
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap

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
    const val COLOR_CORRECTION = "color_correction"
    const val HEARING_DEVICES = "hearing_devices"
    const val WALLET = "wallet"
    const val RECORD_ISSUE = "record_issue"
    const val RINGER_MODE = "ringermode"
    const val AUTO_BRIGHTNESS = "auto_brightness"
    const val DREAM = "dream"
    const val NOTES = "notes"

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
        CcTileSpec(COLOR_CORRECTION, "Color correction", Icons.Rounded.Contrast, kind = CcKind.ACTION, shortLabel = "Colors"),
        CcTileSpec(HEARING_DEVICES, "Hearing devices", Icons.Rounded.Hearing, kind = CcKind.ACTION, shortLabel = "Hearing"),
        CcTileSpec(WALLET, "Wallet", Icons.Rounded.Wallet, kind = CcKind.ACTION),
        CcTileSpec(RECORD_ISSUE, "Record issue", Icons.Rounded.BugReport, kind = CcKind.ACTION, shortLabel = "Bug"),
        CcTileSpec(RINGER_MODE, "Ringer", Icons.Rounded.NotificationsActive, Icons.Rounded.NotificationsOff, shortLabel = "Ringer"),
        CcTileSpec(AUTO_BRIGHTNESS, "Adaptive brightness", Icons.Rounded.BrightnessAuto, shortLabel = "Auto"),
        CcTileSpec(DREAM, "Screen saver", Icons.Rounded.Smartphone, kind = CcKind.ACTION, shortLabel = "Saver"),
        CcTileSpec(NOTES, "Notes", Icons.Rounded.EditNote, kind = CcKind.ACTION),
        CcTileSpec(CAST, "Cast", Icons.Rounded.Cast, kind = CcKind.ACTION),
        CcTileSpec(ALARM, "Alarm", Icons.Rounded.Alarm, kind = CcKind.ACTION),
        CcTileSpec(SCREENSHOT, "Screenshot", Icons.Rounded.Screenshot, kind = CcKind.ACTION),
        CcTileSpec(FONT, "Font size", Icons.Rounded.TextFields, kind = CcKind.ACTION),
        CcTileSpec(LOCK, "Lock screen", Icons.Rounded.Lock, kind = CcKind.ACTION),
        CcTileSpec(POWER, "Power menu", Icons.Rounded.PowerSettingsNew, kind = CcKind.ACTION),
    )

    private val byId: Map<String, CcTileSpec> = all.associateBy { it.id }

    /** Section titles of the "Add tiles" area in the editor, matching Pixel TileCategory order. */
    val categories = listOf("Connectivity", "Utilities", "Display", "Privacy", "Accessibility")

    fun categoryOf(id: String): String = when (id) {
        INTERNET, DATA, BLUETOOTH, HOTSPOT, NFC, AIRPLANE, CAST, PRIVATE_DNS -> "Connectivity"
        DARK, NIGHT_LIGHT, AUTO_BRIGHTNESS, ROTATE, DREAM -> "Display"
        DND, RINGER_MODE, LOCATION, MIC_ACCESS, CAMERA_ACCESS -> "Privacy"
        INVERSION, COLOR_CORRECTION, EXTRA_DIM, FONT, ONE_HANDED -> "Accessibility"
        else -> "Utilities"
    }

    data class DiscoveredCustomTile(
        val id: String,
        val spec: CcTileSpec,
        val isSystemOrOem: Boolean,
        val appLabel: String = "",
    )

    /** Discovers all installed 2nd-party (OEM/Google) and 3rd-party [TileService]s on the device. */
    fun discoverInstalledTiles(context: Context): List<DiscoveredCustomTile> {
        val pm = context.packageManager
        val intent = Intent(TileService.ACTION_QS_TILE)
        val flags = PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.GET_META_DATA
        val resolved = runCatching { pm.queryIntentServices(intent, flags) }.getOrDefault(emptyList())
        return resolved.mapNotNull { ri ->
            val si = ri.serviceInfo ?: return@mapNotNull null
            if (!si.enabled || !si.exported) return@mapNotNull null
            val id = CUSTOM_PREFIX + si.packageName + "!" + si.name
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: si.name.substringAfterLast('.').removeSuffix("TileService").removeSuffix("Tile").ifBlank { si.packageName }
            val appName = runCatching {
                si.applicationInfo?.let { pm.getApplicationLabel(it).toString() }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: si.packageName
            val spec = CcTileSpec(id, label, Icons.Rounded.Extension, kind = CcKind.ACTION)
            customCache[id] = spec
            val appFlags = si.applicationInfo?.flags ?: 0
            val isSys = (appFlags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            DiscoveredCustomTile(id = id, spec = spec, isSystemOrOem = isSys, appLabel = appName)
        }.distinctBy { it.id }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.spec.label.lowercase() }))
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
        val unmapped = ArrayList<String>()
        for (spec in raw.orEmpty().split(',')) {
            val t = spec.trim()
            if (t.isEmpty() || t == "null") continue
            val id = mapSystemSpec(t)
            if (id == null) {
                unmapped += t
                continue
            }
            if (id !in ids) ids += id
        }
        CcDebugState.unmappedTileSpecs.value = unmapped.distinct()
        if (ids.isEmpty()) return null
        return ids.mapIndexed { i, id ->
            val wide = if (style == CC_STYLE_15) true else i < 4
            CcLayoutItem(id, wide)
        }
    }

    internal fun mapSystemSpec(t: String): String? = when (t) {
        "wifi", "internet", "wlan" -> INTERNET
        "cell", "mobile_data", "mobiledata", "data" -> DATA
        "bt", "bluetooth" -> BLUETOOTH
        "dnd", "modes", "zen", "do_not_disturb" -> DND
        "ringermode", "ringer", "sound", "mute" -> RINGER_MODE
        "screenshot", "screen_capture" -> SCREENSHOT
        "location_tile", "location", "gps" -> LOCATION
        "flashlight", "torch" -> FLASHLIGHT
        "airplane", "airplane_mode", "flight" -> AIRPLANE
        "rotation", "auto_rotate", "autorotate" -> ROTATE
        "hotspot", "wifi_ap", "ap" -> HOTSPOT
        "battery", "saver", "battery_saver", "powersave" -> SAVER
        "dark", "dark_mode", "night_mode", "darkmode" -> DARK
        "nfc" -> NFC
        "cast", "screen_cast", "mirroring" -> CAST
        "alarm", "alarm_clock" -> ALARM
        "controls", "device_controls" -> DEVICE_CONTROLS
        "inversion", "color_inversion" -> INVERSION
        "night", "night_light", "night_display", "eye_comfort", "bluelight", "autoscreentemperature" -> NIGHT_LIGHT
        "reduce_brightness", "extra_dim" -> EXTRA_DIM
        "auto_brightness", "autobrightness", "brightness_auto" -> AUTO_BRIGHTNESS
        "qr_code_scanner", "qr_scanner", "qr" -> QR_SCANNER
        "screenrecord", "screen_record" -> SCREEN_RECORD
        "onehanded", "one_handed" -> ONE_HANDED
        "font_scaling", "font_size" -> FONT
        "work", "work_profile" -> WORK_PROFILE
        "mictoggle", "mic", "microphone" -> MIC_ACCESS
        "cameratoggle", "camera" -> CAMERA_ACCESS
        "daltonizer", "color_correction", "accessibility_color_correction" -> COLOR_CORRECTION
        "hearing_devices", "hearing_aids" -> HEARING_DEVICES
        "wallet", "quick_access_wallet" -> WALLET
        "record_issue" -> RECORD_ISSUE
        "private_dns" -> PRIVATE_DNS
        "dream", "screensaver" -> DREAM
        "notes", "note_taking" -> NOTES
        else -> if (t.startsWith("custom(") && t.endsWith(")")) {
            val comp = t.removePrefix("custom(").removeSuffix(")")
            val pkg = comp.substringBefore('/')
            var cls = comp.substringAfter('/', "")
            if (cls.startsWith(".")) cls = pkg + cls
            if (pkg.isBlank() || cls.isBlank()) null else CUSTOM_PREFIX + pkg + "!" + cls
        } else null
    }

    /** System tile specs from sysui_qs_tiles that have no Spectra tile (shown to the user after a copy). */
    fun unmappedSystemSpecs(raw: String?): List<String> =
        raw.orEmpty().split(',').map { it.trim() }
            .filter { it.isNotEmpty() && it != "null" && mapSystemSpec(it) == null }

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
            DEVICE_CONTROLS, QR_SCANNER, SCREEN_RECORD, WORK_PROFILE,
            HEARING_DEVICES, WALLET, RECORD_ISSUE, RINGER_MODE, AUTO_BRIGHTNESS, DREAM, NOTES -> item.id // same name as the system spec
            COLOR_CORRECTION -> "daltonizer"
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


/**
 * Loads and caches tile icons from two real sources before falling back to Spectra's vector:
 * 1. Third-party tiles ("c!pkg!cls"): the tile service's manifest icon (or its app icon).
 * 2. System tiles: `com.android.systemui` drawables by candidate name, rendered in the requested
 *    on/off state so state-list and animated drawables show the right state.
 */
object CcTileIconCache {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()
    private val misses = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var sysuiRes: Resources? = null
    @Volatile private var sysuiChecked = false

    private fun systemUiResources(context: Context): Resources? {
        if (!sysuiChecked) {
            sysuiChecked = true
            sysuiRes = runCatching {
                context.packageManager.getResourcesForApplication("com.android.systemui")
            }.getOrNull()
        }
        return sysuiRes
    }

    fun load(context: Context, id: String, on: Boolean, sizePx: Int): ImageBitmap? {
        val key = "$id#$on"
        cache[key]?.let { return it }
        if (key in misses) return null

        val bmp = CcTiles.customComponent(id)?.let { comp ->
            loadCustomTileIcon(context, comp, sizePx)
        } ?: loadSystemUiIcon(context, id, on, sizePx)

        if (bmp != null) {
            cache[key] = bmp
        } else {
            misses.add(key)
        }
        return bmp
    }

    private fun loadCustomTileIcon(context: Context, comp: String, sizePx: Int): ImageBitmap? {
        val pm = context.packageManager
        val pkg = comp.substringBefore('/')
        val cls = comp.substringAfter('/')
        val drawable: Drawable? = runCatching {
            pm.getServiceInfo(ComponentName(pkg, cls), 0).loadIcon(pm)
        }.getOrNull() ?: runCatching {
            pm.getApplicationIcon(pkg)
        }.getOrNull()
        return drawable?.toTileBitmap(sizePx)
    }

    private fun loadSystemUiIcon(context: Context, id: String, on: Boolean, sizePx: Int): ImageBitmap? {
        val res = systemUiResources(context) ?: return null
        val names = candidateSysUiNames(id, on)
        for (name in names) {
            val resId = res.getIdentifier(name, "drawable", "com.android.systemui")
            if (resId == 0) continue
            val d = runCatching { res.getDrawable(resId, null) }.getOrNull() ?: continue
            val mutated = d.mutate()
            mutated.state = if (on) {
                intArrayOf(android.R.attr.state_checked, android.R.attr.state_selected, android.R.attr.state_enabled)
            } else {
                intArrayOf(android.R.attr.state_enabled)
            }
            mutated.jumpToCurrentState()
            return mutated.toTileBitmap(sizePx)
        }
        return null
    }

    private fun Drawable.toTileBitmap(sizePx: Int): ImageBitmap? {
        val s = sizePx.coerceAtLeast(24)
        return runCatching { toBitmap(width = s, height = s).asImageBitmap() }.getOrNull()
    }

    private fun candidateSysUiNames(id: String, on: Boolean): List<String> = when (id) {
        CcTiles.INTERNET -> if (on) {
            listOf("ic_qs_wifi_4", "ic_wifi_signal_4", "ic_qs_internet", "qs_tile_internet_icon")
        } else {
            listOf("ic_qs_wifi_0", "ic_qs_no_internet_available", "ic_wifi_signal_0")
        }
        CcTiles.BLUETOOTH -> if (on) {
            listOf("qs_bluetooth_icon_on", "ic_qs_bluetooth", "ic_bluetooth")
        } else {
            listOf("qs_bluetooth_icon_off", "ic_qs_bluetooth_off")
        }
        CcTiles.FLASHLIGHT -> if (on) {
            listOf("qs_flashlight_icon_on", "ic_qs_flashlight_on", "ic_flashlight_on")
        } else {
            listOf("qs_flashlight_icon_off", "ic_qs_flashlight_off", "ic_flashlight_off")
        }
        CcTiles.AIRPLANE -> if (on) {
            listOf("qs_airplane_icon_on", "ic_qs_airplane", "ic_airplanemode_active")
        } else {
            listOf("qs_airplane_icon_off", "ic_qs_airplane")
        }
        CcTiles.ROTATE -> if (on) {
            listOf("qs_auto_rotate_icon_on", "ic_qs_auto_rotate", "ic_qs_rotation_unlocked")
        } else {
            listOf("qs_auto_rotate_icon_off", "ic_qs_rotation_locked")
        }
        CcTiles.DND -> if (on) {
            listOf("qs_dnd_icon_on", "ic_qs_dnd_on", "ic_do_not_disturb_on")
        } else {
            listOf("qs_dnd_icon_off", "ic_qs_dnd_off")
        }
        CcTiles.SAVER -> if (on) {
            listOf("qs_battery_saver_icon_on", "ic_qs_battery_saver")
        } else {
            listOf("qs_battery_saver_icon_off", "ic_qs_battery_saver")
        }
        CcTiles.DARK -> if (on) {
            listOf("qs_dark_theme_icon_on", "ic_qs_ui_mode_night")
        } else {
            listOf("qs_dark_theme_icon_off", "ic_qs_ui_mode_night")
        }
        CcTiles.HOTSPOT -> if (on) {
            listOf("qs_hotspot_icon_on", "ic_hotspot")
        } else {
            listOf("qs_hotspot_icon_off", "ic_hotspot")
        }
        CcTiles.NFC -> if (on) {
            listOf("qs_nfc_icon_on", "ic_qs_nfc")
        } else {
            listOf("qs_nfc_icon_off", "ic_qs_nfc")
        }
        CcTiles.LOCATION -> if (on) {
            listOf("qs_location_icon_on", "ic_location")
        } else {
            listOf("qs_location_icon_off", "ic_location")
        }
        CcTiles.DATA -> if (on) {
            listOf("ic_qs_signal_full_4", "ic_signal_cellular_4_bar")
        } else {
            listOf("ic_qs_signal_no_signal", "ic_signal_cellular_off")
        }
        CcTiles.NIGHT_LIGHT -> if (on) {
            listOf("qs_night_display_icon_on", "ic_qs_night_display_on")
        } else {
            listOf("qs_night_display_icon_off", "ic_qs_night_display_off")
        }
        CcTiles.INVERSION -> if (on) {
            listOf("qs_invert_colors_icon_on", "ic_invert_colors")
        } else {
            listOf("qs_invert_colors_icon_off", "ic_invert_colors")
        }
        CcTiles.EXTRA_DIM -> if (on) {
            listOf("qs_extra_dim_icon_on", "ic_reduce_bright_colors")
        } else {
            listOf("qs_extra_dim_icon_off", "ic_reduce_bright_colors")
        }
        CcTiles.ONE_HANDED -> listOf("qs_one_handed_icon_on", "ic_qs_one_handed")
        CcTiles.MIC_ACCESS -> if (on) listOf("ic_mic_24dp", "ic_qs_mic") else listOf("ic_mic_off_24dp", "ic_qs_mic_off")
        CcTiles.CAMERA_ACCESS -> if (on) listOf("ic_camera_24dp", "ic_qs_camera") else listOf("ic_camera_off_24dp", "ic_qs_camera_off")
        CcTiles.CAST -> listOf("ic_qs_cast", "ic_cast_connected")
        CcTiles.ALARM -> listOf("ic_qs_alarm", "ic_access_alarm")
        CcTiles.SCREENSHOT -> listOf("ic_qs_screenshot", "ic_screenshot")
        CcTiles.SCREEN_RECORD -> listOf("ic_screenrecord", "qs_screenrecord_icon_on")
        CcTiles.QR_SCANNER -> listOf("ic_qr_code_scanner", "qs_qr_code_scanner_icon")
        CcTiles.DEVICE_CONTROLS -> listOf("ic_controls", "qs_controls_icon")
        CcTiles.WALLET -> listOf("ic_wallet_lockscreen", "ic_qs_wallet")
        CcTiles.WORK_PROFILE -> listOf("ic_qs_work", "stat_sys_managed_profile_status")
        CcTiles.FONT -> listOf("ic_qs_font_scaling", "ic_text_fields")
        CcTiles.COLOR_CORRECTION -> listOf("ic_daltonizer", "ic_color_correction")
        CcTiles.HEARING_DEVICES -> listOf("ic_hearing_aid", "ic_qs_hearing_devices")
        CcTiles.RECORD_ISSUE -> listOf("ic_record_issue", "ic_bug_report")
        else -> emptyList()
    }
}
