package com.macdroid.apps

import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Perms
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacButton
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MediaItem(
    val id: Long, val uri: Uri, val name: String, val path: String?, val dateTaken: Long,
    val bucket: String, val video: Boolean, val width: Int, val height: Int, val size: Long,
)

/** Decodes content:// or file images, sampled down to roughly [px]. Cached. */
object UriImages {
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cached(uri: Uri, px: Int): ImageBitmap? = cache.get("$uri:$px")

    suspend fun load(uri: Uri, px: Int, video: Boolean = false): ImageBitmap? = withContext(Dispatchers.IO) {
        cache.get("$uri:$px")?.let { return@withContext it }
        val bmp: Bitmap? = runCatching {
            val cr = Mac.app.contentResolver
            if (Build.VERSION.SDK_INT >= 29 && uri.scheme == "content" && (video || px <= 512)) {
                cr.loadThumbnail(uri, Size(px, px), null)
            } else if (video) {
                null
            } else {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                var sample = 1
                while (opts.outWidth / (sample * 2) >= px && opts.outHeight / (sample * 2) >= px) sample *= 2
                cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            }
        }.getOrNull()
        bmp?.asImageBitmap()?.also { cache.put("$uri:$px", it) }
    }
}

object PhotoLibrary {
    var items by mutableStateOf<List<MediaItem>>(emptyList())
    var loading by mutableStateOf(false)
    var loaded by mutableStateOf(false)
    private val favKey = "photo_favs"

    var favorites by mutableStateOf(Mac.app.getSharedPreferences("photos", 0).getStringSet(favKey, emptySet())!!.toSet())
        private set

    fun toggleFavorite(m: MediaItem) {
        val k = m.uri.toString()
        favorites = if (k in favorites) favorites - k else favorites + k
        Mac.app.getSharedPreferences("photos", 0).edit().putStringSet(favKey, favorites).apply()
    }

    fun load() {
        if (loading) return
        loading = true
        Thread {
            val out = mutableListOf<MediaItem>()
            fun query(base: Uri, video: Boolean) = runCatching {
                val proj = arrayOf(
                    MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA,
                    MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
                    MediaStore.MediaColumns.WIDTH, MediaStore.MediaColumns.HEIGHT, MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.DATE_TAKEN,
                )
                Mac.app.contentResolver.query(base, proj, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val taken = c.getLong(8).takeIf { it > 0 } ?: (c.getLong(3) * 1000)
                        out += MediaItem(
                            id, ContentUris.withAppendedId(base, id), c.getString(1) ?: "", c.getString(2), taken,
                            c.getString(4) ?: "Other", video, c.getInt(5), c.getInt(6), c.getLong(7),
                        )
                    }
                }
            }
            query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false)
            query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
            out.sortByDescending { it.dateTaken }
            Mac.main.post { items = out; loading = false; loaded = true }
        }.start()
    }
}

class PhotosUi {
    var album by mutableStateOf("library")   // library | favorites | videos | bucket:<name>
    var viewing by mutableStateOf<MediaItem?>(null)
    var zoom by mutableFloatStateOf(5f)       // columns
    var showInfo by mutableStateOf(false)
}

private fun PhotosUi.visible(): List<MediaItem> {
    val all = PhotoLibrary.items
    return when {
        album == "favorites" -> all.filter { it.uri.toString() in PhotoLibrary.favorites }
        album == "videos" -> all.filter { it.video }
        album.startsWith("bucket:") -> all.filter { it.bucket == album.removePrefix("bucket:") }
        else -> all
    }
}

private fun PhotosUi.step(d: Int) {
    val list = visible(); val cur = viewing ?: return
    val i = list.indexOf(cur)
    if (i >= 0) viewing = list.getOrNull((i + d).coerceIn(0, list.size - 1))
}

fun photosMenus(w: WindowState): List<Menu> {
    val ui = w.state("photos") { PhotosUi() }
    return listOf(
        Menu("File") {
            listOf(
                MenuItem("Refresh Library", shortcut = Shortcut(KeyEvent.KEYCODE_R)) { PhotoLibrary.load() },
                MenuItem("Share…", enabled = ui.viewing != null) { ui.viewing?.let { shareMedia(it) } },
                MenuItem("Open With Android App", enabled = ui.viewing != null) { ui.viewing?.let { openMediaExternally(it) } },
            )
        },
        Menu("View") {
            listOf(
                MenuItem("Zoom In", shortcut = Shortcut(KeyEvent.KEYCODE_EQUALS)) { ui.zoom = (ui.zoom - 1).coerceAtLeast(2f) },
                MenuItem("Zoom Out", shortcut = Shortcut(KeyEvent.KEYCODE_MINUS)) { ui.zoom = (ui.zoom + 1).coerceAtMost(12f) },
                MenuDivider,
                MenuItem("Show Info", checked = ui.showInfo, shortcut = Shortcut(KeyEvent.KEYCODE_I)) { ui.showInfo = !ui.showInfo },
                MenuItem("Back to Library", enabled = ui.viewing != null, shortcut = Shortcut(KeyEvent.KEYCODE_ESCAPE, cmd = false)) { ui.viewing = null },
                MenuItem("Next Photo", enabled = ui.viewing != null, shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_RIGHT, cmd = false)) { ui.step(1) },
                MenuItem("Previous Photo", enabled = ui.viewing != null, shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_LEFT, cmd = false)) { ui.step(-1) },
            )
        },
    )
}

