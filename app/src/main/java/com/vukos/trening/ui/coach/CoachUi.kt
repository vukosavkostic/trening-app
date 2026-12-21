package com.vukos.trening.ui.coach

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vukos.trening.TreningApp
import com.vukos.trening.data.Coach
import com.vukos.trening.data.Workout
import com.vukos.trening.data.WorkoutSet
import com.vukos.trening.i18n.Lang
import com.vukos.trening.i18n.tr
import com.vukos.trening.ui.theme.Ds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Ucitava sve sto coach koristi iz baze i vraca predloge. */
object CoachData {
    suspend fun tips(focus: Workout? = null, focusSets: List<WorkoutSet> = emptyList()): List<Coach.Tip> = withContext(Dispatchers.IO) {
        val app = TreningApp.instance
        val db = app.db
        val today = LocalDate.now()
        val workouts = db.workouts().getFinished().filter { it.id != focus?.id } + listOfNotNull(focus)
        val sets = db.workouts().getAllDoneSets().filter { it.workoutId != focus?.id } + focusSets.map { it.copy(done = true) }
        val exercises = db.exercises().getAll().associateBy { it.id }
        val targets = focus?.routineId?.let { rid -> db.routines().getExercises(rid).associateBy { it.exerciseId } }.orEmpty()
        val weights = db.body().getAllEntries().filter { it.weightKg != null }
            .associate { LocalDate.ofEpochDay(it.epochDay) to it.weightKg!! }
        val food = db.food().getRange(today.minusDays(6).toEpochDay(), today.toEpochDay())
        val protein = food.groupBy { LocalDate.ofEpochDay(it.epochDay) }
            .filterValues { day -> day.any { it.proteinG != null } }
            .mapValues { (_, day) -> day.sumOf { it.proteinG ?: 0 } }
        Coach.tips(
            Coach.Input(
                workouts = workouts, sets = sets, exercises = exercises, targets = targets,
                focusWorkoutId = focus?.id, today = today, weeklyGoal = app.settings.weeklyGoal,
                bodyWeights = weights, proteinByDay = protein,
            ),
        )
    }
}

/** Kartice coacha (najvise [max]). Ne prikazuje nista ako nema predloga. */
@Composable
fun CoachTips(focus: Workout? = null, focusSets: List<WorkoutSet> = emptyList(), max: Int = 3, refreshKey: Any? = null) {
    val tips by produceState(emptyList<Coach.Tip>(), focus?.id, focusSets.size, refreshKey, Lang.code) {
        value = runCatching { CoachData.tips(focus, focusSets) }.getOrDefault(emptyList())
    }
    if (tips.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Coach", "Coach"), Modifier.padding(start = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
        tips.take(max).forEach { TipCard(it) }
    }
}

@Composable
private fun TipCard(t: Coach.Tip) {
    var open by remember(t.id) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).clickable { open = !open }
            .animateContentSize().padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row { Text(emoji(t.kind) + "  " + t.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink) }
        Text(t.text, Modifier.padding(top = 4.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub)
        if (open) Text(t.why, Modifier.padding(top = 8.dp), fontSize = 12.sp, lineHeight = 17.sp, color = Ds.faint)
        else Text(tr("Zašto?", "Why?"), Modifier.padding(top = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
    }
}

private fun emoji(k: Coach.Kind) = when (k) {
    Coach.Kind.PROGRESS -> "💪"
    Coach.Kind.REST -> "⏱"
    Coach.Kind.VOLUME -> "📊"
    Coach.Kind.RECOVERY -> "🔋"
    Coach.Kind.PLATEAU -> "📈"
    Coach.Kind.DELOAD -> "🛌"
    Coach.Kind.NUTRITION -> "🍗"
    Coach.Kind.CONSISTENCY -> "📅"
}
