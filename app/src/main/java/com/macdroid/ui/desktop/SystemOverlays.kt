package com.macdroid.ui.desktop

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.ui.components.MacButton
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.Panel
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.icons.ItemIcon
import com.macdroid.ui.icons.LogoMark
import com.macdroid.ui.theme.MacTheme
import com.macdroid.ui.theme.isDarkAppearance
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------ ⌘-Tab switcher

@Composable
fun AppSwitcherOverlay() {
    val d = Mac.desktop
    val idx = d.switcherIndex ?: return
    val apps = d.runningApps
    if (apps.isEmpty()) return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Panel(corner = 22.dp, color = Color(0xCC2A2A2D)) {
            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    apps.forEachIndexed { i, a ->
                        Box(
                            Modifier.size(96.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (i == idx) Color(0x40FFFFFF) else Color.Transparent)
                                .clickable { d.switcherIndex = i; d.switcherIndex = null; d.launch(a.id) },
                            contentAlignment = Alignment.Center,
                        ) { ItemIcon("app:${a.id}", 80.dp) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                T(apps.getOrNull(idx)?.name ?: "", color = Color.White, size = 13.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ Force Quit

@Composable
fun ForceQuitOverlay() {
    val d = Mac.desktop
    if (!d.forceQuitOpen) return
    var selected by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Color(0x33000000)), contentAlignment = Alignment.Center) {
        Panel(Modifier.width(380.dp), corner = 12.dp, color = MacTheme.colors.window) {
            Column(Modifier.padding(18.dp)) {
                T("Force Quit Applications", weight = FontWeight.Bold, size = 14.sp)
                Spacer(Modifier.height(4.dp))
                Secondary("If an app doesn’t respond for a while, select its name and click Force Quit.", maxLines = 3)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(6.dp))
                        .background(MacTheme.colors.content).border(0.5.dp, MacTheme.colors.separator, RoundedCornerShape(6.dp)),
                ) {
                    LazyColumn {
                        items(d.runningApps, key = { it.id }) { a ->
                            Row(
                                Modifier.fillMaxWidth().background(if (selected == a.id) MacTheme.colors.accent else Color.Transparent)
                                    .clickable { selected = a.id }.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ItemIcon("app:${a.id}", 20.dp)
                                Spacer(Modifier.width(8.dp))
                                T(a.name, color = if (selected == a.id) Color.White else MacTheme.colors.text)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    MacButton("Cancel") { d.forceQuitOpen = false }
                    Spacer(Modifier.width(8.dp))
                    MacButton("Force Quit", primary = true, enabled = selected != null) {
                        selected?.let { id -> d.windowsOf(id).forEach { w -> d.close(w) } }
                        selected = null
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ alerts & prompts

@Composable
fun DialogLayer() {
    val d = Mac.desktop
    val spec = d.dialog ?: return
    var text by remember(spec) { mutableStateOf(spec.input ?: "") }
    val focus = remember(spec) { FocusRequester() }
    LaunchedEffect(spec) { if (spec.input != null) runCatching { delay(50); focus.requestFocus() } }
    val c = MacTheme.colors
    fun press(i: Int) {
        val b = spec.buttons.getOrNull(i) ?: return
        d.dialog = null
        b.action(text)
    }
    Box(
        Modifier.fillMaxSize().background(Color(0x40000000)).clickable(remember { MutableInteractionSource() }, null) { },
        contentAlignment = Alignment.Center,
    ) {
        Panel(Modifier.width(280.dp), corner = 14.dp, color = c.window) {
            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ItemIcon("app:about", 56.dp)
                Spacer(Modifier.height(10.dp))
                T(spec.title, weight = FontWeight.Bold, maxLines = 4, style = androidx.compose.material3.LocalTextStyle.current.copy(textAlign = TextAlign.Center))
                if (spec.message.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    T(spec.message, size = 12.sp, maxLines = 12, color = c.textSecondary, style = androidx.compose.material3.LocalTextStyle.current.copy(textAlign = TextAlign.Center))
                }
                if (spec.input != null) {
                    Spacer(Modifier.height(10.dp))
                    MacTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = spec.placeholder, secure = spec.secure,
                        focusRequester = focus, onSubmit = { press(spec.buttons.indexOfFirst { it.primary }.coerceAtLeast(0)) })
                }
                Spacer(Modifier.height(14.dp))
                if (spec.buttons.size <= 2) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        spec.buttons.forEachIndexed { i, b ->
                            MacButton(b.label, Modifier.weight(1f), primary = b.primary || b.destructive, destructive = b.destructive) { press(i) }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        spec.buttons.forEachIndexed { i, b ->
                            MacButton(b.label, Modifier.fillMaxWidth(), primary = b.primary, destructive = b.destructive) { press(i) }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ lock / login screen

@Composable
fun LockScreen() {
    val d = Mac.desktop
    val s = Mac.settings
    var password by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    LaunchedEffect(wrong) {
        if (wrong) {
            repeat(3) { shake.animateTo(12f, tween(45)); shake.animateTo(-12f, tween(45)) }
            shake.animateTo(0f, tween(45)); wrong = false
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (s.password.isNotEmpty()) runCatching { delay(100); focus.requestFocus() } }
    fun unlock() {
        if (s.password.isEmpty() || checkPassword(password, s.password)) { password = ""; d.locked = false }
        else { wrong = true; password = "" }
    }
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { if (s.password.isEmpty()) unlock() }) {
        WallpaperView(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(30.dp) else Modifier, isDarkAppearance())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        Column(Modifier.fillMaxSize().padding(top = (d.areaHeight * 0.08f).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now)), color = Color.White.copy(alpha = 0.9f), size = 18.sp, weight = FontWeight.SemiBold)
            T(SimpleDateFormat(if (s.clock24h) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now)), color = Color.White.copy(alpha = 0.92f), size = 86.sp, weight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(72.dp).shadow(8.dp, CircleShape).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF8E8E93), Color(0xFF48484A)))),
                contentAlignment = Alignment.Center,
            ) {
                T(s.userName.split(' ').mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString(""), color = Color.White, size = 28.sp, weight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            T(s.userName, color = Color.White, weight = FontWeight.SemiBold, size = 15.sp)
            Spacer(Modifier.height(10.dp))
            if (s.password.isNotEmpty()) {
                Row(Modifier.graphicsLayer { translationX = shake.value.dp.toPx() }, verticalAlignment = Alignment.CenterVertically) {
                    MacTextField(password, { password = it }, Modifier.width(190.dp), placeholder = "Enter Password", secure = true, rounded = true,
                        focusRequester = focus, onSubmit = { unlock() })
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)).clickable { unlock() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Unlock", Modifier.size(16.dp), tint = Color.White)
                    }
                }
            } else {
                MacButton("Click to Unlock", primary = true) { unlock() }
            }
            Spacer(Modifier.height((d.areaHeight * 0.1f).dp))
        }
    }
}

// ------------------------------------------------------------------ boot

@Composable
fun BootScreen() {
    val d = Mac.desktop
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(0.35f, tween(600, easing = LinearEasing))
        progress.animateTo(0.7f, tween(700, easing = LinearEasing))
        progress.animateTo(1f, tween(500, easing = LinearEasing))
        delay(150)
        d.booting = false
    }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(remember { MutableInteractionSource() }, null) { d.booting = false }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(Color.White, Modifier.size(84.dp))
            Spacer(Modifier.height(56.dp))
            Box(Modifier.width(180.dp).height(5.dp).clip(CircleShape).background(Color(0xFF3A3A3C))) {
                Box(Modifier.fillMaxWidth(progress.value).height(5.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

@Composable
fun ScreenshotFlash() {
    val d = Mac.desktop
    val a = remember { Animatable(0f) }
    LaunchedEffect(d.screenshotFlash) {
        if (d.screenshotFlash > 0) { a.snapTo(0.85f); a.animateTo(0f, tween(450)) }
    }
    if (a.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = a.value }.background(Color.White))
}


/** Salted SHA-256 of a password, stored as "sha256:<salt>:<hex>". */
fun hashPassword(p: String): String {
    val salt = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
    return "sha256:$salt:" + sha256Hex(salt + p)
}

fun checkPassword(input: String, stored: String): Boolean {
    if (!stored.startsWith("sha256:")) return input == stored
    val parts = stored.split(':')
    if (parts.size != 3) return false
    return java.security.MessageDigest.isEqual(sha256Hex(parts[1] + input).toByteArray(), parts[2].toByteArray())
}

private fun sha256Hex(s: String): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
