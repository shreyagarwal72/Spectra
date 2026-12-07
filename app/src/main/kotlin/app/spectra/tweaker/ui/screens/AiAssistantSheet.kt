// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.spectra.tweaker.ui.m3e.PetalLoadingIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.ai.AiActionLog
import app.spectra.tweaker.features.ai.AiChatController
import app.spectra.tweaker.features.ai.AiConfirmRequest
import app.spectra.tweaker.features.ai.AiLogEntry
import app.spectra.tweaker.features.ai.AiTier
import app.spectra.tweaker.features.ai.AiTools
import app.spectra.tweaker.features.ai.AiTrustSession
import app.spectra.tweaker.features.ai.AiWriteTools
import app.spectra.tweaker.features.ai.AiChatItem
import app.spectra.tweaker.features.ai.AiConfigLoader
import app.spectra.tweaker.features.ai.AiException
import app.spectra.tweaker.features.ai.AiKeyVault
import app.spectra.tweaker.features.ai.OpenAiClient
import app.spectra.tweaker.features.ai.AiProvider
import app.spectra.tweaker.features.ai.AiToolStatus
import app.spectra.tweaker.features.ai.SpectraAiState
import app.spectra.tweaker.features.ai.VaultResult
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalConnectedButtonGroup
import app.spectra.tweaker.ui.m3e.PetalConnectedButtonItem
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraChatInput
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Starter prompts grouped by topic (Orion-style): pick a chip, then a prompt. */
private val SUGGESTION_TOPICS = linkedMapOf(
    "Storage" to listOf("Free up storage", "Which apps use the most space?", "Clear app caches safely"),
    "Battery" to listOf("What drains my battery?", "Which apps run in the background?", "Suggest battery-saving tweaks"),
    "Apps" to listOf("Freeze apps I don't use", "List apps I haven't opened in a while", "Which apps have risky permissions?"),
    "Display" to listOf("Make animations faster", "Show my display settings", "Suggest a smoother display setup"),
    "Device" to listOf("Give me a device health summary", "How much RAM is free?", "What Android version and patch am I on?"),
)
private val THINKING_LINES = listOf("Thinking…", "Reading your device…", "Checking settings…", "Putting it together…")
private val TRUST_CHOICES = listOf(15, 30, 60)

