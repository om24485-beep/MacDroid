package com.macdroid.apps

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.FileKind
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.components.VDivider
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.components.scrollbar
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.desktop.setAsWallpaper
import com.macdroid.ui.desktop.showInfo
import com.macdroid.ui.theme.MacTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Thread-safe wrapper around [PdfRenderer] (which allows only one open page at a time). */
class PdfDoc(val file: File) {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    private val lock = Mutex()
    val pageCount = renderer.pageCount
    val aspects: List<Float> = (0 until pageCount).map { i -> renderer.openPage(i).use { it.width.toFloat() / it.height.coerceAtLeast(1) } }

    suspend fun render(index: Int, widthPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                renderer.openPage(index).use { page ->
                    val w = widthPx.coerceIn(64, 2400)
                    val h = (w * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    fun close() { runCatching { renderer.close(); pfd.close() } }
}

class PreviewState(initial: File?) {
    var file by mutableStateOf(initial)
    var zoom by mutableFloatStateOf(1f)
    var rotation by mutableIntStateOf(0)
    var pan by mutableStateOf(Offset.Zero)
    var showSidebar by mutableStateOf(true)
    var page by mutableIntStateOf(0)
    var pdf: PdfDoc? = null
    var error by mutableStateOf<String?>(null)

    val isPdf get() = file?.let { FileKinds.kindOf(it) == FileKind.Pdf } == true

    fun siblings(): List<File> {
        val f = file ?: return emptyList()
        return f.parentFile?.listFiles()?.filter { it.isFile && FileKinds.kindOf(it) == FileKind.Image }?.sortedBy { it.name.lowercase() } ?: listOf(f)
    }

    fun step(d: Int) {
        val s = siblings(); val i = s.indexOf(file)
        if (i >= 0 && s.isNotEmpty()) { file = s[(i + d + s.size) % s.size]; resetView() }
    }

    fun resetView() { zoom = 1f; rotation = 0; pan = Offset.Zero }
}

/** Saves the image rotated by [degrees]. */
private fun saveRotated(f: File, degrees: Int) {
    com.macdroid.ui.desktop.fileOp("Rotate") {
        val src = BitmapFactory.decodeFile(f.absolutePath) ?: error("Unsupported image")
        val out = Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)
        val fmt = if (f.extension.equals("png", true)) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        FileOutputStream(f).use { out.compress(fmt, 95, it) }
    }
}

fun previewMenus(w: WindowState): List<Menu> {
    val st = w.state("preview") { PreviewState(w.args["path"]?.let(::File)) }
    return listOf(
        Menu("File") {
            val f = st.file
            listOf(
                MenuItem("Show in Files", enabled = f != null) { f?.parentFile?.let { Mac.desktop.open("finder", mapOf("path" to it.absolutePath)) } },
                MenuItem("Get Info", enabled = f != null, shortcut = Shortcut(KeyEvent.KEYCODE_I)) { f?.let { showInfo(it) } },
                MenuItem("Share…", enabled = f != null) { f?.let { Mac.androidApps.share(it) } },
                MenuItem("Open With Android App", enabled = f != null) { f?.let { Mac.androidApps.openWithAndroid(it) } },
                MenuDivider,
                MenuItem("Set as Wallpaper", enabled = f != null && !st.isPdf) { f?.let { setAsWallpaper(it) } },
            )
        },
        Menu("View") {
            listOf(
                MenuItem("Actual Size", shortcut = Shortcut(KeyEvent.KEYCODE_0)) { st.resetView() },
                MenuItem("Zoom In", shortcut = Shortcut(KeyEvent.KEYCODE_EQUALS)) { st.zoom = (st.zoom * 1.25f).coerceAtMost(10f) },
                MenuItem("Zoom Out", shortcut = Shortcut(KeyEvent.KEYCODE_MINUS)) { st.zoom = (st.zoom / 1.25f).coerceAtLeast(0.2f) },
                MenuDivider,
                MenuItem("Thumbnails", checked = st.showSidebar, shortcut = Shortcut(KeyEvent.KEYCODE_2, alt = true)) { st.showSidebar = !st.showSidebar },
                MenuItem("Next", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_RIGHT, cmd = false)) { if (st.isPdf) st.page = (st.page + 1).coerceAtMost((st.pdf?.pageCount ?: 1) - 1) else st.step(1) },
                MenuItem("Previous", shortcut = Shortcut(KeyEvent.KEYCODE_DPAD_LEFT, cmd = false)) { if (st.isPdf) st.page = (st.page - 1).coerceAtLeast(0) else st.step(-1) },
            )
        },
        Menu("Tools") {
            listOf(
                MenuItem("Rotate Left", shortcut = Shortcut(KeyEvent.KEYCODE_L), enabled = !st.isPdf) { st.rotation -= 90 },
                MenuItem("Rotate Right", shortcut = Shortcut(KeyEvent.KEYCODE_R), enabled = !st.isPdf) { st.rotation += 90 },
                MenuItem("Save Rotation", enabled = !st.isPdf && st.rotation % 360 != 0) {
                    st.file?.let { f -> saveRotated(f, st.rotation); st.rotation = 0 }
                },
            )
        },
    )
}

@Composable
fun PreviewApp(w: WindowState) {
    val st = w.state("preview") { PreviewState(w.args["path"]?.let(::File)) }
    val c = MacTheme.colors
    val f = st.file
    LaunchedEffect(f) { w.title = f?.name ?: "Preview" }
    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) {
            IconBtn(Icons.Rounded.ViewSidebar, selected = st.showSidebar) { st.showSidebar = !st.showSidebar }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                T(f?.name ?: "No document", weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                if (f != null) Secondary(
                    if (st.isPdf) "Page ${st.page + 1} of ${st.pdf?.pageCount ?: "?"}" else FileKinds.formatSize(f.length()), size = 11.sp,
                )
            }
            IconBtn(Icons.Rounded.ZoomOut) { st.zoom = (st.zoom / 1.25f).coerceAtLeast(0.2f) }
            IconBtn(Icons.Rounded.ZoomIn) { st.zoom = (st.zoom * 1.25f).coerceAtMost(10f) }
            if (!st.isPdf) {
                IconBtn(Icons.AutoMirrored.Rounded.RotateLeft) { st.rotation -= 90 }
                IconBtn(Icons.AutoMirrored.Rounded.RotateRight) { st.rotation += 90 }
            }
            IconBtn(Icons.Rounded.Info) { f?.let { showInfo(it) } }
            IconBtn(Icons.Rounded.IosShare) { f?.let { Mac.androidApps.share(it) } }
        }
        Box(Modifier.fillMaxSize().background(if (c.dark) Color(0xFF1E1E1E) else Color(0xFFE8E8E8))) {
            when {
                f == null -> Secondary("Open an image or PDF from Files.", Modifier.align(Alignment.Center))
                !f.exists() -> Secondary("“${f.name}” can’t be found.", Modifier.align(Alignment.Center))
                st.isPdf -> PdfView(w, st, f)
                else -> ImageView(st, f)
            }
        }
    }
}

