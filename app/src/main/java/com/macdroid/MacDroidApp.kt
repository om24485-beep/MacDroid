package com.macdroid

import android.app.Application
import com.macdroid.core.Mac

class MacDroidApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Mac.init(this)
    }
}
