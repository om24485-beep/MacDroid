package com.macdroid.core

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class FileKind { Folder, Text, Code, Image, Pdf, Audio, Video, Archive, Web, Apk, Document, Other }

object FileKinds {
    private val text = setOf("txt", "md", "markdown", "log", "csv", "tsv", "ini", "cfg", "conf", "properties", "rtf", "srt", "nfo")
    private val code = setOf("kt", "kts", "java", "c", "h", "cpp", "hpp", "cc", "py", "js", "ts", "tsx", "jsx", "json", "xml", "yaml", "yml",
        "toml", "sh", "bash", "zsh", "gradle", "swift", "go", "rs", "rb", "php", "css", "scss", "sql", "lua", "dart", "cs", "m", "mm", "pl")
    private val image = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif", "avif")
    private val audio = setOf("mp3", "m4a", "aac", "wav", "ogg", "oga", "flac", "opus", "mid", "midi", "amr")
    private val video = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v")
    private val archive = setOf("zip")
    private val web = setOf("html", "htm", "xhtml", "svg")
    private val docs = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "pages", "key", "numbers", "epub")

    fun kindOf(f: File): FileKind {
        if (f.isDirectory) return FileKind.Folder
        return when (f.extension.lowercase()) {
            in text -> FileKind.Text
            in code -> FileKind.Code
            in image -> FileKind.Image
            "pdf" -> FileKind.Pdf
            in audio -> FileKind.Audio
            in video -> FileKind.Video
            in archive -> FileKind.Archive
            in web -> FileKind.Web
            "apk" -> FileKind.Apk
            in docs -> FileKind.Document
            "" -> if (f.length() < 256 * 1024 && looksLikeText(f)) FileKind.Text else FileKind.Other
            else -> FileKind.Other
        }
    }

    fun describe(f: File): String = when (kindOf(f)) {
        FileKind.Folder -> "Folder"
        FileKind.Text -> "Plain Text"
        FileKind.Code -> "${f.extension.uppercase()} Source"
        FileKind.Image -> "${f.extension.uppercase()} Image"
        FileKind.Pdf -> "PDF Document"
        FileKind.Audio -> "${f.extension.uppercase()} Audio"
        FileKind.Video -> "${f.extension.uppercase()} Movie"
        FileKind.Archive -> "ZIP Archive"
        FileKind.Web -> "HTML Document"
        FileKind.Apk -> "Android Package"
        FileKind.Document -> "${f.extension.uppercase()} Document"
        FileKind.Other -> if (f.extension.isEmpty()) "Document" else "${f.extension.uppercase()} File"
    }

    fun mimeOf(f: File): String {
        val ext = f.extension.lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (kindOf(f)) {
            FileKind.Text, FileKind.Code -> "text/plain"
            FileKind.Image -> "image/*"
            FileKind.Audio -> "audio/*"
            FileKind.Video -> "video/*"
            FileKind.Apk -> "application/vnd.android.package-archive"
            else -> "*/*"
        }
    }

    private fun looksLikeText(f: File): Boolean = try {
        val buf = ByteArray(512)
        val n = FileInputStream(f).use { it.read(buf) }
        n <= 0 || (0 until n).none { buf[it].toInt() == 0 }
    } catch (_: Exception) { false }

    fun formatSize(bytes: Long): String {
        if (bytes < 1000) return "$bytes bytes"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var v = bytes / 1000.0
        var i = 0
        while (v >= 1000 && i < units.lastIndex) { v /= 1000; i++ }
        return if (v >= 100) "%.0f %s".format(v, units[i]) else "%.1f %s".format(v, units[i])
    }
}

/**
 * The user's Home and standard folders, plus the Trash.
 *
 * With "All files access" granted, Home is the shared storage root and the standard
 * folders are the real Android ones (Download, Pictures…). Without it, MacDroid keeps
 * a private Home inside its own storage so everything still works.
 */
class FileSystem(private val context: Context) {
    /** Bumped whenever MacDroid changes files, so open views refresh. */
    var revision by mutableIntStateOf(0)
        private set

    fun touch() { revision++ }

