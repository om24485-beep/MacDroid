package com.macdroid.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.ui.theme.Inter
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

private val Squircle = RoundedCornerShape(23)

/** Draws the icon for a Dock/Launchpad item id: "app:<builtin>" or "pkg:<package>/<activity>". */
@Composable
fun ItemIcon(itemId: String, size: Dp, modifier: Modifier = Modifier) {
    when {
        itemId.startsWith("app:") -> BuiltinIcon(itemId.removePrefix("app:"), modifier.size(size))
        itemId.startsWith("pkg:") -> {
            val app = Mac.androidApps.find(itemId)
            val bmp = app?.let { remember(it.id) { Mac.androidApps.icon(it) } }
            if (bmp != null) Image(bmp, app.label, modifier.size(size).padding(size * 0.04f))
            else BuiltinIcon("android", modifier.size(size))
        }
        else -> BuiltinIcon("android", modifier.size(size))
    }
}

@Composable
private fun IconBase(modifier: Modifier, brush: Brush, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val pad = maxWidth * 0.09f
        Box(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .shadow(maxWidth * 0.05f, Squircle)
                .clip(Squircle)
                .background(brush),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun GlyphIcon(modifier: Modifier, brush: Brush, glyph: androidx.compose.ui.graphics.vector.ImageVector, tint: Color = Color.White, scale: Float = 0.6f) {
    IconBase(modifier, brush) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(glyph, null, Modifier.size(maxWidth * scale), tint = tint)
        }
    }
}

private fun v(vararg c: Long) = Brush.verticalGradient(c.map { Color(it) })

@Composable
fun BuiltinIcon(id: String, modifier: Modifier) {
    when (id) {
        "finder" -> IconBase(modifier, v(0xFF4FC3FF, 0xFF1477F8)) { Canvas(Modifier.fillMaxSize()) { drawFolderGlyph(Color.White, Color(0xFFDDEEFF)) } }
        "launchpad" -> IconBase(modifier, v(0xFF48484A, 0xFF1C1C1E)) { Canvas(Modifier.fillMaxSize()) { drawAppGrid() } }
        "browser" -> IconBase(modifier, v(0xFFFFFFFF, 0xFFE9EEF5)) { Canvas(Modifier.fillMaxSize()) { drawCompass() } }
        "notes" -> IconBase(modifier, v(0xFFFFFFFF, 0xFFF4F4F4)) { Canvas(Modifier.fillMaxSize()) { drawNotes() } }
        "calendar" -> CalendarIcon(modifier)
        "photos" -> IconBase(modifier, v(0xFF6DD5FA, 0xFF8E6CF5)) { Canvas(Modifier.fillMaxSize()) { drawLandscape() } }
        "music" -> GlyphIcon(modifier, v(0xFFFF6B88, 0xFFF5224A), Icons.Rounded.MusicNote)
        "terminal" -> IconBase(modifier, v(0xFF3A3A3C, 0xFF111113)) { TerminalGlyph() }
        "textedit" -> GlyphIcon(modifier, v(0xFFFFFFFF, 0xFFEDEDED), Icons.Rounded.EditNote, tint = Color(0xFF3B3B40), scale = 0.62f)
        "calculator" -> IconBase(modifier, v(0xFF3A3A3C, 0xFF1C1C1E)) { Canvas(Modifier.fillMaxSize()) { drawCalcGlyph() } }
        "activity" -> IconBase(modifier, v(0xFF2B2B2D, 0xFF0A0A0B)) { Canvas(Modifier.fillMaxSize()) { drawActivity() } }
        "settings" -> GlyphIcon(modifier, v(0xFFC9C9CE, 0xFF8E8E93), Icons.Rounded.Settings, tint = Color(0xFF3A3A3C), scale = 0.74f)
        "clock" -> ClockIcon(modifier)
        "preview" -> IconBase(modifier, v(0xFFF2F7FF, 0xFFCFE0F7)) { Canvas(Modifier.fillMaxSize()) { drawPreview() } }
        "trash" -> TrashIcon(modifier, full = !Mac.files.trashIsEmpty.also { Mac.files.revision })
        "android" -> GlyphIcon(modifier, v(0xFF7EE08A, 0xFF2EA043), Icons.Rounded.Android)
        "androidapps" -> GlyphIcon(modifier, v(0xFF7EE08A, 0xFF2EA043), Icons.Rounded.Apps)
        "downloads" -> GlyphIcon(modifier, v(0xFF6CC4FF, 0xFF2F80ED), Icons.Rounded.Download)
        "about" -> IconBase(modifier, v(0xFF2B1B5A, 0xFF6A3DE8)) { Canvas(Modifier.fillMaxSize()) { drawSparkle(Color.White, size.width * 0.3f) } }
        else -> GlyphIcon(modifier, v(0xFF9E9EA3, 0xFF636366), Icons.Rounded.Apps)
    }
}

