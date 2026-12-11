package com.macdroid.ui.icons

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.macdroid.core.FileKind
import com.macdroid.core.FileKinds
import com.macdroid.core.Mac
import com.macdroid.ui.theme.Inter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object Thumbs {
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun cached(f: File, px: Int): ImageBitmap? = cache.get("${f.path}:${f.lastModified()}:$px")

    suspend fun load(f: File, px: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "${f.path}:${f.lastModified()}:$px"
        cache.get(key)?.let { return@withContext it }
        try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            if (o.outWidth <= 0) return@withContext null
            var sample = 1
            while (o.outWidth / (sample * 2) >= px && o.outHeight / (sample * 2) >= px) sample *= 2
            val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
            bmp.asImageBitmap().also { cache.put(key, it) }
        } catch (_: Throwable) { null }
    }
}

@Composable
fun FolderIcon(modifier: Modifier, tint: Color = Color(0xFF5AB4F5), emblem: (@Composable () -> Unit)? = null) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val back = Color(tint.red * 0.85f, tint.green * 0.85f, tint.blue * 0.92f)
            val tab = Path().apply {
                moveTo(w * 0.06f, h * 0.24f)
                lineTo(w * 0.38f, h * 0.24f)
                lineTo(w * 0.45f, h * 0.31f)
                lineTo(w * 0.94f, h * 0.31f)
                lineTo(w * 0.94f, h * 0.84f)
                lineTo(w * 0.06f, h * 0.84f)
                close()
            }
            drawPath(tab, back)
            drawRoundRect(
                Brush.verticalGradient(listOf(tint.copy(alpha = 1f), Color(tint.red * 0.9f, tint.green * 0.92f, tint.blue))),
                Offset(w * 0.06f, h * 0.36f), Size(w * 0.88f, h * 0.5f), CornerRadius(w * 0.05f),
            )
            drawLine(Color.White.copy(alpha = 0.35f), Offset(w * 0.08f, h * 0.38f), Offset(w * 0.92f, h * 0.38f), w * 0.01f)
        }
        emblem?.invoke()
    }
}

/** Icon for a file in Files, on the desktop, etc. Images get real thumbnails. */
@Composable
fun FileIcon(file: File, size: Dp, modifier: Modifier = Modifier, thumbnails: Boolean = true) {
    val kind = remember(file.path, file.isDirectory) { FileKinds.kindOf(file) }
    when (kind) {
        FileKind.Folder -> {
            val special = when (file.absolutePath) {
                Mac.files.trash.absolutePath -> "trash"
                else -> null
            }
            if (special == "trash") TrashIcon(modifier.size(size), full = !Mac.files.trashIsEmpty)
            else FolderIcon(modifier.size(size))
        }
        FileKind.Image -> if (thumbnails) {
            val px = with(androidx.compose.ui.platform.LocalDensity.current) { size.roundToPx() }
            var bmp by remember(file.path) { mutableStateOf(Thumbs.cached(file, px)) }
            LaunchedEffect(file.path, file.lastModified()) { if (bmp == null) bmp = Thumbs.load(file, px) }
            val b = bmp
            if (b != null) {
                Box(modifier.size(size), contentAlignment = Alignment.Center) {
                    Image(b, null, Modifier.padding(size * 0.08f).clip(RoundedCornerShape(3.dp)).border(1.5.dp, Color.White, RoundedCornerShape(3.dp)), contentScale = ContentScale.Fit)
                }
            } else DocIcon(file, size, modifier)
        } else DocIcon(file, size, modifier)
        else -> DocIcon(file, size, modifier)
    }
}

@Composable
fun DocIcon(file: File, size: Dp, modifier: Modifier = Modifier) {
    val kind = FileKinds.kindOf(file)
    val ext = file.extension.uppercase().take(4)
    val tm = rememberTextMeasurer()
    val (badge, glyph) = when (kind) {
        FileKind.Pdf -> Color(0xFFE5483B) to Icons.Rounded.PictureAsPdf
        FileKind.Audio -> Color(0xFFFF2D55) to Icons.Rounded.MusicNote
        FileKind.Video -> Color(0xFF5E5CE6) to Icons.Rounded.Movie
        FileKind.Archive -> Color(0xFF8E8E93) to Icons.Rounded.Archive
        FileKind.Code -> Color(0xFF34C759) to Icons.Rounded.Code
        FileKind.Web -> Color(0xFF0A84FF) to Icons.Rounded.Language
        FileKind.Apk -> Color(0xFF3DDC84) to Icons.Rounded.Android
        FileKind.Image -> Color(0xFF30B0C7) to Icons.Rounded.Description
        else -> Color(0xFF8E8E93) to Icons.Rounded.Description
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val l = w * 0.2f; val t = w * 0.08f; val r = w * 0.8f; val b = w * 0.92f
            val fold = w * 0.16f
            val page = Path().apply { moveTo(l, t); lineTo(r - fold, t); lineTo(r, t + fold); lineTo(r, b); lineTo(l, b); close() }
            drawPath(page, Color(0xFFFDFDFD))
            drawPath(page, Color(0x33000000), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.012f))
            val corner = Path().apply { moveTo(r - fold, t); lineTo(r - fold, t + fold); lineTo(r, t + fold); close() }
            drawPath(corner, Color(0xFFE0E0E0))
            if (kind == FileKind.Text || kind == FileKind.Code || kind == FileKind.Other || kind == FileKind.Document) {
                for (i in 0 until 6) {
                    val y = t + w * 0.26f + i * w * 0.075f
                    drawLine(Color(0x22000000), Offset(l + w * 0.08f, y), Offset(r - w * 0.08f - (if (i % 3 == 2) w * 0.15f else 0f), y), w * 0.018f)
                }
            }
            if (ext.isNotEmpty() && w > 30) {
                val style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = (w * 0.11f).toSp(), color = Color.White)
                val m = tm.measure(ext, style)
                val bw = m.size.width + w * 0.08f
                val bh = m.size.height.toFloat()
                drawRoundRect(badge, Offset((w - bw) / 2, b - bh - w * 0.08f), Size(bw, bh), CornerRadius(w * 0.03f))
                drawText(m, topLeft = Offset((w - m.size.width) / 2, b - bh - w * 0.08f))
            }
        }
        if (kind != FileKind.Text && kind != FileKind.Other && kind != FileKind.Document) {
            Icon(glyph, null, Modifier.size(size * 0.3f).padding(bottom = size * 0.06f), tint = badge)
        }
    }
}

@Suppress("unused")
private fun Modifier.bg(c: Color) = background(c)
