package com.macdroid.apps

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.FileKind
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.HDivider
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.scrollbar
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class TextDoc(path: String?) {
    var file by mutableStateOf(path?.let { File(it) })
    var value by mutableStateOf(TextFieldValue(""))
    var saved by mutableStateOf("")
    var loaded by mutableStateOf(path == null)
    var error by mutableStateOf<String?>(null)
    var wrap by mutableStateOf(true)
    var mono by mutableStateOf(path?.let { FileKinds.kindOf(File(it)) == FileKind.Code } ?: false)
    var findOpen by mutableStateOf(false)
    var find by mutableStateOf("")
    var replace by mutableStateOf("")
    val dirty: Boolean get() = value.text != saved
    val name: String get() = file?.name ?: "Untitled"

    suspend fun load() {
        val f = file ?: return
        val result = withContext(Dispatchers.IO) {
            runCatching {
                require(f.length() < 4 * 1024 * 1024) { "The file is too large to open in Text Editor (over 4 MB)." }
                f.readText()
            }
        }
        result.onSuccess { value = TextFieldValue(it); saved = it }.onFailure { error = it.message ?: "Couldn’t read the file." }
        loaded = true
    }

    fun save(as_: Boolean = false, then: () -> Unit = {}) {
        val f = file
        if (f == null || as_) {
            Mac.desktop.prompt("Save As", "The document will be saved in Documents unless you enter a full path.", f?.name ?: "Untitled.txt", "Save") { name ->
                val target = if (name.startsWith("/")) File(name) else File(Mac.files.documents, name.ifBlank { "Untitled.txt" })
                if (target.exists() && target != f) {
                    Mac.desktop.confirm("“${target.name}” already exists. Do you want to replace it?", "", "Replace", destructive = true) { write(target, then) }
                } else write(target, then)
            }
        } else write(f, then)
    }

    private fun write(f: File, then: () -> Unit) {
        try {
            f.parentFile?.mkdirs()
            f.writeText(value.text)
            file = f
            saved = value.text
            Mac.files.touch()
            then()
        } catch (e: Exception) {
            Mac.desktop.alert("The document “${f.name}” could not be saved.", e.message ?: "")
        }
    }

    fun findNext() {
        if (find.isEmpty()) return
        val text = value.text
        var idx = text.indexOf(find, value.selection.max, ignoreCase = true)
        if (idx < 0) idx = text.indexOf(find, 0, ignoreCase = true)
        if (idx >= 0) value = value.copy(selection = TextRange(idx, idx + find.length))
    }

    fun replaceAll() {
        if (find.isEmpty()) return
        value = value.copy(text = value.text.replace(find, replace, ignoreCase = true))
    }
}

private fun docOf(w: WindowState) = w.state("doc") { TextDoc(w.args["path"]) }

fun textEditMenus(w: WindowState): List<Menu> {
    val doc = docOf(w)
    return listOf(
        Menu("File") {
            listOf(
                MenuItem("New", shortcut = Shortcut(KeyEvent.KEYCODE_N)) { Mac.desktop.open("textedit") },
                MenuItem("Open…", shortcut = Shortcut(KeyEvent.KEYCODE_O)) {
                    Mac.desktop.prompt("Open File", "Enter the path of a text file.", Mac.files.documents.absolutePath + "/", "Open") { p ->
                        val f = File(p.trim())
                        if (f.isFile) Mac.desktop.open("textedit", mapOf("path" to f.absolutePath)) else Mac.desktop.alert("The file can’t be found.", p)
                    }
                },
                MenuDivider,
                MenuItem("Save", shortcut = Shortcut(KeyEvent.KEYCODE_S)) { doc.save() },
                MenuItem("Save As…", shortcut = Shortcut(KeyEvent.KEYCODE_S, shift = true)) { doc.save(as_ = true) },
                MenuItem("Revert to Saved", enabled = doc.dirty && doc.file != null) { doc.value = TextFieldValue(doc.saved) },
                MenuDivider,
                MenuItem("Show in Files", enabled = doc.file != null) { doc.file?.parentFile?.let { Mac.desktop.open("finder", mapOf("path" to it.absolutePath)) } },
            )
        },
        Menu("Format") {
            listOf(
                MenuItem("Bigger", shortcut = Shortcut(KeyEvent.KEYCODE_EQUALS)) { Mac.settings.textEditFontSize = (Mac.settings.textEditFontSize + 1).coerceAtMost(36f) },
                MenuItem("Smaller", shortcut = Shortcut(KeyEvent.KEYCODE_MINUS)) { Mac.settings.textEditFontSize = (Mac.settings.textEditFontSize - 1).coerceAtLeast(9f) },
                MenuDivider,
                MenuItem("Wrap to Window", checked = doc.wrap) { doc.wrap = !doc.wrap },
                MenuItem("Monospaced Font", checked = doc.mono) { doc.mono = !doc.mono },
            )
        },
        Menu("Find") {
            listOf(
                MenuItem("Find…", shortcut = Shortcut(KeyEvent.KEYCODE_F)) { doc.findOpen = true },
                MenuItem("Find Next", shortcut = Shortcut(KeyEvent.KEYCODE_G)) { doc.findNext() },
                MenuItem("Hide Find Bar", enabled = doc.findOpen) { doc.findOpen = false },
            )
        },
    )
}

