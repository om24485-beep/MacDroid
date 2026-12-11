package com.macdroid.apps

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.Perms
import com.macdroid.core.WindowState
import com.macdroid.ui.components.GroupBox
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.MacSlider
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.MacToggle
import com.macdroid.ui.components.PopupButton
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.Segmented
import com.macdroid.ui.components.SettingRow
import com.macdroid.ui.components.T
import com.macdroid.ui.components.VDivider
import com.macdroid.ui.components.scrollbar
import com.macdroid.ui.desktop.WallpaperView
import com.macdroid.ui.desktop.Wallpapers
import com.macdroid.ui.desktop.customWallpaperFile
import com.macdroid.ui.desktop.setAsWallpaper
import com.macdroid.ui.icons.LogoMark
import com.macdroid.ui.theme.Accents
import com.macdroid.ui.theme.MacTheme
import com.macdroid.ui.theme.isDarkAppearance
import java.io.File

data class SettingsSection(val id: String, val title: String, val icon: ImageVector, val tint: Color, val keywords: List<String>)

val SettingsSections = listOf(
    SettingsSection("general", "General", Icons.Rounded.Settings, Color(0xFF8E8E93), listOf("about", "storage", "launcher", "home", "reset", "software")),
    SettingsSection("appearance", "Appearance", Icons.Rounded.DarkMode, Color(0xFF1C1C1E), listOf("dark", "light", "accent", "color", "transparency", "theme")),
    SettingsSection("wallpaper", "Wallpaper", Icons.Rounded.Image, Color(0xFF32ADE6), listOf("desktop picture", "background", "wallpaper")),
    SettingsSection("dock", "Desktop & Dock", Icons.Rounded.Dock, Color(0xFF1C1C1E), listOf("dock", "magnification", "minimize", "desktop icons", "hide")),
    SettingsSection("displays", "Displays", Icons.Rounded.Monitor, Color(0xFF0A84FF), listOf("external", "monitor", "hdmi", "resolution", "scaling", "looks like", "trackpad", "desktop mode")),
    SettingsSection("menubar", "Control Center", Icons.Rounded.Menu, Color(0xFF8E8E93), listOf("menu bar", "clock", "battery percentage", "24-hour")),
    SettingsSection("notifications", "Notifications", Icons.Rounded.Notifications, Color(0xFFFF453A), listOf("banners", "do not disturb", "focus")),
    SettingsSection("sound", "Sound", Icons.Rounded.VolumeUp, Color(0xFFFF375F), listOf("volume", "audio", "output")),
    SettingsSection("network", "Network", Icons.Rounded.Wifi, Color(0xFF0A84FF), listOf("wifi", "wi-fi", "ethernet", "cellular", "internet")),
    SettingsSection("bluetooth", "Bluetooth", Icons.Rounded.Bluetooth, Color(0xFF0A84FF), listOf("bluetooth", "mouse", "keyboard", "headphones")),
    SettingsSection("battery", "Battery", Icons.Rounded.BatteryFull, Color(0xFF30D158), listOf("energy", "power", "charging", "battery saver")),
    SettingsSection("keyboard", "Keyboard", Icons.Rounded.Keyboard, Color(0xFF8E8E93), listOf("shortcuts", "command", "control", "modifier", "keys")),
    SettingsSection("trackpad", "Trackpad & Mouse", Icons.Rounded.TouchApp, Color(0xFF8E8E93), listOf("pointer", "tracking speed", "scrolling", "natural", "tap to click", "gestures")),
    SettingsSection("users", "Users & Login", Icons.Rounded.AccountCircle, Color(0xFF0A84FF), listOf("password", "lock", "login", "name", "account", "boot")),
    SettingsSection("privacy", "Privacy & Security", Icons.Rounded.PrivacyTip, Color(0xFF0A84FF), listOf("permissions", "files", "photos", "access", "overlay")),
    SettingsSection("internet", "Internet & Search", Icons.Rounded.Language, Color(0xFF30B0C7), listOf("browser", "search engine", "homepage", "desktop site")),
)

class SettingsUi(initial: String?) {
    var section by mutableStateOf(initial ?: "general")
    var query by mutableStateOf("")
}

