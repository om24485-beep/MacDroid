package com.macdroid.apps

import android.os.Build
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.scrollbar
import java.io.File
import java.io.InputStream
import java.io.OutputStreamWriter
import kotlin.concurrent.thread

/**
 * A real shell session: a persistent /system/bin/sh process with streamed output.
 * Built-in commands (open, clear, sysinfo, help…) are handled by MacDroid itself.
 */
class TerminalSession(startDir: File) {
    class Line(val text: String, val kind: Int) // 0 out, 1 err, 2 prompt/input, 3 info

    val lines = mutableStateListOf<Line>()
    var cwd by mutableStateOf(startDir.absolutePath)
    var busy by mutableStateOf(false)
    val history = mutableListOf<String>()
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private val marker = "__MACDROID_DONE_${System.nanoTime()}__"

    init {
        banner()
        start()
    }

    private fun banner() {
        lines += Line("Last login: ${java.text.SimpleDateFormat("EEE MMM d HH:mm:ss", java.util.Locale.US).format(java.util.Date())} on ttys000", 3)
        lines += Line("MacDroid Terminal — a real Android shell. Type 'help' for MacDroid commands.", 3)
    }

    private fun start() {
        try {
            val pb = ProcessBuilder("/system/bin/sh").directory(File(cwd).takeIf { it.isDirectory } ?: Mac.files.home)
            pb.environment()["HOME"] = Mac.files.home.absolutePath
            pb.environment()["TERM"] = "dumb"
            pb.environment()["PS1"] = ""
            val p = pb.start()
            process = p
            writer = OutputStreamWriter(p.outputStream)
            pump(p.inputStream, 0)
            pump(p.errorStream, 1)
        } catch (e: Exception) {
            append("Couldn’t start the shell: ${e.message}", 1)
        }
    }

    private fun pump(stream: InputStream, kind: Int) {
        thread(isDaemon = true, name = "term-$kind") {
            try {
                stream.bufferedReader().forEachLine { raw ->
                    if (kind == 0 && raw.contains(marker)) {
                        val info = raw.substringAfter(marker)
                        val before = raw.substringBefore(marker)
                        if (before.isNotEmpty()) append(before, 0)
                        val dir = info.substringAfter(':', "")
                        Mac.main.post { if (dir.isNotEmpty()) cwd = dir; busy = false }
                    } else append(raw, kind)
                }
            } catch (_: Exception) { }
        }
    }

    private fun append(text: String, kind: Int) {
        Mac.main.post {
            lines += Line(text, kind)
            if (lines.size > 4000) lines.removeRange(0, lines.size - 4000)
        }
    }

    val prompt: String
        get() {
            val home = Mac.files.home.absolutePath
            val shown = if (cwd.startsWith(home)) "~" + cwd.removePrefix(home) else cwd
            val user = Mac.settings.userName.lowercase().replace(Regex("[^a-z0-9]"), "").ifEmpty { "user" }
            return "$user@macdroid ${File(shown).name.ifEmpty { shown }} % "
        }

    fun run(cmdLine: String, window: WindowState?) {
        val cmd = cmdLine.trim()
        lines += Line(prompt + cmdLine, 2)
        if (cmd.isEmpty()) return
        if (history.lastOrNull() != cmd) history += cmd
        val parts = cmd.split(Regex("\\s+"))
        when (parts[0]) {
            "clear", "cls" -> { lines.clear(); return }
            "exit", "logout" -> { window?.let { Mac.desktop.close(it) }; return }
            "help" -> {
                listOf(
                    "MacDroid commands:",
                    "  open <file|dir|url>   open with the matching MacDroid app",
                    "  edit <file>           open a file in Text Editor",
                    "  sysinfo               show system information",
                    "  clear                 clear the screen",
                    "  exit                  close this window",
                    "Anything else runs in the Android shell (/system/bin/sh): ls, cd, cat, ps, ping, getprop, …",
                ).forEach { lines += Line(it, 3) }
                return
            }
            "open", "edit" -> {
                val arg = cmd.substringAfter(' ', "").trim()
                if (arg.isEmpty()) { lines += Line("usage: ${parts[0]} <path>", 1); return }
                if (parts[0] == "open" && (arg.startsWith("http://") || arg.startsWith("https://"))) { Mac.desktop.open("browser", mapOf("url" to arg)); return }
                val f = resolve(arg)
                if (!f.exists() && parts[0] == "open") { lines += Line("The file $arg does not exist.", 1); return }
                if (parts[0] == "edit") Mac.desktop.open("textedit", mapOf("path" to f.absolutePath)) else Mac.desktop.openFile(f)
                return
            }
            "sysinfo", "neofetch" -> { sysinfo(); return }
        }
        val w = writer
        if (w == null || process?.isAlive() != true) {
            lines += Line("[shell restarted]", 3)
            start()
        }
        busy = true
        try {
            writer?.apply {
                write("$cmd\n")
                write("echo \"$marker$?:\$PWD\"\n")
                flush()
            }
        } catch (e: Exception) {
            busy = false
            lines += Line("shell error: ${e.message}", 1)
        }
    }

