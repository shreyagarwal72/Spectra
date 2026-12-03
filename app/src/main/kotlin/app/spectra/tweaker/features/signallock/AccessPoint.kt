// SPDX-License-Identifier: MIT
// Adapted from BandLock 1.x (c) BandLock contributors, https://github.com/nourddinak/BandLock
package app.spectra.tweaker.features.signallock

enum class Band(val label: String) { GHZ_2_4("2.4 GHz"), GHZ_5("5 GHz"), GHZ_6("6 GHz") }

fun bandOf(freqMhz: Int): Band = when {
    freqMhz < 2500 -> Band.GHZ_2_4
    freqMhz >= 5925 -> Band.GHZ_6
    else -> Band.GHZ_5
}

fun channelOf(freqMhz: Int): Int = when {
    freqMhz == 2484 -> 14
    freqMhz < 2500 -> (freqMhz - 2407) / 5
    freqMhz == 5935 -> 2
    freqMhz >= 5925 -> (freqMhz - 5950) / 5
    else -> (freqMhz - 5000) / 5
}

/** Security types BandLock can join. `shell` is the name `cmd wifi connect-network` expects. */
enum class Security(val label: String, val shell: String?) {
    OPEN("Open", "open"),
    OWE("Enhanced open", "owe"),
    WPA2("WPA2", "wpa2"),
    WPA3("WPA3", "wpa3"),
    WPA2_WPA3("WPA2/WPA3", "wpa2"),
    UNSUPPORTED("Not supported (enterprise/WEP)", null);

    val needsPassword get() = this == WPA2 || this == WPA3 || this == WPA2_WPA3
}

/** Parses Android's ScanResult.capabilities string, e.g. "[RSN-PSK+SAE-CCMP][ESS]". */
fun securityOf(capabilities: String): Security {
    val c = capabilities.uppercase()
    val psk = "PSK" in c
    val sae = "SAE" in c
    return when {
        "EAP" in c || "WEP" in c -> Security.UNSUPPORTED
        psk && sae -> Security.WPA2_WPA3
        sae -> Security.WPA3
        psk -> Security.WPA2
        "OWE" in c -> Security.OWE
        else -> Security.OPEN
    }
}

data class AccessPoint(
    val ssid: String,
    val bssid: String,
    val freqMhz: Int,
    val rssi: Int,
    val security: Security,
) {
    val band get() = bandOf(freqMhz)
    val channel get() = channelOf(freqMhz)
    /** 5 or 6 GHz: the only bands BandLock ever pins. */
    val fast get() = band != Band.GHZ_2_4
}

/** What the phone is connected to right now. */
data class Connection(
    val ssid: String,
    val bssid: String,
    val freqMhz: Int,
    val rssi: Int,
    val validated: Boolean,
    /**
     * True: joined through an app's suggestion (BandLock's, for a locked network). False: through
     * Android's own saved entry, which Android always prefers. Null: this Android version doesn't say.
     */
    val viaBandLock: Boolean? = null,
)
