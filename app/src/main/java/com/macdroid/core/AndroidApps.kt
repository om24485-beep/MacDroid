package com.macdroid.core

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class AndroidApp(val label: String, val packageName: String, val activity: String) {
    val id: String get() = "pkg:$packageName/$activity"
    val component: ComponentName get() = ComponentName(packageName, activity)
}

/** Installed Android apps: listing, icons and launching (optionally onto an external display). */
class AndroidApps(private val context: Context) {
    var apps by mutableStateOf<List<AndroidApp>>(emptyList())
        private set
    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private val io = Executors.newSingleThreadExecutor()

    init {
        refresh()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { refresh() }
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else context.registerReceiver(receiver, filter)
    }

    fun refresh() {
        io.execute {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val list = try {
                pm.queryIntentActivities(intent, 0)
                    .filter { it.activityInfo.packageName != context.packageName }
                    .map { AndroidApp(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.name) }
                    .distinctBy { it.id }
                    .sortedBy { it.label.lowercase() }
            } catch (_: Exception) { emptyList() }
            Mac.main.post { apps = list }
        }
    }

    fun find(id: String): AndroidApp? = apps.firstOrNull { it.id == id }

    /** Returns a cached icon, loading it synchronously the first time (icons are small). */
    fun icon(app: AndroidApp): ImageBitmap? = icons[app.id] ?: try {
        val d = context.packageManager.getActivityIcon(app.component)
        d.toBitmap(144, 144).asImageBitmap().also { icons[app.id] = it }
    } catch (_: Exception) { null }

    /** Where Android apps should open: the display hosting the native desktop, if any. */
    private fun targetDisplayId(): Int? = Mac.displays.nativeDesktopDisplayId

    fun launch(app: AndroidApp) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        start(intent, app.label)
    }

    fun start(intent: Intent, label: String = "app") {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val display = targetDisplayId()
        try {
            if (display != null) {
                val d = Mac.desktop
                val dm = Mac.displays.nativeDesktopMetrics
                val opts = ActivityOptions.makeBasic().setLaunchDisplayId(display)
                if (dm != null) {
                    // Ask for a freeform window in the middle of the screen (honoured when the
                    // system supports desktop windowing on that display).
                    val w = (dm.first * 0.6f).toInt(); val h = (dm.second * 0.7f).toInt()
                    val l = (dm.first - w) / 2; val t = (dm.second - h) / 2
                    opts.setLaunchBounds(Rect(l, t, l + w, t + h))
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                context.startActivity(intent, opts.toBundle())
                d.closeTransientOverlays()
            } else {
                context.startActivity(intent)
                if (Mac.displays.externalSurfaceActive) {
                    Mac.desktop.banner(label, "Opened on your phone screen.")
                }
            }
        } catch (e: ActivityNotFoundException) {
            Mac.desktop.alert("Can’t open $label", "No app on this device can handle it.")
        } catch (e: SecurityException) {
            // Some displays refuse third-party launches; fall back to the phone.
            runCatching { context.startActivity(intent.removeFlagsCompat(Intent.FLAG_ACTIVITY_MULTIPLE_TASK)) }
        } catch (e: Exception) {
            Mac.desktop.alert("Can’t open $label", e.message ?: "")
        }
    }

    private fun Intent.removeFlagsCompat(f: Int): Intent { flags = flags and f.inv(); return this }

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)

    fun openWithAndroid(file: File) {
        val uri = try { uriFor(file) } catch (e: Exception) {
            Mac.desktop.alert("Can’t open “${file.name}”", "This location can’t be shared with other apps."); return
        }
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, FileKinds.mimeOf(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val chooser = Intent.createChooser(intent, "Open “${file.name}” with").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        start(chooser, file.name)
    }

    fun share(file: File) {
        val uri = try { uriFor(file) } catch (_: Exception) { return }
        val intent = Intent(Intent.ACTION_SEND).setType(FileKinds.mimeOf(file)).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        start(Intent.createChooser(intent, "Share “${file.name}”"), "Share")
    }

    fun openUrl(url: String) { start(Intent(Intent.ACTION_VIEW, Uri.parse(url)), url) }

    fun appInfo(app: AndroidApp) {
        start(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}")), "App Info")
    }

    fun uninstall(app: AndroidApp) {
        start(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")), "Uninstall")
    }

    fun openSettings(action: String, label: String = "Settings") {
        try { start(Intent(action), label) } catch (_: Exception) { start(Intent(AndroidSettings.ACTION_SETTINGS), label) }
    }

    fun isDefaultLauncher(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = context.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == context.packageName
    }

    fun toast(msg: String) { Mac.main.post { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
}