    private fun resolve(p: String): File {
        val expanded = if (p.startsWith("~")) Mac.files.home.absolutePath + p.drop(1) else p
        val f = File(expanded)
        return if (f.isAbsolute) f else File(cwd, expanded)
    }

    fun interrupt() {
        lines += Line("^C", 2)
        try { process?.destroy() } catch (_: Exception) { }
        process = null; writer = null; busy = false
        start()
    }

    private fun sysinfo() {
        val st = Mac.status
        val mem = st.memory()
        val sto = st.storage()
        val art = listOf(
            "      ✦          ",
            "     ✦✦✦         ",
            "  ✦✦✦✦✦✦✦✦✦      ",
            "     ✦✦✦         ",
            "      ✦          ",
        )
        val info = listOf(
            "${Mac.settings.userName}@macdroid",
            "OS: MacDroid ${com.macdroid.BuildConfig.VERSION_NAME} on Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Host: ${st.deviceName}",
            "Chip: ${st.chipName} (${st.cpuCores} cores)",
            "Memory: ${FileKinds.formatSize(mem.total - mem.available)} / ${FileKinds.formatSize(mem.total)}",
            "Disk: ${FileKinds.formatSize(sto.total - sto.free)} / ${FileKinds.formatSize(sto.total)}",
            "Battery: ${st.batteryLevel}%${if (st.charging) " (charging)" else ""}",
            "Uptime: ${st.uptimeMillis() / 3_600_000}h ${(st.uptimeMillis() / 60_000) % 60}m",
        )
        for (i in 0 until maxOf(art.size, info.size)) lines += Line((art.getOrNull(i) ?: " ".repeat(18)) + "  " + (info.getOrNull(i) ?: ""), 3)
    }

    fun destroy() {
        try { process?.destroy() } catch (_: Exception) { }
    }
}

fun terminalMenus(w: WindowState): List<Menu> {
    val s = w.state("term") { TerminalSession(File(w.args["cwd"] ?: Mac.files.home.absolutePath)) }
    return listOf(
        Menu("Shell") {
            listOf(
                MenuItem("New Window", shortcut = Shortcut(KeyEvent.KEYCODE_N)) { Mac.desktop.open("terminal", mapOf("cwd" to s.cwd)) },
                MenuItem("Clear Screen", shortcut = Shortcut(KeyEvent.KEYCODE_K)) { s.lines.clear() },
                MenuItem("Interrupt", hint = "⌃C") { s.interrupt() },
                MenuDivider,
                MenuItem("Bigger", shortcut = Shortcut(KeyEvent.KEYCODE_EQUALS)) { Mac.settings.terminalFontSize = (Mac.settings.terminalFontSize + 1).coerceAtMost(28f) },
                MenuItem("Smaller", shortcut = Shortcut(KeyEvent.KEYCODE_MINUS)) { Mac.settings.terminalFontSize = (Mac.settings.terminalFontSize - 1).coerceAtLeast(8f) },
            )
        },
    )
}

