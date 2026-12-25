package com.vukos.trening.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import com.vukos.trening.TreningApp
import com.vukos.trening.i18n.tr
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Napredak: posle svaka 3 zavrsena treninga istog plana coach proverava da li je plan postao lak.
 * Pravilo je dvostruka progresija: kad na svim radnim serijama 2 treninga zaredom uradis gornju granicu ponavljanja,
 * sledeci korak je veca kilaza (ili, bez tega, vise ponavljanja ili teza vezba).
 *
 * Predlozi (CoachTip.id):
 *  - "prog_easy:<planId>": vise vezbi je lako, a Claude je povezan; "Pojačaj" otvara Pitaj Coach za teži plan
 *  - "prog_kg:<stavkaId>:<kg>": dodaj kilazu na jednoj vezbi (radi i bez Clauda)
 *  - "prog_reps:<stavkaId>:<od>:<do>": vezba bez tega, vise ponavljanja (bez Clauda)
 */
object Progression {
    const val EVERY = 3
    private const val SESSIONS = 2

    /** Rezultat za jednu stavku plana. */
    data class ItemCheck(val item: RoutineExercise, val easy: Boolean, val lastKg: Double?)

    /** Radne serije vezbe u poslednja [SESSIONS] treninga plana u kojima je radjena (najnoviji prvi). */
    private fun recent(exerciseId: String, sessions: List<Workout>, byWorkout: Map<String, List<WorkoutSet>>): List<List<WorkoutSet>> =
        sessions.asSequence().map { w ->
            byWorkout[w.id].orEmpty().filter { it.exerciseId == exerciseId && it.done && it.setType != SetType.WARMUP && it.reps != null }
        }.filter { it.isNotEmpty() }.take(SESSIONS).toList()

    fun checkItem(item: RoutineExercise, sessions: List<Workout>, byWorkout: Map<String, List<WorkoutSet>>): ItemCheck {
        val r = recent(item.exerciseId, sessions, byWorkout)
        val top = item.repsMax ?: item.repsMin ?: return ItemCheck(item, false, null)
        if (r.size < SESSIONS) return ItemCheck(item, false, null)
        // Sve radne serije do gornje granice, ili (kad je RIR upisan) na svim serijama 3 ili vise ponavljanja u rezervi.
        val easy = r.all { s -> s.all { (it.reps ?: 0) >= top } || s.all { (it.rir ?: -1) >= 3 } }
        val kg = r.first().mapNotNull { it.weightKg }.filter { it > 0 }.maxOrNull()
        return ItemCheck(item, easy, kg)
    }

    /** Korak kilaze: 2,5 kg od 25 kg navise, inace 1 kg, najvise 10% trenutne. */
    fun nextKg(kg: Double): Double {
        val step = (if (kg >= 25) 2.5 else 1.0).coerceAtMost(floor(kg * 0.1 * 2) / 2).coerceAtLeast(0.5)
        return kg + step
    }

    /** Planovi koji su dosli na proveru: zavrsenih treninga je bar [EVERY] vise nego pri prosloj proveri. */
    fun due(routines: List<Routine>, workouts: List<Workout>, seen: (String) -> Int): List<Pair<Routine, List<Workout>>> =
        routines.filter { !it.deleted }.sortedBy { it.sortOrder }.mapNotNull { r ->
            val done = workouts.filter { it.routineId == r.id && !it.deleted && it.finishedAt != null }.sortedByDescending { it.startedAt }
            (r to done).takeIf { done.size >= EVERY && done.size - seen(r.id) >= EVERY }
        }

