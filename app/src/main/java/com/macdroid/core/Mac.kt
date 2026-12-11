package com.macdroid.core

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.macdroid.apps.registerBuiltinApps
import com.macdroid.display.DisplayHub

/** Process-wide singletons. Initialised once from [com.macdroid.MacDroidApp]. */
object Mac {
    lateinit var app: Application
        private set
    lateinit var settings: Settings
        private set
    lateinit var desktop: DesktopController
        private set
    lateinit var files: FileSystem
        private set
    lateinit var androidApps: AndroidApps
        private set
    lateinit var status: SystemStatus
        private set
    lateinit var notifications: NotificationHub
        private set
    lateinit var music: MusicPlayer
        private set
    lateinit var displays: DisplayHub
        private set
    lateinit var store: JsonStore
        private set

    val main = Handler(Looper.getMainLooper())
    val bootTime = System.currentTimeMillis()
    private var initialised = false

    fun init(application: Application) {
        if (initialised) return
        initialised = true
        app = application
        settings = Settings(application)
        store = JsonStore(application)
        files = FileSystem(application)
        desktop = DesktopController()
        androidApps = AndroidApps(application)
        status = SystemStatus(application)
        notifications = NotificationHub()
        music = MusicPlayer(application)
        displays = DisplayHub(application)
        registerBuiltinApps()
        desktop.booting = settings.showBootScreen
        desktop.locked = settings.requireLoginAtStart && settings.password.isNotEmpty()
    }
}
