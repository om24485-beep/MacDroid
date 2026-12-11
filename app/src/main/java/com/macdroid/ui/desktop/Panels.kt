package com.macdroid.ui.desktop

import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.MacSlider
import com.macdroid.ui.components.Panel
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.icons.ItemIcon
import com.macdroid.ui.theme.MacTheme
import com.macdroid.ui.theme.isDarkAppearance
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// ------------------------------------------------------------------ Control Center

@Composable
private fun CcModule(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = MacTheme.colors
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (c.dark) Color(0x1FFFFFFF) else Color(0x99FFFFFF))
            .padding(10.dp),
    ) { content() }
}

@Composable
private fun CcToggle(icon: ImageVector, title: String, subtitle: String, on: Boolean, onClick: () -> Unit) {
    val c = MacTheme.colors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(if (on) c.accent else if (c.dark) Color(0x33FFFFFF) else Color(0x1F000000)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp), tint = if (on) Color.White else c.text)
        }
        Spacer(Modifier.width(8.dp))
        Column {
            T(title, size = 12.sp, weight = FontWeight.SemiBold)
            Secondary(subtitle, size = 11.sp)
        }
    }
}

@Composable
fun ControlCenterOverlay() {
    val d = Mac.desktop
    val st = Mac.status
    val s = Mac.settings
    val apps = Mac.androidApps
    val c = MacTheme.colors
    val dark = isDarkAppearance()
    var brightness by remember { mutableFloatStateOf(st.systemBrightness()) }
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { d.controlCenterOpen = false }) {
        Panel(
            Modifier.align(Alignment.TopEnd).padding(top = (d.menuBarHeight + 6).dp, end = 8.dp).width(330.dp)
                .clickable(remember { MutableInteractionSource() }, null) {},
            corner = 16.dp,
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CcModule(Modifier.weight(1f)) {
                        Column {
                            CcToggle(if (st.onWifi) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, "Wi-Fi", if (st.onWifi) "Connected" else if (st.online) "Using other network" else "Off", st.onWifi) {
                                if (Build.VERSION.SDK_INT >= 29) apps.openSettings(AndroidSettings.Panel.ACTION_WIFI, "Wi-Fi") else apps.openSettings(AndroidSettings.ACTION_WIFI_SETTINGS, "Wi-Fi")
                            }
                            CcToggle(if (st.bluetoothOn) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled, "Bluetooth", if (st.bluetoothOn) "On" else "Off", st.bluetoothOn) {
                                apps.openSettings(AndroidSettings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth")
                            }
                            CcToggle(Icons.Rounded.CastConnected, "Screen Mirroring", "Cast to a display", Mac.displays.externalDisplay != null) {
                                apps.openSettings(AndroidSettings.ACTION_CAST_SETTINGS, "Cast")
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CcModule(Modifier.fillMaxWidth()) {
                            CcToggle(Icons.Rounded.DoNotDisturbOn, "Focus", if (st.dndOn) "Do Not Disturb" else "Off", st.dndOn) {
                                if (!st.setDnd(!st.dndOn)) {
                                    d.confirm("Allow Do Not Disturb access", "MacDroid needs permission to change Do Not Disturb. Open Android settings now?", "Open Settings") {
                                        apps.openSettings(AndroidSettings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, "Do Not Disturb access")
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CcSquare(Icons.Rounded.DarkMode, "Dark", dark, Modifier.weight(1f)) { s.appearance = if (dark) "light" else "dark" }
                            CcSquare(Icons.Rounded.FlashlightOn, "Torch", st.torchOn, Modifier.weight(1f), enabled = st.hasTorch) { st.setTorch(!st.torchOn) }
                        }
                    }
                }
                CcModule(Modifier.fillMaxWidth()) {
                    Column {
                        T("Display", size = 12.sp, weight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Brightness6, null, Modifier.size(16.dp), tint = c.textSecondary)
                            Spacer(Modifier.width(6.dp))
                            MacSlider(brightness, {
                                brightness = it
                                if (!st.setSystemBrightness(it)) d.brightnessOverride = it
                            }, Modifier.weight(1f), onChangeFinished = {
                                if (!st.canWriteSystemSettings) {
                                    d.banner("Brightness", "Allow “Modify system settings” in System Settings ▸ Privacy to control the system brightness.")
                                }
                            })
                        }
                    }
                }
                CcModule(Modifier.fillMaxWidth()) {
                    Column {
                        T("Sound", size = 12.sp, weight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(16.dp), tint = c.textSecondary)
                            Spacer(Modifier.width(6.dp))
                            MacSlider(st.volume, { st.changeVolume(it) }, Modifier.weight(1f))
                        }
                    }
                }
                NowPlayingModule()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CcSquare(Icons.Rounded.Screenshot, "Screenshot", false, Modifier.weight(1f)) { d.controlCenterOpen = false; Mac.main.postDelayed({ d.screenshotTaker?.invoke() }, 250) }
                    CcSquare(Icons.Rounded.Lock, "Lock", false, Modifier.weight(1f)) { d.lock() }
                    CcSquare(Icons.Rounded.DesktopWindows, "Display", Mac.displays.externalSurfaceActive, Modifier.weight(1f)) {
                        d.controlCenterOpen = false; d.open("settings", mapOf("section" to "displays"))
                    }
                }
            }
        }
    }
}

