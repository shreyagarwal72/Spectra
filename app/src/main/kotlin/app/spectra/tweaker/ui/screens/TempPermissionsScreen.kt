// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.temppermissions.TempGrant
import app.spectra.tweaker.features.temppermissions.TempGrantCodec
import app.spectra.tweaker.features.temppermissions.TempPermissions
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PickableApp(val pkg: String, val label: String)

private fun shortName(permission: String) = permission.substringAfterLast('.')

@Composable
fun TempPermissionsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ready by ShizukuManager.readyFlow.collectAsState()
    val json by AppPreferences.get(AppPreferences.TEMP_PERMS_JSON, "").collectAsState(initial = "")
    val grants = TempGrantCodec.decode(json).sortedBy { it.expiresAt }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showSheet by remember { mutableStateOf(false) }

    // Tick the countdown and retry anything that is overdue.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            if (ShizukuManager.isReady()) TempPermissions.sweep(context.applicationContext)
            delay(15_000)
        }
    }

    SpectraScaffold(
        title = "Temporary Permissions",
        subtitle = "Grant for minutes, auto-revoke after",
        pageKey = "temp_permissions",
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
                    title = if (ready) "Shizuku active" else "Shizuku required",
                    subtitle = "Give an app camera, mic or location only while you need it",
                    statusText = if (ready) "${grants.size} active" else "Needs Shizuku",
                    icon = SpectraIcons.Timer,
                    statusActive = ready,
                )
            }

            item(key = "new") {
                PetalButton(
                    onClick = { showSheet = true },
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(SpectraIcons.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("New temporary grant", style = PetalText.button)
                }
            }

            if (grants.isNotEmpty()) {
                item(key = "grants") {
                    PetalSettingsSection(title = "Active grants (${grants.size})") {
                        grants.forEachIndexed { index, g ->
                            val left = g.expiresAt - now
                            PetalGroupRow(
                                icon = SpectraIcons.VpnKey,
                                title = "${g.label} · ${shortName(g.permission)}",
                                subtitle = if (left > 0) "Revokes in ${(left + 59_999) / 60_000} min"
                                else "Expired, waiting for Shizuku to revoke",
                                position = petalGroupPositionFor(index, grants.size),
                                onClick = {},
                                trailing = {
                                    IconButton(onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) { TempPermissions.revokeNow(context.applicationContext, g) }
                                            SpectraSounds.toastText(
                                                context,
                                                if (ok) "Revoked ${shortName(g.permission)}" else "Could not revoke (is Shizuku running?)",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }) {
                                        Icon(SpectraIcons.Lock, trText("Revoke now"), tint = MaterialTheme.colorScheme.error)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Good to know",
                    subtitle = "Only permissions the app does not hold yet can be granted, so a permission you gave " +
                        "permanently is never taken away. If the phone restarts or Shizuku stops, the revoke runs " +
                        "as soon as Shizuku is back.",
                    isError = false,
                )
            }
        }
    }

    if (showSheet) {
        GrantSheet(
            onDismiss = { showSheet = false },
            onGrant = { app, perm, minutes ->
                showSheet = false
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        TempPermissions.grant(context.applicationContext, app.pkg, app.label, perm, minutes)
                    }
                    SpectraSounds.toastText(
                        context,
                        if (ok) "${shortName(perm)} granted to ${app.label} for $minutes min" else "Grant failed (is Shizuku running?)",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }
}

@Composable
private fun GrantSheet(
    onDismiss: () -> Unit,
    onGrant: (PickableApp, String, Int) -> Unit,
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<PickableApp>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<PickableApp?>(null) }
    var perms by remember { mutableStateOf<List<String>?>(null) }
    var perm by remember { mutableStateOf<String?>(null) }
    var minutes by remember { mutableStateOf("15") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { PickableApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }

    LaunchedEffect(selected) {
        val app = selected
        perms = null
        perm = null
        if (app != null) {
            perms = withContext(Dispatchers.IO) { TempPermissions.grantablePermissions(context, app.pkg) }
        }
    }

    PetalBottomSheet(onDismissRequest = onDismiss, title = selected?.label ?: "Choose an app") {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            val app = selected
            if (app == null) {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Search,
                    label = "Search apps",
                    value = query,
                    onValueChange = { query = it },
                    position = PetalGroupPosition.SINGLE,
                )
                val shown = apps.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }.take(60)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    shown.forEachIndexed { i, a ->
                        PetalGroupRow(
                            icon = SpectraIcons.Apps,
                            title = a.label,
                            subtitle = a.pkg,
                            position = petalGroupPositionFor(i, shown.size),
                            onClick = { selected = a },
                        )
                    }
                }
            } else {
                val list = perms
                if (list == null) {
                    Text("Reading permissions…", style = PetalText.caption)
                } else if (list.isEmpty()) {
                    Text(
                        "This app has no runtime permission left to grant (it either holds them all or declares none).",
                        style = PetalText.caption,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        list.forEachIndexed { i, p ->
                            PetalGroupRow(
                                icon = SpectraIcons.VpnKey,
                                title = shortName(p),
                                subtitle = p,
                                position = petalGroupPositionFor(i, list.size),
                                onClick = { perm = p },
                                trailing = {
                                    if (perm == p) Icon(SpectraIcons.Check, trText("Selected"), tint = MaterialTheme.colorScheme.primary)
                                },
                            )
                        }
                    }
                    Text("Revoke after", style = PetalText.rowTitle)
                    ExpressiveButtonGroup(
                        items = listOf(
                            ExpressiveSegmentItem("5", "5 min"),
                            ExpressiveSegmentItem("15", "15 min"),
                            ExpressiveSegmentItem("30", "30 min"),
                            ExpressiveSegmentItem("60", "1 h"),
                            ExpressiveSegmentItem("240", "4 h"),
                        ),
                        selectedId = minutes,
                        onItemSelected = { minutes = it },
                    )
                    PetalButton(
                        onClick = { perm?.let { onGrant(app, it, minutes.toIntOrNull() ?: 15) } },
                        enabled = perm != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Grant temporarily", style = PetalText.button)
                    }
                }
            }
            Spacer(Modifier.padding(bottom = 12.dp))
        }
    }
}