// ------------------------------------------------------------------ glyph painters

private fun DrawScope.drawFolderGlyph(front: Color, back: Color) {
    val w = size.width; val h = size.height
    val r = CornerRadius(w * 0.05f)
    drawRoundRect(back, Offset(w * 0.18f, h * 0.27f), Size(w * 0.30f, h * 0.14f), r)
    drawRoundRect(back, Offset(w * 0.18f, h * 0.32f), Size(w * 0.64f, h * 0.42f), r)
    drawRoundRect(front, Offset(w * 0.18f, h * 0.38f), Size(w * 0.64f, h * 0.38f), r)
    drawLine(Color(0xFF4FC3FF), Offset(w * 0.32f, h * 0.55f), Offset(w * 0.68f, h * 0.55f), w * 0.03f, StrokeCap.Round)
}

private fun DrawScope.drawAppGrid() {
    val colors = listOf(0xFFFF5F57, 0xFFFEBC2E, 0xFF28C840, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF9F0A, 0xFF64D2FF, 0xFFFF375F, 0xFF30D158)
    val cell = size.width * 0.17f
    val gap = size.width * 0.07f
    val start = (size.width - 3 * cell - 2 * gap) / 2
    for (i in 0 until 9) {
        val x = start + (i % 3) * (cell + gap); val y = start + (i / 3) * (cell + gap)
        drawRoundRect(Color(colors[i]), Offset(x, y), Size(cell, cell), CornerRadius(cell * 0.28f))
    }
}

private fun DrawScope.drawCompass() {
    val c = Offset(size.width / 2, size.height / 2)
    val r = size.width * 0.38f
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF39C0FF), Color(0xFF1360E8))), r, c)
    for (i in 0 until 36) {
        rotate(i * 10f, c) {
            val len = if (i % 9 == 0) r * 0.16f else r * 0.08f
            drawLine(Color.White.copy(alpha = 0.8f), Offset(c.x, c.y - r + 2f), Offset(c.x, c.y - r + len), size.width * 0.008f)
        }
    }
    rotate(45f, c) {
        val nw = r * 0.16f
        val north = Path().apply { moveTo(c.x - nw, c.y); lineTo(c.x, c.y - r * 0.78f); lineTo(c.x + nw, c.y); close() }
        val south = Path().apply { moveTo(c.x - nw, c.y); lineTo(c.x, c.y + r * 0.78f); lineTo(c.x + nw, c.y); close() }
        drawPath(north, Color(0xFFFF3B30))
        drawPath(south, Color.White)
    }
}

private fun DrawScope.drawNotes() {
    val w = size.width; val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFC300))), Offset.Zero, Size(w, h * 0.3f))
    for (i in 0 until 4) {
        val y = h * (0.45f + i * 0.13f)
        drawLine(Color(0xFFD8D8D8), Offset(w * 0.12f, y), Offset(w * 0.88f, y), w * 0.012f)
    }
    for (i in 0 until 9) drawCircle(Color(0x33000000), w * 0.012f, Offset(w * (0.1f + i * 0.1f), h * 0.33f))
}

private fun DrawScope.drawLandscape() {
    val w = size.width; val h = size.height
    drawCircle(Color(0xFFFFE27A), w * 0.1f, Offset(w * 0.7f, h * 0.3f))
    val back = Path().apply { moveTo(0f, h * 0.78f); lineTo(w * 0.35f, h * 0.42f); lineTo(w * 0.62f, h * 0.7f); lineTo(w, h * 0.5f); lineTo(w, h); lineTo(0f, h); close() }
    drawPath(back, Color(0xFF3E2F8F).copy(alpha = 0.75f))
    val front = Path().apply { moveTo(0f, h * 0.9f); lineTo(w * 0.28f, h * 0.68f); lineTo(w * 0.58f, h * 0.88f); lineTo(w * 0.8f, h * 0.72f); lineTo(w, h * 0.85f); lineTo(w, h); lineTo(0f, h); close() }
    drawPath(front, Color(0xFF1E1550))
}