/**
 * Spectra AI bottom sheet: chat, settings and action log.
 * Hosted once in SpectraNavHost and driven by [SpectraAiState].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(onDismiss: () -> Unit, onOpenShizuku: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vault = remember { AiKeyVault(context) }
    val defaultId = AiProvider.GEMINI.id
    val providerId by AppPreferences.get(AppPreferences.AI_PROVIDER, defaultId).collectAsState(defaultId)
    val provider = AiProvider.fromId(providerId)

    var keySaved by remember { mutableStateOf(false) }
    var keyTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(provider, keyTick) { keySaved = withContext(Dispatchers.IO) { vault.has(provider) } }
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showLog by rememberSaveable { mutableStateOf(false) }
    var showStart by remember { mutableStateOf(false) }
    val trustMinutes by AppPreferences.get(AppPreferences.AI_TRUST_MINUTES, 15).collectAsState(15)
    val sessionEnds = AiTrustSession.endsAt
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Ticks the header chip and lets an expired session end itself.
    LaunchedEffect(sessionEnds) {
        while (sessionEnds != 0L) {
            nowMs = System.currentTimeMillis()
            AiTrustSession.isActive()
            delay(1000)
        }
    }
    LaunchedEffect(shizukuReady) {
        if (!ShizukuManager.isReady()) AiTrustSession.end("Shizuku or ADB connection lost")
    }
    var input by remember { mutableStateOf(SpectraAiState.prefill) }
    val consent by AppPreferences.get(AppPreferences.AI_CLOUD_CONSENT, false).collectAsState(false)
    var pendingConsentText by remember { mutableStateOf<String?>(null) }

    val haptics = LocalHapticFeedback.current

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || AiChatController.busy) return
        if (!keySaved) { showSettings = true; return }
        if (!consent) { pendingConsentText = t; return }
        input = ""
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        AiChatController.send(context, t)
    }

    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // Compact while empty; grows once there is a conversation or a settings page to read.
    val expanded = showSettings || showLog || AiChatController.items.isNotEmpty()
    val sheetHeight by animateDpAsState(screenHeight * if (expanded) 0.86f else 0.62f, label = "aiSheetHeight")
    PetalBottomSheet(
        onDismissRequest = onDismiss,
        // Single ~62% state: a taller content would hide the input in a half-expanded sheet.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().imePadding().height(sheetHeight)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showSettings || showLog) {
                    IconButton(onClick = { if (showLog) showLog = false else showSettings = false }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Text(
                    text = when { showLog -> "Action log"; showSettings -> "AI settings"; else -> "Spectra AI" },
                    style = PetalText.sheetTitle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!showSettings && !showLog) {
                    if (sessionEnds != 0L) {
                        val left = ((sessionEnds - nowMs).coerceAtLeast(0L) / 1000L).toInt()
                        // Compact chip: a wide button here squeezed the title onto two lines.
                        HeaderChip(
                            text = "%d:%02d".format(left / 60, left % 60),
                            icon = Icons.Rounded.Close,
                            active = true,
                            description = "End trusted session",
                            onClick = { AiTrustSession.end("Ended by you") },
                        )
                    } else {
                        HeaderChip(
                            text = "Trust",
                            icon = Icons.Rounded.Timer,
                            active = false,
                            description = "Start trusted session",
                            onClick = { showStart = true },
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "AI settings")
                    }
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
            }
            AiTrustSession.endReason?.let { reason ->
                if (sessionEnds == 0L && !showSettings && !showLog) {
                    Text(reason, style = PetalText.rowSubtitle, modifier = Modifier.padding(bottom = 6.dp))
                }
            }

            if (showLog) {
                AiLogPage(modifier = Modifier.weight(1f))
            } else if (showSettings) {
                AiSettingsPage(
                    onOpenLog = { showLog = true },
                    provider = provider,
                    keySaved = keySaved,
                    vault = vault,
                    onKeyChanged = { keyTick++ },
                    onClearChat = { AiChatController.clear() },
                    modifier = Modifier.weight(1f),
                )
            } else {
                AiChatPage(
                    messages = AiChatController.items,
                    busy = AiChatController.busy,
                    needsKey = !keySaved,
                    needsShizuku = keySaved && !shizukuReady,
                    onAddKey = { showSettings = true },
                    onOpenShizuku = onOpenShizuku,
                    onSuggestion = { send(it) },
                    onRetryChatOnly = { AiChatController.retryChatOnly(context) },
                    onOpenSettings = { showSettings = true },
                    pending = AiChatController.pending,
                    onResolve = { AiChatController.resolve(it) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.height(8.dp))
                SpectraChatInput(
                    value = input,
                    onValueChange = { input = it },
                    onSend = { send(input) },
                    onStop = { AiChatController.stop() },
                    busy = AiChatController.busy,
                )
            }
        }
    }

    if (showStart) {
        var pick by remember { mutableIntStateOf(TRUST_CHOICES.indexOf(trustMinutes).coerceAtLeast(0)) }
        PetalDialog(
            onDismissRequest = { showStart = false },
            title = "Start trusted session?",
            confirmText = "Start",
            onConfirm = {
                AiTrustSession.start(TRUST_CHOICES[pick])
                showStart = false
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Reversible actions run without asking until the session ends. Destructive actions always ask. " +
                        "The session ends on timer, when you leave the app, if Shizuku or ADB disconnects, or after 3 failed calls.",
                    style = PetalText.rowSubtitle,
                )
                PetalConnectedButtonGroup(
                    items = TRUST_CHOICES.map { PetalConnectedButtonItem(label = "$it min") },
                    selectedIndex = pick,
                    onSelect = { pick = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    pendingConsentText?.let { pending ->
        PetalDialog(
            onDismissRequest = { pendingConsentText = null },
            title = "Send chats to ${provider.displayName}?",
            confirmText = "I agree",
            onConfirm = {
                pendingConsentText = null
                scope.launch { AppPreferences.set(AppPreferences.AI_CLOUD_CONSENT, true) }
                input = ""
                AiChatController.send(context, pending)
            },
        ) {
            Text(
                "Your messages, and any device information the assistant reads for you, are sent to the provider you chose using your own API key. " +
                    "Spectra has no server in between. You can revoke this by clearing AI data.",
                style = PetalText.rowSubtitle,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatPage(
    messages: List<AiChatItem>,
    busy: Boolean,
    needsKey: Boolean,
    needsShizuku: Boolean,
    onAddKey: () -> Unit,
    onOpenShizuku: () -> Unit,
    onSuggestion: (String) -> Unit,
    onRetryChatOnly: () -> Unit,
    onOpenSettings: () -> Unit,
    pending: AiConfirmRequest?,
    onResolve: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val last = messages.lastOrNull()
    LaunchedEffect(messages.size, busy) {
        val count = listState.layoutInfo.totalItemsCount
        if (count > 0) listState.animateScrollToItem(count - 1)
    }
    LaunchedEffect(last?.id) {
        if (last is AiChatItem.Error) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val banner: (@Composable () -> Unit)? = when {
        needsKey -> { { SetupBanner("Add your API key to start.", "Add key", onAddKey) } }
        needsShizuku -> { { SetupBanner("Shizuku isn't running. The assistant can chat, but can't read or change the system.", "Open", onOpenShizuku) } }
        else -> null
    }
    Column(modifier.fillMaxWidth()) {
        if (messages.isEmpty()) {
            banner?.invoke()
            Spacer(Modifier.weight(1f))
            SuggestionPicker(onSuggestion)
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The banner scrolls with the chat instead of pinning above it and squeezing the list.
                banner?.let { b -> item(key = "banner") { b() } }
                items(messages, key = { it.id }) { item ->
                    if (item is AiChatItem.Error) ErrorCard(item, onRetryChatOnly, onOpenSettings) else ChatBubble(item)
                }
                if (busy) item(key = "thinking") { ThinkingRow() }
            }
        }
        if (pending != null) ConfirmCard(pending, onResolve)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionPicker(onSuggestion: (String) -> Unit) {
    var topic by rememberSaveable { mutableStateOf(SUGGESTION_TOPICS.keys.first()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SUGGESTION_TOPICS.keys.forEach { t ->
                PetalFilterChip(selected = t == topic, onClick = { topic = t }, label = { Text(t) })
            }
        }
        SUGGESTION_TOPICS[topic].orEmpty().forEach { prompt ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = { onSuggestion(prompt) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(prompt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ThinkingRow() {
    var line by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1800)
            line = (line + 1) % THINKING_LINES.size
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PetalLoadingIndicator(Modifier.size(24.dp))
        Text(THINKING_LINES[line], style = PetalText.rowSubtitle)
    }
}

@Composable
private fun HeaderChip(text: String, icon: ImageVector, active: Boolean, description: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (active) scheme.tertiaryContainer else scheme.secondaryContainer,
        contentColor = if (active) scheme.onTertiaryContainer else scheme.onSecondaryContainer,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SetupBanner(text: String, action: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text, style = PetalText.rowSubtitle, modifier = Modifier.weight(1f))
            PetalTonalButton(onClick = onClick) { Text(action) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorCard(item: AiChatItem.Error, onRetryChatOnly: () -> Unit, onOpenSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.errorContainer,
        contentColor = scheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(item.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.canRetryChatOnly) PetalTonalButton(onClick = onRetryChatOnly) { Text("Answer without tools") }
                PetalTonalButton(onClick = onOpenSettings) { Text("Change model") }
            }
        }
    }
}

@Composable
private fun ConfirmCard(req: AiConfirmRequest, onResolve: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val destructive = req.tier == AiTier.T2_DESTRUCTIVE
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (destructive) scheme.errorContainer else scheme.secondaryContainer,
        contentColor = if (destructive) scheme.onErrorContainer else scheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (destructive) "Allow destructive action?" else "Allow this action?", style = PetalText.cardTitle)
            Text(req.tool, style = MaterialTheme.typography.labelLarge)
            Column(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Arguments: ${req.argsJson}", style = MaterialTheme.typography.bodySmall)
                Text(req.display, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetalButton(onClick = { onResolve(true) }) { Text("Allow once") }
                PetalTonalButton(onClick = { onResolve(false) }) { Text("Deny") }
            }
        }
    }
}

@Composable
private fun AiLogPage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<AiLogEntry>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tick) { entries = AiActionLog.read().reversed() }
    val fmt = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        status?.let { Text(it, style = PetalText.rowSubtitle) }
        if (entries.isEmpty()) Text("No actions yet.", style = PetalText.rowSubtitle)
        entries.forEachIndexed { i, e ->
            PetalGroupRow(
                icon = Icons.Rounded.Build,
                title = "${e.tool} · ${e.mode}",
                subtitle = "${fmt.format(java.util.Date(e.time))}\n${e.args}\n${e.result}",
                position = petalGroupPositionFor(i, entries.size),
                onClick = {},
                trailing = {
                    if (e.undo.isNotEmpty()) {
                        PetalTonalButton(onClick = {
                            val undo = AiWriteTools.parseUndo(e.undo)
                            if (undo != null) scope.launch {
                                val (ok, msg) = AiTools.runUndo(context, undo)
                                AiActionLog.log(
                                    AiLogEntry(System.currentTimeMillis(), undo.tool, AiActionLog.summarize(undo.argsJson), AiTier.T1_REVERSIBLE.name, "undo", AiActionLog.summarize(msg)),
                                )
                                if (ok) AiActionLog.markUndone(e.time, e.tool)
                                status = if (ok) "Undone." else "Undo failed: $msg"
                                tick++
                            }
                        }) { Text("Undo") }
                    }
                },
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChatBubble(item: AiChatItem) {
    if (item is AiChatItem.Tool) {
        ToolRow(item)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val fromUser = item is AiChatItem.User
    val isError = item is AiChatItem.Error
    val text = when (item) {
        is AiChatItem.User -> item.text
        is AiChatItem.Assistant -> item.text
        is AiChatItem.Error -> item.text
        is AiChatItem.Tool -> ""
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = if (fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            // Asymmetric corners point the bubble at its sender.
            shape = if (fromUser) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
            color = when { isError -> scheme.errorContainer; fromUser -> scheme.primaryContainer; else -> scheme.surfaceContainerHigh },
            contentColor = when { isError -> scheme.onErrorContainer; fromUser -> scheme.onPrimaryContainer; else -> scheme.onSurface },
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            // Selectable so users can copy commands or values the assistant suggests.
            SelectionContainer {
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun ToolRow(item: AiChatItem.Tool) {
    val scheme = MaterialTheme.colorScheme
    var expanded by remember(item.id) { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
                Text(item.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                when (item.status) {
                    AiToolStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    AiToolStatus.DONE -> Icon(Icons.Rounded.Check, contentDescription = "Done", modifier = Modifier.size(18.dp), tint = scheme.primary)
                    AiToolStatus.FAILED -> Icon(Icons.Rounded.Close, contentDescription = "Failed", modifier = Modifier.size(18.dp), tint = scheme.error)
                }
            }
            if (expanded) {
                Text("Arguments: ${item.args}", style = PetalText.rowSubtitle)
                if (item.detail.isNotBlank()) Text(item.detail, style = PetalText.rowSubtitle)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiSettingsPage(
    onOpenLog: () -> Unit,
    provider: AiProvider,
    keySaved: Boolean,
    vault: AiKeyVault,
    onKeyChanged: () -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var keyDraft by remember(provider) { mutableStateOf("") }
    var keyStatus by remember(provider) { mutableStateOf<String?>(null) }
    var confirmShell by remember { mutableStateOf(false) }
    var confirmShellAgain by remember { mutableStateOf(false) }
    var confirmShare by remember { mutableStateOf(false) }
    var fetching by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    val trustMinutes by AppPreferences.get(AppPreferences.AI_TRUST_MINUTES, 15).collectAsState(15)
    val endOnBackground by AppPreferences.get(AppPreferences.AI_END_SESSION_ON_BACKGROUND, true).collectAsState(true)
    val fullShell by AppPreferences.get(AppPreferences.AI_FULL_SHELL, false).collectAsState(false)
    val shareScreen by AppPreferences.get(AppPreferences.AI_SHARE_SCREEN, false).collectAsState(false)
    val modelKey = remember(provider) { AppPreferences.aiModelKey(provider.id) }
    val savedModel by AppPreferences.get(modelKey, provider.defaultModel).collectAsState(provider.defaultModel)
    val savedEndpoint by AppPreferences.get(AppPreferences.AI_CUSTOM_ENDPOINT, "").collectAsState("")
    var endpointDraft by remember { mutableStateOf<String?>(null) }
    var modelDraft by remember(provider) { mutableStateOf<String?>(null) }
    val endpoint = endpointDraft ?: savedEndpoint
    val model = modelDraft ?: savedModel

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PetalSettingsSection(title = "Provider") {
            // Seven providers don't fit a connected button group on a phone, so they wrap as chips.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProvider.entries.forEach { p ->
                    PetalFilterChip(
                        selected = p == provider,
                        onClick = { scope.launch { AppPreferences.set(AppPreferences.AI_PROVIDER, p.id) } },
                        label = { Text(p.shortName) },
                    )
                }
            }
        }

        PetalSettingsSection(title = "API key") {
            if (keySaved) {
                PetalGroupRow(
                    icon = Icons.Rounded.VpnKey,
                    title = "Key saved",
                    subtitle = "Encrypted on this device and excluded from backups",
                    position = PetalGroupPosition.TOP,
                    onClick = {},
                )
                PetalGroupRow(
                    icon = Icons.Rounded.Delete,
                    title = "Remove key",
                    position = PetalGroupPosition.BOTTOM,
                    danger = true,
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { vault.remove(provider) }
                            keyStatus = if (ok) null else "Could not remove the key."
                            onKeyChanged()
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
            }
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.VpnKey,
                label = if (keySaved) "Replace key" else "API key",
                value = keyDraft,
                onValueChange = { keyDraft = it; keyStatus = null },
                placeholder = "Paste your key",
                supportingText = keyStatus,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = PasswordVisualTransformation(),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetalButton(
                    enabled = keyDraft.isNotBlank(),
                    onClick = {
                        val draft = keyDraft
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { vault.save(provider, draft) }
                            when (r) {
                                is VaultResult.Ok -> { keyDraft = ""; keyStatus = null }
                                is VaultResult.Failed -> keyStatus = r.reason
                            }
                            onKeyChanged()
                        }
                    },
                ) { Text("Save") }
                if (provider.keyUrl.isNotBlank()) {
                    PetalTonalButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(provider.keyUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("Get key") }
                }
            }
        }

        PetalSettingsSection(title = "Model") {
            if (provider == AiProvider.CUSTOM) {
                val badEndpoint = endpoint.isNotBlank() && !endpoint.trim().startsWith("https://")
                PetalGroupTextFieldRow(
                    icon = Icons.Rounded.SmartToy,
                    label = "Endpoint (https only)",
                    value = endpoint,
                    onValueChange = { endpointDraft = it; scope.launch { AppPreferences.set(AppPreferences.AI_CUSTOM_ENDPOINT, it.trim()) } },
                    placeholder = "https://host/v1",
                    supportingText = if (badEndpoint) "Only https:// endpoints are supported." else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    position = PetalGroupPosition.TOP,
                )
            }
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.SmartToy,
                label = "Model name",
                value = model,
                onValueChange = { modelDraft = it; scope.launch { AppPreferences.set(modelKey, it.trim()) } },
                placeholder = provider.defaultModel.ifBlank { "model-id" },
                supportingText = if (provider == AiProvider.OPENROUTER || AiProvider.isOpenRouter(endpoint))
                    "Spectra AI needs a model with tool calling. Fetch models to see only those." else null,
                position = if (provider == AiProvider.CUSTOM) PetalGroupPosition.BOTTOM else PetalGroupPosition.SINGLE,
            )
            if (provider.models.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                provider.models.forEachIndexed { i, m ->
                    PetalGroupRow(
                        icon = Icons.Rounded.SmartToy,
                        title = m,
                        position = petalGroupPositionFor(i, provider.models.size),
                        onClick = { modelDraft = m; scope.launch { AppPreferences.set(modelKey, m) } },
                        trailing = { if (m == model) Icon(Icons.Rounded.Check, contentDescription = "Selected") },
                    )
                }
            }
            if (provider.canFetchModels) {
                PetalTonalButton(
                    enabled = !fetching && keySaved && (provider != AiProvider.CUSTOM || AiConfigLoader.isValidEndpoint(endpoint.trim())),
                    onClick = {
                        scope.launch {
                            fetching = true
                            fetchedModels = emptyList()
                            fetchError = null
                            try {
                                val cfg = AiConfigLoader.load(context, requireModel = false)
                                fetchedModels = OpenAiClient(cfg.endpoint, cfg.apiKey, cfg.model).fetchModels().take(60)
                                if (fetchedModels.isEmpty()) fetchError = "No models returned."
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: AiException) {
                                fetchError = e.message
                            } catch (e: Exception) {
                                fetchError = "Could not fetch models."
                            } finally {
                                fetching = false
                            }
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text(if (fetching) "Fetching…" else "Browse models") }
                fetchError?.let { Text(it, style = PetalText.rowSubtitle, color = MaterialTheme.colorScheme.error) }
                fetchedModels.forEachIndexed { i, m ->
                    PetalGroupRow(
                        icon = Icons.Rounded.SmartToy,
                        title = m,
                        position = petalGroupPositionFor(i, fetchedModels.size),
                        modifier = Modifier.padding(top = if (i == 0) 8.dp else 0.dp),
                        onClick = { modelDraft = m; scope.launch { AppPreferences.set(modelKey, m) } },
                        trailing = { if (m == model) Icon(Icons.Rounded.Check, contentDescription = "Selected") },
                    )
                }
            }
        }

        PetalSettingsSection(title = "Trust session") {
            Text("Default duration", style = PetalText.rowSubtitle, modifier = Modifier.padding(bottom = 6.dp))
            PetalConnectedButtonGroup(
                items = TRUST_CHOICES.map { PetalConnectedButtonItem(label = "$it min") },
                selectedIndex = TRUST_CHOICES.indexOf(trustMinutes).coerceAtLeast(0),
                onSelect = { i -> scope.launch { AppPreferences.set(AppPreferences.AI_TRUST_MINUTES, TRUST_CHOICES[i]) } },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            PetalGroupRow(
                icon = Icons.Rounded.Timer,
                title = "End when app goes to background",
                position = PetalGroupPosition.SINGLE,
                onClick = { scope.launch { AppPreferences.set(AppPreferences.AI_END_SESSION_ON_BACKGROUND, !endOnBackground) } },
                trailing = { PetalSwitch(checked = endOnBackground, onCheckedChange = null) },
            )
        }

        PetalSettingsSection(title = "Access") {
            PetalGroupRow(
                icon = Icons.Rounded.Terminal,
                title = "Full shell access",
                subtitle = "Lets the AI propose raw shell commands. Each one is checked against a denylist and needs your approval.",
                position = PetalGroupPosition.TOP,
                onClick = {
                    if (fullShell) scope.launch { AppPreferences.set(AppPreferences.AI_FULL_SHELL, false) } else confirmShell = true
                },
                trailing = { PetalSwitch(checked = fullShell, onCheckedChange = null) },
            )
            PetalGroupRow(
                icon = Icons.Rounded.Visibility,
                title = "Share screen and notifications with AI",
                subtitle = "Off by default. Lets the AI read your screen and notifications, tap and type, and take screenshots (vision models). Content is sent to your provider.",
                position = PetalGroupPosition.BOTTOM,
                onClick = {
                    if (shareScreen) scope.launch { AppPreferences.set(AppPreferences.AI_SHARE_SCREEN, false) } else confirmShare = true
                },
                trailing = { PetalSwitch(checked = shareScreen, onCheckedChange = null) },
            )
        }

        PetalSettingsSection(title = "Data") {
            PetalGroupRow(
                icon = Icons.Rounded.Build,
                title = "View action log",
                subtitle = "Recent tool calls, with undo where possible",
                position = PetalGroupPosition.TOP,
                onClick = onOpenLog,
            )
            PetalGroupRow(
                icon = Icons.Rounded.Delete,
                title = "Clear chat",
                position = PetalGroupPosition.MIDDLE,
                onClick = onClearChat,
            )
            PetalGroupRow(
                icon = Icons.Rounded.Delete,
                title = "Clear all AI data",
                subtitle = "Removes saved keys, settings and the action log",
                position = PetalGroupPosition.BOTTOM,
                danger = true,
                onClick = { confirmClearAll = true },
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmShell) {
        PetalDialog(
            onDismissRequest = { confirmShell = false },
            title = "Enable full shell access?",
            confirmText = "Continue",
            onConfirm = {
                confirmShell = false
                confirmShellAgain = true
            },
        ) {
            Text(
                "The AI will be able to propose any shell command with Shizuku or ADB privileges. " +
                    "A wrong command can break your device or lose data. Every command is shown in full and needs your approval, even in a trusted session.",
                style = PetalText.rowSubtitle,
            )
        }
    }
    if (confirmShellAgain) {
        PetalDialog(
            onDismissRequest = { confirmShellAgain = false },
            title = "Are you sure?",
            confirmText = "Enable shell access",
            onConfirm = {
                confirmShellAgain = false
                scope.launch { AppPreferences.set(AppPreferences.AI_FULL_SHELL, true) }
            },
        ) {
            Text(
                "Spectra blocks the most dangerous commands, but no filter is perfect. Read every command on the approval card before you tap Allow, " +
                    "and deny anything you do not understand. You can turn this off at any time.",
                style = PetalText.rowSubtitle,
            )
        }
    }
    if (confirmShare) {
        PetalDialog(
            onDismissRequest = { confirmShare = false },
            title = "Share screen with AI?",
            confirmText = "Enable",
            onConfirm = {
                confirmShare = false
                scope.launch { AppPreferences.set(AppPreferences.AI_SHARE_SCREEN, true) }
            },
        ) {
            Text(
                "The AI will be able to read the text on your screen and your recent notifications, send screenshots, and tap or type in other apps. " +
                    "Everything it reads is sent to your chosen provider. It never taps inside Spectra, system dialogs or permission prompts. " +
                    "Do not enable this while sensitive content, such as banking or messages, is on screen.",
                style = PetalText.rowSubtitle,
            )
        }
    }
    if (confirmClearAll) {
        PetalDialog(
            onDismissRequest = { confirmClearAll = false },
            title = "Clear all AI data?",
            confirmText = "Clear",
            onConfirm = {
                confirmClearAll = false
                scope.launch {
                    withContext(Dispatchers.IO) { vault.clearAll() }
                    AppPreferences.clearAiData()
                    onKeyChanged()
                }
            },
        ) { Text("Saved API keys and every AI setting will be removed from this device.", style = PetalText.rowSubtitle) }
    }
}
