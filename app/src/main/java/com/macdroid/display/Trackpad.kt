package com.macdroid.display

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import com.macdroid.core.Mac
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Sends a key event to whatever surface currently shows the desktop. */
object DesktopKeys {
    fun inject(e: KeyEvent): Boolean {
        val target = Mac.displays.surfaceView as? ExternalDesktopLayout
        if (target != null) return target.injectKey(e)
        if (Mac.desktop.handleKey(e)) return true
        return Mac.desktop.keyTarget?.dispatchKeyEvent(KeyTranslation.commandToControl(e)) ?: false
    }

    /** Presses and releases [code] with the given modifiers (e.g. META_META_ON). */
    fun combo(code: Int, meta: Int = 0) {
        val now = SystemClock.uptimeMillis()
        val modifierKeys = buildList {
            if (meta and KeyEvent.META_META_ON != 0) add(KeyEvent.KEYCODE_META_LEFT)
            if (meta and KeyEvent.META_CTRL_ON != 0) add(KeyEvent.KEYCODE_CTRL_LEFT)
            if (meta and KeyEvent.META_ALT_ON != 0) add(KeyEvent.KEYCODE_ALT_LEFT)
            if (meta and KeyEvent.META_SHIFT_ON != 0) add(KeyEvent.KEYCODE_SHIFT_LEFT)
        }
        val full = meta or (if (meta and KeyEvent.META_META_ON != 0) KeyEvent.META_META_LEFT_ON else 0) or
            (if (meta and KeyEvent.META_CTRL_ON != 0) KeyEvent.META_CTRL_LEFT_ON else 0)
        modifierKeys.forEach { inject(KeyEvent(now, now, KeyEvent.ACTION_DOWN, it, 0, full)) }
        inject(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, full))
        inject(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, full))
        modifierKeys.reversed().forEach { inject(KeyEvent(now, now, KeyEvent.ACTION_UP, it, 0, 0)) }
    }

    /** Opens the ⌘Tab switcher, advances once and commits shortly after (like a quick ⌘Tab). */
    fun appSwitch() {
        val now = SystemClock.uptimeMillis()
        val m = KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON
        inject(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_META_LEFT, 0, m))
        inject(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB, 0, m))
        inject(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_TAB, 0, m))
        Mac.main.postDelayed({
            val t = SystemClock.uptimeMillis()
            inject(KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_META_LEFT, 0, 0))
        }, 700)
    }

    private val charMap: KeyCharacterMap by lazy { KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD) }

    /** Types text by converting it to key events; characters with no key mapping are skipped. */
    fun type(text: CharSequence) {
        for (ch in text) {
            if (ch == '\n') { combo(KeyEvent.KEYCODE_ENTER); continue }
            val events = charMap.getEvents(charArrayOf(ch))
            if (events != null) events.forEach { inject(it) }
            else {
                // Unmappable (emoji, accented letters on some maps): deliver as a raw text key event.
                val now = SystemClock.uptimeMillis()
                inject(KeyEvent(now, ch.toString(), KeyCharacterMap.VIRTUAL_KEYBOARD, 0))
            }
        }
    }

    fun backspace(n: Int) = repeat(n) { combo(KeyEvent.KEYCODE_DEL) }
}

/**
 * Invisible view that receives the phone's on-screen keyboard and forwards what is typed
 * to the external desktop.
 */
class KeyboardCaptureView(context: Context) : View(context) {
    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onCheckIsTextEditor() = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_ACTION_NONE
        return object : BaseInputConnection(this, false) {
            private var composing = ""

            override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
                val t = text.toString()
                if (composing.isNotEmpty()) {
                    val common = t.commonPrefixWith(composing)
                    DesktopKeys.backspace(composing.length - common.length)
                    DesktopKeys.type(t.substring(common.length))
                    composing = ""
                } else DesktopKeys.type(t)
                return true
            }

            override fun setComposingText(text: CharSequence, newCursorPosition: Int): Boolean {
                val t = text.toString()
                val common = t.commonPrefixWith(composing)
                DesktopKeys.backspace(composing.length - common.length)
                DesktopKeys.type(t.substring(common.length))
                composing = t
                return true
            }

