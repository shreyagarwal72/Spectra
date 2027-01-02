// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import androidx.compose.material3.Text as RawText
import app.spectra.tweaker.i18n.trText
import androidx.compose.runtime.DisposableEffect
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveIconButton
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroup
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TerminalLine(val text: String, val type: LineType = LineType.OUTPUT)
enum class LineType { COMMAND, OUTPUT, ERROR, INFO, SUCCESS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scheme = MaterialTheme.colorScheme

    val shizukuMode by AppPreferences.get(AppPreferences.TERMINAL_SHIZUKU_MODE, true).collectAsState(true)
    val shizukuReady = ShizukuManager.isReady()

    val sp = remember { context.getSharedPreferences("spectra_local_adb", Context.MODE_PRIVATE) }
    var bookmarks by remember {
        mutableStateOf(
            sp.getStringSet(
                "bookmarks",
                setOf("pm list packages -3", "dumpsys battery", "getprop ro.build.version.release"),
            )?.toList()?.sorted() ?: emptyList()
        )
    }
    var commandHistory by remember {
        mutableStateOf(sp.getString("history_ordered", "").orEmpty().lines().filter { it.isNotBlank() })
    }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    val activeProcess = remember { java.util.concurrent.atomic.AtomicReference<Process?>(null) }
    DisposableEffect(Unit) { onDispose { activeProcess.getAndSet(null)?.destroy() } }

    val lines = remember {
        mutableStateListOf(
            TerminalLine("Local ADB ready. Type a shell command or pick a preset below.", LineType.INFO),
        )
    }

    fun toggleBookmark(cmd: String) {
        val trimmed = cmd.trim()
        if (trimmed.isEmpty()) return
        val next = bookmarks.toMutableSet()
        if (!next.add(trimmed)) next.remove(trimmed)
        bookmarks = next.toList().sorted()
        sp.edit().putStringSet("bookmarks", next).apply()
    }

