package com.vukos.trening.data

/**
 * Zamena vezbe tokom treninga: vezbe za isti glavni misic, bez onih koje smetaju i onih koje su
 * vec u treningu. Prvo vezbe koje je korisnik vec radio, pa popularne, pa ostale.
 * Cist Kotlin (testira se bez Androida).
 */
object ExerciseSwap {
    data class Option(val exercise: Exercise, val reason: String)

    fun candidates(
        current: Exercise,
        all: List<Exercise>,
        timesDone: Map<String, Int>,
        avoid: Set<String>,
        inWorkout: Set<String>,
        limit: Int = 12,
    ): List<Exercise> = all.asSequence()
        .filter { !it.deleted && it.id != current.id && it.id !in avoid && it.id !in inWorkout }
        .filter { it.primaryMuscle == current.primaryMuscle && it.category == current.category }
        .sortedWith(compareBy<Exercise>(
            { -(timesDone[it.id] ?: 0) },
            { ExerciseSearch.POPULAR_RANK[it.name] ?: Int.MAX_VALUE },
            // isti tip opreme je slicniji pokret
            { if (it.equipment == current.equipment) 0 else 1 },
            { it.name },
        ))
        .take(limit)
        .toList()
}