@Composable
private fun CcSquare(icon: ImageVector, label: String, on: Boolean, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = MacTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (c.dark) Color(0x1FFFFFFF) else Color(0x99FFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(if (on) c.accent else if (c.dark) Color(0x33FFFFFF) else Color(0x1F000000)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(17.dp), tint = if (on) Color.White else c.text.copy(alpha = if (enabled) 1f else 0.4f))
        }
        Spacer(Modifier.height(4.dp))
        T(label, size = 11.sp)
    }
}

@Composable
private fun NowPlayingModule() {
    val m = Mac.music
    val t = m.current
    CcModule(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemIcon("app:music", 36.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                T(t?.title ?: "Not Playing", size = 12.sp, weight = FontWeight.SemiBold)
                Secondary(t?.artist ?: "Music", size = 11.sp)
            }
            IconBtn(Icons.Rounded.SkipPrevious, enabled = t != null) { m.previous() }
            IconBtn(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) { if (t == null) Mac.desktop.launch("music") else m.toggle() }
            IconBtn(Icons.Rounded.SkipNext, enabled = t != null) { m.next() }
        }
    }
}

// ------------------------------------------------------------------ Notification Center

@Composable
fun NotificationCenterOverlay() {
    val d = Mac.desktop
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { d.notificationCenterOpen = false }) {
        AnimatedVisibility(
            visible = true,
            modifier = Modifier.align(Alignment.TopEnd),
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            Column(
                Modifier
                    .padding(top = (d.menuBarHeight + 6).dp, end = 8.dp, bottom = 8.dp)
                    .width(350.dp)
                    .fillMaxHeight()
                    .clickable(remember { MutableInteractionSource() }, null) {},
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NotificationsList(Modifier.weight(1f, fill = false))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CalendarWidget(Modifier.weight(1f))
                    BatteryWidget(Modifier.weight(1f))
                }
                WorldClockWidget()
            }
        }
    }
}

@Composable
private fun Widget(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Panel(modifier, corner = 18.dp) { Box(Modifier.padding(12.dp)) { content() } }
}

@Composable
private fun NotificationsList(modifier: Modifier) {
    val hub = Mac.notifications
    val context = Mac.app
    val c = MacTheme.colors
    val items = hub.items
    Panel(modifier.fillMaxWidth(), corner = 18.dp) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Notifications, null, Modifier.size(16.dp), tint = c.textSecondary)
                Spacer(Modifier.width(6.dp))
                T("Notifications", Modifier.weight(1f), weight = FontWeight.SemiBold)
                if (items.any { it.clearable }) T("Clear All", Modifier.clip(RoundedCornerShape(4.dp)).clickable { hub.clearAll() }.padding(4.dp), size = 12.sp, color = c.accent)
            }
            Spacer(Modifier.height(6.dp))
            if (!hub.hasAccess(context)) {
                Secondary("Allow MacDroid to read your Android notifications to see them here and as banners on the desktop.", maxLines = 4)
                Spacer(Modifier.height(8.dp))
                MacButton("Allow Notification Access", primary = true) {
                    Mac.androidApps.start(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "Notification access")
                }
            } else if (items.isEmpty()) {
                Secondary("No Notifications", Modifier.padding(vertical = 10.dp))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.key }) { n ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(if (c.dark) Color(0x1FFFFFFF) else Color(0x99FFFFFF))
                                .clickable { hub.open(n) }
                                .padding(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row {
                                    T(n.appLabel.uppercase(), Modifier.weight(1f), size = 10.sp, color = c.textSecondary, weight = FontWeight.SemiBold)
                                    Secondary(timeAgo(n.time), size = 10.sp)
                                }
                                if (n.title.isNotBlank()) T(n.title, weight = FontWeight.SemiBold)
                                if (n.text.isNotBlank()) Secondary(n.text, maxLines = 3)
                            }
                            if (n.clearable) IconBtn(Icons.Rounded.Close, size = 22.dp, iconSize = 13.dp) { hub.dismiss(n) }
                        }
                    }
                }
            }
        }
    }
}

