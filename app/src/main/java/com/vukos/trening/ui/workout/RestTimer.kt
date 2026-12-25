package com.vukos.trening.ui.workout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vukos.trening.TreningApp

/**
 * Odmor izmedju setova. Zivi van ekrana (preziveti okretanje telefona i povratak na trening):
 * cuva se trenutak kraja, a preostalo vreme se racuna iz sata.
 */
object RestTimer {
    /** Kraj odmora (ms), 0 = nema odmora. */
    var endsAt by mutableLongStateOf(0L)
        private set
    /** Ukupno trajanje tekuceg odmora (s), za prsten i traku. */
    var totalSec by mutableStateOf(0)
        private set

    val defaultSec: Int get() = TreningApp.instance.settings.restDefaultSec

    fun remainingSec(now: Long = System.currentTimeMillis()): Int =
        if (endsAt == 0L) 0 else ((endsAt - now + 999) / 1000).toInt().coerceAtLeast(0)

    fun active(now: Long = System.currentTimeMillis()) = endsAt != 0L && endsAt > now

    /** Kraj odmora se javlja zvukom, vibracijom i notifikacijom i kad je telefon zakljucan. */
    private fun setEnd(at: Long) {
        endsAt = at
        com.vukos.trening.reminders.RestAlarm.schedule(TreningApp.instance, at)
    }

    /** Vezba za koju tece odmor i odmor koji je za nju planiran (s); +15 / -15 menja i pamti to vreme za vezbu. */
    private var restExerciseId: String? = null
    private var planned = 0

    fun start(sec: Int = defaultSec, exerciseId: String? = null) {
        totalSec = sec
        restExerciseId = exerciseId
        planned = sec
        setEnd(System.currentTimeMillis() + sec * 1000L)
    }

    private fun adjust(delta: Int) {
        val id = restExerciseId ?: return
        planned = (planned + delta).coerceAtLeast(15)
        com.vukos.trening.data.ExerciseRest.setUser(id, planned)
    }

    private var lastSetId: String? = null
    private var lastExerciseId: String? = null
    private var lastDoneAt = 0L

    /**
     * Set je stikliran. Vraca id prethodnog seta iste vezbe i njegovu stvarnu pauzu (s),
     * ako se moze izmeriti iz razmaka izmedju dva stiklirana seta.
     */
    fun markDone(setId: String, exerciseId: String, now: Long = System.currentTimeMillis()): Pair<String, Int>? {
        val prev = lastSetId
        val rest = if (prev != null && prev != setId && lastExerciseId == exerciseId)
            com.vukos.trening.data.Coach.restFromGap((now - lastDoneAt) / 1000)?.let { prev to it } else null
        lastSetId = setId; lastExerciseId = exerciseId; lastDoneAt = now
        return rest
    }

    fun add(sec: Int) {
        val now = System.currentTimeMillis()
        if (!active(now)) { start(sec); return }
        adjust(sec)
        val rem = remainingSec(now) + sec
        setEnd(now + rem * 1000L)
        totalSec = maxOf(totalSec, rem)
    }

    fun subtract(sec: Int) {
        val now = System.currentTimeMillis()
        if (!active(now)) return
        adjust(-sec)
        val rem = (remainingSec(now) - sec).coerceAtLeast(1)
        setEnd(now + rem * 1000L)
    }

    fun skip() { setEnd(0L) }

    /** Odmor je istekao sam od sebe: alarm se ne otkazuje, on javlja kraj. */
    fun expire() { endsAt = 0L }

    /** Nova podrazumevana vrednost; ako tece odmor sa starom vrednoscu, prilagodi ga. */
    fun setDefault(sec: Int) {
        val old = defaultSec
        TreningApp.instance.settings.restDefaultSec = sec
        val now = System.currentTimeMillis()
        if (active(now) && totalSec == old) {
            val rem = minOf(remainingSec(now), sec)
            totalSec = sec
            setEnd(now + rem * 1000L)
        }
    }

    val OPTIONS = listOf(45, 60, 90, 120, 150, 180)

    fun mmss(sec: Int): String = "${sec / 60}:${"%02d".format(sec % 60)}"
}
