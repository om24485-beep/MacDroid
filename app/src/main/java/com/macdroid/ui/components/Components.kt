package com.macdroid.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macdroid.core.Mac
import com.macdroid.core.MenuEntry
import com.macdroid.core.MenuItem
import com.macdroid.ui.theme.MacTheme

// ------------------------------------------------------------------ text

@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    style: TextStyle = LocalTextStyle.current,
) {
    Text(
        text, modifier,
        color = if (color == Color.Unspecified) MacTheme.colors.text else color,
        fontSize = size, fontWeight = weight, maxLines = maxLines, overflow = TextOverflow.Ellipsis, style = style,
    )
}

@Composable
fun Secondary(text: String, modifier: Modifier = Modifier, size: TextUnit = 12.sp, maxLines: Int = 1) =
    T(text, modifier, size = size, color = MacTheme.colors.textSecondary, maxLines = maxLines)

// ------------------------------------------------------------------ interaction helpers

@Composable
fun rememberHoverState(): Pair<MutableInteractionSource, Boolean> {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    return source to hovered
}

/**
 * Opens a context menu on right-click (mouse) or long-press (touch). Apply it as the
 * LAST modifier of an element so that it sees the press before clickables do.
 */
fun Modifier.contextMenu(enabled: Boolean = true, items: () -> List<MenuEntry>): Modifier = composed {
    if (!enabled) return@composed this
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    this
        .onGloballyPositioned { coords = it }
        .pointerInput(Unit) {
            val longPress = viewConfiguration.longPressTimeoutMillis
            val slop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Main)
                    if (ev.type != PointerEventType.Press) continue
                    val ch = ev.changes.firstOrNull() ?: continue
                    if (ch.isConsumed) continue
                    fun open(pos: Offset) {
                        val c = coords ?: return
                        val root = if (c.isAttached) c.localToRoot(pos) else pos
                        Mac.desktop.showContextMenu(root, items())
                    }
                    if (ev.buttons.isSecondaryPressed) {
                        ev.changes.forEach { it.consume() }
                        open(ch.position)
                    } else if (ch.type == PointerType.Touch) {
                        val id = ch.id
                        val start = ch.position
                        val ended = withTimeoutOrNull(longPress) {
                            while (true) {
                                val e2 = awaitPointerEvent(PointerEventPass.Main)
                                val c2 = e2.changes.firstOrNull { it.id == id } ?: return@withTimeoutOrNull true
                                if (!c2.pressed || c2.isConsumed || (c2.position - start).getDistance() > slop) return@withTimeoutOrNull true
                            }
                            @Suppress("UNREACHABLE_CODE") true
                        }
                        if (ended == null) {
                            open(start)
                            // Swallow the rest of this gesture so the element isn't also clicked.
                            while (true) {
                                val e3 = awaitPointerEvent(PointerEventPass.Initial)
                                e3.changes.forEach { it.consume() }
                                if (e3.changes.none { it.pressed }) break
                            }
                        }
                    }
                }
            }
        }
}

/** Click handler that also reports double-clicks (or double-taps). */
fun Modifier.clickAndDouble(onClick: () -> Unit, onDouble: () -> Unit): Modifier =
    pointerInput(onClick, onDouble) {
        detectTapGestures(onTap = { onClick() }, onDoubleTap = { onDouble() })
    }

// ------------------------------------------------------------------ controls

@Composable
fun MacButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val c = MacTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val bg = when {
        primary -> if (destructive) Color(0xFFFF453A) else c.accent
        else -> c.control
    }
    val fg = if (primary) Color.White else if (destructive) Color(0xFFFF453A) else c.text
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .shadow(if (primary) 1.dp else 0.5.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(if (pressed) bg.copy(alpha = 0.75f) else bg)
            .border(0.5.dp, if (primary) Color.Transparent else c.controlBorder, RoundedCornerShape(6.dp))
            .clickable(source, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .widthIn(min = 44.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(14.dp), tint = fg); Spacer(Modifier.width(5.dp)) }
        T(text, color = fg, size = 13.sp, weight = if (primary) FontWeight.Medium else FontWeight.Normal)
    }
}