@Composable
fun SystemSettingsApp(w: WindowState) {
    val ui = w.state("settings") { SettingsUi(w.args["section"]) }
    val c = MacTheme.colors
    LaunchedEffect(w.args) { w.args["section"]?.let { ui.section = it } }
    val title = SettingsSections.firstOrNull { it.id == ui.section }?.title ?: "General"
    LaunchedEffect(title) { w.title = title }
    Row(Modifier.fillMaxSize()) {
        val ls = rememberLazyListState()
        LazyColumn(Modifier.width(220.dp).fillMaxHeight().background(c.sidebar).padding(horizontal = 10.dp).scrollbar(ls), ls) {
            item { Spacer(Modifier.height(10.dp)) }
            item {
                MacTextField(ui.query, { ui.query = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp), placeholder = "Search", leading = Icons.Rounded.Search, rounded = true)
            }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { ui.section = "users" }.padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(36)
                    Spacer(Modifier.width(8.dp))
                    Column { T(Mac.settings.userName, weight = FontWeight.SemiBold); Secondary("MacDroid Account", size = 11.sp) }
                }
                Spacer(Modifier.height(6.dp))
            }
            val q = ui.query.trim().lowercase()
            items(SettingsSections.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.keywords.any { k -> k.contains(q) } }, key = { it.id }) { s ->
                val sel = s.id == ui.section
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 1.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (sel) c.accent else Color.Transparent)
                        .clickable { ui.section = s.id }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(s.tint), contentAlignment = Alignment.Center) {
                        Icon(s.icon, null, Modifier.size(15.dp), tint = Color.White)
                    }
                    Spacer(Modifier.width(8.dp))
                    T(s.title, color = if (sel) Color.White else Color.Unspecified)
                }
            }
        }
        VDivider()
        val scroll = rememberScrollState()
        LaunchedEffect(ui.section) { scroll.scrollTo(0) }
        Column(Modifier.weight(1f).fillMaxHeight().background(c.window)) {
            Box(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterStart) {
                T(title, size = 15.sp, weight = FontWeight.Bold)
            }
            Column(
                Modifier.fillMaxSize().scrollbar(scroll).verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (ui.section) {
                    "general" -> GeneralPane()
                    "appearance" -> AppearancePane()
                    "wallpaper" -> WallpaperPane()
                    "dock" -> DockPane()
                    "displays" -> DisplaysPane()
                    "menubar" -> MenuBarPane()
                    "notifications" -> NotificationsPane()
                    "sound" -> SoundPane()
                    "network" -> NetworkPane()
                    "bluetooth" -> BluetoothPane()
                    "battery" -> BatteryPane()
                    "keyboard" -> KeyboardPane()
                    "trackpad" -> TrackpadPane()
                    "users" -> UsersPane()
                    "privacy" -> PrivacyPane()
                    "internet" -> InternetPane()
                }
            }
        }
    }
}

@Composable
fun Avatar(sizeDp: Int) {
    val name = Mac.settings.userName
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF8E8E93), Color(0xFF636366)))),
        contentAlignment = Alignment.Center,
    ) {
        T(name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "M" }, color = Color.White, size = (sizeDp * 0.4f).sp, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun Header(text: String) = T(text, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))

@Composable
private fun Toggle(label: String, value: Boolean, sub: String? = null, divider: Boolean = true, set: (Boolean) -> Unit) =
    SettingRow(label, sub = sub, divider = divider) { MacToggle(value) { set(it) } }

@Composable
private fun Note(text: String) = Secondary(text, Modifier.padding(horizontal = 4.dp), maxLines = 8, size = 11.sp)

// ---------------------------------------------------------------- panes

