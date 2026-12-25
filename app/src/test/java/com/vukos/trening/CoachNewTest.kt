package com.vukos.trening

import com.vukos.trening.data.Coach
import com.vukos.trening.data.CoachAi
import com.vukos.trening.data.Exercise
import com.vukos.trening.data.ExerciseRest
import com.vukos.trening.data.ExerciseSwap
import com.vukos.trening.data.Readiness
import com.vukos.trening.data.Routine
import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.Workout
import com.vukos.trening.data.WorkoutMath
import com.vukos.trening.data.WorkoutSet
import com.vukos.trening.reminders.CoachNotify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CoachNewTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 23)
    private val bench = Exercise(id = "bench", name = "Barbell Bench Press - Medium Grip", primaryMuscle = "chest", equipment = "barbell")
    private val dbPress = Exercise(id = "db", name = "Dumbbell Bench Press", primaryMuscle = "chest", equipment = "dumbbell")
    private val fly = Exercise(id = "fly", name = "Dumbbell Flyes", primaryMuscle = "chest", equipment = "dumbbell")
    private val machine = Exercise(id = "machine", name = "Machine Chest Press", primaryMuscle = "chest", equipment = "machine")
    private val row = Exercise(id = "row", name = "Bent Over Barbell Row", primaryMuscle = "middle back", equipment = "barbell")
    private val curl = Exercise(id = "curl", name = "Barbell Curl", primaryMuscle = "biceps", equipment = "barbell")
    private val squat = Exercise(id = "squat", name = "Barbell Squat", primaryMuscle = "quadriceps", equipment = "barbell")
    private val all = listOf(bench, dbPress, fly, machine, row, curl, squat)
    private val ex = all.associateBy { it.id }

    private fun at(d: LocalDate) = d.atTime(18, 0).toInstant(zone).toEpochMilli()

    @Test fun swapSameMuscleDoneFirstWithoutAvoided() {
        val c = ExerciseSwap.candidates(bench, all, timesDone = mapOf("machine" to 3), avoid = setOf("fly"), inWorkout = setOf("bench"))
        assertEquals(listOf("machine", "db"), c.map { it.id })
    }

    @Test fun swapPopularBeforeOthers() {
        val c = ExerciseSwap.candidates(bench, all, emptyMap(), emptySet(), emptySet())
        // Dumbbell Bench Press i Dumbbell Flyes su na listi popularnih, masina nije.
        assertEquals(listOf("db", "fly", "machine"), c.map { it.id })
    }

    @Test fun parseSwapKeepsOnlyCandidates() {
        val out = CoachAi.parseSwap("""{"options":[{"exercise_id":"x","reason":"a"},{"exercise_id":"db","reason":"Lakše za rame → bolje"},{"exercise_id":"db","reason":"b"}]}""", setOf("db", "machine"))
        assertEquals(1, out.size)
        assertEquals("db", out[0].first)
        assertFalse(out[0].second.contains("→"))
        assertTrue(CoachAi.parseSwap("not json", setOf("db")).isEmpty())
    }

    @Test fun restTable() {
        assertEquals(120, ExerciseRest.table(bench))
        assertEquals(120, ExerciseRest.table(squat))
        assertEquals(90, ExerciseRest.table(machine))
        assertEquals(60, ExerciseRest.table(curl))
        assertNull(ExerciseRest.table(bench.copy(isCustom = true)))
        assertNull(ExerciseRest.table(bench.copy(category = "stretching")))
    }

    @Test fun parseRestInRange() {
        assertEquals(150, CoachAi.parseRest("""{"rest_seconds":150}"""))
        assertNull(CoachAi.parseRest("""{"rest_seconds":10}"""))
        assertNull(CoachAi.parseRest("oops"))
    }

    @Test fun readinessLow() {
        assertTrue(Readiness(today, "w", 0, 2, 0).low)
        assertTrue(Readiness(today, "w", 2, 2, 2).low)
        assertFalse(Readiness(today, "w", 1, 1, 1).low)
        assertEquals(0, Readiness.sleepFromMinutes(330))
        assertEquals(1, Readiness.sleepFromMinutes(400))
        assertEquals(2, Readiness.sleepFromMinutes(480))
        assertEquals(95.0, Readiness.lighter(100.0), 0.0)
        assertEquals(57.0, Readiness.lighter(60.0), 0.0)
    }

    @Test fun readinessDropping() {
        val list = listOf(Readiness(today.minusDays(1), "a", 0, 1, 1), Readiness(today.minusDays(3), "b", 1, 0, 1), Readiness(today.minusDays(5), "c", 2, 2, 0))
        assertTrue(Readiness.dropping(list, today))
        assertFalse(Readiness.dropping(list.take(2), today))
    }

    @Test fun easyNeedsRirOnAllSets() {
        val t = RoutineExercise(routineId = "r", exerciseId = "bench", position = 0, repsMin = 8, repsMax = 12)
        fun s(rir: Int?) = WorkoutSet(workoutId = "w", exerciseId = "bench", exercisePosition = 0, setIndex = 1, weightKg = 60.0, reps = 9, done = true, rir = rir)
        assertTrue(WorkoutMath.easy(listOf(s(3), s(3)), t))
        assertFalse(WorkoutMath.easy(listOf(s(3), s(1)), t))
        assertFalse(WorkoutMath.easy(listOf(s(null)), t))
    }

    @Test fun daysOffFromFive() {
        assertNull(CoachNotify.daysOff(today, today.minusDays(4)))
        assertEquals(5, CoachNotify.daysOff(today, today.minusDays(5)))
        assertNull(CoachNotify.daysOff(today, null))
    }

    // Push / Pull / Legs; juce je radjen Pull, a po redu je opet Pull (npr. posle Push treninga pre 3 dana pa Pull bez plana).
    private val push = Routine(id = "push", name = "Push", sortOrder = 0)
    private val pull = Routine(id = "pull", name = "Pull", sortOrder = 1)
    private val legs = Routine(id = "legs", name = "Legs", sortOrder = 2)
    private val items = listOf(
        RoutineExercise(routineId = "push", exerciseId = "bench", position = 0),
        RoutineExercise(routineId = "pull", exerciseId = "row", position = 0),
        RoutineExercise(routineId = "pull", exerciseId = "curl", position = 1),
        RoutineExercise(routineId = "legs", exerciseId = "squat", position = 0),
    )

    @Test fun todaySuggestsRestedPlan() {
        val ws = listOf(
            Workout(id = "a", name = "Push", routineId = "push", startedAt = at(today.minusDays(3)), finishedAt = at(today.minusDays(3)) + 1),
            Workout(id = "b", name = "Free", startedAt = at(today.minusDays(1)), finishedAt = at(today.minusDays(1)) + 1),
        )
        val sets = (1..4).map { WorkoutSet(workoutId = "b", exerciseId = "row", exercisePosition = 0, setIndex = it, weightKg = 60.0, reps = 10, done = true) } +
            (1..3).map { WorkoutSet(workoutId = "b", exerciseId = "curl", exercisePosition = 1, setIndex = it, weightKg = 30.0, reps = 10, done = true) }
        val tip = Coach.today(today, listOf(push, pull, legs), items, ws, sets, ex, zone)
        assertNotNull(tip)
        assertEquals("today", tip!!.id)
        assertTrue(tip.title.contains("Legs"))
        assertTrue(tip.data.isNotBlank())
    }

    @Test fun todayNothingWhenNextPlanIsRested() {
        val ws = listOf(Workout(id = "a", name = "Push", routineId = "push", startedAt = at(today.minusDays(1)), finishedAt = at(today.minusDays(1)) + 1))
        val sets = (1..4).map { WorkoutSet(workoutId = "a", exerciseId = "bench", exercisePosition = 0, setIndex = it, weightKg = 60.0, reps = 10, done = true) }
        assertNull(Coach.today(today, listOf(push, pull, legs), items, ws, sets, ex, zone))
    }

    private fun bench(wid: String, kg: Double, reps: Int) = (1..3).map {
        WorkoutSet(workoutId = wid, exerciseId = "bench", exercisePosition = 0, setIndex = it, weightKg = kg, reps = reps, done = true)
    }

    @Test fun nearRecordWithinThreePercent() {
        val ws = (1..3).map { i -> Workout(id = "w$i", name = "Push", routineId = "push", startedAt = at(today.minusDays(10L - i * 3)), finishedAt = at(today.minusDays(10L - i * 3)) + 1) }
        val sets = bench("w1", 90.0, 5) + bench("w2", 100.0, 5) + bench("w3", 97.5, 5)
        // Poslednji je Push (w3), pa je po redu Pull; za Push se trazi eksplicitno.
        val tip = Coach.nearRecord(today, listOf(push, pull, legs), items, ws, sets, ex, planId = "push", zone = zone)
        assertNotNull(tip)
        assertTrue(tip!!.text.contains("100 kg × 5"))
        assertNull(Coach.nearRecord(today, listOf(push, pull, legs), items, ws, bench("w1", 90.0, 5) + bench("w2", 100.0, 5) + bench("w3", 90.0, 5), ex, planId = "push", zone = zone))
    }
}
