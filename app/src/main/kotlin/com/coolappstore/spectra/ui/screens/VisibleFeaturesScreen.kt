package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.HeaderActionIcon
import com.coolappstore.spectra.ui.m3e.PetalGroup
import com.coolappstore.spectra.ui.m3e.PetalGroupIconBadge
import com.coolappstore.spectra.ui.m3e.PetalGroupListRow
import com.coolappstore.spectra.ui.m3e.PetalHeroCard
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.SpectraSearchField
import kotlinx.coroutines.launch

@Composable
fun VisibleFeaturesScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val hiddenRoutesStr by AppPreferences.get(AppPreferences.HIDDEN_FEATURE_ROUTES, "").collectAsState("")
    val hiddenRoutes = remember(hiddenRoutesStr) {
        if (hiddenRoutesStr.isBlank()) emptySet()
        else hiddenRoutesStr.split(",").filter { it.isNotBlank() }.toSet()
    }

    var searchQuery by remember { mutableStateOf("") }
    var expandedCategories by remember { mutableStateOf(SpectraAllFeatures.map { it.category }.toSet()) }

    val filteredFeatures = remember(searchQuery) {
        if (searchQuery.isBlank()) SpectraAllFeatures
        else SpectraAllFeatures.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.subtitle.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
        }
    }
    val grouped = remember(filteredFeatures) { filteredFeatures.groupBy { it.category } }
    val totalCount = SpectraAllFeatures.size
    val visibleCount = SpectraAllFeatures.count { it.route !in hiddenRoutes }
    val allVisible = hiddenRoutes.isEmpty()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val iconSolid by AppPreferences.get(AppPreferences.ICON_STYLE_SOLID, false).collectAsState(false)

    SpectraScaffold(
        title = "Visible Features",
        subtitle = "$visibleCount of $totalCount visible on Home",
        pageKey = "visible_features",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = if (allVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (allVisible) "Hide All" else "Show All",
                onClick = {
                    scope.launch {
                        val next = if (allVisible) SpectraAllFeatures.joinToString(",") { it.route } else ""
                        AppPreferences.set(AppPreferences.HIDDEN_FEATURE_ROUTES, next)
                    }
                },
            )
        },
        headerBottomContent = {
            SpectraSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search features…",
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "summary") {
                PetalHeroCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PetalGroupIconBadge(
                            icon = Icons.Rounded.GridView,
                            container = MaterialTheme.colorScheme.primary,
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "$visibleCount of $totalCount features visible",
                                style = PetalText.cardTitle,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "Tap any section header to collapse or row to toggle",
                                style = PetalText.cardBody,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                "${(visibleCount * 100 / totalCount.coerceAtLeast(1))}%",
                                style = PetalText.badge,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            if (filteredFeatures.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        Text("No features match \"$searchQuery\"", style = PetalText.rowSubtitle)
                    }
                }
            }

            grouped.forEach { (category, features) ->
                val catExpanded = category in expandedCategories || searchQuery.isNotBlank()
                item(key = "vis_sec_$category") {
                    PetalSettingsSection(
                        title = "$category (${features.count { it.route !in hiddenRoutes }}/${features.size})",
                        collapsible = searchQuery.isBlank(),
                        expanded = catExpanded,
                        onToggleExpand = {
                            expandedCategories = if (category in expandedCategories) expandedCategories - category
                            else expandedCategories + category
                        },
                    ) {
                        PetalGroup(rowCount = features.size) { idx, pos ->
                            val feat = features[idx]
                            val isVisible = feat.route !in hiddenRoutes
                            val iconColor = Color(feat.iconColor)
                            val container = if (iconSolid) {
                                iconColor.copy(alpha = if (isDark) 0.85f else 0.9f)
                            } else {
                                iconColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                            }
                            PetalGroupListRow(
                                position = pos,
                                selected = isVisible,
                                onClick = {
                                    val next = if (isVisible) hiddenRoutes + feat.route else hiddenRoutes - feat.route
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.HIDDEN_FEATURE_ROUTES, next.joinToString(","))
                                    }
                                },
                                leading = {
                                    PetalGroupIconBadge(
                                        icon = feat.icon,
                                        container = container,
                                        tint = if (iconSolid) Color.White else iconColor,
                                    )
                                },
                                content = {
                                    Text(feat.title, style = PetalText.rowTitle)
                                    Text(feat.subtitle, style = PetalText.rowSubtitle, maxLines = 1)
                                },
                                trailing = {
                                    Checkbox(
                                        checked = isVisible,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) hiddenRoutes - feat.route else hiddenRoutes + feat.route
                                            scope.launch {
                                                AppPreferences.set(AppPreferences.HIDDEN_FEATURE_ROUTES, next.joinToString(","))
                                            }
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
