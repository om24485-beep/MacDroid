package com.macdroid

import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.macdroid.core.Mac
import com.macdroid.core.Perms
import com.macdroid.display.DesktopKeys
import com.macdroid.display.DesktopPresentation
import com.macdroid.display.ExternalDesktopLayout
import com.macdroid.display.ExternalDisplayService
import com.macdroid.display.KeyTranslation
import com.macdroid.display.TrackpadScreen
import com.macdroid.ui.desktop.DesktopHost
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * The phone's activity. Shows the desktop on the phone, or – when an external display is
 * connected – puts the desktop on that display and turns the phone into a trackpad + keyboard.
 */
class MainActivity : ComponentActivity() {
    private var presentation: DesktopPresentation? = null
    private var resumed = false

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        Perms.changed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        Perms.requester = { permissionLauncher.launch(it) }
        Mac.desktop.shutdownHandler = {
            Mac.displays.preferPhone = true
            if (Mac.androidApps.isDefaultLauncher()) {
                // A home app can't really quit; show Android's own home picker instead.
                runCatching { startActivity(Intent(AndroidSettings.ACTION_HOME_SETTINGS)) }
            } else finishAndRemoveTask()
            Mac.main.postDelayed({ Mac.desktop.restart() }, 500)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Back behaves like Escape: closes menus, dialogs and overlays. The desktop itself never exits.
                DesktopKeys.combo(KeyEvent.KEYCODE_ESCAPE)
            }
        })

        setContent {
            val dh = Mac.displays
            val onTrackpad = dh.externalSurfaceActive
            LaunchedEffect(onTrackpad, Mac.settings.landscapeOnPhone) { applyOrientation(onTrackpad) }
            LaunchedEffect(onTrackpad) { applyImmersive(!onTrackpad) }
            if (onTrackpad) TrackpadScreen() else DesktopHost(external = false)
        }

        lifecycleScope.launch {
            snapshotFlow {
                val s = Mac.settings
                listOf(Mac.displays.externalDisplay?.displayId, s.externalMode, s.externalKeepAlive, Mac.displays.preferPhone, Perms.revision)
            }.distinctUntilChanged().collect { updateExternalDisplay() }
        }
        lifecycleScope.launch {
            snapshotFlow { Mac.desktop.brightnessOverride }.collect { b ->
                window.attributes = window.attributes.apply {
                    screenBrightness = b ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
        lifecycleScope.launch {
            snapshotFlow { Mac.desktop.booting || Mac.desktop.locked }.collect { busy ->
                if (!busy && Mac.settings.firstRun) welcome()
            }
        }
    }

    private fun welcome() {
        Mac.settings.firstRun = false
        Mac.desktop.confirm(
            "Welcome to MacDroid",
            "Your phone is now a desktop computer.\n\n" +
                "• Click the Dock to open apps, or press ⌘Space (Ctrl+Space) to search.\n" +
                "• Right-click or long-press anything for more options.\n" +
                "• Connect an external display for the full-size desktop; your phone becomes the trackpad.\n\n" +
                "Allow access to your files and media so Files, Photos and Music can show your content.",
            "Allow Access",
        ) {
            val perms = Perms.images + Perms.audio + Perms.notifications
            Perms.request(perms.distinct().toTypedArray())
            Mac.desktop.open("settings", mapOf("section" to "privacy"))
        }
    }

    private fun applyOrientation(trackpad: Boolean) {
        requestedOrientation = when {
            trackpad -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            Mac.settings.landscapeOnPhone && !isLargeScreen() -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun isLargeScreen(): Boolean =
        (resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) >= Configuration.SCREENLAYOUT_SIZE_LARGE

    private fun applyImmersive(on: Boolean) {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            c.show(WindowInsetsCompat.Type.systemBars())
        }
        c.isAppearanceLightStatusBars = false
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !Mac.displays.externalSurfaceActive) applyImmersive(true)
        if (hasFocus) Perms.changed()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        Perms.changed()
        Mac.androidApps.refresh()
        updateExternalDisplay()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    // ------------------------------------------------------------ external display hosting

    private fun updateExternalDisplay() {
        val dh = Mac.displays
        val s = Mac.settings
        val display = dh.externalDisplay
        val wanted = display != null && !dh.preferPhone && s.externalMode != "mirror"
        if (!wanted) {
            ExternalDisplayService.stop(this)
            dismissPresentation()
            DesktopActivity.finishAll()
            return
        }
        display!!
        if (s.externalMode == "native" && dh.supportsNativeDesktop) {
            ExternalDisplayService.stop(this)
            dismissPresentation()
            if (DesktopActivity.current == null && resumed) {
                try {
                    val opts = ActivityOptions.makeBasic().setLaunchDisplayId(display.displayId)
                    startActivity(
                        Intent(this, DesktopActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
                        opts.toBundle(),
                    )
                    return
                } catch (e: Exception) {
                    Mac.androidApps.toast("This phone doesn’t allow apps on the external display. Using the standard desktop instead.")
                    s.externalMode = "trackpad"
                }
            } else return
        }
        DesktopActivity.finishAll()
        val canOverlay = AndroidSettings.canDrawOverlays(this)
        if (canOverlay && s.externalKeepAlive) {
            dismissPresentation()
            ExternalDisplayService.start(this, display.displayId)
        } else {
            ExternalDisplayService.stop(this)
            val p = presentation
            if (p != null && p.display.displayId == display.displayId && p.isShowing) return
            dismissPresentation()
            try {
                presentation = DesktopPresentation(this, display).also { it.show() }
            } catch (e: WindowManager.InvalidDisplayException) {
                presentation = null
            } catch (e: WindowManager.BadTokenException) {
                presentation = null
            }
        }
    }

    private fun dismissPresentation() {
        presentation?.let { runCatching { it.dismiss() } }
        presentation = null
    }

    override fun onDestroy() {
        dismissPresentation()
        if (Perms.requester != null) Perms.requester = null
        super.onDestroy()
    }

    // ------------------------------------------------------------ keyboard & mouse routing

    @android.annotation.SuppressLint("RestrictedApi") // false positive: overriding the public Activity method
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val surface = Mac.displays.surfaceView as? ExternalDesktopLayout
        if (surface != null) {
            // Phone volume keys keep working normally.
            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
            ) return super.dispatchKeyEvent(event)
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) DesktopKeys.combo(KeyEvent.KEYCODE_ESCAPE)
                return true
            }
            return surface.injectKey(event)
        }
        if (event.keyCode != KeyEvent.KEYCODE_BACK && Mac.desktop.handleKey(event)) return true
        return super.dispatchKeyEvent(KeyTranslation.commandToControl(event))
    }
}
