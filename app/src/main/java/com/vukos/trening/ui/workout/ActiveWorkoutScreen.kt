package com.vukos.trening.ui.workout

import com.vukos.trening.i18n.tr
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.automirrored.outlined.Assignment

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vukos.trening.TreningApp
import com.vukos.trening.data.Exercise
import com.vukos.trening.data.ExerciseSwap
import com.vukos.trening.data.ExerciseRest
import com.vukos.trening.data.ReadinessStore
import com.vukos.trening.data.ExerciseMetric
import com.vukos.trening.data.ExerciseStats
import com.vukos.trening.data.JournalStats
import com.vukos.trening.data.PlanUpdate
import com.vukos.trening.data.RoutineExercise
import com.vukos.trening.data.SetType
import com.vukos.trening.data.TrainingStats
import com.vukos.trening.data.WorkoutMath
import com.vukos.trening.data.WorkoutRepo
import com.vukos.trening.data.WorkoutSet
import com.vukos.trening.data.muscleLabels
import com.vukos.trening.ui.body.srLong
import com.vukos.trening.ui.theme.Accent
import com.vukos.trening.ui.theme.Ds
import com.vukos.trening.ui.theme.Manrope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private val WarmupInk = Color(0xFFF5B83D)

/**
 * Trening u toku (dizajn v2): jedna vezba u isto vreme, trake na vrhu za skok na vezbu,
 * odmor u donjoj traci (dodir otvara tajmer preko celog ekrana), "Završi" vodi na pregled treninga.
 * Sve se odmah cuva u bazu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    workoutId: String,
    savedState: SavedStateHandle?,
    onPickExercises: () -> Unit,
    onReplaceExercise: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onFinished: (String) -> Unit,
    onClose: () -> Unit,
) {
    val db = TreningApp.instance.db
    val scope = rememberCoroutineScope()
    val workout by remember(workoutId) { db.workouts().observe(workoutId) }.collectAsStateWithLifecycle(null)
    // null dok baza ne vrati setove (npr. pri povratku sa liste vezbi), da se ne bi mislilo da trening nema vezbi.
    val loadedSets by remember(workoutId) { db.workouts().observeSets(workoutId) }.collectAsStateWithLifecycle<List<WorkoutSet>?>(null)
    val sets = loadedSets.orEmpty()
    val exercises by remember { db.exercises().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val previous = remember { mutableStateMapOf<String, List<WorkoutSet>>() }
    val targets = remember { mutableStateMapOf<String, RoutineExercise>() }
    var dialog by remember { mutableStateOf<String?>(null) }
    var summary by rememberSaveable { mutableStateOf(false) }
    var restOpen by rememberSaveable { mutableStateOf(false) }
    var restSheet by remember { mutableStateOf(false) }

    // Ciljevi iz plana (za predloge kad vezba nema istoriju).
    LaunchedEffect(workout?.routineId) {
        workout?.routineId?.let { rid -> db.routines().getExercises(rid).forEach { targets[it.exerciseId] = it } }
    }
    // "Prethodno" za svaku vezbu u treningu.
    val exerciseIds = sets.map { it.exerciseId }.distinct()
    LaunchedEffect(exerciseIds) {
        exerciseIds.filter { it !in previous }.forEach { previous[it] = db.workouts().previousSets(it, workoutId) }
    }
    // Vezbe izabrane u pickeru.
    val picked = savedState?.getStateFlow<ArrayList<String>?>("picked", null)?.collectAsStateWithLifecycle()
    // Mesto vezbe koja se menja ("Zameni vežbu"), ili -1 kad se vezbe dodaju.
    var replacing by rememberSaveable { mutableIntStateOf(-1) }
    // Zamena i u planu (prekidac u listu za zamenu), pamti se dok je otvorena lista vezbi.
    var replaceInPlan by rememberSaveable { mutableStateOf(false) }
    var swapFor by remember { mutableStateOf<Int?>(null) }
    suspend fun swap(pos: Int, newId: String, inPlan: Boolean) {
        val oldId = sets.firstOrNull { it.exercisePosition == pos }?.exerciseId
        WorkoutRepo.replaceExercise(workoutId, pos, newId)
        val rid = workout?.routineId
        if (inPlan && rid != null && oldId != null) WorkoutRepo.replaceInPlan(rid, oldId, newId)
    }
    LaunchedEffect(picked?.value) {
        picked?.value?.let { ids ->
            savedState["picked"] = null
            val pos = replacing
            replacing = -1
            if (pos >= 0) ids.firstOrNull()?.let { swap(pos, it, replaceInPlan) }
            else WorkoutRepo.addExercises(workoutId, ids)
            replaceInPlan = false
        }
    }
    // Trening je zavrsen ili odbacen negde drugde.
    LaunchedEffect(workout) { if (workout?.deleted == true) { RestTimer.skip(); onClose() } }

    // Nazad: sa pregleda / tajmera se vraca na logovanje, inace pitanje "Trening je u toku".
    androidx.activity.compose.BackHandler {
        when {
            restOpen -> restOpen = false
            summary -> summary = false
            else -> dialog = "leave"
        }
    }

    // Ekran ostaje upaljen tokom treninga (gasi se samo kad ga korisnik zakljuca).
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // Sat za trajanje i odmor.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(1000 - now % 1000) }
    }
    // Kraj odmora: zvuk i vibraciju daje notifikacija (RestAlarm), traka prelazi na "Sledeće".
    LaunchedEffect(RestTimer.endsAt) {
        val end = RestTimer.endsAt
        if (end == 0L) return@LaunchedEffect
        delay((end - System.currentTimeMillis()).coerceAtLeast(0))
        if (RestTimer.endsAt == end) { RestTimer.expire(); restOpen = false }
    }

    // Razlika u odnosu na plan (za "Ažuriraj plan" na pregledu).
    var planItems by remember { mutableStateOf<List<RoutineExercise>>(emptyList()) }
    LaunchedEffect(workout?.routineId, summary) {
        if (summary) workout?.routineId?.let { planItems = db.routines().getExercises(it) }
    }
    val planUpdate = remember(planItems, sets, summary) {
        workout?.routineId?.takeIf { summary }?.let { WorkoutMath.planUpdate(it, planItems, sets) }
    }
    var updatePlan by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<Exercise?>(null) }

    val groups = sets.groupBy { it.exercisePosition }.toSortedMap()
    val positions = groups.keys.toList()
    var exIdx by rememberSaveable { mutableIntStateOf(0) }
    // Posle dodavanja vezbi prikazi prvu novu.
    var lastCount by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(positions.size, loadedSets == null) {
        if (loadedSets == null) return@LaunchedEffect
        if (lastCount >= 0 && positions.size > lastCount) exIdx = lastCount
        lastCount = positions.size
    }
    val idx = exIdx.coerceIn(0, (positions.size - 1).coerceAtLeast(0))
    val curPos = positions.getOrNull(idx)
    val curSets = curPos?.let { groups[it] }.orEmpty()
    val curEx = curSets.firstOrNull()?.let { byId[it.exerciseId] }
    val curPrev = curSets.firstOrNull()?.let { previous[it.exerciseId] }.orEmpty()
    val curTarget = curSets.firstOrNull()?.let { targets[it.exerciseId] }
    // Odmor za ovu vezbu; za vezbu za koju aplikacija nije sigurna coach jednom predlozi vreme.
    var restTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(curEx?.id) { curEx?.let { ExerciseRest.ensure(it); restTick++ } }
    val curRest = remember(curEx?.id, restTick, RestTimer.endsAt) { ExerciseRest.forExercise(curEx) }
    val listState = rememberLazyListState()
    LaunchedEffect(idx) { listState.scrollToItem(0) }

    // Spremnost: pita se jednom na pocetku treninga (pre prvog stikliranog seta).
    var readiness by remember(workoutId) { mutableStateOf(ReadinessStore.forWorkout(workoutId)) }
    var askReady by remember(workoutId) { mutableStateOf(false) }
    LaunchedEffect(workoutId, loadedSets == null) {
        if (loadedSets != null && sets.isNotEmpty() && sets.none { it.done } && !ReadinessStore.asked(workoutId)) askReady = true
    }
    var lightDecision by remember(workoutId) { mutableStateOf(ReadinessStore.decision(workoutId)) }
    fun applyLighter() {
        // Jedan radni set manje po vezbi (ako ih ima bar 2 neuradjena) i 5% manja tezina na neuradjenim radnim setovima.
        scope.launch {
            groups.values.forEach { g ->
                val ex = g.first().exerciseId
                val open = g.filter { !it.done && it.setType != SetType.WARMUP }.sortedBy { it.setIndex }
                val drop = open.lastOrNull()?.takeIf { g.count { it.setType != SetType.WARMUP } >= 2 && open.size >= 1 }
                open.filter { it.id != drop?.id }.forEach { st ->
                    val kg = st.weightKg ?: WorkoutMath.hint(st.setIndex, previous[ex].orEmpty(), targets[ex], st.setType, g).first
                    if (kg != null && kg > 0) WorkoutRepo.updateSet(st.copy(weightKg = com.vukos.trening.data.Readiness.lighter(kg)))
                }
                drop?.let { WorkoutRepo.deleteSet(it) }
            }
        }
    }

    val elapsedSec = workout?.let { ((now - it.startedAt) / 1000).coerceAtLeast(0) } ?: 0L
    val planName = workout?.name ?: tr("Trening", "Workout")

    // Sledeci set (za traku kad nema odmora i za tajmer).
    val openSet = curSets.firstOrNull { !it.done }
    val upNext: Pair<String, String> = if (openSet != null) {
        val (hk, hr) = WorkoutMath.hint(openSet.setIndex, curPrev, curTarget, openSet.setType, curSets)
        val k = openSet.weightKg ?: hk
        val r = openSet.reps ?: hr
        tr("Set ${curSets.indexOf(openSet) + 1} od ${curSets.size}", "Set ${curSets.indexOf(openSet) + 1} of ${curSets.size}") to
            listOfNotNull(k?.let { "${WorkoutMath.fmtKg(it)} kg" }, r?.toString()).joinToString(" × ").ifEmpty { "—" }
    } else {
        val nextEx = positions.getOrNull(idx + 1)?.let { p -> groups[p]?.firstOrNull()?.let { byId[it.exerciseId]?.name } }
        tr("sledeća vežba", "next exercise") to (nextEx ?: tr("Završi", "Finish"))
    }

    Box(Modifier.fillMaxSize().background(Ds.bg)) {
        if (summary) {
            SummaryContent(
                name = planName, elapsedSec = elapsedSec, sets = sets, byId = byId, workoutId = workoutId,
                startedAt = workout?.startedAt ?: now, planUpdate = planUpdate, updatePlan = updatePlan, targets = targets,
                onTogglePlan = { updatePlan = !updatePlan }, onClose = { summary = false },
                onSave = {
                    val upd = planUpdate.takeIf { updatePlan }
                    val rid = workout?.routineId
                    scope.launch {
                        if (WorkoutRepo.finish(workoutId)) {
                            if (upd != null && rid != null) WorkoutRepo.applyPlanUpdate(rid, upd)
                            RestTimer.skip()
                            onFinished(workoutId)
                        }
                    }
                },
                onDiscard = { dialog = "discard" },
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize().statusBarsPadding().imePadding(),
                state = listState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon(Icons.Filled.KeyboardArrowDown, tr("Nazad", "Back"), Ds.s1) { dialog = "leave" }
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Accent))
                            Text(hms(elapsedSec), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                        }
                        Text(tr("Završi", "Finish"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { summary = true }.padding(4.dp),
                            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                    }
                }
                item {
                    // Jedna traka po vezbi: trenutna narandzasta, zavrsena bleda narandzasta.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (if (positions.isEmpty()) listOf(-1) else positions).forEachIndexed { i, p ->
                            val all = p >= 0 && groups[p].orEmpty().let { g -> g.isNotEmpty() && g.all { it.done } }
                            Box(
                                Modifier.weight(1f).height(14.dp).clickable(enabled = p >= 0) { exIdx = i },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(
                                    when { i == idx && p >= 0 -> Accent; all -> Accent.copy(alpha = 0.45f); else -> Ds.s3 }
                                ))
                            }
                        }
                    }
                }
                readiness?.takeIf { it.low && lightDecision == null }?.let { r ->
                    item(key = "lighter") {
                        LighterCard(r,
                            onApply = { applyLighter(); ReadinessStore.decide(workoutId, true); lightDecision = "applied" },
                            onNormal = { ReadinessStore.decide(workoutId, false); lightDecision = "normal" })
                    }
                }
                if (curPos == null) item {
                    Text(
                        tr("Još nema vežbi.\nDodaj prvu i loguj usput.", "No exercises yet.\nAdd the first one and log as you go."),
                        Modifier.fillMaxWidth().padding(top = 40.dp, bottom = 8.dp), textAlign = TextAlign.Center,
                        fontSize = 15.sp, lineHeight = 22.sp, color = Ds.sub,
                    )
                } else {
                    item(key = "head-$curPos") {
                        ExerciseHeader(
                            curEx, idx, positions.size, planName, curPrev, curTarget, workoutId,
                            onOpen = { curEx?.let { onOpenExercise(it.id) } },
                            onNote = { noteFor = curEx },
                            onRemove = { scope.launch { WorkoutRepo.removeExercise(workoutId, curPos) } },
                            onReplace = { swapFor = curPos },
                        )
                    }
                    item(key = "sets-$curPos") {
                        SetTable(
                            curSets, curPrev, curTarget, curEx?.trackType ?: com.vukos.trening.data.TrackType.WEIGHT,
                            onUpdate = { s -> scope.launch { WorkoutRepo.updateSet(s) } },
                            onDelete = { s -> scope.launch { WorkoutRepo.deleteSet(s) } },
                            onChecked = { done ->
                                RestTimer.start(ExerciseRest.forExercise(byId[done.exerciseId]).first, done.exerciseId)
                                // Stvarna pauza posle prethodnog seta iste vezbe.
                                RestTimer.markDone(done.id, done.exerciseId)?.let { (prevId, sec) ->
                                    sets.firstOrNull { it.id == prevId }?.let { p -> scope.launch { WorkoutRepo.updateSet(p.copy(restSec = sec)) } }
                                }
                            },
                            onAddSet = { scope.launch { WorkoutRepo.addSet(workoutId, curSets.first().exerciseId, curPos) } },
                            onMove = { s, to -> scope.launch { WorkoutRepo.moveSet(s, to) } },
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NavButton(tr("Prethodna", "Previous"), true, idx > 0, Modifier.weight(1f)) { exIdx = idx - 1 }
                            NavButton(tr("Sledeća vežba", "Next exercise"), false, idx < positions.size - 1, Modifier.weight(1f)) { exIdx = idx + 1 }
                        }
                    }
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(Ds.s1).clickable { replacing = -1; onPickExercises() },
                        contentAlignment = Alignment.Center,
                    ) { Text(tr("+ Dodaj vežbu", "+ Add exercise"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText) }
                }
            }

            RestBar(
                now = now, upNextValue = upNext.second, idleSec = curRest.first, exerciseId = curEx?.id,
                onOpen = { if (RestTimer.active()) restOpen = true },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }

        AnimatedVisibility(
            visible = restOpen && !summary,
            enter = fadeIn(tween(250)) + slideInVertically(tween(350)) { it / 20 },
            exit = fadeOut(tween(250)) + slideOutVertically(tween(350)) { it / 20 },
        ) {
            RestFullScreen(
                now = now, title = curEx?.name ?: planName, elapsedSec = elapsedSec, upNext = upNext,
                restNote = curEx?.let { restNote(it, curRest) },
                onClose = { restOpen = false }, onDefault = { restSheet = true },
            )
        }
    }

    if (askReady) {
        val muscles = remember(groups.keys, byId) {
            groups.values.mapNotNull { g -> byId[g.first().exerciseId]?.primaryMuscle }.distinct()
                .mapNotNull { com.vukos.trening.data.muscleLabels[it] }.take(5).joinToString(", ")
        }
        ReadinessSheet(
            muscles = muscles,
            onDone = { sleep, energy, sore, min ->
                val r = com.vukos.trening.data.Readiness(java.time.LocalDate.now(), workoutId, sleep, energy, sore, min)
                ReadinessStore.save(r); readiness = r; askReady = false
            },
            onSkip = { ReadinessStore.skip(workoutId); askReady = false },
        )
    }

    swapFor?.let { pos ->
        val ex = groups[pos]?.firstOrNull()?.let { byId[it.exerciseId] }
        if (ex == null) swapFor = null else SwapSheet(
            current = ex, all = exercises, inWorkout = sets.map { it.exerciseId }.toSet(), workoutId = workoutId,
            planName = workout?.routineId?.takeIf { targets.containsKey(ex.id) }?.let { workout?.name },
            onPick = { new, inPlan -> swapFor = null; scope.launch { swap(pos, new.id, inPlan) } },
            onList = { inPlan -> swapFor = null; replaceInPlan = inPlan; replacing = pos; onReplaceExercise() },
            onDismiss = { swapFor = null },
        )
    }

    if (restSheet) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { restSheet = false }, sheetState = state, containerColor = Ds.s2) {
            RestDefaultSheet { RestTimer.setDefault(it); restSheet = false }
        }
    }

    if (dialog == "leave") {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { dialog = null }, sheetState = state, containerColor = Ds.s2) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 34.dp)) {
                Text(tr("Trening je u toku", "Workout in progress"), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.44).sp, color = Ds.ink)
                Text(
                    tr("Sve što si uneo je sačuvano. Završi trening kad budeš gotov, ili ga odbaci.", "Everything you entered is saved. Finish the workout when you are done, or discard it."),
                    Modifier.padding(top = 8.dp), fontSize = 15.sp, lineHeight = 22.sp, color = Ds.sub,
                )
                Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigButton(tr("Nastavi", "Continue"), Accent, Color.White) { dialog = null }
                    BigButton(tr("Završi trening", "Finish workout"), Ds.s1, Ds.ink) { dialog = null; summary = true }
                    Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).clickable { dialog = "discard" }, contentAlignment = Alignment.Center) {
                        Text(tr("Odbaci trening", "Discard workout"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.danger)
                    }
                }
            }
        }
    }
    if (dialog == "discard") AlertDialog(
        onDismissRequest = { dialog = null },
        title = { Text(tr("Odbaci trening?", "Discard workout?")) },
        text = { Text(tr("Svi uneti setovi ovog treninga se brišu.", "All sets of this workout will be deleted.")) },
        confirmButton = {
            TextButton(onClick = { dialog = null; RestTimer.skip(); scope.launch { WorkoutRepo.discard(workoutId); onClose() } }) {
                Text(tr("Odbaci", "Discard"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text(tr("Nazad", "Back")) } },
    )
    noteFor?.let { ex ->
        NoteDialog(ex, onDismiss = { noteFor = null }) { note ->
            noteFor = null
            scope.launch { WorkoutRepo.saveExerciseNote(ex.id, note) }
        }
    }
}

private fun hms(sec: Long): String =
    if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, bg: Color, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(20.dp), tint = Ds.ink)
    }
}

@Composable
private fun BigButton(text: String, bg: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(bg).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ink)
    }
}

@Composable
private fun NavButton(text: String, back: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = if (enabled) Ds.ink else Ds.faint
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(Ds.s1).clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back) Icon(Icons.Filled.ChevronLeft, null, Modifier.size(16.dp), tint = ink)
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
        if (!back) Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = ink)
    }
}

@Composable
private fun ExerciseHeader(
    exercise: Exercise?, idx: Int, count: Int, planName: String, previous: List<WorkoutSet>, target: RoutineExercise?, workoutId: String,
    onOpen: () -> Unit, onNote: () -> Unit, onRemove: () -> Unit, onReplace: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val progression = WorkoutMath.progression(previous, target)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                com.vukos.trening.ui.common.IconText(Icons.AutoMirrored.Outlined.Assignment, planName, Ds.sub, Modifier.weight(1f), 13.sp, 13.dp)
                Row {
                    Text("${idx + 1}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                    Text(tr(" od $count", " of $count"), fontSize = 13.sp, color = Ds.sub)
                }
            }
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = exercise?.name ?: "?"
                val fs = if (name.length > 22) 23 else 28
                Text(name, Modifier.weight(1f).clickable(onClick = onOpen), fontSize = fs.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (fs * -0.02f).sp, lineHeight = (fs * 1.12f).sp,
                    style = TextStyle(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading), color = Ds.ink)
                Box {
                    Icon(Icons.Filled.MoreHoriz, tr("Opcije vežbe", "Exercise options"),
                        Modifier.padding(start = 8.dp).size(32.dp).clip(CircleShape).clickable { menu = true }.padding(6.dp), tint = Ds.sub)
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(if (exercise?.notes.isNullOrBlank()) tr("Dodaj belešku", "Add note") else tr("Izmeni belešku", "Edit note")) },
                            onClick = { menu = false; onNote() })
                        DropdownMenuItem(text = { Text(tr("Zameni vežbu", "Replace exercise")) }, onClick = { menu = false; onReplace() })
                        DropdownMenuItem(text = { Text(tr("Statistika vežbe", "Exercise stats")) }, onClick = { menu = false; onOpen() })
                        DropdownMenuItem(text = { Text(tr("Ukloni vežbu", "Remove exercise"), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onRemove() })
                    }
                }
            }
            target?.let { t ->
                val reps = "${t.repsMin ?: ""}${if (t.repsMax != null && t.repsMax != t.repsMin) "–${t.repsMax}" else ""}"
                Text(
                    tr("Cilj ${t.targetSets} × $reps", "Target ${t.targetSets} × $reps") + (t.targetKg?.let { " @ ${WorkoutMath.fmtKg(it)} kg" } ?: ""),
                    fontSize = 14.sp, color = Ds.sub,
                )
            }
        }
        // Beleska od online coacha iz proslog treninga, samo za ovaj put.
        exercise?.let { com.vukos.trening.data.CoachStore.note(it.id, workoutId) }?.let { note ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.aSoft).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.AutoAwesome, null, Modifier.padding(top = 2.dp).size(16.dp), tint = Accent)
                Text(note, fontSize = 14.sp, lineHeight = 19.sp, color = Ds.aOn)
            }
        }
        exercise?.notes?.takeIf { it.isNotBlank() }?.let { note ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s1).clickable(onClick = onNote).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.PushPin, null, Modifier.size(16.dp), tint = Ds.sub)
                Text(note, fontSize = 14.sp, color = Ds.ink)
            }
        }
        progression?.let { kg ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.aSoft).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.TrendingUp, null, Modifier.size(17.dp), tint = Accent)
                Text(
                    tr("Prošli put si ispunio sva ponavljanja: probaj ${WorkoutMath.fmtKg(kg)} kg (+${WorkoutMath.fmtKg(WorkoutMath.PROGRESSION_STEP_KG)})", "You hit all reps last time: try ${WorkoutMath.fmtKg(kg)} kg (+${WorkoutMath.fmtKg(WorkoutMath.PROGRESSION_STEP_KG)})"),
                    fontSize = 14.sp, lineHeight = 19.sp, color = Ds.aOn,
                )
            }
        }
    }
}

private val ColSet = 36.dp
private val ColKg = 70.dp
private val ColReps = 56.dp
private val ColCheck = 44.dp

private val RowStride = 54.dp

@Composable
private fun SetTable(
    sets: List<WorkoutSet>, previous: List<WorkoutSet>, target: RoutineExercise?, track: String,
    onUpdate: (WorkoutSet) -> Unit, onDelete: (WorkoutSet) -> Unit, onChecked: (WorkoutSet) -> Unit, onAddSet: () -> Unit,
    onMove: (WorkoutSet, Int) -> Unit,
) {
    val withKg = track == com.vukos.trening.data.TrackType.WEIGHT
    // Redosled posle prevlacenja dok baza ne vrati novi (bez skoka nazad).
    var order by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(sets) {
        val ids = sets.map { it.id }
        if (order == ids || order?.toSet() != ids.toSet()) order = null
    }
    val shown = order?.let { o -> sets.sortedBy { o.indexOf(it.id) } } ?: sets
    // Oznaka seta: W za zagrevanje, inace redni broj medju radnim setovima.
    val labels = remember(shown) {
        var n = 0
        shown.associate { s -> s.id to (SetType.short(s.setType)?.takeIf { s.setType == SetType.WARMUP } ?: "${++n}") }
    }
    val firstOpen = shown.firstOrNull { !it.done }?.id
    // Set za koji se pita koliko je ponavljanja ostalo u rezervi (posle stikliranja).
    var rirFor by remember { mutableStateOf<String?>(null) }
    val n = shown.size
    var dragIdx by remember { mutableIntStateOf(-1) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    val stridePx = with(androidx.compose.ui.platform.LocalDensity.current) { RowStride.toPx() }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val dropAt = if (dragIdx >= 0) (dragIdx + Math.round(dragDy / stridePx)).coerceIn(0, n - 1) else -1
    fun move(from: Int, to: Int) {
        if (from == to || from !in shown.indices || to !in shown.indices) return
        val ids = shown.map { it.id }.toMutableList()
        ids.add(to, ids.removeAt(from))
        order = ids
        onMove(shown[from], to)
    }
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 6.dp)) {
            listOfNotNull(
                tr("SET", "SET") to Modifier.width(ColSet), tr("PRETHODNO", "PREVIOUS") to Modifier.weight(1f),
                ("KG" to Modifier.width(ColKg)).takeIf { withKg },
                (if (track == com.vukos.trening.data.TrackType.TIME) tr("SEK.", "SEC") else tr("PONAV.", "REPS")) to Modifier.width(ColReps),
                "" to Modifier.width(ColCheck),
            ).forEach { (t, m) -> Text(t, m, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.24.sp, color = Ds.faint) }
        }
        shown.forEachIndexed { i, s ->
            androidx.compose.runtime.key(s.id) {
                val me = i == dragIdx
                val shift = when {
                    dragIdx < 0 || me -> 0.dp
                    dragIdx < i && i <= dropAt -> -RowStride
                    dragIdx > i && i >= dropAt -> RowStride
                    else -> 0.dp
                }
                val animShift by androidx.compose.animation.core.animateDpAsState(shift, tween(200), label = "setShift")
                val rowMod = Modifier.zIndex(if (me) 2f else 1f)
                    .offset(y = if (me) 0.dp else animShift)
                    .graphicsLayer { if (me) { translationY = dragDy; scaleX = 1.02f; scaleY = 1.02f } }
                    .then(if (me) Modifier.shadow(14.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Ds.s2) else Modifier)
                // Drzi broj seta (ili "Prethodno") i prevuci gore/dole.
                val handle = Modifier.pointerInput(s.id, i, n) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); dragIdx = i; dragDy = 0f },
                        onDrag = { c, amount -> c.consume(); dragDy += amount.y },
                        onDragEnd = {
                            val to = (dragIdx + Math.round(dragDy / stridePx)).coerceIn(0, n - 1)
                            if (dragIdx >= 0) move(dragIdx, to)
                            dragIdx = -1; dragDy = 0f
                        },
                        onDragCancel = { dragIdx = -1; dragDy = 0f },
                    )
                }
                SetRow(
                    s, labels[s.id] ?: "${s.setIndex}", s.id == firstOpen, previous, target, shown, track, onUpdate, onDelete,
                    { done ->
                        rirFor = if (track != com.vukos.trening.data.TrackType.TIME && done.setType != SetType.WARMUP) done.id else null
                        onChecked(done)
                    },
                    modifier = rowMod, handle = handle,
                    onMoveUp = if (i > 0) ({ move(i, i - 1) }) else null,
                    onMoveDown = if (i < n - 1) ({ move(i, i + 1) }) else null,
                )
            }
        }
        shown.firstOrNull { it.id == rirFor && it.done }?.let { s ->
            RirAsk(s.rir) { v -> onUpdate(s.copy(rir = v)); rirFor = null }
        }
        Text(tr("+ Dodaj set", "+ Add set"), Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onAddSet).padding(12.dp),
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
    }
}

@Composable
private fun SetRow(
    set: WorkoutSet,
    label: String,
    current: Boolean,
    previous: List<WorkoutSet>,
    target: RoutineExercise?,
    siblings: List<WorkoutSet>,
    track: String,
    onUpdate: (WorkoutSet) -> Unit,
    onDelete: (WorkoutSet) -> Unit,
    onChecked: (WorkoutSet) -> Unit,
    modifier: Modifier = Modifier,
    handle: Modifier = Modifier,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val withKg = track == com.vukos.trening.data.TrackType.WEIGHT
    val unit = if (track == com.vukos.trening.data.TrackType.TIME) " s" else ""
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    // Tekst polja zivi lokalno (bez skakanja kursora); baza se azurira na svaku promenu.
    var kg by remember(set.id) { mutableStateOf(WorkoutMath.fmtKg(set.weightKg)) }
    var reps by remember(set.id) { mutableStateOf(set.reps?.toString() ?: "") }
    var typeMenu by remember { mutableStateOf(false) }
    val prev = previous.firstOrNull { it.setIndex == set.setIndex }
    val (hintKg, hintReps) = WorkoutMath.hint(set.setIndex, previous, target, set.setType, siblings)
    val ink = if (set.done) Ds.sub else Ds.ink

    Row(
        modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp)).background(if (current) Ds.s1 else Color.Transparent)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(Modifier.weight(1f).fillMaxHeight().then(handle), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(ColSet)) {
            val typeColor = when (set.setType) {
                SetType.WARMUP -> WarmupInk; SetType.DROP -> Color(0xFF5B9CFF); SetType.FAILURE -> Ds.danger
                else -> Ds.sub
            }
            Text(
                if (set.setType == SetType.DROP || set.setType == SetType.FAILURE) SetType.short(set.setType)!! else label,
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { typeMenu = true }.padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = typeColor,
            )
            DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                SetType.ALL.forEach { t ->
                    DropdownMenuItem(
                        text = { Text((SetType.short(t)?.let { "$it  " } ?: "") + SetType.label(t)) },
                        trailingIcon = { if (t == set.setType) Icon(Icons.Filled.Check, null) },
                        onClick = {
                            typeMenu = false
                            onUpdate(set.copy(setType = t, weightKg = WorkoutMath.parseKg(kg), reps = WorkoutMath.parseReps(reps)))
                        },
                    )
                }
                HorizontalDivider()
                onMoveUp?.let { up -> DropdownMenuItem(text = { Text(tr("Pomeri gore", "Move up")) },
                    leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, null) }, onClick = { typeMenu = false; up() }) }
                onMoveDown?.let { down -> DropdownMenuItem(text = { Text(tr("Pomeri dole", "Move down")) },
                    leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, null) }, onClick = { typeMenu = false; down() }) }
                if (onMoveUp != null || onMoveDown != null) HorizontalDivider()
                DropdownMenuItem(text = { Text(tr("Obriši set", "Delete set"), color = MaterialTheme.colorScheme.error) },
                    onClick = { typeMenu = false; onDelete(set) })
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                prev?.let { if (withKg) "${WorkoutMath.fmtKg(it.weightKg)} × ${it.reps ?: "-"}" else "${it.reps ?: "-"}$unit" } ?: "—",
                fontSize = 15.sp, color = Ds.faint, maxLines = 1,
            )
            if (set.done) set.rir?.let { r ->
                Text(tr("${rirLabel(r)} u rezervi", "${rirLabel(r)} in reserve"), fontSize = 12.sp, color = Ds.sub, maxLines = 1)
            }
        }
      }
        if (withKg) NumField(kg, WorkoutMath.fmtKg(hintKg), true, ink, Modifier.width(ColKg), next = true) {
            kg = it; onUpdate(set.copy(weightKg = WorkoutMath.parseKg(it), reps = WorkoutMath.parseReps(reps)))
        }
        NumField(reps, hintReps?.toString() ?: "", false, ink, Modifier.width(ColReps)) {
            reps = it; onUpdate(set.copy(weightKg = WorkoutMath.parseKg(kg), reps = WorkoutMath.parseReps(it)))
        }
        Box(Modifier.width(ColCheck), contentAlignment = Alignment.CenterEnd) {
            Box(
                Modifier.size(30.dp).clip(CircleShape)
                    .background(if (set.done) Accent else Color.Transparent)
                    .then(if (set.done) Modifier else Modifier.border(1.5.dp, Ds.faint, CircleShape))
                    .clickable {
                        focus.clearFocus()   // tastatura se sklanja kad se set stiklira
                        if (set.done) onUpdate(set.copy(weightKg = WorkoutMath.parseKg(kg), reps = WorkoutMath.parseReps(reps), done = false))
                        else {
                            // Prazno polje = prihvata se predlog (prethodno / cilj).
                            val k = if (withKg) WorkoutMath.parseKg(kg) ?: hintKg else null
                            val r = WorkoutMath.parseReps(reps) ?: hintReps
                            if (r != null) {
                                kg = WorkoutMath.fmtKg(k); reps = r.toString()
                                onUpdate(set.copy(weightKg = k, reps = r, done = true, doneAt = System.currentTimeMillis()))
                                onChecked(set)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { if (set.done) Icon(Icons.Filled.Check, tr("Urađeno", "Done"), Modifier.size(16.dp), tint = Color.White) }
        }
    }
}

/** Tekst ispod tajmera: koliko je odmor za ovu vezbu i odakle je to vreme. */
private fun restNote(ex: Exercise, rest: Pair<Int, ExerciseRest.From>): String? {
    val t = RestTimer.mmss(rest.first)
    return when (rest.second) {
        ExerciseRest.From.USER -> tr("Za ${ex.name} odmor $t, tvoje vreme", "Rest for ${ex.name} $t, your time")
        ExerciseRest.From.COACH -> tr("Za ${ex.name} odmor $t, predlog coacha", "Rest for ${ex.name} $t, Coach suggestion")
        ExerciseRest.From.TABLE -> tr("Za ${ex.name} odmor $t", "Rest for ${ex.name} $t")
        ExerciseRest.From.DEFAULT -> null
    }
}