@Composable
fun TerminalApp(w: WindowState) {
    val s = w.state("term") { TerminalSession(File(w.args["cwd"] ?: Mac.files.home.absolutePath)) }
    w.onDestroy = { s.destroy() }
    androidx.compose.runtime.SideEffect { w.title = "Terminal — ${File(s.cwd).name.ifEmpty { "/" }} — sh" }
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var histIdx by remember { mutableStateOf(-1) }
    val list = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val fontSize = Mac.settings.terminalFontSize.sp
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = fontSize, lineHeight = fontSize * 1.3f)
    LaunchedEffect(s.lines.size) { if (s.lines.isNotEmpty()) list.scrollToItem(s.lines.size) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun submit() {
        val cmd = input.text
        input = TextFieldValue("")
        histIdx = -1
        s.run(cmd, w)
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF1C1C1E))
            .clickable(remember { MutableInteractionSource() }, null) { runCatching { focus.requestFocus() } }
            .padding(horizontal = 8.dp(), vertical = 4.dp()),
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().scrollbar(list), list) {
            items(s.lines) { l ->
                SelectionContainer {
                    Text(
                        l.text, style = mono,
                        color = when (l.kind) {
                            1 -> Color(0xFFFF6B6B)
                            2 -> Color(0xFFE5E5EA)
                            3 -> Color(0xFF8BE9A7)
                            else -> Color(0xFFD1D1D6)
                        },
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth()) {
                    if (!s.busy) Text(s.prompt, style = mono, color = Color(0xFF64D2FF))
                    BasicTextField(
                        input, { input = it },
                        Modifier.weight(1f).focusRequester(focus).onPreviewKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when {
                                e.key == Key.Enter || e.key == Key.NumPadEnter -> { submit(); true }
                                e.key == Key.C && e.isCtrlPressed && input.selection.collapsed -> { s.interrupt(); true }
                                e.key == Key.L && e.isCtrlPressed -> { s.lines.clear(); true }
                                e.key == Key.DirectionUp -> {
                                    if (s.history.isNotEmpty()) {
                                        histIdx = if (histIdx < 0) s.history.lastIndex else (histIdx - 1).coerceAtLeast(0)
                                        val t = s.history[histIdx]; input = TextFieldValue(t, TextRange(t.length))
                                    }
                                    true
                                }
                                e.key == Key.DirectionDown -> {
                                    if (histIdx >= 0) {
                                        histIdx++
                                        val t = if (histIdx > s.history.lastIndex) { histIdx = -1; "" } else s.history[histIdx]
                                        input = TextFieldValue(t, TextRange(t.length))
                                    }
                                    true
                                }
                                e.key == Key.Tab -> { input = complete(s, input); true }
                                else -> false
                            }
                        },
                        singleLine = true,
                        textStyle = mono.copy(color = Color.White),
                        cursorBrush = SolidColor(Color(0xFF64D2FF)),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit() }),
                    )
                }
            }
        }
    }
}

/** Tab completion for file names in the current directory. */
private fun complete(s: TerminalSession, v: TextFieldValue): TextFieldValue {
    val text = v.text
    val lastSpace = text.lastIndexOf(' ')
    val partial = text.substring(lastSpace + 1)
    val dirPart = partial.substringBeforeLast('/', "")
    val namePart = partial.substringAfterLast('/')
    val base = if (dirPart.isEmpty()) File(s.cwd) else if (dirPart.startsWith("/")) File(dirPart.ifEmpty { "/" }) else File(s.cwd, dirPart)
    val matches = base.listFiles()?.filter { it.name.startsWith(namePart) }?.sortedBy { it.name } ?: return v
    if (matches.isEmpty()) return v
    val common = matches.map { it.name }.reduce { a, b -> a.commonPrefixWith(b) }
    val completion = if (matches.size == 1) matches[0].name + if (matches[0].isDirectory) "/" else " " else common
    if (matches.size > 1 && common == namePart) {
        s.lines += TerminalSession.Line(matches.joinToString("  ") { it.name + if (it.isDirectory) "/" else "" }, 0)
        return v
    }
    val newText = text.substring(0, lastSpace + 1) + (if (dirPart.isEmpty()) "" else "$dirPart/") + completion
    return TextFieldValue(newText, TextRange(newText.length))
}

private fun Int.dp() = androidx.compose.ui.unit.Dp(this.toFloat())
