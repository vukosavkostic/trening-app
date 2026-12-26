package com.vukos.trening.ui.help

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vukos.trening.TreningApp
import com.vukos.trening.i18n.tr
import com.vukos.trening.ui.theme.Ds
import com.vukos.trening.ui.theme.Success
import kotlinx.coroutines.launch

/* ------------------------------------------------------------------------------------------------
 * Vodic za povezivanje sa Claudom (Anthropic API kljuc), napravljen kao vodic za Notion:
 * koraci se listaju levo/desno, svaki korak ima jednu radnju, a koraci koje aplikacija moze da proveri se sami stikliraju.
 * ---------------------------------------------------------------------------------------------- */

private const val URL_CONSOLE = "https://platform.claude.com"
private const val URL_BILLING = "https://platform.claude.com/settings/billing"
private const val URL_KEYS = "https://platform.claude.com/settings/keys"

private data class ClaudeStep(val title: String, val icon: ImageVector, val minutes: String)

private val CLAUDE_STEPS get() = listOf(
    ClaudeStep(tr("Zašto Claude?", "Why Claude?"), Icons.Outlined.ChatBubbleOutline, ""),
    ClaudeStep(tr("Napravi Claude Console nalog", "Create a Claude Console account"), Icons.Filled.PersonAdd, "1 min"),
    ClaudeStep(tr("Dopuni kredit", "Add credit"), Icons.Filled.CreditCard, "2 min"),
    ClaudeStep(tr("Napravi ključ", "Create a key"), Icons.Filled.Key, "1 min"),
    ClaudeStep(tr("Unesi ključ u aplikaciju", "Enter the key in the app"), Icons.Filled.Settings, "30 s"),
    ClaudeStep(tr("Uključi Online coach", "Turn on Online coach"), Icons.Filled.ToggleOn, "30 s"),
    ClaudeStep(tr("Korisni saveti", "Useful tips"), Icons.Filled.Lightbulb, ""),
)

@Composable
fun ClaudeHelpScreen(onClose: () -> Unit, onOpenClaude: () -> Unit, onOpenCoach: () -> Unit) {
    val steps = CLAUDE_STEPS
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val settings = TreningApp.instance.settings
    val hasKey = settings.anthropicKey != null
    val coachOn = hasKey && settings.onlineCoach
    // Koraci koje aplikacija sama proverava: sa sacuvanim kljucem su nalog, kredit i kljuc sigurno gotovi.
    val autoDone = mapOf(1 to hasKey, 2 to hasKey, 3 to hasKey, 4 to hasKey, 5 to coachOn)

    Column(Modifier.fillMaxSize().background(Ds.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Ds.s1).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, tr("Zatvori", "Close"), Modifier.size(18.dp), tint = Ds.ink)
            }
            Text(tr("Povezivanje sa Claudom", "Connect to Claude"), Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                color = Ds.ink, textAlign = TextAlign.Center)
            Text("${pager.currentPage + 1}/${steps.size}", Modifier.width(40.dp), fontSize = 15.sp, color = Ds.sub, textAlign = TextAlign.End)
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.indices.forEach { i ->
                val c by animateColorAsState(
                    when {
                        i == pager.currentPage -> MaterialTheme.colorScheme.primary
                        autoDone[i] == true || i < pager.currentPage -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else -> Ds.s3
                    }, label = "seg",
                )
                Box(Modifier.weight(1f).height(14.dp).clickable { scope.launch { pager.animateScrollToPage(i) } }, contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(c))
                }
            }
        }

        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Header(steps, page, autoDone[page] == true)
                when (page) {
                    0 -> Overview(steps, autoDone) { i -> scope.launch { pager.animateScrollToPage(i) } }
                    1 -> AccountStep()
                    2 -> CreditStep()
                    3 -> KeyStep()
                    4 -> AppStep(hasKey, onOpenClaude)
                    5 -> CoachStep(hasKey, coachOn, onOpenCoach)
                    6 -> TipsStep()
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val first = pager.currentPage == 0
            Box(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).clickable {
                    if (first) onClose() else scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                },
                contentAlignment = Alignment.Center,
            ) { Text(if (first) tr("Preskoči", "Skip") else tr("Nazad", "Back"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ds.ink) }
            val last = pager.currentPage == steps.lastIndex
            Box(
                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(com.vukos.trening.ui.theme.Accent).clickable {
                    if (last) onClose() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (last) tr("Gotovo", "Done") else if (first) tr("Počni", "Start") else tr("Dalje", "Next"),
                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}

@Composable
private fun Header(steps: List<ClaudeStep>, page: Int, done: Boolean) {
    val s = steps[page]
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    if (page == 0) tr("Vodič", "Guide") else tr("Korak $page od ${steps.size - 2}", "Step $page of ${steps.size - 2}"),
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText,
                )
                if (s.minutes.isNotEmpty()) com.vukos.trening.ui.common.IconText(Icons.Filled.Schedule, s.minutes, Ds.sub, fontSize = 13.sp, iconSize = 13.dp)
            }
            if (done) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.size(16.dp), tint = Success)
                Text(tr("  Završeno", "  Done"), style = HelpSmall, color = Success)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(s.title, style = HelpTitle)
    }
}

