package com.macdroid.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.AppRegistry
import com.macdroid.core.Mac
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuEntry
import com.macdroid.core.MenuHeader
import com.macdroid.core.MenuItem
import com.macdroid.core.WindowState
import com.macdroid.ui.components.Panel
import com.macdroid.ui.components.T
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.icons.BuiltinIcon
import com.macdroid.ui.icons.ItemIcon
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos

private sealed class DockEntry(val key: String) {
    class Item(val itemId: String, val pinned: Boolean) : DockEntry(itemId)
    class Minimized(val w: WindowState) : DockEntry("win:${w.id}")
    data object Separator : DockEntry("sep")
    data object Downloads : DockEntry("downloads")
    data object Trash : DockEntry("trash")
}

fun dockItemLabel(itemId: String): String = when {
    itemId.startsWith("app:") -> AppRegistry[itemId.removePrefix("app:")]?.name ?: itemId
    itemId.startsWith("pkg:") -> Mac.androidApps.find(itemId)?.label ?: "App"
    else -> itemId
}

fun openDockItem(itemId: String) {
    val d = Mac.desktop
    when {
        itemId == "app:launchpad" -> { val o = !d.launchpadOpen; d.closeTransientOverlays(); d.launchpadOpen = o }
        itemId.startsWith("app:") -> d.launch(itemId.removePrefix("app:"))
        itemId.startsWith("pkg:") -> {
            d.dockBounce = itemId
            Mac.androidApps.find(itemId)?.let { Mac.androidApps.launch(it) }
                ?: d.alert("App not found", "This Android app is no longer installed.")
        }
    }
}

private fun itemMenu(itemId: String, pinned: Boolean): List<MenuEntry> {
    val d = Mac.desktop
    val s = Mac.settings
    val out = mutableListOf<MenuEntry>()
    if (itemId.startsWith("app:")) {
        val appId = itemId.removePrefix("app:")
        val wins = d.windowsOf(appId)
        if (wins.isNotEmpty()) {
            out += MenuHeader("Windows")
            wins.forEach { w -> out += MenuItem(w.title, checked = w.id == d.focusedId) { d.focus(w) } }
            out += MenuDivider
        }
        if (AppRegistry[appId]?.launcher == null) out += MenuItem("New Window") { d.open(appId) }
        out += MenuItem("Options", submenu = listOf(
            MenuItem(if (pinned) "Remove from Dock" else "Keep in Dock") { if (pinned) s.unpin(itemId) else s.pin(itemId) },
            MenuItem("Move Left", enabled = pinned) { s.movePin(itemId, s.pinnedList.indexOf(itemId) - 1) },
            MenuItem("Move Right", enabled = pinned) { s.movePin(itemId, s.pinnedList.indexOf(itemId) + 1) },
        ))
        if (wins.isNotEmpty()) {
            out += MenuDivider
            out += MenuItem("Show All Windows") { wins.forEach { it.minimized = false }; d.focus(wins.last()) }
            out += MenuItem("Hide") { d.hideApp(appId) }
            out += MenuItem("Quit") { d.quitApp(appId) }
        }
    } else if (itemId.startsWith("pkg:")) {
        val app = Mac.androidApps.find(itemId)
        out += MenuItem("Open") { openDockItem(itemId) }
        out += MenuDivider
        out += MenuItem(if (pinned) "Remove from Dock" else "Keep in Dock") { if (pinned) s.unpin(itemId) else s.pin(itemId) }
        out += MenuItem("Move Left", enabled = pinned) { s.movePin(itemId, s.pinnedList.indexOf(itemId) - 1) }
        out += MenuItem("Move Right", enabled = pinned) { s.movePin(itemId, s.pinnedList.indexOf(itemId) + 1) }
        if (app != null) {
            out += MenuDivider
            out += MenuItem("App Info") { Mac.androidApps.appInfo(app) }
            out += MenuItem("Uninstall…", destructive = true) { Mac.androidApps.uninstall(app) }
        }
    }
    return out
}

private fun downloadsMenu(): List<MenuEntry> {
    val dir = Mac.files.downloads
    val recent = (dir.listFiles()?.filter { !it.name.startsWith(".") } ?: emptyList()).sortedByDescending { it.lastModified() }.take(12)
    val out = mutableListOf<MenuEntry>(MenuHeader("Downloads"))
    if (recent.isEmpty()) out += MenuItem("No items", enabled = false)
    recent.forEach { f -> out += MenuItem(f.name) { Mac.desktop.openFile(f) } }
    out += MenuDivider
    out += MenuItem("Open in Files") { Mac.desktop.open("finder", mapOf("path" to dir.absolutePath)) }
    return out
}

