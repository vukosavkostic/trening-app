package com.vukos.trening.ui.coach

import com.vukos.trening.i18n.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.collectAsState
import com.vukos.trening.data.AskUser
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vukos.trening.TreningApp
import com.vukos.trening.data.AiAnswer
import com.vukos.trening.data.AiTip
import com.vukos.trening.data.CoachAi
import com.vukos.trening.data.CoachAiClient
import com.vukos.trening.data.CoachStore
import com.vukos.trening.data.CoachTip
import com.vukos.trening.data.Fact
import com.vukos.trening.data.PlanChange
import com.vukos.trening.ui.theme.Accent
import com.vukos.trening.ui.theme.Ds
import kotlinx.coroutines.launch

/* ---------- Zajednicki delovi ---------- */

/** Uobicajena napomena uz savete i odgovore online coacha. */
val AI_NOTE: String get() = tr("AI može da pogreši. Proveri važne savete.", "AI can make mistakes. Check important advice.")

@Composable
private fun BackTitle(title: String, onBack: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Ds.s1).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.ChevronLeft, tr("Nazad", "Back"), Modifier.size(20.dp), tint = Ds.ink)
    }
    Text(title, Modifier.padding(top = 8.dp, bottom = 4.dp), fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, color = Ds.ink)
}

@Composable
private fun Pill(text: String, primary: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(if (primary) Accent else Ds.s3)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) Color.White else Color.White.copy(alpha = 0.5f), maxLines = 1) }
}

@Composable
private fun Row2(label: String, sub: String? = null, divider: Boolean = true, onClick: (() -> Unit)? = null, right: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp, color = Ds.ink)
            sub?.let { Text(it, Modifier.padding(top = 2.dp), fontSize = 13.sp, color = Ds.sub) }
        }
        right()
    }
    if (divider) HorizontalDivider(Modifier.padding(start = 18.dp), thickness = 1.dp, color = Ds.line)
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1)) { content() }
}

private fun cents(microUsd: Long): String {
    val c = microUsd / 10_000.0
    return if (c < 1) tr("manje od 1 centa", "under 1 cent") else {
        val n = Math.round(c).toInt()
        if (com.vukos.trening.i18n.Lang.en) "$n ${if (n == 1) "cent" else "cents"}"
        else "$n ${if (n % 10 == 1 && n % 100 != 11) "cent" else "centi"}"
    }
}

/* ---------- Podesavanja: online coach (A1) i kljuc (A3) ---------- */

