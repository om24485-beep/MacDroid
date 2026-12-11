package com.macdroid.core

import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import java.io.File

enum class TitlebarStyle {
    /** Classic 28pt title bar with centered title. */
    Standard,
    /** The app draws its own toolbar; traffic lights float over the top-left 52pt band. */
    Unified,
}

/** A built-in MacDroid application. */
class BuiltinApp(
    val id: String,
    val name: String,
    val defaultWidth: Float = 760f,
    val defaultHeight: Float = 500f,
    val minWidth: Float = 300f,
    val minHeight: Float = 200f,
    val singleWindow: Boolean = false,
    val titlebar: TitlebarStyle = TitlebarStyle.Standard,
    val keywords: List<String> = emptyList(),
    val resizable: Boolean = true,
    /** Built-ins that open something other than a window (Launchpad, Trash…). */
    val launcher: (() -> Unit)? = null,
    val menus: (WindowState) -> List<Menu> = { emptyList() },
    val content: @Composable (WindowState) -> Unit = {},
)

object AppRegistry {
    private val apps = linkedMapOf<String, BuiltinApp>()
    fun register(app: BuiltinApp) { apps[app.id] = app }
    operator fun get(id: String): BuiltinApp? = apps[id]
    val all: List<BuiltinApp> get() = apps.values.toList()
}

class WindowState(val id: Int, val app: BuiltinApp, initialArgs: Map<String, String>) {
    /** Launch arguments; replaced when a single-window app is opened again with new ones. */
    var args by mutableStateOf(initialArgs)
    var title by mutableStateOf(app.name)
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var width by mutableFloatStateOf(app.defaultWidth)
    var height by mutableFloatStateOf(app.defaultHeight)
    var minimized by mutableStateOf(false)
    var zoomed by mutableStateOf(false)
    var fullscreen by mutableStateOf(false)
    var space by mutableIntStateOf(0)
    var documentEdited by mutableStateOf(false)
    internal var restoreBounds: FloatArray? = null

    /** 0 = hidden/minimized, 1 = fully shown. Drives open and minimize animations. */
    val presence = Animatable(0f)
    var closing by mutableStateOf(false)

    /** Live recording of the window content; used for Mission Control thumbnails. */
    var previewLayer: GraphicsLayer? = null

    /** Return false to veto closing (for example to ask about unsaved changes). */
    var onCloseRequest: (() -> Boolean)? = null
    /** Called once when the window is gone, to release resources. */
    var onDestroy: (() -> Unit)? = null

    private val stateMap = HashMap<String, Any>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> state(key: String, create: () -> T): T = stateMap.getOrPut(key, create) as T

    val menus: List<Menu> get() = app.menus(this)
}

class ContextMenuState(val position: Offset, val items: List<MenuEntry>, val above: Boolean = false)

class DialogButton(
    val label: String,
    val primary: Boolean = false,
    val destructive: Boolean = false,
    val action: (String) -> Unit = {},
)

class DialogSpec(
    val title: String,
    val message: String = "",
    val input: String? = null,
    val placeholder: String = "",
    val buttons: List<DialogButton>,
    val secure: Boolean = false,
)

class Banner(val id: Long, val title: String, val text: String, val appLabel: String, val onClick: (() -> Unit)? = null)

/**
 * The window manager and shell state. A single instance drives the desktop no
 * matter which screen it is drawn on (phone, presentation or native external display).
 */
class DesktopController {
    val windows = mutableStateListOf<WindowState>()   // z-order: last is front-most
    var focusedId by mutableStateOf<Int?>(null)
    private var nextId = 1

    var currentSpace by mutableIntStateOf(0)
    var spaceCount by mutableIntStateOf(1)

    // Size of the area the desktop is drawn in, in logical points.
    var areaWidth by mutableFloatStateOf(1280f)
    var areaHeight by mutableFloatStateOf(800f)
    val menuBarHeight = 26f

