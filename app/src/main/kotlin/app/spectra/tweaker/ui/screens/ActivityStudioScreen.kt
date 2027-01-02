// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.PetalEmptyState
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.graphics.drawable.toBitmap
import app.spectra.tweaker.ui.m3e.PetalGroupListRow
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
import app.spectra.tweaker.ui.m3e.TrText as Text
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

private val iconCache = android.util.LruCache<String, ImageBitmap>(200)

/** App icon, or the activity's own icon when [cls] is given. Loaded off the main thread and cached. */
@Composable
private fun StudioIcon(pkg: String, cls: String? = null) {
    val context = LocalContext.current
    val key = "$pkg/${cls.orEmpty()}"
    val icon by produceState(iconCache.get(key), key) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                val drawable = if (cls == null) pm.getApplicationIcon(pkg) else pm.getActivityIcon(ComponentName(pkg, cls))
                drawable.toBitmap(96, 96).asImageBitmap()
            }.getOrNull()?.also { iconCache.put(key, it) }
        }
    }
    icon.let {
        if (it != null) Image(it, null, Modifier.size(40.dp)) else Icon(SpectraIcons.Apps, null, Modifier.size(40.dp))
    }
}

@Composable
private fun StudioRow(index: Int, count: Int, pkg: String, cls: String?, title: String, subtitle: String,
    onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    PetalGroupListRow(
        position = petalGroupPositionFor(index, count),
        selected = false,
        onClick = onClick,
        leading = { StudioIcon(pkg, cls) },
        content = {
            Text(title, style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = PetalText.rowSubtitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        trailing = { trailing() },
    )
}

@Composable
fun ActivityStudioScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    val favJson by AppPreferences.get(AppPreferences.ACTIVITY_STUDIO_FAVORITES, "").collectAsState("")
    val recentJson by AppPreferences.get(AppPreferences.ACTIVITY_STUDIO_RECENTS, "").collectAsState("")
    val favorites = remember(favJson) { ActivityStudioHelper.decodeFavorites(favJson) }
    val recents = remember(recentJson) { ActivityStudioHelper.decodeFavorites(recentJson) }

    var tab by remember { mutableStateOf("apps") }
    var includeSystem by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var openApp by remember { mutableStateOf<AppEntry?>(null) }
    var activities by remember { mutableStateOf<List<ActivityEntry>>(emptyList()) }
    var selected by remember { mutableStateOf<ActivityEntry?>(null) }

    LaunchedEffect(includeSystem) {
        loading = true
        apps = withContext(Dispatchers.IO) { ActivityStudioHelper.loadApps(context, includeSystem) }
        loading = false
    }
    LaunchedEffect(openApp) {
        activities = emptyList()
        val pkg = openApp?.packageName ?: return@LaunchedEffect
        loading = true
        activities = withContext(Dispatchers.IO) { ActivityStudioHelper.loadActivities(context, pkg) }
        loading = false
    }
    BackHandler(enabled = openApp != null) { openApp = null; query = "" }

    fun toast(msg: String) = SpectraSounds.toastText(context, msg, Toast.LENGTH_SHORT).show()
    fun save(key: androidx.datastore.preferences.core.Preferences.Key<String>, list: List<String>) {
        scope.launch { AppPreferences.set(key, ActivityStudioHelper.encodeFavorites(list)) }
    }
    fun toggleFavorite(c: String) =
        save(AppPreferences.ACTIVITY_STUDIO_FAVORITES, if (c in favorites) favorites - c else favorites + c)
    fun runLaunch(spec: LaunchSpec) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { ActivityStudioHelper.launch(context, spec) }
            if (result is LaunchResult.Failed) toast(result.message)
            else save(AppPreferences.ACTIVITY_STUDIO_RECENTS,
                (listOf("${spec.packageName}/${spec.className}") + recents).distinct().take(25))
        }
    }
    fun openDetails(component: String) {
        val spec = ActivityStudioHelper.parseComponent(component) ?: return
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                ActivityStudioHelper.loadActivities(context, spec.packageName).firstOrNull { it.className == spec.className }
            }
            if (found != null) selected = found else toast("That activity is no longer installed")
        }
    }

    fun matches(vararg text: String) = query.isBlank() || text.any { it.contains(query, true) }

    SpectraScaffold(
        title = openApp?.label ?: "Activity Studio",
        subtitle = openApp?.packageName ?: "Launch any activity, even hidden ones",
        pageKey = "activity_studio",
        onBack = { if (openApp != null) { openApp = null; query = "" } else navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!shizukuReady) {
                item(key = "shizuku") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Private activities need Shizuku",
                        subtitle = "Public ones launch without it.",
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }
            if (openApp == null) {
                item(key = "tabs") {
                    ExpressiveButtonGroup(
                        items = listOf(
                            ExpressiveSegmentItem("apps", "Apps"),
                            ExpressiveSegmentItem("favorites", "Favorites"),
                            ExpressiveSegmentItem("recents", "Recents"),
                        ),
                        selectedId = tab,
                        onItemSelected = { tab = it },
                    )
                }
            }
            item(key = "search") {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Search, label = "Search", value = query,
                    onValueChange = { query = it }, position = PetalGroupPosition.SINGLE,
                )
            }
            if (loading) item(key = "loading") { PetalSkeletonGroup(rowCount = 6) }

            val app = openApp
            if (app != null) {
                val shown = activities.filter { matches(it.label, it.className) }
                itemsIndexed(shown, key = { _, a -> a.component }) { i, a ->
                    StudioRow(i, shown.size, a.packageName, a.className, a.label,
                        (if (a.directlyLaunchable) "" else "Private · ") + a.className, { selected = a }) {
                        IconButton(onClick = { runLaunch(LaunchSpec(a.packageName, a.className)) }) {
                            Icon(SpectraIcons.RocketLaunch, trText("Launch"))
                        }
                    }
                }
            } else if (tab == "apps") {
                item(key = "system") {
                    PetalGroupToggleRow(
                        icon = SpectraIcons.Apps, title = "Show system apps", checked = includeSystem,
                        onCheckedChange = { includeSystem = it }, position = PetalGroupPosition.SINGLE,
                    )
                }
                val shown = apps.filter { matches(it.label, it.packageName) }
                itemsIndexed(shown, key = { _, a -> a.packageName }) { i, a ->
                    StudioRow(i, shown.size, a.packageName, null, a.label, a.packageName, { openApp = a; query = "" })
                }
            } else {
                val shown = (if (tab == "favorites") favorites else recents).filter { matches(it) }
                if (shown.isEmpty()) item(key = "empty") { PetalEmptyState("Nothing here yet.") }
                itemsIndexed(shown, key = { _, c -> c }) { i, c ->
                    val pkg = c.substringBefore('/')
                    StudioRow(i, shown.size, pkg, c.substringAfter('/'), c.substringAfterLast('.'), pkg, { openDetails(c) }) {
                        IconButton(onClick = { ActivityStudioHelper.parseComponent(c)?.let { runLaunch(it) } }) {
                            Icon(SpectraIcons.RocketLaunch, trText("Launch"))
                        }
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
            onLaunch = { runLaunch(it); selected = null },
            onFavorite = { toggleFavorite(entry.component) },
            onPin = { spec, name ->
                val ok = ActivityStudioHelper.pinShortcut(context, entry, spec, name)
                toast(if (ok) "Confirm the shortcut on your home screen" else "Your launcher does not support this")
            },
            onCopy = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Activity", entry.component))
                toast("Copied")
            },
            onShare = { share(context, ActivityStudioHelper.buildShellCommand(it)) },
        )
    }
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, trText("Share launch command"))) }
}