@OptIn(ExperimentalMaterial3Api::class)
/** Claude: Anthropic kljuc, potrosnja i mesecni limit. Online coach se pojavljuje u Podesavanjima tek kad je kljuc sacuvan. */
@Composable
fun ClaudeSettingsScreen(onBack: () -> Unit, onHelp: () -> Unit) {
    val settings = TreningApp.instance.settings
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var hasKey by remember { mutableStateOf(settings.anthropicKey != null) }
    var keyInput by remember { mutableStateOf("") }
    var keyState by remember { mutableStateOf<Boolean?>(null) }
    var justSaved by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var limit by remember { mutableStateOf(settings.aiLimitCents) }
    val (calls, cost) = remember(CoachStore.version) { settings.aiUsage(CoachAiClient.month()) }
    val masked = remember(hasKey) { settings.anthropicKey?.let { k -> k.take(7) + "••••••••" + k.takeLast(4) } }

    Column(
        Modifier.fillMaxSize().background(Ds.bg).statusBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BackTitle("Claude", onBack)
        Text(tr("Anthropic ključ", "Anthropic key"), Modifier.padding(start = 16.dp, top = 10.dp), fontSize = 13.sp, color = Ds.sub)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).padding(18.dp)) {
            if (hasKey) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(masked ?: "", Modifier.weight(1f), fontSize = 16.sp, fontFamily = FontFamily.Monospace, color = Ds.ink, maxLines = 1)
                    when (keyState) {
                        true -> StatusChip(tr("Radi", "Works"), true)
                        false -> StatusChip(tr("Ne radi", "Not working"), false)
                        null -> Text(if (checking) tr("Proveravam", "Checking") else tr("Proveri", "Check"),
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !checking) {
                                checking = true
                                scope.launch { keyState = CoachAiClient.testKey(settings.anthropicKey ?: ""); checking = false }
                            }.padding(4.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                    }
                }
                if (justSaved) Text(tr("Online coach možeš da uključiš u Podešavanjima, u grupi Coach.", "You can turn on Online coach in Settings, under Coach."),
                    Modifier.padding(top = 10.dp), fontSize = 13.sp, color = Ds.sub)
            } else {
                Text(tr("Zalepi ključ sa platform.claude.com", "Paste a key from platform.claude.com"), fontSize = 13.sp, color = Ds.sub)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Ds.s2).padding(start = 14.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        keyInput, { keyInput = it.trim(); keyState = null }, singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, fontFamily = FontFamily.Monospace, color = Ds.ink),
                        cursorBrush = SolidColor(Accent),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                        decorationBox = { inner -> Box { if (keyInput.isEmpty()) Text("sk-ant-…", color = Ds.faint, fontSize = 16.sp); inner() } },
                    )
                    Text(tr("Zalepi", "Paste"), Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let { keyInput = it; keyState = null }
                    }.padding(6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                }
                Pill(if (checking) tr("Proveravam", "Checking") else tr("Sačuvaj ključ", "Save key"), true,
                    Modifier.padding(top = 12.dp).fillMaxWidth(), enabled = keyInput.startsWith("sk-ant-") && !checking) {
                    checking = true
                    scope.launch {
                        val ok = CoachAiClient.testKey(keyInput)
                        checking = false
                        if (ok) { settings.anthropicKey = keyInput; keyInput = ""; hasKey = true; keyState = true; justSaved = true }
                        else keyState = false
                    }
                }
                if (keyState == false) Text(tr("Ključ ne radi. Proveri da li je ceo zalepljen.", "The key does not work. Check that you pasted all of it."),
                    Modifier.padding(top = 8.dp), fontSize = 13.sp, color = Ds.danger)
            }
        }
        if (hasKey) Group {
            Row2(tr("Model", "Model")) { Text("Haiku 5.5", fontSize = 15.sp, color = Ds.sub) }
            Row2(tr("Ovaj mesec", "This month"), if (com.vukos.trening.i18n.Lang.en) "$calls requests" else "$calls zahteva") {
                Text(cents(cost), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
            }
            Row2(tr("Mesečni limit", "Monthly limit"), divider = false, onClick = {
                val opts = listOf(25, 50, 100, 200)
                limit = opts[(opts.indexOf(limit) + 1) % opts.size]; settings.aiLimitCents = limit
            }) { Text(cents(limit * 10_000L), fontSize = 15.sp, color = Ds.sub) }
        }
        Group {
            Row2(tr("Uputstvo korak po korak", "Step-by-step guide"), divider = false, onClick = onHelp) {
                Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
            }
        }
        if (hasKey) Text(tr("Ukloni ključ", "Remove key"),
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable {
                settings.anthropicKey = null; settings.onlineCoach = false; CoachStore.clearCache()
                hasKey = false; keyState = null; justSaved = false
            }.padding(12.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.danger,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Online coach: ukljucenje, cilj i sta coach pamti. Vidi se samo kad je Claude povezan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineCoachSettingsScreen(onBack: () -> Unit, onGoal: () -> Unit) {
    val settings = TreningApp.instance.settings
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var on by remember { mutableStateOf(settings.onlineCoach) }
    val hasKey = settings.anthropicKey != null
    var preview by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Ds.bg).statusBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BackTitle("Online coach", onBack)
        Group {
            Row2(
                tr("Online coach", "Online coach"),
                tr("Saveti koji povezuju više nedelja, pisani za tebe", "Tips that connect several weeks, written for you"),
                onClick = {
                    if (on) { on = false; settings.onlineCoach = false; CoachStore.clearCache() }
                    else if (hasKey) preview = true
                },
            ) { com.vukos.trening.ui.workout.IosSwitch(on) }
            Row2(tr("Cilj treninga", "Training goal"), divider = false, onClick = onGoal) {
                Text(CoachAi.goalLabel(settings.trainingGoal), fontSize = 15.sp, color = Ds.sub)
                Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
            }
        }
        CoachMemory()
    }

    if (preview) {
        var counts by remember { mutableStateOf<com.vukos.trening.data.CoachSummary?>(null) }
        LaunchedEffect(Unit) { counts = CoachStore.summary().first }
        ModalBottomSheet(onDismissRequest = { preview = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Ds.s2) {
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Online coach", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
                Text(tr("Pre prvog zahteva, ovo se šalje Anthropic-u:", "Before the first request, this is exactly what is sent to Anthropic:"),
                    fontSize = 15.sp, lineHeight = 21.sp, color = Ds.ink)
                val c = counts
                Group {
                    Row2(tr("Treninzi", "Workouts"), tr("Datum, trajanje, plan, beleška", "Date, length, plan, note")) {
                        Text(tr("${CoachAi.WEEKS} nedelja", "${CoachAi.WEEKS} weeks"), fontSize = 15.sp, color = Ds.sub)
                    }
                    Row2(tr("Setovi i pauze", "Sets and rests"), tr("Težina, ponavljanja, tip, pauza", "Weight, reps, type, rest")) {
                        Text(c?.let { tr("${it.sets} setova", "${it.sets} sets") } ?: "", fontSize = 15.sp, color = Ds.sub)
                    }
                    Row2(tr("Kilaža", "Body weight"), tr("Sva merenja", "All check-ins")) { Text(c?.let { tr("${it.checkIns} merenja", "${it.checkIns} check-ins") } ?: "", fontSize = 15.sp, color = Ds.sub) }
                    Row2(tr("Ishrana", "Food"), tr("Obroci i suplementi", "Meals and supplements")) {
                        Text(tr("${CoachAi.FOOD_DAYS} dana", "${CoachAi.FOOD_DAYS} days"), fontSize = 15.sp, color = Ds.sub)
                    }
                    Row2(tr("Beleške", "Notes"), tr("Uz trening, vežbu, plan i merenje", "On workouts, exercises, plans and check-ins")) {}
                    Row2(tr("Povrede i odgovori", "Injuries and answers"), tr("Šta si napisao i odgovorio coachu", "What you wrote and answered Coach")) {}
                    Row2(tr("Koraci", "Steps"), divider = false) { Text(c?.let { tr("${it.stepDays} dana", "${it.stepDays} days") } ?: "", fontSize = 15.sp, color = Ds.sub) }
                }
                Text(tr("Uslovi korišćenja Anthropic API-ja", "Anthropic API terms"),
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://www.anthropic.com/legal/commercial-terms"))) }
                    }.padding(vertical = 4.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(tr("Ne sada", "Not now"), false, Modifier.weight(1f)) { preview = false }
                    Pill(tr("Uključi", "Turn on"), true, Modifier.weight(1f)) { settings.onlineCoach = true; on = true; preview = false }
                }
            }
        }
    }
}

/** Povrede i ogranicenja (tekst korisnika) i ono sto coach pamti: odgovori na pitanja i vezbe koje smetaju. */
@Composable
private fun CoachMemory() {
    val settings = TreningApp.instance.settings
    var injuries by remember { mutableStateOf(settings.coachInjuries) }
    val answers = remember(CoachStore.version) { CoachStore.answers() }
    val avoided = remember(CoachStore.version) { CoachStore.avoided() }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(avoided) { names = avoided.associateWith { TreningApp.instance.db.exercises().get(it)?.name ?: "?" } }
    Text(tr("Povrede i ograničenja", "Injuries and limits"), Modifier.padding(start = 16.dp, top = 10.dp), fontSize = 13.sp, color = Ds.sub)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).padding(18.dp)) {
        Text(tr("Coach bira vežbe koje ih ne opterećuju", "Coach picks exercises that do not load them"), fontSize = 13.sp, color = Ds.sub)
        BasicTextField(
            injuries, { injuries = it.take(500); CoachStore.setInjuries(injuries) },
            textStyle = TextStyle(fontSize = 16.sp, color = Ds.ink), cursorBrush = SolidColor(Accent),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(Ds.s2).padding(14.dp),
            decorationBox = { inner -> Box { if (injuries.isEmpty()) Text(tr("Na primer: levo rame ispada", "For example: left shoulder dislocates"), color = Ds.faint, fontSize = 16.sp); inner() } },
        )
    }
    if (answers.isNotEmpty() || avoided.isNotEmpty()) {
        Text(tr("Coach pamti", "Coach remembers"), Modifier.padding(start = 16.dp, top = 10.dp), fontSize = 13.sp, color = Ds.sub)
        Group {
            val rows = answers.map { a -> Triple(a.question, a.answer) { CoachStore.forgetUserAnswer(a) } } +
                avoided.map { id -> Triple(names[id] ?: "", tr("Smeta mi", "Bothers me")) { CoachStore.avoid(id, false) } }
            rows.forEachIndexed { i, (label, value, remove) ->
                Row2(label, value, divider = i < rows.lastIndex) {
                    Text(tr("Ukloni", "Remove"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { remove() }.padding(4.dp),
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                }
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, ok: Boolean) {
    val col = if (ok) com.vukos.trening.ui.theme.Success else Ds.danger
    Row(Modifier.clip(RoundedCornerShape(13.dp)).background(col.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (ok) Icon(Icons.Filled.Check, null, Modifier.size(13.dp), tint = col)
        Text(text, fontSize = 12.sp, color = col)
    }
}

/* ---------- Cilj treninga (B1) ---------- */

@Composable
fun TrainingGoalScreen(onBack: () -> Unit) {
    val settings = TreningApp.instance.settings
    var goal by remember { mutableStateOf(settings.trainingGoal) }
    Column(
        Modifier.fillMaxSize().background(Ds.bg).statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BackTitle(tr("Cilj treninga", "Training goal"), onBack)
        CoachAi.GOALS.forEach { g ->
            val sel = g == goal
            val icon = when (g) {
                "strength" -> Icons.Outlined.FitnessCenter; "muscle" -> Icons.Outlined.LocalFireDepartment
                "fat_loss" -> Icons.Outlined.MonitorWeight; else -> Icons.Outlined.TrackChanges
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1)
                    .then(if (sel) Modifier.border(1.dp, Accent.copy(alpha = 0.4f), RoundedCornerShape(20.dp)) else Modifier)
                    .clickable { goal = g; settings.trainingGoal = g; CoachStore.clearCache() }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(icon, null, Modifier.size(20.dp), tint = if (sel) Ds.aText else Ds.sub)
                Column(Modifier.weight(1f)) {
                    Text(CoachAi.goalLabel(g), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                    Text(CoachAi.goalText(g), Modifier.padding(top = 2.dp), fontSize = 13.sp, color = Ds.sub)
                }
                Box(
                    Modifier.size(22.dp).clip(CircleShape).then(if (sel) Modifier.background(Accent) else Modifier.border(1.5.dp, Ds.faint, CircleShape)),
                    contentAlignment = Alignment.Center,
                ) { if (sel) Icon(Icons.Filled.Check, null, Modifier.size(14.dp), tint = Color.White) }
            }
        }
    }
}

/* ---------- Saveti sa dokazima (C2) i izmena plana (D1) ---------- */

@Composable
fun EvidenceRows(facts: List<Fact>, modifier: Modifier = Modifier) {
    Column(modifier) {
        facts.forEach { f ->
            HorizontalDivider(thickness = 1.dp, color = Ds.line)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(f.label, Modifier.weight(1f), fontSize = 14.sp, color = Ds.sub)
                Text(f.value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
            }
        }
    }
}

/** Izmena plana: stara vrednost precrtana, nova ispod, pa Odbij / Prihvati (posle prihvatanja: Vrati). */
@Composable
fun PlanChangeCard(change: PlanChange, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var info by remember(change) { mutableStateOf<Triple<String, String, String>?>(null) }
    LaunchedEffect(change) { info = CoachStore.describe(change) }
    val decision = remember(change, CoachStore.version) { CoachStore.decision(change) }
    val (name, before, after) = info ?: return
    if (decision == "declined") return
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s2).padding(14.dp)) {
        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
        if (decision == "accepted") {
            Text(after, Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Ds.ink)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Upisano u plan", "Saved to plan"), Modifier.weight(1f), fontSize = 13.sp, color = Ds.sub)
                Text(tr("Vrati", "Undo"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { CoachStore.undo(change) } }.padding(4.dp),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
            }
        } else {
            Text(before, Modifier.padding(top = 6.dp), fontSize = 14.sp, color = Ds.sub, textDecoration = TextDecoration.LineThrough)
            Text(after, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(tr("Odbij", "Decline"), false, Modifier.weight(1f)) { CoachStore.decline(change) }
                Pill(if (decision == "undone") tr("Prihvati ponovo", "Accept again") else tr("Prihvati", "Accept"), true, Modifier.weight(1f)) {
                    scope.launch { CoachStore.accept(change) }
                }
            }
        }
    }
}

/** Razlog saveta online coacha za list sa razlogom i izvorom. */
fun tipInfo(t: AiTip) = CoachTip("ai", t.title, t.text, t.why,
    t.sources.joinToString("; ").ifBlank { tr("Online coach (Claude), iz tvojih podataka", "Online coach (Claude), from your data") })

/** Savet online coacha sa podacima na kojima je zasnovan; prvi je veliki. */
@Composable
fun AiTipCard(tip: AiTip, big: Boolean, onInfo: (CoachTip) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(if (big) 26.dp else 22.dp)).background(Ds.s1)
            .then(if (big) Modifier.border(1.dp, Accent.copy(alpha = 0.3f), RoundedCornerShape(26.dp)) else Modifier)
            .padding(start = 20.dp, end = 8.dp, top = if (big) 18.dp else 10.dp, bottom = 16.dp),
    ) {
        if (big) com.vukos.trening.ui.common.Kicker(tr("Najvažnije", "Most important"), Ds.aText)
        Row(Modifier.padding(top = if (big) 4.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tip.title, Modifier.weight(1f), fontSize = if (big) 22.sp else 17.sp, fontWeight = if (big) FontWeight.Bold else FontWeight.SemiBold,
                lineHeight = if (big) 26.sp else 22.sp, color = Ds.ink)
            InfoButton { onInfo(tipInfo(tip)) }
        }
        Text(tip.text, Modifier.padding(top = 4.dp, end = 12.dp), fontSize = 15.sp, lineHeight = 21.sp, color = Ds.sub)
        if (TreningApp.instance.settings.trainingGoal == "all" && tip.goal != "general") Text(CoachAi.goalLabel(tip.goal),
            Modifier.padding(top = 10.dp).clip(RoundedCornerShape(13.dp)).background(Ds.aSoft).padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 12.sp, color = Ds.aOn)
        EvidenceRows(tip.facts, Modifier.padding(top = 10.dp, end = 12.dp))
        tip.change?.let { PlanChangeCard(it, Modifier.padding(top = 10.dp, end = 12.dp)) }
    }
}

/** Predlog novog plana: vezbe sa setovima, pa Odbij / Dodaj plan (posle dodavanja: Ukloni). */
@Composable
fun NewPlanCard(plan: com.vukos.trening.data.NewPlan, modifier: Modifier = Modifier,
    /** "Smeta mi" u razgovoru: coach odmah pravi nov plan bez te vezbe (ime vezbe). */
    onBothers: ((String) -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    val db = TreningApp.instance.db
    var names by remember(plan) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(plan) { names = plan.items.associate { it.exerciseId to (db.exercises().get(it.exerciseId)?.name ?: "?") } }
    val added = remember(plan, CoachStore.version) { CoachStore.addedPlan(plan) }
    val declined = remember(plan, CoachStore.version) { CoachStore.planDeclined(plan) }
    val avoided = remember(CoachStore.version) { CoachStore.avoided() }
    if (declined) return
    if (plan.replaces.isNotEmpty()) { ImprovedPlanCard(plan, modifier); return }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s2).padding(14.dp)) {
        com.vukos.trening.ui.common.Kicker(tr("Nov plan", "New plan"), Ds.aText)
        Text(plan.name, Modifier.padding(top = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
        plan.items.forEach { item ->
            val reps = if (item.repsMax == item.repsMin) "${item.repsMin}" else tr("${item.repsMin} do ${item.repsMax}", "${item.repsMin} to ${item.repsMax}")
            val off = item.exerciseId in avoided
            // Ime vezbe ceo red (do 2 reda), ispod setovi i "Smeta mi".
            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text(names[item.exerciseId] ?: "", fontSize = 14.sp, color = if (off) Ds.faint else Ds.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (off) TextDecoration.LineThrough else null)
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${item.sets} × $reps", Modifier.weight(1f), fontSize = 13.sp, color = Ds.sub)
                    // "Smeta mi": coach pamti i vise ne predlaze tu vezbu.
                    if (added == null) Text(if (off) tr("Vrati", "Undo") else tr("Smeta mi", "Bothers me"),
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                            CoachStore.avoid(item.exerciseId, !off)
                            if (!off && onBothers != null) { CoachStore.declinePlan(plan); onBothers(names[item.exerciseId] ?: "") }
                        }.padding(horizontal = 4.dp, vertical = 2.dp),
                        fontSize = 13.sp, color = Ds.aText)
                }
            }
        }
        if (added != null) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Dodat u Moji planovi", "Added to My plans"), Modifier.weight(1f), fontSize = 13.sp, color = Ds.sub)
            Text(tr("Ukloni", "Remove"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { CoachStore.removePlan(plan) } }.padding(4.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
        } else Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(tr("Odbij", "Decline"), false, Modifier.weight(1f)) { CoachStore.declinePlan(plan) }
            Pill(tr("Dodaj plan", "Add plan"), true, Modifier.weight(1f), enabled = plan.items.any { it.exerciseId !in avoided }) {
                scope.launch { CoachStore.addPlan(plan, avoided) }
            }
        }
    }
}

