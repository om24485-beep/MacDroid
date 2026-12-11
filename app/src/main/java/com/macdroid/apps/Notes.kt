package com.macdroid.apps

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.components.VDivider
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.components.scrollbar
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.desktop.timeAgo
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.UUID

class Note(val id: String, body: String, modified: Long, pinned: Boolean) {
    var body by mutableStateOf(body)
    var modified by mutableStateOf(modified)
    var pinned by mutableStateOf(pinned)
    val title: String get() = body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: ""
    val preview: String get() = body.lineSequence().filter { it.isNotBlank() }.drop(1).firstOrNull()?.trim()?.take(120) ?: "No additional text"
}

/** Notes are stored as JSON in the app's private storage and saved automatically. */
object NotesStore {
    val notes = mutableStateListOf<Note>()
    private var loaded = false

    fun load() {
        if (loaded) return
        loaded = true
        val arr = Mac.store.readArray("notes")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            notes += Note(o.getString("id"), o.optString("body"), o.optLong("modified"), o.optBoolean("pinned"))
        }
        if (notes.isEmpty()) {
            notes += Note(UUID.randomUUID().toString(), "Welcome to Notes\n\nNotes are saved automatically. Use ⌘N for a new note, pin important notes, and search everything with ⌘Space.\n\n☐ Try the checklist button\n☐ Plug in an external display", System.currentTimeMillis(), true)
            save()
        }
    }

    fun save() {
        val arr = JSONArray()
        notes.forEach { n -> arr.put(JSONObject().put("id", n.id).put("body", n.body).put("modified", n.modified).put("pinned", n.pinned)) }
        runCatching { Mac.store.writeArray("notes", arr) }
    }

    fun create(): Note {
        load()
        val n = Note(UUID.randomUUID().toString(), "", System.currentTimeMillis(), false)
        notes.add(0, n); save(); return n
    }

    fun delete(n: Note) { notes.remove(n); save() }

    fun sorted(): List<Note> = notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.modified })

    fun search(q: String): List<Note> {
        load()
        return notes.filter { it.body.contains(q, ignoreCase = true) }
    }
}

private class NotesUi(initial: String?) {
    var selectedId by mutableStateOf(initial)
    var query by mutableStateOf("")
}

fun notesMenus(w: WindowState): List<Menu> {
    val ui = w.state("notes") { NotesUi(w.args["note"]) }
    return listOf(
        Menu("File") {
            listOf(
                MenuItem("New Note", shortcut = Shortcut(KeyEvent.KEYCODE_N)) { ui.selectedId = NotesStore.create().id },
                MenuItem("Export Note to Documents…", enabled = ui.selectedId != null) {
                    NotesStore.notes.firstOrNull { it.id == ui.selectedId }?.let { n ->
                        val name = (n.title.ifBlank { "Note" }).replace(Regex("[/\\\\:*?\"<>|]"), "-").take(60) + ".txt"
                        val f = Mac.files.uniqueName(Mac.files.documents, name)
                        runCatching { f.writeText(n.body); Mac.files.touch(); Mac.desktop.banner("Notes", "Exported to Documents/${f.name}") }
                            .onFailure { Mac.desktop.alert("Export failed", it.message ?: "") }
                    }
                },
                MenuDivider,
                MenuItem("Delete Note", shortcut = Shortcut(KeyEvent.KEYCODE_DEL), enabled = ui.selectedId != null) {
                    NotesStore.notes.firstOrNull { it.id == ui.selectedId }?.let { NotesStore.delete(it); ui.selectedId = NotesStore.sorted().firstOrNull()?.id }
                },
            )
        },
        Menu("Format") {
            listOf(MenuItem("Toggle Pin", enabled = ui.selectedId != null) {
                NotesStore.notes.firstOrNull { it.id == ui.selectedId }?.let { it.pinned = !it.pinned; NotesStore.save() }
            })
        },
    )
}

