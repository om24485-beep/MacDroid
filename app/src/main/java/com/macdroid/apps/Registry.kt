package com.macdroid.apps

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.AppRegistry
import com.macdroid.core.BuiltinApp
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.TitlebarStyle
import com.macdroid.core.WindowState
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.icons.BuiltinIcon

fun registerBuiltinApps() {
    val r = AppRegistry
    r.register(BuiltinApp("finder", "Files", 900f, 560f, 480f, 300f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("finder", "files", "folders", "documents", "explorer", "storage"), menus = { finderMenus(it) }) { FinderApp(it) })
    r.register(BuiltinApp("launchpad", "Launchpad", keywords = listOf("apps", "launcher", "all apps"), launcher = { Mac.desktop.launchpadOpen = true }))
    r.register(BuiltinApp("browser", "Browser", 1100f, 700f, 420f, 300f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("web", "internet", "safari", "chrome", "www", "website"), menus = { browserMenus(it) }) { BrowserApp(it) })
    r.register(BuiltinApp("notes", "Notes", 820f, 540f, 420f, 280f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("notes", "memo", "write", "checklist"), menus = { notesMenus(it) }) { NotesApp(it) })
    r.register(BuiltinApp("calendar", "Calendar", 920f, 620f, 560f, 380f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("calendar", "events", "schedule", "date"), menus = { calendarMenus(it) }) { CalendarApp(it) })
    r.register(BuiltinApp("photos", "Photos", 980f, 640f, 480f, 320f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("photos", "pictures", "gallery", "images", "videos", "camera"), menus = { photosMenus(it) }) { PhotosApp(it) })
    r.register(BuiltinApp("music", "Music", 940f, 600f, 560f, 340f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("music", "songs", "audio", "player", "itunes"), menus = { musicMenus(it) }) { MusicApp(it) })
    r.register(BuiltinApp("terminal", "Terminal", 720f, 440f, 360f, 200f,
        keywords = listOf("terminal", "shell", "command line", "console", "bash"), menus = { terminalMenus(it) }) { TerminalApp(it) })
    r.register(BuiltinApp("textedit", "Text Editor", 760f, 560f, 340f, 220f,
        keywords = listOf("text", "editor", "textedit", "notepad", "code", "write"), menus = { textEditMenus(it) }) { TextEditApp(it) })
    r.register(BuiltinApp("calculator", "Calculator", 260f, 410f, 240f, 380f, resizable = true,
        keywords = listOf("calculator", "math", "calc", "numbers"), menus = { calculatorMenus(it) }) { CalculatorApp(it) })
    r.register(BuiltinApp("activity", "Activity Monitor", 820f, 560f, 560f, 380f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("activity", "task manager", "cpu", "memory", "processes", "performance"), menus = { activityMenus(it) }) { ActivityMonitorApp(it) })
    r.register(BuiltinApp("settings", "System Settings", 820f, 600f, 640f, 400f, singleWindow = true,
        keywords = listOf("settings", "preferences", "system preferences", "control panel", "options"), menus = { emptyList() }) { SystemSettingsApp(it) })
    r.register(BuiltinApp("clock", "Clock", 560f, 500f, 380f, 380f,
        keywords = listOf("clock", "alarm", "timer", "stopwatch", "world clock", "time")) { ClockApp(it) })
    r.register(BuiltinApp("preview", "Preview", 820f, 620f, 360f, 260f, titlebar = TitlebarStyle.Unified,
        keywords = listOf("preview", "pdf", "image viewer", "viewer"), menus = { previewMenus(it) }) { PreviewApp(it) })
    r.register(BuiltinApp("trash", "Trash", keywords = listOf("trash", "bin", "deleted", "recycle"),
        launcher = { Mac.desktop.open("finder", mapOf("path" to Mac.files.trash.absolutePath)) }))
    r.register(BuiltinApp("androidapps", "Android Apps", keywords = listOf("android", "apps", "play store"),
        launcher = { Mac.desktop.launchpadOpen = true }))
    r.register(BuiltinApp("about", "About This Device", 300f, 420f, 300f, 420f, singleWindow = true, resizable = false) { AboutApp(it) })
}

@Composable
fun AboutApp(@Suppress("UNUSED_PARAMETER") w: WindowState) {
    val st = Mac.status
    val mem = remember { st.memory() }
    val storage = remember { st.storage() }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BuiltinIcon("about", Modifier.size(86.dp))
        Spacer(Modifier.height(10.dp))
        T("MacDroid", size = 22.sp, weight = FontWeight.Bold)
        Secondary("Version ${appVersion()}")
        Spacer(Modifier.height(14.dp))
        listOf(
            "Device" to st.deviceName,
            "Chip" to st.chipName,
            "Cores" to st.cpuCores.toString(),
            "Memory" to FileKinds.formatSize(mem.total),
            "Storage" to "${FileKinds.formatSize(storage.free)} free",
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Display" to (Mac.displays.externalDisplay?.let { Mac.displays.describe(it) } ?: "Built-in"),
        ).forEach { (k, v) ->
            Row(Modifier.padding(vertical = 1.dp)) {
                T(k, Modifier.width(80.dp), weight = FontWeight.Medium, style = androidx.compose.material3.LocalTextStyle.current.copy(textAlign = TextAlign.End))
                Spacer(Modifier.width(10.dp))
                Secondary(v, Modifier.width(160.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacButton("More Info…") { Mac.desktop.open("settings", mapOf("section" to "general")) }
            MacButton("Phone Info…") { Mac.androidApps.openSettings(android.provider.Settings.ACTION_DEVICE_INFO_SETTINGS, "About phone") }
        }
        Spacer(Modifier.height(8.dp))
        Secondary("A desktop environment for Android.", size = 10.sp)
    }
}
