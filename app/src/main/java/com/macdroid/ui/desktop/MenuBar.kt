package com.macdroid.ui.desktop

import android.os.Build
import android.provider.Settings as AndroidSettings
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuEntry
import com.macdroid.core.MenuHeader
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.Panel
import com.macdroid.ui.components.T
import com.macdroid.ui.components.rememberHoverState
import com.macdroid.ui.icons.LogoMark
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MenuBarUi {
    /** x position (px, root coordinates) of each menu title, for placing dropdowns. */
    val anchors = mutableStateMapOf<String, Float>()
}

// ------------------------------------------------------------------ menu definitions

fun systemMenu(): List<MenuEntry> {
    val d = Mac.desktop
    return listOf(
        MenuItem("About This Device") { d.open("about") },
        MenuDivider,
        MenuItem("System Settings…") { d.open("settings") },
        MenuItem("Android Apps…") { d.launchpadOpen = true },
        MenuDivider,
        MenuItem("Recent Items", submenu = d.runningApps.take(6).map { a -> MenuItem(a.name) { d.launch(a.id) } }.ifEmpty { listOf(MenuItem("None", enabled = false)) }),
        MenuDivider,
        MenuItem("Force Quit…", hint = "⌥⌘⎋") { d.forceQuitOpen = true },
        MenuDivider,
        MenuItem("Sleep") { d.lock() },
        MenuItem("Restart…") { d.confirm("Are you sure you want to restart MacDroid?", "All open windows will be closed.", "Restart") { d.restart() } },
        MenuItem("Shut Down…") { d.confirm("Are you sure you want to shut down MacDroid?", "MacDroid will close and return to Android.", "Shut Down") { d.shutdownHandler?.invoke() } },
        MenuDivider,
        MenuItem("Lock Screen", hint = "⌃⌘Q") { d.lock() },
        MenuItem("Log Out ${Mac.settings.userName}…") { d.confirm("Are you sure you want to log out?", "All open windows will be closed.", "Log Out") { d.restart(); d.locked = true } },
    )
}

fun appMenu(): List<MenuEntry> {
    val d = Mac.desktop
    val f = d.focused
    val name = f?.app?.name ?: "Files"
    val id = f?.app?.id ?: "finder"
    return listOf(
        MenuItem("About $name") { d.alert(name, "Part of MacDroid ${com.macdroid.BuildConfig.VERSION_NAME}.\nA built-in app of the MacDroid desktop.") },
        MenuDivider,
        MenuItem("Settings…", hint = "⌘,") { d.open("settings") },
        MenuDivider,
        MenuItem("Hide $name", hint = "⌘H") { d.hideApp(id) },
        MenuItem("Hide Others", hint = "⌥⌘H") { d.hideOthers(id) },
        MenuItem("Show All") { d.showAll() },
        MenuDivider,
        MenuItem("Quit $name", hint = "⌘Q", enabled = f != null) { d.quitApp(id) },
    )
}

fun editMenuItems(): List<MenuEntry> {
    val d = Mac.desktop
    return listOf(
        MenuItem("Undo", hint = "⌘Z") { d.sendEditKey(KeyEvent.KEYCODE_Z) },
        MenuItem("Redo", hint = "⇧⌘Z") { d.sendEditKey(KeyEvent.KEYCODE_Z, shift = true) },
        MenuDivider,
        MenuItem("Cut", hint = "⌘X") { d.sendEditKey(KeyEvent.KEYCODE_X) },
        MenuItem("Copy", hint = "⌘C") { d.sendEditKey(KeyEvent.KEYCODE_C) },
        MenuItem("Paste", hint = "⌘V") { d.sendEditKey(KeyEvent.KEYCODE_V) },
        MenuItem("Select All", hint = "⌘A") { d.sendEditKey(KeyEvent.KEYCODE_A) },
    )
}

