package com.macdroid.apps

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.FileClipboard
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.DropdownIconBtn
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.SidebarHeader
import com.macdroid.ui.components.SidebarItem
import com.macdroid.ui.components.T
import com.macdroid.ui.components.VDivider
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.components.scrollbar
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.desktop.fileMenu
import com.macdroid.ui.desktop.fileOp
import com.macdroid.ui.desktop.folderMenu
import com.macdroid.ui.desktop.renameFlow
import com.macdroid.ui.desktop.showInfo
import com.macdroid.ui.desktop.trashFlow
import com.macdroid.ui.icons.FileIcon
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

class FinderState(start: File) {
    var dir by mutableStateOf(start)
    val back = ArrayDeque<File>()
    val forward = ArrayDeque<File>()
    var selection by mutableStateOf<Set<String>>(emptySet())
    var query by mutableStateOf("")
    var view by mutableStateOf(Mac.settings.finderViewMode)
    var sort by mutableStateOf("name")
    var sortDesc by mutableStateOf(false)
    var navTick by mutableStateOf(0)

    fun go(to: File) {
        if (to == dir) return
        back.addLast(dir); forward.clear()
        dir = to; selection = emptySet(); query = ""; navTick++
    }

    fun goBack() { back.removeLastOrNull()?.let { forward.addLast(dir); dir = it; selection = emptySet(); navTick++ } }
    fun goForward() { forward.removeLastOrNull()?.let { back.addLast(dir); dir = it; selection = emptySet(); navTick++ } }
    fun up() { dir.parentFile?.takeIf { it.canRead() }?.let { go(it) } }

    fun selected(list: List<File>): List<File> = list.filter { it.path in selection }

    fun sorted(list: List<File>): List<File> {
        val cmp: Comparator<File> = when (sort) {
            "date" -> compareBy { it.lastModified() }
            "size" -> compareBy { if (it.isDirectory) -1L else it.length() }
            "kind" -> compareBy({ FileKinds.describe(it) }, { it.name.lowercase() })
            else -> compareBy { it.name.lowercase() }
        }
        val s = list.sortedWith(compareBy<File> { !it.isDirectory }.then(if (sortDesc) cmp.reversed() else cmp))
        return s
    }
}

private fun FinderState.titleFor(): String {
    val fs = Mac.files
    return when (dir.absolutePath) {
        fs.trash.absolutePath -> "Trash"
        fs.home.absolutePath -> "Home"
        else -> dir.name.ifEmpty { "/" }
    }
}

