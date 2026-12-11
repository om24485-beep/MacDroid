package com.macdroid.ui.desktop

import com.macdroid.core.FileClipboard
import com.macdroid.core.FileKind
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuEntry
import com.macdroid.core.MenuItem
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

private val io = Executors.newSingleThreadExecutor()

/** Runs a file operation off the main thread and reports failures as an alert. */
fun fileOp(label: String, block: () -> Unit) {
    io.execute {
        try { block() } catch (e: Exception) {
            Mac.main.post { Mac.desktop.alert("The operation “$label” couldn’t be completed.", e.message ?: e.javaClass.simpleName) }
        }
        Mac.main.post { Mac.files.touch() }
    }
}

fun showInfo(f: File) {
    val size = if (f.isDirectory) "${FileKinds.formatSize(Mac.files.folderSize(f))} (${f.listFiles()?.size ?: 0} items)" else FileKinds.formatSize(f.length())
    Mac.desktop.alert(
        f.name,
        "Kind: ${FileKinds.describe(f)}\nSize: $size\nWhere: ${f.parent}\nModified: ${DateFormat.getDateTimeInstance().format(Date(f.lastModified()))}" +
            "\nPermissions: ${if (f.canRead()) "Read" else ""}${if (f.canWrite()) " & Write" else " only"}",
    )
}

fun renameFlow(f: File, onDone: (File) -> Unit = {}) {
    Mac.desktop.prompt("Rename “${f.name}”", initial = f.name, ok = "Rename") { name ->
        if (name.isBlank() || name == f.name) return@prompt
        try { onDone(Mac.files.rename(f, name.trim())) } catch (e: Exception) { Mac.desktop.alert("Couldn’t rename", e.message ?: "") }
    }
}

fun trashFlow(files: List<File>) {
    fileOp("Move to Trash") { files.forEach { Mac.files.moveToTrash(it) } }
}

fun setAsWallpaper(f: File) {
    fileOp("Set Desktop Picture") {
        f.copyTo(customWallpaperFile(), overwrite = true)
        Mac.main.post { Mac.settings.wallpaper = "custom"; Mac.desktop.wallpaperVersion++ }
    }
}

fun fileMenu(files: List<File>, onOpen: (File) -> Unit = { Mac.desktop.openFile(it) }): List<MenuEntry> {
    val d = Mac.desktop
    if (files.isEmpty()) return emptyList()
    val f = files.first()
    val trash = Mac.files.trash.absolutePath
    val inTrash = f.parentFile?.absolutePath == trash
    val many = files.size > 1
    val out = mutableListOf<MenuEntry>()
    out += MenuItem(if (many) "Open ${files.size} Items" else "Open") { files.forEach(onOpen) }
    if (!many && f.isFile) {
        out += MenuItem("Open With", submenu = listOf(
            MenuItem("Text Editor") { d.open("textedit", mapOf("path" to f.absolutePath)) },
            MenuItem("Preview", enabled = FileKinds.kindOf(f) in setOf(FileKind.Image, FileKind.Pdf)) { d.open("preview", mapOf("path" to f.absolutePath)) },
            MenuItem("Browser") { d.open("browser", mapOf("url" to "file://${f.absolutePath}")) },
            MenuItem("Music", enabled = FileKinds.kindOf(f) == FileKind.Audio) { Mac.music.playFile(f); d.launch("music") },
            MenuDivider,
            MenuItem("Android App…") { Mac.androidApps.openWithAndroid(f) },
        ))
    }
    out += MenuDivider
    if (inTrash) {
        out += MenuItem("Put Back") { fileOp("Put Back") { files.forEach { Mac.files.putBack(it) } } }
        out += MenuItem("Delete Immediately…", destructive = true) {
            d.confirm("Are you sure you want to delete ${if (many) "these ${files.size} items" else "“${f.name}”"} immediately?", "You can’t undo this action.", "Delete", destructive = true) {
                fileOp("Delete") { files.forEach { Mac.files.deleteNow(it) } }
            }
        }
    } else {
        out += MenuItem("Move to Trash", hint = "⌘⌫") { trashFlow(files) }
    }
    out += MenuDivider
    out += MenuItem("Get Info", hint = "⌘I", enabled = !many) { showInfo(f) }
    out += MenuItem("Rename…", enabled = !many && !inTrash) { renameFlow(f) }
    out += MenuItem(if (many) "Compress ${files.size} Items" else "Compress “${f.name}”", enabled = !inTrash) {
        fileOp("Compress") { Mac.files.zip(files) }
    }
    if (!many && f.extension.equals("zip", true)) out += MenuItem("Expand Archive") { fileOp("Expand") { Mac.files.unzip(f) } }
    out += MenuItem("Duplicate", hint = "⌘D", enabled = !inTrash) { fileOp("Duplicate") { files.forEach { Mac.files.duplicate(it) } } }
    out += MenuDivider
    out += MenuItem("Copy", hint = "⌘C") { FileClipboard.files = files; FileClipboard.cut = false }
    out += MenuItem("Cut", hint = "⌘X", enabled = !inTrash) { FileClipboard.files = files; FileClipboard.cut = true }
    if (!many && f.isFile) out += MenuItem("Share…") { Mac.androidApps.share(f) }
    if (!many && FileKinds.kindOf(f) == FileKind.Image) out += MenuItem("Set Desktop Picture") { setAsWallpaper(f) }
    if (!many && f.isDirectory) out += MenuItem("Open in Terminal") { d.open("terminal", mapOf("cwd" to f.absolutePath)) }
    return out
}

fun folderMenu(dir: File, extra: List<MenuEntry> = emptyList()): List<MenuEntry> {
    val d = Mac.desktop
    val clip = FileClipboard.files
    return listOf(
        MenuItem("New Folder", hint = "⇧⌘N") {
            d.prompt("New Folder", initial = "untitled folder", ok = "Create") { name ->
                try { Mac.files.newFolder(dir, name.ifBlank { "untitled folder" }) } catch (e: Exception) { d.alert("Couldn’t create folder", e.message ?: "") }
            }
        },
        MenuItem("New Text Document") {
            try { val f = Mac.files.newTextFile(dir); d.open("textedit", mapOf("path" to f.absolutePath)) } catch (e: Exception) { d.alert("Couldn’t create file", e.message ?: "") }
        },
        MenuDivider,
        MenuItem(if (clip.size == 1) "Paste Item" else "Paste ${clip.size} Items", hint = "⌘V", enabled = clip.isNotEmpty()) {
            fileOp("Paste") { FileClipboard.paste(dir) }
        },
        MenuDivider,
        MenuItem("Get Info") { showInfo(dir) },
        MenuItem("Open in Terminal") { d.open("terminal", mapOf("cwd" to dir.absolutePath)) },
    ) + extra
}
