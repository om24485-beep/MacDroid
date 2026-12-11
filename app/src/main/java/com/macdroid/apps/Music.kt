package com.macdroid.apps

import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Perms
import com.macdroid.core.Shortcut
import com.macdroid.core.Track
import com.macdroid.core.WindowState
import com.macdroid.ui.components.HDivider
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacSlider
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.SidebarHeader
import com.macdroid.ui.components.SidebarItem
import com.macdroid.ui.components.T
import com.macdroid.ui.components.VDivider
import com.macdroid.ui.components.clickAndDouble
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.components.scrollbar
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.theme.MacTheme

class MusicUi {
    var view by mutableStateOf("songs")       // songs | artists | albums | queue | artist:<x> | album:<x>
    var query by mutableStateOf("")
    var selected by mutableStateOf<String?>(null)
}

private fun MusicUi.tracks(): List<Track> {
    val m = Mac.music
    val base = when {
        view == "queue" -> m.queue
        view.startsWith("artist:") -> m.library.filter { it.artist == view.removePrefix("artist:") }
        view.startsWith("album:") -> m.library.filter { it.album == view.removePrefix("album:") }
        else -> m.library
    }
    val q = query.trim()
    return if (q.isEmpty()) base else base.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
}

fun fmtTime(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

fun musicMenus(w: WindowState): List<Menu> {
    val m = Mac.music
    return listOf(
        Menu("Controls") {
            listOf(
                MenuItem(if (m.playing) "Pause" else "Play", shortcut = Shortcut(KeyEvent.KEYCODE_SPACE, cmd = false)) { m.toggle() },
                MenuItem("Next", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_RIGHT)) { m.next() },
                MenuItem("Previous", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_LEFT)) { m.previous() },
                MenuItem("Stop") { m.stop() },
                MenuDivider,
                MenuItem("Shuffle", checked = m.shuffle) { m.shuffle = !m.shuffle },
                MenuItem("Repeat", checked = m.repeat) { m.repeat = !m.repeat },
                MenuDivider,
                MenuItem("Increase Volume", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_UP)) { Mac.status.changeVolume((Mac.status.volume + 0.0625f).coerceAtMost(1f)) },
                MenuItem("Decrease Volume", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_DOWN)) { Mac.status.changeVolume((Mac.status.volume - 0.0625f).coerceAtLeast(0f)) },
            )
        },
        Menu("File") { listOf(MenuItem("Refresh Library", shortcut = Shortcut(KeyEvent.KEYCODE_R)) { m.loadLibrary() }) },
    )
}

@Composable
fun Artwork(t: Track?, size: Dp, corner: Dp = 6.dp) {
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, t?.uri) {
        value = t?.uri?.let { u -> if (u.scheme == "content") UriImages.load(u, 256, video = true) else null }
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Color(0xFFFF5E7E), Color(0xFFB04BFF)))),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, Modifier.size(size * 0.5f), tint = Color.White)
    }
}

@Composable
fun MusicApp(w: WindowState) {
    val ui = w.state("music") { MusicUi() }
    val m = Mac.music
    val c = MacTheme.colors
    val granted = Perms.has(Perms.audio)
    LaunchedEffect(granted) { if (granted && !m.libraryLoaded) m.loadLibrary() }
    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) { PlayerBar() }
        Row(Modifier.weight(1f)) {
            LazyColumn(Modifier.width(190.dp).fillMaxHeight().background(c.sidebar).padding(horizontal = 8.dp)) {
                item {
                    MacTextField(ui.query, { ui.query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = "Search", leading = Icons.Rounded.Search, rounded = true)
                }
                item { SidebarHeader("Library") }
                item { SidebarItem(Icons.Rounded.MusicNote, "Songs", ui.view == "songs", trailing = m.library.size.toString()) { ui.view = "songs" } }
                item { SidebarItem(Icons.Rounded.Person, "Artists", ui.view == "artists" || ui.view.startsWith("artist:")) { ui.view = "artists" } }
                item { SidebarItem(Icons.Rounded.Album, "Albums", ui.view == "albums" || ui.view.startsWith("album:")) { ui.view = "albums" } }
                item { SidebarHeader("Playback") }
                item { SidebarItem(Icons.AutoMirrored.Rounded.QueueMusic, "Up Next", ui.view == "queue", trailing = m.queue.size.takeIf { it > 0 }?.toString()) { ui.view = "queue" } }
            }
            VDivider()
            Box(Modifier.weight(1f).fillMaxHeight().background(c.content)) {
                when {
                    !granted -> AccessPrompt("music", Perms.audio, Icons.Rounded.MusicNote)
                    ui.view == "artists" -> GroupList(m.library.groupBy { it.artist }) { ui.view = "artist:$it" }
                    ui.view == "albums" -> GroupList(m.library.groupBy { it.album }) { ui.view = "album:$it" }
                    !m.libraryLoaded && ui.view != "queue" -> Secondary("Loading…", Modifier.align(Alignment.Center))
                    ui.tracks().isEmpty() -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(40.dp), tint = c.textTertiary)
                        T("No songs", weight = FontWeight.SemiBold)
                        Secondary("Add music files to your device’s Music folder.")
                    }
                    else -> SongList(ui)
                }
            }
        }
    }
}

