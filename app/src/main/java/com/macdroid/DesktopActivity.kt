package com.macdroid

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.snapshotFlow
import com.macdroid.core.Mac
import com.macdroid.display.ExternalDesktopLayout
import com.macdroid.display.SurfaceKind
import kotlinx.coroutines.launch

/**
 * "Native" external desktop: a real activity running on the external display. Android apps
 * launched from MacDroid then open beside it on the same display (when the device supports
 * freeform windows), and physical keyboards/mice focus it directly.
 */
class DesktopActivity : ComponentActivity() {
    private lateinit var layout: ExternalDesktopLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        layout = ExternalDesktopLayout(this, null)
        setContentView(layout)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        @Suppress("DEPRECATION")
        val displayId = if (android.os.Build.VERSION.SDK_INT >= 30) display?.displayId ?: 0 else windowManager.defaultDisplay.displayId
        if (displayId == android.view.Display.DEFAULT_DISPLAY) {
            // Launched on the phone by mistake (e.g. from recents): hand over to the phone activity.
            finish(); return
        }
        Mac.displays.attachSurface(layout, SurfaceKind.Native, displayId)
        lifecycleScope.launch {
            snapshotFlow { Mac.displays.externalDisplay?.displayId }.collect { id ->
                if (id == null || id != displayId) finish()
            }
        }
    }

    @android.annotation.SuppressLint("RestrictedApi") // false positive: overriding the public Activity method
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) Mac.desktop.closeTransientOverlays()
            return true
        }
        val k = event.keyCode
        if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return super.dispatchKeyEvent(event)
        }
        layout.injectKey(event)
        return true
    }

    override fun onDestroy() {
        if (this::layout.isInitialized) Mac.displays.detachSurface(layout)
        if (current === this) current = null
        super.onDestroy()
    }

    companion object {
        var current: DesktopActivity? = null
            private set

        fun finishAll() { current?.finish() }
    }
}
