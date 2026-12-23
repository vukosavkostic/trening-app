package com.vukos.trening

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.vukos.trening.data.AppDatabase
import com.vukos.trening.data.ExerciseSeed
import com.vukos.trening.data.Settings
import com.vukos.trening.notion.SyncWorker
import com.vukos.trening.reminders.Reminders
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TreningApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val settings: Settings by lazy { Settings(this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        CrashLog.install(this)
        com.vukos.trening.i18n.Lang.init(this)
        com.vukos.trening.ui.theme.Appearance.init(this)
        appScope.launch { ExerciseSeed.ensureSeeded(this@TreningApp, db.exercises()) }
        // Sinhronizacija: kad god postoje neposlate izmene (i Notion je povezan), zakazi slanje.
        SyncWorker.schedulePeriodic(this)
        appScope.launch {
            db.sync().observePending().distinctUntilChanged().collect { pending ->
                if (pending > 0 && settings.notionConfigured) SyncWorker.request(this@TreningApp)
            }
        }
        // Da li je aplikacija na ekranu (kraj odmora: samo zvuk umesto notifikacije).
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { started++ }
            override fun onActivityStopped(a: Activity) { started = (started - 1).coerceAtLeast(0) }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
        Reminders.createChannel(this)
        com.vukos.trening.reminders.RestAlarm.createChannel(this)
        Reminders.schedule(this)
        com.vukos.trening.reminders.SupplementReminders.createChannel(this)
        com.vukos.trening.reminders.SupplementReminders.scheduleAll(this)
        // Zaostali privremeni fajlovi kamere (npr. ako je merenje otkazano) se brisu.
        File(cacheDir, "capture").listFiles()?.forEach { it.delete() }
    }

    companion object {
        @Volatile private var started = 0
        val inForeground: Boolean get() = started > 0

        lateinit var instance: TreningApp
            private set
    }
}