    val hasFullAccess: Boolean
        get() = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
            else -> context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }

    val privateHome: File get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "Home")

    val home: File
        get() = if (hasFullAccess) Environment.getExternalStorageDirectory() else privateHome

    val desktop get() = ensure(File(home, "Desktop"))
    val documents get() = ensure(File(home, "Documents"))
    val downloads get() = ensure(File(home, if (hasFullAccess) Environment.DIRECTORY_DOWNLOADS else "Downloads"))
    val pictures get() = ensure(File(home, Environment.DIRECTORY_PICTURES))
    val music get() = ensure(File(home, Environment.DIRECTORY_MUSIC))
    val movies get() = ensure(File(home, Environment.DIRECTORY_MOVIES))
    val trash: File get() = ensure(File(context.getExternalFilesDir(null) ?: context.filesDir, ".Trash"))
    private val trashIndex: File get() = File(context.filesDir, "trash_index.json")

    fun ensure(f: File): File { if (!f.exists()) f.mkdirs(); return f }

    init {
        // Seed the private Home with a welcome document on first launch.
        try {
            val docs = ensure(File(privateHome, "Documents"))
            ensure(File(privateHome, "Desktop"))
            ensure(File(privateHome, "Downloads"))
            ensure(File(privateHome, Environment.DIRECTORY_PICTURES))
            ensure(File(privateHome, Environment.DIRECTORY_MUSIC))
            ensure(File(privateHome, Environment.DIRECTORY_MOVIES))
            val welcome = File(docs, "Welcome to MacDroid.txt")
            if (!welcome.exists()) welcome.writeText(WELCOME)
        } catch (_: Exception) { }
    }

    fun list(dir: File, showHidden: Boolean): List<File> {
        val items = dir.listFiles()?.toList() ?: emptyList()
        return items.filter { showHidden || !it.name.startsWith(".") }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
    }

    fun uniqueName(dir: File, base: String): File {
        var f = File(dir, base)
        if (!f.exists()) return f
        val dot = base.lastIndexOf('.').takeIf { it > 0 }
        val stem = if (dot != null) base.substring(0, dot) else base
        val ext = if (dot != null) base.substring(dot) else ""
        var i = 2
        while (f.exists()) { f = File(dir, "$stem $i$ext"); i++ }
        return f
    }

    fun newFolder(dir: File, name: String = "untitled folder"): File {
        val f = uniqueName(dir, name)
        if (!f.mkdirs()) throw IllegalStateException("Couldn’t create “${f.name}”.")
        touch(); return f
    }

    fun newTextFile(dir: File, name: String = "untitled.txt"): File {
        val f = uniqueName(dir, name)
        f.writeText("")
        touch(); return f
    }

    fun rename(f: File, newName: String): File {
        require(newName.isNotBlank() && !newName.contains('/')) { "That name isn’t valid." }
        val target = File(f.parentFile, newName)
        if (target.exists()) throw IllegalStateException("The name “$newName” is already taken.")
        if (!f.renameTo(target)) throw IllegalStateException("Couldn’t rename “${f.name}”.")
        touch(); return target
    }

    fun copy(src: File, destDir: File): File {
        val target = uniqueName(destDir, src.name)
        if (src.isDirectory && isInside(destDir, src)) {
            throw IllegalStateException("Can’t copy a folder into itself.")
        }
        src.copyRecursively(target, overwrite = false)
        touch(); return target
    }

    fun duplicate(src: File): File {
        val base = if (src.isDirectory) "${src.name} copy" else {
            val ext = src.extension
            if (ext.isEmpty()) "${src.name} copy" else "${src.nameWithoutExtension} copy.$ext"
        }
        val target = uniqueName(src.parentFile!!, base)
        src.copyRecursively(target)
        touch(); return target
    }

    /** True if [dir] is [parent] itself or somewhere below it. */
    fun isInside(dir: File, parent: File): Boolean {
        val d = dir.canonicalPath; val p = parent.canonicalPath
        return d == p || d.startsWith(p + File.separator)
    }

    fun move(src: File, destDir: File): File {
        val target = uniqueName(destDir, src.name)
        if (src.isDirectory && isInside(destDir, src)) {
            throw IllegalStateException("Can’t move a folder into itself.")
        }
        if (!src.renameTo(target)) {
            src.copyRecursively(target)
            src.deleteRecursively()
        }
        touch(); return target
    }

    // ---------------------------------------------------------------- Trash

    private fun readIndex(): JSONObject = try {
        if (trashIndex.exists()) JSONObject(trashIndex.readText()) else JSONObject()
    } catch (_: Exception) { JSONObject() }

    private fun writeIndex(o: JSONObject) { trashIndex.writeText(o.toString()) }

    fun moveToTrash(f: File) {
        val idx = readIndex()
        val moved = move(f, trash)
        idx.put(moved.name, f.absolutePath)
        writeIndex(idx)
        touch()
    }

    fun trashItems(): List<File> = list(trash, showHidden = false)

    fun originalPath(trashed: File): String? = readIndex().optString(trashed.name).takeIf { it.isNotEmpty() }

    fun putBack(trashed: File): File {
        val idx = readIndex()
        val original = idx.optString(trashed.name).takeIf { it.isNotEmpty() }?.let { File(it) }
        val dest = original?.parentFile?.takeIf { it.exists() || it.mkdirs() } ?: desktop
        val restored = move(trashed, dest)
        if (original != null && restored.name != original.name && !original.exists()) restored.renameTo(original)
        idx.remove(trashed.name)
        writeIndex(idx)
        touch()
        return restored
    }

    fun emptyTrash() {
        trash.listFiles()?.forEach { it.deleteRecursively() }
        writeIndex(JSONObject())
        touch()
    }

    fun deleteNow(f: File) {
        f.deleteRecursively()
        val idx = readIndex(); idx.remove(f.name); writeIndex(idx)
        touch()
    }

    val trashIsEmpty: Boolean get() = trash.listFiles().isNullOrEmpty()

    // ---------------------------------------------------------------- Archives

    fun zip(items: List<File>): File {
        require(items.isNotEmpty())
        val dir = items.first().parentFile!!
        val name = if (items.size == 1) "${items.first().name}.zip" else "Archive.zip"
        val target = uniqueName(dir, name)
        ZipOutputStream(FileOutputStream(target)).use { zos ->
            for (item in items) {
                item.walkTopDown().forEach { f ->
                    val rel = f.relativeTo(dir).path.replace(File.separatorChar, '/')
                    if (f.isDirectory) {
                        zos.putNextEntry(ZipEntry("$rel/")); zos.closeEntry()
                    } else {
                        zos.putNextEntry(ZipEntry(rel))
                        FileInputStream(f).use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
        }
        touch(); return target
    }

    fun unzip(archive: File): File {
        val base = archive.parentFile!!
        val outDir = uniqueName(base, archive.nameWithoutExtension)
        outDir.mkdirs()
        val canonicalOut = outDir.canonicalPath + File.separator
        ZipInputStream(FileInputStream(archive)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val out = File(outDir, e.name)
                // Guard against "zip slip" path traversal.
                if (!out.canonicalPath.startsWith(canonicalOut) && out.canonicalPath != outDir.canonicalPath) {
                    throw SecurityException("Archive entry “${e.name}” points outside the destination.")
                }
                if (e.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                }
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        touch(); return outDir
    }

    fun folderSize(f: File, limit: Int = 20000): Long {
        var total = 0L; var n = 0
        for (x in f.walkTopDown()) { if (x.isFile) total += x.length(); if (++n > limit) break }
        return total
    }

    data class VolumeInfo(val name: String, val path: File, val total: Long, val free: Long)

    fun volumes(): List<VolumeInfo> {
        val out = mutableListOf<VolumeInfo>()
        val internal = Environment.getExternalStorageDirectory()
        runCatching { val s = StatFs(internal.path); out += VolumeInfo("Internal Storage", internal, s.totalBytes, s.availableBytes) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sm = context.getSystemService(android.os.storage.StorageManager::class.java)
            sm?.storageVolumes?.forEach { v ->
                val dir = v.directory ?: return@forEach
                if (v.isPrimary) return@forEach
                runCatching { val s = StatFs(dir.path); out += VolumeInfo(v.getDescription(context), dir, s.totalBytes, s.availableBytes) }
            }
        }
        return out
    }

    companion object {
        val WELCOME = """
            Welcome to MacDroid
            ===================

            MacDroid turns your Android phone into a desktop computer with a
            macOS-style interface: a menu bar, a Dock, windows you can move,
            resize, minimize and tile, multiple desktops, and a set of built-in apps.

            Tips
            ----
            • Plug in a USB-C to HDMI adapter (or cast to a wireless display) and the
              desktop moves to the big screen. Your phone becomes the trackpad.
            • ⌘ Space opens Search, ⌘ Tab switches apps, ⌃ ↑ shows Mission Control.
            • Right-click (two-finger tap on the trackpad) anywhere for more options.
            • Grant "All files access" in System Settings ▸ Privacy to browse your
              whole phone storage in Files.
            • Make MacDroid your Home app in System Settings ▸ Desktop & Dock to use it
              as your launcher.

            Enjoy!
        """.trimIndent()
    }
}

/** Tiny JSON-file store for app data (notes, events…). */
class JsonStore(private val context: Context) {
    private fun file(name: String) = File(context.filesDir, "$name.json")

    fun readArray(name: String): JSONArray = try {
        val f = file(name); if (f.exists()) JSONArray(f.readText()) else JSONArray()
    } catch (_: Exception) { JSONArray() }

    fun writeArray(name: String, arr: JSONArray) {
        val f = file(name)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(f)) { f.writeText(arr.toString()); tmp.delete() }
    }
}

/** Files copied or cut in Files or on the desktop, waiting to be pasted. */
object FileClipboard {
    var files by androidx.compose.runtime.mutableStateOf<List<File>>(emptyList())
    var cut by androidx.compose.runtime.mutableStateOf(false)

    fun paste(into: File) {
        val fs = Mac.files
        val errors = mutableListOf<String>()
        files.forEach { f ->
            try { if (cut) fs.move(f, into) else fs.copy(f, into) } catch (e: Exception) { errors += "${f.name}: ${e.message}" }
        }
        if (cut) { files = emptyList(); cut = false }
        if (errors.isNotEmpty()) Mac.desktop.alert("Some items couldn’t be pasted", errors.joinToString("\n"))
    }
}
