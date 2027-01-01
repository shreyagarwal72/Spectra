// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import android.widget.Toast
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import app.spectra.tweaker.features.a11ymanager.SpectraA11yManager
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.launch

@Composable
fun CouiAccessibilityScreen(navController: NavController) = CouiPageTheme {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var services by remember { mutableStateOf(SpectraA11yManager.listInstalledServices(context)) }
    fun reload() {
        services = SpectraA11yManager.listInstalledServices(context)
    }
    fun toast(text: String) = SpectraSounds.toastText(context, text, Toast.LENGTH_SHORT).show()

    CouiScreen(title = "Accessibility Manager", snow = couiSnowEnabled(), onBack = { navController.popBackStack() }) {
        item {
            CouiSection("${services.count { it.isEnabled }} of ${services.size} services active") {
                CouiNavRow("Refresh", CouiIcons.Tune) { reload() }
                CouiNavRow("Enforce Keep-Alive", CouiIcons.Lock, "${services.count { it.isKeepAlive }} pinned") {
                    scope.launch {
                        val restored = SpectraA11yManager.enforceKeepAlive(context)
                        reload()
                        toast(if (restored > 0) "Restored $restored service(s)" else "All keep-alive services active")
                    }
                }
            }
        }
        items(services, key = { it.id }) { service ->
            CouiSection(service.label) {
                CouiToggleRow("Enabled", service.isEnabled, { enable ->
                    scope.launch {
                        if (!SpectraA11yManager.setServiceEnabled(context, service.id, enable)) {
                            toast("Grant WRITE_SECURE_SETTINGS or Shizuku first")
                        }
                        reload()
                    }
                }, CouiIcons.Settings, service.id)
                CouiToggleRow("Keep-Alive", service.isKeepAlive, {
                    SpectraA11yManager.setKeepAlive(context, service.id, it)
                    reload()
                }, CouiIcons.Lock)
            }
        }
    }
}
