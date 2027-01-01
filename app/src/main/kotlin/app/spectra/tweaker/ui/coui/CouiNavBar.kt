// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import app.spectra.tweaker.i18n.trText
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import app.spectra.tweaker.ui.navigation.Screen
import io.github.suqi8.coui.kmp.basic.NavigationBar
import io.github.suqi8.coui.kmp.basic.NavigationBarItem

/** COUI bottom bar for the top-level pages. */
@Composable
fun CouiNavBar(navController: NavController, current: String) {
    val tabs = listOf(
        Triple(Screen.Home.route, "Home", CouiIcons.Home),
        Triple(Screen.Notifications.route, "Notifications", CouiIcons.Info),
        Triple(Screen.Settings.route, "Settings", CouiIcons.Settings),
    )
    NavigationBar {
        tabs.forEach { (route, label, icon) ->
            NavigationBarItem(
                selected = route == current,
                onClick = {
                    if (route != current) {
                        navController.navigate(route) {
                            popUpTo(Screen.Home.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = icon,
                label = trText(label),
            )
        }
    }
}
