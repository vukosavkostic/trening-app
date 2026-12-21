package com.vukos.trening.ui.coach

import com.vukos.trening.i18n.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.vukos.trening.data.Coach
import com.vukos.trening.data.CoachTip
import com.vukos.trening.ui.theme.Ds
import java.time.LocalDate

/** Nedeljni saveti iz baze (racunaju se na telefonu). */
@Composable
fun rememberWeeklyTips(): List<CoachTip> {
    val db = TreningApp.instance.db
    val workouts by remember { db.workouts().observeFinished() }.collectAsStateWithLifecycle(emptyList())
    val sets by remember { db.workouts().observeAllDoneSets() }.collectAsStateWithLifecycle(emptyList())
    val exercises by remember { db.exercises().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val body by remember { db.body().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val food by remember { db.food().observeRecent() }.collectAsStateWithLifecycle(emptyList())
    val lang = com.vukos.trening.i18n.Lang.code
    return remember(workouts, sets, exercises, body, food, lang) {
        Coach.weekly(LocalDate.now(), workouts, sets, exercises.associateBy { it.id }, body, food)
    }
}

/** Kartica na Trening tabu: koliko saveta ima, dodir otvara Coach ekran. */
@Composable
fun CoachCard(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1).clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Outlined.Lightbulb, null, Modifier.size(20.dp), tint = Ds.aText)
        Column(Modifier.weight(1f)) {
            Text("Coach", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
            Text(if (count == 0) tr("Nema novih saveta", "No new tips") else Coach.countText(count), fontSize = 13.sp, color = Ds.sub)
        }
        Icon(Icons.Filled.ChevronRight, null, Modifier.size(16.dp), tint = Ds.faint)
    }
}

/** Coach ekran: nedeljni saveti, razlog i izvor na ikonicu. */
@Composable
fun CoachScreen(onBack: () -> Unit) {
    val tips = rememberWeeklyTips()
    var info by remember { mutableStateOf<CoachTip?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().background(Ds.bg).statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Ds.s1).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.ChevronLeft, tr("Nazad", "Back"), Modifier.size(20.dp), tint = Ds.ink)
            }
        }
        item {
            Text("Coach", Modifier.padding(top = 8.dp, bottom = 4.dp), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.68).sp, color = Ds.ink)
        }
        if (tips.isEmpty()) item {
            Text(tr("Za sada nema saveta. Nastavi ovako.", "No tips for now. Keep it up."), Modifier.padding(top = 4.dp), fontSize = 15.sp, color = Ds.sub)
        }
        items(tips, key = { it.id }) { tip ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ds.s1).padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tip.title, Modifier.weight(1f).padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink)
                    InfoButton { info = tip }
                }
                Text(tip.text, Modifier.padding(top = 4.dp, end = 12.dp), fontSize = 15.sp, lineHeight = 21.sp, color = Ds.sub)
            }
        }
    }
    info?.let { TipInfoSheet(it) { info = null } }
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
            Text(tr("Izvor", "Source"), Modifier.padding(top = 20.dp), fontSize = 13.sp, color = Ds.sub)
            Text(tip.source, Modifier.padding(top = 4.dp), fontSize = 13.sp, lineHeight = 19.sp, color = Ds.sub)
        }
    }
}