            override fun finishComposingText(): Boolean { composing = ""; return true }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                DesktopKeys.backspace(max(beforeLength, 1).coerceAtMost(64))
                if (afterLength > 0) repeat(afterLength.coerceAtMost(64)) { DesktopKeys.combo(KeyEvent.KEYCODE_FORWARD_DEL) }
                return true
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean { DesktopKeys.inject(event); return true }

            override fun performEditorAction(actionCode: Int): Boolean { DesktopKeys.combo(KeyEvent.KEYCODE_ENTER); return true }
        }
    }

    fun show() {
        requestFocus()
        context.getSystemService(InputMethodManager::class.java)?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
    }

    fun hide() {
        context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
        clearFocus()
    }
}

/**
 * A multi-touch trackpad. Gestures:
 * one finger moves the pointer; tap clicks; double-tap-and-hold drags; two-finger tap right-clicks;
 * two fingers scroll (with inertia); three-finger swipes open Mission Control / switch desktops.
 * A physical mouse used on the phone is captured and drives the external pointer.
 */
@SuppressLint("ClickableViewAccessibility")
class TrackpadView(context: Context) : View(context) {
    private val pointer get() = Mac.displays.pointer
    private val density = resources.displayMetrics.density
    private val tapSlop = 8f * density

    private var downTime = 0L
    private var downX = 0f; private var downY = 0f
    private var lastX = 0f; private var lastY = 0f
    private var maxPointers = 0
    private var moved = false
    private var dragging = false
    private var lastTapUp = 0L
    private var lastTapX = 0f; private var lastTapY = 0f
    private var gestureFired = false
    private var threeDx = 0f; private var threeDy = 0f

