package com.vukos.trening.ui.coach

import com.vukos.trening.i18n.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vukos.trening.TreningApp
import kotlinx.coroutines.launch
import com.vukos.trening.data.Coach
import com.vukos.trening.data.CoachTip
import com.vukos.trening.ui.theme.Ds
import java.time.LocalDate

/** Nedeljni saveti iz baze (racunaju se na telefonu). */
@Composable
fun rememberWeeklyTips(): List<CoachTip> = rememberWeeklyTipsOrNull().orEmpty()

/** Saveti, ili null dok se podaci jos ucitavaju (da se ne pokaze lazno "nema saveta"). */
@Composable
fun rememberWeeklyTipsOrNull(): List<CoachTip>? {
    val db = TreningApp.instance.db
    val workoutsOrNull by remember { db.workouts().observeFinished() }.collectAsStateWithLifecycle(null)
    val setsOrNull by remember { db.workouts().observeAllDoneSets() }.collectAsStateWithLifecycle(null)
    val exercisesOrNull by remember { db.exercises().observeAll() }.collectAsStateWithLifecycle(null)
    val workouts = workoutsOrNull ?: return null
    val sets = setsOrNull ?: return null
    val exercises = exercisesOrNull ?: return null
    val body by remember { db.body().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val food by remember { db.food().observeRecent() }.collectAsStateWithLifecycle(emptyList())
    val lang = com.vukos.trening.i18n.Lang.code
    val deload = com.vukos.trening.data.DeloadStore.version
    return remember(workouts, sets, exercises, body, food, lang, deload) {
        val tips = Coach.weekly(LocalDate.now(), workouts, sets, exercises.associateBy { it.id }, body, food)
        // Predlog lakše nedelje samo dok nije prihvacen ili skoro odbijen; prihvacena nedelja ima svoj savet na vrhu.
        listOfNotNull(com.vukos.trening.data.DeloadStore.tip()) +
            tips.filter { it.id != "deload" || com.vukos.trening.data.DeloadStore.canSuggest() }
    }
}

/**
 * Poseban predlog koji tog dana zauzima ceo Coach ekran: lakša nedelja (Hoću / Neću) ili bolji plan za danas.
 * Sutra, ako nema novog predloga, ekran se vraca na Najvažnije i redove saveta.
 */
@Composable
fun rememberSpecialTip(tips: List<CoachTip>): CoachTip? = rememberSpecialTipLoaded(tips).second

/** (ucitano, poseban predlog): dok se podaci ucitavaju prvo je false. */
@Composable
fun rememberSpecialTipLoaded(tips: List<CoachTip>): Pair<Boolean, CoachTip?> {
    val db = TreningApp.instance.db
    val workoutsOrNull by remember { db.workouts().observeFinished() }.collectAsStateWithLifecycle(null)
    val setsOrNull by remember { db.workouts().observeAllDoneSets() }.collectAsStateWithLifecycle(null)
    val exercisesOrNull by remember { db.exercises().observeAll() }.collectAsStateWithLifecycle(null)
    val routinesOrNull by remember { db.routines().observeAll() }.collectAsStateWithLifecycle(null)
    val itemsOrNull by remember { db.routines().observeAllExercises() }.collectAsStateWithLifecycle(null)
    val workouts = workoutsOrNull.orEmpty(); val sets = setsOrNull.orEmpty(); val exercises = exercisesOrNull.orEmpty()
    val routines = routinesOrNull.orEmpty(); val items = itemsOrNull.orEmpty()
    val loaded = listOf(workoutsOrNull, setsOrNull, exercisesOrNull, routinesOrNull, itemsOrNull).all { it != null }
    val lang = com.vukos.trening.i18n.Lang.code
    val today = remember(workouts, sets, exercises, routines, items, lang) {
        Coach.today(LocalDate.now(), routines, items, workouts, sets, exercises.associateBy { it.id })
    }
    // Beleske iz Dnevnika: Claude procita one koje jos nije (ako je povezan), pa coach sutra pita kako si.
    val nv = com.vukos.trening.data.NoteStore.version
    val notes = remember(nv) { com.vukos.trening.data.NoteStore.all() }
    LaunchedEffect(nv) { notes.filter { !it.coachRead && it.day >= LocalDate.now().minusDays(3).toEpochDay() }.forEach { com.vukos.trening.data.NoteStore.read(it.id) } }
    val note = remember(notes, lang) { com.vukos.trening.data.Notes.special(notes, LocalDate.now()) }
    // Napredak: plan koji je postao lak (posle svaka 3 treninga tog plana).
    val pv = com.vukos.trening.data.ProgressStore.version
    val progress = remember(workouts, sets, exercises, routines, items, lang, pv, com.vukos.trening.data.CoachStore.enabled) {
        com.vukos.trening.data.Progression.tip(routines, items, workouts, sets, exercises.associateBy { it.id },
            com.vukos.trening.data.ProgressStore::seen, com.vukos.trening.data.CoachStore.enabled)
    }
    return loaded to (note ?: tips.firstOrNull { it.id == "deload" } ?: progress ?: today)
}

/** Red na dnu plocice "Ova nedelja": koliko saveta ima, dodir otvara Coach ekran. */
@Composable
fun CoachLine(count: Int, onClick: () -> Unit, special: CoachTip? = null) {
    androidx.compose.material3.HorizontalDivider(Modifier.padding(top = 14.dp), thickness = 1.dp, color = Ds.line)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Lightbulb, null, Modifier.size(16.dp), tint = Ds.aText)
        Text(
            when {
                special?.id?.startsWith("note") == true -> tr("Coach ima update za tebe", "Coach has an update for you")
                special?.id == "deload" -> tr("Coach predlaže lakšu nedelju", "Coach suggests a lighter week")
                special?.id?.startsWith("prog_") == true -> tr("Coach: vreme je za napredak", "Coach: time to progress")
                special?.id == "today" -> tr("Coach predlaže današnji trening", "Coach suggests today's workout")
                count == 0 -> tr("Coach nema novih saveta", "No new tips from Coach")
                else -> tr("Coach ima ${Coach.countText(count)}", "Coach has ${Coach.countText(count)}")
            },
            Modifier.weight(1f), fontSize = 14.sp, color = Ds.ink,
        )
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
    }
}

