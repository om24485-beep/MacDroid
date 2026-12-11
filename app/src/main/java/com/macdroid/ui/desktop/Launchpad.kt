package com.macdroid.ui.desktop

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.AppRegistry
import com.macdroid.core.Mac
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.WindowState
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.T
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.icons.BuiltinIcon
import com.macdroid.ui.icons.ItemIcon
import com.macdroid.ui.theme.MacTheme
import com.macdroid.ui.theme.isDarkAppearance
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.sqrt

@Composable
fun LaunchpadOverlay() {
    val d = Mac.desktop
    val s = Mac.settings
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val all = remember(Mac.androidApps.apps) {
        AppRegistry.all.filter { it.id != "launchpad" && it.id != "about" }.map { "app:${it.id}" } +
            Mac.androidApps.apps.map { it.id }
    }
    val items = all.filter { query.isBlank() || dockItemLabel(it).contains(query, ignoreCase = true) }
    val appear by animateFloatAsState(1f, tween(220), label = "lp")

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear; scaleX = 1.04f - 0.04f * appear; scaleY = 1.04f - 0.04f * appear }
            .clickable(remember { MutableInteractionSource() }, null) { d.launchpadOpen = false },
    ) {
        // Frosted backdrop: blurred wallpaper where supported, darkened otherwise.
        if (Build.VERSION.SDK_INT >= 31 && !s.reduceTransparency) WallpaperView(Modifier.blur(40.dp), isDarkAppearance())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.28f else 0.6f)))

        Column(Modifier.fillMaxSize().padding(top = (d.menuBarHeight + 18).dp, bottom = (s.dockSize + 30).dp)) {
            MacTextField(
                query, { query = it },
                Modifier.align(Alignment.CenterHorizontally).width(240.dp),
                placeholder = "Search", leading = Icons.Rounded.Search, rounded = true, focusRequester = focus,
                onSubmit = { items.firstOrNull()?.let { d.launchpadOpen = false; openDockItem(it) } },
            )
            Spacer(Modifier.height(24.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val cols = ((maxWidth.value - 80) / 130f).toInt().coerceIn(3, 8)
                val rows = ((maxHeight.value - 30) / 118f).toInt().coerceIn(2, 6)
                val perPage = cols * rows
                val pages = ceil(items.size / perPage.toFloat()).toInt().coerceAtLeast(1)
                val pager = rememberPagerState { pages }
                val scope = rememberCoroutineScope()
                LaunchedEffect(query) { if (pager.currentPage != 0) pager.scrollToPage(0) }
                Column {
                    HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                        val pageItems = items.drop(page * perPage).take(perPage)
                        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pageItems.chunked(cols).forEach { row ->
                                Row(Modifier.fillMaxWidth()) {
                                    row.forEach { id -> LaunchpadItem(id, Modifier.weight(1f)) }
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(pages) { p ->
                            Box(
                                Modifier.size(8.dp).clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (pager.currentPage == p) 0.9f else 0.35f))
                                    .clickable { scope.launch { pager.animateScrollToPage(p) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchpadItem(id: String, modifier: Modifier) {
    val d = Mac.desktop
    val s = Mac.settings
    val pinned = id in s.pinnedList
    Column(
        modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { d.launchpadOpen = false; openDockItem(id) }
            .contextMenu {
                buildList {
                    add(MenuItem("Open") { d.launchpadOpen = false; openDockItem(id) })
                    add(MenuItem(if (pinned) "Remove from Dock" else "Add to Dock") { if (pinned) s.unpin(id) else s.pin(id) })
                    Mac.androidApps.find(id)?.let { app ->
                        add(MenuDivider)
                        add(MenuItem("App Info") { Mac.androidApps.appInfo(app) })
                        add(MenuItem("Uninstall…", destructive = true) { Mac.androidApps.uninstall(app) })
                    }
                }
            }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ItemIcon(id, 76.dp)
        Spacer(Modifier.height(4.dp))
        T(dockItemLabel(id), size = 12.sp, color = Color.White, weight = FontWeight.Medium,
            style = androidx.compose.material3.LocalTextStyle.current.copy(textAlign = TextAlign.Center))
    }
}

// ------------------------------------------------------------------ Mission Control

@Composable
fun OverviewOverlay() {
    val d = Mac.desktop
    val c = MacTheme.colors
    val appear by animateFloatAsState(1f, tween(220), label = "mc")
    val wins = d.windows.filter { it.space == d.currentSpace && !it.minimized && !it.closing }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear }
            .clickable(remember { MutableInteractionSource() }, null) { d.overviewOpen = false },
    ) {
        // Own backdrop so the real windows (which keep running underneath) don't show through.
        WallpaperView(dark = isDarkAppearance())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        Column(Modifier.fillMaxSize()) {
            // Spaces bar
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                val thumbW = (d.areaWidth / 9f).coerceIn(90f, 170f)
                val thumbH = thumbW * d.areaHeight / d.areaWidth
                for (i in 0 until d.spaceCount) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Box(
                            Modifier
                                .size(thumbW.dp, thumbH.dp)
                                .shadow(6.dp, RoundedCornerShape(6.dp))
                                .clip(RoundedCornerShape(6.dp))
                                .border(if (i == d.currentSpace) 2.5.dp else 0.dp, if (i == d.currentSpace) c.accent else Color.Transparent, RoundedCornerShape(6.dp))
                                .clickable { d.switchSpace(i) }
                                .contextMenu { listOf(MenuItem("Remove Desktop ${i + 1}", enabled = d.spaceCount > 1, destructive = true) { d.removeSpace(i) }) },
                        ) {
                            WallpaperView(dark = isDarkAppearance())
                            // Tiny window silhouettes
                            d.windows.filter { it.space == i && !it.minimized }.forEach { w ->
                                val sx = thumbW / d.areaWidth
                                Box(
                                    Modifier
                                        .padding(start = (w.x * sx).coerceAtLeast(0f).dp, top = (w.y * sx).coerceAtLeast(0f).dp)
                                        .size((w.width * sx).dp, (w.height * sx).dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(c.window.copy(alpha = 0.9f)),
                                )
                            }
                            if (i > 0 || d.spaceCount > 1) {
                                Box(
                                    Modifier.align(Alignment.TopStart).padding(3.dp).size(16.dp).clip(CircleShape)
                                        .background(Color(0xCC1C1C1E)).clickable { d.removeSpace(i) },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.Close, "Remove", Modifier.size(11.dp), tint = Color.White) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        T("Desktop ${i + 1}", size = 12.sp, color = Color.White, weight = if (i == d.currentSpace) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
                if (d.spaceCount < 9) {
                    Box(
                        Modifier.padding(start = 6.dp).size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                            .clickable { d.addSpace() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Add, "Add Desktop", Modifier.size(22.dp), tint = Color.White) }
                }
            }
            // Window grid
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 40.dp, vertical = 20.dp)) {
                if (wins.isEmpty()) {
                    T("No open windows", Modifier.align(Alignment.Center), color = Color.White.copy(alpha = 0.7f), size = 16.sp)
                } else {
                    val n = wins.size
                    val cols = ceil(sqrt(n.toDouble() * maxWidth.value / maxHeight.value.coerceAtLeast(1f))).toInt().coerceIn(1, n)
                    val rows = ceil(n / cols.toDouble()).toInt()
                    val cellW = maxWidth.value / cols
                    val cellH = maxHeight.value / rows
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                        wins.chunked(cols).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                row.forEach { w -> WindowThumb(w, cellW * 0.86f, cellH * 0.8f) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowThumb(w: WindowState, maxW: Float, maxH: Float) {
    val d = Mac.desktop
    val scale = minOf(maxW / w.width, (maxH - 22f) / w.height, 1f)
    val tw = w.width * scale
    val th = w.height * scale
    var hovered by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(tw.dp, th.dp)
                .shadow(12.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .border(if (hovered) 3.dp else 0.dp, if (hovered) MacTheme.colors.accent else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { d.overviewOpen = false; d.focus(w) }
                .contextMenu { windowMenuItems(w) }
                .onHoverChange { hovered = it },
        ) {
            val layer = w.previewLayer
            if (layer != null) {
                val bg = MacTheme.colors.window
                Canvas(Modifier.fillMaxSize()) {
                    if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                        val s = size.width / layer.size.width.coerceAtLeast(1)
                        scale(s, s, pivot = Offset.Zero) { drawLayer(layer) }
                    } else drawRect(bg)
                }
            } else {
                Box(Modifier.fillMaxSize().background(MacTheme.colors.window), contentAlignment = Alignment.Center) {
                    BuiltinIcon(w.app.id, Modifier.size(56.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemIcon("app:${w.app.id}", 18.dp)
            Spacer(Modifier.width(4.dp))
            T(w.title, size = 12.sp, color = Color.White)
        }
    }
}

/** Tracks mouse hover without consuming events. */
fun Modifier.onHoverChange(onChange: (Boolean) -> Unit): Modifier =
    this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent()
                when (e.type) {
                    PointerEventType.Enter -> onChange(true)
                    PointerEventType.Exit -> onChange(false)
                }
            }
        }
    }
