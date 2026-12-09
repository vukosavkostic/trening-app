package com.vukos.trening.data

import com.vukos.trening.platform.Prefs
import com.vukos.trening.platform.SecretStore

/**
 * Podesavanja. Notion token se cuva sifrovan (Keystore), nikad u cistom tekstu,
 * i nije ugradjen u APK - unosi se jednom u aplikaciji.
 * ID-jevi Notion baza se ne upisuju rucno: aplikacija ih sama pronalazi na stranici "Trening".
 */
class Settings {
    private val prefs = Prefs("settings")

    var notionToken: String?
        get() = SecretStore.get("notion_token")
        set(value) { SecretStore.set("notion_token", value?.trim()?.ifBlank { null }) }

    /** Naziv baze -> ID (Exercises, Routines, Workouts, Sets, Body, Food). */
    var notionDatabases: Map<String, String>
        get() = (prefs.getString("notion_dbs", "") ?: "").split(';').filter { '=' in it }
            .associate { it.substringBefore('=') to it.substringAfter('=') }
        set(value) { prefs.putString("notion_dbs", value.entries.joinToString(";") { "${it.key}=${it.value}" }) }

    val notionConfigured get() = notionToken != null && notionDatabases.containsKey("Routines")

    /** Poslednja sinhronizacija: vreme, greska (null = uspeh), broj promenjenih stranica. */
    fun recordSync(error: String?, changed: Int) {
        prefs.putLong("sync_at", com.vukos.trening.time.nowMillis())
        prefs.putString("sync_error", error)
        prefs.putInt("sync_changed", changed)
    }
    val lastSyncAt get() = prefs.getLong("sync_at", 0L)
    val lastSyncError: String? get() = prefs.getString("sync_error", null)
    val lastSyncChanged get() = prefs.getInt("sync_changed", 0)

    /** Dnevni ciljevi ishrane (0 = nije postavljen) i nedeljni cilj treninga. */
    var kcalGoal: Int
        get() = prefs.getInt("kcal_goal", 0)
        set(v) { prefs.putInt("kcal_goal", v) }
    var proteinGoal: Int
        get() = prefs.getInt("protein_goal", 0)
        set(v) { prefs.putInt("protein_goal", v) }
    /** Podrazumevani odmor izmedju setova (sekunde); pokrece se kad se set stiklira. */
    var restDefaultSec: Int
        get() = prefs.getInt("rest_default_sec", 90)
        set(v) { prefs.putInt("rest_default_sec", v) }

    var weeklyGoal: Int
        get() = prefs.getInt("weekly_goal", 3)
        set(v) { prefs.putInt("weekly_goal", v) }

    var lastBackupAt: Long
        get() = prefs.getLong("backup_at", 0L)
        set(v) { prefs.putLong("backup_at", v) }
}