fun windowMenu(f: WindowState?): List<MenuEntry> {
    val d = Mac.desktop
    val base = mutableListOf<MenuEntry>()
    if (f != null) {
        base += MenuItem("Minimize", shortcut = Shortcut(KeyEvent.KEYCODE_M)) { d.minimize(f) }
        base += MenuItem("Zoom") { d.toggleZoom(f) }
        base += MenuItem(if (f.fullscreen) "Exit Full Screen" else "Enter Full Screen", hint = "F11") { d.toggleFullscreen(f) }
        base += MenuDivider
        base += MenuItem("Move & Resize", submenu = windowMenuItems(f).filterIsInstance<MenuItem>().filter { it.label.startsWith("Tile") || it.label == "Fill Screen" || it.label == "Center" })
        base += MenuItem("Move to", submenu = windowMenuItems(f).filterIsInstance<MenuItem>().firstOrNull { it.label == "Move to" }?.submenu ?: emptyList())
        base += MenuDivider
        base += MenuItem("Bring All to Front") { d.windowsOf(f.app.id).forEach { d.focus(it) }; d.focus(f) }
        base += MenuDivider
        d.windowsOf(f.app.id).forEach { w -> base += MenuItem(w.title, checked = w.id == f.id) { d.focus(w) } }
    } else base += MenuItem("No Windows", enabled = false)
    return base
}

fun helpMenu(): List<MenuEntry> {
    val d = Mac.desktop
    return listOf(
        MenuItem("MacDroid Help") { d.open("textedit", mapOf("path" to Mac.files.ensure(java.io.File(Mac.files.privateHome, "Documents")).let { java.io.File(it, "Welcome to MacDroid.txt").absolutePath })) },
        MenuItem("Keyboard Shortcuts") { d.open("settings", mapOf("section" to "keyboard")) },
        MenuItem("Using an External Display") { d.open("settings", mapOf("section" to "displays")) },
    )
}

/** All menus for the focused app: app menu, its own menus, then standard ones it didn't define. */
fun currentMenus(): List<Pair<String, () -> List<MenuEntry>>> {
    val f = Mac.desktop.focused?.takeIf { !it.minimized }
    val appMenus: List<Menu> = f?.menus ?: emptyList()
    val titles = appMenus.map { it.title }.toSet()
    val out = mutableListOf<Pair<String, () -> List<MenuEntry>>>()
    out += (f?.app?.name ?: "Files") to { appMenu() }
    if ("File" !in titles) out += "File" to {
        listOf(
            MenuItem("New Window", hint = "⌘N") { Mac.desktop.open(f?.app?.id ?: "finder") },
            MenuItem("New Files Window", hint = "⇧⌘Space") { Mac.desktop.open("finder") },
            MenuDivider,
            MenuItem("Close Window", hint = "⌘W", enabled = f != null) { f?.let { Mac.desktop.requestClose(it) } },
        )
    }
    appMenus.filter { it.title == "File" }.forEach { m -> out += m.title to m.items }
    if ("Edit" !in titles) out += "Edit" to { editMenuItems() }
    appMenus.filter { it.title != "File" && it.title != "Window" && it.title != "Help" }.forEach { m -> out += m.title to m.items }
    if ("View" !in titles) out += "View" to {
        listOf(
            MenuItem("Enter Full Screen", hint = "F11", enabled = f != null) { f?.let { Mac.desktop.toggleFullscreen(it) } },
            MenuItem("Mission Control", hint = "⌃↑") { Mac.desktop.overviewOpen = true },
            MenuItem("Show Desktop", hint = "⌘F3") { Mac.desktop.showDesktop = !Mac.desktop.showDesktop },
        )
    }
    out += "Window" to { windowMenu(f) + (appMenus.firstOrNull { it.title == "Window" }?.items?.invoke()?.let { listOf(MenuDivider) + it } ?: emptyList()) }
    out += "Help" to { helpMenu() }
    return out
}

// ------------------------------------------------------------------ the bar

