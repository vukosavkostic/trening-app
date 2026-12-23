package com.vukos.trening

import android.content.Context
import java.io.File
import java.util.Date

/** Cuva opis poslednjeg pada aplikacije, da bi mogao da se kopira i posalje. */
object CrashLog {
    private fun file(context: Context) = File(context.filesDir, "last_crash.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                file(app).writeText(
                    "Trening ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                        "Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MODEL}\n" +
                        "${Date()}\n\n" + error.stackTraceToString(),
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String? = runCatching { file(context).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) { runCatching { file(context).delete() } }
}
