package com.vukos.trening.data

import android.content.Context
import com.vukos.trening.TreningApp

/**
 * Odmor posle seta za svaku vezbu: prvo vreme koje je korisnik sam podesio (+15 / -15) za tu vezbu,
 * pa predlog coacha za vezbu za koju aplikacija nije sigurna, pa pravilo iz tabele, pa podrazumevani odmor.
 */
object ExerciseRest {
    enum class From { USER, COACH, TABLE, DEFAULT }

    private val BIG = setOf("quadriceps", "hamstrings", "glutes", "chest", "lats", "middle back", "lower back")

    /**
     * Pravilo za poznate vezbe (cist Kotlin, testira se): teske vezbe sa sipkom za velike misice 2 min,
     * ostale vezbe za velike misice i potisci za ramena 1:30, vezbe za jedan mali misic 1 min.
     * null = aplikacija nije sigurna (sopstvena vezba ili nije vezba snage).
     */
    fun table(ex: Exercise): Int? {
        if (ex.isCustom || ex.category != "strength" || ex.primaryMuscle.isBlank()) return null
        val m = ex.primaryMuscle
        return when {
            m in BIG && ex.equipment == "barbell" -> 120
            m in BIG -> 90
            m == "shoulders" && ex.name.contains("press", ignoreCase = true) -> 90
            else -> 60
        }
    }

    private val prefs get() = TreningApp.instance.getSharedPreferences("exercise_rest", Context.MODE_PRIVATE)

    fun user(id: String): Int? = prefs.getInt("user_$id", 0).takeIf { it > 0 }
    fun coach(id: String): Int? = prefs.getInt("coach_$id", 0).takeIf { it > 0 }

    fun setUser(id: String, sec: Int) { prefs.edit().putInt("user_$id", sec.coerceIn(15, 600)).apply() }

    fun forExercise(ex: Exercise?): Pair<Int, From> {
        if (ex == null) return TreningApp.instance.settings.restDefaultSec to From.DEFAULT
        user(ex.id)?.let { return it to From.USER }
        coach(ex.id)?.let { return it to From.COACH }
        table(ex)?.let { return it to From.TABLE }
        return TreningApp.instance.settings.restDefaultSec to From.DEFAULT
    }

    /** Za vezbu za koju aplikacija nije sigurna jednom pita coach (ako je Claude povezan) i pamti odgovor. */
    suspend fun ensure(ex: Exercise) {
        if (table(ex) != null || coach(ex.id) != null || user(ex.id) != null) return
        if (!CoachStore.enabled || !CoachStore.online()) return
        val sec = runCatching { CoachAi.parseRest(CoachAiClient.call(CoachAi.restPrompt(ex), CoachAi.REST_SCHEMA)) }.getOrNull() ?: return
        prefs.edit().putInt("coach_${ex.id}", sec).apply()
    }
}
