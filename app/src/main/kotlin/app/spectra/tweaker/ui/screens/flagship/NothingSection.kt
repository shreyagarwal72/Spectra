// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens.flagship

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Warning
import app.spectra.tweaker.features.flagship.NothingOsHelper
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Nothing OS section modeled on GHOSTxASR/Nothing-tweaks. */
fun LazyListScope.nothingSection(
    context: Context,
    scope: CoroutineScope,
    shizukuReady: Boolean,
    isBusy: Boolean,
    proxyAvailable: Boolean,
    featureStates: Map<String, Boolean>,
) {
    item(key = "nothing_notice") {
        PetalInfoCard(
            icon = if (proxyAvailable) Icons.Rounded.Info else Icons.Rounded.Warning,
            title = if (proxyAvailable) "NothingProxy detected" else "NothingProxy not found",
            subtitle = if (proxyAvailable) {
                "Feature overrides live in persist.sys.config.custom (read at boot). Changes are reversible and require a reboot."
            } else {
                "com.nothing.proxy is only present on Nothing OS / CMF OS devices. Use Nothing-tweaks on PC if needed."
            },
            isError = !proxyAvailable,
        )
    }

    item(key = "nothing_features") {
        PetalSettingsSection(title = "Feature Flags") {
            PetalRowGroup {
                NothingOsHelper.features.forEach { feat ->
                    val on = featureStates[feat.id] == true
                    toggle(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "${feat.title} (#${feat.bit})",
                        subtitle = feat.description,
                        checked = on,
                        enabled = shizukuReady && proxyAvailable && !isBusy,
                        onCheckedChange = {
                            SpectraSounds.toastText(
                                context,
                                "Use Nothing-tweaks (com.nothing.proxy) to toggle ${feat.flagName}, then reboot",
                                Toast.LENGTH_LONG,
                            ).show()
                        },
                    )
                }
            }
        }
    }

    item(key = "nothing_reboot") {
        PetalSettingsSection(title = "Apply Changes") {
            PetalRowGroup {
                action(
                    icon = Icons.Rounded.RestartAlt,
                    title = "Reboot Device",
                    subtitle = "Zygote reads persist.sys.config.custom at boot to apply updated feature bits",
                    actionLabel = "Reboot",
                    enabled = shizukuReady && proxyAvailable && !isBusy,
                    onClick = {
                        scope.launch {
                            val ok = NothingOsHelper.rebootDevice()
                            if (!ok) {
                                SpectraSounds.toastText(context, "Reboot failed — check Shizuku", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                )
            }
        }
    }
}
