package com.macdroid.ui.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.macdroid.core.DesktopController.Tile
import com.macdroid.core.Mac
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuEntry
import com.macdroid.core.MenuItem
import com.macdroid.core.TitlebarStyle
import com.macdroid.core.WindowState
import com.macdroid.ui.components.T
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.components.rememberHoverState
import com.macdroid.ui.theme.MacTheme
import kotlin.math.roundToInt

object WindowUi {
    /** Tiling target shown while a window is dragged to a screen edge. */
    var snapPreview by mutableStateOf<Tile?>(null)
    const val STANDARD_TITLE = 28f
    const val UNIFIED_TITLE = 52f
}

private val WindowShape = RoundedCornerShape(10.dp)

fun windowMenuItems(w: WindowState): List<MenuEntry> {
    val d = Mac.desktop
    val spaces = (0 until d.spaceCount).filter { it != w.space }.map { s ->
        MenuItem("Desktop ${s + 1}") { d.moveToSpace(w, s) }
    } + MenuItem("New Desktop") { d.addSpace(); d.moveToSpace(w, d.spaceCount - 1) }
    return listOf(
        MenuItem("Minimize") { d.minimize(w) },
        MenuItem(if (w.zoomed) "Restore Size" else "Zoom") { d.toggleZoom(w) },
        MenuItem(if (w.fullscreen) "Exit Full Screen" else "Enter Full Screen", enabled = w.app.resizable) { d.toggleFullscreen(w) },
        MenuDivider,
        MenuItem("Tile Window to Left of Screen") { d.tile(w, Tile.Left) },
        MenuItem("Tile Window to Right of Screen") { d.tile(w, Tile.Right) },
        MenuItem("Fill Screen") { d.tile(w, Tile.Fill) },
        MenuItem("Center") { d.tile(w, Tile.Center) },
        MenuDivider,
        MenuItem("Move to", submenu = spaces),
        MenuDivider,
        MenuItem("Close Window") { d.requestClose(w) },
    )
}

/** One application window. Drawn for every window so app state survives space switches. */
@Composable
fun DesktopWindow(w: WindowState) {
    val d = Mac.desktop
    val c = MacTheme.colors
    val density = LocalDensity.current
    val focused = d.focusedId == w.id
    val visibleSpace = w.space == d.currentSpace && !d.showDesktop

    // Open / close animation
    LaunchedEffect(w.closing) {
        if (w.closing) {
            w.presence.animateTo(0f, tween(140))
            d.finishClose(w)
        } else if (w.presence.value < 1f) {
            w.presence.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        }
    }
    // Minimize ("genie"-like) animation
    val mini = remember { Animatable(if (w.minimized) 1f else 0f) }
    LaunchedEffect(w.minimized) { mini.animateTo(if (w.minimized) 1f else 0f, tween(if (Mac.settings.minimizeEffect == "genie") 340 else 220)) }

    val hidden = !visibleSpace || (w.minimized && !mini.isRunning) || (mini.value >= 0.999f)
    val full = w.fullscreen
    val x = if (full) 0f else w.x
    val y = if (full) 0f else w.y
    val width = if (full) d.areaWidth else w.width
    val height = if (full) d.areaHeight else w.height

    val layer = rememberGraphicsLayer()
    DisposableEffect(layer) {
        w.previewLayer = layer
        onDispose { if (w.previewLayer === layer) w.previewLayer = null }
    }

    Box(
        Modifier
            .zIndex(if (full) 1f else 0f)
            .offset { if (hidden) IntOffset(-100_000, -100_000) else IntOffset(x.dp.roundToPx(), y.dp.roundToPx()) }
            .size(width.dp, height.dp)
            .graphicsLayer {
                val p = w.presence.value
                val m = mini.value
                val genie = Mac.settings.minimizeEffect == "genie"
                alpha = (p * (1f - m * 0.7f)).coerceIn(0f, 1f)
                val s = 0.94f + 0.06f * p
                scaleX = s * (1f - m * (if (genie) 0.96f else 0.88f))
                scaleY = s * (1f - m * 0.9f)
                transformOrigin = TransformOrigin(0.5f, 1f)
                if (m > 0f) {
                    // Fly toward the Dock.
                    val targetX = d.areaWidth * 0.72f - (x + width / 2)
                    val targetY = d.areaHeight - (y + height)
                    translationX = targetX.dp.toPx() * m
                    translationY = targetY.dp.toPx() * m
                }
            }
            .pointerInput(w.id) {
                // Any press inside a window focuses it.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (d.focusedId != w.id || d.windows.lastOrNull() !== w) d.focus(w)
                    d.contextMenu = null; d.openMenu = null
                }
            },
    ) {
        val shadowElevation = if (full) 0.dp else if (focused) 26.dp else 10.dp
        Box(
            Modifier
                .fillMaxSize()
                .shadow(shadowElevation, if (full) RoundedCornerShape(0.dp) else WindowShape, ambientColor = c.shadow, spotColor = c.shadow)
                .clip(if (full) RoundedCornerShape(0.dp) else WindowShape)
                .background(c.window)
                .drawWithContent {
                    // Record into a layer so Mission Control can show live thumbnails. Software
                    // canvases (screenshots) can't draw render nodes, so draw directly there.
                    if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    } else drawContent()
                }
                .border(0.5.dp, if (c.dark) Color(0x55FFFFFF) else Color(0x33000000), if (full) RoundedCornerShape(0.dp) else WindowShape),
        ) {
            Column(Modifier.fillMaxSize()) {
                if (w.app.titlebar == TitlebarStyle.Standard) TitleBar(w, focused)
                Box(Modifier.fillMaxWidth().weight(1f)) { w.app.content(w) }
            }
            TrafficLights(w, focused, Modifier.padding(start = 12.dp, top = if (w.app.titlebar == TitlebarStyle.Unified) 19.dp else 8.dp))
        }
        if (!full && w.app.resizable) ResizeHandles(w)
    }
}

