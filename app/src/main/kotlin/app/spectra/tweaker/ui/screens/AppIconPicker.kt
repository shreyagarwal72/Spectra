// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.utils.AppIconManager

/**
 * "App Icon" settings section. Previews are the real adaptive icons rendered with the system mask,
 * so they pick up the user's Material You wallpaper colors exactly like the launcher does.
 */
@Composable
fun AppIconPickerSection() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(AppIconManager.current(context)) }

    var seasonal by remember { mutableStateOf(AppIconManager.seasonalEnabled(context)) }

    PetalSettingsSection(title = "App Icon") {
        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Launcher icon", style = PetalText.rowTitle)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    AppIconManager.Variant.entries.filter { !it.seasonal }.forEach { variant ->
                        val isSelected = variant == selected
                        val bitmap = remember(variant) {
                            val px = 216
                            val d = context.getDrawable(variant.mipmap)?.mutate()
                            Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also {
                                d?.setBounds(0, 0, px, px)
                                d?.draw(Canvas(it))
                            }.asImageBitmap()
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.large)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable {
                                    if (!isSelected) {
                                        // Picking an icon by hand turns the seasonal ones off.
                                        AppIconManager.setSeasonalEnabled(context, false)
                                        seasonal = false
                                        AppIconManager.set(context, variant)
                                        selected = variant
                                    }
                                }
                                .padding(8.dp),
                        ) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = variant.label,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape),
                            )
                            Text(
                                variant.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Seasonal icons", style = PetalText.rowTitle)
                        Text("Christmas 20 Dec–1 Jan, Winter 1–19 Dec & 2 Jan–end Feb", style = PetalText.rowSubtitle)
                    }
                    PetalSwitch(
                        checked = seasonal,
                        onCheckedChange = {
                            seasonal = it
                            AppIconManager.setSeasonalEnabled(context, it)
                            selected = AppIconManager.current(context)
                        },
                    )
                }
                Text(
                    "Icons follow your Material You wallpaper colors. Turn on “Themed icons” in your launcher to use the monochrome style. Some launchers take a few seconds to refresh.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
