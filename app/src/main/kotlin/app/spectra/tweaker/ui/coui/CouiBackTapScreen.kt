// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import app.spectra.tweaker.i18n.trText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.shared.backTapActions
import app.spectra.tweaker.ui.shared.rememberPermissionStatus
import app.spectra.tweaker.utils.PermissionManager
import io.github.suqi8.coui.kmp.preference.RadioButtonPreference
import kotlinx.coroutines.launch

@Composable
private fun <T> pref(key: Preferences.Key<T>, default: T): T {
    val value by remember(key) { AppPreferences.get(key, default) }.collectAsState(default)
    return value
}

@Composable
fun CouiBackTapScreen(navController: NavController) = CouiPageTheme {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permissions = rememberPermissionStatus()
    val enabled = pref(AppPreferences.DOUBLE_TAP_BACK_ENABLED, false)
    val doubleAction = pref(AppPreferences.DOUBLE_TAP_BACK_ACTION, "torch")
    val tripleAction = pref(AppPreferences.TRIPLE_TAP_BACK_ACTION, "none")
    val appName = pref(AppPreferences.DOUBLE_TAP_BACK_APP_NAME, "")
    val sensitivity = pref(AppPreferences.BACK_TAP_SENSITIVITY, 0.5f)
    val gateScreenOff = pref(AppPreferences.BACK_TAP_GATE_SCREEN_OFF, true)
    val gateCall = pref(AppPreferences.BACK_TAP_GATE_CALL, true)
    val gatePocket = pref(AppPreferences.BACK_TAP_GATE_POCKET, true)
    fun <T> save(key: Preferences.Key<T>, value: T) {
        scope.launch { AppPreferences.set(key, value) }
    }
    val actions = backTapActions(appName)

    CouiScreen(title = "Back Tap", snow = couiSnowEnabled(), onBack = { navController.popBackStack() }) {
        if (!permissions.a11y) {
            item {
                CouiSection("Setup needed") {
                    CouiNavRow("Enable accessibility service", CouiIcons.Lock, "Needed to run back-tap actions") {
                        PermissionManager.openAccessibilitySettings(context)
                    }
                }
            }
        }
        item {
            CouiSection("Gesture engine") {
                CouiToggleRow("Enable Back Tap", enabled, { save(AppPreferences.DOUBLE_TAP_BACK_ENABLED, it) }, CouiIcons.Tune)
                CouiSliderRow(
                    "Tap sensitivity: ${(sensitivity * 100).toInt()}%",
                    sensitivity,
                    { save(AppPreferences.BACK_TAP_SENSITIVITY, it) },
                    CouiIcons.Tune,
                    0.2f..1f,
                )
            }
        }
        item {
            CouiSection("Double tap action") {
                actions.forEach { (id, label) ->
                    RadioButtonPreference(
                        title = trText(label),
                        selected = doubleAction == id,
                        onClick = { save(AppPreferences.DOUBLE_TAP_BACK_ACTION, id) },
                    )
                }
            }
        }
        item {
            CouiSection("Triple tap action") {
                (listOf("none" to "Disabled") + actions).forEach { (id, label) ->
                    RadioButtonPreference(
                        title = trText(label),
                        selected = tripleAction == id,
                        onClick = { save(AppPreferences.TRIPLE_TAP_BACK_ACTION, id) },
                    )
                }
            }
        }
        item {
            CouiSection("Contextual gates") {
                CouiToggleRow("Block when screen is off", gateScreenOff,
                    { save(AppPreferences.BACK_TAP_GATE_SCREEN_OFF, it) }, CouiIcons.Lock)
                CouiToggleRow("Block during a call", gateCall,
                    { save(AppPreferences.BACK_TAP_GATE_CALL, it) }, CouiIcons.Lock)
                CouiToggleRow("Block in pocket", gatePocket,
                    { save(AppPreferences.BACK_TAP_GATE_POCKET, it) }, CouiIcons.Lock)
            }
        }
    }
}