@Composable
private fun TitleBar(w: WindowState, focused: Boolean) {
    val c = MacTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .height(WindowUi.STANDARD_TITLE.dp)
            .background(c.titlebar)
            .windowDrag(w)
            .contextMenu { windowMenuItems(w) },
        contentAlignment = Alignment.Center,
    ) {
        T(w.title, Modifier.padding(horizontal = 84.dp), size = 13.sp, weight = FontWeight.SemiBold,
            color = if (focused) c.text else c.textTertiary)
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(0.5.dp).background(c.separator))
    }
}

/**
 * Toolbar for apps using [TitlebarStyle.Unified]: a 52pt band that moves the window
 * when dragged and leaves room for the traffic lights.
 */
@Composable
fun WindowToolbar(w: WindowState, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = MacTheme.colors
    Box(
        modifier
            .fillMaxWidth()
            .height(WindowUi.UNIFIED_TITLE.dp)
            .background(c.titlebar)
            .windowDrag(w),
    ) {
        Row(Modifier.fillMaxSize().padding(start = 84.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, content = content)
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(0.5.dp).background(c.separator))
    }
}

/** Drag to move; double-click to zoom; edge snapping. */
fun Modifier.windowDrag(w: WindowState): Modifier = this
    .pointerInput(w.id, "tap") {
        detectTapGestures(onDoubleTap = { Mac.desktop.toggleZoom(w) })
    }
    .pointerInput(w.id, "drag") {
        val d = Mac.desktop
        var grabX = 0f
        detectDragGestures(
            onDragStart = { pos ->
                grabX = pos.x
                d.focus(w)
                if (w.fullscreen) return@detectDragGestures
                if (w.zoomed || w.restoreBounds != null) {
                    val nx = d.unsnapForDrag(w, pos.x / density)
                    w.x = w.x + pos.x / density - nx
                }
            },
            onDragEnd = {
                WindowUi.snapPreview?.let { d.tile(w, it) }
                WindowUi.snapPreview = null
            },
            onDragCancel = { WindowUi.snapPreview = null },
        ) { change, drag ->
            if (w.fullscreen) return@detectDragGestures
            change.consume()
            val dx = drag.x / density
            val dy = drag.y / density
            w.x = (w.x + dx).coerceIn(-w.width + 80f, d.areaWidth - 80f)
            w.y = (w.y + dy).coerceIn(d.menuBarHeight, d.areaHeight - 40f)
            // Pointer position on the desktop, for edge snapping.
            val px = w.x + change.position.x / density
            val py = w.y + change.position.y / density
            WindowUi.snapPreview = when {
                px <= 3f -> Tile.Left
                px >= d.areaWidth - 3f -> Tile.Right
                py <= d.menuBarHeight + 2f && w.y <= d.menuBarHeight + 0.5f -> Tile.Fill
                else -> null
            }
            @Suppress("UNUSED_VALUE")
            grabX = change.position.x
        }
    }