@Composable
private fun LaunchDialog(
    entry: ActivityEntry,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onLaunch: (LaunchSpec) -> Unit,
    onFavorite: () -> Unit,
    onPin: (LaunchSpec, String) -> Unit,
    onCopy: () -> Unit,
    onShare: (LaunchSpec) -> Unit,
) {
    var name by remember { mutableStateOf(entry.label) }
    var action by remember { mutableStateOf("") }
    var data by remember { mutableStateOf("") }
    var mime by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var extras by remember { mutableStateOf("") }

    fun spec() = LaunchSpec(
        entry.packageName, entry.className, action, data,
        ActivityStudioHelper.parseExtras(extras), mime, category,
    )

    PetalDialog(onDismissRequest = onDismiss, title = entry.label, confirmText = "Launch", onConfirm = { onLaunch(spec()) }) {
        Column(
            Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(entry.component, style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace))
            @Composable
            fun field(label: String, value: String, single: Boolean = true, onChange: (String) -> Unit) =
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Code, label = label, value = value, onValueChange = onChange,
                    singleLine = single, position = PetalGroupPosition.SINGLE,
                )
            field("Shortcut name", name) { name = it }
            field("Action", action) { action = it }
            field("Data URI", data) { data = it }
            field("MIME type", mime) { mime = it }
            field("Category", category) { category = it }
            field("Extras: key=value, int:/long:/bool:", extras, false) { extras = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetalTonalButton(onClick = { onPin(spec(), name) }, modifier = Modifier.weight(1f)) { Text("Shortcut") }
                PetalTonalButton(onClick = onFavorite, modifier = Modifier.weight(1f)) {
                    Text(if (isFavorite) "Unfavorite" else "Favorite")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetalTonalButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Copy name") }
                PetalTonalButton(onClick = { onShare(spec()) }, modifier = Modifier.weight(1f)) { Text("Share command") }
            }
        }
    }
}