@Composable
fun MenuBar(modifier: Modifier = Modifier) {
    val d = Mac.desktop
    val c = MacTheme.colors
    val fg = if (c.dark) Color.White else Color(0xFF1D1D1F)
    val menus = currentMenus()
    Row(
        modifier
            .fillMaxWidth()
            .height(d.menuBarHeight.dp)
            .background(c.menuBar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MenuTitle("system", Modifier) {
            LogoMark(fg, Modifier.size(15.dp))
        }
        menus.forEachIndexed { i, (title, _) ->
            MenuTitle("menu:$title") { T(title, size = 13.sp, weight = if (i == 0) FontWeight.Bold else FontWeight.Medium, color = fg) }
        }
        Spacer(Modifier.weight(1f))
        StatusItems(fg)
    }
}

@Composable
private fun MenuTitle(id: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val d = Mac.desktop
    val (source, hovered) = rememberHoverState()
    val open = d.openMenu == id
    LaunchedEffect(hovered) { if (hovered && d.openMenu != null && d.openMenu != id) d.openMenu = id }
    Box(
        modifier
            .fillMaxHeight()
            .padding(vertical = 2.dp)
            .onGloballyPositioned { MenuBarUi.anchors[id] = it.positionInRoot().x }
            .clip(RoundedCornerShape(5.dp))
            .background(if (open) Color(0x33FFFFFF).compositeOver(MacTheme.colors.dark) else Color.Transparent)
            .hoverable(source)
            .clickable(source, null) {
                d.contextMenu = null
                d.controlCenterOpen = false; d.notificationCenterOpen = false
                d.openMenu = if (open) null else id
            }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun Color.compositeOver(dark: Boolean): Color = if (dark) this else Color(0x26000000)

@Composable
private fun StatusItems(fg: Color) {
    val d = Mac.desktop
    val s = Mac.settings
    val st = Mac.status
    if (Mac.displays.externalDisplay != null) {
        MenuTitle("status:display") { Icon(Icons.Rounded.DesktopWindows, "Display", Modifier.size(16.dp), tint = fg) }
    }
    MenuTitle("status:battery") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.showBatteryPercent) { T("${st.batteryLevel}%", size = 12.sp, color = fg); Spacer(Modifier.width(5.dp)) }
            BatteryGlyph(st.batteryLevel, st.charging, fg)
        }
    }
    MenuTitle("status:network") {
        val icon = when {
            st.onWifi -> Icons.Rounded.Wifi
            st.onEthernet -> Icons.Rounded.SettingsEthernet
            st.onCellular -> Icons.Rounded.SignalCellularAlt
            else -> Icons.Rounded.WifiOff
        }
        Icon(icon, "Network", Modifier.size(16.dp), tint = fg)
    }
    Box(
        Modifier.fillMaxHeight().padding(vertical = 2.dp).clip(RoundedCornerShape(5.dp))
            .clickable { d.openMenu = null; val o = !d.spotlightOpen; d.closeTransientOverlays(); d.spotlightOpen = o }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Search, "Search", Modifier.size(16.dp), tint = fg) }
    Box(
        Modifier.fillMaxHeight().padding(vertical = 2.dp).clip(RoundedCornerShape(5.dp))
            .background(if (d.controlCenterOpen) Color(0x33808080) else Color.Transparent)
            .clickable { d.openMenu = null; val o = !d.controlCenterOpen; d.closeTransientOverlays(); d.controlCenterOpen = o }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.ToggleOn, "Control Center", Modifier.size(18.dp), tint = fg) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.clockSeconds) { while (true) { now = System.currentTimeMillis(); delay(if (s.clockSeconds) 1000 else 5000) } }
    val pattern = buildString {
        if (s.clockShowDate) append("EEE d MMM  ")
        append(if (s.clock24h) "HH:mm" else "h:mm")
        if (s.clockSeconds) append(":ss")
        if (!s.clock24h) append(" a")
    }
    Box(
        Modifier.fillMaxHeight().padding(vertical = 2.dp).clip(RoundedCornerShape(5.dp))
            .background(if (d.notificationCenterOpen) Color(0x33808080) else Color.Transparent)
            .clickable { d.openMenu = null; val o = !d.notificationCenterOpen; d.closeTransientOverlays(); d.notificationCenterOpen = o }
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) { T(SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now)), size = 13.sp, color = fg, weight = FontWeight.Medium) }
}