@Composable
fun IconBtn(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 28.dp,
    iconSize: Dp = 17.dp,
    tint: Color = Color.Unspecified,
    selected: Boolean = false,
    description: String? = null,
    onClick: () -> Unit,
) {
    val c = MacTheme.colors
    val (source, hovered) = rememberHoverState()
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.hover.copy(alpha = c.hover.alpha * 2f) else if (hovered && enabled) c.hover else Color.Transparent)
            .hoverable(source)
            .clickable(source, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(iconSize).alpha(if (enabled) 1f else 0.35f),
            tint = if (tint == Color.Unspecified) c.textSecondary else tint)
    }
}

/** An icon button that opens a menu below itself. */
@Composable
fun DropdownIconBtn(icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, items: () -> List<MenuEntry>) {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    IconBtn(icon, modifier.onGloballyPositioned { coords = it }, enabled = enabled) {
        val pos = coords?.takeIf { it.isAttached }?.let { it.localToRoot(Offset(0f, it.size.height.toFloat() + 2f)) } ?: Offset.Zero
        Mac.desktop.showContextMenu(pos, items())
    }
}

@Composable
fun MacToggle(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = MacTheme.colors
    val pos by animateFloatAsState(if (checked) 1f else 0f, label = "toggle")
    val track by animateColorAsState(if (checked) c.accent else if (c.dark) Color(0xFF48484A) else Color(0xFFD9D9DE), label = "track")
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .size(38.dp, 22.dp)
            .clip(CircleShape)
            .background(track)
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .padding(start = (16 * pos).dp)
                .size(18.dp)
                .shadow(1.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
fun MacCheckbox(checked: Boolean, label: String, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val c = MacTheme.colors
    Row(modifier.clickable { onChange(!checked) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(15.dp).clip(RoundedCornerShape(4.dp))
                .background(if (checked) c.accent else c.control)
                .border(0.5.dp, if (checked) Color.Transparent else c.controlBorder, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(Icons.Default.Check, null, Modifier.size(12.dp), tint = Color.White) }
        Spacer(Modifier.width(7.dp))
        T(label)
    }
}

@Composable
fun MacSlider(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onChangeFinished: () -> Unit = {},
    trackHeight: Dp = 4.dp,
    knob: Dp = 16.dp,
) {
    val c = MacTheme.colors
    var widthPx by remember { mutableStateOf(1f) }
    val density = LocalDensity.current
    val knobPx = with(density) { knob.toPx() }
    fun valueAt(x: Float): Float {
        val frac = ((x - knobPx / 2) / (widthPx - knobPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
        var v = range.start + frac * (range.endInclusive - range.start)
        if (steps > 0) {
            val step = (range.endInclusive - range.start) / (steps + 1)
            v = range.start + kotlin.math.round((v - range.start) / step) * step
        }
        return v
    }
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Box(
        modifier
            .height(knob + 6.dp)
            .onGloballyPositioned { widthPx = it.size.width.toFloat() }
            .pointerInput(range, steps) {
                detectTapGestures { onChange(valueAt(it.x)); onChangeFinished() }
            }
            .pointerInput(range, steps) {
                detectDragGestures(onDragEnd = onChangeFinished) { change, _ -> change.consume(); onChange(valueAt(change.position.x)) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.fillMaxWidth().height(knob)) {
            val th = trackHeight.toPx()
            val y = size.height / 2 - th / 2
            drawRoundRect(if (c.dark) Color(0x40FFFFFF) else Color(0x26000000), Offset(knobPx / 2, y), Size(size.width - knobPx, th), CornerRadius(th / 2))
            drawRoundRect(c.accent, Offset(knobPx / 2, y), Size((size.width - knobPx) * frac, th), CornerRadius(th / 2))
            if (steps in 1..20) {
                for (i in 0..steps + 1) {
                    val x = knobPx / 2 + (size.width - knobPx) * i / (steps + 1)
                    drawCircle(c.textTertiary, 1.5.dp.toPx(), Offset(x, size.height / 2 + th + 3.dp.toPx()))
                }
            }
            val cx = knobPx / 2 + (size.width - knobPx) * frac
            drawCircle(Color(0x33000000), knobPx / 2 + 0.8f, Offset(cx, size.height / 2 + 0.6f))
            drawCircle(Color.White, knobPx / 2, Offset(cx, size.height / 2))
        }
    }
}

@Composable
fun MacTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leading: ImageVector? = null,
    singleLine: Boolean = true,
    secure: Boolean = false,
    rounded: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    focusRequester: FocusRequester? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onSubmit: (() -> Unit)? = null,
    onKey: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = MacTheme.colors
    val shape = RoundedCornerShape(if (rounded) 50 else 6)
    var mod = modifier
    if (focusRequester != null) mod = mod.focusRequester(focusRequester)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = textStyle.copy(color = c.text),
        cursorBrush = SolidColor(c.accent),
        visualTransformation = if (secure) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secure) KeyboardType.Password else keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }, onGo = { onSubmit?.invoke() }, onSearch = { onSubmit?.invoke() }),
        modifier = mod.onPreviewKeyEvent { e ->
            if (onKey?.invoke(e) == true) return@onPreviewKeyEvent true
            if (singleLine && e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter) && onSubmit != null) {
                onSubmit(); true
            } else false
        },
        decorationBox = { inner ->
            Row(
                Modifier
                    .clip(shape)
                    .background(c.field)
                    .border(0.5.dp, c.controlBorder, shape)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) { Icon(leading, null, Modifier.size(14.dp), tint = c.textSecondary); Spacer(Modifier.width(5.dp)) }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) T(placeholder, color = c.textTertiary, style = textStyle)
                    inner()
                }
                trailing?.invoke()
            }
        },
    )
}

