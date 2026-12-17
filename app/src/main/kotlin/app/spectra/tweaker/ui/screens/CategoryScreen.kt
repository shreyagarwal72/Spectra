// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalBadgeVariant
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.SpectraBentoSpinner
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.featuresIn
import app.spectra.tweaker.ui.m3e.petalAppear
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraBentoCategoryById
import app.spectra.tweaker.ui.m3e.spectraBentoColors
import app.spectra.tweaker.ui.m3e.spectraContainer
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding

/** Full page for one Beta home tile: tinted hero, then that category's features. */
@Composable
fun CategoryScreen(navController: NavController, categoryId: String?) {
    val category = spectraBentoCategoryById(categoryId)
    val hiddenStr by AppPreferences.get(AppPreferences.HIDDEN_FEATURE_ROUTES, "").collectAsState("")
    val features = remember(category, hiddenStr) {
        val hidden = hiddenStr.split(",").filter { it.isNotBlank() }.toSet()
        category?.featuresIn(SpectraAllFeatures)?.filter { it.route !in hidden }.orEmpty()
    }

    Box(
        Modifier
            .fillMaxSize()
            .spectraContainer("cat_${categoryId ?: "unknown"}", isPage = true)
            .background(MaterialTheme.colorScheme.background),
    ) {
    // This page opens with its own container morph, so its header stays out of header continuity.
    androidx.compose.runtime.CompositionLocalProvider(
        app.spectra.tweaker.ui.m3e.LocalSpectraHeaderShared provides false,
    ) {
    SpectraScaffold(
        title = category?.title ?: "Category",
        subtitle = category?.description ?: "",
        pageKey = "category_${categoryId ?: "unknown"}",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (category != null) {
                item(key = "hero") {
                    val (bg, fg) = spectraBentoColors(category.hue)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(32.dp))
                            .background(bg),
                    ) {
                        SpectraBentoSpinner(
                            category.shape, fg.copy(alpha = .1f), 220.dp,
                            Modifier.align(Alignment.BottomEnd).offset(56.dp, 56.dp),
                        )
                        Column(Modifier.padding(22.dp)) {
                            Box(
                                Modifier.size(56.dp).background(fg.copy(alpha = .14f), category.shape.toShape()),
                                contentAlignment = Alignment.Center,
                            ) { Icon(category.icon, null, tint = fg, modifier = Modifier.size(30.dp)) }
                            Text(
                                category.title,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = fg,
                                modifier = Modifier.padding(top = 36.dp),
                            )
                            Text(
                                "${features.size} tweaks · ${category.description}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = fg.copy(alpha = .8f),
                            )
                        }
                    }
                }
            }

            val accents = listOf(
                PetalBadgeVariant.PRIMARY, PetalBadgeVariant.SECONDARY,
                PetalBadgeVariant.TERTIARY, PetalBadgeVariant.SURFACE_TONAL,
            )
            items(features.size, key = { features[it].route }) { idx ->
                val f = features[idx]
                val (container, tint) = accents[idx % accents.size].colors()
                PetalGroupRow(
                    icon = f.icon,
                    title = f.title,
                    subtitle = f.subtitle,
                    position = petalGroupPositionFor(idx, features.size),
                    iconContainer = container,
                    iconTint = tint,
                    modifier = Modifier.petalAppear(),
                    onClick = { navController.navigate(f.route) },
                )
            }
        }
    }
    }
    }
}