@Composable
private fun GroupList(groups: Map<String, List<Track>>, onOpen: (String) -> Unit) {
    val state = rememberLazyListState()
    val keys = groups.keys.sortedBy { it.lowercase() }
    LazyColumn(Modifier.fillMaxSize().scrollbar(state), state) {
        itemsIndexed(keys) { _, k ->
            Row(
                Modifier.fillMaxWidth().clickAndDouble({ onOpen(k) }, { onOpen(k) }).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(groups[k]?.firstOrNull(), 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    T(k.ifBlank { "Unknown" }, weight = FontWeight.Medium)
                    Secondary("${groups[k]?.size ?: 0} songs")
                }
            }
            HDivider(Modifier.padding(start = 64.dp))
        }
    }
}

@Composable
private fun SongList(ui: MusicUi) {
    val m = Mac.music
    val c = MacTheme.colors
    val tracks = ui.tracks()
    val state = rememberLazyListState()
    Column(Modifier.fillMaxSize()) {
        if (ui.view.startsWith("artist:") || ui.view.startsWith("album:")) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(tracks.firstOrNull(), 90.dp, 8.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    T(ui.view.substringAfter(':'), size = 22.sp, weight = FontWeight.Bold)
                    Secondary("${tracks.size} songs · ${fmtTime(tracks.sumOf { it.durationMs })}")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.macdroid.ui.components.MacButton("Play", primary = true, icon = Icons.Rounded.PlayArrow) { m.shuffle = false; m.playQueue(tracks, 0) }
                        com.macdroid.ui.components.MacButton("Shuffle", icon = Icons.Rounded.Shuffle) { m.shuffle = true; m.playQueue(tracks, tracks.indices.random()) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp)) {
            Secondary("Title", Modifier.weight(2f)); Secondary("Artist", Modifier.weight(1.2f)); Secondary("Album", Modifier.weight(1.2f)); Secondary("Time", Modifier.width(50.dp))
        }
        HDivider()
        LazyColumn(Modifier.fillMaxSize().scrollbar(state), state) {
            itemsIndexed(tracks, key = { i, t -> "$i:${t.id}" }) { i, t ->
                val current = m.current?.id == t.id
                val selected = ui.selected == t.id
                Row(
                    Modifier.fillMaxWidth()
                        .background(when { selected -> c.selection; i % 2 == 1 -> c.alternateRow; else -> Color.Transparent })
                        .clickAndDouble({ ui.selected = t.id }, { if (ui.view == "queue") m.playQueue(m.queue, i) else m.playQueue(tracks, i) })
                        .contextMenu {
                            listOf(
                                MenuItem("Play") { m.playQueue(tracks, i) },
                                MenuItem("Play Next") {
                                    val q = m.queue.toMutableList(); q.add((m.index + 1).coerceIn(0, q.size), t)
                                    if (m.current == null) m.playQueue(q, 0) else m.queue = q
                                },
                                MenuItem("Add to Up Next") { if (m.current == null) m.playQueue(listOf(t), 0) else m.queue = m.queue + t },
                                MenuDivider,
                                MenuItem("Go to Artist") { ui.view = "artist:${t.artist}" },
                                MenuItem("Go to Album") { ui.view = "album:${t.album}" },
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(18.dp)) {
                            if (current) Icon(if (m.playing) Icons.Rounded.VolumeUp else Icons.Rounded.Pause, null, Modifier.size(13.dp), tint = c.accent)
                        }
                        T(t.title, color = if (current) c.accent else Color.Unspecified, weight = if (current) FontWeight.SemiBold else FontWeight.Normal)
                    }
                    Secondary(t.artist, Modifier.weight(1.2f))
                    Secondary(t.album, Modifier.weight(1.2f))
                    Secondary(fmtTime(t.durationMs), Modifier.width(50.dp))
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PlayerBar() {
    val m = Mac.music
    val c = MacTheme.colors
    IconBtn(Icons.Rounded.Shuffle, selected = m.shuffle, iconSize = 15.dp) { m.shuffle = !m.shuffle }
    IconBtn(Icons.Rounded.SkipPrevious) { m.previous() }
    IconBtn(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, size = 32.dp, iconSize = 24.dp, tint = c.text) { m.toggle() }
    IconBtn(Icons.Rounded.SkipNext) { m.next() }
    IconBtn(Icons.Rounded.Repeat, selected = m.repeat, iconSize = 15.dp) { m.repeat = !m.repeat }
    Spacer(Modifier.width(10.dp))
    Row(
        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(6.dp)).background(c.control).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val t = m.current
        Artwork(t, 32.dp, 4.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            if (t == null) {
                Secondary("Not Playing")
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(t.title, Modifier.weight(1f), size = 12.sp, weight = FontWeight.Medium)
                    Secondary("${fmtTime(m.positionMs.toLong())} / ${fmtTime(m.durationMs.toLong())}", size = 10.sp)
                }
                MacSlider(
                    if (m.durationMs > 0) m.positionMs.toFloat() / m.durationMs else 0f,
                    { m.seek((it * m.durationMs).toInt()) },
                    Modifier.fillMaxWidth().height(12.dp), trackHeight = 3.dp, knob = 8.dp,
                )
            }
        }
    }
    Spacer(Modifier.width(10.dp))
    Icon(Icons.Rounded.VolumeUp, null, Modifier.size(14.dp), tint = c.textSecondary)
    MacSlider(Mac.status.volume, { Mac.status.changeVolume(it) }, Modifier.width(80.dp), trackHeight = 3.dp, knob = 12.dp)
}
