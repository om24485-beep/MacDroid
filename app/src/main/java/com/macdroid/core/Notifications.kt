package com.macdroid.core

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.provider.Settings as AndroidSettings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class DeviceNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val time: Long,
    val contentIntent: PendingIntent?,
    val clearable: Boolean,
)

/** Android notifications, mirrored into MacDroid's Notification Center. */
class NotificationHub {
    var items by mutableStateOf<List<DeviceNotification>>(emptyList())
        internal set
    internal var listener: NotificationListener? = null

    val connected: Boolean get() = listener != null

    fun hasAccess(context: Context): Boolean {
        val flat = AndroidSettings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(context, NotificationListener::class.java).flattenToString()
        return flat.split(':').any { it == me }
    }

    fun open(n: DeviceNotification) {
        try { n.contentIntent?.send() } catch (_: Exception) { }
        dismiss(n)
    }

    fun dismiss(n: DeviceNotification) {
        try { listener?.cancelNotification(n.key) } catch (_: Exception) { }
        items = items.filter { it.key != n.key }
    }

    fun clearAll() {
        try { listener?.cancelAllNotifications() } catch (_: Exception) { }
        items = items.filter { !it.clearable }
    }
}

class NotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        Mac.notifications.listener = this
        reload()
    }

    override fun onListenerDisconnected() {
        if (Mac.notifications.listener === this) Mac.notifications.listener = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        reload()
        val n = convert(sbn) ?: return
        val isGroupSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        if (!sbn.isOngoing && !isGroupSummary && System.currentTimeMillis() - n.time < 10_000) {
            Mac.main.post {
                if (!Mac.status.dndOn) Mac.desktop.banner(n.title, n.text, n.appLabel) { Mac.notifications.open(n) }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) { reload() }

    private fun reload() {
        val list = try { activeNotifications?.toList() ?: emptyList() } catch (_: Exception) { emptyList() }
        val converted = list.mapNotNull { convert(it) }.sortedByDescending { it.time }
        Mac.main.post { Mac.notifications.items = converted }
    }

    private fun convert(sbn: StatusBarNotification): DeviceNotification? {
        val n = sbn.notification ?: return null
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        if (title.isBlank() && text.isBlank()) return null
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (_: Exception) { sbn.packageName }
        return DeviceNotification(sbn.key, sbn.packageName, label, title, text, sbn.postTime, n.contentIntent, sbn.isClearable)
    }
}