@Composable
fun BatteryGlyph(level: Int, charging: Boolean, fg: Color) {
    Canvas(Modifier.size(25.dp, 12.dp)) {
        val bodyW = size.width - 3.dp.toPx()
        drawRoundRect(fg.copy(alpha = 0.45f), Offset.Zero, Size(bodyW, size.height), CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
        drawRoundRect(fg.copy(alpha = 0.45f), Offset(bodyW + 1.dp.toPx(), size.height * 0.32f), Size(1.5.dp.toPx(), size.height * 0.36f), CornerRadius(1f))
        val inset = 2.dp.toPx()
        val fill = (bodyW - inset * 2) * (level.coerceIn(0, 100) / 100f)
        val col = when { charging -> Color(0xFF30D158); level <= 20 -> Color(0xFFFF453A); else -> fg }
        drawRoundRect(col, Offset(inset, inset), Size(fill, size.height - inset * 2), CornerRadius(1.5.dp.toPx()))
    }
}

fun statusMenu(id: String): List<MenuEntry> {
    val st = Mac.status
    val apps = Mac.androidApps
    val d = Mac.desktop
    return when (id) {
        "status:battery" -> listOf(
            MenuHeader("Battery"),
            MenuItem("${st.batteryLevel}% — ${if (st.charging) "Charging" else "On battery"}", enabled = false),
            MenuItem("Condition: ${st.batteryHealth}", enabled = false),
            MenuDivider,
            MenuItem("Show Percentage", checked = Mac.settings.showBatteryPercent) { Mac.settings.showBatteryPercent = !Mac.settings.showBatteryPercent },
            MenuItem("Battery Settings…") { apps.openSettings(android.content.Intent.ACTION_POWER_USAGE_SUMMARY, "Battery") },
        )
        "status:network" -> listOf(
            MenuHeader("Network"),
            MenuItem(
                when {
                    st.onWifi -> "Wi-Fi: Connected"
                    st.onEthernet -> "Ethernet: Connected"
                    st.onCellular -> "Mobile Data: Connected"
                    else -> "Not Connected"
                }, enabled = false,
            ),
            MenuDivider,
            MenuItem("Wi-Fi…") {
                if (Build.VERSION.SDK_INT >= 29) apps.openSettings(AndroidSettings.Panel.ACTION_WIFI, "Wi-Fi")
                else apps.openSettings(AndroidSettings.ACTION_WIFI_SETTINGS, "Wi-Fi")
            },
            MenuItem("Internet Connectivity…") {
                if (Build.VERSION.SDK_INT >= 29) apps.openSettings(AndroidSettings.Panel.ACTION_INTERNET_CONNECTIVITY, "Internet")
                else apps.openSettings(AndroidSettings.ACTION_WIRELESS_SETTINGS, "Network")
            },
            MenuItem("Network Settings…") { apps.openSettings(AndroidSettings.ACTION_WIRELESS_SETTINGS, "Network") },
        )
        "status:display" -> {
            val disp = Mac.displays.externalDisplay
            listOf(
                MenuHeader("External Display"),
                MenuItem(disp?.let { Mac.displays.describe(it) } ?: "None", enabled = false),
                MenuDivider,
                MenuItem("Use as Desktop (Phone is Trackpad)", checked = Mac.settings.externalMode == "trackpad" && !Mac.displays.preferPhone) {
                    Mac.settings.externalMode = "trackpad"; Mac.displays.preferPhone = false
                },
                MenuItem("Native Desktop Mode", checked = Mac.settings.externalMode == "native" && !Mac.displays.preferPhone) {
                    Mac.settings.externalMode = "native"; Mac.displays.preferPhone = false
                },
                MenuItem("Mirror Phone", checked = Mac.settings.externalMode == "mirror" || Mac.displays.preferPhone) {
                    Mac.settings.externalMode = "mirror"
                },
                MenuDivider,
                MenuItem("Display Settings…") { d.open("settings", mapOf("section" to "displays")) },
            )
        }
        else -> emptyList()
    }
}

// ------------------------------------------------------------------ dropdown rendering

@Composable
fun OpenMenuLayer() {
    val d = Mac.desktop
    val id = d.openMenu ?: return
    val density = LocalDensity.current
    val items: List<MenuEntry> = when {
        id == "system" -> systemMenu()
        id.startsWith("menu:") -> currentMenus().firstOrNull { "menu:${it.first}" == id }?.second?.invoke() ?: emptyList()
        id.startsWith("status:") -> statusMenu(id)
        else -> emptyList()
    }
    // Click-away catcher
    Box(Modifier.fillMaxWidth().fillMaxHeight().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { d.openMenu = null })
    val xPx = MenuBarUi.anchors[id] ?: 0f
    val areaPx = with(density) { d.areaWidth.dp.toPx() }
    val estWidthPx = with(density) { 240.dp.toPx() }
    val left = xPx.coerceAtMost(areaPx - estWidthPx - with(density) { 6.dp.toPx() }).coerceAtLeast(0f)
    MenuPanel(
        items,
        onDismiss = { d.openMenu = null },
        modifier = Modifier.offset { IntOffset(left.toInt(), (d.menuBarHeight + 1).dp.roundToPx()) },
    )
}

@Composable
fun ContextMenuLayer() {
    val d = Mac.desktop
    val cm = d.contextMenu ?: return
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().fillMaxHeight().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { d.contextMenu = null })
    var sizePx by remember(cm) { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val areaW = with(density) { d.areaWidth.dp.toPx() }
    val areaH = with(density) { d.areaHeight.dp.toPx() }
    val x = if (cm.position.x + sizePx.width > areaW) (cm.position.x - sizePx.width).coerceAtLeast(0f) else cm.position.x
    val y = when {
        cm.above -> (cm.position.y - sizePx.height).coerceAtLeast(0f)
        cm.position.y + sizePx.height > areaH -> (areaH - sizePx.height).coerceAtLeast(0f)
        else -> cm.position.y
    }
    MenuPanel(
        cm.items,
        onDismiss = { d.contextMenu = null },
        modifier = Modifier
            .offset { IntOffset(x.toInt(), y.toInt()) }
            .onGloballyPositioned { sizePx = it.size },
    )
}

@Composable
fun MenuPanel(items: List<MenuEntry>, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var openSub by remember(items) { mutableStateOf<Int?>(null) }
    Box(modifier) {
        Panel(corner = 8.dp) {
            Column(Modifier.width(IntrinsicSize.Max).widthIn(min = 200.dp, max = 360.dp).padding(5.dp)) {
                items.forEachIndexed { i, e ->
                    when (e) {
                        is MenuDivider -> Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(0.5.dp).background(MacTheme.colors.separator))
                        is MenuHeader -> T(e.label, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), size = 12.sp, weight = FontWeight.SemiBold, color = MacTheme.colors.textSecondary)
                        is MenuItem -> MenuRow(e, highlightedSub = openSub == i, onHover = { openSub = if (e.submenu != null) i else null }) {
                            if (e.submenu != null) openSub = if (openSub == i) null else i
                            else { onDismiss(); e.action() }
                        }
                    }
                }
            }
        }
        val sub = openSub?.let { items.getOrNull(it) as? MenuItem }?.submenu
        if (sub != null) {
            // Place the submenu to the right of the parent row.
            val idx = openSub ?: 0
            val rowsBefore: Int = items.take(idx).map { e -> if (e is MenuDivider) 9 else 24 }.sum()
            MenuPanel(sub, onDismiss, Modifier.offset(x = 196.dp, y = rowsBefore.dp))
        }
    }
}

