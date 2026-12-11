package com.macdroid.apps

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.KeyEvent
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.macdroid.core.Mac
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.IconBtn
import com.macdroid.ui.components.MacTextField
import com.macdroid.ui.components.Secondary
import com.macdroid.ui.components.T
import com.macdroid.ui.components.contextMenu
import com.macdroid.ui.desktop.WindowToolbar
import com.macdroid.ui.theme.MacTheme
import java.net.URLEncoder

const val START_PAGE = "macdroid:start"

fun searchUrl(q: String): String {
    val e = URLEncoder.encode(q, "UTF-8")
    return when (Mac.settings.searchEngine) {
        "google" -> "https://www.google.com/search?q=$e"
        "bing" -> "https://www.bing.com/search?q=$e"
        else -> "https://duckduckgo.com/?q=$e"
    }
}

/** Turns what was typed in the address bar into a URL. */
fun toUrl(input: String): String {
    val t = input.trim()
    if (t.isEmpty()) return START_PAGE
    if (t == START_PAGE) return t
    if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("file://") || t.startsWith("about:") || t.startsWith("data:")) return t
    if (!t.contains(' ') && (t.contains('.') && !t.endsWith('.') || t.startsWith("localhost"))) return "https://$t"
    return searchUrl(t)
}

data class Bookmark(val title: String, val url: String)

object Bookmarks {
    fun all(): List<Bookmark> = Mac.settings.bookmarks.split('\n').mapNotNull {
        val p = it.split('\t'); if (p.size == 2) Bookmark(p[0], p[1]) else null
    }
    fun has(url: String) = all().any { it.url == url }
    fun toggle(title: String, url: String) {
        val list = all().toMutableList()
        if (list.removeAll { it.url == url }.not()) list += Bookmark(title.replace('\t', ' ').replace('\n', ' ').ifBlank { url }, url)
        Mac.settings.bookmarks = list.joinToString("\n") { "${it.title}\t${it.url}" }
    }
}

class BrowserTab(url: String) {
    var url by mutableStateOf(url)
    var title by mutableStateOf(if (url == START_PAGE) "Start Page" else url)
    var address by mutableStateOf(if (url == START_PAGE) "" else url)
    var progress by mutableIntStateOf(100)
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var web: WebView? = null
    var saved: Bundle? = null
    var lastFind by mutableStateOf("")

    fun navigate(target: String) {
        val u = toUrl(target)
        url = u
        address = if (u == START_PAGE) "" else u
        if (u == START_PAGE) title = "Start Page" else web?.loadUrl(u)
    }
}

class BrowserState(initial: String) {
    val tabs = mutableStateListOf(BrowserTab(initial))
    var current by mutableIntStateOf(0)
    val tab: BrowserTab get() = tabs[current.coerceIn(0, tabs.lastIndex)]

    fun newTab(url: String = Mac.settings.browserHome) { tabs += BrowserTab(url); current = tabs.lastIndex }
    fun closeTab(i: Int, w: WindowState) {
        if (tabs.size == 1) { Mac.desktop.requestClose(w); return }
        tabs[i].web?.destroy()
        tabs.removeAt(i)
        current = current.coerceAtMost(tabs.lastIndex)
    }
}

private fun browserOf(w: WindowState) = w.state("browser") { BrowserState(w.args["url"] ?: Mac.settings.browserHome) }

