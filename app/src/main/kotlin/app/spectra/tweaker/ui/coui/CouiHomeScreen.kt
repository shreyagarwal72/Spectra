// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.ui.screens.SpectraAllFeatures
import app.spectra.tweaker.ui.screens.SpectraCategoryOrder
import io.github.suqi8.coui.kmp.basic.TextField

private fun categoryIcon(category: String): ImageVector = when (category) {
    "Audio & Haptics" -> CouiIcons.Volume
    "Music & Light" -> CouiIcons.Music
    "Security" -> CouiIcons.Lock
    "Customization", "Visuals" -> CouiIcons.Theme
    "System controls", "Developer", "Developer & Power" -> CouiIcons.Settings
    else -> CouiIcons.Tune
}

@Composable
fun CouiHomeScreen(navController: NavController) = CouiPageTheme {
    val hidden by remember { AppPreferences.get(AppPreferences.HIDDEN_FEATURE_ROUTES, "") }.collectAsState("")
    val query = rememberTextFieldState()
    val text = query.text.toString().trim()
    val hiddenRoutes = hidden.split(",").toSet()
    val groups = SpectraAllFeatures
        .filter { it.route !in hiddenRoutes }
        .filter { text.isEmpty() || it.title.contains(text, true) || it.subtitle.contains(text, true) }
        .groupBy { it.category }
        .toList()
        .sortedBy { SpectraCategoryOrder.indexOf(it.first).let { i -> if (i < 0) Int.MAX_VALUE else i } }

    CouiScreen(title = "Spectra", snow = couiSnowEnabled()) {
        item {
            TextField(state = query, label = "Search", modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }
        item {
            CouiSection("Spectra") {
                CouiNavRow("Settings", CouiIcons.Settings) {
                    navController.navigate(Screen.Settings.route) { launchSingleTop = true }
                }
                CouiNavRow("Notifications", CouiIcons.Info) {
                    navController.navigate(Screen.Notifications.route) { launchSingleTop = true }
                }
            }
        }
        groups.forEach { (category, features) ->
            item(key = category) {
                CouiSection(category) {
                    features.forEach { feature ->
                        CouiNavRow(feature.title, categoryIcon(category), feature.subtitle) {
                            navController.navigate(feature.route)
                        }
                    }
                }
            }
        }
    }
}