@Composable
fun NotesApp(w: WindowState) {
    LaunchedEffect(Unit) { NotesStore.load() }
    NotesStore.load()
    val ui = w.state("notes") { NotesUi(w.args["note"]) }
    val c = MacTheme.colors
    val list = NotesStore.sorted().filter { ui.query.isBlank() || it.body.contains(ui.query, true) }
    if (ui.selectedId == null || NotesStore.notes.none { it.id == ui.selectedId }) ui.selectedId = list.firstOrNull()?.id
    val selected = NotesStore.notes.firstOrNull { it.id == ui.selectedId }

    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) {
            T("Notes", size = 15.sp, weight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconBtn(Icons.Rounded.Delete, enabled = selected != null) {
                selected?.let { n -> Mac.desktop.confirm("Delete this note?", "“${n.title.ifBlank { "New Note" }}” will be deleted.", "Delete", destructive = true) { NotesStore.delete(n); ui.selectedId = null } }
            }
            IconBtn(Icons.Rounded.CheckBox, enabled = selected != null) { selected?.let { it.body += (if (it.body.endsWith("\n") || it.body.isEmpty()) "" else "\n") + "☐ "; it.modified = System.currentTimeMillis(); NotesStore.save() } }
            IconBtn(Icons.Rounded.EditNote) { ui.selectedId = NotesStore.create().id }
            Spacer(Modifier.width(6.dp))
            MacTextField(ui.query, { ui.query = it }, Modifier.width(170.dp), placeholder = "Search", leading = Icons.Rounded.Search, rounded = true)
        }
        Row(Modifier.fillMaxSize()) {
            val ls = rememberLazyListState()
            LazyColumn(Modifier.width(230.dp).fillMaxHeight().background(c.sidebar).scrollbar(ls), ls) {
                items(list, key = { it.id }) { n ->
                    val sel = n.id == ui.selectedId
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (sel) Color(0xFFFFC300).copy(alpha = if (c.dark) 0.45f else 0.6f) else Color.Transparent)
                            .clickable { ui.selectedId = n.id }
                            .contextMenu {
                                listOf(
                                    MenuItem(if (n.pinned) "Unpin Note" else "Pin Note", icon = Icons.Rounded.PushPin) { n.pinned = !n.pinned; NotesStore.save() },
                                    MenuItem("Delete", destructive = true) { NotesStore.delete(n) },
                                )
                            }
                            .padding(10.dp),
                    ) {
                        Row {
                            if (n.pinned) Secondary("📌 ", size = 11.sp)
                            T(n.title.ifBlank { "New Note" }, weight = FontWeight.SemiBold)
                        }
                        Row {
                            Secondary(timeAgo(n.modified), size = 11.sp)
                            Spacer(Modifier.width(6.dp))
                            Secondary(n.preview, size = 11.sp)
                        }
                    }
                }
            }
            VDivider()
            Box(Modifier.weight(1f).fillMaxHeight().background(c.content)) {
                if (selected == null) {
                    Secondary("No Note Selected", Modifier.padding(24.dp))
                } else {
                    NoteEditor(selected)
                }
            }
        }
    }
}

@Composable
private fun NoteEditor(n: Note) {
    val c = MacTheme.colors
    var value by remember(n.id) { mutableStateOf(TextFieldValue(n.body, TextRange(n.body.length))) }
    LaunchedEffect(n.body) { if (n.body != value.text) value = value.copy(text = n.body, selection = TextRange(n.body.length)) }
    LaunchedEffect(value.text) {
        if (value.text != n.body) {
            n.body = value.text; n.modified = System.currentTimeMillis()
            delay(400); NotesStore.save()
        }
    }
    val focus = remember(n.id) { FocusRequester() }
    LaunchedEffect(n.id) { if (n.body.isEmpty()) runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp)) {
        Secondary(DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(n.modified)), Modifier.fillMaxWidth(), size = 11.sp)
        Spacer(Modifier.height(10.dp))
        BasicTextField(
            value,
            { nv ->
                // Tap on a "☐"/"☑" toggles it.
                value = nv
            },
            Modifier.fillMaxWidth().focusRequester(focus),
            textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, color = c.text, lineHeight = 22.sp),
            cursorBrush = SolidColor(Color(0xFFFFB800)),
        )
        Spacer(Modifier.height(12.dp))
        val checklist = n.body.lines().withIndex().filter { it.value.startsWith("☐") || it.value.startsWith("☑") }
        if (checklist.isNotEmpty()) {
            Secondary("Checklist", size = 11.sp)
            checklist.forEach { (idx, line) ->
                Row(Modifier.clip(RoundedCornerShape(4.dp)).clickable {
                    val lines = n.body.lines().toMutableList()
                    lines[idx] = if (line.startsWith("☐")) "☑" + line.drop(1) else "☐" + line.drop(1)
                    n.body = lines.joinToString("\n"); n.modified = System.currentTimeMillis(); NotesStore.save()
                }.padding(vertical = 2.dp, horizontal = 4.dp)) {
                    T(if (line.startsWith("☑")) "☑" else "☐", size = 15.sp, color = Color(0xFFFFB800))
                    Spacer(Modifier.width(6.dp))
                    T(line.drop(1).trim(), color = if (line.startsWith("☑")) c.textTertiary else c.text)
                }
            }
        }
    }
}

@Suppress("unused")
private fun f(): File? = null
@Suppress("unused")
private val unusedIcon = Icons.AutoMirrored.Rounded.FormatListBulleted