fun finderMenus(w: WindowState): List<Menu> {
    val st = w.state("finder") { FinderState(startDir(w)) }
    val d = Mac.desktop
    val fs = Mac.files
    fun current() = st.sorted(fs.list(st.dir, Mac.settings.finderShowHidden))
    return listOf(
        Menu("File") {
            listOf(
                MenuItem("New Window", shortcut = Shortcut(KeyEvent.KEYCODE_N)) { d.open("finder", mapOf("path" to st.dir.absolutePath)) },
                MenuItem("New Folder", shortcut = Shortcut(KeyEvent.KEYCODE_N, shift = true)) { folderMenu(st.dir).filterIsInstance<MenuItem>().first().action() },
                MenuItem("Open", shortcut = Shortcut(KeyEvent.KEYCODE_O), enabled = st.selection.isNotEmpty()) { st.selected(current()).forEach { open(st, it) } },
                MenuDivider,
                MenuItem("Get Info", shortcut = Shortcut(KeyEvent.KEYCODE_I), enabled = st.selection.size == 1) { st.selected(current()).firstOrNull()?.let { showInfo(it) } },
                MenuItem("Rename…", enabled = st.selection.size == 1) { st.selected(current()).firstOrNull()?.let { renameFlow(it) } },
                MenuItem("Duplicate", shortcut = Shortcut(KeyEvent.KEYCODE_D), enabled = st.selection.isNotEmpty()) { val sel = st.selected(current()); fileOp("Duplicate") { sel.forEach { fs.duplicate(it) } } },
                MenuItem("Compress", enabled = st.selection.isNotEmpty()) { val sel = st.selected(current()); fileOp("Compress") { fs.zip(sel) } },
                MenuDivider,
                MenuItem("Move to Trash", shortcut = Shortcut(KeyEvent.KEYCODE_DEL), enabled = st.selection.isNotEmpty() && st.dir != fs.trash) { trashFlow(st.selected(current())); st.selection = emptySet() },
                MenuItem("Empty Trash…", shortcut = Shortcut(KeyEvent.KEYCODE_DEL, shift = true), enabled = !fs.trashIsEmpty) {
                    d.confirm("Are you sure you want to permanently erase the items in the Trash?", "You can’t undo this action.", "Empty Trash", destructive = true) { fs.emptyTrash() }
                },
            )
        },
        Menu("Edit") {
            listOf(
                MenuItem("Copy", shortcut = Shortcut(KeyEvent.KEYCODE_C), enabled = st.selection.isNotEmpty()) { FileClipboard.files = st.selected(current()); FileClipboard.cut = false },
                MenuItem("Cut", shortcut = Shortcut(KeyEvent.KEYCODE_X), enabled = st.selection.isNotEmpty()) { FileClipboard.files = st.selected(current()); FileClipboard.cut = true },
                MenuItem("Paste", shortcut = Shortcut(KeyEvent.KEYCODE_V), enabled = FileClipboard.files.isNotEmpty()) { val dir = st.dir; fileOp("Paste") { FileClipboard.paste(dir) } },
                MenuDivider,
                MenuItem("Select All", shortcut = Shortcut(KeyEvent.KEYCODE_A)) { st.selection = current().map { it.path }.toSet() },
            )
        },
        Menu("View") {
            listOf(
                MenuItem("as Icons", shortcut = Shortcut(KeyEvent.KEYCODE_1), checked = st.view == "icons") { st.view = "icons"; Mac.settings.finderViewMode = "icons" },
                MenuItem("as List", shortcut = Shortcut(KeyEvent.KEYCODE_2), checked = st.view == "list") { st.view = "list"; Mac.settings.finderViewMode = "list" },
                MenuDivider,
                MenuItem("Sort By", submenu = listOf("name" to "Name", "date" to "Date Modified", "size" to "Size", "kind" to "Kind").map { (k, l) ->
                    MenuItem(l, checked = st.sort == k) { if (st.sort == k) st.sortDesc = !st.sortDesc else { st.sort = k; st.sortDesc = false } }
                }),
                MenuItem("Show Hidden Files", shortcut = Shortcut(KeyEvent.KEYCODE_PERIOD, shift = true), checked = Mac.settings.finderShowHidden) {
                    Mac.settings.finderShowHidden = !Mac.settings.finderShowHidden
                },
            )
        },
        Menu("Go") {
            listOf(
                MenuItem("Back", shortcut = Shortcut(KeyEvent.KEYCODE_LEFT_BRACKET), enabled = st.back.isNotEmpty()) { st.goBack() },
                MenuItem("Forward", shortcut = Shortcut(KeyEvent.KEYCODE_RIGHT_BRACKET), enabled = st.forward.isNotEmpty()) { st.goForward() },
                MenuItem("Enclosing Folder", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_UP)) { st.up() },
                MenuDivider,
                MenuItem("Home", shortcut = Shortcut(KeyEvent.KEYCODE_H, shift = true)) { st.go(fs.home) },
                MenuItem("Desktop", shortcut = Shortcut(KeyEvent.KEYCODE_D, shift = true)) { st.go(fs.desktop) },
                MenuItem("Documents", shortcut = Shortcut(KeyEvent.KEYCODE_O, shift = true)) { st.go(fs.documents) },
                MenuItem("Downloads", shortcut = Shortcut(KeyEvent.KEYCODE_L, alt = true)) { st.go(fs.downloads) },
                MenuItem("Trash") { st.go(fs.trash) },
                MenuDivider,
                MenuItem("Go to Folder…", shortcut = Shortcut(KeyEvent.KEYCODE_G, shift = true)) {
                    d.prompt("Go to Folder", "Enter a path, such as /sdcard/Download", st.dir.absolutePath, "Go") { p ->
                        val f = File(p.trim().replaceFirst("~", fs.home.absolutePath))
                        if (f.isDirectory) st.go(f) else d.alert("The folder can’t be found.", p)
                    }
                },
            )
        },
    )
}