private fun shareMedia(m: MediaItem) {
    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType(if (m.video) "video/*" else "image/*")
        .putExtra(android.content.Intent.EXTRA_STREAM, m.uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    Mac.androidApps.start(android.content.Intent.createChooser(i, "Share"), "Share")
}

private fun openMediaExternally(m: MediaItem) {
    val i = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(m.uri, if (m.video) "video/*" else "image/*")
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    Mac.androidApps.start(i, m.name)
}

private fun mediaMenu(ui: PhotosUi, m: MediaItem) = listOf(
    MenuItem("Open") { ui.viewing = m },
    MenuItem(if (m.uri.toString() in PhotoLibrary.favorites) "Unfavorite" else "Favorite") { PhotoLibrary.toggleFavorite(m) },
    MenuDivider,
    MenuItem("Share…") { shareMedia(m) },
    MenuItem("Open With Android App") { openMediaExternally(m) },
    MenuItem("Show in Files", enabled = m.path != null) {
        m.path?.let { p -> File(p).parentFile?.let { Mac.desktop.open("finder", mapOf("path" to it.absolutePath)) } }
    },
    MenuItem("Set as Wallpaper", enabled = !m.video && m.path != null) {
        m.path?.let { com.macdroid.ui.desktop.setAsWallpaper(File(it)) }
    },
)

@Composable
fun PhotosApp(w: WindowState) {
    val ui = w.state("photos") { PhotosUi() }
    val c = MacTheme.colors
    val granted = Perms.has(Perms.images)
    LaunchedEffect(granted) { if (granted && !PhotoLibrary.loaded) PhotoLibrary.load() }
    val viewing = ui.viewing
    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) {
            if (viewing != null) {
                IconBtn(Icons.AutoMirrored.Rounded.ArrowBack) { ui.viewing = null }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    T(viewing.name, weight = FontWeight.SemiBold)
                    Secondary(SimpleDateFormat("d MMMM yyyy  HH:mm", Locale.getDefault()).format(Date(viewing.dateTaken)), size = 11.sp)
                }
                IconBtn(if (viewing.uri.toString() in PhotoLibrary.favorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder) { PhotoLibrary.toggleFavorite(viewing) }
                IconBtn(Icons.Rounded.Info, selected = ui.showInfo) { ui.showInfo = !ui.showInfo }
                IconBtn(Icons.Rounded.IosShare) { shareMedia(viewing) }
            } else {
                T(albumTitle(ui.album), weight = FontWeight.Bold, size = 15.sp)
                Spacer(Modifier.width(8.dp))
                Secondary("${ui.visible().size} items")
                Spacer(Modifier.weight(1f))
                IconBtn(Icons.Rounded.ZoomOut) { ui.zoom = (ui.zoom + 1).coerceAtMost(12f) }
                IconBtn(Icons.Rounded.ZoomIn) { ui.zoom = (ui.zoom - 1).coerceAtLeast(2f) }
                IconBtn(Icons.Rounded.Refresh) { PhotoLibrary.load() }
            }
        }
        Row(Modifier.fillMaxSize()) {
            PhotosSidebar(ui)
            VDivider()
            Box(Modifier.weight(1f).fillMaxHeight().background(if (viewing != null) Color.Black else c.content)) {
                when {
                    !granted -> AccessPrompt()
                    viewing != null -> PhotoViewer(ui, viewing)
                    PhotoLibrary.loading && PhotoLibrary.items.isEmpty() -> Secondary("Loading library…", Modifier.align(Alignment.Center))
                    ui.visible().isEmpty() -> Secondary("No photos", Modifier.align(Alignment.Center))
                    else -> PhotoGrid(ui)
                }
            }
            if (viewing != null && ui.showInfo) {
                VDivider()
                Column(Modifier.width(220.dp).fillMaxHeight().background(c.sidebar).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T("Info", weight = FontWeight.Bold)
                    InfoLine("Name", viewing.name)
                    InfoLine("Taken", SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(viewing.dateTaken)))
                    InfoLine("Dimensions", if (viewing.width > 0) "${viewing.width} × ${viewing.height}" else "—")
                    InfoLine("Size", com.macdroid.core.FileKinds.formatSize(viewing.size))
                    InfoLine("Album", viewing.bucket)
                    viewing.path?.let { InfoLine("Path", it, 4) }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(k: String, v: String, lines: Int = 1) {
    Column { Secondary(k, size = 11.sp); T(v, maxLines = lines) }
}

private fun albumTitle(a: String) = when {
    a == "favorites" -> "Favorites"
    a == "videos" -> "Videos"
    a.startsWith("bucket:") -> a.removePrefix("bucket:")
    else -> "Library"
}

@Composable
private fun PhotosSidebar(ui: PhotosUi) {
    val c = MacTheme.colors
    val buckets = PhotoLibrary.items.groupingBy { it.bucket }.eachCount().entries.sortedByDescending { it.value }
    androidx.compose.foundation.lazy.LazyColumn(Modifier.width(190.dp).fillMaxHeight().background(c.sidebar).padding(horizontal = 8.dp)) {
        item { SidebarHeader("Photos") }
        item { SidebarItem(Icons.Rounded.PhotoLibrary, "Library", ui.album == "library", trailing = PhotoLibrary.items.size.toString()) { ui.album = "library"; ui.viewing = null } }
        item { SidebarItem(Icons.Rounded.Favorite, "Favorites", ui.album == "favorites") { ui.album = "favorites"; ui.viewing = null } }
        item { SidebarItem(Icons.Rounded.Videocam, "Videos", ui.album == "videos") { ui.album = "videos"; ui.viewing = null } }
        if (buckets.isNotEmpty()) item { SidebarHeader("Albums") }
        buckets.forEach { (b, n) ->
            item(key = "b:$b") { SidebarItem(Icons.Rounded.Folder, b, ui.album == "bucket:$b", trailing = n.toString()) { ui.album = "bucket:$b"; ui.viewing = null } }
        }
    }
}

@Composable
fun AccessPrompt(what: String = "photos and videos", perms: Array<String> = Perms.images, icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Image) {
    Column(Modifier.fillMaxSize().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, Modifier.padding(8.dp).size(40.dp), tint = MacTheme.colors.textSecondary)
        T("MacDroid needs access to your $what", weight = FontWeight.SemiBold, size = 15.sp)
        Spacer(Modifier.height(6.dp))
        Secondary("Your media stays on this device.")
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacButton("Allow Access", primary = true) { Perms.request(perms) }
            MacButton("Open Settings") { Perms.openAppSettings() }
        }
    }
}

@Composable
private fun PhotoGrid(ui: PhotosUi) {
    val list = ui.visible()
    val state = rememberLazyGridState()
    val fmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val groups = list.groupBy { fmt.format(Date(it.dateTaken)) }
    LazyVerticalGrid(GridCells.Fixed(ui.zoom.toInt()), Modifier.fillMaxSize().scrollbar(state), state, contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp)) {
        groups.forEach { (month, items) ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "h:$month") {
                T(month, Modifier.padding(start = 6.dp, top = 10.dp, bottom = 6.dp), weight = FontWeight.Bold, size = 15.sp)
            }
            items(items, key = { it.uri.toString() }) { m -> Thumb(ui, m) }
        }
    }
}

