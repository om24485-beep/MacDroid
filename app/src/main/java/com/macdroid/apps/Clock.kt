package com.macdroid.apps

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.AlarmClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.MenuItem
import com.macdroid.core.WindowState
import com.macdroid.ui.components.HDivider
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.MacSlider
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.Segmented
import com.macdroid.ui.components.T
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Stopwatch & timer keep running while the window is closed or on another desktop. */
object ClockState {
    var swStart by mutableLongStateOf(0L)
    var swAccum by mutableLongStateOf(0L)
    var swRunning by mutableStateOf(false)
    val laps = mutableStateListOf<Long>()
    var timerEnd by mutableLongStateOf(0L)
    var timerRemaining by mutableLongStateOf(5 * 60_000L)
    var timerRunning by mutableStateOf(false)
    var timerMinutes by mutableFloatStateOf(5f)

    fun swElapsed(now: Long) = swAccum + if (swRunning) now - swStart else 0
    fun swToggle() {
        val now = System.currentTimeMillis()
        if (swRunning) { swAccum += now - swStart; swRunning = false } else { swStart = now; swRunning = true }
    }
    fun swLapOrReset() {
        if (swRunning) laps.add(0, swElapsed(System.currentTimeMillis())) else { swAccum = 0; laps.clear() }
    }

    fun timerToggle() {
        val now = System.currentTimeMillis()
        if (timerRunning) { timerRemaining = (timerEnd - now).coerceAtLeast(0); timerRunning = false; Mac.main.removeCallbacks(done) }
        else {
            if (timerRemaining <= 0) timerRemaining = (timerMinutes * 60_000).toLong()
            timerEnd = now + timerRemaining; timerRunning = true
            Mac.main.removeCallbacks(done); Mac.main.postDelayed(done, timerRemaining)
        }
    }

    fun timerCancel() { timerRunning = false; timerRemaining = (timerMinutes * 60_000).toLong(); Mac.main.removeCallbacks(done) }

    private val done = Runnable {
        timerRunning = false; timerRemaining = 0
        runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90).startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500) }
        Mac.desktop.banner("Timer", "Your timer has finished.", "Clock") { Mac.desktop.launch("clock") }
    }
}

fun fmtDuration(ms: Long, centis: Boolean = true): String {
    val h = ms / 3_600_000; val m = (ms / 60_000) % 60; val s = (ms / 1000) % 60; val cs = (ms / 10) % 100
    return buildString {
        if (h > 0) append("%d:".format(h))
        append("%02d:%02d".format(m, s))
        if (centis) append(",%02d".format(cs))
    }
}

@Composable
fun ClockApp(w: WindowState) {
    var tab by remember { mutableStateOf(0) }
    val c = MacTheme.colors
    Column(Modifier.fillMaxSize().background(c.content)) {
        Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) {
            Segmented(listOf("World Clock", "Alarms", "Stopwatch", "Timer"), tab) { tab = it }
        }
        HDivider()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> WorldClock()
                1 -> Alarms()
                2 -> Stopwatch()
                else -> TimerView()
            }
        }
    }
}

@Composable
private fun WorldClock() {
    val s = Mac.settings
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val zones = s.worldClocks.split('|').filter { it.isNotBlank() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Secondary("${zones.size} cities", Modifier.weight(1f))
            com.macdroid.ui.components.DropdownIconBtn(Icons.Rounded.Add) {
                listOf("America/Los_Angeles", "America/Denver", "America/Chicago", "America/New_York", "America/Sao_Paulo", "Europe/London",
                    "Europe/Paris", "Europe/Berlin", "Europe/Moscow", "Africa/Cairo", "Africa/Johannesburg", "Asia/Dubai", "Asia/Kolkata",
                    "Asia/Singapore", "Asia/Shanghai", "Asia/Tokyo", "Australia/Sydney", "Pacific/Auckland")
                    .filter { it !in zones }
                    .map { z -> MenuItem(z.substringAfterLast('/').replace('_', ' ')) { s.worldClocks = (zones + z).joinToString("|") } }
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(zones) { z ->
                val tz = TimeZone.getTimeZone(z)
                val cal = Calendar.getInstance(tz).apply { timeInMillis = now }
                val diffH = (tz.getOffset(now) - TimeZone.getDefault().getOffset(now)) / 3_600_000.0
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnalogClock(cal, Modifier.size(54.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        T(z.substringAfterLast('/').replace('_', ' '), size = 16.sp, weight = FontWeight.SemiBold)
                        Secondary(
                            when {
                                diffH == 0.0 -> "Today, same time"
                                else -> "${if (diffH > 0) "+" else ""}${if (diffH % 1.0 == 0.0) diffH.toInt().toString() else "%.1f".format(diffH)} HRS"
                            },
                        )
                    }
                    T(SimpleDateFormat(if (s.clock24h) "HH:mm" else "h:mm a", Locale.getDefault()).apply { timeZone = tz }.format(Date(now)), size = 26.sp, weight = FontWeight.Light)
                    IconBtn(Icons.Rounded.Close, size = 24.dp, iconSize = 14.dp) { s.worldClocks = zones.filter { it != z }.joinToString("|") }
                }
                HDivider(Modifier.padding(horizontal = 14.dp))
            }
        }
    }
}