@Composable
private fun GeneralPane() {
    val st = Mac.status
    GroupBox {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LogoMark(MacTheme.colors.accent, Modifier.size(64.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                T("MacDroid", size = 22.sp, weight = FontWeight.Bold)
                Secondary("Version ${appVersion()} · Desktop environment for Android")
                Secondary("${st.deviceName} · Android ${Build.VERSION.RELEASE}")
            }
        }
    }
    GroupBox {
        SettingRow("About This Device") { MacButton("Open") { Mac.desktop.launch("about") } }
        val storage = remember { Mac.status.storage() }
        SettingRow("Storage", sub = "${FileKinds.formatSize(storage.free)} available of ${FileKinds.formatSize(storage.total)}") {
            MacButton("Manage…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_INTERNAL_STORAGE_SETTINGS, "Storage") }
        }
        SettingRow("Date & Time") { MacButton("Open…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_DATE_SETTINGS, "Date & Time") } }
        SettingRow("Language & Region", divider = false) { MacButton("Open…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_LOCALE_SETTINGS, "Language") } }
    }
    Header("Home Screen")
    GroupBox {
        val isDefault = Mac.androidApps.isDefaultLauncher()
        SettingRow(
            "Use MacDroid as Home app",
            sub = if (isDefault) "MacDroid opens when you press Home." else "Make the desktop your phone’s home screen. You can switch back at any time.",
            divider = false,
        ) {
            MacButton(if (isDefault) "Change…" else "Set as Default…", primary = !isDefault) {
                Mac.androidApps.openSettings(AndroidSettings.ACTION_HOME_SETTINGS, "Default Home app")
            }
        }
    }
    Header("Reset")
    GroupBox {
        SettingRow("Reset all settings", sub = "Restores defaults for MacDroid. Your files and notes are kept.", divider = false) {
            MacButton("Reset…", destructive = true) {
                Mac.desktop.confirm("Reset all settings?", "Appearance, Dock, displays, keyboard and login settings return to their defaults.", "Reset", destructive = true) {
                    Mac.settings.resetAll(); Mac.desktop.wallpaperVersion++
                }
            }
        }
    }
}

fun appVersion(): String = runCatching {
    Mac.app.packageManager.getPackageInfo(Mac.app.packageName, 0).versionName ?: "1.0"
}.getOrDefault("1.0")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePane() {
    val s = Mac.settings
    val c = MacTheme.colors
    GroupBox {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("auto" to "Auto", "light" to "Light", "dark" to "Dark").forEach { (id, label) ->
                Column(Modifier.clickable { s.appearance = id }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(96.dp, 62.dp).clip(RoundedCornerShape(8.dp))
                            .border(if (s.appearance == id) 3.dp else 0.5.dp, if (s.appearance == id) c.accent else c.separator, RoundedCornerShape(8.dp)),
                    ) {
                        when (id) {
                            "light" -> WallpaperView(Modifier, dark = false)
                            "dark" -> WallpaperView(Modifier, dark = true)
                            else -> Row(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f).fillMaxHeight()) { WallpaperView(Modifier, dark = false) }
                                Box(Modifier.weight(1f).fillMaxHeight()) { WallpaperView(Modifier, dark = true) }
                            }
                        }
                        Box(
                            Modifier.align(Alignment.Center).size(50.dp, 30.dp).clip(RoundedCornerShape(4.dp))
                                .background(if (id == "dark") Color(0xFF2C2C2E) else Color(0xFFF2F2F2)),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    T(label, size = 12.sp)
                }
            }
        }
        Note("  Auto follows your phone’s dark theme setting.")
        Spacer(Modifier.height(10.dp))
    }
    GroupBox {
        SettingRow("Accent color") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Accents.forEachIndexed { i, a ->
                    Box(
                        Modifier.size(18.dp).clip(CircleShape).background(a.color).clickable { s.accent = i },
                        contentAlignment = Alignment.Center,
                    ) { if (s.accent == i) Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White)) }
                }
            }
        }
        Toggle("Reduce transparency", s.reduceTransparency, divider = false) { s.reduceTransparency = it }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WallpaperPane() {
    val s = Mac.settings
    val c = MacTheme.colors
    val dark = isDarkAppearance()
    GroupBox {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(160.dp, 100.dp).clip(RoundedCornerShape(8.dp))) { WallpaperView(Modifier, dark) }
            Spacer(Modifier.width(14.dp))
            Column {
                T(if (s.wallpaper == "custom") "Custom picture" else Wallpapers.firstOrNull { it.id == s.wallpaper }?.name ?: "", weight = FontWeight.SemiBold, size = 15.sp)
                Secondary("Dynamic: follows Light and Dark appearance")
            }
        }
    }
    Header("Desktop Pictures")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Wallpapers.forEach { p ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(120.dp, 76.dp).clip(RoundedCornerShape(8.dp))
                        .border(if (s.wallpaper == p.id) 3.dp else 0.dp, if (s.wallpaper == p.id) c.accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { s.wallpaper = p.id; Mac.desktop.wallpaperVersion++ },
                ) { WallpaperView(Modifier, dark, p.id) }
                Secondary(p.name, size = 11.sp)
            }
        }
        if (customWallpaperFile().exists()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(120.dp, 76.dp).clip(RoundedCornerShape(8.dp))
                        .border(if (s.wallpaper == "custom") 3.dp else 0.dp, if (s.wallpaper == "custom") c.accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { s.wallpaper = "custom"; Mac.desktop.wallpaperVersion++ },
                ) { WallpaperView(Modifier, dark, "custom") }
                Secondary("Custom", size = 11.sp)
            }
        }
    }
    Header("Your Photos")
    val granted = Perms.has(Perms.images)
    if (!granted) {
        GroupBox {
            SettingRow("Use one of your photos", sub = "Allow photo access to pick a desktop picture. You can also right-click any image in Files.", divider = false) {
                MacButton("Allow Access") { Perms.request(Perms.images) }
            }
        }
    } else {
        LaunchedEffect(Unit) { if (!PhotoLibrary.loaded) PhotoLibrary.load() }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PhotoLibrary.items.filter { !it.video && it.path != null }.take(24).forEach { m ->
                val bmp by produceState(UriImages.cached(m.uri, 256), m.uri) { if (value == null) value = UriImages.load(m.uri, 256) }
                Box(
                    Modifier.size(90.dp, 60.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x22808080))
                        .clickable { setAsWallpaper(File(m.path!!)) },
                ) {
                    bmp?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
            }
        }
    }
}