/** "Poboljšaj plan" (dizajn 34): isti plan u tezoj verziji; uz svaku vezbu sta se menja. "Primeni na plan" menja postojeci plan. */
@Composable
private fun ImprovedPlanCard(plan: com.vukos.trening.data.NewPlan, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val db = TreningApp.instance.db
    var names by remember(plan) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var old by remember(plan) { mutableStateOf<List<com.vukos.trening.data.RoutineExercise>>(emptyList()) }
    LaunchedEffect(plan, CoachStore.version) {
        old = db.routines().getExercises(plan.replaces)
        names = (plan.items.flatMap { listOf(it.exerciseId, it.insteadOf) } + old.map { it.exerciseId }).filter { it.isNotEmpty() }.distinct()
            .associateWith { db.exercises().get(it)?.name ?: "?" }
    }
    val applied = remember(plan, CoachStore.version) { CoachStore.appliedPlan(plan) != null }
    val avoided = remember(CoachStore.version) { CoachStore.avoided() }
    val before = remember(plan, applied, old) { if (applied) emptyList() else old }
    fun target(sets: Int, a: Int?, b: Int?, kg: Double?): String {
        val reps = when { a == null -> ""; b == null || b == a -> " × $a"; else -> " × " + tr("$a do $b", "$a to $b") }
        val w = kg?.let { ", " + com.vukos.trening.data.WorkoutMath.fmtKg(it).let { v -> if (com.vukos.trening.i18n.Lang.en) v else v.replace('.', ',') } + " kg" } ?: ""
        return "$sets$reps$w"
    }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s2).padding(14.dp)) {
        com.vukos.trening.ui.common.Kicker(tr("Teži plan", "Harder plan"), Ds.aText)
        Text(plan.name, Modifier.padding(top = 4.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
        plan.items.forEach { item ->
            val prev = before.firstOrNull { it.exerciseId == item.exerciseId }
            val now = target(item.sets, item.repsMin, item.repsMax, item.kg)
            val was = when {
                item.insteadOf.isNotEmpty() -> names[item.insteadOf] ?: ""
                prev != null -> target(prev.targetSets, prev.repsMin, prev.repsMax, prev.targetKg).takeIf { it != now } ?: ""
                else -> ""
            }
            val (label, on) = when (item.change) {
                "more_reps" -> tr("Više ponavljanja", "More reps") to true
                "more_weight" -> tr("Više kilaže", "More weight") to true
                "more_sets" -> tr("Još jedan set", "One more set") to true
                "harder" -> tr("Teža vežba", "Harder exercise") to true
                "swapped" -> tr("Druga vežba", "Other exercise") to true
                "new" -> tr("Nova vežba", "New exercise") to true
                else -> tr("Isto", "Same") to false
            }
            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text(names[item.exerciseId] ?: "", fontSize = 14.sp, color = if (item.exerciseId in avoided) Ds.faint else Ds.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        if (was.isNotEmpty() && !applied) Text(was, Modifier.padding(end = 6.dp).weight(1f, fill = false), fontSize = 13.sp, color = Ds.faint,
                            textDecoration = TextDecoration.LineThrough, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(now, fontSize = 13.sp, color = Ds.sub, maxLines = 1)
                    }
                    // Oznaka samo uz vezbe koje se menjaju.
                    if (on) Text(label, Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(Accent.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                }
            }
        }
        if (applied) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Plan je promenjen", "The plan is changed"), Modifier.weight(1f), fontSize = 13.sp, color = Ds.sub)
            Text(tr("Vrati", "Undo"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { CoachStore.undoPlan(plan) } }.padding(4.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
        } else Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(tr("Ostavi kako je", "Keep it"), false, Modifier.weight(1f)) { CoachStore.declinePlan(plan) }
            Pill(tr("Primeni na plan", "Apply to plan"), true, Modifier.weight(1f)) { scope.launch { CoachStore.applyPlan(plan, avoided) } }
        }
    }
}

/** Pitanje coacha (dizajn 13 do 15): dugmici preko cele sirine i "Nesto drugo" za svoj odgovor. Posle odgovora ostaje samo pitanje. */
@Composable
private fun AskUserCard(why: String, ask: AskUser, active: Boolean, replying: Boolean, onPick: (String) -> Unit, onOther: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1)
        .then(if (replying) Modifier.border(1.dp, Accent, RoundedCornerShape(20.dp)) else Modifier).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, Modifier.size(14.dp), tint = Ds.aText)
            Text(tr("COACH PITA", "COACH ASKS"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp, color = Ds.aText)
        }
        Text(ask.question, fontSize = if (active) 17.sp else 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
        if (active) {
            if (why.isNotBlank()) Text(why, fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub)
            ask.options.forEach { opt ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(Ds.s2)
                    .border(1.dp, Ds.line, RoundedCornerShape(14.dp)).clickable { onPick(opt) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(opt, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                    Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.sub)
                }
            }
            Text(tr("Nešto drugo", "Something else"), Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp)).clickable(onClick = onOther)
                .padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
        }
    }
}

