package com.macdroid.apps

import android.net.TrafficStats
import android.os.Debug
import android.os.Process
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuItem
import com.macdroid.core.WindowState
import com.macdroid.ui.components.HDivider
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.Segmented
import com.macdroid.ui.components.T
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.icons.ItemIcon
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Samples device metrics once per second while an Activity Monitor window is open. */
class Sampler {
    val cpu = mutableStateListOf<Float>()
    val mem = mutableStateListOf<Float>()
    val rx = mutableStateListOf<Float>()
    val tx = mutableStateListOf<Float>()
    var lastRx = TrafficStats.getTotalRxBytes(); var lastTx = TrafficStats.getTotalTxBytes()
    var totalRx by mutableStateOf(0L); var totalTx by mutableStateOf(0L)
    var memory by mutableStateOf(Mac.status.memory())
    var storage by mutableStateOf(Mac.status.storage())
    var heapUsed by mutableStateOf(0L); var nativeHeap by mutableStateOf(0L); var pss by mutableStateOf(0L)
    var threads by mutableStateOf(0)
    /** False when the device hides CPU frequencies; the graph then shows MacDroid's own CPU use. */
    var systemCpu by mutableStateOf(true)
    private var lastCpuTime = Process.getElapsedCpuTime()
    private var lastWall = android.os.SystemClock.elapsedRealtime()

    private fun push(l: MutableList<Float>, v: Float) { l.add(v); while (l.size > 90) l.removeAt(0) }

    suspend fun tick() {
        val data = withContext(Dispatchers.IO) {
            val load = Mac.status.cpuLoadEstimate()
            val m = Mac.status.memory()
            val s = Mac.status.storage()
            val r = TrafficStats.getTotalRxBytes(); val t = TrafficStats.getTotalTxBytes()
            val mi = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
            arrayOf(load, m, s, r, t, mi.totalPss.toLong() * 1024)
        }
        val load = data[0] as Float; val m = data[1] as com.macdroid.core.SystemStatus.Memory
        val r = data[3] as Long; val t = data[4] as Long
        val cpuNow = Process.getElapsedCpuTime(); val wallNow = android.os.SystemClock.elapsedRealtime()
        val own = ((cpuNow - lastCpuTime).toFloat() / ((wallNow - lastWall).coerceAtLeast(1) * Mac.status.cpuCores)).coerceIn(0f, 1f)
        lastCpuTime = cpuNow; lastWall = wallNow
        systemCpu = load >= 0f
        push(cpu, if (load >= 0f) load else own)
        memory = m; storage = data[2] as com.macdroid.core.SystemStatus.Storage
        push(mem, 1f - m.available.toFloat() / m.total.coerceAtLeast(1))
        if (r >= 0 && lastRx >= 0) { push(rx, (r - lastRx).coerceAtLeast(0).toFloat()); totalRx = r }
        if (t >= 0 && lastTx >= 0) { push(tx, (t - lastTx).coerceAtLeast(0).toFloat()); totalTx = t }
        lastRx = r; lastTx = t
        val rt = Runtime.getRuntime()
        heapUsed = rt.totalMemory() - rt.freeMemory()
        nativeHeap = Debug.getNativeHeapAllocatedSize()
        pss = data[5] as Long
        threads = Thread.activeCount()
    }
}

fun activityMenus(w: WindowState): List<Menu> = listOf(
    Menu("View") {
        val tab = w.state("am_tab") { mutableStateOf(0) }
        listOf("CPU", "Memory", "Energy", "Disk", "Network").mapIndexed { i, n -> MenuItem(n, checked = tab.value == i) { tab.value = i } }
    },
)