@Composable
private fun TerminalGlyph() {
    val tm = rememberTextMeasurer()
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        drawRect(Color(0xFF4A4A4C), Offset.Zero, Size(w, size.height * 0.14f))
        val style = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = (w * 0.24f).toSp(), color = Color(0xFFE6E6E6))
        drawText(tm, ">_", Offset(w * 0.14f, size.height * 0.24f), style)
    }
}

private fun DrawScope.drawCalcGlyph() {
    val w = size.width
    val cell = w * 0.25f; val gap = w * 0.07f
    val start = (w - 2 * cell - gap) / 2
    val cols = listOf(Color(0xFF8E8E93), Color(0xFFFF9F0A), Color(0xFF636366), Color(0xFFFF9F0A))
    for (i in 0 until 4) {
        val x = start + (i % 2) * (cell + gap); val y = start + (i / 2) * (cell + gap)
        drawCircle(cols[i], cell / 2, Offset(x + cell / 2, y + cell / 2))
    }
    val s = cell * 0.22f
    val c1 = Offset(start + cell + gap + cell / 2, start + cell / 2)
    drawLine(Color.White, Offset(c1.x - s, c1.y), Offset(c1.x + s, c1.y), w * 0.03f, StrokeCap.Round)
    drawLine(Color.White, Offset(c1.x, c1.y - s), Offset(c1.x, c1.y + s), w * 0.03f, StrokeCap.Round)
    val c2 = Offset(start + cell + gap + cell / 2, start + cell + gap + cell / 2)
    drawLine(Color.White, Offset(c2.x - s, c2.y - s * 0.4f), Offset(c2.x + s, c2.y - s * 0.4f), w * 0.03f, StrokeCap.Round)
    drawLine(Color.White, Offset(c2.x - s, c2.y + s * 0.4f), Offset(c2.x + s, c2.y + s * 0.4f), w * 0.03f, StrokeCap.Round)
}

private fun DrawScope.drawActivity() {
    val w = size.width; val h = size.height
    for (i in 1..3) drawLine(Color(0xFF1F3D1F), Offset(0f, h * i / 4), Offset(w, h * i / 4), w * 0.01f)
    val pts = listOf(0.7f, 0.62f, 0.66f, 0.4f, 0.55f, 0.3f, 0.5f, 0.45f, 0.2f, 0.35f)
    val p = Path()
    pts.forEachIndexed { i, y -> val x = w * (0.08f + i * 0.093f); if (i == 0) p.moveTo(x, h * y) else p.lineTo(x, h * y) }
    drawPath(p, Color(0xFF30D158), style = Stroke(w * 0.04f, cap = StrokeCap.Round))
}

private fun DrawScope.drawPreview() {
    val w = size.width; val h = size.height
    drawRoundRect(Color.White, Offset(w * 0.2f, h * 0.24f), Size(w * 0.6f, h * 0.52f), CornerRadius(w * 0.03f))
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF7FD3FF), Color(0xFF3A8DFF))), Offset(w * 0.25f, h * 0.29f), Size(w * 0.5f, h * 0.36f))
    drawCircle(Color(0xFFFFE27A), w * 0.05f, Offset(w * 0.62f, h * 0.38f))
    val m = Path().apply { moveTo(w * 0.25f, h * 0.65f); lineTo(w * 0.4f, h * 0.45f); lineTo(w * 0.55f, h * 0.65f); close() }
    drawPath(m, Color(0xFF2E7D32))
    // magnifier
    drawCircle(Color(0xFF3A3A3C), w * 0.1f, Offset(w * 0.7f, h * 0.7f), style = Stroke(w * 0.035f))
    drawLine(Color(0xFF3A3A3C), Offset(w * 0.77f, h * 0.77f), Offset(w * 0.86f, h * 0.86f), w * 0.05f, StrokeCap.Round)
}