/** Nov redosled planova (dizajn 16 i 17): dan, mesto i plan; pomereni planovi su oznaceni. Menja se tek na Primeni. */
@Composable
private fun ReorderCard(ids: List<String>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val routines by remember { TreningApp.instance.db.routines().observeAll() }.collectAsState(emptyList())
    val applied = remember(ids, CoachStore.version) { CoachStore.orderApplied(ids) }
    val declined = remember(ids, CoachStore.version) { CoachStore.orderDeclined(ids) }
    if (declined) return
    val byId = routines.associateBy { it.id }
    // Pre primene se poredi sa sadasnjim redosledom, posle sa onim pre promene.
    val old = applied ?: routines.map { it.id }
    val days = if (com.vukos.trening.i18n.Lang.en) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") else listOf("Pon", "Uto", "Sre", "Čet", "Pet", "Sub", "Ned")
    val shown = ids.filter { it in byId }
    if (shown.isEmpty()) return
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s2).padding(14.dp)) {
        com.vukos.trening.ui.common.Kicker(tr("Nov redosled", "New order"), Ds.aText)
        shown.forEachIndexed { i, id ->
            val was = old.indexOf(id)
            val moved = was >= 0 && was != i
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(days.getOrElse(i) { "" }, Modifier.width(34.dp), fontSize = 13.sp, color = Ds.sub)
                Box(Modifier.size(22.dp).clip(CircleShape).background(if (moved) Ds.aSoft else Ds.s3), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (moved) Ds.aText else Ds.ink)
                }
                Text(byId.getValue(id).name, Modifier.weight(1f, fill = false), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (moved && applied == null) Text(tr("bio ${was + 1}.", "was ${was + 1}"), fontSize = 12.sp, color = Ds.sub)
            }
        }
        if (applied != null) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Redosled promenjen u Moji planovi", "Order changed in My plans"), Modifier.weight(1f), fontSize = 13.sp, color = Ds.sub)
            Text(tr("Vrati", "Undo"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { scope.launch { CoachStore.undoOrder(ids) } }.padding(4.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
        } else Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(tr("Odbij", "Decline"), false, Modifier.weight(1f)) { CoachStore.declineOrder(ids) }
            Pill(tr("Primeni redosled", "Apply order"), true, Modifier.weight(1f)) { scope.launch { CoachStore.applyOrder(ids) } }
        }
    }
}

