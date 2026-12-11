package com.macdroid.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.apps.NotesStore
import com.macdroid.apps.SettingsSections
import com.macdroid.apps.searchUrl
import com.macdroid.core.AppRegistry
import com.macdroid.core.Expr
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.ui.components.Panel
import com.macdroid.ui.components.T
import com.macdroid.ui.icons.FileIcon
import com.macdroid.ui.icons.ItemIcon
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private class SpotResult(
    val group: String,
    val title: String,
    val subtitle: String = "",
    val icon: @Composable () -> Unit,
    val action: () -> Unit,
)

private fun appResults(q: String): List<SpotResult> {
    val ql = q.lowercase()
    val builtins = AppRegistry.all.filter { a ->
        a.id != "about" && (a.name.lowercase().contains(ql) || a.keywords.any { it.contains(ql) })
    }.map { a -> SpotResult("Applications", a.name, "MacDroid", { ItemIcon("app:${a.id}", 22.dp) }) { Mac.desktop.launch(a.id) } }
    val android = Mac.androidApps.apps.filter { it.label.lowercase().contains(ql) }.take(12).map { a ->
        SpotResult("Applications", a.label, "Android app", { ItemIcon(a.id, 22.dp) }) { Mac.androidApps.launch(a) }
    }
    return (builtins + android).sortedBy { if (it.title.lowercase().startsWith(ql)) 0 else 1 }
}

private fun searchFiles(q: String, limit: Int = 25): List<File> {
    val roots = listOf(Mac.files.home).distinct()
    val ql = q.lowercase()
    val out = mutableListOf<File>()
    var scanned = 0
    for (root in roots) {
        val walker = root.walkTopDown().maxDepth(6).onEnter { !it.name.startsWith(".") && it.name != "Android" }
        for (f in walker) {
            if (++scanned > 6000 || out.size >= limit) break
            if (f == root) continue
            if (f.name.lowercase().contains(ql)) out += f
        }
    }
    return out
}

@Composable
fun SpotlightOverlay() {
    val d = Mac.desktop
    val c = MacTheme.colors
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) {
        files = emptyList()
        if (query.length >= 2) {
            delay(180)
            files = withContext(Dispatchers.IO) { runCatching { searchFiles(query) }.getOrDefault(emptyList()) }
        }
    }

    val results = remember(query, files, Mac.androidApps.apps) {
        if (query.isBlank()) emptyList() else buildList {
            Expr.tryEvaluate(query)?.let { v ->
                add(SpotResult("Calculator", "= ${Expr.format(v)}", query, { Icon(Icons.Rounded.Calculate, null, Modifier.size(22.dp), tint = Color(0xFFFF9F0A)) }) {
                    d.open("calculator", mapOf("expr" to query))
                })
            }
            addAll(appResults(query).take(8))
            SettingsSections.filter { it.title.lowercase().contains(query.lowercase()) || it.keywords.any { k -> k.contains(query.lowercase()) } }.take(5).forEach { s ->
                add(SpotResult("System Settings", s.title, "Settings", { Icon(Icons.Rounded.Settings, null, Modifier.size(22.dp), tint = Color(0xFF8E8E93)) }) {
                    d.open("settings", mapOf("section" to s.id))
                })
            }
            NotesStore.search(query).take(4).forEach { n ->
                add(SpotResult("Notes", n.title.ifBlank { "New Note" }, n.preview, { Icon(Icons.Rounded.StickyNote2, null, Modifier.size(22.dp), tint = Color(0xFFFFC300)) }) {
                    d.open("notes", mapOf("note" to n.id))
                })
            }
            files.forEach { f ->
                add(SpotResult("Documents", f.name, f.parent ?: "", { FileIcon(f, 22.dp, thumbnails = false) }) { d.openFile(f) })
            }
            add(SpotResult("Web", "Search the web for “$query”", "Browser", { Icon(Icons.Rounded.Language, null, Modifier.size(22.dp), tint = c.accent) }) {
                d.open("browser", mapOf("url" to searchUrl(query)))
            })
        }
    }
    LaunchedEffect(results.size) { selected = 0 }

    fun activate(i: Int) {
        val r = results.getOrNull(i) ?: return
        d.spotlightOpen = false
        r.action()
    }

    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { d.spotlightOpen = false }) {
        Panel(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (d.areaHeight * 0.18f).dp)
                .width((d.areaWidth * 0.9f).coerceAtMost(660f).dp)
                .clickable(remember { MutableInteractionSource() }, null) { },
            corner = 14.dp,
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(24.dp), tint = c.textSecondary)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) T("Search", size = 22.sp, color = c.textTertiary)
                        BasicTextField(
                            query, { query = it },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontSize = 22.sp, color = c.text),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (e.key) {
                                    Key.DirectionDown -> { selected = (selected + 1).coerceAtMost(results.lastIndex.coerceAtLeast(0)); true }
                                    Key.DirectionUp -> { selected = (selected - 1).coerceAtLeast(0); true }
                                    Key.Enter, Key.NumPadEnter -> { activate(selected); true }
                                    Key.Escape -> { d.spotlightOpen = false; true }
                                    else -> false
                                }
                            },
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { activate(selected) }),
                        )
                    }
                }
                if (results.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 0.dp).heightIn(max = 0.5.dp).background(c.separator))
                    val listState = rememberLazyListState()
                    LaunchedEffect(selected) { if (results.isNotEmpty()) listState.animateScrollToItem(selected.coerceIn(0, results.lastIndex)) }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = (d.areaHeight * 0.5f).coerceAtLeast(200f).dp).padding(6.dp), state = listState) {
                        itemsIndexed(results) { i, r ->
                            val showHeader = i == 0 || results[i - 1].group != r.group
                            Column {
                                if (showHeader) T(r.group, Modifier.padding(start = 10.dp, top = 6.dp, bottom = 2.dp), size = 11.sp, weight = FontWeight.SemiBold, color = c.textTertiary)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (i == selected) c.accent else Color.Transparent)
                                        .clickable { activate(i) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { r.icon() }
                                    Spacer(Modifier.width(10.dp))
                                    T(r.title, Modifier.weight(1f, fill = false).widthIn(max = 380.dp), color = if (i == selected) Color.White else c.text, size = 14.sp)
                                    Spacer(Modifier.width(10.dp))
                                    T(r.subtitle, Modifier.weight(1f), color = if (i == selected) Color.White.copy(alpha = 0.75f) else c.textTertiary, size = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private fun describe(f: File) = FileKinds.describe(f)
