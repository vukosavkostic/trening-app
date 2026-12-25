package com.vukos.trening.data

import android.content.Context
import com.vukos.trening.TreningApp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Spremnost pre treninga: san (0 lose, 1 srednje, 2 dobro), energija (0 malo, 1 srednje, 2 puno)
 * i upala misica koji se danas rade (0 nema, 1 malo, 2 jako). [sleepMin] je san iz Health Connect, ako postoji.
 */
data class Readiness(val date: LocalDate, val workoutId: String, val sleep: Int, val energy: Int, val soreness: Int, val sleepMin: Int? = null) {
    /** Bar jedan los odgovor: coach predlaze laksi trening danas. */
    val low: Boolean get() = sleep == 0 || energy == 0 || soreness == 2

    companion object {
        /** Predlog sna iz Health Connect: manje od 6 h lose, do 7 h srednje, inace dobro. */
        fun sleepFromMinutes(min: Int?): Int? = min?.let { if (it < 360) 0 else if (it < 420) 1 else 2 }

        /** Spremnost pada: u poslednje 2 nedelje bar 3 provere, a bar polovina je losa. */
        fun dropping(all: List<Readiness>, today: LocalDate): Boolean {
            val recent = all.filter { !it.date.isBefore(today.minusDays(13)) && !it.date.isAfter(today) }
            return recent.size >= 3 && recent.count { it.low } * 2 >= recent.size
        }

        /** Laksi set: tezina 5% manja, zaokruzeno na 0,5 kg. */
        fun lighter(kg: Double): Double = Math.round(kg * 0.95 * 2) / 2.0
    }
}

object ReadinessStore {
    private val prefs get() = TreningApp.instance.getSharedPreferences("readiness", Context.MODE_PRIVATE)

    fun all(): List<Readiness> = runCatching {
        val a = JSONArray(prefs.getString("list", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Readiness(LocalDate.parse(o.getString("date")), o.getString("workout"), o.getInt("sleep"), o.getInt("energy"), o.getInt("soreness"),
                o.optInt("sleep_min", 0).takeIf { it > 0 })
        }
    }.getOrDefault(emptyList())

    fun save(r: Readiness) {
        val list = (all().filter { it.workoutId != r.workoutId } + r).takeLast(60)
        prefs.edit().putString("list", JSONArray(list.map { x ->
            JSONObject().put("date", x.date.toString()).put("workout", x.workoutId).put("sleep", x.sleep).put("energy", x.energy)
                .put("soreness", x.soreness).put("sleep_min", x.sleepMin ?: 0)
        }).toString()).putBoolean("asked_${r.workoutId}", true).apply()
    }

    fun forWorkout(id: String): Readiness? = all().lastOrNull { it.workoutId == id }

    /** Pitanje je vec postavljeno za ovaj trening (odgovoreno ili preskoceno). */
    fun asked(id: String) = prefs.getBoolean("asked_$id", false)
    fun skip(id: String) { prefs.edit().putBoolean("asked_$id", true).apply() }

    /** "applied" ili "normal" kad je korisnik izabrao na kartici Danas lakse. */
    fun decision(id: String): String? = prefs.getString("light_$id", null)
    fun decide(id: String, applied: Boolean) { prefs.edit().putString("light_$id", if (applied) "applied" else "normal").apply() }
}