@Composable
fun DockLayer() {
    val d = Mac.desktop
    val s = Mac.settings
    val position = s.dockPosition
    val vertical = position != "bottom"
    val fullscreenFocused = d.focused?.let { it.fullscreen && !it.minimized && it.space == d.currentSpace } == true
    val autoHide = s.dockAutoHide || fullscreenFocused
    var revealed by remember { mutableStateOf(false) }
    var hoveringDock by remember { mutableStateOf(false) }
    LaunchedEffect(revealed, hoveringDock) {
        if (revealed && !hoveringDock) { delay(2500); revealed = false }
    }
    val show = !autoHide || revealed || hoveringDock || d.launchpadOpen

    Box(Modifier.fillMaxWidth().fillMaxHeight()) {
        val align = when (position) { "left" -> Alignment.CenterStart; "right" -> Alignment.CenterEnd; else -> Alignment.BottomCenter }
        if (autoHide && !show) {
            // Invisible hot zone at the screen edge: hover with a mouse or tap to reveal.
            Box(
                Modifier.align(align)
                    .then(if (vertical) Modifier.fillMaxHeight().width(6.dp) else Modifier.fillMaxWidth().height(6.dp))
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent()
                                if (e.type == PointerEventType.Enter || e.type == PointerEventType.Move || e.type == PointerEventType.Press) revealed = true
                            }
                        }
                    },
            )
        }
        AnimatedVisibility(
            visible = show,
            modifier = Modifier.align(align),
            enter = if (vertical) slideInHorizontally { if (position == "left") -it else it } else slideInVertically { it },
            exit = if (vertical) slideOutHorizontally { if (position == "left") -it else it } else slideOutVertically { it },
        ) {
            Box(Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        when (e.type) {
                            PointerEventType.Enter -> hoveringDock = true
                            PointerEventType.Exit -> hoveringDock = false
                            PointerEventType.Press -> revealed = true
                        }
                    }
                }
            }) {
                Dock(vertical)
            }
        }
    }
}

@Composable
private fun Dock(vertical: Boolean) {
    val d = Mac.desktop
    val s = Mac.settings
    val c = MacTheme.colors
    val density = LocalDensity.current
    val base = s.dockSize
    val magnified = if (s.dockMagnification) s.dockMagnifiedSize.coerceAtLeast(base) else base
    val gap = 6f

    val pins = s.pinnedList
    val running = d.runningApps.map { "app:${it.id}" }.filter { it !in pins }
    val minimized = d.windows.filter { it.minimized && !it.closing }
    val entries = buildList<DockEntry> {
        pins.forEach { add(DockEntry.Item(it, true)) }
        running.forEach { add(DockEntry.Item(it, false)) }
        add(DockEntry.Separator)
        minimized.forEach { add(DockEntry.Minimized(it)) }
        add(DockEntry.Downloads)
        add(DockEntry.Trash)
    }

    // Pointer position along the dock (px) while a mouse hovers over it.
    var hoverPos by remember { mutableStateOf<Float?>(null) }
    var hoveredKey by remember { mutableStateOf<String?>(null) }

    fun sizeFor(index: Int, entry: DockEntry): Float {
        if (entry is DockEntry.Separator) return base
        val p = hoverPos ?: return base
        val center = with(density) { ((index * (base + gap)) + base / 2 + 10f).dp.toPx() }
        val range = with(density) { (base * 2.6f).dp.toPx() }
        val dist = abs(p - center)
        if (dist > range) return base
        val t = (cos(dist / range * Math.PI) + 1) / 2
        return base + (magnified - base) * t.toFloat()
    }

    val shape = RoundedCornerShape(18.dp)
    val panelMod = Modifier
        .padding(if (vertical) 6.dp else 0.dp, 0.dp, if (vertical) 6.dp else 0.dp, if (vertical) 0.dp else 6.dp)
        .pointerInput(vertical) {
            awaitPointerEventScope {
                while (true) {
                    val e = awaitPointerEvent()
                    val ch = e.changes.firstOrNull() ?: continue
                    if (ch.type != PointerType.Mouse) { if (e.type == PointerEventType.Release) hoverPos = null; continue }
                    hoverPos = when (e.type) {
                        PointerEventType.Exit -> null
                        else -> if (vertical) ch.position.y else ch.position.x
                    }
                }
            }
        }

    val content: @Composable () -> Unit = {
        entries.forEachIndexed { i, entry ->
            val sz = sizeFor(i, entry)
            val animated by animateFloatAsState(sz, tween(90), label = "dock")
            when (entry) {
                is DockEntry.Separator -> Box(
                    Modifier.padding(horizontal = if (vertical) 0.dp else 3.dp, vertical = if (vertical) 3.dp else 0.dp)
                        .then(if (vertical) Modifier.width(base.dp * 0.8f).height(1.dp) else Modifier.height(base.dp * 0.8f).width(1.dp))
                        .background(c.separator),
                )
                else -> DockIcon(entry, animated.dp, vertical, hovered = hoveredKey == entry.key, onHover = { h -> hoveredKey = if (h) entry.key else if (hoveredKey == entry.key) null else hoveredKey })
            }
        }
    }

    Box(
        panelMod
            .clip(shape)
            .background(if (c.dark) Color(0xFF2A2A2D).copy(alpha = if (s.reduceTransparency) 1f else 0.72f) else Color(0xFFF6F6F8).copy(alpha = if (s.reduceTransparency) 1f else 0.55f))
            .border(0.5.dp, if (c.dark) Color(0x40FFFFFF) else Color(0x40FFFFFF), shape)
            .padding(horizontal = if (vertical) 4.dp else 6.dp, vertical = if (vertical) 6.dp else 4.dp),
    ) {
        if (vertical) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap.dp)) { content() }
        else Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(gap.dp)) { content() }
    }
}