    // Shell overlays
    var spotlightOpen by mutableStateOf(false)
    var launchpadOpen by mutableStateOf(false)
    var overviewOpen by mutableStateOf(false)
    var controlCenterOpen by mutableStateOf(false)
    var notificationCenterOpen by mutableStateOf(false)
    var forceQuitOpen by mutableStateOf(false)
    var showDesktop by mutableStateOf(false)
    var openMenu by mutableStateOf<String?>(null)     // id of the open menu-bar menu
    var contextMenu by mutableStateOf<ContextMenuState?>(null)
    var dialog by mutableStateOf<DialogSpec?>(null)
    var switcherIndex by mutableStateOf<Int?>(null)    // Cmd-Tab app switcher
    var locked by mutableStateOf(false)
    var booting by mutableStateOf(true)
    var screenshotFlash by mutableIntStateOf(0)
    var wallpaperVersion by mutableIntStateOf(0)
    /** Window-level brightness used when MacDroid may not change the system brightness. */
    var brightnessOverride by mutableStateOf<Float?>(null)
    var dockBounce by mutableStateOf<String?>(null)
    val banners = mutableStateListOf<Banner>()

    /** Set by the hosting surface; used for screenshots. */
    var screenshotTaker: (() -> Unit)? = null
    /** The view that currently shows the desktop; Edit-menu commands are sent to it as key presses. */
    var keyTarget: android.view.View? = null
    /** Closes MacDroid (set by the main activity). */
    var shutdownHandler: (() -> Unit)? = null

