// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.platform.LocalContext
import app.spectra.tweaker.ui.m3e.PetalAssistChip
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TerminalLine(val text: String, val type: LineType = LineType.OUTPUT)
enum class LineType { COMMAND, OUTPUT, ERROR, INFO, SUCCESS }

data class TerminalTheme(
    val name: String,
    val background: Color, val commandColor: Color, val outputColor: Color,
    val errorColor: Color, val successColor: Color, val infoColor: Color,
    val promptColor: Color, val cursorColor: Color, val inputBg: Color
)

val terminalThemes = listOf(
    TerminalTheme("Hacker",Color(0xFF0D0D0D),Color(0xFF00FF41),Color(0xFF00CC33),Color(0xFFFF0033),Color(0xFF00FF41),Color(0xFF00AA22),Color(0xFF00FF41),Color(0xFF00FF41),Color(0xFF1A1A1A)),
    TerminalTheme("Ocean",Color(0xFF0A1628),Color(0xFF64FFDA),Color(0xFFB2EBF2),Color(0xFFFF5252),Color(0xFF69F0AE),Color(0xFF80DEEA),Color(0xFF4FC3F7),Color(0xFF64FFDA),Color(0xFF0D1F3C)),
    TerminalTheme("Dracula",Color(0xFF282A36),Color(0xFFFF79C6),Color(0xFFF8F8F2),Color(0xFFFF5555),Color(0xFF50FA7B),Color(0xFF8BE9FD),Color(0xFFBD93F9),Color(0xFFF8F8F2),Color(0xFF44475A)),
    TerminalTheme("Sunset",Color(0xFF1A0A00),Color(0xFFFFD700),Color(0xFFFFCC80),Color(0xFFFF5252),Color(0xFF8BC34A),Color(0xFFFFB74D),Color(0xFFFF6F00),Color(0xFFFFD700),Color(0xFF2D1500)),
    TerminalTheme("Arctic",Color(0xFF1C2333),Color(0xFFE0F7FA),Color(0xFFB0BEC5),Color(0xFFEF9A9A),Color(0xFFA5D6A7),Color(0xFF80CBC4),Color(0xFF80DEEA),Color(0xFFE0F7FA),Color(0xFF253040)),
    TerminalTheme("Neon",Color(0xFF000014),Color(0xFFE040FB),Color(0xFF00E5FF),Color(0xFFFF1744),Color(0xFF76FF03),Color(0xFF00BFA5),Color(0xFFE040FB),Color(0xFF00E5FF),Color(0xFF0A0A28)),
    TerminalTheme("Monokai",Color(0xFF272822),Color(0xFFF92672),Color(0xFFF8F8F2),Color(0xFFF92672),Color(0xFFA6E22E),Color(0xFF66D9E8),Color(0xFFE6DB74),Color(0xFFF8F8F2),Color(0xFF3E3D32)),
    TerminalTheme("Ubuntu",Color(0xFF300A24),Color(0xFFFFFFFF),Color(0xFFAAAAAA),Color(0xFFFF6666),Color(0xFF88FF88),Color(0xFF88AAFF),Color(0xFFE95420),Color(0xFFFFFFFF),Color(0xFF3D0F2B)),
    TerminalTheme("Solarized",Color(0xFF002B36),Color(0xFF268BD2),Color(0xFF839496),Color(0xFFDC322F),Color(0xFF859900),Color(0xFF2AA198),Color(0xFFCB4B16),Color(0xFF93A1A1),Color(0xFF073642)),
    TerminalTheme("Retro",Color(0xFF0A0800),Color(0xFFFFAA00),Color(0xFFCC8800),Color(0xFFFF4400),Color(0xFF88AA00),Color(0xFFAA8800),Color(0xFFFFCC00),Color(0xFFFFAA00),Color(0xFF161200))
)