@Composable
private fun DockPane() {
    val s = Mac.settings
    GroupBox {
        SettingRow("Size") { MacSlider(s.dockSize, { s.dockSize = it }, Modifier.width(200.dp), range = 32f..80f) }
        Toggle("Magnification", s.dockMagnification) { s.dockMagnification = it }
        SettingRow("Magnified size") { MacSlider(s.dockMagnifiedSize, { s.dockMagnifiedSize = it }, Modifier.width(200.dp), range = 50f..128f) }
        SettingRow("Position on screen") {
            Segmented(listOf("Left", "Bottom", "Right"), listOf("left", "bottom", "right").indexOf(s.dockPosition).coerceAtLeast(0)) {
                s.dockPosition = listOf("left", "bottom", "right")[it]
            }
        }
        SettingRow("Minimize windows using") {
            PopupButton(if (s.minimizeEffect == "genie") "Genie effect" else "Scale effect", listOf("Genie effect" to { s.minimizeEffect = "genie" }, "Scale effect" to { s.minimizeEffect = "scale" }))
        }
        Toggle("Automatically hide and show the Dock", s.dockAutoHide, divider = false) { s.dockAutoHide = it }
    }
    Header("Desktop")
    GroupBox {
        Toggle("Show items on Desktop", s.showDesktopIcons) { s.showDesktopIcons = it }
        SettingRow("Pinned apps", sub = "Drag icons in the Dock or right-click them to change what’s kept there.", divider = false) {
            MacButton("Restore Defaults") { s.dockPins = com.macdroid.core.Settings.DEFAULT_PINS }
        }
    }
    Header("Mission Control")
    GroupBox {
        SettingRow("Desktops", sub = "${Mac.desktop.spaceCount} desktop(s). Add more from Mission Control (Ctrl + ↑).", divider = false) {
            MacButton("Mission Control") { Mac.desktop.overviewOpen = true }
        }
    }
}

