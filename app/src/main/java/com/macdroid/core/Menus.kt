package com.macdroid.core

import android.view.KeyEvent
import androidx.compose.ui.graphics.vector.ImageVector

/** A keyboard shortcut. `cmd` is satisfied by Meta, or by Ctrl when "Use Ctrl as Command" is on. */
data class Shortcut(
    val key: Int,
    val cmd: Boolean = true,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val ctrl: Boolean = false,
) {
    val label: String
        get() = buildString {
            if (ctrl) append('⌃')
            if (alt) append('⌥')
            if (shift) append('⇧')
            if (cmd) append('⌘')
            append(keyLabel(key))
        }

    companion object {
        fun keyLabel(key: Int): String = when (key) {
            KeyEvent.KEYCODE_SPACE -> "Space"
            KeyEvent.KEYCODE_TAB -> "⇥"
            KeyEvent.KEYCODE_ENTER -> "↩"
            KeyEvent.KEYCODE_DEL -> "⌫"
            KeyEvent.KEYCODE_FORWARD_DEL -> "⌦"
            KeyEvent.KEYCODE_ESCAPE -> "⎋"
            KeyEvent.KEYCODE_DPAD_UP -> "↑"
            KeyEvent.KEYCODE_DPAD_DOWN -> "↓"
            KeyEvent.KEYCODE_DPAD_LEFT -> "←"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
            KeyEvent.KEYCODE_COMMA -> ","
            KeyEvent.KEYCODE_PERIOD -> "."
            KeyEvent.KEYCODE_SLASH -> "/"
            KeyEvent.KEYCODE_EQUALS -> "="
            KeyEvent.KEYCODE_MINUS -> "-"
            KeyEvent.KEYCODE_PLUS -> "+"
            KeyEvent.KEYCODE_LEFT_BRACKET -> "["
            KeyEvent.KEYCODE_RIGHT_BRACKET -> "]"
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> "F${key - KeyEvent.KEYCODE_F1 + 1}"
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> "${key - KeyEvent.KEYCODE_0}"
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A' + (key - KeyEvent.KEYCODE_A)).toString()
            else -> KeyEvent.keyCodeToString(key).removePrefix("KEYCODE_")
        }
    }
}

sealed class MenuEntry

data class MenuItem(
    val label: String,
    val shortcut: Shortcut? = null,
    val enabled: Boolean = true,
    /** Shortcut text shown in the menu without being registered as a global shortcut. */
    val hint: String? = null,
    val checked: Boolean = false,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val submenu: List<MenuEntry>? = null,
    val action: () -> Unit = {},
) : MenuEntry()

data object MenuDivider : MenuEntry()

data class MenuHeader(val label: String) : MenuEntry()

/** A menu bar menu. Items are produced lazily so they always reflect current state. */
class Menu(val title: String, val items: () -> List<MenuEntry>)

fun List<MenuEntry>.flattenItems(): List<MenuItem> = flatMap {
    when (it) {
        is MenuItem -> listOf(it) + (it.submenu?.flattenItems() ?: emptyList())
        else -> emptyList()
    }
}