@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = MacTheme.colors
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(if (c.dark) Color(0x26FFFFFF) else Color(0x14000000)).padding(2.dp),
    ) {
        options.forEachIndexed { i, o ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .then(if (i == selected) Modifier.shadow(1.dp, RoundedCornerShape(5.dp)).background(if (c.dark) Color(0xFF636366) else Color.White) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) { T(o, size = 12.sp) }
        }
    }
}

/** A pop-up button: shows the current value; opens a menu of choices. */
@Composable
fun PopupButton(label: String, options: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier, selected: String? = label) {
    val c = MacTheme.colors
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Row(
        modifier
            .onGloballyPositioned { coords = it }
            .shadow(0.5.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(c.control)
            .border(0.5.dp, c.controlBorder, RoundedCornerShape(6.dp))
            .clickable {
                val pos = coords?.let { it.localToRoot(Offset(0f, it.size.height.toFloat() + 4f)) } ?: Offset.Zero
                Mac.desktop.showContextMenu(pos, options.map { (name, act) -> MenuItem(name, checked = name == selected, action = act) })
            }
            .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(label)
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.UnfoldMore, null, Modifier.size(12.dp), tint = Color.White)
        }
    }
}

@Composable
fun HDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.5.dp).background(MacTheme.colors.separator))
}

@Composable
fun VDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxHeight().width(0.5.dp).background(MacTheme.colors.separator))
}

@Composable
fun SidebarItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier = Modifier, iconTint: Color? = null, trailing: String? = null, onClick: () -> Unit) {
    val c = MacTheme.colors
    val (source, hovered) = rememberHoverState()
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) (if (c.dark) Color(0x33FFFFFF) else Color(0x1F000000)) else if (hovered) c.hover else Color.Transparent)
            .hoverable(source)
            .clickable(source, null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = iconTint ?: c.accent)
        Spacer(Modifier.width(8.dp))
        T(label, Modifier.weight(1f))
        if (trailing != null) Secondary(trailing)
    }
}