fun DrawScope.drawSparkle(color: Color, radius: Float, center: Offset = Offset(size.width / 2, size.height / 2)) {
    val r = radius; val k = r * 0.22f
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + k, center.y - k, center.x + r, center.y)
        quadraticTo(center.x + k, center.y + k, center.x, center.y + r)
        quadraticTo(center.x - k, center.y + k, center.x - r, center.y)
        quadraticTo(center.x - k, center.y - k, center.x, center.y - r)
        close()
    }
    drawPath(p, color)
}

/** MacDroid's own logo mark, used in the menu bar and boot screen. */
@Composable
fun LogoMark(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        drawSparkle(color, size.minDimension * 0.5f)
        drawSparkle(color, size.minDimension * 0.16f, Offset(size.width * 0.86f, size.height * 0.16f))
    }
}

@Composable
private fun CalendarIcon(modifier: Modifier) {
    val tm = rememberTextMeasurer()
    val cal = Calendar.getInstance()
    val month = cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.getDefault())?.uppercase() ?: ""
    val day = cal.get(Calendar.DAY_OF_MONTH).toString()
    IconBase(modifier, v(0xFFFFFFFF, 0xFFF2F2F2)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val ms = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = (w * 0.15f).toSp(), color = Color(0xFFFF3B30))
            val ml = tm.measure(month, ms)
            drawText(ml, topLeft = Offset((w - ml.size.width) / 2, w * 0.1f))
            val ds = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = (w * 0.46f).toSp(), color = Color(0xFF1D1D1F))
            val dl = tm.measure(day, ds)
            drawText(dl, topLeft = Offset((w - dl.size.width) / 2, w * 0.24f))
        }
    }
}

@Composable
private fun ClockIcon(modifier: Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    IconBase(modifier, v(0xFF2C2C2E, 0xFF1C1C1E)) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.width * 0.42f
            drawCircle(Color.White, r, c)
            for (i in 0 until 12) rotate(i * 30f, c) {
                drawLine(Color(0xFF1C1C1E), Offset(c.x, c.y - r * 0.9f), Offset(c.x, c.y - r * 0.78f), size.width * 0.02f)
            }
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val h = cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f
            val m = cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f
            val s = cal.get(Calendar.SECOND)
            rotate(h * 30f, c) { drawLine(Color(0xFF1C1C1E), c, Offset(c.x, c.y - r * 0.5f), size.width * 0.045f, StrokeCap.Round) }
            rotate(m * 6f, c) { drawLine(Color(0xFF1C1C1E), c, Offset(c.x, c.y - r * 0.75f), size.width * 0.03f, StrokeCap.Round) }
            rotate(s * 6f, c) { drawLine(Color(0xFFFF9500), Offset(c.x, c.y + r * 0.15f), Offset(c.x, c.y - r * 0.8f), size.width * 0.012f, StrokeCap.Round) }
            drawCircle(Color(0xFFFF9500), size.width * 0.03f, c)
        }
    }
}

@Composable
fun TrashIcon(modifier: Modifier, full: Boolean) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        translate(0f, h * 0.02f) {
            val body = Path().apply {
                moveTo(w * 0.24f, h * 0.24f); lineTo(w * 0.76f, h * 0.24f); lineTo(w * 0.7f, h * 0.9f); lineTo(w * 0.3f, h * 0.9f); close()
            }
            if (full) {
                drawCircle(Color(0xFFF2F2F2), w * 0.12f, Offset(w * 0.42f, h * 0.22f))
                drawCircle(Color(0xFFE0E0E0), w * 0.1f, Offset(w * 0.58f, h * 0.2f))
            }
            drawPath(body, Brush.verticalGradient(listOf(Color(0xCCF5F5F7), Color(0xCCD1D1D6))))
            for (i in 0..6) {
                val x0 = w * (0.3f + i * 0.067f)
                drawLine(Color(0x55636366), Offset(x0, h * 0.28f), Offset(x0 - w * 0.01f + w * 0.0033f * i, h * 0.86f), w * 0.012f)
            }
            drawRoundRect(Color(0xFFB0B0B5), Offset(w * 0.2f, h * 0.2f), Size(w * 0.6f, h * 0.06f), CornerRadius(w * 0.03f))
        }
    }
}
