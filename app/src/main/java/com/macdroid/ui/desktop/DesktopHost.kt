package com.macdroid.ui.desktop

import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.drawToBitmap
import com.macdroid.core.Mac
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.ui.components.T
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.icons.FileIcon
import com.macdroid.ui.theme.MacDroidTheme
import com.macdroid.ui.theme.isDarkAppearance
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Logical desktop width ("looks like") for a surface of the given pixel size. */
fun logicalWidthFor(pxW: Int, pxH: Int, baseDensity: Float, external: Boolean): Float {
    val s = Mac.settings
    val chosen = if (external) s.externalLooksLike else s.phoneLooksLike
    if (chosen > 0) return chosen.toFloat()
    val dpW = pxW / baseDensity
    return if (external) {
        when {
            pxW >= 3200 -> 1920f
            pxW >= 2400 -> 1680f
            pxW >= 1800 -> 1440f
            pxW >= 1200 -> 1152f
            else -> maxOf(dpW, 900f)
        }
    } else {
        if (pxW >= pxH) maxOf(dpW, 900f) else maxOf(dpW, 420f)
    }
}

/**
 * Root of the desktop. Used by every host: the phone activity, the external-display
 * overlay/presentation and the native external-display activity.
 */
@Composable
fun DesktopHost(external: Boolean) {
    MacDroidTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val base = LocalDensity.current
            val pxW = constraints.maxWidth
            val pxH = constraints.maxHeight
            val logicalW = logicalWidthFor(pxW, pxH, base.density, external)
            val scaled = Density(pxW / logicalW, 1f)
            val windowInfo = LocalWindowInfo.current
            val focusedInfo = remember(windowInfo, external) {
                if (!external) windowInfo else object : WindowInfo by windowInfo {
                    // The external surface never holds input focus (the phone does), but text
                    // fields there should still show a caret and accept typed keys.
                    override val isWindowFocused: Boolean get() = true
                }
            }
            CompositionLocalProvider(LocalDensity provides scaled, LocalWindowInfo provides focusedInfo) {
                val d = Mac.desktop
                val areaW = pxW / scaled.density
                val areaH = pxH / scaled.density
                SideEffect {
                    if (d.areaWidth != areaW || d.areaHeight != areaH) {
                        d.areaWidth = areaW; d.areaHeight = areaH
                        clampWindows()
                    }
                }
                HostHooks(external)
                DesktopContent(external)
            }
        }
    }
}

private fun clampWindows() {
    val d = Mac.desktop
    d.windows.forEach { w ->
        if (w.zoomed) { w.zoomed = false; d.toggleZoom(w) }
        w.width = w.width.coerceAtMost(d.areaWidth)
        w.height = w.height.coerceAtMost(d.areaHeight - d.menuBarHeight)
        w.x = w.x.coerceIn(-w.width + 80f, (d.areaWidth - 80f).coerceAtLeast(0f))
        w.y = w.y.coerceIn(d.menuBarHeight, (d.areaHeight - 40f).coerceAtLeast(d.menuBarHeight))
    }
}

@Composable
private fun HostHooks(external: Boolean) {
    val d = Mac.desktop
    val view = LocalView.current
    DisposableEffect(view, external) {
        d.keyTarget = view
        d.screenshotTaker = { takeScreenshot(view) }
        onDispose {
            if (d.keyTarget === view) d.keyTarget = null
        }
    }
}

fun takeScreenshot(view: View) {
    val d = Mac.desktop
    val bmp: Bitmap = try { view.drawToBitmap() } catch (e: Exception) { d.alert("Screenshot failed", e.message ?: ""); return }
    d.screenshotFlash++
    fileOp("Screenshot") {
        val name = "Screenshot ${SimpleDateFormat("yyyy-MM-dd 'at' HH.mm.ss", Locale.US).format(Date())}.png"
        val target = File(Mac.files.desktop, name)
        FileOutputStream(target).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Mac.main.post { d.banner("Screenshot", "Saved “$name” to the Desktop.") }
    }
}

