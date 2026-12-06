// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.features.applock.AppLockManager
import app.spectra.tweaker.features.sos.EmergencySosManager

/**
 * Unified Spectra M3E card summarizing active security protections.
 */
@Composable
fun SecurityHealthCard() {
    val context = LocalContext.current
    val appLockOn = AppLockManager.isEnabled(context)
    val sosReady = EmergencySosManager.getContacts(context).isNotEmpty() ||
        EmergencySosManager.getContact(context).isNotBlank()
    val lowBatteryPing = EmergencySosManager.isLowBatteryPingEnabled(context)

    val activeCount = listOf(appLockOn, sosReady, lowBatteryPing).count { it }
    val summary = buildString {
        append("$activeCount/3 protections active")
        if (!appLockOn) append(" • App Lock off")
        if (!sosReady) append(" • No SOS contact")
    }

    PetalInfoCard(
        icon = Icons.Rounded.Shield,
        title = if (activeCount == 3) "Security Health: Strong" else "Security Health: $activeCount/3",
        subtitle = summary,
        isError = activeCount == 0,
    )
}