/** Predlog nedelje: koji plan kog dana, ostalo je odmor. Samo predlog, korisnik bira dane sam. */
@Composable
private fun ScheduleCard(days: List<com.vukos.trening.data.ScheduleDay>, modifier: Modifier = Modifier) {
    val names = if (com.vukos.trening.i18n.Lang.en) listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        else listOf("Ponedeljak", "Utorak", "Sreda", "Četvrtak", "Petak", "Subota", "Nedelja")
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ds.s2).padding(14.dp)) {
        com.vukos.trening.ui.common.Kicker(tr("Predlog nedelje", "Suggested week"), Ds.aText)
        (0..6).forEach { d ->
            val plan = days.firstOrNull { it.day == d }?.plan.orEmpty()
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(names[d], Modifier.weight(1f), fontSize = 14.sp, color = Ds.sub)
                Text(plan.ifEmpty { tr("Odmor", "Rest") }, fontSize = 14.sp, fontWeight = if (plan.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (plan.isEmpty()) Ds.faint else Ds.ink)
            }
        }
    }
}

/* ---------- Pitaj Coach (F1, F3) ---------- */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskCoachSheet(prefill: String = "", autoSend: Boolean = false, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var question by remember { mutableStateOf(prefill) }
    // Uvek se otvara nov razgovor; raniji razgovori se otvaraju prevlacenjem nagore.
    val qa = remember { mutableStateListOf<Pair<String, AiAnswer?>>() }
    var convId by remember { mutableStateOf<String?>(null) }
    val history = remember(CoachStore.version, convId) { CoachStore.conversations().filter { it.id != convId } }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    // "Nesto drugo": korisnik pise svoj odgovor na pitanje coacha, a ne nov zahtev.
    var replyTo by remember { mutableStateOf<Pair<String, AskUser>?>(null) }   // prvo pitanje i pitanje coacha
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { suggestions = runCatching { CoachStore.questions() }.getOrDefault(emptyList()) }
    fun open(c: CoachStore.Conversation) {
        qa.clear(); c.entries.forEach { e -> CoachStore.answerOf(e.answerJson)?.let { qa.add(e.question to it) } }
        convId = c.id; error = null
    }
    /** [shown] je tekst u balonu, [asked] ono sto coach dobija (posle dugmeta: prvo pitanje i odgovor). */
    fun send(shown: String, asked: String = shown) {
        if (shown.isBlank() || busy) return
        busy = true; error = null; question = ""; replyTo = null
        val chat = qa.mapNotNull { (q, a) -> a?.let { q to CoachStore.chatText(it) } }
        qa.add(shown to null)
        scope.launch {
            val r = runCatching { CoachStore.ask(asked, chat) }
            busy = false
            r.onSuccess { qa[qa.size - 1] = shown to it; convId = CoachStore.addExchange(convId, shown, CoachStore.answerJson(it), it.title) }.onFailure {
                qa.removeAt(qa.size - 1); if (shown == asked) question = shown
                error = when {
                    it is CoachAiClient.LimitReached -> tr("Mesečni limit je potrošen. Promeni ga u Podešavanjima, pod Claude.", "The monthly limit is used up. Change it in Settings, under Claude.")
                    !CoachStore.online() -> tr("Nema interneta.", "No internet.")
                    else -> tr("Coach nije odgovorio. Probaj ponovo.", "Coach did not answer. Try again.")
                }
            }
        }
    }
    // "Pojačaj" sa Coach ekrana: pitanje se salje odmah.
    LaunchedEffect(Unit) { if (autoSend && prefill.isNotBlank()) send(prefill) }
    val scroll = rememberScrollState()
    val canShowHistory = qa.isEmpty() && history.isNotEmpty() && !busy
    // Raniji razgovori su ispod polja za pitanje. Prevlacenjem nagore prozor raste do vrha ekrana i postepeno ih otkriva;
    // ako ih je malo, ispod ostaje prazan prostor. Na vrhu predlozi nestaju, a ostatak razgovora se skroluje.
    var reveal by remember { mutableStateOf(0f) }      // visina prostora za razgovore, u pikselima
    var historyHeight by remember { mutableStateOf(0f) }
    var maxH by remember { mutableStateOf(0f) }         // najveca visina prozora
    var colH by remember { mutableStateOf(0f) }         // trenutna visina prozora
    var suggestH by remember { mutableStateOf(0f) }
    var opened by remember { mutableStateOf(false) }
    var baseH by remember { mutableStateOf(0f) }        // visina prozora bez prostora za razgovore
    fun room() = (maxH - baseH - reveal).coerceAtLeast(0f)   // koliko prozor jos moze da poraste
    fun expand() {
        if (opened) return
        opened = true
        // Predlozi nestaju, a prostor za razgovore preuzima njihovu visinu, pa prozor ostaje do vrha.
        reveal = maxOf(reveal + suggestH, historyHeight)
    }
    fun collapse() {
        if (!opened) return
        opened = false
        reveal = (reveal - suggestH).coerceAtLeast(0f)
    }
    fun settle(up: Boolean) = scope.launch {
        if (up) {
            androidx.compose.animation.core.animate(reveal, reveal + room()) { v, _ -> reveal = v }
            expand()
        } else {
            collapse()
            androidx.compose.animation.core.animate(reveal, 0f) { v, _ -> reveal = v }
        }
    }
    val pull = remember(canShowHistory) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (!canShowHistory || available.y >= 0f || opened) return androidx.compose.ui.geometry.Offset.Zero
                val r = room()
                if (r <= 0.5f) { expand(); return androidx.compose.ui.geometry.Offset.Zero }
                reveal += minOf(-available.y, r)
                if (-available.y >= r) expand()
                return available
            }
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset,
                                      source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (!canShowHistory || available.y <= 0f || reveal <= 0f) return androidx.compose.ui.geometry.Offset.Zero
                collapse()
                reveal = (reveal - available.y).coerceAtLeast(0f)
                return available
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (!canShowHistory || reveal <= 0f || opened) return androidx.compose.ui.unit.Velocity.Zero
                val full = reveal + room()
                settle(if (available.y < -300f) true else if (available.y > 300f) false else reveal > full / 3)
                return available
            }
        }
    }
    // Posle svake nove poruke prikazuje se kraj razgovora.
    LaunchedEffect(qa.size, qa.lastOrNull()?.second) { kotlinx.coroutines.delay(60); scroll.animateScrollTo(scroll.maxValue) }
    fun submit() {
        val r = replyTo
        if (r == null) { send(question); return }
        val text = question.trim()
        if (text.isEmpty()) return
        if (r.second.remember) CoachStore.rememberUserAnswer(r.second.question, text)
        send(text, "${r.first}\n(Your question: ${r.second.question} My answer: $text)")
    }
    val input: @Composable () -> Unit = {
            replyTo?.let { (_, ask) ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(Ds.s1),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(52.dp).background(Accent))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(tr("Odgovor na pitanje", "Answer to the question"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText)
                        Text(ask.question, fontSize = 14.sp, color = Ds.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.padding(end = 10.dp).size(28.dp).clip(CircleShape).background(Ds.s3).clickable { replyTo = null },
                        contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, tr("Otkaži", "Cancel"), Modifier.size(14.dp), tint = Ds.ink) }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ds.s1).padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(question, { question = it.take(500) }, Modifier.weight(1f).heightIn(max = 120.dp).focusRequester(focus),
                    textStyle = TextStyle(fontSize = 15.sp, color = Ds.ink), cursorBrush = SolidColor(Accent),
                    decorationBox = { inner -> Box { if (question.isEmpty()) Text(if (replyTo != null) tr("Napiši svoj odgovor", "Write your answer") else tr("Pitaj o svom treningu", "Ask about your training"), color = Ds.faint, fontSize = 15.sp); inner() } })
                Box(Modifier.size(36.dp).clip(CircleShape).background(if (question.isNotBlank() && !busy) Accent else Ds.s3).clickable { submit() },
                    contentAlignment = Alignment.Center) { Icon(Icons.Filled.ArrowUpward, tr("Pošalji", "Send"), Modifier.size(18.dp), tint = Color.White) }
            }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Prozor je uvek visok koliko ekran, a vidljivi deo (pozadina) raste odozdo. Tako sheet ne menja visinu dok se prevlaci,
    // pa nema trzanja; prazan deo iznad je proziran i dodir na njega zatvara prozor.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Color.Transparent, tonalElevation = 0.dp,
        dragHandle = null, shape = androidx.compose.ui.graphics.RectangleShape,
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) }) {
      androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val handleH = with(density) { 48.dp.toPx() }
        maxH = constraints.maxHeight.toFloat() - handleH
        Box(Modifier.matchParentSize().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(androidx.compose.material3.BottomSheetDefaults.ExpandedShape).background(Ds.s2)
            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}) {
        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) { androidx.compose.material3.BottomSheetDefaults.DragHandle() }
        // Pocetni ekran: predlozi, polje za pitanje, a ispod njih raniji razgovori (prevlacenjem nagore).
        // U razgovoru je polje za pitanje uvek na dnu, iznad tastature; poruke se skroluju iznad njega.
        Column(Modifier.fillMaxWidth().onSizeChanged { colH = it.height.toFloat(); baseH = colH - reveal }.then(Modifier.navigationBarsPadding()).imePadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
        Column(Modifier.weight(1f, fill = false).nestedScroll(pull).verticalScroll(scroll).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Pitaj Coach", "Ask Coach"),
                    Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
            }
            qa.forEachIndexed { i, (q, a) ->
                Text(q, Modifier.align(Alignment.End).clip(RoundedCornerShape(20.dp)).background(Accent).padding(horizontal = 14.dp, vertical = 10.dp),
                    fontSize = 15.sp, color = Color.White)
                if (a == null) Text(tr("Coach čita tvoje podatke", "Coach is reading your data"), fontSize = 14.sp, color = Ds.sub)
                else if (a.askUser != null) AskUserCard(a.answer, a.askUser, active = i == qa.lastIndex && !busy, replying = replyTo?.second == a.askUser,
                    onPick = { opt ->
                        val first = qa.getOrNull(i - 1)?.takeIf { it.second?.askUser == null }?.first ?: q
                        if (a.askUser.remember) CoachStore.rememberUserAnswer(a.askUser.question, opt)
                        send(opt, "$first\n(Your question: ${a.askUser.question} My answer: $opt)")
                    },
                    onOther = {
                        replyTo = (qa.getOrNull(i - 1)?.takeIf { it.second?.askUser == null }?.first ?: q) to a.askUser
                        scope.launch { kotlinx.coroutines.delay(50); runCatching { focus.requestFocus() } }
                    })
                else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1).padding(14.dp)) {
                    // Kao u dizajnu (F4): odgovor, izmena ili nov plan, pa izvori na dnu kartice.
                    Text(a.answer, fontSize = 15.sp, lineHeight = 22.sp, color = Ds.ink)
                    a.change?.let { PlanChangeCard(it, Modifier.padding(top = 10.dp)) }
                    a.newPlans.forEach { p -> NewPlanCard(p, Modifier.padding(top = 10.dp), onBothers = if (busy) null else { name ->
                        send(tr("$name mi smeta. Napravi mi nov plan bez te vežbe.", "$name bothers me. Make me a new plan without it."),
                            tr("$name mi smeta. Napravi mi nov plan umesto plana ${p.name}, bez te vežbe, sa istim ciljem.",
                                "$name bothers me. Make me a new plan instead of ${p.name}, without that exercise, with the same goal."))
                    }) }
                    if (a.schedule.isNotEmpty()) ScheduleCard(a.schedule, Modifier.padding(top = 10.dp))
                    a.reorder?.let { ReorderCard(it, Modifier.padding(top = 10.dp)) }
                    // Izvori se otvaraju dodirom, da ne zauzimaju svaki odgovor.
                    if (a.sources.isNotEmpty()) {
                        var showSources by remember(a) { mutableStateOf(false) }
                        Text(if (showSources) tr("Izvori: ", "Sources: ") + a.sources.joinToString("; ") else tr("Izvori", "Sources"),
                            Modifier.padding(top = 10.dp).clip(RoundedCornerShape(6.dp)).clickable { showSources = !showSources }.padding(vertical = 4.dp),
                            fontSize = 12.sp, lineHeight = 17.sp, color = Ds.sub)
                    }
                }
            }
            // Predlozi blede dok se prevlace raniji razgovori i nestaju kad je prozor do vrha.
            if (qa.isEmpty() && suggestions.isNotEmpty() && !(canShowHistory && opened)) FlowRow(
                Modifier.onSizeChanged { suggestH = it.height.toFloat() + with(density) { 12.dp.toPx() } }.graphicsLayer {
                    val full = reveal + room()
                    alpha = if (canShowHistory && full > 0f) 1f - 0.6f * (reveal / full).coerceIn(0f, 1f) else 1f
                },
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { s ->
                    Text(s, Modifier.clip(RoundedCornerShape(16.dp)).background(Ds.s1).clickable { send(s) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        fontSize = 14.sp, color = Ds.ink)
                }
            }
            error?.let { Text(it, fontSize = 14.sp, color = Ds.danger) }
            if (qa.isEmpty()) input()
            if (canShowHistory) {
                if (reveal < 1f) Text(tr("Prevuci nagore za ranije razgovore", "Swipe up for earlier chats"), Modifier.fillMaxWidth(),
                    fontSize = 13.sp, color = Ds.faint, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Box(Modifier.fillMaxWidth().height(with(density) { reveal.toDp() }).clipToBounds()) {
                    Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).onSizeChanged { historyHeight = it.height.toFloat() },
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Raniji razgovori", "Earlier chats"), Modifier.padding(start = 16.dp, top = 4.dp), fontSize = 13.sp, color = Ds.sub)
                        Group {
                            history.forEachIndexed { i, c ->
                                val day = java.time.Instant.ofEpochMilli(c.updated).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                val date = day.format(java.time.format.DateTimeFormatter.ofPattern(if (com.vukos.trening.i18n.Lang.en) "MMM d" else "d. MMM",
                                    if (com.vukos.trening.i18n.Lang.en) java.util.Locale.ENGLISH else java.util.Locale.forLanguageTag("sr-Latn")))
                                Row2(c.title, divider = i < history.lastIndex, onClick = { open(c); reveal = 0f; opened = false }) { Text(date, fontSize = 14.sp, color = Ds.sub) }
                            }
                        }
                    }
                }
            }
        }
            if (qa.isNotEmpty()) input()
            // AI napomena je poslednja, na dnu.
            if (qa.any { it.second != null }) Text(AI_NOTE, Modifier.fillMaxWidth().padding(top = 8.dp), fontSize = 12.sp, color = Ds.faint,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        }
      }
    }
}