@Composable
fun AnalogClock(cal: Calendar, modifier: Modifier) {
    val night = cal.get(Calendar.HOUR_OF_DAY) !in 6..18
    val face = if (night) Color(0xFF1C1C1E) else Color.White
    val hand = if (night) Color.White else Color(0xFF1C1C1E)
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(face, r, c)
        drawCircle(Color(0x33808080), r, c, style = Stroke(1.dp.toPx()))
        for (i in 0 until 12) rotate(i * 30f, c) { drawLine(hand.copy(alpha = 0.6f), Offset(c.x, c.y - r * 0.9f), Offset(c.x, c.y - r * 0.78f), 1.5.dp.toPx()) }
        val h = cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f
        val m = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f
        rotate(h * 30f, c) { drawLine(hand, c, Offset(c.x, c.y - r * 0.5f), 2.5.dp.toPx(), StrokeCap.Round) }
        rotate(m * 6f, c) { drawLine(hand, c, Offset(c.x, c.y - r * 0.75f), 1.8.dp.toPx(), StrokeCap.Round) }
        rotate(cal.get(Calendar.SECOND) * 6f, c) { drawLine(Color(0xFFFF9500), c, Offset(c.x, c.y - r * 0.8f), 1.dp.toPx(), StrokeCap.Round) }
        drawCircle(Color(0xFFFF9500), 2.dp.toPx(), c)
    }
}

@Composable
private fun Alarms() {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        T("Alarms ring even when MacDroid is closed", size = 15.sp, weight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Secondary("MacDroid uses Android’s alarm clock so your alarms are reliable.", maxLines = 3)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacButton("New Alarm…", primary = true) {
                Mac.desktop.prompt("New Alarm", "Enter a time (24-hour), e.g. 07:30", "07:00", "Set Alarm") { t ->
                    val m = Regex("^(\\d{1,2})[:.](\\d{2})$").find(t.trim())
                    if (m == null) { Mac.desktop.alert("Invalid time", "Use HH:MM, for example 07:30."); return@prompt }
                    val i = Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, m.groupValues[1].toInt().coerceIn(0, 23))
                        .putExtra(AlarmClock.EXTRA_MINUTES, m.groupValues[2].toInt().coerceIn(0, 59))
                        .putExtra(AlarmClock.EXTRA_MESSAGE, "MacDroid alarm")
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    Mac.androidApps.start(i, "Alarm")
                }
            }
            MacButton("Show Alarms") { Mac.androidApps.start(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Alarms") }
        }
    }
}

@Composable
private fun Stopwatch() {
    val st = ClockState
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(st.swRunning) { while (st.swRunning) { now = System.currentTimeMillis(); delay(30) }; now = System.currentTimeMillis() }
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(fmtDuration(st.swElapsed(now)), fontSize = 54.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Light, color = MacTheme.colors.text)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MacButton(if (st.swRunning) "Lap" else "Reset") { st.swLapOrReset() }
            MacButton(if (st.swRunning) "Stop" else "Start", primary = true, destructive = st.swRunning) { st.swToggle() }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.fillMaxWidth()) {
            itemsIndexed(st.laps) { i, l ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 5.dp)) {
                    T("Lap ${st.laps.size - i}", Modifier.weight(1f))
                    T(fmtDuration(l - (st.laps.getOrNull(i + 1) ?: 0L)), style = androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace))
                }
                HDivider(Modifier.padding(horizontal = 30.dp))
            }
        }
    }
}

@Composable
private fun TimerView() {
    val st = ClockState
    val c = MacTheme.colors
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(st.timerRunning) { while (st.timerRunning) { now = System.currentTimeMillis(); delay(200) }; now = System.currentTimeMillis() }
    val remaining = if (st.timerRunning) (st.timerEnd - now).coerceAtLeast(0) else st.timerRemaining
    val total = (st.timerMinutes * 60_000).toLong().coerceAtLeast(1)
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(Color(0x33808080), -90f, 360f, false, style = Stroke(8.dp.toPx()))
                drawArc(Color(0xFFFF9F0A), -90f, 360f * remaining / total, false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
            }
            Text(fmtDuration(remaining, centis = false), fontSize = 40.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Light, color = c.text)
        }
        Spacer(Modifier.height(12.dp))
        if (!st.timerRunning) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Secondary("Minutes: ${st.timerMinutes.toInt()}")
                Spacer(Modifier.width(10.dp))
                MacSlider(st.timerMinutes, { st.timerMinutes = it.coerceAtLeast(1f); st.timerRemaining = (st.timerMinutes.toInt() * 60_000L) }, Modifier.width(220.dp), range = 1f..120f, steps = 0)
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MacButton("Cancel") { st.timerCancel() }
            MacButton(if (st.timerRunning) "Pause" else "Start", primary = true) { st.timerToggle() }
        }
    }
}
