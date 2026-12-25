package com.vukos.trening

import com.vukos.trening.data.CoachAi
import com.vukos.trening.data.Exercise
import com.vukos.trening.data.Routine
import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.Workout
import com.vukos.trening.data.WorkoutSet
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CoachAiTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 21)
    private val bench = Exercise(id = "bench", name = "Bench press", primaryMuscle = "chest", equipment = "barbell")
    private val ex = mapOf(bench.id to bench)
    private val routine = Routine(id = "r", name = "Push")
    private val item = RoutineExercise(id = "ri", routineId = "r", exerciseId = "bench", position = 0, targetSets = 3, repsMin = 8, repsMax = 12, targetKg = 80.0)

    private fun at(d: LocalDate) = d.atTime(18, 0).toInstant(zone).toEpochMilli()
    private val workouts = (0..5).map { Workout(id = "w$it", routineId = "r", name = "Push", startedAt = at(today.minusDays(it * 7L)), finishedAt = at(today.minusDays(it * 7L)) + 3_600_000) }
    private val sets = workouts.flatMap { w -> (1..3).map { WorkoutSet(workoutId = w.id, exerciseId = "bench", exercisePosition = 0, setIndex = it, weightKg = 80.0, reps = 10, done = true) } }

    private fun summary() = CoachAi.summary(today, workouts, sets, ex, listOf(routine), listOf(item), emptyList(), emptyList(), "muscle", 3, emptyList(), zone = zone)

    @Test fun summaryHasFactsAndPlan() {
        val s = summary()
        assertTrue(s.facts.containsKey("sets_chest"))
        assertTrue(s.facts.containsKey("ex1_best"))
        assertEquals("ri", s.planItems.keys.single())
        assertTrue(s.historyDays >= 35)
        assertTrue("\"routine_exercise_id\":\"ri\"" in s.json)
    }

    @Test fun summaryHasAllDataTheUserShares() {
        val noted = workouts.mapIndexed { i, w -> if (i == 0) w.copy(notes = "Rame boli") else w }
        val rested = sets.map { it.copy(restSec = 120) }
        val body = (0..20).map { com.vukos.trening.data.BodyEntry(epochDay = today.minusDays(it * 30L).toEpochDay(), weightKg = 80.0 + it, notes = if (it == 0) "Jutro" else "") }
        val food = listOf(
            com.vukos.trening.data.FoodEntry(epochDay = today.toEpochDay(), meal = "Ručak", text = "Piletina i pirinač", kcal = 650, proteinG = 45),
            com.vukos.trening.data.FoodEntry(epochDay = today.toEpochDay(), meal = com.vukos.trening.data.Supplements.MEAL, text = "Kreatin 5 g"),
            com.vukos.trening.data.FoodEntry(epochDay = today.minusDays(20).toEpochDay(), meal = "Ručak", text = "Staro"),
        )
        val steps = (0L..9L).associate { today.minusDays(it) to 8000L + it }
        val s = CoachAi.summary(today, noted, rested, mapOf(bench.id to bench.copy(notes = "Lopatice skupljene")), listOf(routine), listOf(item.copy(notes = "Polako dole")),
            body, food, "muscle", 3, emptyList(), zone = zone, steps = steps)
        val j = JSONObject(s.json)
        assertEquals(21, j.getJSONArray("body_weight").length())
        assertEquals(21, s.checkIns)
        assertTrue("Rame boli" in s.json && "Lopatice skupljene" in s.json && "Polako dole" in s.json && "Jutro" in s.json)
        assertTrue("Piletina i pirinač" in s.json && "Kreatin 5 g" in s.json && "\"supplement\"" in s.json)
        assertTrue("Staro" !in s.json)
        assertTrue("80x10/r120" in j.getJSONArray("workouts").getJSONObject(0).toString())
        assertEquals(10, j.getJSONArray("steps").length())
        assertEquals(10, s.stepDays)
        assertTrue(s.facts.containsKey("steps_avg"))
    }

    private fun change(kg: Double, sets: Int = 3, id: String = "ri") =
        JSONObject().put("apply", true).put("routine_exercise_id", id).put("sets", sets).put("reps_min", 6).put("reps_max", 8).put("kg", kg)

    @Test fun changeWithinLimitsIsKept() {
        val c = CoachAi.validChange(change(85.0), summary(), ex) { 80.0 }
        assertNotNull(c); assertEquals(85.0, c!!.kg!!, 1e-9)
    }

    @Test fun weightJumpOverTenPercentIsDropped() {
        assertNull(CoachAi.validChange(change(90.0), summary(), ex) { 80.0 })
    }

    @Test fun unknownPlanItemIsDropped() {
        assertNull(CoachAi.validChange(change(82.5, id = "nope"), summary(), ex) { 80.0 })
    }

    @Test fun tooManyWeeklySetsIsDropped() {
        assertNull(CoachAi.validChange(change(80.0, sets = 30), summary(), ex) { 80.0 })
    }

    @Test fun tipsWithoutValidFactsAreDropped() {
        val s = summary()
        val text = JSONObject().put("enough_data", true).put("missing", "").put("tips", org.json.JSONArray()
            .put(JSONObject().put("title", "Rest longer").put("text", "x").put("goal", "muscle").put("why", "y")
                .put("fact_ids", org.json.JSONArray().put("made_up")).put("change", JSONObject().put("apply", false)))
            .put(JSONObject().put("title", "Train chest twice").put("text", "x → y").put("goal", "muscle").put("why", "y")
                .put("fact_ids", org.json.JSONArray().put("sets_chest")).put("change", change(85.0)))).toString()
        val r = CoachAi.parseWeekly(text, s, ex) { 80.0 }
        assertEquals(1, r.tips.size)
        assertEquals("Train chest twice", r.tips[0].title)
        assertEquals("x  y", r.tips[0].text)
        assertNotNull(r.tips[0].change)
    }

    @Test fun nextTimeOnlyForCurrentExercises() {
        val s = summary()
        val text = JSONObject().put("tips", org.json.JSONArray()
            .put(JSONObject().put("exercise_id", "other").put("title", "a").put("text", "b").put("why", "c").put("note", "")
                .put("fact_ids", org.json.JSONArray().put("sets_chest")).put("change", JSONObject().put("apply", false)))
            .put(JSONObject().put("exercise_id", "bench").put("title", "Bench 85 kg").put("text", "b").put("why", "c").put("note", "Rest 3 min")
                .put("fact_ids", org.json.JSONArray().put("ex1_last")).put("change", JSONObject().put("apply", false)))).toString()
        val tips = CoachAi.parseNext(text, s, ex, setOf("bench")) { 80.0 }
        assertEquals("bench", tips.single().exerciseId)
        assertEquals("Rest 3 min", tips.single().note)
    }

    @Test fun activePlansAreKnown() {
        val s = summary()
        assertEquals("Push", s.facts.getValue("plans_active").value)
        assertEquals("6", s.facts.getValue("plan1_done").value)
        assertTrue("\"rotation_position\":1" in s.json)
    }

    @Test fun newPlanOnlyFromCatalog() {
        val row = Exercise(id = "row", name = "Barbell row", primaryMuscle = "middle back", equipment = "barbell")
        val s = CoachAi.summary(today, workouts, sets, ex, listOf(routine), listOf(item), emptyList(), emptyList(), "muscle", 3, emptyList(),
            zone = zone, catalog = listOf(bench, row))
        assertTrue("row|Barbell row" in s.json)
        fun plan(vararg ids: String) = JSONObject().put("apply", true).put("name", "Pull B").put("exercises", org.json.JSONArray(ids.map {
            JSONObject().put("exercise_id", it).put("sets", 3).put("reps_min", 8).put("reps_max", 12)
        }))
        assertEquals(2, CoachAi.validNewPlan(plan("row", "bench"), s)!!.items.size)
        assertNull(CoachAi.validNewPlan(plan("row", "made_up"), s))
    }

    @Test fun planWithUnknownOrAvoidedExerciseIsAskedAgain() {
        val row = Exercise(id = "row", name = "Barbell row", primaryMuscle = "middle back", equipment = "barbell")
        val s = CoachAi.summary(today, workouts, sets, ex, listOf(routine), listOf(item), emptyList(), emptyList(), "muscle", 3, emptyList(),
            zone = zone, catalog = listOf(bench, row), avoid = setOf("row"))
        fun answer(vararg ids: String) = JSONObject().put("new_plan", JSONObject().put("apply", true).put("name", "Gluteus").put("exercises",
            org.json.JSONArray(ids.map { JSONObject().put("exercise_id", it).put("sets", 3).put("reps_min", 8).put("reps_max", 12) }))).toString()
        assertEquals(listOf("cable_kickback", "row"), CoachAi.badPlanIds(answer("bench", "cable_kickback", "row"), s))
        assertTrue(CoachAi.badPlanIds(answer("bench"), s).isEmpty())
        // Coach u nastavku razgovora vidi plan koji je predlozio, pa moze da zameni samo jednu vezbu.
        val a = com.vukos.trening.data.AiAnswer("Evo plana.", emptyList(), null, listOf(com.vukos.trening.data.NewPlan("Gluteus",
            listOf(com.vukos.trening.data.NewPlanItem("bench", 3, 8, 12)))), emptyList())
        assertTrue("Plan \"Gluteus\": bench 3x8-12" in com.vukos.trening.data.CoachStore.chatText(a))
        assertTrue("Changing a plan from the chat" in CoachAi.askPrompt(s, "zameni"))
    }

    @Test fun newOrderMustContainEveryActivePlanOnce() {
        fun o(vararg ids: String) = JSONObject().put("apply", true).put("plan_ids", org.json.JSONArray(ids.toList()))
        val cur = listOf("a", "b", "c")
        assertEquals(listOf("a", "c", "b"), CoachAi.validReorder(o("a", "c", "b"), cur))
        assertNull(CoachAi.validReorder(o("a", "b", "c"), cur))   // isti redosled
        assertNull(CoachAi.validReorder(o("a", "c"), cur))        // fali plan
        assertNull(CoachAi.validReorder(o("a", "c", "x"), cur))   // nepoznat plan
        assertNull(CoachAi.validReorder(o("a", "a", "b"), cur))
        assertNull(CoachAi.validReorder(JSONObject().put("apply", false).put("plan_ids", org.json.JSONArray(listOf("c", "b", "a"))), cur))
    }

    @Test fun severalPlansAndSuggestedWeek() {
        val row = Exercise(id = "row", name = "Barbell row", primaryMuscle = "middle back", equipment = "barbell")
        val s = CoachAi.summary(today, workouts, sets, ex, listOf(routine), listOf(item), emptyList(), emptyList(), "muscle", 3, emptyList(),
            zone = zone, catalog = listOf(bench, row))
        // Coach vidi koliko setova po misicu daju aktivni planovi u jednom krugu.
        assertTrue(s.facts.keys.any { it.startsWith("round_") })
        assertTrue("muscle_sets" in s.json)
        fun plan(name: String, vararg ids: String) = JSONObject().put("name", name).put("exercises", org.json.JSONArray(ids.map {
            JSONObject().put("exercise_id", it).put("sets", 3).put("reps_min", 8).put("reps_max", 12)
        }))
        val text = JSONObject().put("answer", "Dva plana.").put("fact_ids", org.json.JSONArray()).put("title", "Nedelja")
            .put("new_plans", org.json.JSONArray(listOf(plan("Push 1", "bench", "row"), plan("Pull 1", "row", "bench"), plan("Push 1", "bench", "row"))))
            .put("schedule", org.json.JSONArray(listOf(
                JSONObject().put("day", "monday").put("plan", "Push 1"), JSONObject().put("day", "tuesday").put("plan", ""),
                JSONObject().put("day", "wednesday").put("plan", "Pull 1"), JSONObject().put("day", "thursday").put("plan", "Nepostojeći"))))
            .put("ask_user", JSONObject().put("ask", false).put("question", "").put("options", org.json.JSONArray()).put("remember", false)).toString()
        val a = CoachAi.parseAnswer(text, s, ex) { null }
        assertEquals(listOf("Push 1", "Pull 1"), a.newPlans.map { it.name })
        assertEquals(listOf(0 to "Push 1", 1 to "", 2 to "Pull 1"), a.schedule.map { it.day to it.plan })
        // Planovi i raspored ostaju sacuvani u razgovoru.
        val back = com.vukos.trening.data.CoachStore.answerOf(com.vukos.trening.data.CoachStore.answerJson(a))!!
        assertEquals(2, back.newPlans.size)
        assertEquals(a.schedule, back.schedule)
        assertTrue("Push 2 does not repeat" in CoachAi.askPrompt(s, "push pull legs"))
    }

    @Test fun injuriesAnswersAndAvoidedExercisesReachCoach() {
        val row = Exercise(id = "row", name = "Barbell row", primaryMuscle = "middle back", equipment = "barbell")
        val s = CoachAi.summary(today, workouts, sets, ex + (row.id to row), listOf(routine), listOf(item), emptyList(), emptyList(), "muscle", 3, emptyList(),
            zone = zone, catalog = listOf(bench, row), injuries = "Levo rame ispada",
            answers = listOf(Triple("Da li je upala prošla?", "Prošla", "2026-12-20")), avoid = setOf("row"))
        val j = JSONObject(s.json)
        assertEquals("Levo rame ispada", j.getString("injuries"))
        assertEquals("Prošla", j.getJSONArray("user_answers").getJSONObject(0).getString("answer"))
        assertEquals("row|Barbell row", j.getJSONArray("avoid_exercises").getString(0))
        fun plan(vararg ids: String) = JSONObject().put("apply", true).put("name", "Leđa").put("exercises", org.json.JSONArray(ids.map {
            JSONObject().put("exercise_id", it).put("sets", 3).put("reps_min", 8).put("reps_max", 12)
        }))
        // Vezba koja smeta ne ulazi u plan; sa jednom vezbom plan ne prolazi.
        assertNull(CoachAi.validNewPlan(plan("row", "bench"), s))
        val p = CoachAi.askPrompt(s, "Trening nogu", listOf("Predloži trening" to "Evo plana"))
        assertTrue("<chat>" in p && "Evo plana" in p && "never a reason to refuse" in CoachAi.SYSTEM)
    }

    @Test fun coachQuestionWithButtons() {
        val s = summary()
        fun answer(ask: JSONObject) = JSONObject().put("answer", "Pitam zbog beleške.").put("fact_ids", org.json.JSONArray()).put("title", "Trening nogu")
            .put("new_plan", JSONObject().put("apply", true).put("name", "X").put("exercises", org.json.JSONArray()))
            .put("ask_user", ask).toString()
        val a = CoachAi.parseAnswer(answer(JSONObject().put("ask", true).put("question", "Da li je upala prošla?")
            .put("options", org.json.JSONArray(listOf("Prošla", "I dalje traje"))).put("remember", true)), s, ex) { null }
        assertEquals(listOf("Prošla", "I dalje traje"), a.askUser!!.options)
        assertTrue(a.askUser!!.remember)
        assertNull(a.newPlan)
        assertEquals("Trening nogu", a.title)
        // Pitanje sa jednim odgovorom ne prolazi.
        val b = CoachAi.parseAnswer(answer(JSONObject().put("ask", true).put("question", "?").put("options", org.json.JSONArray(listOf("Da"))).put("remember", false)), s, ex) { null }
        assertNull(b.askUser)
    }

    @Test fun cost() {
        assertEquals(1500L, CoachAi.costMicroUsd(5000, 2000))
    }
}