@Composable
private fun Thumb(ui: PhotosUi, m: MediaItem) {
    val bmp by produceState(UriImages.cached(m.uri, 256), m.uri) { if (value == null) value = UriImages.load(m.uri, 256, m.video) }
    Box(
        Modifier.padding(1.5.dp).aspectRatio(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).background(Color(0x22808080))
            .clickAndDouble(onClick = { ui.viewing = m }, onDouble = { ui.viewing = m })
            .contextMenu { mediaMenu(ui, m) },
    ) {
        bmp?.let { Image(it, m.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (m.video) Icon(Icons.Rounded.Videocam, null, Modifier.align(Alignment.BottomStart).padding(4.dp), tint = Color.White)
        if (m.uri.toString() in PhotoLibrary.favorites) Icon(Icons.Rounded.Favorite, null, Modifier.align(Alignment.BottomEnd).padding(4.dp), tint = Color.White)
    }
}

@Composable
private fun PhotoViewer(ui: PhotosUi, m: MediaItem) {
    val full by produceState(UriImages.cached(m.uri, 2048) ?: UriImages.cached(m.uri, 256), m.uri) {
        value = UriImages.load(m.uri, if (m.video) 1024 else 2048, m.video)
    }
    var scale by androidx.compose.runtime.remember(m.uri) { mutableStateOf(1f) }
    var offset by androidx.compose.runtime.remember(m.uri) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    Box(
        Modifier.fillMaxSize().contextMenu { mediaMenu(ui, m) }
            .pointerInput(m.uri) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 8f)
                    offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        full?.let {
            Image(it, m.name, Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }, contentScale = ContentScale.Fit)
        }
        if (m.video) {
            MacButton("Play Video", primary = true, icon = Icons.Rounded.Videocam) { openMediaExternally(m) }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, tint = Color.White) { ui.step(-1) }
            IconBtn(Icons.AutoMirrored.Rounded.ArrowForward, tint = Color.White) { ui.step(1) }
        }
    }
}