    fun recordHistory(cmd: String) {
        val trimmed = cmd.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + commandHistory.filterNot { it == trimmed }).take(25)
        commandHistory = next
        sp.edit().putString("history_ordered", next.joinToString("\n")).apply()
    }

    fun runCommand(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || running) return
        command = ""
        keyboard?.hide()
        recordHistory(cmd)
        lines.add(TerminalLine("$ $cmd", LineType.COMMAND))
        running = true
        scope.launch {
            val output = withContext(Dispatchers.IO) {
                runCatching {
                    val argv = arrayOf("sh", "-c", "exec 2>&1\n$cmd")
                    val p = if (shizukuMode && ShizukuManager.isReady()) {
                        ShizukuProcessHelper.newProcess(argv)
                    } else {
                        ProcessBuilder(*argv).start()
                    } ?: error("Shizuku process unavailable")
                    activeProcess.set(p)
                    // Keep only the tail so endless commands cannot run out of memory.
                    val tail = ArrayDeque<String>()
                    runCatching {
                        p.inputStream.bufferedReader().forEachLine {
                            tail.addLast(it)
                            if (tail.size > 1000) tail.removeFirst()
                        }
                        p.waitFor()
                    }
                    if (activeProcess.getAndSet(null) == null) tail.addLast("(stopped)")
                    tail.joinToString("\n")
                }.getOrElse { "Error: ${it.message}" }
            }
            if (output.isBlank()) {
                lines.add(TerminalLine("(done)", LineType.SUCCESS))
            } else {
                output.lines().forEach { line ->
                    lines.add(TerminalLine(line, LineType.OUTPUT))
                }
            }
            running = false
        }
    }

    val filteredLines = remember(lines.size, searchQuery) {
        if (searchQuery.isBlank()) lines.toList()
        else lines.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(filteredLines.size) {
        if (filteredLines.isNotEmpty()) {
            listState.animateScrollToItem(filteredLines.lastIndex)
        }
    }

    if (showBookmarksSheet) {
        PetalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            title = "Bookmarks & History",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (bookmarks.isNotEmpty()) {
                    Text("Bookmarks", style = PetalText.sectionHeader)
                    PetalGroup(rowCount = bookmarks.size) { idx, pos ->
                        val item = bookmarks[idx]
                        PetalGroupRow(
                            icon = SpectraIcons.Bookmark,
                            title = item,
                            position = pos,
                            onClick = {
                                command = item
                                showBookmarksSheet = false
                            },
                            trailing = {
                                IconButton(onClick = { toggleBookmark(item) }) {
                                    Icon(SpectraIcons.Delete, contentDescription = trText("Remove"))
                                }
                            },
                        )
                    }
                }
                if (commandHistory.isNotEmpty()) {
                    Text("Recent", style = PetalText.sectionHeader)
                    PetalGroup(rowCount = commandHistory.take(6).size) { idx, pos ->
                        val item = commandHistory[idx]
                        PetalGroupRow(
                            icon = SpectraIcons.Terminal,
                            title = item,
                            position = pos,
                            onClick = {
                                command = item
                                showBookmarksSheet = false
                            },
                        )
                    }
                }
            }
        }
    }

    SpectraScaffold(
        title = "Local ADB",
        subtitle = if (shizukuMode) {
            if (shizukuReady) "Shizuku ADB" else "Shizuku (Unavailable)"
        } else {
            "Local sh"
        },
        pageKey = "local_adb",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(SpectraIcons.Bookmark, "Bookmarks", onClick = { showBookmarksSheet = true })
            HeaderActionIcon(SpectraIcons.ClearAll, "Clear", onClick = { lines.clear() })
        },
        bottomBar = {
            Surface(
                color = scheme.surfaceContainer,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val presets = listOf("id", "pm list packages -3", "dumpsys battery", "getprop ro.build.version.release", "wm density")
                        if (running) item {
                            PetalFilterChip(
                                selected = true,
                                onClick = { activeProcess.getAndSet(null)?.destroy() },
                                label = { Text("Stop", style = PetalText.caption) },
                            )
                        }
                        items(presets) { preset ->
                            PetalFilterChip(
                                selected = false,
                                onClick = { runCommand(preset) },
                                label = { Text(preset, style = PetalText.caption) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextField(
                            value = command,
                            onValueChange = { command = it },
                            placeholder = { Text("Enter ADB shell command…", style = PetalText.rowSubtitle) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = scheme.surfaceContainerHigh,
                                unfocusedContainerColor = scheme.surfaceContainerHigh,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { runCommand(command) }),
                            trailingIcon = {
                                if (command.isNotBlank()) {
                                    val isSaved = bookmarks.contains(command.trim())
                                    IconButton(onClick = { toggleBookmark(command) }) {
                                        Icon(
                                            if (isSaved) SpectraIcons.Bookmark else SpectraIcons.BookmarkBorder,
                                            contentDescription = trText("Bookmark"),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ExpressiveIconButton(
                            icon = SpectraIcons.AutoMirrored.Send,
                            contentDescription = trText("Run"),
                            onClick = { runCommand(command) },
                            size = 48.dp,
                            containerColor = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExpressiveButtonGroup(
                    items = listOf(
                        ExpressiveSegmentItem("shizuku", "Shizuku ADB"),
                        ExpressiveSegmentItem("local", "Local sh"),
                    ),
                    selectedId = if (shizukuMode) "shizuku" else "local",
                    onItemSelected = { id ->
                        val next = id == "shizuku"
                        scope.launch { AppPreferences.set(AppPreferences.TERMINAL_SHIZUKU_MODE, next) }
                        if (next && !ShizukuManager.isReady() && ShizukuManager.isRunning()) {
                            ShizukuManager.requestPermission()
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                ExpressiveIconButton(
                    icon = SpectraIcons.Search,
                    contentDescription = trText("Search output"),
                    onClick = { showSearch = !showSearch },
                    size = 44.dp,
                )
                ExpressiveIconButton(
                    icon = SpectraIcons.ContentCopy,
                    contentDescription = trText("Copy output"),
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Local ADB Output", lines.joinToString("\n") { it.text }))
                        SpectraSounds.toastText(context, "Output copied", Toast.LENGTH_SHORT).show()
                    },
                    size = 44.dp,
                )
            }

            if (showSearch) {
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter output…", style = PetalText.rowSubtitle) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = scheme.surfaceContainerHigh,
                        unfocusedContainerColor = scheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(filteredLines) { line ->
                            val color = when (line.type) {
                                LineType.COMMAND -> scheme.primary
                                LineType.ERROR -> scheme.error
                                LineType.SUCCESS -> scheme.tertiary
                                LineType.INFO -> scheme.onSurfaceVariant
                                LineType.OUTPUT -> scheme.onSurface
                            }
                            RawText(
                                text = line.text,
                                color = color,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