private fun startDir(w: WindowState): File = w.args["path"]?.let { File(it) }?.takeIf { it.isDirectory } ?: Mac.files.home

private fun open(st: FinderState, f: File) {
    if (f.isDirectory) st.go(f) else Mac.desktop.openFile(f)
}

@Composable
fun FinderApp(w: WindowState) {
    val st = w.state("finder") { FinderState(startDir(w)) }
    val fs = Mac.files
    val c = MacTheme.colors
    val rev = fs.revision
    val showHidden = Mac.settings.finderShowHidden
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(st.dir) { while (true) { delay(3000); tick++ } }
    val listing = remember(st.dir, rev, showHidden, tick, st.sort, st.sortDesc) {
        st.sorted(runCatching { fs.list(st.dir, showHidden) }.getOrDefault(emptyList()))
    }
    var results by remember { mutableStateOf<List<File>?>(null) }
    LaunchedEffect(st.query, st.dir) {
        if (st.query.isBlank()) { results = null; return@LaunchedEffect }
        delay(200)
        val q = st.query.lowercase()
        val root = st.dir
        results = withContext(Dispatchers.IO) {
            root.walkTopDown().maxDepth(8).onEnter { !it.name.startsWith(".") }.filter { it != root && it.name.lowercase().contains(q) }.take(300).toList()
        }
    }
    val files = results ?: listing
    androidx.compose.runtime.SideEffect { w.title = st.titleFor() }
    val inTrash = st.dir.absolutePath == fs.trash.absolutePath

    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBackIos, enabled = st.back.isNotEmpty() || st.navTick < 0, iconSize = 14.dp) { st.goBack() }
            IconBtn(Icons.AutoMirrored.Rounded.ArrowForwardIos, enabled = st.forward.isNotEmpty() || st.navTick < 0, iconSize = 14.dp) { st.goForward() }
            Spacer(Modifier.width(6.dp))
            T(st.titleFor(), Modifier.weight(1f), size = 15.sp, weight = FontWeight.Bold)
            IconBtn(Icons.Rounded.GridView, selected = st.view == "icons") { st.view = "icons"; Mac.settings.finderViewMode = "icons" }
            IconBtn(Icons.AutoMirrored.Rounded.ViewList, selected = st.view == "list") { st.view = "list"; Mac.settings.finderViewMode = "list" }
            Spacer(Modifier.width(4.dp))
            if (inTrash) {
                MacButton("Empty", enabled = files.isNotEmpty()) {
                    Mac.desktop.confirm("Are you sure you want to permanently erase the items in the Trash?", "You can’t undo this action.", "Empty Trash", destructive = true) { fs.emptyTrash() }
                }
            } else {
                IconBtn(Icons.Rounded.CreateNewFolder) { folderMenu(st.dir).filterIsInstance<MenuItem>().first().action() }
            }
            DropdownIconBtn(Icons.Rounded.MoreHoriz) { folderMenu(st.dir) }
            Spacer(Modifier.width(6.dp))
            MacTextField(st.query, { st.query = it }, Modifier.width(170.dp), placeholder = "Search", leading = Icons.Rounded.Search, rounded = true)
        }
        Row(Modifier.fillMaxSize()) {
            FinderSidebar(st)
            VDivider()
            Column(Modifier.weight(1f).fillMaxHeight().background(c.content)) {
                if (!fs.hasFullAccess) AccessBanner()
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable(remember { MutableInteractionSource() }, null) { st.selection = emptySet() }
                        .contextMenu(enabled = !inTrash) { folderMenu(st.dir) },
                ) {
                    when {
                        !st.dir.canRead() -> Center("You don’t have permission to see this folder’s contents.")
                        files.isEmpty() -> Center(if (results != null) "No results" else if (inTrash) "Trash is empty" else "This folder is empty")
                        st.view == "list" -> ListView(st, files)
                        else -> IconView(st, files)
                    }
                }
                PathBar(st, files.size)
            }
        }
    }
}

@Composable
private fun Center(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Secondary(text, size = 13.sp) }
}

@Composable
private fun AccessBanner() {
    val c = MacTheme.colors
    Row(
        Modifier.fillMaxWidth().background(c.accent.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = c.accent)
        Spacer(Modifier.width(8.dp))
        Secondary("Showing MacDroid’s private Home. Allow All Files Access to browse your whole phone.", Modifier.weight(1f), maxLines = 2)
        MacButton("Allow") { requestAllFilesAccess() }
    }
}

