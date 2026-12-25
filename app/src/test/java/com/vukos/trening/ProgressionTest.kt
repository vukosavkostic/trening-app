package com.vukos.trening

import com.vukos.trening.data.Exercise
import com.vukos.trening.data.Progression
import com.vukos.trening.data.Routine
import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.Workout
import com.vukos.trening.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {
    private val plan = Routine(id = "p", name = "Push 1")
    private val bench = Exercise(id = "bench", name = "Bench Press", primaryMuscle = "chest", equipment = "barbell")
    private val bug = Exercise(id = "bug", name = "Dead Bug", primaryMuscle = "abdominals", equipment = "body only")
    private val ex = mapOf("bench" to bench, "bug" to bug)
    private val benchItem = RoutineExercise(id = "i1", routineId = "p", exerciseId = "bench", position = 0, targetSets = 3, repsMin = 8, repsMax = 10, targetKg = 70.0)
    private val bugItem = RoutineExercise(id = "i2", routineId = "p", exerciseId = "bug", position = 1, targetSets = 3, repsMin = 10, repsMax = 12)

    private fun sessions(n: Int, benchReps: Int, bugReps: Int): Pair<List<Workout>, List<WorkoutSet>> {
        val ws = (1..n).map { Workout(id = "w$it", routineId = "p", name = "Push 1", startedAt = it * 86_400_000L, finishedAt = it * 86_400_000L + 3_600_000) }
        val sets = ws.flatMap { w -> (1..3).map { WorkoutSet(workoutId = w.id, exerciseId = "bench", exercisePosition = 0, setIndex = it, weightKg = 70.0, reps = benchReps, done = true) } +
            (1..3).map { WorkoutSet(workoutId = w.id, exerciseId = "bug", exercisePosition = 1, setIndex = it, reps = bugReps, done = true) } }
        return ws to sets
    }

    @Test fun notBeforeThreeWorkouts() {
        val (w, s) = sessions(2, 10, 12)
        assertNull(Progression.tip(listOf(plan), listOf(benchItem, bugItem), w, s, ex, { 0 }, claude = true))
    }

    @Test fun easyPlanWithClaude() {
        val (w, s) = sessions(3, 10, 12)
        val t = Progression.tip(listOf(plan), listOf(benchItem, bugItem), w, s, ex, { 0 }, claude = true)!!
        assertEquals("prog_easy:p", t.id)
    }

    @Test fun addKgWithoutClaude() {
        val (w, s) = sessions(3, 10, 8)
        val t = Progression.tip(listOf(plan), listOf(benchItem, bugItem), w, s, ex, { 0 }, claude = false)!!
        assertEquals("prog_kg:i1:72.5", t.id)
    }

    @Test fun repsForBodyweightWithoutClaude() {
        val (w, s) = sessions(3, 8, 12)
        val t = Progression.tip(listOf(plan), listOf(benchItem, bugItem), w, s, ex, { 0 }, claude = false)!!
        assertEquals("prog_reps:i2:12:14", t.id)
    }

    @Test fun keepWhenNotAtTopOfRange() {
        val (w, s) = sessions(3, 9, 10)
        assertNull(Progression.tip(listOf(plan), listOf(benchItem, bugItem), w, s, ex, { 0 }, claude = true))
    }

    @Test fun waitsThreeMoreAfterCheck() {
        val (w, s) = sessions(4, 10, 12)
        assertNull(Progression.tip(listOf(plan), listOf(benchItem, bugItem), w, s, ex, { 3 }, claude = true))
    }

    @Test fun kgStep() {
        assertEquals(72.5, Progression.nextKg(70.0), 0.001)
        assertEquals(13.0, Progression.nextKg(12.0), 0.001)
        assertTrue(Progression.nextKg(6.0) - 6.0 <= 0.6)
    }
}
