// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalBadgeVariant
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalGroupListRow
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

/** Extra words people type for a tool, keyed by tool title. */
private val Keywords = mapOf(
    "Shake for Torch" to "flashlight light lamp",
    "Flip to DND" to "silent mute quiet stop noise",
    "Back Tap" to "gesture double tap",
    "Extra Dim" to "dark night brightness eyes",
    "Battery Health" to "capacity cycles power",
    "Charge Alarm" to "battery limit full",
    "Cache Cleaner" to "storage junk space free",
    "App Manager" to "uninstall bloat disable freeze debloat",
    "Task Manager" to "ram memory kill running",
    "Custom Haptics" to "vibration feel",
    "Volume Styles" to "sound loud",
    "Notification Hub" to "history alerts snooze",
    "Intruder Selfie" to "thief photo unlock",
    "Spectra Flows" to "automation automate routine",
    "Display Scaling (DPI)" to "resolution size zoom",
    "Hotspot Manager" to "tethering wifi share",
)

private fun oneEditApart(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    var i = 0
    while (i < a.length && i < b.length && a[i] == b[i]) i++
    return a.drop(i + 1) == b.drop(i + 1) || a.drop(i) == b.drop(i + 1) || a.drop(i + 1) == b.drop(i)
}

/** Higher is better; null means some typed word matched nothing. */
private fun score(item: FeatureItem, query: String): Int? {
    val title = item.title.lowercase()
    val other = "${item.subtitle} ${item.category} ${Keywords[item.title].orEmpty()}".lowercase()
    var total = 0
    for (word in query.lowercase().split(' ').filter { it.isNotBlank() }) {
        total += when {
            title.startsWith(word) -> 100
            word in title -> 60
            word in other -> 30
            word.length >= 4 && "$title $other".split(' ').any { oneEditApart(word, it) } -> 10
            else -> return null
        }
    }
    return total
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpectraSearchResults(
    query: String,
    features: List<FeatureItem>,
    onQuery: (String) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val recentRaw by remember { AppPreferences.get(AppPreferences.SEARCH_RECENT, "") }.collectAsState(initial = "")
    val recent = recentRaw.split(',').filter { it.isNotBlank() }
    val results = remember(query, features, recentRaw) {
        if (query.isBlank()) {
            recent.mapNotNull { route -> features.firstOrNull { it.route == route } }
        } else {
            features.mapNotNull { f -> score(f, query)?.let { f to it } }.sortedByDescending { it.second }.map { it.first }
        }
    }
    val mark = SpanStyle(background = MaterialTheme.colorScheme.primaryContainer, color = MaterialTheme.colorScheme.onPrimaryContainer)

    LazyColumn(modifier, contentPadding = spectraNavBarContentPadding(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (query.isBlank()) {
            item(key = "suggestions") {
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("flashlight", "battery", "silent", "storage", "automation").forEach { word ->
                        PetalFilterChip(selected = false, onClick = { onQuery(word) }, label = { Text(word) })
                    }
                }
            }
        }
        item(key = "heading") {
            Text(
                when {
                    query.isNotBlank() -> "${results.size} results"
                    results.isEmpty() -> "Type to search tools"
                    else -> "Recent"
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        items(results, key = { it.route }) { f ->
            val title = buildAnnotatedString {
                append(f.title)
                val at = if (query.isBlank()) -1 else f.title.indexOf(query.trim(), ignoreCase = true)
                if (at >= 0) addStyle(mark, at, at + query.trim().length)
            }
            PetalGroupListRow(
                position = petalGroupPositionFor(results.indexOf(f), results.size),
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch {
                        val next = (listOf(f.route) + recent.filter { it != f.route }).take(5)
                        AppPreferences.set(AppPreferences.SEARCH_RECENT, next.joinToString(","))
                    }
                    onOpen(f.route)
                },
                leading = { PetalGroupIconBadge(icon = f.icon, variant = PetalBadgeVariant.PRIMARY) },
                content = {
                    Text(title, style = PetalText.rowTitle)
                    val needs = if (f.route in ShizukuOnlyRoutes) " · Needs Shizuku" else ""
                    Text(f.category + needs, style = PetalText.rowSubtitle)
                },
            )
        }
    }
}
