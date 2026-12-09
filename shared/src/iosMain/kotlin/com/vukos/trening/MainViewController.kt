package com.vukos.trening

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.ComposeUIViewController
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.vukos.trening.data.AppDatabase
import com.vukos.trening.data.buildDatabase
import com.vukos.trening.platform.AppInfo
import com.vukos.trening.platform.LocalFiles
import com.vukos.trening.platform.appDir
import com.vukos.trening.platform.resolveLocalImage
import com.vukos.trening.reminders.IosReminders
import com.vukos.trening.ui.App
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

/** Pokretanje na iOS-u: baza u Application Support, notifikacije, zajednicki start. */
object IosStart {
    fun start() {
        if (TreningApp.started) return
        AppInfo.versionName = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""
        LocalFiles.resolver = ::resolveLocalImage
        IosReminders.install()
        val db = buildDatabase(
            Room.databaseBuilder<AppDatabase>(name = "${appDir("db")}/${AppDatabase.NAME}"),
            BundledSQLiteDriver(),
        )
        TreningApp.start(db)
    }
}

/** Ulaz za Swift: `MainViewControllerKt.MainViewController()`. */
fun MainViewController(): UIViewController {
    IosStart.start()
    return ComposeUIViewController {
        val req by IosReminders.openRequest.collectAsState()
        App(req) { IosReminders.openRequest.value = null }
    }
}