/** "0", "1", "2", "3+". */
private fun rirLabel(r: Int) = if (r >= 3) "3+" else "$r"

/** Posle stikliranog seta: koliko je jos ponavljanja moglo (RIR). Dodir sacuva i sakrije pitanje. */
@Composable
private fun RirAsk(current: Int?, onPick: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(Ds.s1).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(tr("Koliko si još mogao?", "How many more could you do?"), fontSize = 14.sp, color = Ds.sub)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (0..3).forEach { v ->
                val on = current == v
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (on) Accent else Ds.s2)
                        .clickable { onPick(v) },
                    contentAlignment = Alignment.Center,
                ) { Text(rirLabel(v), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Ds.ink) }
            }
        }
    }
}

@Composable
private fun NumField(value: String, hint: String, decimal: Boolean, ink: Color, modifier: Modifier, next: Boolean = false, onChange: (String) -> Unit) {
    val style = TextStyle(fontFamily = Manrope, color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    BasicTextField(
        value = value,
        onValueChange = { v ->
            val clean = v.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }.take(6)
            // kg do 999.x, ponavljanja do 999 (inace bi se set sacuvao bez vrednosti)
            val n = clean.replace(',', '.').toDoubleOrNull()
            if (n == null || n < 1000) onChange(clean)
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(Accent),
        // kg -> "Dalje" prelazi na ponavljanja, ponavljanja -> "Gotovo" sklanja tastaturu
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = if (next) ImeAction.Next else ImeAction.Done),
        modifier = modifier.padding(end = 8.dp),
        decorationBox = { inner ->
            Box(Modifier.height(40.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint.ifEmpty { "—" }, style = style.copy(color = Ds.faint))
                inner()
            }
        },
    )
}

