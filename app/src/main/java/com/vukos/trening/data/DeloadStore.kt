package com.vukos.trening.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.vukos.trening.TreningApp
import com.vukos.trening.i18n.tr
import java.time.LocalDate

/**
 * Lakša nedelja koju je korisnik prihvatio ("Hoću") ili odbio ("Neću").
 * Prihvacena pocinje sledeceg ponedeljka; tada planovi imaju upola manje setova, sa istim tezinama.
 * Odbijena se ne predlaze ponovo 14 dana.
 */
object DeloadStore {
    private val prefs get() = TreningApp.instance.getSharedPreferences("deload", Context.MODE_PRIVATE)

    /** Menja se posle odluke, da se Coach ekran osvezi. */
    var version by mutableIntStateOf(0)
        private set

    private fun start(): LocalDate? = prefs.getLong("start", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)
    private fun declinedUntil(): LocalDate? = prefs.getLong("declined_until", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let(LocalDate::ofEpochDay)

    /** Prihvacena lakša nedelja jos nije pocela. */
    fun pending(today: LocalDate = LocalDate.now()) = start()?.let { today.isBefore(it) } == true
    /** Lakša nedelja je u toku. */
    fun active(today: LocalDate = LocalDate.now()) = start()?.let { !today.isBefore(it) && today.isBefore(it.plusDays(7)) } == true

    /** Predlog lakše nedelje sme da se prikaze: nije prihvacen, nije u toku i nije skoro odbijen. */
    fun canSuggest(today: LocalDate = LocalDate.now()) =
        !pending(today) && !active(today) && declinedUntil()?.let { today.isAfter(it) } != false &&
            start()?.let { today.isAfter(it.plusDays(27)) } != false

    fun accept(today: LocalDate = LocalDate.now()) {
        prefs.edit().putLong("start", TrainingStats.weekStart(today).plusWeeks(1).toEpochDay()).apply(); version++
    }

    fun decline(today: LocalDate = LocalDate.now()) {
        prefs.edit().putLong("declined_until", today.plusDays(14).toEpochDay()).apply(); version++
    }

    /** Setovi za plan u lakšoj nedelji: upola manje, bar 1. */
    fun sets(target: Int, today: LocalDate = LocalDate.now()) = if (active(today)) ((target + 1) / 2).coerceAtLeast(1) else target

    /** Savet dok je lakša nedelja prihvacena ili u toku. */
    fun tip(today: LocalDate = LocalDate.now()): CoachTip? = when {
        pending(today) -> CoachTip("deload_on", tr("Lakša nedelja od ponedeljka", "Lighter week from Monday"),
            tr("Tada planovi imaju upola manje setova, sa istim težinama.", "Then your plans have half the sets, with the same weights."), WHY, SOURCE)
        active(today) -> CoachTip("deload_on", tr("Ova nedelja je lakša", "This is a lighter week"),
            tr("Planovi imaju upola manje setova, sa istim težinama. Od ponedeljka opet pun trening.", "Plans have half the sets, with the same weights. Full training again from Monday."), WHY, SOURCE)
        else -> null
    }

    private val WHY get() = tr("Posle 4 do 8 teških nedelja lakša nedelja smanjuje umor, pa snaga posle nje lakše raste.",
        "After 4 to 8 hard weeks a lighter week lowers fatigue, so strength rises more easily afterwards.")
    private const val SOURCE = "Bell i sar. 2023, Sports Medicine Open (konsenzus trenera i istraživača)"
}