fun browserMenus(w: WindowState): List<Menu> {
    val b = browserOf(w)
    val t = b.tab
    return listOf(
        Menu("File") {
            listOf(
                MenuItem("New Window", shortcut = Shortcut(KeyEvent.KEYCODE_N)) { Mac.desktop.open("browser") },
                MenuItem("New Tab", shortcut = Shortcut(KeyEvent.KEYCODE_T)) { b.newTab() },
                MenuItem("Close Tab", shortcut = Shortcut(KeyEvent.KEYCODE_W)) { b.closeTab(b.current, w) },
                MenuDivider,
                MenuItem("Open in Android Browser", enabled = t.url.startsWith("http")) { Mac.androidApps.openUrl(t.url) },
                MenuItem("Share…", enabled = t.url.startsWith("http")) {
                    Mac.androidApps.start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.url), "Share"), "Share")
                },
            )
        },
        Menu("View") {
            listOf(
                MenuItem("Reload Page", shortcut = Shortcut(KeyEvent.KEYCODE_R)) { t.web?.reload() },
                MenuItem("Zoom In", shortcut = Shortcut(KeyEvent.KEYCODE_EQUALS)) { t.web?.zoomIn() },
                MenuItem("Zoom Out", shortcut = Shortcut(KeyEvent.KEYCODE_MINUS)) { t.web?.zoomOut() },
                MenuDivider,
                MenuItem("Find…", shortcut = Shortcut(KeyEvent.KEYCODE_F), enabled = t.web != null && t.url != START_PAGE) {
                    Mac.desktop.prompt("Find on Page", "", t.lastFind, "Find", placeholder = "Search this page") { q ->
                        t.lastFind = q
                        if (q.isBlank()) t.web?.clearMatches() else t.web?.findAllAsync(q)
                    }
                },
                MenuItem("Find Next", shortcut = Shortcut(KeyEvent.KEYCODE_G), enabled = t.lastFind.isNotBlank()) { t.web?.findNext(true) },
                MenuItem("Find Previous", shortcut = Shortcut(KeyEvent.KEYCODE_G, shift = true), enabled = t.lastFind.isNotBlank()) { t.web?.findNext(false) },
                MenuDivider,
                MenuItem("Request Desktop Website", checked = Mac.settings.browserDesktopSite) {
                    Mac.settings.browserDesktopSite = !Mac.settings.browserDesktopSite
                    b.tabs.forEach { tab -> tab.web?.let { configure(it); it.reload() } }
                },
            )
        },
        Menu("History") {
            listOf(
                MenuItem("Back", shortcut = Shortcut(KeyEvent.KEYCODE_LEFT_BRACKET), enabled = t.canBack) { t.web?.goBack() },
                MenuItem("Forward", shortcut = Shortcut(KeyEvent.KEYCODE_RIGHT_BRACKET), enabled = t.canForward) { t.web?.goForward() },
                MenuItem("Home", shortcut = Shortcut(KeyEvent.KEYCODE_H, shift = true)) { t.navigate(Mac.settings.browserHome) },
            )
        },
        Menu("Bookmarks") {
            listOf<com.macdroid.core.MenuEntry>(
                MenuItem(if (Bookmarks.has(t.url)) "Remove Bookmark" else "Add Bookmark", shortcut = Shortcut(KeyEvent.KEYCODE_D), enabled = t.url.startsWith("http")) {
                    Bookmarks.toggle(t.title, t.url)
                },
                MenuDivider,
            ) + Bookmarks.all().map { bm -> MenuItem(bm.title) { t.navigate(bm.url) } }
        },
    )
}

@SuppressLint("SetJavaScriptEnabled")
private fun configure(wv: WebView) {
    val s = wv.settings
    s.javaScriptEnabled = true
    s.domStorageEnabled = true
    s.databaseEnabled = true
    s.allowFileAccess = true
    s.builtInZoomControls = true
    s.displayZoomControls = false
    s.setSupportZoom(true)
    s.mediaPlaybackRequiresUserGesture = false
    val base = WebViewDefaults.userAgent ?: s.userAgentString.also { WebViewDefaults.userAgent = it }
    if (Mac.settings.browserDesktopSite) {
        s.userAgentString = base.replace(Regex("\\(Linux; Android [^)]*\\)"), "(X11; Linux x86_64)").replace(" Mobile", "")
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
    } else {
        s.userAgentString = base
        s.useWideViewPort = true
        s.loadWithOverviewMode = false
    }
}

private object WebViewDefaults { var userAgent: String? = null }

