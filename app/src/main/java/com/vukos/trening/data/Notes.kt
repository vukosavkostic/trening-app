package com.vukos.trening.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.vukos.trening.TreningApp
import com.vukos.trening.i18n.tr
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** Saveti coacha za belesku: pitanje sutra i odgovor za "Prošlo je" i "Još smeta", ili jedan savet za sutra. */
data class NoteAdvice(
    val question: String = "",
    val betterTitle: String = "", val betterText: String = "",
    val worseTitle: String = "", val worseText: String = "",
    val tipTitle: String = "", val tipText: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("question", question).put("better_title", betterTitle).put("better_text", betterText)
        .put("worse_title", worseTitle).put("worse_text", worseText).put("tip_title", tipTitle).put("tip_text", tipText)

    companion object {
        fun fromJson(o: JSONObject?) = o?.let {
            NoteAdvice(it.optString("question"), it.optString("better_title"), it.optString("better_text"),
                it.optString("worse_title"), it.optString("worse_text"), it.optString("tip_title"), it.optString("tip_text"))
        }
    }
}

/**
 * Beleska za dan: slobodan tekst (pisan ili izgovoren), da li je trening preskocen, razlozi i delovi tela.
 * [answer] je "better" ili "worse" posle "Prošlo je" / "Još smeta", [answeredDay] dan odgovora.
 */
data class DayNote(
    val id: String = java.util.UUID.randomUUID().toString(),
    val day: Long,
    val text: String,
    val skipped: Boolean,
    val reasons: Set<String>,
    val parts: Set<String>,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val coachRead: Boolean = false,
    val advice: NoteAdvice? = null,
    val answer: String? = null,
    val answeredDay: Long? = null,
) {
    val hurts get() = Notes.PAIN in reasons || Notes.SORE in reasons

    fun toJson(): JSONObject = JSONObject().put("id", id).put("day", day).put("text", text).put("skipped", skipped)
        .put("reasons", JSONArray(reasons.toList())).put("parts", JSONArray(parts.toList())).put("created", createdAt).put("updated", updatedAt)
        .put("coach_read", coachRead).put("advice", advice?.toJson() ?: JSONObject.NULL).put("answer", answer ?: JSONObject.NULL)
        .put("answered_day", answeredDay ?: JSONObject.NULL)

    companion object {
        private fun set(a: JSONArray?) = a?.let { (0 until it.length()).map { i -> it.getString(i) }.toSet() }.orEmpty()
        fun fromJson(o: JSONObject) = DayNote(
            o.getString("id"), o.getLong("day"), o.optString("text"), o.optBoolean("skipped"), set(o.optJSONArray("reasons")), set(o.optJSONArray("parts")),
            o.optLong("created"), o.optLong("updated"), o.optBoolean("coach_read"), NoteAdvice.fromJson(o.optJSONObject("advice")),
            o.optString("answer").takeIf { it.isNotEmpty() && !o.isNull("answer") }, if (o.isNull("answered_day") || !o.has("answered_day")) null else o.getLong("answered_day"),
        )
    }
}

object Notes {
    const val PAIN = "pain"
    const val SORE = "sore"
    const val TIRED = "tired"
    const val NO_TIME = "no_time"
    const val OTHER = "other"

    /** Delovi tela: kljuc, naziv, oblik za "opterećuje ...", da li se pita "Kako je" ili "Kako su". */
    data class Part(val key: String, val sr: String, val srAcc: String, val plural: Boolean, val en: String)
    val PARTS = listOf(
        Part("shoulder", "Rame", "rame", false, "Shoulder"),
        Part("elbow", "Lakat", "lakat", false, "Elbow"),
        Part("hand", "Šaka", "šaku", false, "Hand and wrist"),
        Part("neck", "Vrat", "vrat", false, "Neck"),
        Part("back", "Leđa", "leđa", true, "Back"),
        Part("lower_back", "Krsta", "krsta", true, "Lower back"),
        Part("hip", "Kuk", "kuk", false, "Hip"),
        Part("knee", "Koleno", "koleno", false, "Knee"),
        Part("other", "Drugo", "to mesto", false, "Other"),
    )
    fun part(key: String) = PARTS.firstOrNull { it.key == key }
    fun partName(key: String) = part(key)?.let { tr(it.sr, it.en) } ?: key

    fun reasonName(r: String) = when (r) {
        PAIN -> tr("Bol ili povreda", "Pain or injury")
        SORE -> tr("Upala mišića", "Sore muscles")
        TIRED -> tr("Umor", "Tired")
        NO_TIME -> tr("Nemam vremena", "No time")
        else -> tr("Ostalo", "Other")
    }

    /* ---------- Lokalni saveti (bez Clauda) ---------- */

