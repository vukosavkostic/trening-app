package com.vukos.trening

import com.vukos.trening.data.AppDatabase
import com.vukos.trening.data.ExerciseSeed
import com.vukos.trening.data.Settings
import com.vukos.trening.platform.Notifications
import com.vukos.trening.platform.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Zajednicki objekti aplikacije (baza, podesavanja); pravi ih platforma pri pokretanju. */
class AppContainer(val db: AppDatabase) {
    val settings: Settings by lazy { Settings() }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

object TreningApp {
    lateinit var instance: AppContainer
        private set

    val started: Boolean get() = ::instance.isInitialized

    /** Pokretanje zajednicko za Android i iOS (poziva se jednom, posle pravljenja baze). */
    fun start(db: AppDatabase) {
        if (started) return
        instance = AppContainer(db)
        com.vukos.trening.i18n.Lang.init()
        com.vukos.trening.ui.theme.Appearance.init()
        val app = instance
        app.appScope.launch { ExerciseSeed.ensureSeeded(db.exercises()) }
        // Sinhronizacija: kad god postoje neposlate izmene (i Notion je povezan), zakazi slanje.
        SyncScheduler.schedulePeriodic()
        app.appScope.launch {
            db.sync().observePending().distinctUntilChanged().collect { pending ->
                if (pending > 0 && app.settings.notionConfigured) SyncScheduler.request()
            }
        }
        Notifications.rescheduleAll()
    }
}
