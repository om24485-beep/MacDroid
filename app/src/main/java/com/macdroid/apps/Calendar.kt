package com.macdroid.apps

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.components.VDivider
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.theme.MacTheme
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class CalEvent(val id: String, val day: String, val time: String, val title: String, val color: Int)

private val EventColors = listOf(0xFFFF453A, 0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFBF5AF2, 0xFF64D2FF)

object CalendarStore {
    val events = mutableStateListOf<CalEvent>()
    private var loaded = false
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun load() {
        if (loaded) return; loaded = true
        val arr = Mac.store.readArray("events")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            events += CalEvent(o.getString("id"), o.getString("day"), o.optString("time"), o.optString("title"), o.optInt("color"))
        }
    }

    private fun save() {
        val arr = JSONArray()
        events.forEach { arr.put(JSONObject().put("id", it.id).put("day", it.day).put("time", it.time).put("title", it.title).put("color", it.color)) }
        runCatching { Mac.store.writeArray("events", arr) }
    }

    fun add(day: String, time: String, title: String) {
        events += CalEvent(UUID.randomUUID().toString(), day, time, title, events.size % EventColors.size); save()
    }

    fun remove(e: CalEvent) { events.remove(e); save() }

    fun on(day: String) = events.filter { it.day == day }.sortedBy { it.time }
}

class CalUi {
    var month by mutableStateOf(Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) })
    var selected by mutableStateOf(CalendarStore.dayFmt.format(Calendar.getInstance().time))
    fun shift(n: Int) { month = (month.clone() as Calendar).apply { add(Calendar.MONTH, n) } }
    fun today() {
        month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
        selected = CalendarStore.dayFmt.format(Calendar.getInstance().time)
    }
}

private fun addEventFlow(day: String) {
    Mac.desktop.prompt("New Event", "Title for ${day}. Start with a time like “14:30 Meeting” to set the time.", "", "Add", placeholder = "e.g. 09:00 Standup") { text ->
        val t = text.trim()
        if (t.isEmpty()) return@prompt
        val m = Regex("^(\\d{1,2}[:.]\\d{2})\\s+(.*)$").find(t)
        if (m != null) CalendarStore.add(day, m.groupValues[1].replace('.', ':').padStart(5, '0'), m.groupValues[2])
        else CalendarStore.add(day, "", t)
    }
}

fun calendarMenus(w: WindowState): List<Menu> {
    val ui = w.state("cal") { CalUi() }
    return listOf(
        Menu("File") { listOf(MenuItem("New Event", shortcut = Shortcut(KeyEvent.KEYCODE_N)) { addEventFlow(ui.selected) }) },
        Menu("View") {
            listOf(
                MenuItem("Today", shortcut = Shortcut(KeyEvent.KEYCODE_T)) { ui.today() },
                MenuItem("Next Month", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_RIGHT)) { ui.shift(1) },
                MenuItem("Previous Month", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_LEFT)) { ui.shift(-1) },
            )
        },
    )
}

@Composable
fun CalendarApp(w: WindowState) {
    CalendarStore.load()
    val ui = w.state("cal") { CalUi() }
    val c = MacTheme.colors
    val todayKey = CalendarStore.dayFmt.format(Calendar.getInstance().time)
    val m = ui.month
    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) {
            T(SimpleDateFormat("MMMM", Locale.getDefault()).format(m.time), size = 18.sp, weight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
            T(m.get(Calendar.YEAR).toString(), size = 18.sp, color = c.textSecondary)
            Spacer(Modifier.weight(1f))
            IconBtn(Icons.Rounded.Add) { addEventFlow(ui.selected) }
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBackIos, iconSize = 14.dp) { ui.shift(-1) }
            MacButton("Today") { ui.today() }
            IconBtn(Icons.AutoMirrored.Rounded.ArrowForwardIos, iconSize = 14.dp) { ui.shift(1) }
        }
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight().background(c.content)) {
                val cal = m.clone() as Calendar
                val firstDow = (cal.get(Calendar.DAY_OF_WEEK) - cal.firstDayOfWeek + 7) % 7
                val dayNames = (0 until 7).map { i ->
                    val x = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, (cal.firstDayOfWeek + i - 1) % 7 + 1) }
                    SimpleDateFormat("EEE", Locale.getDefault()).format(x.time)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    dayNames.forEach { T(it, Modifier.weight(1f).padding(end = 8.dp), size = 12.sp, color = c.textSecondary, style = androidx.compose.material3.LocalTextStyle.current.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End)) }
                }
                val start = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -firstDow) }
                Column(Modifier.fillMaxSize()) {
                    for (week in 0 until 6) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            for (d in 0 until 7) {
                                val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, week * 7 + d) }
                                val key = CalendarStore.dayFmt.format(day.time)
                                val inMonth = day.get(Calendar.MONTH) == m.get(Calendar.MONTH)
                                val events = CalendarStore.on(key)
                                Column(
                                    Modifier.weight(1f).fillMaxHeight()
                                        .border(0.25.dp, c.separator)
                                        .background(if (key == ui.selected) c.accent.copy(alpha = 0.10f) else Color.Transparent)
                                        .clickable { ui.selected = key }
                                        .contextMenu { listOf(MenuItem("New Event…") { ui.selected = key; addEventFlow(key) }) }
                                        .padding(4.dp),
                                ) {
                                    Row(Modifier.fillMaxWidth()) {
                                        Spacer(Modifier.weight(1f))
                                        Box(
                                            Modifier.size(22.dp).clip(CircleShape).background(if (key == todayKey) Color(0xFFFF453A) else Color.Transparent),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            T(day.get(Calendar.DAY_OF_MONTH).toString(), size = 12.sp,
                                                color = when { key == todayKey -> Color.White; inMonth -> c.text; else -> c.textTertiary },
                                                weight = if (key == todayKey) FontWeight.Bold else FontWeight.Normal)
                                        }
                                    }
                                    events.take(3).forEach { e ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(EventColors[e.color % EventColors.size])))
                                            Spacer(Modifier.width(3.dp))
                                            T(e.title, size = 10.sp)
                                        }
                                    }
                                    if (events.size > 3) Secondary("${events.size - 3} more", size = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
            VDivider()
            DayPanel(ui.selected)
        }
    }
}

@Composable
private fun DayPanel(day: String) {
    val c = MacTheme.colors
    val date = runCatching { CalendarStore.dayFmt.parse(day) }.getOrNull()
    val events = CalendarStore.on(day)
    Column(Modifier.width(230.dp).fillMaxHeight().background(c.sidebar).padding(12.dp)) {
        T(date?.let { SimpleDateFormat("EEEE", Locale.getDefault()).format(it) } ?: "", weight = FontWeight.Bold, size = 15.sp)
        Secondary(date?.let { SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(it) } ?: "")
        Spacer(Modifier.height(12.dp))
        if (events.isEmpty()) Secondary("No events")
        LazyColumn(Modifier.weight(1f)) {
            items(events, key = { it.id }) { e ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp))
                        .background(Color(EventColors[e.color % EventColors.size]).copy(alpha = 0.18f)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        T(e.title, weight = FontWeight.Medium)
                        Secondary(e.time.ifEmpty { "All day" }, size = 11.sp)
                    }
                    IconBtn(Icons.Rounded.Delete, size = 22.dp, iconSize = 14.dp) { CalendarStore.remove(e) }
                }
            }
        }
        MacButton("Add Event", Modifier.fillMaxWidth(), primary = true, icon = Icons.Rounded.Add) { addEventFlow(day) }
    }
}