@Composable
private fun ImageView(st: PreviewState, f: File) {
    val c = MacTheme.colors
    Row(Modifier.fillMaxSize()) {
        if (st.showSidebar) {
            val sibs = st.siblings()
            val ls = rememberLazyListState()
            LazyColumn(Modifier.width(110.dp).fillMaxHeight().background(c.sidebar).scrollbar(ls), ls) {
                items(sibs.size) { i ->
                    val s = sibs[i]
                    val bmp by produceState(com.macdroid.ui.icons.Thumbs.cached(s, 160), s) { if (value == null) value = com.macdroid.ui.icons.Thumbs.load(s, 160) }
                    Box(
                        Modifier.fillMaxWidth().padding(8.dp).aspectRatio(1f)
                            .border(2.dp, if (s == f) c.accent else Color.Transparent)
                            .clickable { st.file = s; st.resetView() },
                        contentAlignment = Alignment.Center,
                    ) { bmp?.let { Image(it, s.name, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit) } }
                }
            }
            VDivider()
        }
        val img by produceState<ImageBitmap?>(null, f, f.lastModified()) {
            st.error = null
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, o)
                    var sample = 1
                    while (o.outWidth / (sample * 2) >= 2400 || o.outHeight / (sample * 2) >= 2400) sample *= 2
                    BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                }.getOrNull()
            }
            if (value == null) st.error = "This image can’t be opened."
        }
        Box(
            Modifier.weight(1f).fillMaxHeight()
                .contextMenu { com.macdroid.ui.desktop.fileMenu(listOf(f)) }
                .pointerInput(f) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        st.zoom = (st.zoom * zoom).coerceIn(0.2f, 10f)
                        st.pan += pan
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            img?.let {
                Image(
                    it, f.name,
                    Modifier.fillMaxSize().padding(10.dp).graphicsLayer {
                        scaleX = st.zoom; scaleY = st.zoom; rotationZ = st.rotation.toFloat()
                        translationX = st.pan.x; translationY = st.pan.y
                    },
                    contentScale = ContentScale.Fit,
                )
            }
            st.error?.let { Secondary(it) }
        }
    }
}