/** Donja traka: odmor koji tece (dodir otvara tajmer), ili sledeci set. */
@Composable
private fun RestBar(now: Long, upNextValue: String, idleSec: Int, exerciseId: String?, onOpen: () -> Unit, modifier: Modifier) {
    val resting = RestTimer.active(now)
    val rem = RestTimer.remainingSec(now)
    val frac = if (resting && RestTimer.totalSec > 0) rem.toFloat() / RestTimer.totalSec else 0f
    val animFrac by animateFloatAsState(frac, tween(1000), label = "rest")
    Box(
        modifier.fillMaxWidth().height(64.dp).shadow(16.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp)).background(Ds.s2),
    ) {
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(animFrac).height(3.dp).background(Accent))
        Row(Modifier.fillMaxSize().padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("Odmor", "Rest"), fontSize = 13.sp, color = Ds.sub)
                Text(RestTimer.mmss(if (resting) rem else idleSec), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("+15s", Ds.s3, Ds.ink) { RestTimer.add(15) }
                Pill(if (resting) tr("Preskoči", "Skip") else tr("Kreni", "Start"), Ds.ink, Ds.bg) {
                    if (resting) RestTimer.skip() else RestTimer.start(idleSec, exerciseId)
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, bg: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink)
    }
}

/** Tajmer odmora preko celog ekrana. */
@Composable
private fun RestFullScreen(now: Long, title: String, elapsedSec: Long, upNext: Pair<String, String>, restNote: String?, onClose: () -> Unit, onDefault: () -> Unit) {
    val rem = RestTimer.remainingSec(now)
    val total = RestTimer.totalSec.coerceAtLeast(1)
    val frac by animateFloatAsState(rem.toFloat() / total, tween(1000), label = "ring")
    val track = Ds.s2
    Box(
        Modifier.fillMaxSize().background(Ds.bg).clickable(remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Filled.KeyboardArrowDown, tr("Zatvori", "Close"), Ds.s1, onClose)
                Text(title, Modifier.weight(1f).padding(horizontal = 8.dp), fontSize = 15.sp, color = Ds.sub, textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hms(elapsedSec), Modifier.width(52.dp), fontSize = 15.sp, color = Ds.sub, textAlign = TextAlign.End)
            }
            Box(Modifier.padding(top = 64.dp).size(300.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 6.dp.toPx()
                    val inset = w / 2 + 4.dp.toPx()
                    val sz = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
                    val tl = Offset(inset, inset)
                    drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w))
                    if (frac > 0f) drawArc(Accent, -90f, 360f * frac, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("ODMOR", "REST"), fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.78.sp, color = Ds.sub)
                    Text(RestTimer.mmss(rem), fontSize = 84.sp, fontWeight = FontWeight.Light, letterSpacing = (-3.36).sp, lineHeight = 88.sp, color = Ds.ink)
                    Text(tr("od ${RestTimer.mmss(total)}", "of ${RestTimer.mmss(total)}"), fontSize = 15.sp, color = Ds.faint)
                    restNote?.let { Text(it, Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp), fontSize = 13.sp, color = Ds.sub, textAlign = TextAlign.Center) }
                    Row(
                        Modifier.padding(top = 10.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onDefault).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tr("Podrazumevano ${RestTimer.mmss(RestTimer.defaultSec)}", "Default ${RestTimer.mmss(RestTimer.defaultSec)}"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                        Icon(Icons.Outlined.Edit, tr("Promeni", "Change"), Modifier.size(13.dp), tint = Ds.aText)
                    }
                }
            }
            Row(Modifier.padding(top = 44.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleBtn("−15") { RestTimer.subtract(15) }
                Box(
                    Modifier.height(68.dp).clip(RoundedCornerShape(34.dp)).background(Accent).clickable { RestTimer.skip(); onClose() }.padding(horizontal = 40.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(tr("Preskoči odmor", "Skip rest"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
                CircleBtn("+15") { RestTimer.add(15) }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ds.s1)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Sledeće", "Up next"), fontSize = 13.sp, color = Ds.sub, maxLines = 1)
                    Text(upNext.first, fontSize = 13.sp, color = Ds.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(upNext.second, Modifier.padding(top = 4.dp), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(tr("Izmeni", "Edit"), Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose).padding(4.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
        }
    }
}

@Composable
private fun CircleBtn(text: String, onClick: () -> Unit) {
    Box(Modifier.size(68.dp).clip(CircleShape).background(Ds.s1).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
    }
}

/** Izbor podrazumevanog odmora (isti list kao u Podešavanjima). */
@Composable
fun RestDefaultSheet(onPick: (Int) -> Unit) {
    val cur = RestTimer.defaultSec
    Column(Modifier.padding(bottom = 34.dp)) {
        Text(tr("Podrazumevani odmor", "Default rest"), Modifier.fillMaxWidth().padding(top = 8.dp, start = 24.dp, end = 24.dp, bottom = 4.dp),
            fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink, textAlign = TextAlign.Center)
        Text(tr("Pokreće se sam kad stikliraš set.", "Starts automatically when you check off a set."),
            Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 16.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub, textAlign = TextAlign.Center)
        Column(Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp)).background(Ds.s1)) {
            RestTimer.OPTIONS.forEachIndexed { i, v ->
                Row(Modifier.fillMaxWidth().height(52.dp).clickable { onPick(v) }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(RestTimer.mmss(v), Modifier.weight(1f), fontSize = 16.sp, color = Ds.ink)
                    if (v == cur) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = Accent)
                }
                if (i < RestTimer.OPTIONS.size - 1) HorizontalDivider(thickness = 1.dp, color = Ds.line)
            }
        }
    }
}

/** Pregled posle "Završi": rekord, brojke, misici, azuriranje plana, pa cuvanje u Dnevnik. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryContent(
    name: String, elapsedSec: Long, sets: List<WorkoutSet>, byId: Map<String, Exercise>, workoutId: String, startedAt: Long,
    planUpdate: PlanUpdate?, updatePlan: Boolean, targets: Map<String, RoutineExercise>,
    onTogglePlan: () -> Unit, onClose: () -> Unit, onSave: () -> Unit, onDiscard: () -> Unit,
) {
    val db = TreningApp.instance.db
    val allWorkouts by remember { db.workouts().observeFinished() }.collectAsStateWithLifecycle(emptyList())
    val allSets by remember { db.workouts().observeAllDoneSets() }.collectAsStateWithLifecycle(emptyList())
    val logged = sets.filter(WorkoutMath::isLogged)
    val working = logged.filter(WorkoutMath::isWorking)
    val done = logged.size
    val empty = sets.size - done
    // Rekord: trenutni trening se racuna kao da je zavrsen.
    val pr = remember(allWorkouts, allSets, sets) {
        val me = com.vukos.trening.data.Workout(id = workoutId, name = name, startedAt = startedAt, finishedAt = System.currentTimeMillis())
        ExerciseStats.newRecords(workoutId, allWorkouts.filter { it.id != workoutId } + me, allSets.filter { it.workoutId != workoutId } + logged.map { it.copy(done = true) })
            .firstOrNull { it.kind == ExerciseMetric.HEAVIEST.label }
    }
    // Coach: saveti za vezbe iz ovog treninga (tezina, pauza, plato).
    val nextTips = remember(allWorkouts, allSets, sets, byId) {
        val me = com.vukos.trening.data.Workout(id = workoutId, name = name, startedAt = startedAt, finishedAt = System.currentTimeMillis())
        com.vukos.trening.data.Coach.nextTime(me, sets, byId, targets.toMap(), allWorkouts, allSets)
    }
    var tipInfo by remember { mutableStateOf<com.vukos.trening.data.CoachTip?>(null) }
    // Online coach: saveti posle treninga (jednom po treningu), umesto lokalnih.
    val aiEnabled = com.vukos.trening.data.CoachStore.enabled
    var aiTips by remember { mutableStateOf(com.vukos.trening.data.CoachStore.nextTime(workoutId)) }
    LaunchedEffect(workoutId, aiEnabled) {
        if (aiEnabled && aiTips == null && sets.any(WorkoutMath::isWorking) && com.vukos.trening.data.CoachStore.online()) {
            val me = com.vukos.trening.data.Workout(id = workoutId, name = name, startedAt = startedAt, finishedAt = System.currentTimeMillis())
            aiTips = runCatching { com.vukos.trening.data.CoachStore.fetchNextTime(me, sets) }.getOrNull()
        }
    }
    val goal = remember { TreningApp.instance.settings.weeklyGoal }
    val today = LocalDate.now()
    // Dani sa treningom ove nedelje, ukljucujuci danas (vise treninga istog dana je jedan).
    val weekDone = (allWorkouts.filter { it.id != workoutId }.map { JournalStats.dateOf(it) }
        .filter { TrainingStats.weekStart(it) == TrainingStats.weekStart(today) }.toSet() + today).size
    val vol = WorkoutMath.volume(logged)
    val muscles = logged.mapNotNull { byId[it.exerciseId]?.primaryMuscle?.takeIf { m -> m.isNotBlank() } }.distinct()
        .map { m -> (muscleLabels[m] ?: m).replaceFirstChar { it.uppercase() } }

    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind {
            // Narandzasti sjaj iza naslova (samo se crta, ne zauzima mesto).
            drawCircle(Brush.radialGradient(listOf(Accent.copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width / 2, 30.dp.toPx()), radius = 260.dp.toPx()),
                radius = 260.dp.toPx(), center = Offset(size.width / 2, 30.dp.toPx()))
        }.statusBarsPadding().navigationBarsPadding(),
    ) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.height(40.dp).fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Box(
                    Modifier.offset(x = 8.dp).size(40.dp).clip(CircleShape).background(Color(0x29808080)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, tr("Nazad na trening", "Back to workout"), Modifier.size(18.dp), tint = Ds.ink) }
            }
            com.vukos.trening.ui.common.Kicker(tr("Trening završen", "Session complete"), Ds.aText, Modifier.padding(top = 12.dp))
            val fs = com.vukos.trening.ui.common.titleSize(name, 40)
            Text(name, Modifier.padding(top = 8.dp), fontSize = fs, fontWeight = FontWeight.Bold, letterSpacing = (fs.value * -0.03f).sp,
                lineHeight = (fs.value * 1.08f).sp, style = TextStyle(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading), color = Ds.ink)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                com.vukos.trening.ui.common.IconText(Icons.Outlined.CalendarToday, today.srLong().replaceFirstChar { it.uppercase() }, Ds.sub, fontSize = 15.sp)
                com.vukos.trening.ui.common.IconText(Icons.Filled.Schedule, "${(elapsedSec / 60).coerceAtLeast(1)} min", Ds.sub, fontSize = 15.sp)
            }
        }
        pr?.let { hit ->
            run {
                val best = logged.filter { it.exerciseId == hit.exerciseId && it.setType != SetType.WARMUP }.maxByOrNull { it.weightKg ?: 0.0 }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Ds.s1)
                        .border(1.dp, Accent.copy(alpha = 0.3f), RoundedCornerShape(28.dp)).padding(22.dp),
                ) {
                    Text(tr("Novi lični rekord", "New personal record"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                    Text(byId[hit.exerciseId]?.name ?: "?", Modifier.padding(top = 10.dp), fontSize = 17.sp, color = Ds.ink)
                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(WorkoutMath.fmtKg(hit.value), fontSize = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.32).sp, color = Ds.ink)
                        Text("kg × ${best?.reps ?: "-"}", Modifier.padding(bottom = 8.dp), fontSize = 17.sp, color = Ds.sub)
                        Spacer(Modifier.weight(1f))
                        Text("+${WorkoutMath.fmtKg(hit.value - hit.previous)} kg", Modifier.padding(bottom = 8.dp), fontSize = 14.sp, color = Ds.sub)
                    }
                }
            }
        }
        run {
            val tiles = listOf(
                (if (vol >= 1000) "${WorkoutMath.fmtKg(Math.round(vol / 100.0) / 10.0)} t" else "${WorkoutMath.fmtKg(vol)} kg") to tr("volumen", "volume"),
                "${working.size}" to tr("radnih setova", "working sets"),
                "${working.sumOf { it.reps ?: 0 }}" to tr("ponavljanja", "reps"),
                "${weekDone.coerceAtMost(goal.coerceAtLeast(1))}/$goal" to tr("nedeljni cilj", "weekly goal"),
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                tiles.chunked(2).forEach { rowTiles ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowTiles.forEach { (v, l) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Ds.s1).padding(horizontal = 18.dp, vertical = 14.dp)) {
                                Text(v, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.52).sp, color = Ds.ink, maxLines = 1)
                                Text(l, Modifier.padding(top = 2.dp), fontSize = 14.sp, color = Ds.sub)
                            }
                        }
                    }
                }
            }
        }
        if (muscles.isNotEmpty()) run {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                muscles.forEach { m ->
                    Box(Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Ds.s1).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text(m, fontSize = 14.sp, color = Ds.sub)
                    }
                }
            }
        }
        val ai = aiTips?.takeIf { it.isNotEmpty() }
        if (ai != null) run {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).padding(start = 18.dp, end = 6.dp, top = 14.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, null, Modifier.size(13.dp), tint = Ds.aText)
                    Text(tr("Za sledeći put", "For next time"), fontSize = 13.sp, color = Ds.sub)
                }
                ai.forEach { t ->
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.text, fontSize = 13.sp, lineHeight = 18.sp, color = Ds.sub)
                        }
                        com.vukos.trening.ui.coach.InfoButton {
                            tipInfo = com.vukos.trening.ui.coach.tipInfo(t)
                        }
                    }
                    t.change?.let { com.vukos.trening.ui.coach.PlanChangeCard(it, Modifier.padding(top = 8.dp, end = 12.dp)) }
                }
            }
        } else if (nextTips.isNotEmpty()) run {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).padding(start = 18.dp, end = 6.dp, top = 14.dp, bottom = 10.dp)) {
                Text(tr("Za sledeći put", "For next time"), fontSize = 13.sp, color = Ds.sub)
                nextTips.forEach { t ->
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.text, fontSize = 13.sp, lineHeight = 18.sp, color = Ds.sub)
                        }
                        com.vukos.trening.ui.coach.InfoButton { tipInfo = t }
                    }
                }
            }
        }
        if (done > 0 && planUpdate != null) run {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).clickable(onClick = onTogglePlan).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Ažuriraj plan „$name“", "Update plan “$name”"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    planChanges(planUpdate, byId).forEach {
                        Text(it, Modifier.padding(top = 2.dp), fontSize = 13.sp, lineHeight = 18.sp, color = Ds.sub)
                    }
                }
                IosSwitch(updatePlan)
            }
        }
        val note = when {
            done == 0 -> tr("Nema unetih setova. Upiši kilažu i ponavljanja bar za jedan set, ili odbaci trening.", "No sets logged. Enter weight and reps for at least one set, or discard the workout.")
            empty > 0 -> tr("Prazni setovi ($empty) se ne čuvaju.", "Empty sets ($empty) are not saved.")
            else -> null
        }
        note?.let { Text(it, Modifier.padding(horizontal = 4.dp), fontSize = 13.sp, lineHeight = 18.sp, color = Ds.sub) }
        // Dugme je uvek na dnu ekrana; skrol samo ako sadrzaj ne stane.
        Spacer(Modifier.weight(1f))
        run {
            if (done == 0) BigButton(tr("Odbaci trening", "Discard workout"), Ds.danger, Color.White, onDiscard)
            else BigButton(tr("Sačuvaj u dnevnik", "Save to journal"), Accent, Color.White) {
                com.vukos.trening.data.CoachStore.saveNotes(workoutId, logged.map { it.exerciseId }.distinct(), aiTips.orEmpty())
                onSave()
            }
        }
    }
}
    tipInfo?.let { com.vukos.trening.ui.coach.TipInfoSheet(it) { tipInfo = null } }
}

/** Prekidac u stilu dizajna (51×31). */
@Composable
fun IosSwitch(on: Boolean) {
    val x by androidx.compose.animation.core.animateDpAsState(if (on) 20.dp else 0.dp, tween(200), label = "sw")
    Box(Modifier.size(51.dp, 31.dp).clip(RoundedCornerShape(16.dp)).background(if (on) Accent else Ds.s3).padding(2.dp)) {
        Box(Modifier.offset(x = x).size(27.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** Opis izmena plana za pregled treninga. */
private fun planChanges(u: PlanUpdate, byId: Map<String, Exercise>): List<String> = buildList {
    fun n(id: String) = byId[id]?.name ?: "?"
    u.added.forEach { add("+ ${n(it)}") }
    u.removed.forEach { add("− ${n(it)}") }
    u.setChanges.forEach { (id, a, b) -> add(tr("${n(id)}: $a → $b setova", "${n(id)}: $a → $b sets")) }
    if (u.reordered) add(tr("novi redosled vežbi", "new exercise order"))
    add(tr("Kilaže iz ovog treninga postaju cilj", "Weights from this workout become the target"))
}

@Composable
private fun NoteDialog(exercise: Exercise, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(exercise.notes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Beleška: ${exercise.name}", "Note: ${exercise.name}"), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            androidx.compose.material3.OutlinedTextField(
                text, { text = it.take(300) }, placeholder = { Text(tr("npr. sedište na 4, uži hvat", "e.g. seat at 4, narrow grip")) },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(tr("Sačuvaj", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Otkaži", "Cancel")) } },
    )
}

/**
 * Zamena vezbe tokom treninga: 3 vezbe za isti misic (prvo one koje su vec radjene), bez onih koje smetaju.
 * Kad je u Coach pamti upisana povreda ili bol i Claude je povezan, coach bira medju kandidatima i kaze zasto.
 * "Nađi vežbu sam" otvara celu listu vezbi kao ranije.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwapSheet(
    current: Exercise,
    all: List<Exercise>,
    inWorkout: Set<String>,
    workoutId: String,
    planName: String?,
    onPick: (Exercise, Boolean) -> Unit,
    onList: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val db = TreningApp.instance.db
    val settings = TreningApp.instance.settings
    val injuries = settings.coachInjuries.trim()
    var counts by remember { mutableStateOf<Map<String, Int>?>(null) }
    LaunchedEffect(Unit) { counts = db.workouts().exerciseCounts().associate { it.exerciseId to it.n } }
    val candidates = remember(counts) {
        counts?.let { ExerciseSwap.candidates(current, all, it, com.vukos.trening.data.CoachStore.avoided(), inWorkout) }.orEmpty()
    }
    // Coach bira prema povredi (samo kad je nesto upisano i Claude je povezan).
    val useCoach = injuries.isNotEmpty() && com.vukos.trening.data.CoachStore.enabled && com.vukos.trening.data.CoachStore.online()
    var picked by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    LaunchedEffect(candidates, useCoach) {
        if (!useCoach || candidates.isEmpty()) return@LaunchedEffect
        picked = runCatching {
            com.vukos.trening.data.CoachAi.parseSwap(
                com.vukos.trening.data.CoachAiClient.call(
                    com.vukos.trening.data.CoachAi.swapPrompt(current, candidates, injuries, if (com.vukos.trening.i18n.Lang.en) "en" else "sr"),
                    com.vukos.trening.data.CoachAi.SWAP_SCHEMA,
                ),
                candidates.map { it.id }.toSet(),
            )
        }.getOrDefault(emptyList())
    }
    val byId = remember(candidates) { candidates.associateBy { it.id } }
    val coachList = picked?.mapNotNull { (id, why) -> byId[id]?.let { it to why } }?.takeIf { it.isNotEmpty() }
    val shown: List<Pair<Exercise, String?>> = coachList ?: candidates.take(3).map { it to null }
    // "Radio si ..." za vezbe koje su vec radjene.
    val last = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(shown.map { it.first.id }) {
        shown.forEach { (ex, _) ->
            if (ex.id in last) return@forEach
            val prev = db.workouts().previousSets(ex.id, workoutId).filter { it.setType != SetType.WARMUP }
            val top = prev.maxByOrNull { it.weightKg ?: 0.0 }
            last[ex.id] = when {
                top == null -> ""
                ex.trackType == com.vukos.trening.data.TrackType.WEIGHT && top.weightKg != null ->
                    tr("Radio si ${WorkoutMath.fmtKg(top.weightKg)} kg × ${top.reps ?: 0}", "You did ${WorkoutMath.fmtKg(top.weightKg)} kg × ${top.reps ?: 0}")
                else -> tr("Radio si ${top.reps ?: 0} ponavljanja", "You did ${top.reps ?: 0} reps")
            }
        }
    }
    var inPlan by remember { mutableStateOf(false) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = Ds.s2) {
        Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 34.dp)) {
            Text(tr("Zameni ${current.name}", "Replace ${current.name}"), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.44).sp, color = Ds.ink)
            Text(
                when {
                    coachList != null -> tr("Isti mišić, bez opterećenja za ono što ti smeta.", "Same muscle, without loading what bothers you.")
                    useCoach && picked == null -> tr("Coach bira vežbe prema onome što ti smeta.", "Coach is picking exercises around what bothers you.")
                    else -> tr("Isti mišić i sličan pokret. Prvo one koje si već radio.", "Same muscle and a similar movement. The ones you have done come first.")
                },
                Modifier.padding(top = 6.dp, bottom = 6.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub,
            )
            if (counts != null && shown.isEmpty()) Text(
                tr("Nema druge vežbe za ovaj mišić.", "No other exercise for this muscle."),
                Modifier.padding(vertical = 12.dp), fontSize = 15.sp, color = Ds.sub,
            )
            shown.forEach { (ex, why) ->
                val sub = why ?: last[ex.id]?.takeIf { it.isNotEmpty() }
                    ?: listOfNotNull(com.vukos.trening.data.muscleLabels[ex.primaryMuscle], com.vukos.trening.data.equipmentLabels[ex.equipment]).joinToString(", ")
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(ex, inPlan) }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(ex.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                        if (sub.isNotEmpty()) Text(sub, Modifier.padding(top = 2.dp), fontSize = 13.sp, lineHeight = 18.sp, color = Ds.sub)
                    }
                    Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
                }
                HorizontalDivider(thickness = 1.dp, color = Ds.line)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onList(inPlan) }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tr("Nađi vežbu sam", "Find an exercise yourself"), Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
            }
            planName?.let { plan ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).clickable { inPlan = !inPlan }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tr("Zameni i u planu $plan", "Replace in $plan too"), Modifier.weight(1f), fontSize = 15.sp, color = Ds.ink)
                    IosSwitch(inPlan)
                }
                Text(
                    if (inPlan) tr("Uključeno: vežba se menja i u planu.", "On: the exercise changes in the plan too.")
                    else tr("Isključeno: zamena važi samo za danas.", "Off: the swap is for today only."),
                    fontSize = 12.sp, color = Ds.sub,
                )
            }
        }
    }
}


/** Pitanje pre treninga: san, energija i upala misica koji se danas rade. San se predlaze iz Health Connect ako postoji. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadinessSheet(muscles: String, onDone: (Int, Int, Int, Int?) -> Unit, onSkip: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var sleep by remember { mutableStateOf<Int?>(null) }
    var energy by remember { mutableStateOf<Int?>(null) }
    var sore by remember { mutableStateOf<Int?>(null) }
    var sleepMin by remember { mutableStateOf<Int?>(null) }
    val hc = remember { com.vukos.trening.health.Steps.available(ctx) }
    var sleepGranted by remember { mutableStateOf(true) }
    var check by remember { mutableIntStateOf(0) }
    val sleepPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
    ) { check++ }
    LaunchedEffect(check) {
        if (!hc) return@LaunchedEffect
        sleepGranted = com.vukos.trening.health.Sleep.granted(ctx)
        if (sleepGranted) {
            sleepMin = com.vukos.trening.health.Sleep.lastNightMinutes(ctx)
            if (sleep == null) sleep = com.vukos.trening.data.Readiness.sleepFromMinutes(sleepMin)
        }
    }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onSkip, sheetState = state, containerColor = Ds.s2) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 34.dp)) {
            Text(tr("Kako si danas?", "How do you feel today?"), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.44).sp, color = Ds.ink)
            Text(tr("Coach prilagođava današnji trening.", "Coach adjusts today's workout."), Modifier.padding(top = 6.dp), fontSize = 14.sp, color = Ds.sub)
            ReadyRow(tr("San", "Sleep"), sleepMin?.let { tr("Sa sata: ${it / 60} h ${it % 60} min", "From your watch: ${it / 60} h ${it % 60} min") },
                listOf(tr("Loše", "Poor"), tr("Srednje", "OK"), tr("Dobro", "Good")), sleep) { sleep = it }
            if (hc && !sleepGranted) Text(tr("Uzmi san sa sata", "Get sleep from your watch"),
                Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable { sleepPermission.launch(com.vukos.trening.health.Sleep.permissions) }.padding(vertical = 4.dp),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
            ReadyRow(tr("Energija", "Energy"), null, listOf(tr("Malo", "Low"), tr("Srednje", "OK"), tr("Puno", "High")), energy) { energy = it }
            ReadyRow(tr("Upala mišića za danas", "Soreness in today's muscles"), muscles.ifEmpty { null },
                listOf(tr("Nema", "None"), tr("Malo", "A little"), tr("Jako", "A lot")), sore) { sore = it }
            val ready = sleep != null && energy != null && sore != null
            Box(
                Modifier.padding(top = 24.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                    .background(if (ready) Accent else Ds.s3).clickable(enabled = ready) { onDone(sleep!!, energy!!, sore!!, sleepMin) },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Kreni", "Start"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (ready) Color.White else Ds.faint) }
            Text(tr("Preskoči", "Skip"), Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onSkip).padding(6.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.sub)
        }
    }
}

@Composable
private fun ReadyRow(title: String, sub: String?, options: List<String>, selected: Int?, onPick: (Int) -> Unit) {
    Column(Modifier.padding(top = 20.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
        sub?.let { Text(it, Modifier.padding(top = 2.dp), fontSize = 13.sp, color = Ds.sub) }
        Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, o ->
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (selected == i) Accent else Ds.s3).clickable { onPick(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(o, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (selected == i) Color.White else Ds.ink) }
            }
        }
    }
}

/** Kartica na vrhu treninga kad je bar jedan odgovor los: predlog laksi trening danas. */
@Composable
private fun LighterCard(r: com.vukos.trening.data.Readiness, onApply: () -> Unit, onNormal: () -> Unit) {
    val why = listOfNotNull(
        tr("loš san", "poor sleep").takeIf { r.sleep == 0 },
        tr("malo energije", "low energy").takeIf { r.energy == 0 },
        tr("jaka upala mišića", "very sore muscles").takeIf { r.soreness == 2 },
    ).joinToString(", ").replaceFirstChar { it.uppercase() }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1).padding(18.dp)) {
        Text(tr("Danas lakše", "Lighter today"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
        Text(tr("$why. Predlog: jedan set manje po vežbi i 5% manja težina.", "$why. Suggestion: one set less per exercise and 5% less weight."),
            Modifier.padding(top = 6.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(Accent).clickable(onClick = onApply), contentAlignment = Alignment.Center) {
                Text(tr("Primeni", "Apply"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(Ds.s2).clickable(onClick = onNormal), contentAlignment = Alignment.Center) {
                Text(tr("Radim normalno", "Train as usual"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
            }
        }
    }
}