    fun localAdvice(n: DayNote): NoteAdvice {
        val p = n.parts.firstNotNullOfOrNull { part(it) }?.takeIf { it.key != "other" }
        if (n.hurts) {
            val q = when {
                Notes.PAIN in n.reasons && p != null -> tr("Kako ${if (p.plural) "su" else "je"} ${p.sr.lowercase()}?", "How is your ${p.en.lowercase()}?")
                Notes.PAIN in n.reasons -> tr("Kako je bol?", "How is the pain?")
                else -> tr("Kako je upala mišića?", "How are the sore muscles?")
            }
            val acc = p?.srAcc ?: tr("to mesto", "that spot")
            val accEn = p?.en?.lowercase() ?: "that spot"
            return if (Notes.PAIN in n.reasons) NoteAdvice(
                q,
                tr("Danas treniraj, malo lakše", "Train today, a bit lighter"),
                tr("Na vežbama koje opterećuju $acc kreni sa 80% težine. Ako zaboli, preskoči tu vežbu i zapiši belešku.",
                    "On exercises that load your $accEn start at 80% of the weight. If it hurts, skip that exercise and write a note."),
                tr("Danas odmori $acc", "Rest your $accEn today"),
                tr("Uradi plan koji ne opterećuje $acc. Upisao sam to u Coach pamti, pa zamene vežbi idu oko toga. Ako smeta i posle nedelju dana, javi se fizioterapeutu.",
                    "Do a plan that does not load your $accEn. It is now in Coach remembers, so exercise swaps avoid it. If it still bothers you after a week, see a physiotherapist."),
            ) else NoteAdvice(
                q,
                tr("Danas treniraj normalno", "Train as usual today"),
                tr("Upala je prošla, pa mišić može ponovo da radi punom snagom.", "The soreness is gone, so the muscle can work at full strength again."),
                tr("Danas radi druge mišiće", "Train other muscles today"),
                tr("Upala obično prođe za 2 do 3 dana. Uradi plan za mišiće koji nisu upaljeni.", "Soreness usually fades in 2 to 3 days. Do a plan for muscles that are not sore."),
            )
        }
        if (!n.skipped) return NoteAdvice()
        return when {
            TIRED in n.reasons -> NoteAdvice(tipTitle = tr("Danas probaj ponovo", "Try again today"),
                tipText = tr("Juče si preskočio trening zbog umora. Ako je energija i dalje mala, uradi lakši trening: jedan set manje po vežbi.",
                    "Yesterday you skipped because you were tired. If your energy is still low, do a lighter workout: one set less per exercise."))
            NO_TIME in n.reasons -> NoteAdvice(tipTitle = tr("Danas nastavi", "Pick it up today"),
                tipText = tr("Juče nije bilo vremena za trening. I kraći trening danas je bolji od nijednog.",
                    "Yesterday there was no time to train. Even a shorter workout today beats none."))
            else -> NoteAdvice()
        }
    }

    /** Saveti za belesku: od Clauda ako ih je dao, inace lokalni. */
    fun advice(n: DayNote): NoteAdvice = n.advice?.takeIf { it.question.isNotBlank() || it.tipText.isNotBlank() } ?: localAdvice(n)

    /**
     * Poseban predlog na Coach ekranu iz beleske:
     *  - "note_ask:<id>": od sutra do 3 dana posle beleske o bolu ili upali, dok korisnik ne odgovori
     *  - "note_answer:<id>": na dan odgovora, savet za "Prošlo je" ili "Još smeta"
     *  - "note_tip:<id>": dan posle preskocenog treninga bez bola, jedan savet
     */
    fun special(notes: List<DayNote>, today: LocalDate): CoachTip? {
        val t = today.toEpochDay()
        notes.filter { it.answeredDay == t && it.answer != null }.maxByOrNull { it.updatedAt }?.let { n ->
            val a = advice(n)
            val better = n.answer == "better"
            return CoachTip("note_answer:${n.id}", if (better) a.betterTitle else a.worseTitle, if (better) a.betterText else a.worseText, WHY, "", data(n))
        }
        val recent = notes.filter { it.day in (t - 3) until t }.sortedByDescending { it.day }
        recent.firstOrNull { it.hurts && it.answer == null }?.let { n ->
            val a = advice(n)
            if (a.question.isNotBlank()) return CoachTip("note_ask:${n.id}", a.question, noteSummary(n, today), WHY, "", data(n))
        }
        recent.firstOrNull { it.day == t - 1 && it.skipped && !it.hurts }?.let { n ->
            val a = advice(n)
            if (a.tipText.isNotBlank()) return CoachTip("note_tip:${n.id}", a.tipTitle, a.tipText, WHY, "", data(n))
        }
        return null
    }