@Composable
private fun TrafficLights(w: WindowState, focused: Boolean, modifier: Modifier) {
    val d = Mac.desktop
    val c = MacTheme.colors
    val (source, hovered) = rememberHoverState()
    val inactive = if (c.dark) Color(0xFF59595C) else Color(0xFFCDCDCF)
    val colors = listOf(Color(0xFFFF5F57), Color(0xFFFEBC2E), Color(0xFF28C840))
    Row(modifier.hoverable(source), verticalAlignment = Alignment.CenterVertically) {
        colors.forEachIndexed { i, col ->
            val active = focused || hovered
            val enabled = i != 2 || w.app.resizable
            Box(
                Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(if (active && enabled) col else inactive)
                    .border(0.5.dp, Color(0x26000000), CircleShape)
                    .clickable(enabled = enabled) {
                        when (i) {
                            0 -> d.requestClose(w)
                            1 -> d.minimize(w)
                            2 -> d.toggleZoom(w)
                        }
                    }
                    .then(if (i == 2) Modifier.contextMenu { windowMenuItems(w) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (hovered && enabled) {
                    Canvas(Modifier.size(7.dp)) {
                        val g = Color(0x99000000)
                        val sw = 1.3.dp.toPx()
                        when (i) {
                            0 -> {
                                drawLine(g, Offset(0f, 0f), Offset(size.width, size.height), sw, StrokeCap.Round)
                                drawLine(g, Offset(size.width, 0f), Offset(0f, size.height), sw, StrokeCap.Round)
                            }
                            1 -> drawLine(g, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), sw, StrokeCap.Round)
                            2 -> {
                                drawLine(g, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), sw, StrokeCap.Round)
                                drawLine(g, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), sw, StrokeCap.Round)
                            }
                        }
                    }
                } else if (i == 0 && w.documentEdited) {
                    Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0x88000000)))
                }
            }
            if (i < 2) Spacer(Modifier.width(8.dp))
        }
    }
}

private data class Edge(val l: Boolean, val t: Boolean, val r: Boolean, val b: Boolean, val icon: Int)

@Composable
private fun BoxScope.ResizeHandles(w: WindowState) {
    val e = 6.dp
    val corner = 14.dp
    @Composable
    fun handle(edge: Edge, modifier: Modifier) {
        Box(
            modifier
                .pointerHoverIcon(PointerIcon(edge.icon))
                .pointerInput(w.id, edge) {
                    val d = Mac.desktop
                    detectDragGestures(onDragStart = { d.focus(w); w.zoomed = false }) { change, drag ->
                        change.consume()
                        val dx = drag.x / density
                        val dy = drag.y / density
                        val minW = w.app.minWidth; val minH = w.app.minHeight
                        if (edge.r) w.width = (w.width + dx).coerceIn(minW, d.areaWidth)
                        if (edge.b) w.height = (w.height + dy).coerceIn(minH, d.areaHeight - d.menuBarHeight)
                        if (edge.l) {
                            val nw = (w.width - dx).coerceIn(minW, d.areaWidth)
                            w.x += w.width - nw; w.width = nw
                        }
                        if (edge.t) {
                            val nh = (w.height - dy).coerceIn(minH, d.areaHeight)
                            val ny = w.y + w.height - nh
                            if (ny >= d.menuBarHeight) { w.y = ny; w.height = nh }
                        }
                    }
                },
        )
    }
    val h = android.view.PointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW
    val v = android.view.PointerIcon.TYPE_VERTICAL_DOUBLE_ARROW
    val tlbr = android.view.PointerIcon.TYPE_TOP_LEFT_DIAGONAL_DOUBLE_ARROW
    val trbl = android.view.PointerIcon.TYPE_TOP_RIGHT_DIAGONAL_DOUBLE_ARROW
    handle(Edge(false, false, true, false, h), Modifier.align(Alignment.CenterEnd).width(e).fillMaxHeight().padding(vertical = corner))
    handle(Edge(true, false, false, false, h), Modifier.align(Alignment.CenterStart).width(e).fillMaxHeight().padding(vertical = corner))
    handle(Edge(false, false, false, true, v), Modifier.align(Alignment.BottomCenter).height(e).fillMaxWidth().padding(horizontal = corner))
    handle(Edge(false, true, false, false, v), Modifier.align(Alignment.TopCenter).height(4.dp).fillMaxWidth().padding(horizontal = 90.dp))
    handle(Edge(false, false, true, true, tlbr), Modifier.align(Alignment.BottomEnd).size(corner))
    handle(Edge(true, false, false, true, trbl), Modifier.align(Alignment.BottomStart).size(corner))
    handle(Edge(true, true, false, false, tlbr), Modifier.align(Alignment.TopStart).size(8.dp))
    handle(Edge(false, true, true, false, trbl), Modifier.align(Alignment.TopEnd).size(8.dp))
}

/** Translucent preview of where a dragged window will tile. */
@Composable
fun SnapPreviewOverlay() {
    val t = WindowUi.snapPreview ?: return
    val d = Mac.desktop
    val c = MacTheme.colors
    val top = d.menuBarHeight
    val h = d.areaHeight - top - d.dockReserve()
    val (x, w) = when (t) {
        Tile.Left -> 0f to d.areaWidth / 2
        Tile.Right -> d.areaWidth / 2 to d.areaWidth / 2
        else -> 0f to d.areaWidth
    }
    Box(
        Modifier
            .offset { IntOffset((x + 6).dp.roundToPx(), (top + 6).dp.roundToPx()) }
            .size((w - 12).dp, (h - 12).dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.accent.copy(alpha = 0.18f))
            .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
    )
}

@Suppress("unused")
private fun Float.r() = roundToInt()
