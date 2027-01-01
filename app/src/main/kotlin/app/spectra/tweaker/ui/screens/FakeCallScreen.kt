// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.fakecall.CallEngine
import app.spectra.tweaker.features.fakecall.FakeCallAlarmScheduler
import app.spectra.tweaker.features.fakecall.FakeCallAvatarStore
import app.spectra.tweaker.features.fakecall.FakeCallConfig
import app.spectra.tweaker.features.fakecall.FakeCallLauncher
import app.spectra.tweaker.features.fakecall.FakeCallPreviewCard
import app.spectra.tweaker.features.fakecall.FakeCallRingtone
import app.spectra.tweaker.features.fakecall.FakeCallSetup
import app.spectra.tweaker.features.fakecall.FakeCallStyles
import app.spectra.tweaker.features.fakecall.FakeCallVoices
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class FakeCallPerms(
    val overlay: Boolean,
    val notifications: Boolean,
    val fullScreen: Boolean,
    val exactAlarm: Boolean,
)

private fun readPerms(ctx: Context) = FakeCallPerms(
    overlay = Settings.canDrawOverlays(ctx),
    notifications = NotificationManagerCompat.from(ctx).areNotificationsEnabled(),
    fullScreen = Build.VERSION.SDK_INT < 34 ||
        ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
    exactAlarm = FakeCallAlarmScheduler.canScheduleExact(ctx),
)

