package com.macdroid.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Persistent settings. Every property is backed by Compose state, so the UI
 * recomposes as soon as a value changes, and by SharedPreferences, so values
 * survive restarts.
 */
class Settings(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("macdroid_settings", Context.MODE_PRIVATE)
    private val all = mutableListOf<Pref<*>>()

    // Appearance
    var appearance by pref("appearance", "auto")            // light | dark | auto
    var accent by pref("accent", 0)                          // index into Accents
    var reduceTransparency by pref("reduceTransparency", false)
    var wallpaper by pref("wallpaper", "dunes")              // preset id, or "custom"

    // Dock
    var dockSize by pref("dockSize", 50f)
    var dockMagnification by pref("dockMagnification", true)
    var dockMagnifiedSize by pref("dockMagnifiedSize", 80f)
    var dockPosition by pref("dockPosition", "bottom")       // bottom | left | right
    var dockAutoHide by pref("dockAutoHide", false)
    var dockPins by pref("dockPins", DEFAULT_PINS)
    var minimizeEffect by pref("minimizeEffect", "genie")    // genie | scale
    var showDesktopIcons by pref("showDesktopIcons", true)

    // Displays
    var phoneLooksLike by pref("phoneLooksLike", 0)          // 0 = automatic, else logical width
    var externalLooksLike by pref("externalLooksLike", 0)
    var externalMode by pref("externalMode", "trackpad")     // trackpad | native | mirror
    var externalKeepAlive by pref("externalKeepAlive", true)
    var landscapeOnPhone by pref("landscapeOnPhone", true)

    // Menu bar & clock
    var showBatteryPercent by pref("showBatteryPercent", true)
    var clock24h by pref("clock24h", false)
    var clockSeconds by pref("clockSeconds", false)
    var clockShowDate by pref("clockShowDate", true)

    // Keyboard & trackpad
    var ctrlAsCommand by pref("ctrlAsCommand", true)
    var trackingSpeed by pref("trackingSpeed", 1.0f)
    var naturalScrolling by pref("naturalScrolling", true)
    var tapToClick by pref("tapToClick", true)

    // Users & login
    var userName by pref("userName", "MacDroid User")
    var password by pref("password", "")
    var showBootScreen by pref("showBootScreen", true)
    var requireLoginAtStart by pref("requireLoginAtStart", false)
    var autoLockMinutes by pref("autoLockMinutes", 0)

    // Apps
    var searchEngine by pref("searchEngine", "duckduckgo")   // duckduckgo | google | bing
    var browserDesktopSite by pref("browserDesktopSite", true)
    var browserHome by pref("browserHome", "macdroid:start")
    var bookmarks by pref("bookmarks", DEFAULT_BOOKMARKS)
    var worldClocks by pref("worldClocks", "America/Los_Angeles|America/New_York|Europe/London|Asia/Kolkata|Asia/Tokyo")
    var terminalFontSize by pref("terminalFontSize", 13f)
    var textEditFontSize by pref("textEditFontSize", 14f)
    var finderShowHidden by pref("finderShowHidden", false)
    var finderViewMode by pref("finderViewMode", "icons")    // icons | list
    var firstRun by pref("firstRun", true)

    val pinnedList: List<String> get() = dockPins.split('|').filter { it.isNotBlank() }

    fun pin(id: String) { if (id !in pinnedList) dockPins = (pinnedList + id).joinToString("|") }
    fun unpin(id: String) { dockPins = pinnedList.filter { it != id }.joinToString("|") }
    fun movePin(id: String, toIndex: Int) {
        val l = pinnedList.toMutableList()
        if (!l.remove(id)) return
        l.add(toIndex.coerceIn(0, l.size), id)
        dockPins = l.joinToString("|")
    }

    fun resetAll() { sp.edit().clear().apply(); all.forEach { it.reload() } }

    private fun <T> pref(key: String, def: T): Pref<T> = Pref(key, def).also { all += it }

    private inner class Pref<T>(val key: String, val def: T) : ReadWriteProperty<Any?, T> {
        private val state: MutableState<T> = mutableStateOf(read())

        @Suppress("UNCHECKED_CAST")
        private fun read(): T = try {
            when (def) {
                is Boolean -> sp.getBoolean(key, def) as T
                is Int -> sp.getInt(key, def) as T
                is Float -> sp.getFloat(key, def) as T
                is Long -> sp.getLong(key, def) as T
                is String -> (sp.getString(key, def) ?: def) as T
                else -> error("Unsupported preference type for $key")
            }
        } catch (e: ClassCastException) { def }

        fun reload() { state.value = read() }

        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            state.value = value
            val e = sp.edit()
            when (value) {
                is Boolean -> e.putBoolean(key, value)
                is Int -> e.putInt(key, value)
                is Float -> e.putFloat(key, value)
                is Long -> e.putLong(key, value)
                is String -> e.putString(key, value)
            }
            e.apply()
        }
    }

    companion object {
        const val DEFAULT_PINS = "app:finder|app:launchpad|app:browser|app:notes|app:calendar|app:photos|app:music|app:terminal|app:textedit|app:calculator|app:activity|app:settings"
        const val DEFAULT_BOOKMARKS = "Wikipedia\thttps://www.wikipedia.org\nGitHub\thttps://github.com\nYouTube\thttps://m.youtube.com\nNews\thttps://news.ycombinator.com\nMaps\thttps://www.openstreetmap.org"
    }
}
