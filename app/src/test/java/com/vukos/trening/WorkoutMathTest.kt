package com.vukos.trening

import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.WorkoutMath
import com.vukos.trening.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutMathTest {
    private fun s(i: Int, kg: Double?, reps: Int?, done: Boolean = true) =
        WorkoutSet(workoutId = "w", exerciseId = "e", exercisePosition = 0, setIndex = i, weightKg = kg, reps = reps, done = done)

    @Test fun volumeCountsEnteredSetsWithOrWithoutCheck() {
        val sets = listOf(
            s(1, 60.0, 10), s(2, 60.0, 8),
            s(3, 70.0, 5, done = false),        // upisano bez kvacice -> racuna se
            s(4, null, 12),                     // bez kilaze (npr. zgibovi)
            s(5, 80.0, null, done = false),     // samo kilaza, bez ponavljanja -> ne racuna se
        )
        assertEquals(1430.0, WorkoutMath.volume(sets), 1e-9)
        assertEquals(4, WorkoutMath.doneCount(sets))
    }

    @Test fun moveSetRenumbersWithinExercise() {
        val g = listOf(s(1, 50.0, 12), s(2, 50.0, 12), s(3, 50.0, 11), s(4, 30.0, 12))
        // zagrevanje sa kraja na pocetak
        val moved = WorkoutMath.moveSet(g, g[3].id, 0)
        assertEquals(listOf(g[3].id to 1, g[0].id to 2, g[1].id to 3, g[2].id to 4), moved.map { it.id to it.setIndex })
        // prvi na kraj (indeks van opsega = poslednje mesto)
        val m = WorkoutMath.moveSet(g, g[0].id, 9).associate { it.id to it.setIndex }
        assertEquals(listOf(4, 1, 2, 3), g.map { m[it.id] ?: it.setIndex })
        assertEquals(emptyList<WorkoutSet>(), WorkoutMath.moveSet(g, g[1].id, 1))
    }

    @Test fun hintPrefersSameSetFromLastTime() {
        val prev = listOf(s(1, 60.0, 10), s(2, 62.5, 8))
        assertEquals(62.5 to 8, WorkoutMath.hint(2, prev, null))
        assertEquals(62.5 to 8, WorkoutMath.hint(4, prev, null))   // vise setova nego proslog puta
    }

    @Test fun hintFallsBackToRoutineTarget() {
        val t = RoutineExercise(routineId = "r", exerciseId = "e", position = 0, targetSets = 3, repsMin = 8, repsMax = 12, targetKg = 20.0)
        assertEquals(20.0 to 12, WorkoutMath.hint(1, emptyList(), t))
        assertEquals(null to null, WorkoutMath.hint(1, emptyList(), null))
    }

    @Test fun hintCarriesEarlierSetOfThisWorkout() {
        val t = RoutineExercise(routineId = "r", exerciseId = "e", position = 0, targetSets = 3, repsMin = 8, repsMax = 12)
        val now = listOf(s(1, 60.0, 12), s(2, null, null, done = false))
        assertEquals(60.0 to 12, WorkoutMath.hint(2, emptyList(), t, current = now))   // kg iz seta 1, ponavljanja iz plana
        assertEquals(60.0 to 12, WorkoutMath.hint(2, emptyList(), null, current = now))
        assertEquals(null to null, WorkoutMath.hint(1, emptyList(), null, current = now)) // set 1 nema prethodni
        // prosli trening ima prednost
        assertEquals(50.0 to 10, WorkoutMath.hint(2, listOf(s(2, 50.0, 10)), null, current = now))
    }

    @Test fun formatting() {
        assertEquals("62.5", WorkoutMath.fmtKg(62.5))
        assertEquals("60", WorkoutMath.fmtKg(60.0))
        assertEquals("", WorkoutMath.fmtKg(null))
        assertEquals(22.5, WorkoutMath.parseKg("22,5")!!, 1e-9)
        assertNull(WorkoutMath.parseKg("abc"))
        assertEquals("1h 5min", WorkoutMath.duration(0, 65 * 60_000))
        assertEquals("45min", WorkoutMath.duration(0, 45 * 60_000))
    }
}
