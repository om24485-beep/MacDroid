package com.macdroid

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.macdroid.core.Mac
import com.macdroid.core.DesktopController.Tile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the main screens of the desktop and writes them to app/build/screenshots so the UI
 * can be reviewed without a device. Everything runs in one test because the [Mac] singleton
 * lives for the whole JVM.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1280dp-h800dp-land-mdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun settle(ms: Long = 1200) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun shot(name: String) {
        settle()
        var out: Bitmap? = null
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(b))
            out = b
        }
        val bmp = out!!
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun ui(block: () -> Unit) { rule.runOnUiThread(block); settle(400) }

    @Test fun screens() {
        rule.mainClock.autoAdvance = false
        val d = Mac.desktop
        ui { Mac.settings.firstRun = false; d.booting = false; d.locked = false }
        shot("00_empty_desktop")

        ui { d.open("finder") }
        shot("01_files")

        ui { d.open("notes")?.let { d.tile(it, Tile.Left) }; d.open("calculator") }
        shot("02_notes_calculator")

        ui { d.quitApp("finder"); d.quitApp("notes"); d.quitApp("calculator"); d.open("settings", mapOf("section" to "appearance")) }
        shot("03_settings_appearance")

        ui { d.open("settings", mapOf("section" to "displays")) }
        shot("04_settings_displays")

        ui { d.quitApp("settings"); d.open("calendar") }
        shot("05_calendar")

        ui { d.quitApp("calendar"); d.open("terminal"); d.open("activity") }
        shot("06_terminal_activity")

        ui { d.quitApp("terminal"); d.quitApp("activity"); d.open("textedit"); d.open("clock") }
        shot("07_textedit_clock")

        ui { d.controlCenterOpen = true }
        shot("08_control_center")

        ui { d.controlCenterOpen = false; d.spotlightOpen = true }
        shot("09_spotlight")

        ui { d.spotlightOpen = false; d.launchpadOpen = true }
        shot("10_launchpad")

        ui { d.launchpadOpen = false; d.overviewOpen = true }
        shot("11_mission_control")

        ui { d.overviewOpen = false; d.notificationCenterOpen = true }
        shot("12_notification_center")

        ui { d.notificationCenterOpen = false; d.openMenu = "system" }
        shot("13_system_menu")

        ui { d.openMenu = null; Mac.settings.appearance = "dark"; d.open("finder") }
        shot("14_dark_mode")

        ui { d.quitApp("finder"); d.quitApp("textedit"); d.quitApp("clock"); d.open("browser") }
        shot("15_browser")

        ui { d.quitApp("browser"); d.open("photos"); d.open("music") }
        shot("16_photos_music")

        ui { d.quitApp("photos"); d.quitApp("music"); d.open("about"); d.locked = true }
        shot("17_lock_screen")

        ui { d.locked = false; Mac.settings.appearance = "light"; d.booting = true }
        shot("18_boot")

        ui { d.booting = false; d.open("settings", mapOf("section" to "general")); d.open("settings", mapOf("section" to "displays")) }
        shot("19_settings_displays_reopen")

        val fake = android.view.View(rule.activity)
        ui { d.quitApp("settings"); Mac.displays.attachSurface(fake, com.macdroid.display.SurfaceKind.Overlay, 7) }
        shot("20_phone_trackpad")
        ui { Mac.displays.detachSurface(fake) }
    }
}
