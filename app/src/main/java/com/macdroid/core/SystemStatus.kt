package com.macdroid.core

import android.app.ActivityManager
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings as AndroidSettings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Live device status for the menu bar, Control Center and Activity Monitor. */
class SystemStatus(private val context: Context) {
    var batteryLevel by mutableIntStateOf(100)
        private set
    var charging by mutableStateOf(false)
        private set
    var batteryTempC by mutableFloatStateOf(0f)
        private set
    var batteryVoltage by mutableIntStateOf(0)
        private set
    var batteryHealth by mutableStateOf("Good")
        private set
    var online by mutableStateOf(false)
        private set
    var onWifi by mutableStateOf(false)
        private set
    var onCellular by mutableStateOf(false)
        private set
    var onEthernet by mutableStateOf(false)
        private set
    var bluetoothOn by mutableStateOf(false)
        private set
    var torchOn by mutableStateOf(false)
        private set
    var volume by mutableFloatStateOf(0.5f)
        private set
    var dndOn by mutableStateOf(false)
        private set

    private val audio = context.getSystemService(AudioManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)
    private var torchCameraId: String? = null

    init {
        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val btFilter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        val volFilter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        val dndFilter = IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                when (i?.action) {
                    Intent.ACTION_BATTERY_CHANGED -> updateBattery(i)
                    BluetoothAdapter.ACTION_STATE_CHANGED -> updateBluetooth()
                    "android.media.VOLUME_CHANGED_ACTION" -> updateVolume()
                    NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> updateDnd()
                }
            }
        }
        fun reg(f: IntentFilter): Intent? =
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
            else context.registerReceiver(receiver, f)
        reg(batteryFilter)?.let { updateBattery(it) }
        reg(btFilter); reg(volFilter); reg(dndFilter)
        updateBluetooth(); updateVolume(); updateDnd()

        val cm = context.getSystemService(ConnectivityManager::class.java)
        try {
            cm?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    Mac.main.post {
                        online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        onCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                        onEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    }
                }
                override fun onLost(network: Network) {
                    Mac.main.post { online = false; onWifi = false; onCellular = false; onEthernet = false }
                }
            })
        } catch (_: Exception) { }

        try {
            torchCameraId = camera?.cameraIdList?.firstOrNull {
                camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            camera?.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) torchOn = enabled
                }
            }, Mac.main)
        } catch (_: Exception) { }
    }

    private fun updateBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level >= 0 && scale > 0) batteryLevel = level * 100 / scale
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        batteryTempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        batteryVoltage = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        batteryHealth = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Service Recommended"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            else -> "Normal"
        }
    }

    private fun updateBluetooth() {
        bluetoothOn = try {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        } catch (_: SecurityException) { false } catch (_: Exception) { false }
    }

    private fun updateVolume() {
        val a = audio ?: return
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        volume = a.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
    }

    private fun updateDnd() {
        val nm = context.getSystemService(NotificationManager::class.java)
        dndOn = nm?.currentInterruptionFilter?.let { it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN } == true
    }

    fun changeVolume(v: Float) {
        val a = audio ?: return
        val max = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        try { a.setStreamVolume(AudioManager.STREAM_MUSIC, (v.coerceIn(0f, 1f) * max).toInt(), 0) } catch (_: SecurityException) { }
        updateVolume()
    }

    val hasTorch: Boolean get() = torchCameraId != null

    fun setTorch(on: Boolean) {
        val id = torchCameraId ?: return
        try { camera?.setTorchMode(id, on); torchOn = on } catch (_: Exception) { }
    }

    val canWriteSystemSettings: Boolean get() = AndroidSettings.System.canWrite(context)

    /** 0..1, system brightness when writable. */
    fun systemBrightness(): Float = try {
        AndroidSettings.System.getInt(context.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS) / 255f
    } catch (_: Exception) { 0.5f }

    fun setSystemBrightness(v: Float): Boolean {
        if (!canWriteSystemSettings) return false
        return try {
            AndroidSettings.System.putInt(context.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS_MODE,
                AndroidSettings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            AndroidSettings.System.putInt(context.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS, (v.coerceIn(0.02f, 1f) * 255).toInt())
            true
        } catch (_: Exception) { false }
    }

    val hasDndAccess: Boolean
        get() = context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

    fun setDnd(on: Boolean): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
        updateDnd()
        return true
    }

    // ------------------------------------------------------------- hardware info

    data class Memory(val total: Long, val available: Long, val low: Boolean)

    fun memory(): Memory {
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        return Memory(mi.totalMem, mi.availMem, mi.lowMemory)
    }

    data class Storage(val total: Long, val free: Long)

    fun storage(): Storage = try {
        val s = StatFs(Environment.getDataDirectory().path)
        Storage(s.totalBytes, s.availableBytes)
    } catch (_: Exception) { Storage(0, 0) }

    val deviceName: String
        get() = runCatching { AndroidSettings.Global.getString(context.contentResolver, "device_name") }.getOrNull()
            ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    val chipName: String
        get() = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}"
        else Build.HARDWARE

    val cpuCores: Int get() = Runtime.getRuntime().availableProcessors()

    /** Current frequency of each core as a fraction of its max, where readable. */
    fun cpuLoadEstimate(): Float {
        var sum = 0f; var n = 0
        for (i in 0 until cpuCores) {
            try {
                val cur = java.io.File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq").readText().trim().toFloat()
                val max = java.io.File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq").readText().trim().toFloat()
                if (max > 0) { sum += cur / max; n++ }
            } catch (_: Exception) { }
        }
        return if (n == 0) -1f else sum / n
    }

    fun uptimeMillis(): Long = android.os.SystemClock.elapsedRealtime()
}
