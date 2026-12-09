package com.vukos.trening

import android.content.Context
import androidx.room.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.vukos.trening.data.AppDatabase
import com.vukos.trening.data.buildDatabase
import com.vukos.trening.platform.AndroidPlatform
import com.vukos.trening.platform.AppInfo
import com.vukos.trening.reminders.AndroidReminders
import java.io.File

/** Pokretanje na Androidu: kontekst, baza (isti fajl kao ranije), kanali notifikacija, zajednicki start. */
object AndroidStart {
    fun start(context: Context, versionName: String, allowScreenshots: Boolean) {
        AndroidPlatform.init(context)
        AppInfo.versionName = versionName
        AppInfo.allowScreenshots = allowScreenshots
        if (TreningApp.started) return
        val ctx = AndroidPlatform.context
        AndroidReminders.createChannels(ctx)
        val db = buildDatabase(
            Room.databaseBuilder<AppDatabase>(ctx, ctx.getDatabasePath(AppDatabase.NAME).absolutePath),
            AndroidSQLiteDriver(),
        )
        TreningApp.start(db)
        // Zaostali privremeni fajlovi kamere (npr. ako je merenje otkazano) se brisu.
        File(ctx.cacheDir, "capture").listFiles()?.forEach { it.delete() }
    }

    /** Za prijemnike (alarm, boot) kad aplikacija jos nije pokrenuta. */
    fun ensureStarted(context: Context) {
        AndroidPlatform.init(context)
        if (!TreningApp.started) start(context, AppInfo.versionName, AppInfo.allowScreenshots)
    }
}