@Composable
fun FakeCallScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(FakeCallConfig()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val raw = AppPreferences.get(AppPreferences.FAKE_CALL_CONFIG, "").first()
        if (raw.isNotBlank()) config = FakeCallConfig.fromJson(raw)
        loaded = true
    }
    LaunchedEffect(config, loaded) {
        if (loaded) {
            delay(350)
            AppPreferences.set(AppPreferences.FAKE_CALL_CONFIG, config.toJson())
        }
    }

    var perms by remember { mutableStateOf(readPerms(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) perms = readPerms(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Scheduling. The alarm fires even if the app is closed; this state only drives the countdown UI.
    var scheduledAt by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(scheduledAt) {
        while (scheduledAt > 0L) {
            now = System.currentTimeMillis()
            if (now >= scheduledAt) { scheduledAt = 0L; break }
            delay(250)
        }
    }
    val isScheduled = scheduledAt > 0L
    val countdown = ((scheduledAt - now) / 1000L).toInt().coerceAtLeast(0) + if (isScheduled) 1 else 0

    // Pickers
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            FakeCallAvatarStore.importUri(context, it)?.let { path -> config = config.copy(avatarPath = path) }
                ?: SpectraSounds.toastText(context, "Couldn't load that photo", Toast.LENGTH_SHORT).show()
        }
    }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            persistRead(context, it)
            config = config.copy(ringtoneType = FakeCallRingtone.CUSTOM, ringtoneUri = it.toString())
        }
    }
    val voicePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            persistRead(context, it)
            config = config.copy(voiceUri = it.toString())
        }
    }
    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri?.let { config = readContact(context, it, config) }
    }
    val hasContactPerm = remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    val contactPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasContactPerm.value = granted
        if (granted) contactPicker.launch(null)
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        perms = readPerms(context)
        if (!perms.notifications) context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            config = config.copy(echoVoice = false)
            SpectraSounds.toastText(context, "Microphone permission is needed for voice echo", Toast.LENGTH_SHORT).show()
        }
    }

    val avatarOptions = listOf("M", "D", "S", "B", "G", "A", "F", "O", "DR", "EX", "AI", "VIP", "H", "W")
    val detectedStyle = remember { detectDeviceStyle() }

    SpectraScaffold(
        title = "Fake Call",
        subtitle = "Simulated incoming call",
        pageKey = "fake_call",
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
                    title = "Fake Call",
                    subtitle = "Android 17 style call screen with in-call controls",
                    statusText = when {
                        isScheduled -> "Ringing in ${countdown}s"
                        !perms.notifications -> "Notifications Off"
                        else -> "Ready"
                    },
                    icon = Icons.Rounded.PhoneInTalk,
                    statusActive = perms.notifications,
                )
            }

            item(key = "preview") { FakeCallPreviewCard(config) }

            if (!perms.notifications) {
                item(key = "perm_notif") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications Required",
                        subtitle = "The call runs as a call notification, which also shows the call chip in the status bar.",
                        isError = true,
                        actionLabel = "Allow",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    )
                }
            }
            if (perms.notifications && !perms.fullScreen) {
                item(key = "perm_fullscreen") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Full-Screen Calls Off",
                        subtitle = "Without this the call can't open over the lock screen.",
                        isError = true,
                        actionLabel = "Allow",
                        onAction = {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    )
                }
            }
            if (!perms.overlay) {
                item(key = "perm_overlay") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Display Over Other Apps (Recommended)",
                        subtitle = "Lets the call screen open straight away while you're using another app.",
                        isError = false,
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
                            subtitle = "Auto-fill name, number and photo",
                            actionLabel = "Pick",
                            onClick = {
                                if (hasContactPerm.value) contactPicker.launch(null)
                                else contactPerm.launch(Manifest.permission.READ_CONTACTS)
                            },
                        )
                        action(
                            icon = Icons.Rounded.Image,
                            title = "Caller Photo",
                            subtitle = if (config.avatarPath.isBlank()) "Using the letter avatar below" else "Custom photo set",
                            actionLabel = "Choose",
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        )
                        if (config.avatarPath.isNotBlank()) {
                            action(
                                icon = Icons.Rounded.Delete,
                                title = "Remove Photo",
                                actionLabel = "Remove",
                                danger = true,
                                onClick = {
                                    FakeCallAvatarStore.clear(context)
                                    config = config.copy(avatarPath = "")
                                },
                            )
                        }
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Letter Avatar", style = PetalText.rowTitle)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(avatarOptions.size) { i ->
                                            val selected = config.avatarText == avatarOptions[i]
                                            Surface(
                                                onClick = { config = config.copy(avatarText = avatarOptions[i]) },
                                                shape = CircleShape,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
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
                            value = config.name,
                            onValueChange = { config = config.copy(name = it) },
                            supportingText = "Leave empty to show just the number",
                        )
                        textField(
                            icon = Icons.Rounded.Phone,
                            label = "Phone Number",
                            value = config.number,
                            onValueChange = { config = config.copy(number = it) },
                        )
                        textField(
                            icon = Icons.AutoMirrored.Rounded.Label,
                            label = "Call Label",
                            value = config.label,
                            onValueChange = { config = config.copy(label = it) },
                            placeholder = "Mobile, Work, Home…",
                        )
                        toggle(
                            icon = Icons.Rounded.SimCard,
                            title = "Second SIM",
                            subtitle = "Show \"SIM 2\" instead of \"SIM 1\"",
                            checked = config.simSlot == 2,
                            onCheckedChange = { config = config.copy(simSlot = if (it) 2 else 1) },
                        )
                        toggle(
                            icon = Icons.Rounded.HighQuality,
                            title = "HD Voice Badge",
                            checked = config.hdVoice,
                            onCheckedChange = { config = config.copy(hdVoice = it) },
                        )
                        toggle(
                            icon = Icons.Rounded.Warning,
                            title = "Spam Warning",
                            subtitle = "Show \"Suspected spam caller\"",
                            checked = config.spamLikely,
                            onCheckedChange = { config = config.copy(spamLikely = it) },
                        )
                    }
                }
            }

            item(key = "dialer_ui") {
                PetalSettingsSection(title = "Call Screen Style") {
                    PetalRowGroup {
                        FakeCallStyles.all.forEach { style ->
                            radio(
                                icon = Icons.Rounded.PhoneInTalk,
                                title = style,
                                subtitle = when {
                                    style == FakeCallStyles.M3E -> "Material 3 Expressive, follows your theme"
                                    style == detectedStyle -> "Detected for your device"
                                    else -> "Simulated OEM call screen"
                                },
                                selected = config.style == style,
                                onClick = { config = config.copy(style = style) },
                            )
                        }
                    }
                }
            }

            item(key = "engine") {
                PetalSettingsSection(title = "Call Engine") {
                    PetalRowGroup {
                        radio(
                            icon = Icons.Rounded.Call,
                            title = "Standalone",
                            subtitle = "Spectra rings and plays the call itself",
                            selected = config.engine == CallEngine.STANDALONE,
                            onClick = { config = config.copy(engine = CallEngine.STANDALONE) },
                        )
                        radio(
                            icon = Icons.Rounded.PhoneInTalk,
                            title = "System call (Telecom)",
                            subtitle = "A real self-managed call: system audio routing, Bluetooth and headset buttons",
                            selected = config.engine == CallEngine.TELECOM,
                            onClick = { config = config.copy(engine = CallEngine.TELECOM) },
                        )
                        radio(
                            icon = Icons.Rounded.Phone,
                            title = "Use phone's dialer",
                            subtitle = "Your own call screen and ringtone. One-tap setup with Shizuku",
                            selected = config.engine == CallEngine.DIALER,
                            onClick = {
                                config = config.copy(engine = CallEngine.DIALER)
                                scope.launch {
                                    val ready = FakeCallSetup.run(context)
                                    perms = readPerms(context)
                                    if (!ready) {
                                        SpectraSounds.toastText(context, "Turn on Spectra Fake Call, then come back", Toast.LENGTH_LONG).show()
                                        runCatching { context.startActivity(Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS)) }
                                    }
                                }
                            },
                        )
                    }
                }
            }

            item(key = "ringing") {
                PetalSettingsSection(title = "Ringing") {
                    PetalRowGroup {
                        listOf(
                            Triple(FakeCallRingtone.DEFAULT, "Default ringtone", "Your phone's ringtone"),
                            Triple(FakeCallRingtone.VIBRATE_ONLY, "Vibrate only", "Silent vibration"),
                            Triple(FakeCallRingtone.SILENT, "Silent", "No sound or vibration"),
                        ).forEach { (type, title, sub) ->
                            radio(
                                icon = Icons.Rounded.Notifications,
                                title = title,
                                subtitle = sub,
                                selected = config.ringtoneType == type,
                                onClick = { config = config.copy(ringtoneType = type) },
                            )
                        }
                        action(
                            icon = Icons.Rounded.MusicNote,
                            title = "Custom ringtone",
                            subtitle = if (config.ringtoneType == FakeCallRingtone.CUSTOM) "Custom file selected" else "Pick an audio file",
                            actionLabel = "Choose",
                            onClick = { ringtonePicker.launch(arrayOf("audio/*")) },
                        )
                        toggle(
                            icon = Icons.Rounded.Vibration,
                            title = "Vibrate while ringing",
                            checked = config.vibrate,
                            onCheckedChange = { config = config.copy(vibrate = it) },
                        )
                        slider(
                            icon = Icons.Rounded.AccessTime,
                            title = "Ring Timeout",
                            subtitle = "Unanswered calls become a missed call",
                            valueLabel = "${config.ringTimeoutSeconds}s",
                            value = config.ringTimeoutSeconds.toFloat(),
                            onValueChange = { config = config.copy(ringTimeoutSeconds = it.roundToInt()) },
                            valueRange = 10f..60f,
                        )
                    }
                }
            }

            item(key = "answering") {
                PetalSettingsSection(title = "Answering") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.SwipeRight,
                            title = "Swipe to answer",
                            subtitle = "Use a slide track instead of two buttons",
                            checked = config.swipeToAnswer,
                            onCheckedChange = { config = config.copy(swipeToAnswer = it) },
                        )
                        toggle(
                            icon = Icons.Rounded.Sms,
                            title = "Reply & remind options",
                            checked = config.quickReplies,
                            onCheckedChange = { config = config.copy(quickReplies = it) },
                        )
                        action(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Voice audio",
                            subtitle = if (config.voiceUri.isBlank()) "Play a recording after you answer" else "Audio file selected",
                            actionLabel = "Choose",
                            onClick = { voicePicker.launch(arrayOf("audio/*")) },
                        )
                        if (config.voiceUri.isNotBlank()) {
                            action(
                                icon = Icons.Rounded.Close,
                                title = "Remove voice audio",
                                actionLabel = "Remove",
                                danger = true,
                                onClick = { config = config.copy(voiceUri = "") },
                            )
                        }
                        toggle(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Voice echo",
                            subtitle = "Repeats what you say back into the call",
                            checked = config.echoVoice,
                            onCheckedChange = { enabled ->
                                if (enabled && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                    micPerm.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                config = config.copy(echoVoice = enabled)
                            },
                        )
                        slider(
                            icon = Icons.Rounded.Timer,
                            title = "Auto-end Call",
                            subtitle = "End the call by itself after answering",
                            valueLabel = if (config.autoEndSeconds == 0) "Never" else "${config.autoEndSeconds}s",
                            value = config.autoEndSeconds.toFloat(),
                            onValueChange = { config = config.copy(autoEndSeconds = (it / 5f).roundToInt() * 5) },
                            valueRange = 0f..300f,
                        )
                    }
                }
            }

            item(key = "voices") {
                PetalSettingsSection(title = "Caller voice (text-to-speech)") {
                    PetalRowGroup {
                        (listOf("Off" to "") + FakeCallVoices.presets).forEach { (title, text) ->
                            radio(
                                icon = Icons.Rounded.GraphicEq,
                                title = title,
                                subtitle = text.lineSequence().first().ifBlank { "No spoken lines" },
                                selected = config.voiceUri.isBlank() && config.voiceText == text,
                                onClick = { config = config.copy(voiceText = text, voiceUri = "") },
                            )
                        }
                        textField(
                            icon = Icons.Rounded.Person,
                            label = "Custom lines",
                            value = config.voiceText,
                            onValueChange = { config = config.copy(voiceText = it, voiceUri = "") },
                            supportingText = "A chosen Voice audio file plays instead of these lines",
                            singleLine = false,
                        )
                    }
                }
            }

            item(key = "delay") {
                PetalSettingsSection(title = "Trigger") {
                    PetalRowGroup {
                        slider(
                            icon = Icons.Rounded.AlarmOn,
                            title = "Trigger Delay",
                            subtitle = if (perms.exactAlarm) "Works even if you close the app or lock the phone" else "Exact alarms are off, timing may drift a little",
                            valueLabel = if (config.delaySeconds == 0) "Instant" else "${config.delaySeconds}s",
                            value = config.delaySeconds.toFloat(),
                            onValueChange = { config = config.copy(delaySeconds = it.roundToInt()) },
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
                                progress = if (config.delaySeconds > 0) 1f - countdown.toFloat() / config.delaySeconds else 1f,
                                valueLabel = "${countdown}s",
                            )
                            action(
                                icon = Icons.Rounded.Close,
                                title = "Cancel Scheduled Call",
                                actionLabel = "Cancel",
                                danger = true,
                                onClick = {
                                    FakeCallLauncher.cancel(context)
                                    scheduledAt = 0L
                                },
                            )
                        }
                    }
                }
            } else {
                item(key = "trigger") {
                    PetalButton(
                        onClick = {
                            if (config.delaySeconds == 0) {
                                FakeCallLauncher.launchNow(context, config)
                            } else {
                                val exact = FakeCallLauncher.schedule(context, config, config.delaySeconds * 1000L)
                                now = System.currentTimeMillis()
                                scheduledAt = now + config.delaySeconds * 1000L
                                if (!exact) {
                                    SpectraSounds.toastText(context, "Exact alarms are off, timing may drift", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = config.number.isNotBlank() || config.name.isNotBlank(),
                    ) {
                        Icon(Icons.Rounded.Call, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (config.delaySeconds == 0) "Trigger Fake Call Now" else "Schedule Fake Call (${config.delaySeconds}s)",
                            style = PetalText.button,
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How It Works",
                    subtitle = "The call opens as a full-screen call screen (over the lock screen too) and stays in the status bar as a call chip when minimized. If your phone is on silent or vibrate, the ringer follows that, just like a real call.",
                    isError = false,
                )
            }
        }
    }
}

private fun persistRead(ctx: Context, uri: Uri) {
    runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

private fun detectDeviceStyle(): String {
    val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
    return when {
        listOf("oppo", "oneplus", "realme").any { it in brand } -> FakeCallStyles.COLOROS
        "samsung" in brand -> FakeCallStyles.SAMSUNG
        listOf("xiaomi", "redmi", "poco").any { it in brand } -> FakeCallStyles.XIAOMI
        "google" in brand -> FakeCallStyles.PIXEL
        else -> FakeCallStyles.SPECTRA
    }
}

/** Fills name, number and photo from a picked contact. */
private fun readContact(ctx: Context, uri: Uri, current: FakeCallConfig): FakeCallConfig = runCatching {
    var name = current.name
    var number = current.number
    var photoPath = current.avatarPath
    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val nameIdx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
            val idIdx = c.getColumnIndex(ContactsContract.Contacts._ID)
            if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
            val id = if (idIdx >= 0) c.getLong(idIdx) else -1L
            if (id >= 0) {
                ctx.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(id.toString()),
                    null,
                )?.use { p ->
                    if (p.moveToFirst()) {
                        val numIdx = p.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        if (numIdx >= 0) number = p.getString(numIdx) ?: number
                    }
                }
                FakeCallAvatarStore.importContactPhoto(ctx, id)?.let { photoPath = it }
            }
        }
    }
    current.copy(name = name, number = number, avatarPath = photoPath, avatarText = name.take(1).ifBlank { current.avatarText })
}.getOrDefault(current)
