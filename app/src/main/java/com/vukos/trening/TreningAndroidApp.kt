package com.vukos.trening

import android.app.Application

class TreningAndroidApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidStart.start(this, BuildConfig.VERSION_NAME, BuildConfig.ALLOW_SCREENSHOTS)
    }
}