/** Ikonica teme saveta. */
private fun tipIcon(id: String): androidx.compose.ui.graphics.vector.ImageVector = when {
    id == "frequency" -> Icons.Filled.Repeat
    id.startsWith("volume") -> Icons.Filled.Layers
    id == "protein" -> Icons.Outlined.Restaurant
    id.startsWith("weight") -> Icons.Outlined.MonitorWeight
    id == "failure" -> Icons.Outlined.Bolt
    id == "deload" -> Icons.Outlined.BatteryChargingFull
    else -> Icons.Outlined.CalendarToday
}

/** Coach ekran: nedeljni saveti, razlog i izvor na ikonicu. */
@Composable
fun CoachScreen(onBack: () -> Unit) {
    val tipsOrNull = rememberWeeklyTipsOrNull()
    val tips = tipsOrNull.orEmpty()
    var info by remember { mutableStateOf<CoachTip?>(null) }
    var ask by remember { mutableStateOf(false) }
    var askText by remember { mutableStateOf("") }
    var refresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().background(Ds.bg).statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Ds.s1).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.ChevronLeft, tr("Nazad", "Back"), Modifier.size(20.dp), tint = Ds.ink)
            }
            // Osvezi: coach ponovo cita podatke i daje nove savete (jedan zahtev).
            if (com.vukos.trening.data.CoachStore.enabled) Box(
                Modifier.size(40.dp).clip(CircleShape).background(Ds.s1).clickable { refresh++ }, contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Refresh, tr("Osveži savete", "Refresh tips"), Modifier.size(18.dp), tint = Ds.ink) }
        }
        Text("Coach", Modifier.padding(top = 8.dp, bottom = 4.dp), fontSize = 34.sp, fontWeight = FontWeight.Bold,
            letterSpacing = (-0.68).sp, color = Ds.ink)
        // "Pitaj Coach" uvek na istom mestu, ispod naslova, da ne skace kad saveti stignu.
        if (com.vukos.trening.data.CoachStore.enabled) AskCoachRow { ask = true }
        val (loaded, special) = rememberSpecialTipLoaded(tips)
        // Jedan kostur dok se podaci ucitavaju, pa sadrzaj.
        if (!loaded || tipsOrNull == null) Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(26.dp)).background(Ds.s1))
        else if (special != null) SpecialTip(special, onInfo = { info = it }, onAsk = { askText = it; ask = true })
        else {
            // Online saveti (kad su ukljuceni i stigli) zamenjuju lokalne, da isti savet ne bude dva puta.
            val aiShown = OnlineCoachSection(tips.size, refresh, onInfo = { info = it }, onAsk = { ask = true })
            if (!aiShown) LocalTips(tips) { info = it }
        }
    }
    info?.let { TipInfoSheet(it) { info = null } }
    if (ask) AskCoachSheet(prefill = askText, autoSend = askText.isNotEmpty()) { ask = false; askText = "" }
}

/** Lokalni saveti: najvazniji je velika kartica na vrhu, ostali su kratki redovi ispod. */
@Composable
private fun LocalTips(tips: List<CoachTip>, onInfo: (CoachTip) -> Unit) {
    if (tips.isEmpty()) {
        Text(tr("Za sada nema saveta. Nastavi ovako.", "No tips for now. Keep it up."), Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Ds.sub)
        return
    }
    val top = tips.first()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Ds.s1)
            .border(1.dp, com.vukos.trening.ui.theme.Accent.copy(alpha = 0.3f), RoundedCornerShape(26.dp))
            .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 20.dp),
    ) {
        com.vukos.trening.ui.common.Kicker(tr("Najvažnije", "Most important"), Ds.aText)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(top.title, Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.48).sp,
                lineHeight = 28.sp, color = Ds.ink)
            InfoButton { onInfo(top) }
        }
        Text(top.text, Modifier.padding(top = 6.dp, end = 12.dp), fontSize = 15.sp, lineHeight = 22.sp, color = Ds.sub)
    }
    if (tips.size > 1) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1)) {
        tips.drop(1).forEachIndexed { i, tip ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(start = 54.dp), thickness = 1.dp, color = Ds.line)
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
                Icon(tipIcon(tip.id), null, Modifier.padding(top = 2.dp).size(20.dp), tint = Ds.aText)
                Column(Modifier.weight(1f).padding(start = 18.dp)) {
                    Text(tip.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                    Text(tip.text, Modifier.padding(top = 2.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub)
                }
                InfoButton { onInfo(tip) }
            }
        }
    }
}