@Composable
fun TerminalScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var showThemePicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val sp = remember { context.getSharedPreferences("spectra_local_adb", Context.MODE_PRIVATE) }
    var bookmarks by remember {
        mutableStateOf(sp.getStringSet("bookmarks", setOf("pm list packages -3", "dumpsys battery", "getprop ro.build.version.release"))?.toList()?.sorted() ?: emptyList())
    }
    var commandHistory by remember {
        mutableStateOf(sp.getStringSet("history", emptySet())?.toList() ?: emptyList())
    }
    var searchOutputQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }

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
        sp.edit().putStringSet("history", next.toSet()).apply()
    }

    val savedThemeIndex by AppPreferences.get(AppPreferences.TERMINAL_THEME_INDEX, 0).collectAsState(0)
    val shizukuMode by AppPreferences.get(AppPreferences.TERMINAL_SHIZUKU_MODE, false).collectAsState(false)
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }
    val theme = terminalThemes.getOrElse(savedThemeIndex) { terminalThemes[0] }

    val lines = remember {
        mutableStateListOf(
            TerminalLine("+-----------------------------------+", LineType.INFO),
            TerminalLine("|   Spectra Terminal  v2.0          |", LineType.SUCCESS),
            TerminalLine("+-----------------------------------+", LineType.INFO),
            TerminalLine("Type 'help' for available commands.", LineType.INFO),
            TerminalLine("Theme: ${theme.name} (tap palette icon to change)", LineType.INFO),
        )
    }
    val history = remember { mutableStateListOf<String>() }
    val quickSnippets = remember {
        listOf("id", "getprop ro.build.version.release", "dumpsys battery", "pm list packages -3", "settings get global private_dns_mode")
    }

    // AUTO-SHOW KEYBOARD: request focus immediately so keyboard pops up
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    // Update welcome line when theme changes
    LaunchedEffect(savedThemeIndex) {
        val idx = lines.indexOfFirst { it.text.startsWith("Theme:") }
        if (idx >= 0) lines[idx] = TerminalLine("Theme: ${theme.name} (tap palette icon to change)", LineType.INFO)
    }

    fun execute(cmd: String) {
        if (cmd.isBlank()) return
        history.remove(cmd)
        history.add(0, cmd)
        if (history.size > 20) history.removeAt(history.lastIndex)
        lines.add(TerminalLine("$ $cmd", LineType.COMMAND))
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    when (cmd.trim().lowercase()) {
                        "help" -> "SUCCESS:Commands: ls, pwd, date, id, uname -a, getprop\n  df -h, free, ps, pm list packages\n  cat /proc/cpuinfo, cat /proc/meminfo\n  clear, theme, exit"
                        "clear" -> "CLEAR"
                        "theme" -> "INFO:Tap the palette button in the top bar to pick from 10 themes.\nCurrent: ${theme.name}"
                        "exit"  -> "INFO:Tap the back arrow to exit the terminal."
                        else -> {
                            if (shizukuMode) {
                                if (!ShizukuManager.isReady()) {
                                    "ERROR:Shizuku is not running or permission is not granted."
                                } else {
                                    val (code, out, err) = ShizukuProcessHelper.runCommandDetailed(cmd)
                                    when {
                                        err.isNotEmpty() && out.isNotEmpty() -> "$out\nERROR:$err"
                                        err.isNotEmpty() -> "ERROR:$err"
                                        out.isNotEmpty() -> out
                                        code == 0 -> "SUCCESS:(done — no output)"
                                        else -> "ERROR:Exited with code $code"
                                    }
                                }
                            } else {
                                val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", cmd))
                                val out = process.inputStream.bufferedReader().readText()
                                val err = process.errorStream.bufferedReader().readText()
                                process.waitFor()
                                when {
                                    err.isNotEmpty() -> "ERROR:$err"
                                    out.isNotEmpty() -> out
                                    else -> "SUCCESS:(done — no output)"
                                }
                            }
                        }
                    }
                } catch (e: Exception) { "ERROR:${e.message ?: "Unknown error"}" }
            }
            when {
                result == "CLEAR" -> lines.clear()
                result.startsWith("ERROR:") -> lines.add(TerminalLine(result.removePrefix("ERROR:").trim(), LineType.ERROR))
                result.startsWith("SUCCESS:") -> result.removePrefix("SUCCESS:").lines().forEach { lines.add(TerminalLine(it, LineType.SUCCESS)) }
                result.startsWith("INFO:") -> result.removePrefix("INFO:").lines().forEach { lines.add(TerminalLine(it, LineType.INFO)) }
                else -> result.lines().forEach { lines.add(TerminalLine(it, LineType.OUTPUT)) }
            }
            if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
        }
    }

    // Theme picker bottom sheet
    if (showThemePicker) {
        PetalBottomSheet(
            onDismissRequest = { showThemePicker = false },
            title = "Terminal Theme",
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1A2E),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    terminalThemes.forEachIndexed { i, t ->
                        val selected = i == savedThemeIndex
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) t.commandColor.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable {
                                    scope.launch { AppPreferences.set(AppPreferences.TERMINAL_THEME_INDEX, i) }
                                    showThemePicker = false
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                listOf(t.commandColor, t.outputColor, t.successColor, t.errorColor, t.infoColor).forEach { c ->
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(c))
                                }
                            }
                            Text(t.name,
                                color = if (selected) t.commandColor else Color(0xFFCCCCCC),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f))
                            if (selected) Icon(Icons.Rounded.Check, null, tint = t.commandColor, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }

    SpectraScaffold(
        title = "Local ADB",
        subtitle = "${theme.name} • ${if (shizukuMode) if (shizukuReady) "Shizuku ADB" else "Shizuku (Unavailable)" else "Local sh"}",
        pageKey = "local_adb",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(Icons.Rounded.Search, "Search output", onClick = { showSearchBar = !showSearchBar })
            HeaderActionIcon(Icons.Rounded.Bookmark, "Bookmarks", onClick = { showBookmarksSheet = true })
            HeaderActionIcon(Icons.Rounded.ContentCopy, "Copy output", onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = lines.joinToString("\n") { it.text }
                cm.setPrimaryClip(ClipData.newPlainText("Local ADB Output", text))
                Toast.makeText(context, "Output copied", Toast.LENGTH_SHORT).show()
            })
            HeaderActionIcon(
                icon = Icons.Rounded.AdminPanelSettings,
                contentDescription = if (shizukuMode) "Disable Shizuku Shell" else "Enable Shizuku Shell",
                onClick = {
                    val next = !shizukuMode
                    scope.launch { AppPreferences.set(AppPreferences.TERMINAL_SHIZUKU_MODE, next) }
                    if (next && !ShizukuManager.isReady() && ShizukuManager.isRunning()) {
                        ShizukuManager.requestPermission()
                    }
                    lines.add(
                        TerminalLine(
                            if (next) "Switched to Shizuku ADB shell mode." else "Switched to local app shell mode.",
                            LineType.INFO
                        )
                    )
                },
            )
            HeaderActionIcon(Icons.Rounded.Palette, "Theme", onClick = { showThemePicker = true })
            HeaderActionIcon(Icons.Rounded.ClearAll, "Clear", onClick = { lines.clear() })
        },
        bottomBar = {
            Surface(color = theme.inputBg, shadowElevation = 10.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (history.take(5) + quickSnippets).distinct().forEach { snippet ->
                            PetalAssistChip(
                                onClick = { input = snippet },
                                label = { Text(snippet, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    Text(">", color = theme.promptColor, fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f).focusRequester(focusRequester),
                        placeholder = {
                            Text("Enter command…", fontFamily = FontFamily.Monospace,
                                color = theme.outputColor.copy(alpha = 0.4f), fontSize = 13.sp)
                        },
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = theme.commandColor),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { execute(input); input = "" }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = theme.promptColor,
                            unfocusedBorderColor = theme.promptColor.copy(alpha = 0.35f),
                            cursorColor = theme.cursorColor,
                            focusedContainerColor = theme.inputBg,
                            unfocusedContainerColor = theme.inputBg
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                    FilledIconButton(
                        onClick = { execute(input); input = "" },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = theme.promptColor.copy(alpha = 0.2f),
                            contentColor = theme.promptColor
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, "Run", modifier = Modifier.size(20.dp))
                    }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(theme.background)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    focusRequester.requestFocus()
                    keyboard?.show()
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            items(lines) { line ->
                val color = when (line.type) {
                    LineType.COMMAND -> theme.commandColor
                    LineType.ERROR   -> theme.errorColor
                    LineType.SUCCESS -> theme.successColor
                    LineType.INFO    -> theme.infoColor
                    LineType.OUTPUT  -> theme.outputColor
                }
                Text(
                    text = when (line.type) {
                        LineType.ERROR -> "[ERR] ${line.text}"
                        LineType.SUCCESS -> line.text
                        else -> line.text
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = color,
                    lineHeight = 18.sp
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
