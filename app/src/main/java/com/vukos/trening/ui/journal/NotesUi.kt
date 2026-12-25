package com.vukos.trening.ui.journal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vukos.trening.data.DayNote
import com.vukos.trening.data.NoteStore
import com.vukos.trening.data.Notes
import com.vukos.trening.i18n.tr
import com.vukos.trening.ui.theme.Accent
import com.vukos.trening.ui.theme.Ds
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Beleska za dan u Dnevniku: prazan red (Pričaj i Piši) ili sacuvana beleska.
 * [open] otvara prozor; "mic" odmah pocinje diktiranje.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteSection(day: LocalDate) {
    val v = NoteStore.version
    val note = remember(day, v) { NoteStore.forDay(day.toEpochDay()) }
    var open by remember { mutableStateOf<String?>(null) }   // "edit" ili "mic"
    if (note == null) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1).clickable { open = "edit" }
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr("Beleška", "Note"), fontSize = 16.sp, color = Ds.ink)
                Text(tr("Kako se osećaš, šta preskačeš i zašto", "How you feel, what you skip and why"), Modifier.padding(top = 2.dp), fontSize = 13.sp, color = Ds.sub)
            }
            RoundAction(Icons.Filled.Mic, tr("Pričaj", "Speak")) { open = "mic" }
            RoundAction(Icons.Filled.Edit, tr("Piši", "Write")) { open = "edit" }
        }
    } else {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1).clickable { open = "edit" }.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Beleška", "Note"), Modifier.weight(1f), fontSize = 16.sp, color = Ds.ink)
                val t = Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault()).toLocalTime()
                Text("%d:%02d".format(t.hour, t.minute), fontSize = 13.sp, color = Ds.sub)
            }
            val tags = buildList {
                if (note.skipped) add(tr("Preskočen trening", "Skipped workout"))
                note.reasons.forEach { add(Notes.reasonName(it)) }
                note.parts.forEach { add(Notes.partName(it)) }
            }
            if (tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { Text(it, Modifier.clip(RoundedCornerShape(8.dp)).background(Accent.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 3.dp),
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ds.aText) }
            }
            if (note.text.isNotBlank()) Text(note.text, fontSize = 14.sp, lineHeight = 20.sp, color = Ds.ink)
            if (note.coachRead) {
                HorizontalDivider(Modifier.padding(top = 2.dp), thickness = 1.dp, color = Ds.line)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Lightbulb, null, Modifier.size(16.dp), tint = Ds.aText)
                    Text(tr("Claude je pročitao.", "Claude has read it."), fontSize = 13.sp, color = Ds.sub)
                }
            }
        }
    }
    open?.let { mode -> NoteSheet(day, note, startMic = mode == "mic") { open = null } }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Ds.s3).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(18.dp), tint = Ds.ink)
    }
}