fun requestAllFilesAccess() {
    val apps = Mac.androidApps
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val i = Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${Mac.app.packageName}"))
        try { apps.start(i, "All files access") } catch (_: Exception) { apps.openSettings(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION) }
    } else {
        apps.start(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${Mac.app.packageName}")), "App permissions")
        Mac.desktop.banner("Storage permission", "Enable the Storage permission for MacDroid, then come back.")
    }
}

@Composable
private fun FinderSidebar(st: FinderState) {
    val fs = Mac.files
    val c = MacTheme.colors
    Column(Modifier.width(180.dp).fillMaxHeight().background(c.sidebar).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
        SidebarHeader("Favorites")
        val favs = listOf(
            Triple(Icons.Rounded.Home, "Home", fs.home),
            Triple(Icons.Rounded.DesktopWindows, "Desktop", fs.desktop),
            Triple(Icons.Rounded.Description, "Documents", fs.documents),
            Triple(Icons.Rounded.Download, "Downloads", fs.downloads),
            Triple(Icons.Rounded.Image, "Pictures", fs.pictures),
            Triple(Icons.Rounded.MusicNote, "Music", fs.music),
            Triple(Icons.Rounded.Movie, "Movies", fs.movies),
        )
        favs.forEach { (icon, label, f) ->
            SidebarItem(icon, label, st.dir.absolutePath == f.absolutePath) { st.go(f) }
        }
        SidebarHeader("Locations")
        if (fs.hasFullAccess) {
            fs.volumes().forEach { v ->
                SidebarItem(if (v.name == "Internal Storage") Icons.Rounded.PhoneAndroid else Icons.Rounded.SdStorage, v.name, st.dir.absolutePath == v.path.absolutePath,
                    trailing = FileKinds.formatSize(v.free)) { st.go(v.path) }
            }
            SidebarItem(Icons.Rounded.Lock, "MacDroid Home", st.dir.absolutePath == fs.privateHome.absolutePath) { st.go(fs.privateHome) }
        } else {
            SidebarItem(Icons.Rounded.PhoneAndroid, "MacDroid Home", st.dir.absolutePath == fs.privateHome.absolutePath) { st.go(fs.privateHome) }
        }
        SidebarItem(Icons.Rounded.Delete, "Trash", st.dir.absolutePath == fs.trash.absolutePath, iconTint = c.textSecondary) { st.go(fs.trash) }
    }
}

private fun handleTap(st: FinderState, f: File, all: List<File>) {
    val d = Mac.desktop
    st.selection = when {
        d.heldCmd -> if (f.path in st.selection) st.selection - f.path else st.selection + f.path
        d.heldShift && st.selection.isNotEmpty() -> {
            val last = all.indexOfFirst { it.path in st.selection }
            val idx = all.indexOf(f)
            val range = if (last <= idx) last..idx else idx..last
            all.slice(range).map { it.path }.toSet()
        }
        else -> setOf(f.path)
    }
}

private fun menuFor(st: FinderState, f: File, all: List<File>) =
    run {
        if (f.path !in st.selection) st.selection = setOf(f.path)
        fileMenu(st.selected(all)) { open(st, it) }
    }

@Composable
private fun IconView(st: FinderState, files: List<File>) {
    val c = MacTheme.colors
    val grid = rememberLazyGridState()
    LaunchedEffect(st.navTick) { grid.scrollToItem(0) }
    LazyVerticalGrid(
        GridCells.Adaptive(100.dp), Modifier.fillMaxSize().scrollbar(grid), grid,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(files, key = { it.path }) { f ->
            val sel = f.path in st.selection
            Column(
                Modifier
                    .pointerInput(f.path) {
                        detectTapGestures(onTap = { handleTap(st, f, files) }, onDoubleTap = { st.selection = setOf(f.path); open(st, f) })
                    }
                    .contextMenu { menuFor(st, f, files) }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (sel) c.hover.copy(alpha = 0.18f) else Color.Transparent).padding(4.dp)) {
                    FileIcon(f, 60.dp)
                }
                Spacer(Modifier.height(3.dp))
                T(
                    f.name,
                    Modifier.clip(RoundedCornerShape(4.dp)).background(if (sel) c.accent else Color.Transparent).padding(horizontal = 4.dp, vertical = 1.dp),
                    size = 12.sp, maxLines = 2, color = if (sel) Color.White else c.text,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(textAlign = TextAlign.Center),
                )
            }
        }
    }
}

