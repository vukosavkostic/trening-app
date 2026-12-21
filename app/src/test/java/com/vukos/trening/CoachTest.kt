package com.vukos.trening

import com.vukos.trening.data.Coach
import com.vukos.trening.data.Exercise
import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.SetType
import com.vukos.trening.data.Workout
import com.vukos.trening.data.WorkoutMath
import com.vukos.trening.data.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoachTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 21)
    private val bench = Exercise(id = "bench", name = "Bench Press", primaryMuscle = "chest", secondaryMuscles = "shoulders, triceps")
    private val curl = Exercise(id = "curl", name = "Curl", primaryMuscle = "biceps")
    private val squat = Exercise(id = "squat", name = "Squat", primaryMuscle = "quadriceps", secondaryMuscles = "glutes, hamstrings")
    private val row = Exercise(id = "row", name = "Row", primaryMuscle = "middle back", secondaryMuscles = "biceps")
    private val exercises = listOf(bench, curl, squat, row).associateBy { it.id }

    private fun at(d: LocalDate, hour: Int = 12) = d.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private fun workout(id: String, d: LocalDate, hour: Int = 12) = Workout(id = id, name = id, startedAt = at(d, hour), finishedAt = at(d, hour) + 3_600_000)
    private fun set(w: String, ex: String, i: Int, kg: Double, reps: Int, rest: Int? = null, type: String = SetType.NORMAL, pos: Int = 0) =
        WorkoutSet(workoutId = w, exerciseId = ex, exercisePosition = pos, setIndex = i, weightKg = kg, reps = reps, done = true, restSec = rest, setType = type)

    private fun tips(
        workouts: List<Workout>, sets: List<WorkoutSet>, focus: String? = null,
        targets: Map<String, RoutineExercise> = emptyMap(), weights: Map<LocalDate, Double> = emptyMap(),
        protein: Map<LocalDate, Int> = emptyMap(),
    ) = Coach.tips(Coach.Input(workouts, sets, exercises, targets, focus, today, 3, weights, protein, zone))

    @Test fun restBeforeUsesLastCheckedSetMinusSetDuration() {
        val prev = WorkoutSet(workoutId = "w", exerciseId = "e", exercisePosition = 0, setIndex = 1, done = true, doneAt = 1_000_000L)
        // 150 s izmedju kvacica, 10 ponavljanja ~30 s -> pauza 120 s
        assertEquals(120, WorkoutMath.restBefore(listOf(prev), 10, 1_000_000L + 150_000))
        // prvi set: nema pauze
        assertNull(WorkoutMath.restBefore(emptyList(), 10, 5_000L))
        // predugo (pauza u treningu) -> nepoznato
        assertNull(WorkoutMath.restBefore(listOf(prev), 10, 1_000_000L + 20 * 60_000))
        // neoznacen set se ne racuna
        assertNull(WorkoutMath.restBefore(listOf(prev.copy(done = false)), 10, 1_000_000L + 60_000))
    }

    @Test fun shortRestWithRepDropSuggestsLongerRest() {
        val w = workout("w", today)
        val s = listOf(set("w", "bench", 1, 80.0, 10), set("w", "bench", 2, 80.0, 8, 55), set("w", "bench", 3, 80.0, 6, 60))
        val t = tips(listOf(w), s, focus = "w")
        assertTrue(t.any { it.id == "rest:bench" })
    }

    @Test fun normalRestNoRestTip() {
        val w = workout("w", today)
        val s = listOf(set("w", "bench", 1, 80.0, 10), set("w", "bench", 2, 80.0, 9, 150), set("w", "bench", 3, 80.0, 9, 160))
        assertFalse(tips(listOf(w), s, focus = "w").any { it.kind == Coach.Kind.REST })
    }

    @Test fun progressionTipWhenTopOfRangeHit() {
        val w = workout("w", today)
        val s = (1..3).map { set("w", "bench", it, 80.0, 12, 150) }
        val target = RoutineExercise(routineId = "r", exerciseId = "bench", position = 0, repsMin = 8, repsMax = 12)
        val t = tips(listOf(w), s, focus = "w", targets = mapOf("bench" to target))
        val p = t.first { it.id == "progress:bench" }
        assertTrue(p.title.contains("82,5") || p.title.contains("82.5"))
    }

    @Test fun fractionalSetsCountSecondaryAsHalf() {
        val s = listOf(set("w", "bench", 1, 80.0, 10), set("w", "bench", 2, 80.0, 10), set("w", "row", 1, 60.0, 10))
        val f = Coach.fractionalSets(s, exercises)
        assertEquals(2.0, f[Coach.Group.CHEST]!!, 1e-9)
        assertEquals(1.0, f[Coach.Group.TRICEPS]!!, 1e-9)
        assertEquals(1.0, f[Coach.Group.BACK]!!, 1e-9)
        assertEquals(0.5, f[Coach.Group.BICEPS]!!, 1e-9)
    }

    @Test fun warmupsNotCounted() {
        val s = listOf(set("w", "bench", 1, 40.0, 10, type = SetType.WARMUP), set("w", "bench", 2, 80.0, 10))
        assertEquals(1.0, Coach.fractionalSets(s, exercises)[Coach.Group.CHEST]!!, 1e-9)
    }

    @Test fun lowWeeklyVolumeFlagsMissingMajorGroups() {
        // 3 nedelje istorije, ove nedelje samo grudi
        val old = workout("old", today.minusDays(20))
        val w = workout("w", today.minusDays(1))
        val s = listOf(set("old", "squat", 1, 100.0, 5)) + (1..10).map { set("w", "bench", it, 80.0, 10) }
        val t = tips(listOf(old, w), s)
        val low = t.first { it.id == "volume:low" }
        assertTrue(low.title.contains("kvadriceps", ignoreCase = true))
        assertFalse(low.title.contains("grudi", ignoreCase = true))
    }

    @Test fun noVolumeTipsWithoutTwoWeeksHistory() {
        val w = workout("w", today.minusDays(1))
        assertFalse(tips(listOf(w), listOf(set("w", "bench", 1, 80.0, 10))).any { it.kind == Coach.Kind.VOLUME })
    }

    @Test fun sessionVolumeCap() {
        val w = workout("w", today)
        val s = (1..13).map { set("w", "bench", it, 60.0, 10, 120) }
        assertTrue(tips(listOf(w), s, focus = "w").any { it.id == "session:CHEST" })
    }

    @Test fun plateauAfterThreeSessionsWithoutProgress() {
        val days = listOf(28L, 21L, 14L, 7L, 0L)
        val ws = days.mapIndexed { i, d -> workout("w$i", today.minusDays(d)) }
        val s = ws.mapIndexed { i, w -> set(w.id, "bench", 1, if (i == 1) 85.0 else 80.0, 8, 150) }
        assertTrue(tips(ws, s, focus = "w4").any { it.id == "plateau:bench" })
        // stalni napredak: bez platoa
        val up = ws.mapIndexed { i, w -> set(w.id, "bench", 1, 80.0 + i * 2.5, 8, 150) }
        assertFalse(tips(ws, up, focus = "w4").any { it.id == "plateau:bench" })
    }

    @Test fun fatigueOnSeveralLiftsSuggestsDeload() {
        val days = listOf(24L, 17L, 10L, 2L)
        val ws = days.mapIndexed { i, d -> workout("w$i", today.minusDays(d)) }
        val s = ws.flatMapIndexed { i, w ->
            val kg = if (i == 3) 70.0 else 80.0
            listOf("bench", "squat", "row").map { set(w.id, it, 1, kg, 8) }
        }
        assertTrue(tips(ws, s).any { it.id == "deload:fatigue" })
    }

    @Test fun recoveryWarningWithin48h() {
        val a = workout("a", today.minusDays(1))
        val b = workout("b", today)
        val s = (1..6).map { set("a", "bench", it, 80.0, 8) } + (1..4).map { set("b", "bench", it, 80.0, 8, 150) }
        assertTrue(tips(listOf(a, b), s, focus = "b").any { it.id == "recovery" })
    }

    @Test fun lowProteinTip() {
        val w = workout("w", today)
        val protein = (0..3).associate { today.minusDays(it.toLong()) to 90 }
        val t = tips(listOf(w), listOf(set("w", "bench", 1, 80.0, 8)), weights = mapOf(today to 80.0), protein = protein)
        assertTrue(t.any { it.id == "protein" })
        val ok = (0..3).associate { today.minusDays(it.toLong()) to 140 }
        assertFalse(tips(listOf(w), listOf(set("w", "bench", 1, 80.0, 8)), weights = mapOf(today to 80.0), protein = ok).any { it.id == "protein" })
    }

    @Test fun fastWeightLossTip() {
        val weights = (0..20).associate { d -> today.minusDays(d.toLong()) to (if (d <= 6) 78.0 else 81.0) }
        assertTrue(tips(emptyList(), emptyList(), weights = weights).any { it.id == "weightloss" })
    }

    @Test fun returnAfterLongBreak() {
        val a = workout("a", today.minusDays(30))
        val b = workout("b", today)
        val s = listOf(set("a", "bench", 1, 80.0, 8), set("b", "bench", 1, 70.0, 8))
        assertTrue(tips(listOf(a, b), s, focus = "b").any { it.id == "return" })
    }

    @Test fun nudgeWhenNoTrainingForAWeek() {
        val a = workout("a", today.minusDays(9))
        assertEquals("nudge", tips(listOf(a), listOf(set("a", "bench", 1, 80.0, 8))).first().id)
    }

    @Test fun repDropAndMedian() {
        assertEquals(0.4, Coach.repDrop(listOf(set("w", "e", 1, 80.0, 10), set("w", "e", 2, 80.0, 6)))!!, 1e-9)
        assertNull(Coach.repDrop(listOf(set("w", "e", 1, 80.0, 10))))
        assertEquals(90, Coach.median(listOf(60, 90, 120)))
        assertEquals(105, Coach.median(listOf(60, 90, 120, 150)))
        assertTrue(Coach.isCompound(bench))
        assertFalse(Coach.isCompound(curl))
    }
}
