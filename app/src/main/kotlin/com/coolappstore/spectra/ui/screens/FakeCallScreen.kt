// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.coolappstore.spectra.features.fakecall.FakeCallOverlayService
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.delay

@Composable
fun FakeCallScreen(navController: NavController) {
    val context = LocalContext.current
    var callerName by remember { mutableStateOf("Mom") }
    var callerNumber by remember { mutableStateOf("+91 98765 43210") }
    var callerAvatar by remember { mutableStateOf("M") }
    var delaySeconds by remember { mutableIntStateOf(5) }
    var ringtoneType by remember { mutableStateOf("Default") }
    var dialerStyle by remember { mutableStateOf(FakeCallOverlayService.detectDefaultDialerStyle()) }
    var isScheduled by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }

    val avatarOptions = listOf("M", "D", "S", "B", "G", "A", "F", "O", "DR", "EX", "AI", "VIP", "H", "W")
    val ringtoneOptions = listOf("Default", "Vibrate Only")
    val dialerStyles = listOf("ColorOS / OxygenOS", "Samsung One UI", "Google Pixel", "Xiaomi HyperOS", "Spectra")

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasOverlay = Settings.canDrawOverlays(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(isScheduled) {
        if (isScheduled) {
            countdown = delaySeconds
            while (countdown > 0) {
                delay(1000L)
                countdown--
            }
            isScheduled = false
            FakeCallOverlayService.start(context, callerName, callerNumber, callerAvatar, ringtoneType, dialerStyle)
        }
    }

    val hasContactPerm = remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri?.let {
            try {
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                cursor?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIdx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                        val idIdx = c.getColumnIndex(ContactsContract.Contacts._ID)
                        if (nameIdx >= 0) callerName = c.getString(nameIdx) ?: callerName
                        val id = if (idIdx >= 0) c.getString(idIdx) else null
                        if (id != null) {
                            val phones = context.contentResolver.query(
                                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                                null,
                                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                                arrayOf(id),
                                null,
                            )
                            phones?.use { p ->
                                if (p.moveToFirst()) {
                                    val numIdx = p.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                    if (numIdx >= 0) callerNumber = p.getString(numIdx) ?: callerNumber
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("FakeCallScreen", "Handled Exception", e) }
        }
    }

    val contactPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasContactPerm.value = granted
        if (granted) contactPicker.launch(null)
    }

    SpectraScaffold(
        title = "Fake Call",
        subtitle = "Simulated incoming call",
        pageKey = "fake_call",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Fake Call",
                    subtitle = "Simulates a full-screen incoming call overlay",
                    statusText = when {
                        isScheduled -> "Ringing in ${countdown}s"
                        hasOverlay -> "Ready"
                        else -> "Overlay Needed"
                    },
                    icon = Icons.Rounded.PhoneInTalk,
                    statusActive = hasOverlay,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Display Over Other Apps Required",
                        subtitle = "This allows the fake call screen to appear over other apps.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    )
                }
            }

            item(key = "caller") {
                PetalSettingsSection(title = "Caller Details") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Contacts,
                            title = "Pick from Contacts",
                            subtitle = "Auto-fill name & phone number",
                            actionLabel = "Pick",
                            onClick = {
                                if (hasContactPerm.value) contactPicker.launch(null)
                                else contactPerm.launch(Manifest.permission.READ_CONTACTS)
                            },
                        )
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Caller Avatar", style = PetalText.rowTitle)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(avatarOptions.size) { i ->
                                            val selectedAvatar = callerAvatar == avatarOptions[i]
                                            Surface(
                                                onClick = { callerAvatar = avatarOptions[i] },
                                                shape = CircleShape,
                                                color = if (selectedAvatar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = if (selectedAvatar) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(avatarOptions[i], style = PetalText.rowTitle, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        textField(
                            icon = Icons.Rounded.Person,
                            label = "Caller Name",
                            value = callerName,
                            onValueChange = { callerName = it },
                        )
                        textField(
                            icon = Icons.Rounded.Phone,
                            label = "Phone Number",
                            value = callerNumber,
                            onValueChange = { callerNumber = it },
                        )
                    }
                }
            }

            item(key = "dialer_ui") {
                PetalSettingsSection(title = "OEM Dialer UI Style") {
                    PetalRowGroup {
                        dialerStyles.forEach { style ->
                            radio(
                                icon = Icons.Rounded.PhoneInTalk,
                                title = style,
                                subtitle = if (style == FakeCallOverlayService.detectDefaultDialerStyle()) "Detected for your device" else "Simulated OEM call screen",
                                selected = dialerStyle == style,
                                onClick = { dialerStyle = style },
                            )
                        }
                    }
                }
            }

            item(key = "options") {
                PetalSettingsSection(title = "Call Options") {
                    PetalRowGroup {
                        ringtoneOptions.forEach { opt ->
                            radio(
                                icon = Icons.Rounded.Notifications,
                                title = opt,
                                subtitle = if (opt == "Default") "Play default ringtone" else "Silent vibration only",
                                selected = ringtoneType == opt,
                                onClick = { ringtoneType = opt },
                            )
                        }
                        slider(
                            icon = Icons.Rounded.Timer,
                            title = "Trigger Delay",
                            subtitle = "Instant to 60 seconds",
                            valueLabel = if (delaySeconds == 0) "Instant" else "${delaySeconds}s",
                            value = delaySeconds.toFloat(),
                            onValueChange = { delaySeconds = it.toInt() },
                            valueRange = 0f..60f,
                        )
                    }
                }
            }

            if (isScheduled) {
                item(key = "countdown") {
                    PetalSettingsSection(title = "Scheduled") {
                        PetalRowGroup {
                            progress(
                                icon = Icons.Rounded.PhoneInTalk,
                                title = "Incoming call in ${countdown}s…",
                                progress = if (delaySeconds > 0) 1f - countdown.toFloat() / delaySeconds else 1f,
                                valueLabel = "${countdown}s",
                            )
                            action(
                                icon = Icons.Rounded.Close,
                                title = "Cancel Scheduled Call",
                                actionLabel = "Cancel",
                                danger = true,
                                onClick = { isScheduled = false },
                            )
                        }
                    }
                }
            } else {
                item(key = "trigger") {
                    PetalButton(
                        onClick = { if (hasOverlay) isScheduled = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = callerNumber.isNotBlank() && hasOverlay,
                    ) {
                        Icon(Icons.Rounded.Call, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (delaySeconds == 0) "Trigger Fake Call Now" else "Schedule Fake Call (${delaySeconds}s)",
                            style = PetalText.button,
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How It Works",
                    subtitle = "Draws a full-screen call UI over all other apps using the overlay permission with accept and decline buttons.",
                    isError = false,
                )
            }
        }
    }
}