/** Poseban predlog: ista velika kartica kao Najvažnije; za lakšu nedelju i dugmad Hoću i Neću. */
@Composable
private fun SpecialTip(tip: CoachTip, onInfo: (CoachTip) -> Unit, onAsk: (String) -> Unit = {}) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Ds.s1)
            .border(1.dp, com.vukos.trening.ui.theme.Accent.copy(alpha = 0.3f), RoundedCornerShape(26.dp))
            .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 20.dp),
    ) {
        com.vukos.trening.ui.common.Kicker(tr("Najvažnije", "Most important"), Ds.aText)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tip.title, Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.48).sp,
                lineHeight = 28.sp, color = Ds.ink)
            InfoButton { onInfo(tip) }
        }
        Text(tip.text, Modifier.padding(top = 6.dp, end = 12.dp), fontSize = 15.sp, lineHeight = 22.sp, color = Ds.sub)
        if (tip.id.startsWith("note_ask:")) Row(Modifier.padding(top = 16.dp, end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val id = tip.id.substringAfter(":")
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(com.vukos.trening.ui.theme.Accent)
                    .clickable { com.vukos.trening.data.NoteStore.answer(id, better = true) },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Prošlo je", "It passed"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(Ds.s2)
                    .clickable { com.vukos.trening.data.NoteStore.answer(id, better = false) },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Još smeta", "Still bothers"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink) }
        }
        if (tip.id.startsWith("prog_")) Row(Modifier.padding(top = 16.dp, end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val easy = tip.id.startsWith("prog_easy:")
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(com.vukos.trening.ui.theme.Accent)
                    .clickable {
                        scope.launch {
                            if (easy) {
                                val plan = TreningApp.instance.db.routines().get(tip.id.substringAfter(":"))?.name ?: ""
                                com.vukos.trening.data.ProgressStore.markSeen(tip.id.substringAfter(":"))
                                onAsk(tr("Poboljšaj plan $plan", "Improve my plan $plan"))
                            } else com.vukos.trening.data.ProgressStore.apply(tip.id)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Text(if (easy) tr("Pojačaj", "Step it up") else tr("Dodaj u plan", "Add to plan"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(Ds.s2)
                    .clickable { scope.launch { com.vukos.trening.data.ProgressStore.planOf(tip.id)?.let { com.vukos.trening.data.ProgressStore.markSeen(it) } } },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Kasnije", "Later"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink) }
        }
        if (tip.id == "deload") Row(Modifier.padding(top = 16.dp, end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(com.vukos.trening.ui.theme.Accent)
                    .clickable { com.vukos.trening.data.DeloadStore.accept() },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Hoću", "Yes"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White) }
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp)).background(Ds.s2)
                    .clickable { com.vukos.trening.data.DeloadStore.decline() },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Neću", "No"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink) }
        }
    }
}

/** Diskretna ikonica koja otvara razlog i izvor saveta. */
@Composable
fun InfoButton(onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.Info, tr("Zašto", "Why"), Modifier.size(18.dp), tint = Ds.faint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipInfoSheet(tip: CoachTip, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = Ds.s2) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 36.dp)) {
            Text(tip.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.44).sp, color = Ds.ink,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(tip.why, Modifier.padding(top = 12.dp), fontSize = 15.sp, lineHeight = 22.sp, color = Ds.ink)
            if (tip.data.isNotBlank()) {
                Text(tr("Tvoji podaci", "Your data"), Modifier.padding(top = 20.dp), fontSize = 13.sp, color = Ds.sub)
                Text(tip.data, Modifier.padding(top = 4.dp), fontSize = 15.sp, lineHeight = 22.sp, color = Ds.ink)
            }
            val sources = tip.source.split("; ").filter { it.isNotBlank() }
            if (sources.isNotEmpty()) Text(if (sources.size > 1) tr("Izvori", "Sources") else tr("Izvor", "Source"),
                Modifier.padding(top = 20.dp), fontSize = 13.sp, color = Ds.sub)
            sources.forEach { Text(it, Modifier.padding(top = 4.dp), fontSize = 13.sp, lineHeight = 19.sp, color = Ds.sub) }
            // Saveti online coacha: uobicajena napomena za AI.
            if (tip.id == "ai") Text(AI_NOTE, Modifier.fillMaxWidth().padding(top = 18.dp), fontSize = 12.sp, lineHeight = 17.sp, color = Ds.faint,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