@Composable
fun SidebarHeader(text: String) {
    T(text, Modifier.padding(start = 18.dp, top = 12.dp, bottom = 3.dp), size = 11.sp, weight = FontWeight.SemiBold, color = MacTheme.colors.textTertiary)
}

/** A titled group box like in System Settings. */
@Composable
fun GroupBox(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = MacTheme.colors
    androidx.compose.foundation.layout.Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (c.dark) Color(0x0FFFFFFF) else Color(0x08000000))
            .border(0.5.dp, c.separator, RoundedCornerShape(10.dp)),
        content = content,
    )
}

@Composable
fun SettingRow(label: String, modifier: Modifier = Modifier, sub: String? = null, divider: Boolean = true, control: @Composable RowScope.() -> Unit) {
    androidx.compose.foundation.layout.Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                T(label)
                if (sub != null) Secondary(sub, maxLines = 3, size = 11.sp)
            }
            Spacer(Modifier.width(12.dp))
            control()
        }
        if (divider) HDivider(Modifier.padding(horizontal = 12.dp))
    }
}

// ------------------------------------------------------------------ scrollbars

fun Modifier.scrollbar(state: ScrollState, color: Color = Color(0x66808080)): Modifier = drawWithContent {
    drawContent()
    val max = state.maxValue
    if (max <= 0 || max == Int.MAX_VALUE) return@drawWithContent
    val viewport = size.height
    val total = viewport + max
    val h = (viewport * viewport / total).coerceAtLeast(24.dp.toPx())
    val y = (viewport - h) * state.value / max
    drawRoundRect(color, Offset(size.width - 7.dp.toPx(), y + 2.dp.toPx()), Size(5.dp.toPx(), h - 4.dp.toPx()), CornerRadius(3.dp.toPx()))
}

fun Modifier.scrollbar(state: LazyListState, color: Color = Color(0x66808080)): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val visible = info.visibleItemsInfo
    if (total == 0 || visible.isEmpty() || visible.size >= total) return@drawWithContent
    val viewport = size.height
    val frac = visible.size.toFloat() / total
    val h = (viewport * frac).coerceAtLeast(24.dp.toPx())
    val first = state.firstVisibleItemIndex.toFloat()
    val y = ((viewport - h) * (first / (total - visible.size).coerceAtLeast(1))).coerceIn(0f, viewport - h)
    drawRoundRect(color, Offset(size.width - 7.dp.toPx(), y + 2.dp.toPx()), Size(5.dp.toPx(), h - 4.dp.toPx()), CornerRadius(3.dp.toPx()))
}

fun Modifier.scrollbar(state: LazyGridState, color: Color = Color(0x66808080)): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val visible = info.visibleItemsInfo
    if (total == 0 || visible.isEmpty() || visible.size >= total) return@drawWithContent
    val viewport = size.height
    val h = (viewport * visible.size / total).coerceAtLeast(24.dp.toPx())
    val y = ((viewport - h) * (state.firstVisibleItemIndex.toFloat() / (total - visible.size).coerceAtLeast(1))).coerceIn(0f, viewport - h)
    drawRoundRect(color, Offset(size.width - 7.dp.toPx(), y + 2.dp.toPx()), Size(5.dp.toPx(), h - 4.dp.toPx()), CornerRadius(3.dp.toPx()))
}

/** A frosted panel used for menus, popovers and HUDs. */
@Composable
fun Panel(modifier: Modifier = Modifier, corner: Dp = 10.dp, color: Color = MacTheme.colors.menu, content: @Composable BoxScope.() -> Unit) {
    val c = MacTheme.colors
    Box(
        modifier
            .shadow(18.dp, RoundedCornerShape(corner), ambientColor = c.shadow, spotColor = c.shadow)
            .clip(RoundedCornerShape(corner))
            .background(color)
            .border(0.5.dp, c.menuBorder, RoundedCornerShape(corner)),
        content = content,
    )
}

val Gloss = Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x00FFFFFF)))
