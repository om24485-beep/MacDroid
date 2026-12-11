package com.macdroid.ui.desktop

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import com.macdroid.core.Mac
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

data class WallpaperPreset(val id: String, val name: String, val draw: DrawScope.(dark: Boolean) -> Unit)

/** Procedurally drawn wallpapers – original artwork that scales to any display. */
val Wallpapers = listOf(
    WallpaperPreset("dunes", "Dunes") { dark -> layeredHills(
        if (dark) listOf(0xFF0E0B26, 0xFF2A1650, 0xFF5B2A6E) else listOf(0xFFFFB38A, 0xFFF77B72, 0xFFB45A9A),
        if (dark) listOf(0xFF3B1E63, 0xFF6A2C70, 0xFFA23F6B, 0xFFE0745F) else listOf(0xFFF7A072, 0xFFE76F7E, 0xFFA8508F, 0xFF5E3C8C)) },
    WallpaperPreset("ocean", "Ocean") { dark -> layeredHills(
        if (dark) listOf(0xFF020B1F, 0xFF06244A, 0xFF0B3D6B) else listOf(0xFF9BE7FF, 0xFF4FB3F6, 0xFF1F6FD1),
        if (dark) listOf(0xFF0A3A66, 0xFF0D4F86, 0xFF1166A8, 0xFF1A82C9) else listOf(0xFF63C7F7, 0xFF2E8FE6, 0xFF1C63C4, 0xFF153F8F)) },
    WallpaperPreset("aurora", "Aurora") { dark -> blobs(
        Color(if (dark) 0xFF050A14 else 0xFF0B1A2C),
        listOf(0xFF2BD9A8, 0xFF2C8CF2, 0xFF8A4DF5, 0xFF15C3D6), seed = 7) },
    WallpaperPreset("sunset", "Sunset") { dark -> layeredHills(
        if (dark) listOf(0xFF1A0B12, 0xFF4A1430, 0xFF8C2F39) else listOf(0xFFFFE29F, 0xFFFFA99F, 0xFFFF719A),
        if (dark) listOf(0xFF5A1A2E, 0xFF7E2535, 0xFFA8373A, 0xFFD45D3C) else listOf(0xFFFF9A8B, 0xFFFF6A88, 0xFFD94B8C, 0xFF8E3A8C)) },
    WallpaperPreset("meadow", "Meadow") { dark -> layeredHills(
        if (dark) listOf(0xFF071A10, 0xFF0D2E1C, 0xFF184A2C) else listOf(0xFFE0F7D4, 0xFFA8E6A1, 0xFF6CC48A),
        if (dark) listOf(0xFF1C4D2E, 0xFF256B3D, 0xFF2F8A4C, 0xFF48A85C) else listOf(0xFF8FD694, 0xFF5BB974, 0xFF3A9A5B, 0xFF1F7041)) },
    WallpaperPreset("nebula", "Nebula") { _ -> blobs(Color(0xFF07040F), listOf(0xFF6D2BD9, 0xFFD93BA5, 0xFF2B57D9, 0xFF9B2BD9), seed = 21, stars = true) },
    WallpaperPreset("graphite", "Graphite") { dark -> layeredHills(
        if (dark) listOf(0xFF0C0C0E, 0xFF1C1C1F, 0xFF2C2C30) else listOf(0xFFE8E8EC, 0xFFC9C9CF, 0xFFA2A2AA),
        if (dark) listOf(0xFF2A2A2E, 0xFF38383D, 0xFF46464C, 0xFF56565D) else listOf(0xFFB8B8BF, 0xFF9A9AA2, 0xFF7C7C85, 0xFF5E5E66)) },
    WallpaperPreset("lagoon", "Lagoon") { dark -> blobs(
        Color(if (dark) 0xFF031417 else 0xFF0E6B6B),
        listOf(0xFF00C9A7, 0xFF00A6D6, 0xFF7DF9C2, 0xFF0B7A8C), seed = 3) },
)

private fun DrawScope.layeredHills(sky: List<Long>, hills: List<Long>) {
    drawRect(Brush.verticalGradient(sky.map { Color(it) }), Offset.Zero, size)
    val w = size.width; val h = size.height
    hills.forEachIndexed { i, c ->
        val base = h * (0.42f + i * 0.14f)
        val amp = h * (0.10f - i * 0.012f)
        val p = Path().apply {
            moveTo(0f, base)
            val segs = 4
            for (s in 0 until segs) {
                val x0 = w * s / segs; val x1 = w * (s + 1) / segs
                val dir = if ((s + i) % 2 == 0) -1 else 1
                cubicTo(x0 + (x1 - x0) * 0.35f, base + dir * amp, x0 + (x1 - x0) * 0.65f, base + dir * amp, x1, base + (if (s == segs - 1) 0f else dir * amp * 0.15f))
            }
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(p, Brush.verticalGradient(listOf(Color(c), Color(c).copy(alpha = 0.92f)), startY = base - amp, endY = h))
    }
}

private fun DrawScope.blobs(bg: Color, colors: List<Long>, seed: Int, stars: Boolean = false) {
    drawRect(bg, Offset.Zero, size)
    val rnd = Random(seed)
    if (stars) repeat(220) {
        drawCircle(Color.White.copy(alpha = rnd.nextFloat() * 0.7f + 0.1f), rnd.nextFloat() * 1.6f + 0.3f,
            Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height))
    }
    colors.forEachIndexed { i, c ->
        val cx = size.width * (0.15f + rnd.nextFloat() * 0.7f)
        val cy = size.height * (0.15f + rnd.nextFloat() * 0.7f)
        val r = size.maxDimension * (0.35f + rnd.nextFloat() * 0.25f)
        drawCircle(Brush.radialGradient(listOf(Color(c).copy(alpha = 0.75f), Color(c).copy(alpha = 0f)), Offset(cx, cy), r), r, Offset(cx, cy))
    }
}

fun customWallpaperFile(): File = File(Mac.app.filesDir, "wallpaper.img")

@Composable
fun WallpaperView(modifier: Modifier = Modifier, dark: Boolean, id: String = Mac.settings.wallpaper) {
    if (id == "custom") {
        var bmp by remember { mutableStateOf<ImageBitmap?>(null) }
        val file = customWallpaperFile()
        LaunchedEffect(file.lastModified(), Mac.desktop.wallpaperVersion) {
            bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, opts)
                    var sample = 1
                    while (opts.outWidth / sample > 3000) sample *= 2
                    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                }.getOrNull()
            }
        }
        val b = bmp
        if (b != null) { Image(b, null, modifier.fillMaxSize(), contentScale = ContentScale.Crop); return }
    }
    val preset = Wallpapers.firstOrNull { it.id == id } ?: Wallpapers[0]
    Canvas(modifier.fillMaxSize()) { preset.draw(this, dark) }
}

@Suppress("unused")
private fun Size.aspect() = width / height