    /** Prvi predlog napretka, ili null. [claude]: Claude je povezan (moze da predlozi tezu vezbu). */
    fun tip(
        routines: List<Routine>, items: List<RoutineExercise>, workouts: List<Workout>, sets: List<WorkoutSet>,
        exercises: Map<String, Exercise>, seen: (String) -> Int, claude: Boolean,
    ): CoachTip? {
        val byWorkout = sets.groupBy { it.workoutId }
        for ((r, done) in due(routines, workouts, seen)) {
            val checks = items.filter { it.routineId == r.id }.sortedBy { it.position }.map { checkItem(it, done, byWorkout) }
            val easy = checks.filter { it.easy }
            if (easy.isEmpty()) continue
            val name = { c: ItemCheck -> exercises[c.item.exerciseId]?.name ?: "?" }
            val noWeight = easy.filter { it.lastKg == null }
            if (claude && (easy.size >= 2 || noWeight.isNotEmpty())) {
                return CoachTip("prog_easy:${r.id}", tr("${r.name} ti ide lako", "${r.name} is easy for you now"),
                    tr("Poslednja 2 puta si uradio sva ponavljanja na ${easy.size} od ${checks.size} vežbi. Vreme je za teži plan.",
                        "The last 2 times you did every rep on ${easy.size} of ${checks.size} exercises. Time for a harder plan."),
                    WHY, SOURCE, easy.joinToString(", ") { name(it) })
            }
            easy.firstOrNull { it.lastKg != null }?.let { c ->
                val kg = c.lastKg!!; val next = nextKg(kg)
                return CoachTip("prog_kg:${c.item.id}:$next", tr("${r.name}: dodaj ${fmt(next - kg)} kg", "${r.name}: add ${fmt(next - kg)} kg"),
                    tr("Na vežbi ${name(c)} si 2 puta zaredom uradio sva ponavljanja sa ${fmt(kg)} kg. Sledeći put kreni sa ${fmt(next)} kg.",
                        "On ${name(c)} you did every rep with ${fmt(kg)} kg 2 times in a row. Next time start with ${fmt(next)} kg."),
                    WHY, SOURCE, "${name(c)}: ${fmt(kg)} kg")
            }
            noWeight.firstOrNull()?.let { c ->
                val a = ((c.item.repsMin ?: 8) + 2).coerceAtMost(30); val b = ((c.item.repsMax ?: a) + 2).coerceIn(a, 30)
                if (b == c.item.repsMax) return@let
                return CoachTip("prog_reps:${c.item.id}:$a:$b", tr("${r.name}: više ponavljanja", "${r.name}: more reps"),
                    tr("Na vežbi ${name(c)} si 2 puta zaredom uradio sva ponavljanja. Pređi na $a do $b ponavljanja.",
                        "On ${name(c)} you did every rep 2 times in a row. Move to $a to $b reps."),
                    WHY, SOURCE, name(c))
            }
        }
        return null
    }

    private fun fmt(kg: Double): String {
        val v = (kg * 100).roundToInt() / 100.0
        val s = if (v == floor(v)) v.toInt().toString() else v.toString()
        return if (com.vukos.trening.i18n.Lang.en) s else s.replace('.', ',')
    }

    private val WHY get() = tr(
        "Mišić raste i jača kad mu postepeno daješ više posla. Kad 2 puta zaredom uradiš sva ponavljanja, težina je postala laka, pa je vreme za sledeći korak: veća kilaža, više ponavljanja ili teža vežba.",
        "Muscles grow and get stronger when you give them a little more work over time. When you do every rep 2 times in a row, the load has become easy, so it is time for the next step: more weight, more reps or a harder exercise.")
    private const val SOURCE = "Plotkin i sar. 2022, PeerJ; Schoenfeld i sar. 2021, International Journal of Strength and Conditioning"
}

/** Kada je koji plan poslednji put proveren (broj zavrsenih treninga tog plana pri proveri). */
object ProgressStore {
    private val prefs get() = TreningApp.instance.getSharedPreferences("progress", Context.MODE_PRIVATE)

    fun seen(planId: String) = prefs.getInt("seen_$planId", 0)

    /** "Kasnije", "Pojačaj" ili primenjen predlog: sledeca provera posle jos [Progression.EVERY] treninga. */
    suspend fun markSeen(planId: String) {
        val n = TreningApp.instance.db.workouts().observeFinished().first().count { it.routineId == planId && !it.deleted }
        prefs.edit().putInt("seen_$planId", n).apply()
        CoachStore.clearCache()
        version++
    }

    var version by mutableIntStateOf(0)

    /** Plan kome pripada predlog. */
    suspend fun planOf(tipId: String): String? = when {
        tipId.startsWith("prog_easy:") -> tipId.substringAfter(":")
        else -> TreningApp.instance.db.routines().getExercise(tipId.split(":")[1])?.routineId
    }

    /** "Dodaj u plan": nova kilaza ili ponavljanja na stavci plana. */
    suspend fun apply(tipId: String) {
        val p = tipId.split(":")
        val dao = TreningApp.instance.db.routines()
        val item = dao.getExercise(p[1]) ?: return
        val changed = when (p[0]) {
            "prog_kg" -> item.copy(targetKg = p[2].toDoubleOrNull() ?: return)
            "prog_reps" -> item.copy(repsMin = p[2].toIntOrNull() ?: return, repsMax = p[3].toIntOrNull() ?: return)
            else -> return
        }
        dao.upsertExercises(listOf(changed))
        markSeen(item.routineId)
    }

}