@Composable
private fun PdfView(w: WindowState, st: PreviewState, f: File) {
    val c = MacTheme.colors
    val doc by produceState<PdfDoc?>(null, f) {
        st.pdf?.close(); st.pdf = null; st.error = null
        value = withContext(Dispatchers.IO) { runCatching { PdfDoc(f) }.onFailure { st.error = "This PDF can’t be opened (${it.message ?: "unknown error"})." }.getOrNull() }
        st.pdf = value; st.page = 0
    }
    androidx.compose.runtime.DisposableEffect(w) { w.onDestroy = { st.pdf?.close() }; onDispose { } }
    val d = doc
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Secondary(st.error ?: "Opening…") }
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(st.page) { if (listState.firstVisibleItemIndex != st.page) listState.animateScrollToItem(st.page) }
    LaunchedEffect(listState.firstVisibleItemIndex) { st.page = listState.firstVisibleItemIndex }
    Row(Modifier.fillMaxSize()) {
        if (st.showSidebar) {
            val ts = rememberLazyListState()
            LazyColumn(Modifier.width(120.dp).fillMaxHeight().background(c.sidebar).scrollbar(ts), ts) {
                items(d.pageCount) { i ->
                    val bmp by produceState<ImageBitmap?>(null, d, i) { value = d.render(i, 200) }
                    Column(Modifier.fillMaxWidth().clickable { st.page = i }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(d.aspects[i]).background(Color.White)
                                .border(2.dp, if (st.page == i) c.accent else Color(0x33000000)),
                        ) { bmp?.let { Image(it, null, Modifier.fillMaxSize()) } }
                        Secondary("${i + 1}", size = 11.sp)
                    }
                }
            }
            VDivider()
        }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val pageWidthDp = (maxWidth - 40.dp) * st.zoom
            val pxW = with(androidx.compose.ui.platform.LocalDensity.current) { pageWidthDp.toPx().toInt() }
            val hs = rememberScrollState()
            LazyColumn(
                Modifier.fillMaxSize().scrollbar(listState).horizontalScroll(hs, enabled = st.zoom > 1f),
                listState,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            ) {
                items(d.pageCount) { i ->
                    val bmp by produceState<ImageBitmap?>(null, d, i, pxW / 200) { value = d.render(i, pxW) }
                    Box(Modifier.width(pageWidthDp).aspectRatio(d.aspects[i]).background(Color.White)) {
                        bmp?.let { Image(it, "Page ${i + 1}", Modifier.fillMaxSize()) }
                    }
                }
            }
        }
    }
}