@Composable
private fun DisplaysPane() {
    val s = Mac.settings
    val dh = Mac.displays
    val ext = dh.externalDisplay
    GroupBox {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Monitor, null, Modifier.size(52.dp), tint = MacTheme.colors.accent)
            Spacer(Modifier.width(14.dp))
            Column {
                T(if (ext != null) ext.name else "Built-in Display", weight = FontWeight.SemiBold, size = 15.sp)
                Secondary(if (ext != null) dh.describe(ext) else "No external display connected")
                if (dh.externalSurfaceActive) Secondary("Desktop is on the external display · phone is the trackpad")
            }
        }
    }
    Header("Built-in Display")
    GroupBox {
        SettingRow("Looks like", sub = "Larger values fit more on screen; smaller values make text bigger.") {
            val opts = listOf(0, 800, 960, 1100, 1280, 1440)
            PopupButton(
                if (s.phoneLooksLike == 0) "Automatic" else "${s.phoneLooksLike} wide",
                opts.map { v -> (if (v == 0) "Automatic" else "$v wide") to { s.phoneLooksLike = v } },
            )
        }
        Toggle("Use landscape orientation", s.landscapeOnPhone, sub = "Turn off to let the desktop follow phone rotation.", divider = false) { s.landscapeOnPhone = it }
    }
    Header("External Display")
    GroupBox {
        SettingRow("When a display is connected") {
            PopupButton(
                when (s.externalMode) { "native" -> "Native desktop window"; "mirror" -> "Mirror phone"; else -> "Desktop + phone trackpad" },
                listOf(
                    "Desktop + phone trackpad" to { s.externalMode = "trackpad"; dh.preferPhone = false },
                    "Native desktop window" to { s.externalMode = "native"; dh.preferPhone = false },
                    "Mirror phone" to { s.externalMode = "mirror" },
                ),
            )
        }
        SettingRow("Looks like", sub = "Scaling of the external desktop.") {
            val opts = listOf(0, 1152, 1280, 1440, 1680, 1920, 2560)
            PopupButton(
                if (s.externalLooksLike == 0) "Automatic" else "${s.externalLooksLike} wide",
                opts.map { v -> (if (v == 0) "Automatic" else "$v wide") to { s.externalLooksLike = v } },
            )
        }
        val overlay = AndroidSettings.canDrawOverlays(Mac.app)
        SettingRow(
            "Keep desktop running in the background",
            sub = if (overlay) "The external desktop stays up even if you switch apps on your phone."
            else "Needs the “Display over other apps” permission.",
        ) {
            if (overlay) MacToggle(s.externalKeepAlive) { s.externalKeepAlive = it }
            else MacButton("Allow…") {
                Mac.androidApps.start(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${Mac.app.packageName}")), "Overlay permission")
            }
        }
        SettingRow("Show desktop on", divider = false) {
            Segmented(listOf("External display", "Phone"), if (dh.preferPhone) 1 else 0) { dh.preferPhone = it == 1 }
        }
    }
    Note(
        "Connect a USB-C to HDMI adapter or USB-C monitor (your phone must support video out), or cast wirelessly. " +
            "MacDroid then shows the full desktop on the big screen and turns your phone into a trackpad and keyboard. " +
            "Bluetooth or USB keyboards and mice work as well.",
    )
    Header("Android desktop mode (optional)")
    GroupBox {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Secondary("On devices without built-in desktop mode, enabling these developer options lets Android apps open in their own windows on the external display:", maxLines = 4)
            listOf(
                "adb shell settings put global enable_freeform_support 1",
                "adb shell settings put global force_desktop_mode_on_external_displays 1",
                "adb shell settings put global force_resizable_activities 1",
            ).forEach {
                T(it, size = 11.sp, maxLines = 2, style = androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace))
            }
            Secondary("Then reboot. MacDroid’s “Native desktop window” mode uses this too.", maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacButton("Developer Options…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "Developer options") }
                MacButton("Cast Screen…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_CAST_SETTINGS, "Cast") }
            }
        }
    }
}

@Composable
private fun MenuBarPane() {
    val s = Mac.settings
    GroupBox {
        Toggle("Show battery percentage", s.showBatteryPercent) { s.showBatteryPercent = it }
        Toggle("Show date", s.clockShowDate) { s.clockShowDate = it }
        Toggle("Use a 24-hour clock", s.clock24h) { s.clock24h = it }
        Toggle("Display the time with seconds", s.clockSeconds, divider = false) { s.clockSeconds = it }
    }
    Note("Click the switches icon at the right of the menu bar to open Control Center, and the clock to open Notification Center.")
}

