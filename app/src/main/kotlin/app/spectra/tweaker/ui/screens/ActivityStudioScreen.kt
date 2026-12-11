// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.activitystudio.ActivityEntry
import app.spectra.tweaker.features.activitystudio.ActivityStudioHelper
import app.spectra.tweaker.features.activitystudio.AppEntry
import app.spectra.tweaker.features.activitystudio.LaunchResult
import app.spectra.tweaker.features.activitystudio.LaunchSpec
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalSkeletonGroup
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ActivityStudioScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    val favJson by AppPreferences.get(AppPreferences.ACTIVITY_STUDIO_FAVORITES, "").collectAsState("")
    val favorites = remember(favJson) { ActivityStudioHelper.decodeFavorites(favJson) }

    var includeSystem by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var openApp by remember { mutableStateOf<AppEntry?>(null) }

    LaunchedEffect(includeSystem) {
        loading = true
        apps = withContext(Dispatchers.IO) { ActivityStudioHelper.loadApps(context, includeSystem) }
        loading = false
    }

    fun toast(msg: String) = SpectraSounds.toastText(context, msg, Toast.LENGTH_SHORT).show()

    fun runLaunch(spec: LaunchSpec) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { ActivityStudioHelper.launch(context, spec) }
            when (result) {
                is LaunchResult.Failed -> toast(result.message)
                LaunchResult.Launched, LaunchResult.LaunchedViaShizuku -> Unit
            }
        }
    }

    fun setFavorite(component: String, on: Boolean) {
        val next = if (on) (favorites + component).distinct() else favorites - component
        scope.launch {
            AppPreferences.set(AppPreferences.ACTIVITY_STUDIO_FAVORITES, ActivityStudioHelper.encodeFavorites(next))
        }
    }

    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
    }
    val labelByPkg = remember(apps) { apps.associate { it.packageName to it.label } }

    SpectraScaffold(
        title = "Activity Studio",
        subtitle = "Launch any activity, even hidden ones",
        pageKey = "activity_studio",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "${apps.size} apps",
                    subtitle = "${favorites.size} favorites · private activities " +
                        if (shizukuReady) "unlocked" else "need Shizuku",
                    statusText = if (shizukuReady) "Shizuku on" else "Public only",
                    icon = SpectraIcons.RocketLaunch,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "shizuku") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku unlocks private activities",
                        subtitle = "Exported activities launch normally. Private ones (marked with a lock) are started with " +
                            "shell privileges, so grant Shizuku to use them.",
                        isError = false,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            if (favorites.isNotEmpty()) {
                item(key = "fav_header") { PetalSettingsSection(title = "Favorites") {} }
                itemsIndexed(favorites, key = { _, c -> "fav-$c" }) { index, comp ->
                    val spec = ActivityStudioHelper.parseComponent(comp)
                    PetalGroupRow(
                        icon = SpectraIcons.Star,
                        title = comp.substringAfterLast('.'),
                        subtitle = (spec?.packageName?.let { labelByPkg[it] ?: it } ?: comp),
                        position = petalGroupPositionFor(index, favorites.size),
                        onClick = { spec?.let { runLaunch(it) } },
                        trailing = {
                            IconButton(onClick = { setFavorite(comp, false) }) {
                                Icon(SpectraIcons.StarBorder, "Remove favorite")
                            }
                        },
                    )
                }
            }

            item(key = "filters") {
                PetalSettingsSection(title = "Apps") {
                    PetalGroupTextFieldRow(
                        icon = SpectraIcons.Search,
                        label = "Search apps or package names",
                        value = query,
                        onValueChange = { query = it },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupToggleRow(
                        icon = SpectraIcons.Apps,
                        title = "Show system apps",
                        checked = includeSystem,
                        onCheckedChange = { includeSystem = it },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            if (loading) {
                item(key = "skeleton") {
                    PetalSkeletonGroup(rowCount = 6)
                }
            } else if (filtered.isEmpty()) {
                item(key = "empty") {
                    PetalInfoCard(
                        icon = SpectraIcons.Search,
                        title = "No apps found",
                        subtitle = "Try a different search, or turn on system apps.",
                        isError = false,
                    )
                }
            }

            itemsIndexed(filtered, key = { _, a -> a.packageName }) { index, app ->
                PetalGroupRow(
                    icon = SpectraIcons.Apps,
                    title = app.label,
                    subtitle = app.packageName,
                    position = petalGroupPositionFor(index, filtered.size),
                    onClick = { openApp = app },
                )
            }
        }
    }

    openApp?.let { app ->
        ActivityListSheet(
            app = app,
            favorites = favorites,
            onDismiss = { openApp = null },
            onLaunch = { runLaunch(it) },
            onFavorite = { comp, on -> setFavorite(comp, on) },
            onToast = { toast(it) },
        )
    }
}

@Composable
private fun ActivityListSheet(
    app: AppEntry,
    favorites: List<String>,
    onDismiss: () -> Unit,
    onLaunch: (LaunchSpec) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var activities by remember { mutableStateOf<List<ActivityEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ActivityEntry?>(null) }

    LaunchedEffect(app.packageName) {
        activities = withContext(Dispatchers.IO) { ActivityStudioHelper.loadActivities(context, app.packageName) }
        loading = false
    }
    var filterMode by remember { mutableStateOf("all") } // "all", "exported", "private"
    val shown = remember(activities, query, filterMode) {
        activities.filter { a ->
            val modeOk = when (filterMode) {
                "exported" -> a.directlyLaunchable
                "private" -> !a.directlyLaunchable
                else -> true
            }
            val queryOk = query.isBlank() || a.label.contains(query, true) || a.className.contains(query, true)
            modeOk && queryOk
        }
    }

    PetalBottomSheet(onDismissRequest = onDismiss, title = app.label) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PetalGroupTextFieldRow(
                icon = SpectraIcons.Search,
                label = "Search ${activities.size} activities",
                value = query,
                onValueChange = { query = it },
                position = PetalGroupPosition.SINGLE,
            )
            ExpressiveButtonGroup(
                items = listOf(
                    ExpressiveSegmentItem("all", "All"),
                    ExpressiveSegmentItem("exported", "Exported"),
                    ExpressiveSegmentItem("private", "Private"),
                ),
                selectedId = filterMode,
                onItemSelected = { filterMode = it },
            )
            if (loading) {
                PetalSkeletonGroup(rowCount = 6)
            } else if (shown.isEmpty()) {
                Text("No activities found.", style = PetalText.rowSubtitle)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(shown, key = { _, a -> a.className }) { index, a ->
                        PetalGroupRow(
                            icon = if (a.directlyLaunchable) SpectraIcons.LockOpen else SpectraIcons.Lock,
                            title = a.label,
                            subtitle = a.className,
                            position = petalGroupPositionFor(index, shown.size),
                            onClick = { selected = a },
                            trailing = {
                                if (a.component in favorites) {
                                    Icon(SpectraIcons.Star, "Favorite", tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        LaunchDialog(
            entry = entry,
            isFavorite = entry.component in favorites,
            onDismiss = { selected = null },
            onLaunch = { onLaunch(it); selected = null },
            onFavorite = { onFavorite(entry.component, it) },
            onPin = { spec ->
                val ok = ActivityStudioHelper.pinShortcut(context, entry, spec)
                onToast(if (ok) "Shortcut requested — confirm on your home screen" else "Pinned shortcuts aren't supported by this launcher")
            },
        )
    }
}

@Composable
private fun LaunchDialog(
    entry: ActivityEntry,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onLaunch: (LaunchSpec) -> Unit,
    onFavorite: (Boolean) -> Unit,
    onPin: (LaunchSpec) -> Unit,
) {
    var action by remember { mutableStateOf("") }
    var data by remember { mutableStateOf("") }
    var extras by remember { mutableStateOf("") }
    var fav by remember { mutableStateOf(isFavorite) }

    fun spec() = LaunchSpec(
        packageName = entry.packageName,
        className = entry.className,
        action = action,
        data = data,
        extras = ActivityStudioHelper.parseExtras(extras),
    )

    PetalDialog(
        onDismissRequest = onDismiss,
        title = entry.label,
        confirmText = "Launch",
        onConfirm = { onLaunch(spec()) },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                entry.component,
                style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
            )
            Text(
                when {
                    entry.directlyLaunchable -> "Exported — launches without Shizuku."
                    !entry.enabled -> "Disabled component — may fail to start."
                    else -> "Private — launched through Shizuku."
                },
                style = PetalText.rowSubtitle,
            )
            PetalSettingsSection(title = "Optional launch details") {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Code,
                    label = "Action, e.g. android.intent.action.VIEW",
                    value = action,
                    onValueChange = { action = it },
                    position = PetalGroupPosition.TOP,
                )
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Code,
                    label = "Data URI",
                    value = data,
                    onValueChange = { data = it },
                    position = PetalGroupPosition.MIDDLE,
                )
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Tune,
                    label = "String extras, one key=value per line",
                    value = extras,
                    onValueChange = { extras = it },
                    singleLine = false,
                    position = PetalGroupPosition.BOTTOM,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetalTonalButton(onClick = { onPin(spec()) }, modifier = Modifier.weight(1f)) {
                    Icon(SpectraIcons.PushPin, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Shortcut")
                }
                PetalTonalButton(
                    onClick = { fav = !fav; onFavorite(fav) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(if (fav) SpectraIcons.Star else SpectraIcons.StarBorder, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (fav) "Favorited" else "Favorite")
                }
            }
        }
    }
}