@Composable
private fun Overview(steps: List<ClaudeStep>, done: Map<Int, Boolean>, onJump: (Int) -> Unit) {
    Body(tr("Claude je AI kompanije Anthropic. Sa tvojim ključem aplikacija dobija Online coacha:", "Claude is Anthropic's AI. With your own key the app gets Online coach:"))
    Benefit(Icons.AutoMirrored.Filled.TrendingUp, tr("Saveti iz više nedelja", "Tips from several weeks"), tr("Coach povezuje treninge, kilažu, ishranu i korake.", "Coach connects workouts, body weight, food and steps."))
    Benefit(Icons.Outlined.ChatBubbleOutline, tr("Pitaj Coach", "Ask Coach"), tr("Pitaš o svom treningu i dobiješ odgovor i nov plan iz svojih podataka.", "Ask about your training and get an answer and a new plan from your data."))
    Benefit(Icons.Filled.Healing, tr("Bezbedne vežbe", "Safe exercises"), tr("Upišeš povredu, a coach bira vežbe koje je ne opterećuju.", "Write down an injury and Coach picks exercises that do not load it."))
    Divider()
    Text(tr("Koraci", "Steps"), style = HelpH2)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
        steps.drop(1).dropLast(1).forEachIndexed { k, s ->
            val i = k + 1
            Row(Modifier.fillMaxWidth().clickable { onJump(i) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                NumberDot(i, done[i] == true)
                Spacer(Modifier.width(12.dp))
                Text(s.title, Modifier.weight(1f), style = HelpBody)
                Text(s.minutes, style = HelpSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Tip(tr("Ukupno oko 5 minuta. Plaćaš samo ono što coach potroši, obično nekoliko centi mesečno.", "About 5 minutes in total. You only pay for what Coach uses, usually a few cents a month."))
}

@Composable
private fun AccountStep() {
    Body(tr("Ključ se pravi u Claude Console. To je poseban nalog za programere, nije isto što i aplikacija Claude ili claude.ai.", "The key is made in Claude Console. It is a separate account for developers, not the same as the Claude app or claude.ai."))
    Steps(
        tr("Otvori platform.claude.com (dugme ispod).", "Open platform.claude.com (button below)."),
        tr("Prijavi se Google nalogom ili mejlom.", "Sign up with Google or email."),
        tr("Upiši ime i potvrdi mejl ako to traži.", "Enter your name and confirm your email if asked."),
    )
    HelpButton(tr("Otvori platform.claude.com", "Open platform.claude.com"), openUri(URL_CONSOLE), icon = Icons.AutoMirrored.Filled.OpenInNew)
    Tip(tr("Pretplata na Claude Pro ili Max ne važi za ključ. Ključ se plaća posebno, kreditom.", "A Claude Pro or Max plan does not cover the key. The key is paid separately, with credit."))
}

@Composable
private fun CreditStep() {
    Body(tr("Ključ radi tek kad na nalogu ima kredita. Kredit se plaća unapred i troši se po zahtevu.", "The key works only when the account has credit. Credit is paid in advance and used per request."))
    Steps(
        tr("U Claude Console otvori Settings, pa Billing (dugme ispod).", "In Claude Console open Settings, then Billing (button below)."),
        tr("Izaberi „Buy credits“ i unesi najmanji iznos.", "Choose “Buy credits” and enter the smallest amount."),
        tr("Unesi karticu i potvrdi.", "Enter your card and confirm."),
    )
    HelpButton(tr("Otvori Billing", "Open Billing"), openUri(URL_BILLING), icon = Icons.AutoMirrored.Filled.OpenInNew)
    Tip(tr("Jedan zahtev coachu košta manje od jednog centa, pa najmanji iznos traje dugo.", "One request to Coach costs less than one cent, so the smallest amount lasts a long time."))
}

@Composable
private fun KeyStep() {
    Body(tr("Ključ je lozinka kojom aplikacija šalje pitanja Claudu u tvoje ime.", "The key is a password the app uses to send questions to Claude for you."))
    Steps(
        tr("U Claude Console otvori Settings, pa API keys (dugme ispod).", "In Claude Console open Settings, then API keys (button below)."),
        tr("Izaberi „Create key“, za ime upiši Trening i potvrdi.", "Choose “Create key”, name it Trening and confirm."),
        tr("Dodirni Copy. Ključ se prikazuje samo jednom.", "Tap Copy. The key is shown only once."),
    )
    KeyMock()
    HelpButton(tr("Otvori API keys", "Open API keys"), openUri(URL_KEYS), icon = Icons.AutoMirrored.Filled.OpenInNew)
    Warn(tr("Ključ počinje sa sk-ant-. Ne šalji ga u chat, mejl ni poruke. Ako procuri, na istoj strani ga obriši i napravi nov.", "The key starts with sk-ant-. Never send it in chats, email or messages. If it leaks, delete it on the same page and make a new one."))
}

@Composable
private fun AppStep(hasKey: Boolean, onOpenClaude: () -> Unit) {
    Body(tr("Nalepi ključ u aplikaciju.", "Paste the key into the app."))
    Steps(
        tr("Otvori Podešavanja, pa Claude (dugme ispod).", "Open Settings, then Claude (button below)."),
        tr("Dodirni „Zalepi“, pa „Sačuvaj ključ“.", "Tap “Paste”, then “Save key”."),
        tr("Aplikacija proveri ključ. Kad piše „Radi“, gotovo je.", "The app checks the key. When it says “Works”, you are done."),
    )
    if (hasKey) StatusOk(tr("Claude je povezan.", "Claude is connected."))
    else HelpButton(tr("Otvori Claude podešavanja", "Open Claude settings"), onOpenClaude, primary = true)
    Tip(tr("Ključ se čuva šifrovan samo na ovom telefonu. Ne ide u Notion ni u rezervnu kopiju.", "The key is stored encrypted on this phone only. It does not go to Notion or into the backup."))
}

@Composable
private fun CoachStep(hasKey: Boolean, coachOn: Boolean, onOpenCoach: () -> Unit) {
    Body(tr("Kad je Claude povezan, u Podešavanjima se pojavi Online coach.", "Once Claude is connected, Online coach appears in Settings."))
    Steps(
        tr("Otvori Podešavanja, pa Online coach.", "Open Settings, then Online coach."),
        tr("Uključi prekidač. Pre prvog zahteva vidiš tačno šta se šalje.", "Turn on the switch. Before the first request you see exactly what is sent."),
        tr("Izaberi cilj treninga i, ako treba, upiši povrede.", "Pick your training goal and, if needed, write down injuries."),
    )
    if (coachOn) StatusOk(tr("Online coach je uključen. Otvori Coach i dodirni „Pitaj Coach“.", "Online coach is on. Open Coach and tap “Ask Coach”."))
    else HelpButton(tr("Otvori Online coach", "Open Online coach"), onOpenCoach, primary = true, enabled = hasKey)
    if (!hasKey) Small(tr("Prvo poveži Claude (korak 4).", "Connect Claude first (step 4)."))
}

@Composable
private fun TipsStep() {
    Benefit(Icons.Filled.CreditCard, tr("Mesečni limit", "Monthly limit"), tr("U Podešavanjima, pod Claude, biraš koliko coach sme da potroši mesečno. Kad se potroši, coach staje do sledećeg meseca.", "In Settings, under Claude, you pick how much Coach may spend a month. When it is used up, Coach stops until next month."))
    Benefit(Icons.Filled.Lock, tr("Šta se šalje", "What is sent"), tr("Treninzi, setovi, kilaža, ishrana, beleške i koraci. Fotografije tela se ne šalju.", "Workouts, sets, body weight, food, notes and steps. Body photos are not sent."))
    Benefit(Icons.Filled.Key, tr("Uklanjanje ključa", "Removing the key"), tr("„Ukloni ključ“ briše ključ sa telefona i isključuje Online coach. Razgovori ostaju.", "“Remove key” deletes the key from the phone and turns off Online coach. Chats are kept."))
}

@Composable
private fun KeyMock() = Illustration {
    MockText("Create API key", bold = true, size = 15)
    Spacer(Modifier.height(8.dp))
    MockField("Name", "Trening")
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(6.dp)).background(PaperLine).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        MockText("sk-ant-api03-••••••••", size = 12)
        Spacer(Modifier.weight(1f))
        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFFD97757)).padding(horizontal = 8.dp, vertical = 3.dp)) {
            MockText("Copy", color = Color.White, size = 11, bold = true)
        }
    }
}
