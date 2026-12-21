package com.vukos.trening

import com.vukos.trening.data.BodyEntry
import com.vukos.trening.data.Coach
import com.vukos.trening.data.Exercise
import com.vukos.trening.data.FoodEntry
import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.SetType
import com.vukos.trening.data.Workout
import com.vukos.trening.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CoachTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 21)
    private val bench = Exercise(id = "bench", name = "Bench press", primaryMuscle = "chest", secondaryMuscles = "triceps,shoulders", equipment = "barbell")
    private val curl = Exercise(id = "curl", name = "Curl", primaryMuscle = "biceps", equipment = "dumbbell")
    private val ex = mapOf(bench.id to bench, curl.id to curl)

    private fun at(d: LocalDate) = d.atTime(18, 0).toInstant(zone).toEpochMilli()
    private fun w(id: String, d: LocalDate) = Workout(id = id, name = "x", startedAt = at(d), finishedAt = at(d) + 3_600_000)
    private fun s(wid: String, exId: String, n: Int, kg: Double = 60.0, reps: Int = 10, type: String = SetType.NORMAL, rest: Int? = null) =
        (1..n).map { WorkoutSet(workoutId = wid, exerciseId = exId, exercisePosition = 0, setIndex = it, weightKg = kg, reps = reps, done = true, setType = type, restSec = rest) }

    private fun weekly(ws: List<Workout>, sets: List<WorkoutSet>, body: List<BodyEntry> = emptyList(), food: List<FoodEntry> = emptyList()) =
        Coach.weekly(today, ws, sets, ex, body, food, zone)

    @Test fun restFromGap() {
        assertNull(Coach.restFromGap(10))
        assertEquals(90, Coach.restFromGap(120))
        assertNull(Coach.restFromGap(20 * 60))
    }

    @Test fun lowVolumeWhenUnderTen() {
        val ws = listOf(w("a", today.minusDays(10)), w("b", today.minusDays(2)))
        val tips = weekly(ws, s("a", "bench", 4) + s("b", "bench", 4))
        assertTrue(tips.any { it.id == "volume_low" && "grudi 4" in it.text })
    }

    @Test fun noVolumeTipsWithoutAWeekOfHistory() {
        val ws = listOf(w("b", today.minusDays(2)))
        assertTrue(weekly(ws, s("b", "bench", 4)).none { it.id.startsWith("volume") || it.id == "frequency" })
    }

    @Test fun frequencyWhenMuscleTrainedOnOneDay() {
        val ws = listOf(w("a", today.minusDays(10)), w("b", today.minusDays(2)))
        assertTrue(weekly(ws, s("a", "bench", 4) + s("b", "bench", 8)).any { it.id == "frequency" })
        val two = listOf(w("a", today.minusDays(10)), w("b", today.minusDays(2)), w("c", today.minusDays(5)))
        assertTrue(weekly(two, s("a", "bench", 4) + s("b", "bench", 5) + s("c", "bench", 5)).none { it.id == "frequency" })
    }

    @Test fun daysOff() {
        val ws = listOf(w("a", today.minusDays(30)), w("b", today.minusDays(25)), w("c", today.minusDays(8)))
        assertEquals("Vreme je za trening", weekly(ws, emptyList()).first { it.id == "days_off" }.title)
        val long = listOf(w("a", today.minusDays(40)), w("b", today.minusDays(35)), w("c", today.minusDays(22)))
        assertEquals("Vrati se postepeno", weekly(long, emptyList()).first { it.id == "days_off" }.title)
    }

    @Test fun proteinBelowTarget() {
        val body = listOf(BodyEntry(epochDay = today.toEpochDay(), weightKg = 80.0))
        val food = (0..3).map { FoodEntry(epochDay = today.minusDays(it.toLong()).toEpochDay(), meal = "Ručak", text = "x", proteinG = 100) }
        val tip = weekly(emptyList(), emptyList(), body, food).first { it.id == "protein" }
        assertTrue("130 g" in tip.text)
        val enough = food.map { it.copy(proteinG = 140) }
        assertTrue(weekly(emptyList(), emptyList(), body, enough).none { it.id == "protein" })
    }

    @Test fun fastWeightLoss() {
        val body = listOf(0, 7, 14, 21).map { BodyEntry(epochDay = today.minusDays(21L - it).toEpochDay(), weightKg = 90.0 - it / 7 * 1.2) }
        assertTrue(weekly(emptyList(), emptyList(), body).any { it.id == "weight_loss" })
        val slow = listOf(0, 7, 14, 21).map { BodyEntry(epochDay = today.minusDays(21L - it).toEpochDay(), weightKg = 90.0 - it / 7 * 0.4) }
        assertTrue(weekly(emptyList(), emptyList(), slow).none { it.id.startsWith("weight") })
    }

    @Test fun tooManyFailureSets() {
        val ws = listOf(w("b", today.minusDays(1)))
        assertTrue(weekly(ws, s("b", "curl", 6, type = SetType.FAILURE) + s("b", "bench", 4)).any { it.id == "failure" })
    }

    @Test fun progressionAfterTopOfRange() {
        val cur = w("now", today)
        val target = RoutineExercise(routineId = "r", exerciseId = "bench", position = 0, repsMin = 8, repsMax = 10)
        val tips = Coach.nextTime(cur, s("now", "bench", 3, reps = 10), ex, mapOf("bench" to target), emptyList(), emptyList())
        assertTrue("62,5 kg" in tips.single().text)
    }

    @Test fun shortRestOnHeavyLift() {
        val cur = w("now", today)
        val tips = Coach.nextTime(cur, s("now", "bench", 3, reps = 8, rest = 60), ex, emptyMap(), emptyList(), emptyList())
        assertEquals("rest_bench", tips.single().id)
        assertTrue(Coach.nextTime(cur, s("now", "bench", 3, reps = 8, rest = 150), ex, emptyMap(), emptyList(), emptyList()).isEmpty())
    }

    @Test fun plateauAfterThreeFlatSessions() {
        val past = (4 downTo 1).map { w("p$it", today.minusDays(it * 3L)) }
        val sets = past.flatMap { s(it.id, "bench", 3, reps = 8) }
        val cur = w("now", today)
        val tips = Coach.nextTime(cur, s("now", "bench", 3, reps = 8), ex, emptyMap(), past, sets)
        assertEquals("plateau_bench", tips.single().id)
    }

    @Test fun countText() {
        assertEquals("1 savet", Coach.countText(1))
        assertEquals("3 saveta", Coach.countText(3))
        assertEquals("11 saveta", Coach.countText(11))
    }
}