@Composable
private fun DesktopContent(external: Boolean) {
    val d = Mac.desktop
    val s = Mac.settings
    val dark = isDarkAppearance()
    var lastInput by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.autoLockMinutes) {
        while (s.autoLockMinutes > 0) {
            delay(15_000)
            if (!d.locked && System.currentTimeMillis() - lastInput > s.autoLockMinutes * 60_000L) d.lock()
        }
    }
    val fullscreen = d.focused?.let { it.fullscreen && !it.minimized && it.space == d.currentSpace } == true

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) { awaitPointerEvent(PointerEventPass.Initial); lastInput = System.currentTimeMillis() }
                }
            },
    ) {
        WallpaperView(dark = dark)
        if (s.showDesktopIcons) DesktopIcons()
        else Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { d.closeTransientOverlays() }.contextMenu { desktopMenu() })

        // Windows (all spaces are composed so app state survives switching).
        Box(Modifier.fillMaxSize()) {
            for (w in d.windows) androidx.compose.runtime.key(w.id) { DesktopWindow(w) }
        }
        SnapPreviewOverlay()

        if (!fullscreen) MenuBar()
        DockLayer()
        BannersLayer()

        if (d.overviewOpen) OverviewOverlay()
        if (d.launchpadOpen) LaunchpadOverlay()
        if (d.controlCenterOpen) ControlCenterOverlay()
        if (d.notificationCenterOpen) NotificationCenterOverlay()
        if (d.spotlightOpen) SpotlightOverlay()
        OpenMenuLayer()
        ContextMenuLayer()
        AppSwitcherOverlay()
        ForceQuitOverlay()
        DialogLayer()
        if (d.locked) LockScreen()
        if (d.booting) BootScreen()
        ScreenshotFlash()
        if (external) VirtualCursor()
    }
}

private fun desktopMenu(): List<com.macdroid.core.MenuEntry> {
    val d = Mac.desktop
    val s = Mac.settings
    return folderMenu(Mac.files.desktop) + listOf(
        MenuDivider,
        MenuItem("Change Wallpaper…") { d.open("settings", mapOf("section" to "wallpaper")) },
        MenuItem("Show Desktop Icons", checked = s.showDesktopIcons) { s.showDesktopIcons = !s.showDesktopIcons },
        MenuItem("Mission Control") { d.overviewOpen = true },
    )
}

@Composable
private fun DesktopIcons() {
    val d = Mac.desktop
    val rev = Mac.files.revision
    var selected by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableLongStateOf(0L) }
    // Pick up files added by other apps.
    LaunchedEffect(Unit) { while (true) { delay(4000); tick++ } }
    val files = remember(rev, tick) { runCatching { Mac.files.list(Mac.files.desktop, false) }.getOrDefault(emptyList()) }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, null) { selected = null; d.closeTransientOverlays() }
            .contextMenu { desktopMenu() },
    ) {
        val cellW = 92f
        val cellH = 92f
        val top = d.menuBarHeight + 10f
        val rows = ((d.areaHeight - top - d.dockReserve()) / cellH).toInt().coerceAtLeast(1)
        files.forEachIndexed { i, f ->
            val col = i / rows
            val row = i % rows
            val x = d.areaWidth - 10f - cellW * (col + 1) - d.dockSideReserve().let { if (Mac.settings.dockPosition == "right") it else 0f }
            val y = top + row * cellH
            val isSel = selected == f.path
            Column(
                Modifier
                    .offset { IntOffset(x.dp.roundToPx(), y.dp.roundToPx()) }
                    .width(cellW.dp)
                    .pointerInput(f.path) {
                        detectTapGestures(
                            onTap = { selected = f.path },
                            onDoubleTap = { selected = f.path; d.openFile(f) },
                        )
                    }
                    .contextMenu { selected = f.path; fileMenu(listOf(f)) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(6.dp)).background(if (isSel) Color(0x55000000) else Color.Transparent).padding(3.dp),
                ) { FileIcon(f, 56.dp) }
                T(
                    f.name,
                    Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSel) MacThemeAccent() else Color.Transparent)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    size = 12.sp, color = Color.White, weight = FontWeight.Medium, maxLines = 2,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(
                        textAlign = TextAlign.Center,
                        shadow = androidx.compose.ui.graphics.Shadow(Color(0xAA000000), Offset(0f, 1f), 3f),
                    ),
                )
            }
        }
    }
}

@Composable
private fun MacThemeAccent(): Color = com.macdroid.ui.theme.MacTheme.colors.accent

/** Arrow cursor drawn for the phone-trackpad pointer on an external display. */
@Composable
private fun VirtualCursor() {
    val p = Mac.displays.pointer
    if (!p.visible) return
    val density = LocalDensity.current
    Canvas(
        Modifier
            .graphicsLayer {
                translationX = p.x
                translationY = p.y
            }
            .size(22.dp),
    ) {
        val u = size.width / 22f
        val path = Path().apply {
            moveTo(1f * u, 1f * u)
            lineTo(1f * u, 17f * u)
            lineTo(5.2f * u, 13f * u)
            lineTo(8.2f * u, 20f * u)
            lineTo(11f * u, 18.8f * u)
            lineTo(8f * u, 12f * u)
            lineTo(13.5f * u, 12f * u)
            close()
        }
        drawPath(path, Color.Black)
        drawPath(path, Color.White, style = Stroke(1.4f * u))
    }
    @Suppress("UNUSED_EXPRESSION") density
}
