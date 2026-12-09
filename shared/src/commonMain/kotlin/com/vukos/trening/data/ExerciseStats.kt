package com.vukos.trening.data

import com.vukos.trening.i18n.tr

import com.vukos.trening.time.LocalDate
import com.vukos.trening.time.ZoneId

/** Metrike za grafikon napretka na vezbi (kao u Hevy-ju). */
enum class ExerciseMetric(private val sr: String, private val en: String, val unit: String) {
    HEAVIEST("Najveća težina", "Heaviest weight", "kg"),
    ONE_RM("Procenjeni 1RM", "Estimated 1RM", "kg"),
    BEST_SET_VOLUME("Najbolji set", "Best set", "kg"),
    SESSION_VOLUME("Volumen treninga", "Session volume", "kg"),
    TOTAL_REPS("Ukupno ponavljanja", "Total reps", "");

    val label: String get() = tr(sr, en)
}

/** Jedan trening na kome je radjena vezba. */
data class ExerciseSession(
    val workoutId: String,
    val date: LocalDate,
    val sets: List<WorkoutSet>,
) {
    val heaviest get() = sets.maxOfOrNull { it.weightKg ?: 0.0 } ?: 0.0
    val oneRm get() = sets.maxOfOrNull { ExerciseStats.epley(it.weightKg ?: 0.0, it.reps ?: 0) } ?: 0.0
    val bestSetVolume get() = sets.maxOfOrNull { (it.weightKg ?: 0.0) * (it.reps ?: 0) } ?: 0.0
    val volume get() = sets.sumOf { (it.weightKg ?: 0.0) * (it.reps ?: 0) }
    val reps get() = sets.sumOf { it.reps ?: 0 }

    fun value(m: ExerciseMetric): Double = when (m) {
        ExerciseMetric.HEAVIEST -> heaviest
        ExerciseMetric.ONE_RM -> oneRm
        ExerciseMetric.BEST_SET_VOLUME -> bestSetVolume
        ExerciseMetric.SESSION_VOLUME -> volume
        ExerciseMetric.TOTAL_REPS -> reps.toDouble()
    }
}

data class ExerciseRecords(
    val heaviest: WorkoutSet?,
    val bestOneRm: Double,
    val bestSet: WorkoutSet?,
    val mostReps: WorkoutSet?,
    val sessions: Int,
)

object ExerciseStats {
    /** Epley: 1RM = kg * (1 + ponavljanja / 30); za 1 ponavljanje = kg. */
    fun epley(kg: Double, reps: Int): Double = when {
        reps <= 0 || kg <= 0 -> 0.0
        reps == 1 -> kg
        else -> kg * (1 + reps / 30.0)
    }

    /** Sesije za vezbu (najstarija prva), samo zavrseni treninzi i uradjeni setovi. */
    fun sessions(
        exerciseId: String,
        workouts: List<Workout>,
        doneSets: List<WorkoutSet>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ExerciseSession> {
        val byId = workouts.filter { it.finishedAt != null && !it.deleted }.associateBy { it.id }
        return doneSets.filter { it.exerciseId == exerciseId && it.done && !it.deleted && it.setType != SetType.WARMUP && it.workoutId in byId }
            .groupBy { it.workoutId }
            .map { (wid, sets) -> ExerciseSession(wid, JournalStats.dateOf(byId.getValue(wid), zone), sets.sortedBy { it.setIndex }) }
            .sortedBy { byId.getValue(it.workoutId).startedAt }
    }

    fun records(sessions: List<ExerciseSession>): ExerciseRecords {
        val all = sessions.flatMap { it.sets }
        return ExerciseRecords(
            heaviest = all.maxByOrNull { it.weightKg ?: 0.0 },
            bestOneRm = all.maxOfOrNull { epley(it.weightKg ?: 0.0, it.reps ?: 0) } ?: 0.0,
            bestSet = all.maxByOrNull { (it.weightKg ?: 0.0) * (it.reps ?: 0) },
            mostReps = all.maxByOrNull { it.reps ?: 0 },
            sessions = sessions.size,
        )
    }

    /**
     * Novi licni rekordi postignuti na treningu [workoutId] (u odnosu na sve ranije treninge).
     * Prvi put radjena vezba se ne racuna kao rekord.
     */
    fun newRecords(workoutId: String, workouts: List<Workout>, doneSets: List<WorkoutSet>): List<PrHit> {
        val w = workouts.firstOrNull { it.id == workoutId } ?: return emptyList()
        val earlier = workouts.filter { it.startedAt < w.startedAt }
        val exerciseIds = doneSets.filter { it.workoutId == workoutId }.map { it.exerciseId }.distinct()
        return exerciseIds.flatMap { exId ->
            val now = sessions(exId, listOf(w), doneSets).firstOrNull() ?: return@flatMap emptyList()
            val before = sessions(exId, earlier, doneSets)
            if (before.isEmpty()) return@flatMap emptyList()
            buildList {
                val heavy = before.maxOf { it.heaviest }
                if (now.heaviest > heavy + 1e-9) add(PrHit(exId, ExerciseMetric.HEAVIEST.label, now.heaviest, heavy))
                val orm = before.maxOf { it.oneRm }
                if (now.oneRm > orm + 1e-9) add(PrHit(exId, ExerciseMetric.ONE_RM.label, now.oneRm, orm))
                val bs = before.maxOf { it.bestSetVolume }
                if (now.bestSetVolume > bs + 1e-9) add(PrHit(exId, ExerciseMetric.BEST_SET_VOLUME.label, now.bestSetVolume, bs))
            }
        }
    }
}

data class PrHit(val exerciseId: String, val kind: String, val value: Double, val previous: Double)
