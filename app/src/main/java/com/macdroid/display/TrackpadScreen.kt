package com.macdroid.display

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.macdroid.core.Mac
import com.macdroid.ui.components.T
import com.macdroid.ui.theme.MacDroidTheme

/** What the phone shows while the desktop is on an external display. */
@Composable
fun TrackpadScreen() {
    MacDroidTheme {
        val dh = Mac.displays
        val display = dh.externalDisplay
        var keyboard by remember { mutableStateOf<KeyboardCaptureView?>(null) }
        var kbVisible by remember { mutableStateOf(false) }
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF16161A), Color(0xFF0B0B0D))))
                .safeDrawingPadding()
                .imePadding()
                .padding(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Monitor, null, Modifier.size(20.dp), tint = Color(0xFF64D2FF))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    T("Desktop on ${display?.name ?: "external display"}", color = Color.White, weight = FontWeight.SemiBold)
                    T(display?.let { dh.describe(it) } ?: "", color = Color(0x99FFFFFF), size = 11.sp)
                }
                PadButton(Icons.Rounded.SmartDisplay, "Use phone") { dh.preferPhone = true }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(Icons.Rounded.Search, "Search") { Mac.desktop.spotlightOpen = !Mac.desktop.spotlightOpen }
                Chip(Icons.Rounded.SwapHoriz, "⌘Tab") { DesktopKeys.appSwitch() }
                Chip(Icons.Rounded.SpaceDashboard, "Mission Control") { Mac.desktop.overviewOpen = !Mac.desktop.overviewOpen }
                Chip(Icons.Rounded.Apps, "Launchpad") { Mac.desktop.launchpadOpen = !Mac.desktop.launchpadOpen }
                Chip(null, "esc") { DesktopKeys.combo(KeyEvent.KEYCODE_ESCAPE) }
                Chip(null, "⌘W") { DesktopKeys.combo(KeyEvent.KEYCODE_W, KeyEvent.META_META_ON) }
                Chip(null, "⌘Q") { DesktopKeys.combo(KeyEvent.KEYCODE_Q, KeyEvent.META_META_ON) }
                Chip(Icons.Rounded.PhotoCamera, "Screenshot") { Mac.desktop.screenshotTaker?.invoke() }
                Chip(Icons.Rounded.Lock, "Lock") { Mac.desktop.lock() }
                Chip(Icons.Rounded.Settings, "Settings") { Mac.desktop.open("settings", mapOf("section" to "displays")) }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF232327))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp)),
            ) {
                AndroidView(factory = { TrackpadView(it) }, modifier = Modifier.fillMaxSize())
                AndroidView(factory = { KeyboardCaptureView(it).also { v -> keyboard = v } }, modifier = Modifier.size(1.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MouseButton("", Modifier.weight(1f), MotionEvent.BUTTON_PRIMARY)
                Box(
                    Modifier.width(64.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Color(0xFF2C2C30)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.fillMaxSize().clickable {
                        val k = keyboard
                        if (k != null) { if (kbVisible) k.hide() else k.show(); kbVisible = !kbVisible }
                    })
                    Icon(if (kbVisible) Icons.Rounded.KeyboardHide else Icons.Rounded.Keyboard, "Keyboard", tint = Color.White)
                }
                MouseButton("", Modifier.weight(1f), MotionEvent.BUTTON_SECONDARY)
            }
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun MouseButton(label: String, modifier: Modifier, button: Int) {
    var down by remember { mutableStateOf(false) }
    Box(
        modifier.fillMaxHeight().clip(RoundedCornerShape(14.dp))
            .background(if (down) Color(0xFF3A3A40) else Color(0xFF2C2C30))
            .pointerInteropFilter { e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { down = true; Mac.displays.pointer.press(button) }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { down = false; Mac.displays.pointer.release(button) }
                }
                true
            },
        contentAlignment = Alignment.Center,
    ) { T(label.ifEmpty { if (button == MotionEvent.BUTTON_PRIMARY) "Click" else "Right-click" }, color = Color(0x88FFFFFF), size = 12.sp) }
}

@Composable
private fun Chip(icon: ImageVector?, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF2C2C30))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(15.dp), tint = Color.White); Spacer(Modifier.width(5.dp)) }
        T(label, color = Color.White, size = 12.sp)
    }
}

@Composable
private fun PadButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF2C2C30))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = Color.White); Spacer(Modifier.width(5.dp))
        T(label, color = Color.White, size = 12.sp)
    }
}

