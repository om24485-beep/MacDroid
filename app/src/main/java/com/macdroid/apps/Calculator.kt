package com.macdroid.apps

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Expr
import com.macdroid.core.Menu
import com.macdroid.core.MenuDivider
import com.macdroid.core.MenuItem
import com.macdroid.core.Shortcut
import com.macdroid.core.WindowState
import com.macdroid.ui.components.Secondary

class CalcState(initial: String?) {
    var expr by mutableStateOf(initial ?: "")
    var result by mutableStateOf(initial?.let { runCatching { Expr.format(Expr.evaluate(it)) }.getOrNull() } ?: "0")
    var justEvaluated by mutableStateOf(initial != null)
    var scientific by mutableStateOf(false)
    var degrees by mutableStateOf(true)
    var memory by mutableStateOf(0.0)
    val tape = mutableListOf<String>()

    fun preview(): String? = if (expr.isBlank() || justEvaluated) null else runCatching { Expr.format(Expr.evaluate(expr, degrees)) }.getOrNull()

    fun press(k: String) {
        when (k) {
            "AC" -> { expr = ""; result = "0"; justEvaluated = false }
            "C", "⌫" -> { expr = expr.dropLast(1); justEvaluated = false }
            "=" -> {
                if (expr.isBlank()) return
                val r = runCatching { Expr.format(Expr.evaluate(expr, degrees)) }.getOrElse { "Error" }
                tape += "$expr = $r"
                result = r; justEvaluated = true
            }
            "±" -> { expr = if (expr.startsWith("-(") && expr.endsWith(")")) expr.drop(2).dropLast(1) else "-($expr)"; justEvaluated = false }
            "MC" -> memory = 0.0
            "M+" -> memory += currentValue()
            "M-" -> memory -= currentValue()
            "MR" -> append(Expr.format(memory))
            "x²" -> append("^2")
            "xʸ" -> append("^")
            "√" -> append("√(")
            "1/x" -> { expr = "1/($expr)"; justEvaluated = false }
            "sin", "cos", "tan", "ln", "log" -> append("$k(")
            "π" -> append("π")
            "e" -> append("e")
            "x!" -> append("!")
            "Rad", "Deg" -> degrees = !degrees
            else -> append(k)
        }
    }

    private fun currentValue(): Double = runCatching { Expr.evaluate(if (justEvaluated) result else expr, degrees) }.getOrDefault(0.0)

    private fun append(s: String) {
        if (justEvaluated) {
            expr = if (s.first().isDigit() || s == "." || s == "π" || s == "e" || s.endsWith("(")) "" else result
            justEvaluated = false
        }
        expr += s
    }
}

private fun calcOf(w: WindowState) = w.state("calc") { CalcState(w.args["expr"]) }

fun calculatorMenus(w: WindowState): List<Menu> {
    val s = calcOf(w)
    return listOf(
        Menu("View") {
            listOf(
                MenuItem("Basic", shortcut = Shortcut(KeyEvent.KEYCODE_1), checked = !s.scientific) { s.scientific = false; w.width = 260f; w.height = 400f },
                MenuItem("Scientific", shortcut = Shortcut(KeyEvent.KEYCODE_2), checked = s.scientific) { s.scientific = true; w.width = 560f; w.height = 400f },
                MenuDivider,
                MenuItem("Use Degrees", checked = s.degrees) { s.degrees = !s.degrees },
            )
        },
        Menu("Tape") { if (s.tape.isEmpty()) listOf(MenuItem("No calculations yet", enabled = false)) else s.tape.takeLast(15).map { MenuItem(it, enabled = false) } },
    )
}

@Composable
fun CalculatorApp(w: WindowState) {
    val s = calcOf(w)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val basic = listOf(
        listOf("AC", "±", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("⌫", "0", ".", "="),
    )
    val sci = listOf(
        listOf("(", ")", "MC", "M+", "M-", "MR"),
        listOf("x²", "xʸ", "√", "1/x", "x!", "π"),
        listOf("sin", "cos", "tan", "ln", "log", "e"),
        listOf(if (s.degrees) "Deg" else "Rad", "", "", "", "", ""),
        listOf("", "", "", "", "", ""),
    )
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF242426))
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val ch = e.utf16CodePoint.toChar()
                val native = e.nativeKeyEvent.keyCode
                when {
                    native == KeyEvent.KEYCODE_ENTER || native == KeyEvent.KEYCODE_NUMPAD_ENTER || ch == '=' -> { s.press("="); true }
                    native == KeyEvent.KEYCODE_DEL -> { s.press("⌫"); true }
                    native == KeyEvent.KEYCODE_ESCAPE -> { s.press("AC"); true }
                    ch in "0123456789.+-()%^" -> { s.press(ch.toString()); true }
                    ch == '*' -> { s.press("×"); true }
                    ch == '/' -> { s.press("÷"); true }
                    else -> false
                }
            }
            .padding(10.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.End) {
            Secondary(if (s.justEvaluated) s.expr else s.preview()?.let { "= $it" } ?: " ", size = 13.sp)
            Text(
                if (s.justEvaluated || s.expr.isEmpty()) s.result else s.expr,
                color = Color.White, fontSize = if (s.scientific) 40.sp else 44.sp, fontWeight = FontWeight.Light,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.scientific) {
                Column(Modifier.weight(1.4f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sci.forEach { row ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { k -> CalcKey(k, Modifier.weight(1f), small = true) { if (k.isNotEmpty()) s.press(k) } }
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                basic.forEach { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k -> CalcKey(k, Modifier.weight(1f)) { s.press(if (k == "AC" && s.expr.isNotEmpty() && !s.justEvaluated) "AC" else k) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(k: String, modifier: Modifier, small: Boolean = false, onClick: () -> Unit) {
    if (k.isEmpty()) { Box(modifier.fillMaxHeight()); return }
    val op = k in setOf("÷", "×", "-", "+", "=")
    val fn = k in setOf("AC", "±", "%")
    val bg = when { op -> Color(0xFFFF9F0A); fn -> Color(0xFF5A5A5E); small -> Color(0xFF3A3A3C); else -> Color(0xFF4A4A4E) }
    Box(
        modifier.fillMaxHeight().clip(if (small) RoundedCornerShape(10.dp) else CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(k, color = Color.White, fontSize = if (small) 14.sp else 22.sp, fontWeight = if (op) FontWeight.Medium else FontWeight.Normal)
    }
}