    // scroll inertia
    private var vx = 0f; private var vy = 0f
    private var lastMoveTime = 0L
    private val fling = object : Runnable {
        override fun run() {
            if (abs(vx) < 0.05f && abs(vy) < 0.05f) return
            doScroll(vx * 16f, vy * 16f)
            vx *= 0.92f; vy *= 0.92f
            postOnAnimation(this)
        }
    }

    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF; textAlign = Paint.Align.CENTER; textSize = 14f * density }

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        setOnCapturedPointerListener { _, e -> onCapturedPointer(e) }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!pointer.visible || SystemClock.uptimeMillis() - pointer.lastActivity > 8000) {
            canvas.drawText("Trackpad", width / 2f, height / 2f - 10 * density, hintPaint)
            hintPaint.textSize = 11f * density
            canvas.drawText("Tap to click · two fingers to scroll or right-click", width / 2f, height / 2f + 12 * density, hintPaint)
            canvas.drawText("Three-finger swipe up for Mission Control", width / 2f, height / 2f + 30 * density, hintPaint)
            hintPaint.textSize = 14f * density
        }
    }

    private fun accel(d: Float): Float {
        val speed = Mac.settings.trackingSpeed
        val a = 1f + min(abs(d) / (6f * density), 2.2f)
        // Scale to the external surface's pixel density so movement feels the same on any monitor.
        val target = pointer.target
        val ratio = if (target != null) target.width.toFloat() / max(width, 1).toFloat() * 0.55f else 1f
        return d * speed * a * ratio.coerceIn(0.8f, 3f)
    }

    private fun doScroll(dx: Float, dy: Float) {
        val natural = Mac.settings.naturalScrolling
        val m = 1.6f
        if (natural) pointer.scrollBy(-dx * m, -dy * m) else pointer.scrollBy(dx * m, dy * m)
    }

    private fun centroid(e: MotionEvent): Pair<Float, Float> {
        var x = 0f; var y = 0f
        val n = e.pointerCount
        for (i in 0 until n) {
            if (e.actionMasked == MotionEvent.ACTION_POINTER_UP && i == e.actionIndex) continue
            x += e.getX(i); y += e.getY(i)
        }
        val c = if (e.actionMasked == MotionEvent.ACTION_POINTER_UP) n - 1 else n
        return (x / max(c, 1)) to (y / max(c, 1))
    }

    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        // A physical mouse hovering over the phone: capture it to drive the big screen.
        if (e.isFromSource(android.view.InputDevice.SOURCE_MOUSE) && !hasPointerCapture() && hasWindowFocus()) {
            requestPointerCapture()
            return true
        }
        return super.onGenericMotionEvent(e)
    }

    private var capturedButtons = 0

    private fun onCapturedPointer(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_HOVER_MOVE -> {
                var dx = 0f; var dy = 0f
                for (h in 0 until e.historySize) { dx += e.getHistoricalX(h); dy += e.getHistoricalY(h) }
                dx += e.x; dy += e.y
                pointer.moveBy(dx * Mac.settings.trackingSpeed, dy * Mac.settings.trackingSpeed)
            }
            MotionEvent.ACTION_SCROLL -> {
                val v = e.getAxisValue(MotionEvent.AXIS_VSCROLL); val h = e.getAxisValue(MotionEvent.AXIS_HSCROLL)
                pointer.scrollBy(-h * 64f, -v * 64f)
            }
        }
        val b = e.buttonState
        listOf(MotionEvent.BUTTON_PRIMARY, MotionEvent.BUTTON_SECONDARY, MotionEvent.BUTTON_TERTIARY).forEach { bit ->
            val was = capturedButtons and bit != 0; val now = b and bit != 0
            if (now && !was) pointer.press(bit) else if (!now && was) pointer.release(bit)
        }
        capturedButtons = b
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                removeCallbacks(fling); vx = 0f; vy = 0f
                parent?.requestDisallowInterceptTouchEvent(true)
                downTime = e.eventTime; downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                maxPointers = 1; moved = false; gestureFired = false; threeDx = 0f; threeDy = 0f
                lastMoveTime = e.eventTime
                // Second tap quickly after a tap: tap-and-drag.
                if (e.eventTime - lastTapUp < 280 && hypot(e.x - lastTapX, e.y - lastTapY) < 60 * density) {
                    dragging = true
                    pointer.press()
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                maxPointers = max(maxPointers, e.pointerCount)
                val (cx, cy) = centroid(e); lastX = cx; lastY = cy
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val (cx, cy) = centroid(e); lastX = cx; lastY = cy
            }
            MotionEvent.ACTION_MOVE -> {
                val (cx, cy) = if (e.pointerCount > 1) centroid(e) else e.x to e.y
                val dx = cx - lastX; val dy = cy - lastY
                lastX = cx; lastY = cy
                if (!moved && hypot(e.x - downX, e.y - downY) > tapSlop) moved = true
                if (!moved) return true
                val dt = max(e.eventTime - lastMoveTime, 1L).toFloat()
                lastMoveTime = e.eventTime
                when (e.pointerCount) {
                    1 -> pointer.moveBy(accel(dx), accel(dy))
                    2 -> {
                        doScroll(dx, dy)
                        vx = vx * 0.5f + (dx / dt) * 0.5f; vy = vy * 0.5f + (dy / dt) * 0.5f
                    }
                    else -> {
                        threeDx += dx; threeDy += dy
                        if (!gestureFired) {
                            val t = 70 * density
                            val d = Mac.desktop
                            when {
                                threeDy < -t -> { d.overviewOpen = true; gestureFired = true }
                                threeDy > t -> { if (d.overviewOpen) d.overviewOpen = false else d.showDesktop = !d.showDesktop; gestureFired = true }
                                threeDx < -t -> { d.switchSpace(d.currentSpace + 1); gestureFired = true }
                                threeDx > t -> { d.switchSpace(d.currentSpace - 1); gestureFired = true }
                            }
                            if (gestureFired) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val duration = e.eventTime - downTime
                if (dragging) {
                    pointer.release(); dragging = false
                    if (!moved) { lastTapUp = 0L; pointer.click() }   // double tap = double click
                } else if (!moved && duration < 260 && e.actionMasked == MotionEvent.ACTION_UP && Mac.settings.tapToClick) {
                    when (maxPointers) {
                        1 -> { pointer.click(); lastTapUp = e.eventTime; lastTapX = e.x; lastTapY = e.y }
                        2 -> pointer.click(MotionEvent.BUTTON_SECONDARY)
                        else -> Mac.desktop.launchpadOpen = !Mac.desktop.launchpadOpen
                    }
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                } else if (maxPointers == 2 && moved && (abs(vx) > 0.15f || abs(vy) > 0.15f) && e.eventTime - lastMoveTime < 60) {
                    postOnAnimation(fling)
                }
                if (moved) lastTapUp = 0L
                invalidate()
            }
        }
        return true
    }
}