fun timeAgo(t: Long): String {
    val m = (System.currentTimeMillis() - t) / 60000
    return when {
        m < 1 -> "now"
        m < 60 -> "${m}m ago"
        m < 60 * 24 -> "${m / 60}h ago"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(t))
    }
}

@Composable
private fun CalendarWidget(modifier: Modifier) {
    val c = MacTheme.colors
    val cal = Calendar.getInstance()
    val today = cal.get(Calendar.DAY_OF_MONTH)
    val month = SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time).uppercase()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    val firstDow = (cal.get(Calendar.DAY_OF_WEEK) - cal.firstDayOfWeek + 7) % 7
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    Widget(modifier.clickable { Mac.desktop.notificationCenterOpen = false; Mac.desktop.launch("calendar") }) {
        Column {
            T(month, size = 10.sp, weight = FontWeight.Bold, color = Color(0xFFFF453A))
            Spacer(Modifier.height(4.dp))
            val cells = List(firstDow) { 0 } + (1..days).toList()
            cells.chunked(7).forEach { week ->
                Row {
                    week.forEach { day ->
                        Box(Modifier.weight(1f).height(16.dp), contentAlignment = Alignment.Center) {
                            if (day > 0) {
                                if (day == today) Box(Modifier.size(15.dp).clip(CircleShape).background(Color(0xFFFF453A)))
                                T("$day", size = 9.sp, color = if (day == today) Color.White else c.text)
                            }
                        }
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun BatteryWidget(modifier: Modifier) {
    val st = Mac.status
    Widget(modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Secondary("Battery", size = 11.sp)
            Spacer(Modifier.height(6.dp))
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.size(70.dp)) {
                    drawArc(Color(0x33808080), -90f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(7.dp.toPx()))
                    drawArc(if (st.charging) Color(0xFF30D158) else if (st.batteryLevel <= 20) Color(0xFFFF453A) else Color(0xFF30D158),
                        -90f, 360f * st.batteryLevel / 100f, false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(7.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                T("${st.batteryLevel}%", weight = FontWeight.SemiBold, size = 15.sp)
            }
            Spacer(Modifier.height(4.dp))
            Secondary(if (st.charging) "Charging" else "On battery", size = 11.sp)
        }
    }
}

@Composable
private fun WorldClockWidget() {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); now = System.currentTimeMillis() } }
    val zones = Mac.settings.worldClocks.split('|').filter { it.isNotBlank() }.take(4)
    Widget(Modifier.fillMaxWidth().clickable { Mac.desktop.notificationCenterOpen = false; Mac.desktop.launch("clock") }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            zones.forEach { z ->
                val tz = TimeZone.getTimeZone(z)
                val fmt = SimpleDateFormat(if (Mac.settings.clock24h) "HH:mm" else "h:mm", Locale.getDefault()).apply { timeZone = tz }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T(fmt.format(Date(now)), size = 16.sp, weight = FontWeight.SemiBold)
                    Secondary(z.substringAfterLast('/').replace('_', ' '), size = 10.sp)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ banners

@Composable
fun BannersLayer() {
    val d = Mac.desktop
    val c = MacTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(top = (d.menuBarHeight + 8).dp, end = 10.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        d.banners.forEach { b ->
            Panel(
                Modifier.width(340.dp).clickable { d.banners.remove(b); b.onClick?.invoke() },
                corner = 16.dp,
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Notifications, null, Modifier.size(20.dp), tint = Color.White)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            T(b.title.ifBlank { b.appLabel }, Modifier.weight(1f), weight = FontWeight.SemiBold)
                            Secondary("now", size = 11.sp)
                        }
                        Secondary(b.text, maxLines = 2)
                    }
                }
            }
        }
    }
}