@Composable
fun TextEditApp(w: WindowState) {
    val doc = docOf(w)
    val c = MacTheme.colors
    LaunchedEffect(Unit) { if (!doc.loaded) doc.load() }
    androidx.compose.runtime.SideEffect {
        w.title = doc.name + if (doc.dirty) " — Edited" else ""
        w.documentEdited = doc.dirty
    }
    w.onCloseRequest = {
        if (doc.dirty) {
            Mac.desktop.dialog = com.macdroid.core.DialogSpec(
                "Do you want to keep the changes you made to “${doc.name}”?",
                "Your changes will be lost if you don’t save them.",
                buttons = listOf(
                    com.macdroid.core.DialogButton("Don’t Save", destructive = true) { Mac.desktop.close(w) },
                    com.macdroid.core.DialogButton("Cancel"),
                    com.macdroid.core.DialogButton("Save", primary = true) { doc.save { Mac.desktop.close(w) } },
                ),
            )
            false
        } else true
    }
    val font = Mac.settings.textEditFontSize.sp
    val style = LocalTextStyle.current.copy(
        fontSize = font, lineHeight = font * 1.4f, color = c.text,
        fontFamily = if (doc.mono) FontFamily.Monospace else LocalTextStyle.current.fontFamily,
    )
    Column(Modifier.fillMaxSize().background(c.content)) {
        if (doc.findOpen) {
            Row(Modifier.fillMaxWidth().background(c.window).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MacTextField(doc.find, { doc.find = it }, Modifier.width(200.dp), placeholder = "Find", leading = Icons.Rounded.Search, onSubmit = { doc.findNext() })
                Spacer(Modifier.width(6.dp))
                MacButton("Next") { doc.findNext() }
                Spacer(Modifier.width(10.dp))
                MacTextField(doc.replace, { doc.replace = it }, Modifier.width(160.dp), placeholder = "Replace")
                Spacer(Modifier.width(6.dp))
                MacButton("Replace All") { doc.replaceAll() }
                Spacer(Modifier.weight(1f))
                val count = if (doc.find.isEmpty()) 0 else Regex(Regex.escape(doc.find), RegexOption.IGNORE_CASE).findAll(doc.value.text).count()
                Secondary("$count matches")
                Spacer(Modifier.width(6.dp))
                IconBtn(androidx.compose.material.icons.Icons.Rounded.Search, size = 24.dp) { doc.findOpen = false }
            }
            HDivider()
        }
        when {
            doc.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Secondary(doc.error ?: "", maxLines = 4) }
            !doc.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Secondary("Loading…") }
            else -> {
                val vs = rememberScrollState()
                val hs = rememberScrollState()
                Box(Modifier.fillMaxSize().scrollbar(vs).verticalScroll(vs).then(if (doc.wrap) Modifier else Modifier.horizontalScroll(hs))) {
                    BasicTextField(
                        doc.value, { doc.value = it },
                        (if (doc.wrap) Modifier.fillMaxWidth() else Modifier.widthIn(min = 2000.dp)).padding(horizontal = 18.dp, vertical = 14.dp),
                        textStyle = style,
                        cursorBrush = SolidColor(c.accent),
                    )
                }
                Row(Modifier.fillMaxWidth()) {}
            }
        }
        HDivider()
        Row(Modifier.fillMaxWidth().background(c.window).padding(horizontal = 10.dp, vertical = 3.dp)) {
            val t = doc.value.text
            val line = t.take(doc.value.selection.start).count { it == '\n' } + 1
            Secondary("${t.length} characters · ${t.split(Regex("\\s+")).count { it.isNotBlank() }} words", size = 11.sp)
            Spacer(Modifier.weight(1f))
            Secondary("Line $line" + (doc.file?.let { " · ${it.absolutePath}" } ?: ""), size = 11.sp)
        }
    }
}
