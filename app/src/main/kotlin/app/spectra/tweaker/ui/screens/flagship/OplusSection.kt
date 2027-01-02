// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens.flagship

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.flagship.FlagshipUnlocksHelper
import app.spectra.tweaker.features.flagship.OplusAnimLevel
import app.spectra.tweaker.features.flagship.OplusEffectsHelper
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.OplusAodPreview
import app.spectra.tweaker.ui.m3e.OplusEffectPreview
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** ColorOS / OxygenOS section modeled on TrueColorOS. */
fun LazyListScope.oplusSection(
    context: Context,
    scope: CoroutineScope,
    shizukuReady: Boolean,
    isBusy: Boolean,
    writeBlocked: Boolean,
    tweakStates: MutableMap<String, Boolean>,
    effectStates: MutableMap<String, Boolean>,
    animLevel: OplusAnimLevel?,
    restoreOnBoot: Boolean,
    restartUiAfterChange: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onWriteBlockedChange: (Boolean) -> Unit,
    onAnimLevelChange: (OplusAnimLevel?) -> Unit,
    onRefresh: () -> Unit,
) {
    if (writeBlocked) {
        item(key = "oplus_blocked") {
            PetalInfoCard(
                icon = Icons.Rounded.Warning,
                title = "Settings writes are blocked",
                subtitle = FlagshipUnlocksHelper.PERMISSION_HINT,
                isError = true,
                actionLabel = "Open",
                onAction = {
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (_: Exception) {
                        SpectraSounds.toastText(context, "Open Settings > Developer options manually", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }

    item(key = "oplus_effects") {
        PetalSettingsSection(title = "Effects") {
            OplusEffectsHelper.effects.forEach { fx ->
                val on = effectStates[fx.id] == true
                PetalGroupContainerCard {
                    Box(Modifier.padding(12.dp)) {
                        OplusEffectPreview(style = fx.style, enabled = on)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fx.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                fx.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PetalSwitch(
                            checked = on,
                            enabled = shizukuReady && !isBusy,
                            onCheckedChange = { enable ->
                                scope.launch {
                                    onBusyChange(true)
                                    val res = OplusEffectsHelper.setEffect(fx, enable, restartUiAfterChange)
                                    onWriteBlockedChange(FlagshipUnlocksHelper.permissionBlocked)
                                    if (res.applied) effectStates[fx.id] = enable
                                    SpectraSounds.toastText(
                                        context,
                                        when {
                                            !res.applied -> FlagshipUnlocksHelper.lastError
                                                ?: "Failed to ${if (enable) "apply" else "disable"} ${fx.title}"
                                            res.uiRestarted == false -> "${fx.title} saved, but System UI did not restart — use Force Stop System UI"
                                            else -> "${fx.title} ${if (enable) "on" else "off"}"
                                        },
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    onRefresh()
                                    onBusyChange(false)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    item(key = "oplus_aod") {
        val aodTweak = FlagshipUnlocksHelper.allTweaks.first { it.id == "oplus_full_screen_aod" }
        val aodFull = tweakStates[aodTweak.id] == true
        val aodColor = MaterialTheme.colorScheme.primary
        fun pickAod(full: Boolean) {
            if (!shizukuReady || isBusy || full == aodFull) return
            scope.launch {
                onBusyChange(true)
                val ok = FlagshipUnlocksHelper.applyTweak(aodTweak, full)
                if (ok) {
                    tweakStates[aodTweak.id] = full
                    if (restartUiAfterChange && !FlagshipUnlocksHelper.reloadSystemUi()) {
                        SpectraSounds.toastText(context, "Saved, but System UI did not restart — use Force Stop", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    onWriteBlockedChange(FlagshipUnlocksHelper.permissionBlocked)
                    SpectraSounds.toastText(context, FlagshipUnlocksHelper.lastError ?: "Failed to change AOD style", Toast.LENGTH_SHORT).show()
                }
                onBusyChange(false)
            }
        }
        PetalSettingsSection(title = "Always-On Display") {
            PetalGroupContainerCard {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    listOf(true to "Full-screen AOD", false to "Partial screen").forEach { (full, label) ->
                        val sel = aodFull == full
                        Column(
                            Modifier.weight(1f).clickable { pickAod(full) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OplusAodPreview(fullScreen = full, selected = sel, selectedColor = aodColor)
                            Text(
                                label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (sel) aodColor else MaterialTheme.colorScheme.onSurface,
                            )
                            RadioButton(selected = sel, onClick = { pickAod(full) }, enabled = shizukuReady && !isBusy)
                        }
                    }
                }
                Text(
                    "Full-screen shows your wallpaper on AOD. Turn Always-On Display on in system Settings first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }

    item(key = "oplus_anim_level") {
        PetalSettingsSection(title = "Animation & Blur Tier") {
            PetalGroupContainerCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        animLevel?.summary ?: "Sets persist.sys.oplus.anim_level (requires root on most builds). Reboot for full effect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExpressiveButtonGroup(
                        items = OplusAnimLevel.entries.map {
                            ExpressiveSegmentItem(it.name, it.label)
                        },
                        selectedId = animLevel?.name ?: "",
                        onItemSelected = { id ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val target = OplusAnimLevel.valueOf(id)
                            scope.launch {
                                onBusyChange(true)
                                val ok = FlagshipUnlocksHelper.applyOplusAnimLevel(target)
                                if (ok) {
                                    onAnimLevelChange(target)
                                    SpectraSounds.toastText(
                                        context,
                                        "Set ${FlagshipUnlocksHelper.ANIM_LEVEL_PROP} = ${target.value} (${target.label})",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    SpectraSounds.toastText(
                                        context,
                                        FlagshipUnlocksHelper.lastError ?: "Failed to set animation tier",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                onBusyChange(false)
                            }
                        },
                    )
                }
            }
        }
    }

    item(key = "oplus_behaviour") {
        PetalSettingsSection(title = "Behaviour") {
            PetalRowGroup {
                toggle(
                    icon = Icons.Rounded.Power,
                    title = "Turn Back On After Restart",
                    subtitle = "When Shizuku starts after a reboot, the effects you had on come back by themselves.",
                    checked = restoreOnBoot,
                    onCheckedChange = { v -> scope.launch { AppPreferences.set(AppPreferences.OPLUS_FX_RESTORE_ON_BOOT, v) } },
                )
                toggle(
                    icon = Icons.Rounded.Refresh,
                    title = "Restart System UI After A Change",
                    subtitle = "Needed for changes to show. The screen flickers and your phone locks for a moment.",
                    checked = restartUiAfterChange,
                    onCheckedChange = { v -> scope.launch { AppPreferences.set(AppPreferences.OPLUS_FX_RESTART_UI, v) } },
                )
                action(
                    icon = Icons.Rounded.Terminal,
                    title = "Restart UI Now",
                    subtitle = "Restart System UI so pending effects show immediately",
                    actionLabel = "Restart",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        scope.launch {
                            val ok = FlagshipUnlocksHelper.reloadSystemUi()
                            SpectraSounds.toastText(context, if (ok) "System UI restarted" else "Couldn't restart System UI — try Force Stop", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                action(
                    icon = Icons.Rounded.Warning,
                    title = "Force Stop System UI",
                    subtitle = "Stronger restart when Restart UI Now does nothing. The screen flickers",
                    actionLabel = "Stop",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        scope.launch {
                            val ok = FlagshipUnlocksHelper.forceStopSystemUi()
                            SpectraSounds.toastText(context, if (ok) "System UI restarted" else "Force stop failed — check Shizuku", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                action(
                    icon = Icons.Rounded.Info,
                    title = "Copy Oplus Diagnostics",
                    subtitle = "Copies device info and every blur, glass, AOD and material key your phone has, so a tweak that does nothing can be checked",
                    actionLabel = "Copy",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        scope.launch {
                            val text = FlagshipUnlocksHelper.diagnostics()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Spectra diagnostics", text))
                            SpectraSounds.toastText(context, "Diagnostics copied (${text.length} chars)", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                action(
                    icon = Icons.Rounded.RestartAlt,
                    title = "Reset To Stock",
                    subtitle = "Turn every effect above off and restore the OEM look",
                    actionLabel = "Reset",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        scope.launch {
                            onBusyChange(true)
                            val res = OplusEffectsHelper.resetToStock(restartUiAfterChange)
                            onRefresh()
                            onBusyChange(false)
                            SpectraSounds.toastText(
                                context,
                                when {
                                    !res.applied -> "Some effects could not be reset"
                                    res.uiRestarted == false -> "Reset done, but System UI did not restart — use Force Stop"
                                    else -> "Reset to stock"
                                },
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }
        }
    }
}