@Composable
private fun MenuRow(e: MenuItem, highlightedSub: Boolean, onHover: () -> Unit, onClick: () -> Unit) {
    val c = MacTheme.colors
    val (source, hovered) = rememberHoverState()
    LaunchedEffect(hovered) { if (hovered) onHover() }
    val hi = (hovered || highlightedSub) && e.enabled
    val fg = when {
        !e.enabled -> c.textTertiary
        hi -> Color.White
        e.destructive -> Color(0xFFFF453A)
        else -> c.text
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (hi) c.accent else Color.Transparent)
            .hoverable(source)
            .clickable(source, null, enabled = e.enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(16.dp)) { if (e.checked) Icon(Icons.Rounded.Check, null, Modifier.size(13.dp), tint = fg) }
        if (e.icon != null) { Icon(e.icon, null, Modifier.size(15.dp), tint = fg); Spacer(Modifier.width(6.dp)) }
        T(e.label, Modifier.weight(1f, fill = false), color = fg)
        Spacer(Modifier.weight(1f).widthIn(min = 18.dp))
        val sc = e.shortcut?.label ?: e.hint
        if (sc != null) T(sc, color = if (hi) Color.White.copy(alpha = 0.85f) else c.textTertiary, size = 12.sp)
        if (e.submenu != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(14.dp), tint = fg)
    }
}
