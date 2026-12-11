package com.macdroid.display

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Presentation
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings as AndroidSettings
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.macdroid.MainActivity
import com.macdroid.R
import com.macdroid.core.Mac
import com.macdroid.ui.desktop.DesktopHost

/** Lifecycle owners for Compose content that lives outside an Activity. */
class SurfaceOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun start() {
        savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }

    fun install(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
    }
}

/** The container that shows the desktop on an external display and receives injected input. */
@android.annotation.SuppressLint("ViewConstructor") // created in code only
class ExternalDesktopLayout(context: Context, owner: SurfaceOwner?) : FrameLayout(context) {
    private val compose: ComposeView

    init {
        owner?.install(this)
        compose = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setContent { DesktopHost(external = true) }
        }
        addView(compose, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        isFocusable = true
        isFocusableInTouchMode = true
        setBackgroundColor(android.graphics.Color.BLACK)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // The overlay window never holds system input focus, but Compose only routes key events
        // to a focused view, so give the Compose view focus inside this hierarchy.
        post { compose.requestFocus() }
    }

    /** Keys typed on the phone are routed here; give the desktop's shortcuts first pick. */
    fun injectKey(e: KeyEvent): Boolean {
        if (Mac.desktop.handleKey(e)) return true
        if (!compose.hasFocus()) compose.requestFocus()
        return dispatchKeyEvent(KeyTranslation.commandToControl(e))
    }
}

object KeyTranslation {
    private val editingKeys = setOf(
        KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_V, KeyEvent.KEYCODE_X,
        KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_Y,
    )

    /** Android text fields use Ctrl for copy/paste; map ⌘C etc. to Ctrl so they work with Mac keyboards. */
    fun commandToControl(e: KeyEvent): KeyEvent {
        if (!e.isMetaPressed || e.keyCode !in editingKeys) return e
        val meta = (e.metaState and KeyEvent.META_META_MASK.inv()) or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        return KeyEvent(e.downTime, e.eventTime, e.action, e.keyCode, e.repeatCount, meta, e.deviceId, e.scanCode, e.flags, e.source)
    }
}

/**
 * Hosts the desktop as an overlay window on the external display. Because it lives in
 * a foreground service, the big screen keeps working while you use other apps on the phone.
 * Requires "Display over other apps".
 */
class ExternalDisplayService : Service() {
    private var layout: ExternalDesktopLayout? = null
    private var owner: SurfaceOwner? = null
    private var wm: WindowManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        if (intent?.action == ACTION_STOP) {
            Mac.displays.preferPhone = true
            stopSelf()
            return START_NOT_STICKY
        }
        val displayId = intent?.getIntExtra(EXTRA_DISPLAY, -1) ?: -1
        val display = Mac.displays.display(displayId) ?: Mac.displays.externalDisplay
        if (display == null || !AndroidSettings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        if (layout == null) show(display)
        return START_NOT_STICKY
    }

    private fun show(display: Display) {
        val displayContext = createDisplayContext(display)
        val ctx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            displayContext.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else displayContext
        val themed = android.view.ContextThemeWrapper(ctx, R.style.Theme_MacDroid)
        val o = SurfaceOwner().also { it.start() }
        val l = ExternalDesktopLayout(themed, o)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "MacDroid Desktop"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val windowManager = ctx.getSystemService(WindowManager::class.java)
        try {
            windowManager.addView(l, params)
        } catch (e: Exception) {
            o.stop(); stopSelf(); return
        }
        wm = windowManager; layout = l; owner = o
        Mac.displays.attachSurface(l, SurfaceKind.Overlay, display.displayId)
    }

    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "External display", NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, ExternalDisplayService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_slideshow)
            .setContentTitle("MacDroid is using your external display")
            .setContentText("Tap to open the trackpad.")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Disconnect", stop).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIF_ID, n)
    }

    override fun onDestroy() {
        layout?.let { l ->
            Mac.displays.detachSurface(l)
            try { wm?.removeViewImmediate(l) } catch (_: Exception) { }
        }
        owner?.stop()
        layout = null; owner = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_DISPLAY = "display"
        const val ACTION_STOP = "com.macdroid.STOP_EXTERNAL"
        private const val CHANNEL = "external_display"
        private const val NOTIF_ID = 42

        fun start(context: Context, displayId: Int) {
            val i = Intent(context, ExternalDisplayService::class.java).putExtra(EXTRA_DISPLAY, displayId)
            // Overlay-permission holders may start foreground services from the background, but some
            // OEM builds still refuse; the caller then falls back to a Presentation on next resume.
            try { context.startForegroundService(i) } catch (e: Exception) {
                android.util.Log.w("MacDroid", "Couldn't start external display service", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ExternalDisplayService::class.java))
        }
    }
}

/** Fallback when overlay permission isn't granted: a Presentation owned by the main activity. */
class DesktopPresentation(context: Context, display: Display) : Presentation(context, display, R.style.Theme_MacDroid) {
    private val owner = SurfaceOwner()
    lateinit var layout: ExternalDesktopLayout
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        owner.start()
        layout = ExternalDesktopLayout(context, owner)
        setContentView(layout)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Mac.displays.attachSurface(layout, SurfaceKind.Presentation, display.displayId)
    }

    override fun onStop() {
        if (this::layout.isInitialized) Mac.displays.detachSurface(layout)
        super.onStop()
    }

    override fun dismiss() {
        if (this::layout.isInitialized) Mac.displays.detachSurface(layout)
        owner.stop()
        super.dismiss()
    }
}
