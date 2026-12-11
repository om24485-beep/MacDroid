package com.macdroid.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.macdroid.core.Mac

enum class SurfaceKind { Overlay, Presentation, Native }

/**
 * Tracks external displays and which surface (if any) is currently showing the
 * desktop on one. The phone switches to trackpad mode while a surface is attached.
 */
class DisplayHub(private val context: Context) {
    private val dm = context.getSystemService(DisplayManager::class.java)

    var externalDisplay by mutableStateOf<Display?>(null)
        private set
    var surfaceKind by mutableStateOf<SurfaceKind?>(null)
        private set
    var surfaceView: View? = null
        private set
    var surfaceDisplayId: Int? = null
        private set

    /** User chose to keep the desktop on the phone even though a display is connected. */
    var preferPhone by mutableStateOf(false)

    val pointer = VirtualPointer()

    val externalSurfaceActive: Boolean get() = surfaceKind != null

    /** When the desktop runs natively on an external display, Android apps open there too. */
    val nativeDesktopDisplayId: Int? get() = if (surfaceKind == SurfaceKind.Native) surfaceDisplayId else null

    var nativeDesktopMetrics: Pair<Int, Int>? = null
        private set

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) {
            refresh()
            if (displayId == surfaceDisplayId) {
                // The display was unplugged: the hosting surface tears itself down; make sure state is clean.
                Mac.main.post { if (surfaceDisplayId == displayId) clearSurface() }
            }
        }
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    init {
        dm?.registerDisplayListener(listener, Mac.main)
        refresh()
    }

    fun refresh() {
        val d = dm?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            ?.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
        externalDisplay = d
        if (d == null) preferPhone = false
    }

    fun display(id: Int): Display? = dm?.getDisplay(id)

    fun describe(d: Display): String {
        val mode = d.mode
        return "${d.name} — ${mode.physicalWidth} × ${mode.physicalHeight} @ ${mode.refreshRate.toInt()} Hz"
    }

    fun attachSurface(view: View, kind: SurfaceKind, displayId: Int) {
        surfaceView = view
        surfaceKind = kind
        surfaceDisplayId = displayId
        pointer.target = view
        if (kind == SurfaceKind.Native) {
            val d = display(displayId)
            nativeDesktopMetrics = d?.mode?.let { it.physicalWidth to it.physicalHeight }
        }
        view.post { pointer.center() }
    }

    fun detachSurface(view: View) {
        if (surfaceView === view) clearSurface()
    }

    private fun clearSurface() {
        surfaceView = null
        surfaceKind = null
        surfaceDisplayId = null
        nativeDesktopMetrics = null
        pointer.target = null
    }

    val supportsNativeDesktop: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
}
