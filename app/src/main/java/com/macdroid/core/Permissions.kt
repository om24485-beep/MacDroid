package com.macdroid.core

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Runtime permission helper. The phone activity installs [requester]; any UI (including the
 * desktop on an external display) can ask for permissions through it. [revision] changes whenever
 * a result arrives so composables re-check their access.
 */
object Perms {
    var requester: ((Array<String>) -> Unit)? = null
    var revision by mutableIntStateOf(0)

    val images: Array<String>
        get() = when {
            // Android 14+: also offer "Select photos" (partial access), which [has] accepts.
            Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    val audio: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    val notifications: Array<String>
        get() = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()

    fun has(perms: Array<String>): Boolean {
        @Suppress("UNUSED_EXPRESSION") revision
        if (Build.VERSION.SDK_INT >= 34 && perms.contains(Manifest.permission.READ_MEDIA_IMAGES) &&
            Mac.app.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        ) return true
        return perms.filter { it != "android.permission.READ_MEDIA_VISUAL_USER_SELECTED" }
            .all { Mac.app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }

    fun request(perms: Array<String>) {
        if (perms.isEmpty()) return
        val r = requester
        if (r != null) r(perms) else openAppSettings()
        if (Mac.displays.externalSurfaceActive) {
            Mac.desktop.banner("Permission needed", "Check your phone screen to allow access.")
        }
    }

    fun changed() { revision++ }

    fun openAppSettings() {
        Mac.androidApps.start(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${Mac.app.packageName}")),
            "App settings",
        )
    }
}
