package com.macdroid.display

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A mouse pointer for a desktop drawn on another display. The phone's trackpad (or a
 * captured physical mouse) moves it; it injects real mouse MotionEvents into the
 * desktop's view so hover, clicks, right-clicks, drags and wheel scrolling behave
 * exactly as with a hardware mouse.
 */
class VirtualPointer {
    var x by mutableFloatStateOf(0f)
        private set
    var y by mutableFloatStateOf(0f)
        private set
    var visible by mutableStateOf(false)
        private set
    var lastActivity by mutableLongStateOf(0L)
        private set

    var target: View? = null
        set(value) {
            field = value
            hovering = false
            buttons = 0
            visible = value != null
        }

    private var buttons = 0
    private var downTime = 0L
    private var hovering = false

    val isPressed: Boolean get() = buttons != 0

    fun center() {
        val v = target ?: return
        x = v.width / 2f
        y = v.height / 2f
        visible = true
    }

    fun moveBy(dx: Float, dy: Float) {
        val v = target ?: return
        x = (x + dx).coerceIn(0f, (v.width - 1).coerceAtLeast(0).toFloat())
        y = (y + dy).coerceIn(0f, (v.height - 1).coerceAtLeast(0).toFloat())
        visible = true
        lastActivity = SystemClock.uptimeMillis()
        if (buttons != 0) {
            dispatchTouch(MotionEvent.ACTION_MOVE)
        } else {
            if (!hovering) { dispatchGeneric(MotionEvent.ACTION_HOVER_ENTER); hovering = true }
            dispatchGeneric(MotionEvent.ACTION_HOVER_MOVE)
        }
    }

    fun moveTo(nx: Float, ny: Float) = moveBy(nx - x, ny - y)

    fun press(button: Int = MotionEvent.BUTTON_PRIMARY) {
        if (target == null) return
        lastActivity = SystemClock.uptimeMillis()
        if (buttons == 0) {
            if (hovering) { dispatchGeneric(MotionEvent.ACTION_HOVER_EXIT); hovering = false }
            downTime = SystemClock.uptimeMillis()
            buttons = button
            dispatchTouch(MotionEvent.ACTION_DOWN)
        } else {
            buttons = buttons or button
        }
    }

    fun release(button: Int = MotionEvent.BUTTON_PRIMARY) {
        if (target == null || buttons == 0) return
        lastActivity = SystemClock.uptimeMillis()
        val remaining = buttons and button.inv()
        if (remaining == 0) {
            dispatchTouch(MotionEvent.ACTION_UP, buttonsOverride = 0)
            buttons = 0
            dispatchGeneric(MotionEvent.ACTION_HOVER_ENTER); hovering = true
            dispatchGeneric(MotionEvent.ACTION_HOVER_MOVE)
        } else buttons = remaining
    }

    fun click(button: Int = MotionEvent.BUTTON_PRIMARY) {
        press(button)
        release(button)
    }

    fun doubleClick() { click(); click() }

    /** Scroll by a distance in pixels (positive dy scrolls the content down, like dragging up). */
    fun scrollBy(dxPx: Float, dyPx: Float) {
        val v = target ?: return
        val vc = ViewConfiguration.get(v.context)
        val vf = if (android.os.Build.VERSION.SDK_INT >= 26) vc.scaledVerticalScrollFactor else 64f * v.resources.displayMetrics.density
        val hf = if (android.os.Build.VERSION.SDK_INT >= 26) vc.scaledHorizontalScrollFactor else vf
        lastActivity = SystemClock.uptimeMillis()
        // AXIS_VSCROLL > 0 means "wheel up" which moves content up the page, so negate.
        dispatchGeneric(MotionEvent.ACTION_SCROLL, vScroll = -dyPx / vf, hScroll = dxPx / hf)
    }

    private fun obtain(action: Int, buttonState: Int, vScroll: Float = 0f, hScroll: Float = 0f): MotionEvent {
        val now = SystemClock.uptimeMillis()
        val props = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE }
        val coords = MotionEvent.PointerCoords().apply {
            this.x = this@VirtualPointer.x
            this.y = this@VirtualPointer.y
            pressure = if (buttonState != 0) 1f else 0f
            size = 1f
            setAxisValue(MotionEvent.AXIS_VSCROLL, vScroll)
            setAxisValue(MotionEvent.AXIS_HSCROLL, hScroll)
        }
        val isTouchAction = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP
        return MotionEvent.obtain(
            if (isTouchAction) downTime else now, now, action, 1, arrayOf(props), arrayOf(coords),
            0, buttonState, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
        )
    }

    private fun dispatchTouch(action: Int, buttonsOverride: Int = buttons) {
        val v = target ?: return
        val e = obtain(action, buttonsOverride)
        try { v.dispatchTouchEvent(e) } catch (_: Exception) { } finally { e.recycle() }
    }

    private fun dispatchGeneric(action: Int, vScroll: Float = 0f, hScroll: Float = 0f) {
        val v = target ?: return
        val e = obtain(action, buttons, vScroll, hScroll)
        try { v.dispatchGenericMotionEvent(e) } catch (_: Exception) { } finally { e.recycle() }
    }
}