    private fun noteSummary(n: DayNote, today: LocalDate): String {
        val ago = today.toEpochDay() - n.day
        val whenTxt = if (ago == 1L) tr("Juče", "Yesterday") else tr("Pre $ago dana", "$ago days ago")
        val what = n.parts.filter { it != "other" }.joinToString(", ") { partName(it).lowercase() }
        return when {
            n.skipped && what.isNotEmpty() -> tr("$whenTxt si preskočio trening, smetalo ti je: $what.", "$whenTxt you skipped training because of: $what.")
            n.skipped -> tr("$whenTxt si preskočio trening.", "$whenTxt you skipped training.")
            what.isNotEmpty() -> tr("$whenTxt ti je smetalo: $what.", "$whenTxt this bothered you: $what.")
            else -> tr("$whenTxt si zapisao da te nešto boli.", "$whenTxt you wrote that something hurt.")
        }
    }

    private fun data(n: DayNote) = tr("Beleška: ", "Note: ") + n.text.take(160).ifBlank { n.reasons.joinToString(", ") { reasonName(it) } }

    private val WHY get() = tr("Coach prati tvoje beleške: kad nešto boli ili preskočiš trening, sledeći dan te pita kako si i prema tome predloži trening. Coach ne postavlja dijagnozu.",
        "Coach follows your notes: when something hurts or you skip a workout, the next day it asks how you are and suggests a workout from that. Coach does not diagnose.")
}

/** Beleske se cuvaju u fajlu u aplikaciji i ulaze u rezervnu kopiju. */
object NoteStore {
    private const val FILE = "notes.json"
    var version by mutableIntStateOf(0)
        private set

    fun file() = File(TreningApp.instance.filesDir, FILE)
    private val prefs get() = TreningApp.instance.getSharedPreferences("notes", Context.MODE_PRIVATE)

    @Synchronized fun all(): List<DayNote> = runCatching {
        val f = file(); if (!f.exists()) return emptyList()
        JSONArray(f.readText()).let { a -> (0 until a.length()).map { DayNote.fromJson(a.getJSONObject(it)) } }
    }.getOrDefault(emptyList())

    @Synchronized private fun write(list: List<DayNote>) {
        val f = file(); val tmp = File(f.path + ".tmp")
        tmp.writeText(JSONArray(list.map { it.toJson() }).toString()); tmp.renameTo(f)
        version++
    }

    fun forDay(day: Long) = all().filter { it.day == day }.maxByOrNull { it.updatedAt }

    @Synchronized fun save(n: DayNote) = write(all().filter { it.id != n.id } + n)
    @Synchronized fun delete(id: String) = write(all().filter { it.id != id })

    /** "sr-RS" ili "en-US": jezik za diktiranje. */
    var speechLang: String
        get() = prefs.getString("speech_lang", "sr-RS") ?: "sr-RS"
        set(v) { prefs.edit().putString("speech_lang", v).apply() }

    /** Iz rezervne kopije: zamenjuje beleske ako je sadrzaj ispravan. */
    fun importBytes(b: ByteArray) { runCatching { JSONArray(String(b)) }.onSuccess { file().writeBytes(b); version++ } }

    /** Odgovor na pitanje coacha. "Još smeta" kod bola upisuje mesto u Coach pamti (povrede), ako ga tamo nema. */
    fun answer(id: String, better: Boolean, today: LocalDate = LocalDate.now()) {
        val n = all().firstOrNull { it.id == id } ?: return
        save(n.copy(answer = if (better) "better" else "worse", answeredDay = today.toEpochDay(), updatedAt = System.currentTimeMillis()))
        if (!better && Notes.PAIN in n.reasons) {
            val s = TreningApp.instance.settings
            val names = n.parts.filter { it != "other" }.map { Notes.partName(it) }.ifEmpty { listOf(tr("Bol", "Pain")) }
            val missing = names.filter { !s.coachInjuries.contains(it, ignoreCase = true) }
            if (missing.isNotEmpty()) {
                val date = LocalDate.ofEpochDay(n.day).let { "${it.dayOfMonth}.${it.monthValue}." }
                val line = missing.joinToString(", ") + tr(": smeta od $date (iz beleške)", ": bothers since $date (from a note)")
                s.coachInjuries = (s.coachInjuries.trim() + "\n" + line).trim()
            }
        }
        CoachStore.clearCache()
    }

    /** Claude jednom procita belesku i da pitanje i savete; bez Clauda vazi lokalni savet. */
    suspend fun read(id: String) {
        val n = all().firstOrNull { it.id == id } ?: return
        if (n.coachRead || !CoachStore.enabled || !CoachStore.online()) return
        val st = TreningApp.instance.settings
        val db = TreningApp.instance.db
        val plans = runCatching { db.routines().observeAll().first() }.getOrDefault(emptyList()).filter { !it.deleted }.sortedBy { it.sortOrder }
        val advice = runCatching {
            CoachAi.parseNote(CoachAiClient.call(CoachAi.notePrompt(n, st.coachInjuries, plans.map { it.name }, if (com.vukos.trening.i18n.Lang.en) "en" else "sr"), CoachAi.NOTE_SCHEMA))
        }.getOrNull() ?: return
        all().firstOrNull { it.id == id }?.let { save(it.copy(coachRead = true, advice = advice)) }
    }
}