@Composable
fun ActivityMonitorApp(w: WindowState) {
    val s = w.state("am") { Sampler() }
    val tab = w.state("am_tab") { mutableStateOf(0) }
    val c = MacTheme.colors
    LaunchedEffect(Unit) { while (true) { s.tick(); delay(1000) } }
    var selected by w.state("am_sel") { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(c.content)) {
        WindowToolbar(w) {
            T("Activity Monitor", weight = FontWeight.Bold)
            Spacer(Modifier.width(12.dp))
            IconBtn(Icons.Rounded.Close, enabled = selected != null) {
                selected?.let { id -> Mac.desktop.confirm("Quit “${AppNameOf(id)}”?", "Unsaved changes may be lost.", "Force Quit", destructive = true) { Mac.desktop.quitApp(id) } }
            }
            IconBtn(Icons.Rounded.Info) { Mac.desktop.launch("about") }
            Spacer(Modifier.weight(1f))
            Segmented(listOf("CPU", "Memory", "Energy", "Disk", "Network"), tab.value) { tab.value = it }
        }
        // Process table: MacDroid apps (each runs inside this process) + the process itself.
        val running = Mac.desktop.windows.groupBy { it.app.id }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
            Secondary("Process Name", Modifier.weight(2f))
            Secondary(when (tab.value) { 0 -> "% Load"; 1 -> "Memory"; 2 -> "Energy Impact"; 3 -> "Documents"; else -> "Windows" }, Modifier.weight(1f))
            Secondary("Windows", Modifier.weight(0.7f))
            Secondary("Space", Modifier.weight(0.7f))
        }
        HDivider()
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            val entries = running.entries.toList()
            itemsIndexed(entries, key = { _, e -> e.key }) { i, (id, ws) ->
                val share = 1f / (entries.size + 1)
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (selected == id) c.selection else if (i % 2 == 1) c.alternateRow else Color.Transparent)
                        .clickable { selected = id }
                        .contextMenu {
                            listOf(
                                MenuItem("Bring to Front") { ws.lastOrNull()?.let { Mac.desktop.focus(it) } },
                                MenuItem("Quit") { Mac.desktop.quitApp(id) },
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                        ItemIcon("app:$id", 18.dp); Spacer(Modifier.width(6.dp)); T(ws.first().app.name)
                    }
                    T(
                        when (tab.value) {
                            0 -> "%.1f".format((s.cpu.lastOrNull() ?: 0f) * 100 * share)
                            1 -> FileKinds.formatSize((s.pss * share).toLong())
                            2 -> "%.1f".format((s.cpu.lastOrNull() ?: 0f) * 10 * share)
                            3 -> ws.count { it.documentEdited }.let { if (it > 0) "$it unsaved" else "—" }
                            else -> ws.size.toString()
                        },
                        Modifier.weight(1f),
                    )
                    T(ws.size.toString(), Modifier.weight(0.7f))
                    T(ws.map { it.space + 1 }.distinct().joinToString(), Modifier.weight(0.7f))
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                        ItemIcon("app:about", 18.dp); Spacer(Modifier.width(6.dp)); T("MacDroid (pid ${Process.myPid()})")
                    }
                    T(
                        when (tab.value) {
                            0 -> "%.1f".format((s.cpu.lastOrNull() ?: 0f) * 100)
                            1 -> FileKinds.formatSize(s.pss)
                            2 -> "%.1f".format((s.cpu.lastOrNull() ?: 0f) * 10)
                            3 -> "—"
                            else -> Mac.desktop.windows.size.toString()
                        },
                        Modifier.weight(1f),
                    )
                    T("${s.threads} threads", Modifier.weight(1.4f))
                }
            }
        }
        HDivider()
        Box(Modifier.fillMaxWidth().height(150.dp).padding(12.dp)) {
            when (tab.value) {
                0 -> Footer(
                    listOf((if (s.systemCpu) "Load estimate" else "MacDroid CPU") to "%.0f %%".format((s.cpu.lastOrNull() ?: 0f) * 100), "Cores" to Mac.status.cpuCores.toString(),
                        "Chip" to Mac.status.chipName, "Uptime" to fmtUptime(Mac.status.uptimeMillis())),
                    "CPU LOAD", listOf(s.cpu.toList() to Color(0xFF30D158)), 1f,
                )
                1 -> Footer(
                    listOf("Physical Memory" to FileKinds.formatSize(s.memory.total), "Memory Used" to FileKinds.formatSize(s.memory.total - s.memory.available),
                        "Available" to FileKinds.formatSize(s.memory.available), "MacDroid" to FileKinds.formatSize(s.pss),
                        "Java Heap" to FileKinds.formatSize(s.heapUsed), "Native Heap" to FileKinds.formatSize(s.nativeHeap)),
                    if (s.memory.low) "MEMORY PRESSURE — HIGH" else "MEMORY PRESSURE", listOf(s.mem.toList() to if (s.memory.low) Color(0xFFFF453A) else Color(0xFF30D158)), 1f,
                )
                2 -> Footer(
                    listOf("Battery" to "${Mac.status.batteryLevel}%", "State" to if (Mac.status.charging) "Charging" else "On Battery",
                        "Temperature" to "%.1f °C".format(Mac.status.batteryTempC), "Voltage" to "${Mac.status.batteryVoltage} mV",
                        "Health" to Mac.status.batteryHealth),
                    "ENERGY IMPACT", listOf(s.cpu.map { it * 0.8f } to Color(0xFF0A84FF)), 1f,
                )
                3 -> Footer(
                    listOf("Capacity" to FileKinds.formatSize(s.storage.total), "Used" to FileKinds.formatSize(s.storage.total - s.storage.free),
                        "Available" to FileKinds.formatSize(s.storage.free)),
                    "STORAGE", null, 1f, bar = 1f - s.storage.free.toFloat() / s.storage.total.coerceAtLeast(1),
                )
                else -> Footer(
                    listOf("Data received" to FileKinds.formatSize(s.totalRx.coerceAtLeast(0)), "Data sent" to FileKinds.formatSize(s.totalTx.coerceAtLeast(0)),
                        "Received/sec" to FileKinds.formatSize((s.rx.lastOrNull() ?: 0f).toLong()), "Sent/sec" to FileKinds.formatSize((s.tx.lastOrNull() ?: 0f).toLong())),
                    "THROUGHPUT", listOf(s.rx.toList() to Color(0xFF0A84FF), s.tx.toList() to Color(0xFFFF453A)),
                    ((s.rx + s.tx).maxOrNull() ?: 1f).coerceAtLeast(1024f),
                )
            }
        }
    }
}