/* ---------- Coach ekran: online deo (C2, G2, G3) ---------- */

/** Stanje online coacha na Coach ekranu. Vraca true ako online saveti zamenjuju lokalne. */
@Composable
/** [refresh] raste kad korisnik dodirne Osvezi: novi zahtev odmah, bez cekanja ponedeljka. */
fun OnlineCoachSection(localCount: Int, refresh: Int, onInfo: (CoachTip) -> Unit, onAsk: () -> Unit): Boolean {
    if (!CoachStore.enabled) return false
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val online = remember(refresh) { CoachStore.online() }
    val cached = remember(CoachStore.version, com.vukos.trening.i18n.Lang.code) { CoachStore.weekly() }
    var summary by remember { mutableStateOf<com.vukos.trening.data.CoachSummary?>(null) }
    LaunchedEffect(refresh) {
        summary = CoachStore.summary().first
        val enough = (summary?.historyDays ?: 0) >= CoachAi.MIN_DAYS
        failed = false
        if (enough && online && (refresh > 0 || CoachStore.weeklyDue()) && !CoachAiClient.limitReached()) {
            loading = true
            failed = runCatching { CoachStore.refreshWeekly() }.isFailure
            loading = false
        }
    }
    val days = summary?.historyDays ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            summary != null && days < CoachAi.MIN_DAYS -> Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ds.s1).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp), tint = Ds.aText)
                    Text(tr("Još nema dovoljno podataka", "Not enough data yet"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                }
                Text(tr("Online coach-u trebaju 4 nedelje treninga da vidi obrasce. Do tada rade saveti sa telefona.",
                    "The online coach needs 4 weeks of workouts to see patterns. Until then the tips from this phone keep working."),
                    Modifier.padding(top = 6.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Ds.sub)
                Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Ds.s3)) {
                    Box(Modifier.fillMaxWidth(days / CoachAi.MIN_DAYS.toFloat()).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Accent))
                }
                Text(tr("$days od ${CoachAi.MIN_DAYS} dana", "$days of ${CoachAi.MIN_DAYS} days"), Modifier.padding(top = 6.dp), fontSize = 12.sp, color = Ds.sub)
            }
            loading -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ds.s1).padding(20.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp), tint = Ds.aText)
                Text(tr("Coach čita ${CoachAi.WEEKS} nedelja", "Coach is reading ${CoachAi.WEEKS} weeks"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
            }
            !online && (cached == null || refresh > 0) -> OfflineLine(tr("Bez interneta, saveti sa ovog telefona", "Offline, showing tips from this phone"))
            failed -> OfflineLine(if (cached != null) tr("Coach nije odgovorio, ovo su saveti od ranije", "Coach did not answer, these are earlier tips")
                else tr("Online coach nije odgovorio, saveti sa ovog telefona", "The online coach did not answer, showing tips from this phone"))
            CoachAiClient.limitReached() && (cached == null || refresh > 0) -> OfflineLine(tr("Mesečni limit je potrošen, saveti sa ovog telefona", "Monthly limit used up, showing tips from this phone"))
        }
        val tips = cached?.review?.tips.orEmpty()
        if (!loading && cached != null && !cached.review.enoughData && cached.review.missing.isNotBlank())
            Text(cached.review.missing, fontSize = 15.sp, lineHeight = 21.sp, color = Ds.sub)
        if (!loading) tips.forEachIndexed { i, t -> AiTipCard(t, i == 0, onInfo) }
        Spacer(Modifier.height(0.dp))
    }
    return !loading && cached != null && cached.review.tips.isNotEmpty()
}

/** Red "Pitaj Coach" na Coach ekranu (i ispod posebnog predloga). */
@Composable
fun AskCoachRow(onAsk: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Ds.s1).clickable(onClick = onAsk).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp), tint = Ds.aText)
        Text(tr("Pitaj Coach", "Ask Coach"), Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
    }
}

@Composable
private fun OfflineLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.WifiOff, null, Modifier.size(14.dp), tint = Ds.sub)
        Text(text, fontSize = 13.sp, color = Ds.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