@Composable
private fun ListView(st: FinderState, files: List<File>) {
    val c = MacTheme.colors
    val list = rememberLazyListState()
    LaunchedEffect(st.navTick) { list.scrollToItem(0) }
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(c.content).padding(horizontal = 10.dp, vertical = 4.dp)) {
            @Composable
            fun header(label: String, key: String, mod: Modifier) {
                T(label + if (st.sort == key) (if (st.sortDesc) " ▾" else " ▴") else "",
                    mod.clickable { if (st.sort == key) st.sortDesc = !st.sortDesc else { st.sort = key; st.sortDesc = false } },
                    size = 11.sp, weight = FontWeight.SemiBold, color = c.textSecondary)
            }
            header("Name", "name", Modifier.weight(3f))
            header("Date Modified", "date", Modifier.weight(2f))
            header("Size", "size", Modifier.weight(1f))
            header("Kind", "kind", Modifier.weight(1.4f))
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(c.separator))
        LazyColumn(Modifier.fillMaxSize().scrollbar(list), list) {
            itemsIndexed(files, key = { _, f -> f.path }) { i, f ->
                val sel = f.path in st.selection
                val fg = if (sel) Color.White else c.text
                val fg2 = if (sel) Color.White.copy(alpha = 0.85f) else c.textSecondary
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (sel) c.accent else if (i % 2 == 1) c.alternateRow else Color.Transparent)
                        .pointerInput(f.path) {
                            detectTapGestures(onTap = { handleTap(st, f, files) }, onDoubleTap = { st.selection = setOf(f.path); open(st, f) })
                        }
                        .contextMenu { menuFor(st, f, files) }
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(3f), verticalAlignment = Alignment.CenterVertically) {
                        FileIcon(f, 18.dp, thumbnails = false)
                        Spacer(Modifier.width(6.dp))
                        T(f.name, color = fg)
                    }
                    T(df.format(Date(f.lastModified())), Modifier.weight(2f), size = 12.sp, color = fg2)
                    T(if (f.isDirectory) "--" else FileKinds.formatSize(f.length()), Modifier.weight(1f), size = 12.sp, color = fg2)
                    T(FileKinds.describe(f), Modifier.weight(1.4f), size = 12.sp, color = fg2)
                }
            }
        }
    }
}

@Composable
private fun PathBar(st: FinderState, count: Int) {
    val c = MacTheme.colors
    // Stop the breadcrumb at a well-known root (Home, phone storage) instead of the raw filesystem path.
    val crumbs = remember(st.dir) {
        val roots = listOf(Mac.files.privateHome, android.os.Environment.getExternalStorageDirectory(), Mac.files.trash)
        val chain = mutableListOf<java.io.File>()
        var f: java.io.File? = st.dir
        while (f != null) { chain += f; if (roots.any { r -> r.absolutePath == f!!.absolutePath }) break; f = f.parentFile }
        chain.reversed().takeLast(6)
    }
    fun label(f: java.io.File) = when (f.absolutePath) {
        Mac.files.privateHome.absolutePath -> "Home"
        android.os.Environment.getExternalStorageDirectory().absolutePath -> "Phone Storage"
        Mac.files.trash.absolutePath -> "Trash"
        else -> f.name.ifEmpty { "/" }
    }
    Column {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(c.separator))
        Row(Modifier.fillMaxWidth().background(c.window).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            crumbs.forEachIndexed { i, f ->
                if (i > 0) Secondary(" › ", size = 11.sp)
                T(label(f), Modifier.clip(RoundedCornerShape(3.dp)).clickable { st.go(f) }.padding(horizontal = 2.dp), size = 11.sp, color = c.textSecondary)
            }
            Spacer(Modifier.weight(1f))
            val free = runCatching { android.os.StatFs(st.dir.path).availableBytes }.getOrDefault(0L)
            Secondary("$count items" + if (free > 0) ", ${FileKinds.formatSize(free)} available" else "", size = 11.sp)
        }
    }
}