@Composable
private fun DockIcon(entry: DockEntry, size: Dp, vertical: Boolean, hovered: Boolean, onHover: (Boolean) -> Unit) {
    val d = Mac.desktop
    val c = MacTheme.colors
    val bounce = remember { Animatable(0f) }
    val itemKey = (entry as? DockEntry.Item)?.itemId
    LaunchedEffect(d.dockBounce) {
        if (itemKey != null && d.dockBounce == itemKey) {
            d.dockBounce = null
            repeat(2) {
                bounce.animateTo(1f, tween(180)); bounce.animateTo(0f, tween(200))
            }
        }
    }
    val label = when (entry) {
        is DockEntry.Item -> dockItemLabel(entry.itemId)
        is DockEntry.Minimized -> entry.w.title
        DockEntry.Downloads -> "Downloads"
        DockEntry.Trash -> "Trash"
        DockEntry.Separator -> ""
    }
    val running = entry is DockEntry.Item && entry.itemId.startsWith("app:") && d.isRunning(entry.itemId.removePrefix("app:"))
    var coords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    Box(contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .size(size)
                .onGloballyPositioned { coords = it }
                .graphicsLayer { translationY = -bounce.value * size.toPx() * 0.45f }
                .pointerInput(entry.key) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.changes.firstOrNull()?.type != PointerType.Mouse) continue
                            when (e.type) {
                                PointerEventType.Enter, PointerEventType.Move -> onHover(true)
                                PointerEventType.Exit -> onHover(false)
                            }
                        }
                    }
                }
                .clickable(remember { MutableInteractionSource() }, null) {
                    when (entry) {
                        is DockEntry.Item -> openDockItem(entry.itemId)
                        is DockEntry.Minimized -> d.focus(entry.w)
                        DockEntry.Downloads -> {
                            val p = coords?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
                            d.openMenu = null
                            d.contextMenu = com.macdroid.core.ContextMenuState(Offset(p.x, p.y - 6f), downloadsMenu(), above = true)
                        }
                        DockEntry.Trash -> d.open("finder", mapOf("path" to Mac.files.trash.absolutePath))
                        DockEntry.Separator -> {}
                    }
                }
                .contextMenu {
                    when (entry) {
                        is DockEntry.Item -> itemMenu(entry.itemId, entry.pinned)
                        is DockEntry.Minimized -> listOf(MenuItem("Restore") { d.focus(entry.w) }, MenuItem("Close") { d.requestClose(entry.w) })
                        DockEntry.Downloads -> downloadsMenu()
                        DockEntry.Trash -> listOf(
                            MenuItem("Open") { d.open("finder", mapOf("path" to Mac.files.trash.absolutePath)) },
                            MenuItem("Empty Trash", enabled = !Mac.files.trashIsEmpty, destructive = true) {
                                d.confirm("Are you sure you want to permanently erase the items in the Trash?", "You can’t undo this action.", "Empty Trash", destructive = true) { Mac.files.emptyTrash() }
                            },
                        )
                        DockEntry.Separator -> emptyList()
                    }
                },
        ) {
            when (entry) {
                is DockEntry.Item -> ItemIcon(entry.itemId, size)
                is DockEntry.Minimized -> MinimizedThumb(entry.w, size)
                DockEntry.Downloads -> BuiltinIcon("downloads", Modifier.size(size))
                DockEntry.Trash -> BuiltinIcon("trash", Modifier.size(size))
                DockEntry.Separator -> {}
            }
        }
        if (running) {
            Box(
                Modifier
                    .then(if (vertical) Modifier.align(Alignment.CenterStart).offset(x = (-3).dp) else Modifier.offset(y = 3.dp))
                    .size(4.dp).clip(CircleShape).background(if (c.dark) Color.White.copy(alpha = 0.85f) else Color(0xCC1D1D1F)),
            )
        }
        if (hovered && label.isNotEmpty()) DockTooltip(label, vertical)
    }
}

@Composable
private fun BoxScope.DockTooltip(label: String, vertical: Boolean) {
    Panel(
        Modifier
            .align(if (vertical) Alignment.CenterEnd else Alignment.TopCenter)
            .offset(x = if (vertical) 0.dp else 0.dp, y = if (vertical) 0.dp else (-38).dp)
            .graphicsLayer { if (vertical) translationX = size.width + 12.dp.toPx() },
        corner = 6.dp,
    ) { T(label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), size = 13.sp) }
}

@Composable
private fun MinimizedThumb(w: WindowState, size: Dp) {
    Box(Modifier.size(size).padding(size * 0.08f).clip(RoundedCornerShape(6.dp)).background(MacTheme.colors.window)) {
        Box(Modifier.fillMaxWidth().height(size * 0.14f).background(MacTheme.colors.titlebar))
        BuiltinIcon(w.app.id, Modifier.align(Alignment.BottomEnd).size(size * 0.5f))
    }
}