/** Prozor za belesku: trening (Treniram / Preskačem trening), razlozi, delovi tela kad boli, tekst sa diktiranjem. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NoteSheet(day: LocalDate, initial: DayNote?, startMic: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initial?.text.orEmpty()) }
    var skipped by remember { mutableStateOf(initial?.skipped ?: false) }
    val reasons = remember { mutableStateListOf<String>().apply { addAll(initial?.reasons.orEmpty()) } }
    val parts = remember { mutableStateListOf<String>().apply { addAll(initial?.parts.orEmpty()) } }
    var lang by remember { mutableStateOf(NoteStore.speechLang) }
    val focus = remember { FocusRequester() }

    // Diktiranje: prepoznavanje govora koje telefon ima (bez Clauda); tekst se dodaje na kraj.
    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var level by remember { mutableFloatStateOf(0f) }
    var speechError by remember { mutableStateOf<String?>(null) }
    val recognizer = remember { if (SpeechRecognizer.isRecognitionAvailable(ctx)) SpeechRecognizer.createSpeechRecognizer(ctx) else null }
    DisposableEffect(recognizer) { onDispose { recognizer?.destroy() } }
    fun append(s: String) { if (s.isNotBlank()) text = (text.trimEnd() + (if (text.isBlank()) "" else " ") + s.trim().replaceFirstChar { it.uppercase() }).take(2000) }
    // Ako telefon nema servis za prepoznavanje u pozadini, otvara se prozor za govor koji telefon nudi.
    val fallback = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(::append)
    }
    fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    fun listen() {
        speechError = null
        val r = recognizer ?: run { runCatching { fallback.launch(intent()) }.onFailure { speechError = tr("Telefon nema prepoznavanje govora.", "This phone has no speech recognition.") }; return }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                listening = false; partial = ""
                if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT && error != SpeechRecognizer.ERROR_CLIENT)
                    speechError = tr("Diktiranje nije uspelo. Probaj ponovo.", "Dictation failed. Try again.")
            }
            override fun onResults(results: Bundle?) {
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(::append)
                listening = false; partial = ""
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(intent())
        listening = true
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listen() else speechError = tr("Za diktiranje dozvoli mikrofon.", "Allow the microphone to dictate.")
    }
    fun startMicNow() {
        if (recognizer == null || ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun stop() { recognizer?.stopListening() }
    LaunchedEffect(Unit) { if (startMic) startMicNow() else if (initial == null) runCatching { kotlinx.coroutines.delay(150); focus.requestFocus() } }

    val hurts = Notes.PAIN in reasons || Notes.SORE in reasons
    val canSave = text.isNotBlank() || skipped || reasons.isNotEmpty()
    fun save() {
        stop()
        val n = (initial ?: DayNote(day = day.toEpochDay(), text = "", skipped = false, reasons = emptySet(), parts = emptySet())).let { old ->
            val changed = old.text != text.trim() || old.skipped != skipped || old.reasons != reasons.toSet() || old.parts != parts.toSet()
            old.copy(text = text.trim(), skipped = skipped, reasons = reasons.toSet(), parts = if (hurts) parts.toSet() else emptySet(),
                updatedAt = System.currentTimeMillis(),
                // Izmenjena beleska se cita ponovo.
                coachRead = old.coachRead && !changed, advice = if (changed) null else old.advice)
        }
        NoteStore.save(n)
        com.vukos.trening.data.CoachStore.clearCache()
        scope.launch { NoteStore.read(n.id) }
        onDismiss()
    }

    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { stop(); onDismiss() }, sheetState = state, containerColor = Ds.s2) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (day == LocalDate.now()) tr("Beleška za danas", "Note for today") else tr("Beleška", "Note"),
                fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ds.ink)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Današnji trening", "Today's workout"), fontSize = 13.sp, color = Ds.sub)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ds.s1).padding(4.dp)) {
                    listOf(false to tr("Treniram", "Training"), true to tr("Preskačem trening", "Skipping")).forEach { (v, label) ->
                        Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp)).background(if (skipped == v) Ds.s3 else Color.Transparent)
                            .clickable { skipped = v; if (!v) reasons.remove(Notes.NO_TIME) }, contentAlignment = Alignment.Center) {
                            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (skipped == v) Ds.ink else Ds.sub)
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (skipped) tr("Zašto", "Why") else tr("O čemu je", "What it is about"), fontSize = 13.sp, color = Ds.sub)
                val options = listOfNotNull(Notes.PAIN, Notes.SORE, Notes.TIRED, Notes.NO_TIME.takeIf { skipped }, Notes.OTHER)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { r -> Pick(Notes.reasonName(r), r in reasons, big = true) { if (r in reasons) reasons.remove(r) else reasons.add(r) } }
                }
            }
            // Delovi tela tek kad je izabran bol ili upala.
            if (hurts) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Gde", "Where"), fontSize = 13.sp, color = Ds.sub)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Notes.PARTS.forEach { p -> Pick(Notes.partName(p.key), p.key in parts, big = false) { if (p.key in parts) parts.remove(p.key) else parts.add(p.key) } }
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ds.s1).padding(horizontal = 16.dp, vertical = 14.dp)) {
                Box(Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    val shown = if (listening && partial.isNotBlank()) (text.trimEnd() + " " + partial).trim() else text
                    BasicTextField(shown, { if (!listening) text = it.take(2000) }, Modifier.fillMaxWidth().focusRequester(focus),
                        textStyle = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = Ds.ink), cursorBrush = SolidColor(Accent), readOnly = listening)
                    if (shown.isEmpty()) Text(tr("Kako se osećaš? Šta preskačeš i zašto?", "How do you feel? What do you skip and why?"), fontSize = 15.sp, color = Ds.faint)
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (listening) {
                        // Traka jacine glasa dok slusa.
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(0.4f, 0.7f, 1f, 0.6f, 0.9f, 0.5f, 0.8f, 0.45f).forEach { k ->
                                Box(Modifier.width(4.dp).height((6 + 22 * level * k).dp).clip(RoundedCornerShape(2.dp)).background(Accent))
                            }
                            Text(tr("Slušam", "Listening"), Modifier.padding(start = 8.dp), fontSize = 13.sp, color = Ds.sub)
                        }
                        Pill(tr("Gotovo", "Done"), Accent, Color.White) { stop() }
                    } else {
                        Pill(if (lang.startsWith("sr")) "Srpski" else "English", Ds.s3, Ds.sub) {
                            lang = if (lang.startsWith("sr")) "en-US" else "sr-RS"; NoteStore.speechLang = lang
                        }
                        Pill(tr("Pričaj", "Speak"), Ds.s3, Ds.ink, Icons.Filled.Mic) { startMicNow() }
                    }
                }
            }
            speechError?.let { Text(it, fontSize = 13.sp, color = Ds.danger) }
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(if (canSave) Accent else Ds.s3).clickable(enabled = canSave) { save() },
                contentAlignment = Alignment.Center,
            ) { Text(tr("Sačuvaj", "Save"), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (canSave) Color.White else Ds.faint) }
            if (initial != null) Text(tr("Obriši belešku", "Delete note"),
                Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp)).clickable { stop(); NoteStore.delete(initial.id); onDismiss() }.padding(6.dp),
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ds.danger)
        }
    }
}

@Composable
private fun Pick(text: String, on: Boolean, big: Boolean, onClick: () -> Unit) {
    Text(text, Modifier.clip(RoundedCornerShape(if (big) 16.dp else 14.dp)).background(if (on) Accent else Ds.s3).clickable(onClick = onClick)
        .padding(horizontal = if (big) 12.dp else 11.dp, vertical = if (big) 8.dp else 6.dp),
        fontSize = if (big) 14.sp else 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Ds.ink)
}

@Composable
private fun Pill(text: String, bg: Color, ink: Color, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    Row(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        icon?.let { Icon(it, null, Modifier.size(16.dp), tint = ink) }
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ink)
    }
}
