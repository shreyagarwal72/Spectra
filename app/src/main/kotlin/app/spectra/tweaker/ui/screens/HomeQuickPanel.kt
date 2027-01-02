// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Context
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.SpectraIcons
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor

/** Panel that drops from the Home header: search, favourite tools and device status. */
@Composable
fun HomeQuickPanel(
    features: List<FeatureItem>,
    shizukuReady: Boolean,
    accessibilityOn: Boolean,
    onOpen: (String) -> Unit,
    onSearch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val battery = remember {
        (context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedVisibility(visibleState = visible, enter = slideInVertically { -it }) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(8.dp)
                        .clickable(remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PetalGroupRow(
                            icon = SpectraIcons.Search,
                            title = "Search",
                            position = petalGroupPositionFor(0, features.size + 1),
                            onClick = onSearch,
                        )
                        features.forEachIndexed { index, feature ->
                            PetalGroupRow(
                                icon = feature.icon,
                                title = feature.title,
                                position = petalGroupPositionFor(index + 1, features.size + 1),
                                onClick = { onOpen(feature.route) },
                            )
                        }
                        Text(
                            "Battery $battery% · Shizuku ${if (shizukuReady) "on" else "off"} · Accessibility ${if (accessibilityOn) "on" else "off"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