    /** Sends a Ctrl+key press to the focused text field, e.g. for Edit ▸ Copy. */
    fun sendEditKey(keyCode: Int, shift: Boolean = false) {
        val v = keyTarget ?: return
        val now = android.os.SystemClock.uptimeMillis()
        var meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (shift) meta = meta or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        v.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        v.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    fun restart() {
        closeTransientOverlays()
        windows.toList().forEach { w -> windows.remove(w); runCatching { w.onDestroy?.invoke() } }
        focusedId = null
        currentSpace = 0; spaceCount = 1
        booting = true
    }

    val focused: WindowState? get() = windows.firstOrNull { it.id == focusedId }
    val focusedAppId: String get() = focused?.app?.id ?: "finder"
    val focusedAppName: String get() = focused?.app?.name ?: "Files"

    /** Apps with at least one window, most recently used first. */
    val runningApps: List<BuiltinApp>
        get() = windows.asReversed().map { it.app }.distinctBy { it.id }

    fun windowsOf(appId: String) = windows.filter { it.app.id == appId }

    fun isRunning(appId: String) = windows.any { it.app.id == appId }

    // ---------------------------------------------------------------- windows

    fun open(appId: String, args: Map<String, String> = emptyMap()): WindowState? {
        val app = AppRegistry[appId] ?: return null
        closeTransientOverlays()
        app.launcher?.let { it(); return null }
        if (app.singleWindow) {
            windowsOf(appId).firstOrNull()?.let { existing ->
                if (args.isNotEmpty()) existing.args = args
                focus(existing)
                return existing
            }
        }
        val w = WindowState(nextId++, app, args)
        placeNewWindow(w)
        w.space = currentSpace
        windows.add(w)
        focusedId = w.id
        dockBounce = "app:$appId"
        return w
    }

    /** Opens a new window, or focuses the most recent one if the app is already running. */
    fun launch(appId: String) {
        val app = AppRegistry[appId] ?: return
        if (app.launcher != null) { open(appId); return }
        val existing = windows.lastOrNull { it.app.id == appId && it.space == currentSpace }
            ?: windows.lastOrNull { it.app.id == appId }
        if (existing != null) {
            closeTransientOverlays()
            focus(existing)
        } else open(appId)
    }

    private fun placeNewWindow(w: WindowState) {
        val top = menuBarHeight
        val availW = areaWidth
        val availH = areaHeight - top - dockReserve()
        w.width = w.app.defaultWidth.coerceAtMost(availW - 16f).coerceAtLeast(w.app.minWidth.coerceAtMost(availW))
        w.height = w.app.defaultHeight.coerceAtMost(availH - 16f).coerceAtLeast(w.app.minHeight.coerceAtMost(availH))
        val cascade = (windows.count { it.space == currentSpace && !it.minimized } % 8) * 26f
        w.x = ((availW - w.width) / 2f + cascade - 60f).coerceIn(0f, (availW - w.width).coerceAtLeast(0f))
        w.y = (top + (availH - w.height) / 2.4f + cascade - 40f).coerceIn(top, (top + availH - w.height).coerceAtLeast(top))
    }

    /** Space at the bottom reserved for the Dock, in points. */
    fun dockReserve(): Float {
        val s = Mac.settings
        return if (s.dockAutoHide || s.dockPosition != "bottom") 4f else s.dockSize + 18f
    }

    fun dockSideReserve(): Float {
        val s = Mac.settings
        return if (s.dockAutoHide || s.dockPosition == "bottom") 0f else s.dockSize + 18f
    }

    fun focus(w: WindowState) {
        if (w.space != currentSpace) currentSpace = w.space
        w.minimized = false
        showDesktop = false
        if (windows.lastOrNull() !== w) {
            windows.remove(w)
            windows.add(w)
        }
        focusedId = w.id
    }

    fun requestClose(w: WindowState) {
        if (w.onCloseRequest?.invoke() == false) return
        close(w)
    }

    fun close(w: WindowState) {
        w.closing = true
    }

    /** Called by the window composable once its closing animation finished. */
    fun finishClose(w: WindowState) {
        windows.remove(w)
        try { w.onDestroy?.invoke() } catch (_: Throwable) { }
        if (focusedId == w.id) focusTopmost()
    }

    fun focusTopmost() {
        focusedId = windows.lastOrNull { !it.minimized && it.space == currentSpace && !it.closing }?.id
    }

    fun minimize(w: WindowState) {
        w.minimized = true
        if (focusedId == w.id) focusTopmost()
    }

    fun toggleZoom(w: WindowState) {
        if (w.fullscreen) { toggleFullscreen(w); return }
        if (w.zoomed) {
            w.restoreBounds?.let { b -> w.x = b[0]; w.y = b[1]; w.width = b[2]; w.height = b[3] }
            w.zoomed = false
        } else {
            w.restoreBounds = floatArrayOf(w.x, w.y, w.width, w.height)
            val side = dockSideReserve()
            w.x = if (Mac.settings.dockPosition == "left") side else 0f
            w.y = menuBarHeight
            w.width = areaWidth - side
            w.height = areaHeight - menuBarHeight - dockReserve()
            w.zoomed = true
        }
    }

    fun toggleFullscreen(w: WindowState) {
        if (!w.app.resizable) return
        if (w.fullscreen) {
            w.fullscreen = false
        } else {
            w.fullscreen = true
            focus(w)
        }
    }

    enum class Tile { Left, Right, Top, Bottom, Fill, Center }

    fun tile(w: WindowState, t: Tile) {
        if (!w.zoomed && w.restoreBounds == null) w.restoreBounds = floatArrayOf(w.x, w.y, w.width, w.height)
        val side = dockSideReserve()
        val left = if (Mac.settings.dockPosition == "left") side else 0f
        val fullW = areaWidth - side
        val top = menuBarHeight
        val fullH = areaHeight - top - dockReserve()
        when (t) {
            Tile.Left -> { w.x = left; w.y = top; w.width = fullW / 2; w.height = fullH }
            Tile.Right -> { w.x = left + fullW / 2; w.y = top; w.width = fullW / 2; w.height = fullH }
            Tile.Top -> { w.x = left; w.y = top; w.width = fullW; w.height = fullH / 2 }
            Tile.Bottom -> { w.x = left; w.y = top + fullH / 2; w.width = fullW; w.height = fullH / 2 }
            Tile.Fill -> { w.x = left; w.y = top; w.width = fullW; w.height = fullH }
            Tile.Center -> {
                w.width = w.width.coerceAtMost(fullW); w.height = w.height.coerceAtMost(fullH)
                w.x = left + (fullW - w.width) / 2; w.y = top + (fullH - w.height) / 2
            }
        }
        w.zoomed = t == Tile.Fill
        focus(w)
    }

    fun unsnapForDrag(w: WindowState, pointerXInWindow: Float): Float {
        // When dragging a tiled/zoomed window, restore its size and keep it under the pointer.
        val b = w.restoreBounds ?: return pointerXInWindow
        val ratio = (pointerXInWindow / w.width).coerceIn(0f, 1f)
        w.width = b[2]; w.height = b[3]
        w.zoomed = false
        w.restoreBounds = null
        return ratio * w.width
    }

    fun quitApp(appId: String) {
        windowsOf(appId).forEach { requestClose(it) }
    }

    fun hideApp(appId: String) {
        windowsOf(appId).forEach { it.minimized = true }
        focusTopmost()
    }

    fun hideOthers(appId: String) {
        windows.filter { it.app.id != appId }.forEach { it.minimized = true }
    }

    fun showAll() { windows.forEach { it.minimized = false } }

    fun moveToSpace(w: WindowState, space: Int) {
        while (space >= spaceCount) spaceCount++
        w.space = space
        if (focusedId == w.id) focusTopmost()
    }

    fun switchSpace(index: Int) {
        if (index < 0 || index >= spaceCount) return
        currentSpace = index
        focusTopmost()
    }

    fun addSpace() { if (spaceCount < 9) spaceCount++ }

    fun removeSpace(index: Int) {
        if (spaceCount <= 1) return
        windows.forEach { if (it.space == index) it.space = (index - 1).coerceAtLeast(0) else if (it.space > index) it.space-- }
        spaceCount--
        if (currentSpace >= spaceCount) currentSpace = spaceCount - 1
        focusTopmost()
    }

    fun closeTransientOverlays() {
        spotlightOpen = false
        launchpadOpen = false
        overviewOpen = false
        controlCenterOpen = false
        notificationCenterOpen = false
        openMenu = null
        contextMenu = null
    }

    // ---------------------------------------------------------------- dialogs

    fun alert(title: String, message: String = "") {
        dialog = DialogSpec(title, message, buttons = listOf(DialogButton("OK", primary = true)))
    }

    fun confirm(title: String, message: String, ok: String = "OK", destructive: Boolean = false, onOk: () -> Unit) {
        dialog = DialogSpec(
            title, message,
            buttons = listOf(DialogButton("Cancel"), DialogButton(ok, primary = !destructive, destructive = destructive) { onOk() }),
        )
    }

    fun prompt(title: String, message: String = "", initial: String = "", ok: String = "OK", placeholder: String = "", secure: Boolean = false, onOk: (String) -> Unit) {
        dialog = DialogSpec(
            title, message, input = initial, placeholder = placeholder, secure = secure,
            buttons = listOf(DialogButton("Cancel"), DialogButton(ok, primary = true) { onOk(it) }),
        )
    }

    fun showContextMenu(position: Offset, items: List<MenuEntry>) {
        openMenu = null
        contextMenu = ContextMenuState(position, items)
    }

    private var bannerSeq = 0L
    fun banner(title: String, text: String, appLabel: String = "MacDroid", onClick: (() -> Unit)? = null) {
        val b = Banner(++bannerSeq, title, text, appLabel, onClick)
        banners.add(0, b)
        while (banners.size > 3) banners.removeAt(banners.lastIndex)
        Mac.main.postDelayed({ banners.remove(b) }, 5000)
    }

    // ---------------------------------------------------------------- files

    fun openFile(file: File) {
        if (file.isDirectory) { open("finder", mapOf("path" to file.absolutePath)); return }
        when (FileKinds.kindOf(file)) {
            FileKind.Text, FileKind.Code -> open("textedit", mapOf("path" to file.absolutePath))
            FileKind.Image, FileKind.Pdf -> open("preview", mapOf("path" to file.absolutePath))
            FileKind.Audio -> { Mac.music.playFile(file); launch("music") }
            FileKind.Web -> open("browser", mapOf("url" to "file://${file.absolutePath}"))
            FileKind.Archive -> confirm("Expand “${file.name}”?", "The archive will be expanded next to the original file.", "Expand") {
                runCatching { Mac.files.unzip(file) }.onFailure { alert("Couldn’t expand archive", it.message ?: "") }
            }
            else -> Mac.androidApps.openWithAndroid(file)
        }
    }

    // ---------------------------------------------------------------- keyboard

    private fun isCmd(e: KeyEvent): Boolean = e.isMetaPressed || (Mac.settings.ctrlAsCommand && e.isCtrlPressed)

    /**
     * Global shortcut handling. Returns true if the event was consumed.
     * Called by every host before the event reaches the view hierarchy.
     */
    /** Modifier keys currently held on a hardware keyboard (for ⌘/⇧-click multi-selection). */
    var heldCmd by mutableStateOf(false)
        private set
    var heldShift by mutableStateOf(false)
        private set

    fun handleKey(e: KeyEvent): Boolean {
        val code = e.keyCode
        heldCmd = e.isMetaPressed || e.isCtrlPressed
        heldShift = e.isShiftPressed
        if (e.action == KeyEvent.ACTION_UP) {
            if (switcherIndex != null && (code == KeyEvent.KEYCODE_META_LEFT || code == KeyEvent.KEYCODE_META_RIGHT ||
                    code == KeyEvent.KEYCODE_CTRL_LEFT || code == KeyEvent.KEYCODE_CTRL_RIGHT)) {
                commitSwitcher(); return true
            }
            return false
        }
        if (e.action != KeyEvent.ACTION_DOWN) return false
        if (locked || booting) return false

        val cmd = isCmd(e)
        val shift = e.isShiftPressed
        val ctrl = e.isCtrlPressed
        val alt = e.isAltPressed

        // Mission Control, Spaces and other control-key combos (checked before Command).
        if (ctrl && !e.isMetaPressed) {
            when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> { overviewOpen = !overviewOpen; return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { overviewOpen = false; return true }
                KeyEvent.KEYCODE_DPAD_LEFT -> { switchSpace(currentSpace - 1); return true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { switchSpace(currentSpace + 1); return true }
            }
            if (code in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 && !shift) {
                switchSpace(code - KeyEvent.KEYCODE_1); return true
            }
        }
        when (code) {
            KeyEvent.KEYCODE_F3 -> { overviewOpen = !overviewOpen; return true }
            KeyEvent.KEYCODE_F4 -> { launchpadOpen = !launchpadOpen; return true }
            KeyEvent.KEYCODE_ESCAPE -> {
                if (dialog != null) { dialog = null; return true }
                if (contextMenu != null || openMenu != null || spotlightOpen || launchpadOpen || overviewOpen ||
                    controlCenterOpen || notificationCenterOpen || forceQuitOpen || switcherIndex != null) {
                    closeTransientOverlays(); forceQuitOpen = false; switcherIndex = null
                    return true
                }
                focused?.let { if (it.fullscreen) { toggleFullscreen(it); return true } }
                return false
            }
        }
        if (!cmd) return false

        // App switcher
        if (code == KeyEvent.KEYCODE_TAB || code == KeyEvent.KEYCODE_GRAVE && switcherIndex != null) {
            val n = runningApps.size
            if (n == 0) return true
            val cur = switcherIndex
            switcherIndex = if (cur == null) (if (n > 1) 1 else 0) else ((cur + if (shift) -1 else 1) % n + n) % n
            return true
        }
        if (switcherIndex != null) {
            when (code) {
                KeyEvent.KEYCODE_Q -> { runningApps.getOrNull(switcherIndex!!)?.let { quitApp(it.id) }; return true }
                KeyEvent.KEYCODE_H -> { runningApps.getOrNull(switcherIndex!!)?.let { hideApp(it.id) }; return true }
            }
        }

        // System-wide shortcuts
        when {
            code == KeyEvent.KEYCODE_SPACE && !shift -> { val o = !spotlightOpen; closeTransientOverlays(); spotlightOpen = o; return true }
            code == KeyEvent.KEYCODE_SPACE && shift -> { open("finder"); return true }
            code == KeyEvent.KEYCODE_3 && shift || code == KeyEvent.KEYCODE_4 && shift -> { screenshotTaker?.invoke(); return true }
            code == KeyEvent.KEYCODE_Q && ctrl && e.isMetaPressed -> { lock(); return true }
            code == KeyEvent.KEYCODE_ESCAPE && alt -> { forceQuitOpen = true; return true }
            code == KeyEvent.KEYCODE_D && alt -> { Mac.settings.dockAutoHide = !Mac.settings.dockAutoHide; return true }
            code == KeyEvent.KEYCODE_F11 || code == KeyEvent.KEYCODE_F && ctrl && e.isMetaPressed -> {
                focused?.let { toggleFullscreen(it) }; return true
            }
        }

        // Shortcuts declared in the focused app's menus take precedence over the generic ones.
        val w = focused
        if (w != null && !w.minimized) {
            val items = w.menus.flatMap { it.items() }.flattenItems()
            val hit = items.firstOrNull { it.enabled && it.shortcut?.let { s -> matches(s, e) } == true }
            if (hit != null) { hit.action(); return true }
        }

        when (code) {
            KeyEvent.KEYCODE_W -> { if (alt) focused?.app?.id?.let { a -> windowsOf(a).forEach { requestClose(it) } } else focused?.let { requestClose(it) }; return true }
            KeyEvent.KEYCODE_Q -> { focused?.app?.id?.let { quitApp(it) }; return true }
            KeyEvent.KEYCODE_M -> { focused?.let { minimize(it) }; return true }
            KeyEvent.KEYCODE_H -> { if (alt) focused?.app?.id?.let { hideOthers(it) } else focused?.app?.id?.let { hideApp(it) }; return true }
            KeyEvent.KEYCODE_N -> { if (!shift) { open(focused?.app?.id ?: "finder"); return true } else { open("finder"); return true } }
            KeyEvent.KEYCODE_COMMA -> { open("settings"); return true }
            KeyEvent.KEYCODE_GRAVE -> { cycleWindowsOfFocusedApp(); return true }
            KeyEvent.KEYCODE_F3 -> { showDesktop = !showDesktop; return true }
            KeyEvent.KEYCODE_DPAD_LEFT -> if (ctrl && e.isMetaPressed) { focused?.let { tile(it, Tile.Left) }; return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (ctrl && e.isMetaPressed) { focused?.let { tile(it, Tile.Right) }; return true }
        }
        return false
    }

    private fun matches(s: Shortcut, e: KeyEvent): Boolean {
        if (s.key != e.keyCode) return false
        if (s.shift != e.isShiftPressed) return false
        if (s.alt != e.isAltPressed) return false
        val cmdPressed = isCmd(e)
        if (s.cmd != cmdPressed) return false
        if (s.ctrl && !e.isCtrlPressed) return false
        return true
    }

    private fun commitSwitcher() {
        val i = switcherIndex ?: return
        switcherIndex = null
        val app = runningApps.getOrNull(i) ?: return
        val win = windows.lastOrNull { it.app.id == app.id } ?: return
        windowsOf(app.id).forEach { it.minimized = false }
        focus(win)
    }

    fun cycleWindowsOfFocusedApp() {
        val f = focused ?: return
        val list = windows.filter { it.app.id == f.app.id && !it.minimized }
        if (list.size < 2) return
        focus(list.first())
    }

    fun lock() {
        closeTransientOverlays()
        locked = true
    }
}