@Composable
private fun NotificationsPane() {
    val n = Mac.notifications
    val st = Mac.status
    GroupBox {
        SettingRow(
            "Show phone notifications",
            sub = if (n.hasAccess(Mac.app)) "Notifications from your Android apps appear as banners and in Notification Center." else "Grant notification access so banners can appear on the desktop.",
        ) {
            if (n.hasAccess(Mac.app)) T("On", color = Color(0xFF30D158))
            else MacButton("Allow…", primary = true) { Mac.androidApps.openSettings("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS", "Notification access") }
        }
        SettingRow("Do Not Disturb", sub = if (st.hasDndAccess) null else "Needs Do Not Disturb access.") {
            if (st.hasDndAccess) MacToggle(st.dndOn) { st.setDnd(it) }
            else MacButton("Allow…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, "Do Not Disturb access") }
        }
        SettingRow("MacDroid’s own notifications", divider = false) {
            MacButton("Open…") {
                Mac.androidApps.start(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, Mac.app.packageName), "Notifications")
            }
        }
    }
}

@Composable
private fun SoundPane() {
    val st = Mac.status
    GroupBox {
        SettingRow("Output volume") {
            Icon(Icons.Rounded.VolumeUp, null, Modifier.size(14.dp), tint = MacTheme.colors.textSecondary)
            MacSlider(st.volume, { st.changeVolume(it) }, Modifier.width(220.dp))
        }
        SettingRow("Sound settings", sub = "Ringtones, alerts and output devices.", divider = false) {
            MacButton("Open…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_SOUND_SETTINGS, "Sound") }
        }
    }
}

@Composable
private fun NetworkPane() {
    val st = Mac.status
    GroupBox {
        StatusRow("Wi-Fi", st.onWifi, if (st.onWifi) "Connected" else "Not connected")
        StatusRow("Cellular", st.onCellular, if (st.onCellular) "Connected" else "Not in use")
        StatusRow("Ethernet", st.onEthernet, if (st.onEthernet) "Connected" else "Not connected")
        SettingRow("Internet", divider = false) { T(if (st.online) "Online" else "Offline", color = if (st.online) Color(0xFF30D158) else Color(0xFFFF453A)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MacButton("Wi-Fi Settings…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_WIFI_SETTINGS, "Wi-Fi") }
        MacButton("Mobile Network…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_DATA_ROAMING_SETTINGS, "Mobile network") }
        MacButton("VPN…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_VPN_SETTINGS, "VPN") }
    }
    Note("Android does not let apps change Wi-Fi networks directly, so these buttons open the matching phone settings.")
}

@Composable
private fun StatusRow(label: String, on: Boolean, text: String) {
    SettingRow(label) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) Color(0xFF30D158) else Color(0xFF8E8E93)))
        Spacer(Modifier.width(6.dp))
        Secondary(text)
    }
}

@Composable
private fun BluetoothPane() {
    val st = Mac.status
    GroupBox {
        StatusRow("Bluetooth", st.bluetoothOn, if (st.bluetoothOn) "On" else "Off")
        SettingRow("Devices", sub = "Pair keyboards, mice, trackpads and headphones.", divider = false) {
            MacButton("Open…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth") }
        }
    }
}

@Composable
private fun BatteryPane() {
    val st = Mac.status
    GroupBox {
        SettingRow("Battery level") { T("${st.batteryLevel}%", weight = FontWeight.SemiBold) }
        SettingRow("Power source") { Secondary(if (st.charging) "Power Adapter" else "Battery") }
        SettingRow("Condition") { Secondary(st.batteryHealth) }
        SettingRow("Temperature", divider = false) { Secondary("%.1f °C".format(st.batteryTempC)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MacButton("Battery Saver…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_BATTERY_SAVER_SETTINGS, "Battery saver") }
        MacButton("Battery Usage…") { Mac.androidApps.start(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), "Battery usage") }
    }
}

val ShortcutList = listOf(
    "⌘ Space" to "Spotlight search",
    "⌘ Tab / ⌘ ⇧ Tab" to "Switch apps",
    "⌘ `" to "Cycle windows of the current app",
    "⌘ N / ⌘ O / ⌘ S" to "New / Open / Save",
    "⌘ W" to "Close window",
    "⌘ Q" to "Quit app",
    "⌘ M" to "Minimize window",
    "⌘ H / ⌘ ⌥ H" to "Hide app / Hide others",
    "⌘ C / ⌘ V / ⌘ X" to "Copy / Paste / Cut",
    "⌘ Z / ⌘ ⇧ Z" to "Undo / Redo",
    "⌘ A" to "Select all",
    "⌘ F" to "Find",
    "⌘ ,"  to "App settings",
    "⌘ ⌃ F" to "Toggle full screen",
    "⌃ ↑" to "Mission Control",
    "⌃ ← / ⌃ →" to "Switch desktop",
    "F4 / ⌘ L-pad" to "Launchpad",
    "⌘ ⇧ 3" to "Screenshot",
    "⌘ ⌥ Esc" to "Force Quit Applications",
    "⌃ ⌘ Q" to "Lock screen",
    "⌘ ⌥ D" to "Show / hide the Dock",
    "Esc" to "Close menus and overlays",
)

@Composable
private fun KeyboardPane() {
    val s = Mac.settings
    GroupBox {
        Toggle(
            "Use Ctrl as ⌘ Command", s.ctrlAsCommand,
            sub = "Most PC keyboards have no Command key. When on, Ctrl shortcuts act like ⌘ (the Windows/Meta key always does).",
        ) { s.ctrlAsCommand = it }
        SettingRow("Keyboard settings", sub = "Physical keyboard layout and on-screen keyboard.", divider = false) {
            MacButton("Open…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_HARD_KEYBOARD_SETTINGS, "Keyboard") }
        }
    }
    Header("Keyboard Shortcuts")
    GroupBox {
        ShortcutList.forEachIndexed { i, (k, d) ->
            SettingRow(d, divider = i < ShortcutList.lastIndex) {
                T(k, color = MacTheme.colors.textSecondary, style = androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace))
            }
        }
    }
}

@Composable
private fun TrackpadPane() {
    val s = Mac.settings
    GroupBox {
        SettingRow("Tracking speed") {
            Secondary("Slow", size = 11.sp)
            MacSlider(s.trackingSpeed, { s.trackingSpeed = it }, Modifier.width(180.dp).padding(horizontal = 6.dp), range = 0.3f..3f)
            Secondary("Fast", size = 11.sp)
        }
        Toggle("Tap to click", s.tapToClick) { s.tapToClick = it }
        Toggle("Natural scrolling", s.naturalScrolling, sub = "Content tracks finger movement.", divider = false) { s.naturalScrolling = it }
    }
    Header("Phone trackpad gestures (external display)")
    GroupBox {
        listOf(
            "Move pointer" to "One finger",
            "Click" to "Tap, or press the left button",
            "Secondary click" to "Two-finger tap, or the right button",
            "Drag" to "Double-tap and hold, then move",
            "Scroll" to "Two fingers",
            "Mission Control" to "Swipe up with three fingers",
            "App Exposé / Show Desktop" to "Swipe down with three fingers",
            "Switch desktops" to "Swipe left or right with three fingers",
        ).forEachIndexed { i, (a, b) -> SettingRow(a, divider = i < 7) { Secondary(b) } }
    }
    Icon(Icons.Rounded.PanTool, null, Modifier.size(0.dp))
}

@Composable
private fun UsersPane() {
    val s = Mac.settings
    var name by remember { mutableStateOf(s.userName) }
    GroupBox {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(56)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Secondary("Full name", size = 11.sp)
                MacTextField(name, { name = it; if (it.isNotBlank()) s.userName = it.trim() }, Modifier.fillMaxWidth())
            }
        }
    }
    Header("Login")
    GroupBox {
        SettingRow("Password", sub = if (s.password.isEmpty()) "No password set. Anyone can unlock the desktop." else "A password is required to unlock.") {
            MacButton(if (s.password.isEmpty()) "Set Password…" else "Change…") {
                Mac.desktop.prompt("New password", "Leave empty to remove the password.", "", "Save", secure = true) { p ->
                    if (p.isEmpty()) { s.password = ""; return@prompt }
                    Mac.desktop.prompt("Verify password", "", "", "Save", secure = true) { p2 ->
                        if (p2 == p) s.password = com.macdroid.ui.desktop.hashPassword(p)
                        else Mac.desktop.alert("Passwords don’t match", "Your password was not changed.")
                    }
                }
            }
        }
        Toggle("Require login when MacDroid starts", s.requireLoginAtStart) { s.requireLoginAtStart = it }
        Toggle("Show startup screen", s.showBootScreen) { s.showBootScreen = it }
        SettingRow("Lock screen after inactivity", divider = false) {
            val opts = listOf(0, 1, 5, 15, 30, 60)
            PopupButton(if (s.autoLockMinutes == 0) "Never" else "${s.autoLockMinutes} min", opts.map { v -> (if (v == 0) "Never" else "$v min") to { s.autoLockMinutes = v } })
        }
    }
    MacButton("Lock Screen Now", icon = Icons.Rounded.Lock) { Mac.desktop.lock() }
}

@Composable
private fun PrivacyPane() {
    @Suppress("UNUSED_VARIABLE") val rev = Perms.revision
    val st = Mac.status
    GroupBox {
        PermRow("Files and folders", "Lets Files show and manage everything in your phone’s storage.", Mac.files.hasFullAccess) { requestAllFilesAccess() }
        PermRow("Photos and videos", "Used by Photos, Preview and Wallpaper.", Perms.has(Perms.images)) { Perms.request(Perms.images) }
        PermRow("Music and audio", "Used by Music.", Perms.has(Perms.audio)) { Perms.request(Perms.audio) }
        PermRow("Notification access", "Shows your phone’s notifications on the desktop.", Mac.notifications.hasAccess(Mac.app)) {
            Mac.androidApps.openSettings("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS", "Notification access")
        }
        PermRow("Display over other apps", "Keeps the external desktop running in the background.", AndroidSettings.canDrawOverlays(Mac.app)) {
            Mac.androidApps.start(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${Mac.app.packageName}")), "Overlay permission")
        }
        PermRow("Modify system settings", "Lets the brightness slider change the screen brightness.", st.canWriteSystemSettings) {
            Mac.androidApps.start(Intent(AndroidSettings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${Mac.app.packageName}")), "Modify system settings")
        }
        PermRow("Do Not Disturb access", "Lets Control Center turn Focus on and off.", st.hasDndAccess, divider = false) {
            Mac.androidApps.openSettings(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, "Do Not Disturb access")
        }
    }
    Note("MacDroid works fully offline and never uploads your data. Permissions are only used for the features listed.")
    MacButton("App Permissions…") { Perms.openAppSettings() }
}

@Composable
private fun PermRow(label: String, sub: String, granted: Boolean, divider: Boolean = true, onAllow: () -> Unit) {
    SettingRow(label, sub = sub, divider = divider) {
        if (granted) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = Color(0xFF30D158)); Spacer(Modifier.width(4.dp)); Secondary("Allowed")
        } else MacButton("Allow…", onClick = onAllow)
    }
}

@Composable
private fun InternetPane() {
    val s = Mac.settings
    var home by remember { mutableStateOf(if (s.browserHome == "macdroid:start") "" else s.browserHome) }
    GroupBox {
        SettingRow("Search engine") {
            val names = mapOf("duckduckgo" to "DuckDuckGo", "google" to "Google", "bing" to "Bing")
            PopupButton(names[s.searchEngine] ?: "DuckDuckGo", names.map { (k, v) -> v to { s.searchEngine = k } })
        }
        Toggle("Request desktop websites", s.browserDesktopSite, sub = "Websites show their full desktop layout.") { s.browserDesktopSite = it }
        SettingRow("Homepage", sub = "Leave empty for the MacDroid start page.", divider = false) {
            MacTextField(home, { home = it; s.browserHome = it.trim().ifEmpty { "macdroid:start" } }, Modifier.width(220.dp), placeholder = "Start page")
        }
    }
    GroupBox {
        SettingRow("Default browser and apps", sub = "Choose which Android apps open links and files.", divider = false) {
            MacButton("Open…") { Mac.androidApps.openSettings(AndroidSettings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, "Default apps") }
        }
    }
    Icon(Icons.Rounded.Info, null, Modifier.size(0.dp))
}