private fun AppNameOf(id: String) = com.macdroid.core.AppRegistry.get(id)?.name ?: id

fun fmtUptime(ms: Long): String {
    val m = ms / 60_000; val d = m / 1440; val h = (m / 60) % 24
    return if (d > 0) "${d}d ${h}h ${m % 60}m" else "${h}h ${m % 60}m"
}

@Composable
private fun Footer(stats: List<Pair<String, String>>, title: String, series: List<Pair<List<Float>, Color>>?, max: Float, bar: Float = 0f) {
    val c = MacTheme.colors
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            stats.forEach { (k, v) ->
                Row { Secondary("$k:", Modifier.width(130.dp)); T(v, weight = FontWeight.Medium) }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Secondary(title, size = 10.sp)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(if (c.dark) Color(0xFF111111) else Color(0xFFF7F7F7)).border(0.5.dp, c.separator, RoundedCornerShape(4.dp))) {
                if (series == null) {
                    Box(Modifier.align(Alignment.Center).fillMaxWidth(0.9f).height(22.dp).clip(RoundedCornerShape(4.dp)).background(c.control)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(bar.coerceIn(0f, 1f)).background(Color(0xFF0A84FF)))
                    }
                } else Graph(series, max)
            }
        }
    }
}

@Composable
private fun Graph(series: List<Pair<List<Float>, Color>>, max: Float) {
    Canvas(Modifier.fillMaxSize().padding(2.dp)) {
        for (gy in 1..3) drawLine(Color(0x22808080), Offset(0f, size.height * gy / 4), Offset(size.width, size.height * gy / 4))
        series.forEach { (data, col) ->
            if (data.size < 2) return@forEach
            val step = size.width / 89f
            val p = Path(); val fill = Path()
            data.forEachIndexed { i, v ->
                val x = size.width - (data.size - 1 - i) * step
                val y = size.height * (1f - (v / max).coerceIn(0f, 1f))
                if (i == 0) { p.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y) } else { p.lineTo(x, y); fill.lineTo(x, y) }
            }
            fill.lineTo(size.width, size.height); fill.close()
            drawPath(fill, col.copy(alpha = 0.25f))
            drawPath(p, col, style = Stroke(1.5.dp.toPx()))
        }
    }
}