@Composable
fun BrowserApp(w: WindowState) {
    val b = browserOf(w)
    val c = MacTheme.colors
    val t = b.tab
    androidx.compose.runtime.SideEffect { w.title = t.title }
    w.onDestroy = { b.tabs.forEach { it.web?.destroy() } }

    Column(Modifier.fillMaxSize()) {
        WindowToolbar(w) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBackIos, enabled = t.canBack, iconSize = 14.dp) { t.web?.goBack() }
            IconBtn(Icons.AutoMirrored.Rounded.ArrowForwardIos, enabled = t.canForward, iconSize = 14.dp) { t.web?.goForward() }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                MacTextField(
                    t.address, { t.address = it }, Modifier.fillMaxWidth(),
                    placeholder = "Search or enter website name",
                    leading = if (t.url.startsWith("https://")) Icons.Rounded.Lock else null,
                    rounded = false,
                    onSubmit = { t.navigate(t.address) },
                    trailing = {
                        IconBtn(Icons.Rounded.Refresh, size = 20.dp, iconSize = 14.dp) { t.web?.reload() }
                    },
                )
                if (t.progress in 1..99) {
                    Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 4.dp).fillMaxWidth(t.progress / 100f).height(2.dp).background(c.accent))
                }
            }
            Spacer(Modifier.width(6.dp))
            IconBtn(if (Bookmarks.has(t.url)) Icons.Rounded.Star else Icons.Rounded.StarBorder, enabled = t.url.startsWith("http"),
                tint = if (Bookmarks.has(t.url)) Color(0xFFFFC300) else Color.Unspecified) { Bookmarks.toggle(t.title, t.url) }
            IconBtn(Icons.Rounded.Add) { b.newTab() }
        }
        if (b.tabs.size > 1) TabStrip(b, w)
        Box(Modifier.weight(1f).fillMaxWidth().background(c.content)) {
            // Keep every tab's WebView alive; only the current one is shown.
            b.tabs.forEachIndexed { i, tab ->
                key(tab) {
                    val visible = i == b.current
                    if (tab.url == START_PAGE) {
                        if (visible) StartPage(tab)
                    } else {
                        WebContent(tab, visible)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabStrip(b: BrowserState, w: WindowState) {
    val c = MacTheme.colors
    Row(Modifier.fillMaxWidth().background(c.titlebar).padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        b.tabs.forEachIndexed { i, tab ->
            val sel = i == b.current
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                    .background(if (sel) c.content else c.hover)
                    .clickable { b.current = i }
                    .contextMenu { listOf(MenuItem("Close Tab") { b.closeTab(i, w) }, MenuItem("Duplicate Tab") { b.newTab(tab.url) }) }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBtn(Icons.Rounded.Close, size = 18.dp, iconSize = 11.dp) { b.closeTab(i, w) }
                T(tab.title, Modifier.weight(1f).padding(horizontal = 4.dp), size = 12.sp, weight = if (sel) FontWeight.Medium else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun WebContent(tab: BrowserTab, visible: Boolean) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                configure(this)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val u = request.url
                        val scheme = u.scheme ?: return false
                        if (scheme in setOf("http", "https", "file", "about", "data", "javascript", "blob")) return false
                        runCatching { Mac.androidApps.start(Intent(Intent.ACTION_VIEW, u), u.toString()) }
                        return true
                    }
                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        tab.url = url; tab.address = url; tab.progress = 5
                    }
                    override fun onPageFinished(view: WebView, url: String) {
                        tab.progress = 100; tab.canBack = view.canGoBack(); tab.canForward = view.canGoForward()
                        tab.title = view.title?.takeIf { it.isNotBlank() } ?: url
                    }
                    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                        tab.url = url; tab.address = url; tab.canBack = view.canGoBack(); tab.canForward = view.canGoForward()
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) { tab.progress = newProgress }
                    override fun onReceivedTitle(view: WebView, title: String?) { if (!title.isNullOrBlank()) tab.title = title }
                }
                setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                    try {
                        val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                        val req = DownloadManager.Request(Uri.parse(url))
                            .setMimeType(mimeType)
                            .addRequestHeader("User-Agent", userAgent)
                            .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                        ctx.getSystemService(DownloadManager::class.java).enqueue(req)
                        Mac.desktop.banner("Downloading", name, "Browser")
                    } catch (e: Exception) {
                        Mac.desktop.alert("Download failed", e.message ?: "")
                    }
                }
                val saved = tab.saved
                if (saved != null && restoreState(saved) != null) { /* restored history */ } else loadUrl(tab.url)
                tab.web = this
            }
        },
        modifier = Modifier.fillMaxSize(),
        update = { it.visibility = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE },
        onRelease = { wv ->
            tab.saved = Bundle().also { wv.saveState(it) }
            if (tab.web === wv) tab.web = null
            wv.destroy()
        },
    )
}

@Composable
private fun StartPage(tab: BrowserTab) {
    val c = MacTheme.colors
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(if (c.dark) listOf(Color(0xFF1E1E22), Color(0xFF15151A)) else listOf(Color(0xFFF7F7FA), Color(0xFFECECF2))),
        ),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            T("Favorites", Modifier.widthIn(max = 720.dp).fillMaxWidth(), size = 20.sp, weight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            val bms = Bookmarks.all()
            Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                bms.forEach { bm ->
                    Column(
                        Modifier.width(84.dp).clip(RoundedCornerShape(10.dp)).clickable { tab.navigate(bm.url) }
                            .contextMenu { listOf(MenuItem("Remove Bookmark", destructive = true) { Bookmarks.toggle(bm.title, bm.url) }) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val hue = (bm.title.hashCode() and 0xFFFFFF)
                        Box(
                            Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF000000 or hue.toLong()).copy(alpha = 1f).let { Brush.linearGradient(listOf(it, it.copy(alpha = 0.7f))) }),
                            contentAlignment = Alignment.Center,
                        ) { T(bm.title.take(1).uppercase(), color = Color.White, size = 26.sp, weight = FontWeight.Bold) }
                        Spacer(Modifier.height(6.dp))
                        T(bm.title, size = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
            Secondary("Type in the address bar to search with ${Mac.settings.searchEngine.replaceFirstChar { it.uppercase() }}, or enter a website address.", size = 12.sp)
        }
    }
    LaunchedEffect(Unit) { }
}
