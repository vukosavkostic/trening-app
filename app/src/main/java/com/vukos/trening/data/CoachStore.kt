package com.vukos.trening.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.vukos.trening.TreningApp
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Online coach: pamcenje odgovora (nedeljni pregled, saveti posle treninga, beleske na vezbama),
 * prihvacene izmene plana sa vracanjem, i pozivi modela sa svezim sazetkom iz baze.
 */
object CoachStore {
    private val prefs get() = TreningApp.instance.getSharedPreferences("coach_ai", Context.MODE_PRIVATE)
    private val db get() = TreningApp.instance.db

    /** Menja se kad se sacuva nesto novo, da bi se ekrani osvezili. */
    var version by mutableIntStateOf(0)
        private set
    private fun bump() { version++ }

    val enabled: Boolean get() = TreningApp.instance.settings.let { it.onlineCoach && it.anthropicKey != null }

    fun online(context: Context = TreningApp.instance): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /* ---------- JSON ---------- */

    private fun changeJson(c: PlanChange?) = c?.let {
        JSONObject().put("id", it.routineExerciseId).put("sets", it.sets).put("min", it.repsMin).put("max", it.repsMax).put("kg", it.kg ?: JSONObject.NULL)
    }
    private fun changeOf(o: JSONObject?) = o?.let {
        PlanChange(it.getString("id"), it.getInt("sets"), it.getInt("min"), it.getInt("max"), if (it.isNull("kg")) null else it.getDouble("kg"))
    }
    private fun tipJson(t: AiTip) = JSONObject().put("title", t.title).put("text", t.text).put("goal", t.goal).put("why", t.why)
        .put("facts", JSONArray(t.facts.map { JSONObject().put("id", it.id).put("label", it.label).put("value", it.value) }))
        .put("change", changeJson(t.change) ?: JSONObject.NULL).put("ex", t.exerciseId ?: JSONObject.NULL).put("note", t.note)
        .put("sources", JSONArray(t.sources))
    private fun tipOf(o: JSONObject) = AiTip(
        o.getString("title"), o.getString("text"), o.optString("goal", "general"), o.getString("why"),
        o.getJSONArray("facts").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { f -> Fact(f.getString("id"), f.getString("label"), f.getString("value")) } } },
        changeOf(o.optJSONObject("change")), if (o.isNull("ex")) null else o.getString("ex"), o.optString("note"),
        o.optJSONArray("sources")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
    )

    /* ---------- Nedeljni pregled ---------- */

    data class Weekly(val week: LocalDate, val review: AiWeekly, val lang: String)

    private val lang get() = com.vukos.trening.i18n.Lang.code

    fun weekly(): Weekly? = runCatching {
        val o = JSONObject(prefs.getString("weekly", null) ?: return null)
        val tips = o.getJSONArray("tips").let { a -> (0 until a.length()).map { tipOf(a.getJSONObject(it)) } }
        Weekly(LocalDate.parse(o.getString("week")), AiWeekly(o.getBoolean("enough"), o.optString("missing"), tips), o.optString("lang", "sr"))
    }.getOrNull()?.takeIf { it.lang == lang }

    private fun saveWeekly(week: LocalDate, r: AiWeekly) {
        prefs.edit().putString("weekly", JSONObject().put("week", week.toString()).put("lang", lang).put("enough", r.enoughData).put("missing", r.missing)
            .put("tips", JSONArray(r.tips.map(::tipJson))).toString()).apply()
        bump()
    }

    /** Treba li novi nedeljni pregled: jednom nedeljno (od ponedeljka). */
    fun weeklyDue(today: LocalDate = LocalDate.now()) = weekly()?.week != TrainingStats.weekStart(today)

    /** Sazetak iz baze; [current] je trening koji se upravo zavrsava. */
    suspend fun summary(current: Pair<Workout, List<WorkoutSet>>? = null, withCatalog: Boolean = false): Triple<CoachSummary, Map<String, Exercise>, (String) -> Double?> {
        val settings = TreningApp.instance.settings
        val workouts = db.workouts().observeFinished().first()
        val sets = db.workouts().observeAllDoneSets().first()
        val exercises = db.exercises().getAll().associateBy { it.id }
        val routines = db.routines().observeAll().first()
        val items = db.routines().observeAllExercises().first()
        val body = db.body().observeAll().first()
        val food = db.food().observeRecent().first()
        val today = LocalDate.now()
        val local = Coach.weekly(today, workouts, sets, exercises, body, food)
        // Koraci poslednjih 30 dana (koliko Health Connect daje), samo ako je povezan.
        val ctx = TreningApp.instance
        val steps = if (com.vukos.trening.health.Steps.available(ctx) && com.vukos.trening.health.Steps.granted(ctx))
            (0L until 30L).mapNotNull { d -> today.minusDays(d).let { day -> com.vukos.trening.health.Steps.forDay(ctx, day)?.takeIf { it > 0 }?.let { day to it } } }.toMap()
        else emptyMap()
        val s = CoachAi.summary(today, workouts, sets, exercises, routines, items, body, food, settings.trainingGoal, settings.weeklyGoal, local, current,
            catalog = if (withCatalog) exercises.values else emptyList(), steps = steps,
            injuries = settings.coachInjuries, answers = answers().map { Triple(it.question, it.answer, it.date) }, avoid = avoided(), declinedPlans = declinedPlans(),
            readiness = ReadinessStore.all(), notes = NoteStore.all(), deloadWeek = if (DeloadStore.active()) "active" else if (DeloadStore.pending()) "pending" else "")
        val finished = workouts.filter { it.finishedAt != null }
        val lastKg: (String) -> Double? = { exId -> ExerciseStats.sessions(exId, finished, sets).lastOrNull()?.heaviest?.takeIf { it > 0 } }
        return Triple(s, exercises, lastKg)
    }

    suspend fun refreshWeekly(): AiWeekly {
        val (s, ex, lastKg) = summary()
        val r = CoachAi.parseWeekly(CoachAiClient.call(CoachAi.weeklyPrompt(s), CoachAi.WEEKLY_SCHEMA), s, ex, lastKg)
        saveWeekly(TrainingStats.weekStart(LocalDate.now()), r)
        return r
    }

    /* ---------- Za sledeci put ---------- */

    fun nextTime(workoutId: String): List<AiTip>? = prefs.getString("next_${workoutId}_$lang", null)?.let { t ->
        runCatching { JSONArray(t).let { a -> (0 until a.length()).map { tipOf(a.getJSONObject(it)) } } }.getOrNull()
    }

    suspend fun fetchNextTime(workout: Workout, sets: List<WorkoutSet>): List<AiTip> {
        val (s, ex, lastKg) = summary(workout to sets)
        val current = sets.filter { WorkoutMath.isWorking(it) && it.reps != null }.map { it.exerciseId }.toSet()
        val tips = CoachAi.parseNext(CoachAiClient.call(CoachAi.nextPrompt(s), CoachAi.NEXT_SCHEMA), s, ex, current, lastKg)
        prefs.edit().putString("next_${workout.id}_$lang", JSONArray(tips.map(::tipJson)).toString()).apply()
        return tips
    }

    /* ---------- Beleske na vezbama (od coacha, za sledeci put) ---------- */

    fun note(exerciseId: String, currentWorkoutId: String): String? = prefs.getString("note_$exerciseId", null)?.let {
        runCatching { JSONObject(it) }.getOrNull()?.takeIf { o -> o.getString("from") != currentWorkoutId }?.getString("text")
    }

    /** Posle cuvanja treninga: beleske za ove vezbe su iskoriscene, nove dolaze iz saveta. */
    fun saveNotes(workoutId: String, exerciseIds: Collection<String>, tips: List<AiTip>) {
        val e = prefs.edit()
        exerciseIds.forEach { id ->
            val old = prefs.getString("note_$id", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (old != null && old.getString("from") != workoutId) e.remove("note_$id")
        }
        tips.filter { it.exerciseId != null && it.note.isNotBlank() }.forEach {
            e.putString("note_${it.exerciseId}", JSONObject().put("from", workoutId).put("text", it.note).toString())
        }
        e.apply()
        bump()
    }

    /* ---------- Pitanja ---------- */

    /**
     * Pitanje coachu. [chat] su poslednje razmene iz razgovora (da coach razume nastavak).
     * Isto pitanje sa istim podacima i istim razgovorom vraca sacuvan odgovor (model nema podesavanje nasumicnosti,
     * pa bi svaki novi poziv mogao da da drugaciji plan). Ako odgovor ima broj koji nije u navedenim cinjenicama, pita se jos jednom.
     */
    suspend fun ask(question: String, chat: List<Pair<String, String>> = emptyList()): AiAnswer {
        val (s, ex, lastKg) = summary(withCatalog = true)
        val recent = chat.takeLast(CHAT_CONTEXT)
        val key = "ask_" + java.security.MessageDigest.getInstance("SHA-256")
            .digest("$lang|${question.trim().lowercase()}|${recent.joinToString("|") { "${it.first}>${it.second}" }}|${s.json}".toByteArray())
            .joinToString("") { "%02x".format(it) }.take(32)
        prefs.getString(key, null)?.let { saved -> runCatching { return CoachAi.parseAnswer(saved, s, ex, lastKg) } }
        val prompt = CoachAi.askPrompt(s, question, recent)
        var text = CoachAiClient.call(prompt, CoachAi.ASK_SCHEMA)
        var answer = CoachAi.parseAnswer(text, s, ex, lastKg)
        // Jos jedan pokusaj ako broj nije iz cinjenica ili ako plan ima vezbu koje nema u katalogu (ili smeta korisniku).
        val fixes = buildList {
            if (answer.askUser == null && !CoachAi.numbersOk(answer, question)) add("every number in answer must be in a fact you cite in fact_ids, with the same period")
            val bad = CoachAi.badPlanIds(text, s)
            if (answer.askUser == null && bad.isNotEmpty()) add("these exercise_id are not in exercise_catalog or are in avoid_exercises: ${bad.joinToString(", ")}. " +
                "Replace each with an exercise_id from exercise_catalog for the same muscle, keep every other exercise")
        }
        if (fixes.isNotEmpty()) {
            text = CoachAiClient.call("$prompt\n\nCheck: " + fixes.joinToString("; ") + ".", CoachAi.ASK_SCHEMA)
            answer = CoachAi.parseAnswer(text, s, ex, lastKg)
        }
        rememberAnswer(key, text)
        return answer
    }

    /** Odgovor coacha kako ga coach vidi u nastavku razgovora: tekst i plan ili izmena koju je predlozio. */
    fun chatText(a: AiAnswer): String = buildString {
        append(a.askUser?.question ?: a.answer)
        a.newPlans.forEach { p -> append("\nPlan \"${p.name}\"" + (if (p.replaces.isNotEmpty()) " (replaces ${p.replaces})" else "") + ": " +
            p.items.joinToString("; ") { "${it.exerciseId} ${it.sets}x${it.repsMin}-${it.repsMax}" + (it.kg?.let { k -> " ${k}kg" } ?: "") + (if (it.change.isNotEmpty()) " ${it.change}" else "") }) }
        a.reorder?.let { r -> append("\nNew order: " + r.joinToString(", ")) }
        if (a.schedule.isNotEmpty()) append("\nWeek: " + a.schedule.joinToString("; ") { "${CoachAi.DAYS[it.day]} ${it.plan.ifEmpty { "rest" }}" })
        a.change?.let { c -> append("\nChange: ${c.routineExerciseId} ${c.sets}x${c.repsMin}-${c.repsMax}") }
    }

    /** Cuva poslednjih 20 odgovora. */
    private fun rememberAnswer(key: String, text: String) {
        val keys = JSONArray(prefs.getString("ask_keys", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } }.filter { it != key } + key
        val e = prefs.edit().putString(key, text)
        keys.dropLast(20).forEach { e.remove(it) }
        e.putString("ask_keys", JSONArray(keys.takeLast(20)).toString()).apply()
    }

    /* ---------- Sta coach pamti o korisniku (u Podesavanjima, ne brise se sa kesom) ---------- */

    data class UserAnswer(val question: String, val answer: String, val date: String)

    fun answers(): List<UserAnswer> = runCatching {
        JSONArray(TreningApp.instance.settings.coachAnswers).let { a ->
            (0 until a.length()).map { a.getJSONObject(it).let { o -> UserAnswer(o.getString("q"), o.getString("a"), o.optString("date")) } }
        }
    }.getOrDefault(emptyList())

    private fun saveAnswers(list: List<UserAnswer>) {
        TreningApp.instance.settings.coachAnswers =
            JSONArray(list.takeLast(20).map { JSONObject().put("q", it.question).put("a", it.answer).put("date", it.date) }).toString()
        memoryChanged()
        bump()
    }

    /** Odgovor na pitanje coacha koji vazi i ubuduce; isto pitanje dobija novi odgovor. */
    fun rememberUserAnswer(question: String, answer: String) =
        saveAnswers(answers().filter { it.question != question } + UserAnswer(question, answer, LocalDate.now().toString()))

    fun forgetUserAnswer(a: UserAnswer) = saveAnswers(answers().filter { it != a })

    fun avoided(): Set<String> = runCatching {
        JSONArray(TreningApp.instance.settings.coachAvoid).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
    }.getOrDefault(emptySet())

    /** "Smeta mi": vezba vise ne ulazi u predloge. */
    fun avoid(exerciseId: String, on: Boolean = true) {
        val set = if (on) avoided() + exerciseId else avoided() - exerciseId
        TreningApp.instance.settings.coachAvoid = JSONArray(set.toList()).toString()
        memoryChanged()
        bump()
    }

    /* ---------- Razgovori u "Pitaj Coach": svi, u datoteci na telefonu, sa naslovom ---------- */

    /** Jedna razmena: pitanje i odgovor (JSON iz [answerJson], da se kartice plana i izmena prikazu kao pre). */
    data class ChatEntry(val question: String, val answerJson: String)
    data class Conversation(val id: String, val title: String, val updated: Long, val entries: List<ChatEntry>)

    fun conversations(): List<Conversation> = runCatching {
        JSONArray(chatFile().takeIf { it.exists() }?.readText() ?: "[]").let { a -> (0 until a.length()).map { conversationOf(a.getJSONObject(it)) } }
    }.getOrDefault(emptyList()).sortedByDescending { it.updated }

    private fun writeConversations(list: List<Conversation>) {
        val text = JSONArray(list.sortedByDescending { it.updated }.map(::conversationJson)).toString()
        // Prvo u privremenu datoteku pa zamena, da se razgovori ne izgube ako se upis prekine.
        val f = chatFile()
        val tmp = java.io.File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
        bump()
    }

    /** Dodaje razmenu u razgovor [id] (null = nov razgovor) i vraca id razgovora. Naslov daje coach u prvom odgovoru. */
    fun addExchange(id: String?, question: String, answerJson: String, title: String): String {
        val all = conversations()
        val old = all.firstOrNull { it.id == id }
        val c = Conversation(
            old?.id ?: java.util.UUID.randomUUID().toString(),
            old?.title?.takeIf { it.isNotBlank() } ?: title.ifBlank { question.take(40) },
            System.currentTimeMillis(),
            (old?.entries ?: emptyList()) + ChatEntry(question, answerJson),
        )
        writeConversations(all.filter { it.id != c.id } + c)
        markDirty(c.id)
        return c.id
    }


    fun chatFile() = java.io.File(TreningApp.instance.filesDir, CHAT_FILE)
    const val CHAT_FILE = "coach_chats.json"

    /* ---------- Sinhronizacija (Notion) i rezervna kopija ---------- */

    /** Razgovori i "Coach pamti" koji jos nisu poslati u Notion. */
    fun dirtyChats(): Set<String> = runCatching { JSONArray(prefs.getString("chat_dirty", "[]")).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } }.getOrDefault(emptySet())
    private fun setDirty(ids: Set<String>) { prefs.edit().putString("chat_dirty", JSONArray(ids.toList()).toString()).apply() }
    private fun markDirty(id: String) { setDirty(dirtyChats() + id); scheduleSync() }
    fun chatSynced(id: String, pageId: String?) {
        setDirty(dirtyChats() - id)
        prefs.edit().apply { if (pageId == null) remove("chat_page_$id") else putString("chat_page_$id", pageId) }.apply()
    }
    fun chatPage(id: String): String? = prefs.getString("chat_page_$id", null)
    const val MEMORY_ID = "coach_memory"

    private fun scheduleSync() {
        if (TreningApp.instance.settings.notionConfigured) com.vukos.trening.notion.SyncWorker.request(TreningApp.instance)
    }

    fun conversationJson(c: Conversation): JSONObject = JSONObject().put("id", c.id).put("title", c.title).put("updated", c.updated)
        .put("entries", JSONArray(c.entries.map { JSONObject().put("q", it.question).put("a", it.answerJson) }))

    fun conversationOf(o: JSONObject) = Conversation(o.getString("id"), o.optString("title"), o.optLong("updated"),
        o.getJSONArray("entries").let { e -> (0 until e.length()).map { e.getJSONObject(it).let { x -> ChatEntry(x.getString("q"), x.getString("a")) } } })

    /** Dodaje razgovore kojih nema; postojeci se zamenjuju samo ako je dosli noviji (vise poruka ili kasnije menjan). */
    fun importConversations(list: List<Conversation>): Int {
        val local = conversations().associateBy { it.id }.toMutableMap()
        var n = 0
        list.forEach { c ->
            val old = local[c.id]
            if (old == null || c.entries.size > old.entries.size || (c.entries.size == old.entries.size && c.updated > old.updated)) { local[c.id] = c; n++ }
        }
        if (n > 0) writeConversations(local.values.toList())
        return n
    }

    /** Povrede, odgovori i vezbe koje smetaju, kao jedan JSON. */
    fun memoryJson(): JSONObject {
        val st = TreningApp.instance.settings
        return JSONObject().put("injuries", st.coachInjuries).put("answers", JSONArray(st.coachAnswers)).put("avoid", JSONArray(st.coachAvoid))
            .put("updated", prefs.getLong("memory_updated", 0L))
    }

    /** Uvoz: [force] (rezervna kopija) zamenjuje; iz Notiona samo ako je dosli noviji. */
    fun importMemory(o: JSONObject, force: Boolean) {
        if (!force && o.optLong("updated") <= prefs.getLong("memory_updated", 0L)) return
        val st = TreningApp.instance.settings
        st.coachInjuries = o.optString("injuries")
        st.coachAnswers = (o.optJSONArray("answers") ?: JSONArray()).toString()
        st.coachAvoid = (o.optJSONArray("avoid") ?: JSONArray()).toString()
        prefs.edit().putLong("memory_updated", o.optLong("updated")).apply()
        bump()
    }

    private fun memoryChanged() { prefs.edit().putLong("memory_updated", System.currentTimeMillis()).apply(); markDirty(MEMORY_ID) }

    fun setInjuries(text: String) { TreningApp.instance.settings.coachInjuries = text; memoryChanged() }
    /** Koliko poslednjih razmena coach dobija uz pitanje. */
    const val CHAT_CONTEXT = 3

    /** Odgovor za cuvanje u razgovoru: onakav kakav je bio (vec proveren), bez ponovne provere sa danasnjim podacima. */
    fun answerJson(a: AiAnswer): String = JSONObject().put("answer", a.answer)
        .put("facts", JSONArray(a.facts.map { JSONObject().put("id", it.id).put("label", it.label).put("value", it.value) }))
        .put("change", changeJson(a.change) ?: JSONObject.NULL)
        .put("plans", JSONArray(a.newPlans.map { p -> JSONObject().put("name", p.name).put("replaces", p.replaces).put("items", JSONArray(p.items.map {
            JSONObject().put("ex", it.exerciseId).put("sets", it.sets).put("min", it.repsMin).put("max", it.repsMax)
                .put("kg", it.kg ?: JSONObject.NULL).put("change", it.change).put("instead", it.insteadOf) })) }))
        .put("schedule", JSONArray(a.schedule.map { JSONObject().put("day", it.day).put("plan", it.plan) }))
        .put("reorder", a.reorder?.let { JSONArray(it) } ?: JSONObject.NULL)
        .put("sources", JSONArray(a.sources))
        .put("ask", a.askUser?.let { JSONObject().put("q", it.question).put("options", JSONArray(it.options)).put("remember", it.remember) } ?: JSONObject.NULL)
        .toString()

    fun answerOf(json: String): AiAnswer? = runCatching {
        val o = JSONObject(json)
        AiAnswer(
            o.getString("answer"),
            o.getJSONArray("facts").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { f -> Fact(f.getString("id"), f.getString("label"), f.getString("value")) } } },
            changeOf(o.optJSONObject("change")),
            (o.optJSONArray("plans")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: listOfNotNull(o.optJSONObject("plan"))).map { p ->
                NewPlan(p.getString("name"), p.getJSONArray("items").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { i ->
                NewPlanItem(i.getString("ex"), i.getInt("sets"), i.getInt("min"), i.getInt("max"),
                    if (i.isNull("kg") || !i.has("kg")) null else i.getDouble("kg"), i.optString("change"), i.optString("instead")) } } },
                    p.optString("replaces")) },
            o.optJSONArray("sources")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
            o.optJSONObject("ask")?.let { q -> AskUser(q.getString("q"), q.getJSONArray("options").let { a -> (0 until a.length()).map { a.getString(it) } }, q.optBoolean("remember")) },
            reorder = o.optJSONArray("reorder")?.let { a -> (0 until a.length()).map { a.getString(it) } },
            schedule = o.optJSONArray("schedule")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).let { d -> ScheduleDay(d.getInt("day"), d.getString("plan")) } } }.orEmpty(),
        )
    }.getOrNull()


    suspend fun questions(): List<String> = CoachAi.suggestedQuestions(summary().first)

    /* ---------- Izmene plana ---------- */

    /** Stanje izmene: null = nije odluceno, "accepted", "declined", "undone". */
    fun decision(change: PlanChange): String? = prefs.getString("dec_${key(change)}", null)
    private fun key(c: PlanChange) = "${c.routineExerciseId}_${c.sets}_${c.repsMin}_${c.repsMax}_${c.kg}"

    fun decline(change: PlanChange) { prefs.edit().putString("dec_${key(change)}", "declined").apply(); bump() }

    /** Upisuje izmenu u plan i pamti staru vrednost, da bi mogla da se vrati. */
    suspend fun accept(change: PlanChange): Boolean {
        val item = db.routines().getExercise(change.routineExerciseId) ?: return false
        val r = db.routines().get(item.routineId) ?: return false
        db.routines().upsertExercises(listOf(item.copy(targetSets = change.sets, repsMin = change.repsMin, repsMax = change.repsMax, targetKg = change.kg)))
        db.routines().upsert(r.copy(updatedAt = System.currentTimeMillis(), dirty = true))
        val hist = JSONArray(prefs.getString("history", "[]"))
        hist.put(JSONObject().put("key", key(change)).put("id", item.id).put("at", System.currentTimeMillis())
            .put("before", JSONObject().put("sets", item.targetSets).put("min", item.repsMin ?: JSONObject.NULL)
                .put("max", item.repsMax ?: JSONObject.NULL).put("kg", item.targetKg ?: JSONObject.NULL)))
        prefs.edit().putString("history", hist.toString()).putString("dec_${key(change)}", "accepted").apply()
        bump()
        return true
    }

    /** Vraca vrednost plana od pre prihvacene izmene. */
    suspend fun undo(change: PlanChange): Boolean {
        val hist = JSONArray(prefs.getString("history", "[]"))
        val entry = (hist.length() - 1 downTo 0).map { hist.getJSONObject(it) }.firstOrNull { it.getString("key") == key(change) } ?: return false
        val item = db.routines().getExercise(entry.getString("id")) ?: return false
        val b = entry.getJSONObject("before")
        db.routines().upsertExercises(listOf(item.copy(
            targetSets = b.getInt("sets"), repsMin = if (b.isNull("min")) null else b.getInt("min"),
            repsMax = if (b.isNull("max")) null else b.getInt("max"), targetKg = if (b.isNull("kg")) null else b.getDouble("kg"),
        )))
        db.routines().get(item.routineId)?.let { db.routines().upsert(it.copy(updatedAt = System.currentTimeMillis(), dirty = true)) }
        prefs.edit().putString("dec_${key(change)}", "undone").apply()
        bump()
        return true
    }

    /* ---------- Nov plan od coacha ---------- */

    private fun planKey(p: NewPlan) = "plan_" + (p.name + p.items.joinToString { "${it.exerciseId}${it.sets}${it.repsMin}${it.repsMax}" }).hashCode()

    /** Id plana koji je dodat iz ovog predloga, ili null. */
    fun addedPlan(p: NewPlan): String? = prefs.getString(planKey(p), null)?.takeIf { it != "declined" }
    fun planDeclined(p: NewPlan) = prefs.getString(planKey(p), null) == "declined"
    fun declinePlan(p: NewPlan) {
        val names = p.items.joinToString(", ") { it.exerciseId }
        val list = (declinedPlans() + "${p.name}: $names").takeLast(10)
        prefs.edit().putString(planKey(p), "declined").putString("declined_plans", JSONArray(list).toString()).apply(); bump()
    }

    /** Odbijeni planovi (naziv i id vezbi), da ih coach ne predlaze ponovo. */
    fun declinedPlans(): List<String> = runCatching {
        JSONArray(prefs.getString("declined_plans", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } }
    }.getOrDefault(emptyList())

    /** Dodaje plan na kraj "Moji planovi" (i u rotaciju), sa vezbama iz predloga. */
    /** [skip]: vezbe koje korisniku smetaju ne ulaze u plan; predlog se pamti kao dodat. */
    suspend fun addPlan(p: NewPlan, skip: Set<String> = emptySet()): String {
        val order = (db.routines().observeAll().first().maxOfOrNull { it.sortOrder } ?: -1) + 1
        val r = Routine(name = p.name, sortOrder = order, notes = com.vukos.trening.i18n.tr("Predlog coacha", "Suggested by Coach"))
        db.routines().upsert(r)
        db.routines().upsertExercises(p.items.filter { it.exerciseId !in skip }.mapIndexed { i, it ->
            RoutineExercise(routineId = r.id, exerciseId = it.exerciseId, position = i, targetSets = it.sets, repsMin = it.repsMin, repsMax = it.repsMax)
        })
        prefs.edit().putString(planKey(p), r.id).apply()
        bump()
        return r.id
    }

    /* ---------- Poboljsan plan: menja postojeci plan ---------- */

    /** Primenjen poboljsan plan: stare stavke (JSON) za "Vrati", ili null. */
    fun appliedPlan(p: NewPlan): String? = prefs.getString("applied_" + planKey(p), null)

    /** Zamenjuje vezbe plana [NewPlan.replaces] vezbama iz predloga; stare stavke se pamte za "Vrati". */
    suspend fun applyPlan(p: NewPlan, skip: Set<String> = emptySet()) {
        val dao = db.routines()
        val r = dao.get(p.replaces) ?: return
        val old = dao.getExercises(r.id)
        val oldJson = JSONArray(old.map { JSONObject().put("ex", it.exerciseId).put("sets", it.targetSets).put("min", it.repsMin ?: JSONObject.NULL)
            .put("max", it.repsMax ?: JSONObject.NULL).put("kg", it.targetKg ?: JSONObject.NULL).put("notes", it.notes) })
        dao.clearExercises(r.id)
        dao.upsertExercises(p.items.filter { it.exerciseId !in skip }.mapIndexed { i, it ->
            RoutineExercise(routineId = r.id, exerciseId = it.exerciseId, position = i, targetSets = it.sets, repsMin = it.repsMin, repsMax = it.repsMax,
                targetKg = it.kg, notes = old.firstOrNull { o -> o.exerciseId == it.exerciseId }?.notes.orEmpty())
        })
        dao.upsert(r.copy(updatedAt = System.currentTimeMillis(), dirty = true))
        prefs.edit().putString("applied_" + planKey(p), oldJson.toString()).apply()
        ProgressStore.markSeen(r.id)
        bump()
    }

    /** "Vrati": plan dobija vezbe koje je imao pre primene. */
    suspend fun undoPlan(p: NewPlan) {
        val json = appliedPlan(p) ?: return
        val dao = db.routines()
        val r = dao.get(p.replaces) ?: return
        val a = JSONArray(json)
        dao.clearExercises(r.id)
        dao.upsertExercises((0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            RoutineExercise(routineId = r.id, exerciseId = o.getString("ex"), position = i, targetSets = o.getInt("sets"),
                repsMin = if (o.isNull("min")) null else o.getInt("min"), repsMax = if (o.isNull("max")) null else o.getInt("max"),
                targetKg = if (o.isNull("kg")) null else o.getDouble("kg"), notes = o.optString("notes"))
        } })
        dao.upsert(r.copy(updatedAt = System.currentTimeMillis(), dirty = true))
        prefs.edit().remove("applied_" + planKey(p)).apply()
        bump()
    }

    /* ---------- Nov redosled planova ---------- */

    private fun orderKey(ids: List<String>) = "order_" + ids.joinToString(",").hashCode()
    /** Prethodni redosled ako je ovaj predlog primenjen (za Vrati), ili null. */
    fun orderApplied(ids: List<String>): List<String>? = prefs.getString(orderKey(ids), null)?.takeIf { it != "declined" }?.split(",")
    fun orderDeclined(ids: List<String>) = prefs.getString(orderKey(ids), null) == "declined"
    fun declineOrder(ids: List<String>) { prefs.edit().putString(orderKey(ids), "declined").apply(); bump() }

    /** Postavlja redosled planova (rotaciju); planovi kojih nema u predlogu idu na kraj, istim redom. */
    private suspend fun setOrder(ids: List<String>) {
        val all = db.routines().observeAll().first()
        val ordered = ids.mapNotNull { id -> all.firstOrNull { it.id == id } } + all.filter { it.id !in ids }
        val now = System.currentTimeMillis()
        ordered.forEachIndexed { i, r -> if (r.sortOrder != i) db.routines().upsert(r.copy(sortOrder = i, updatedAt = now, dirty = true)) }
    }

    suspend fun applyOrder(ids: List<String>) {
        val before = db.routines().observeAll().first().map { it.id }
        setOrder(ids)
        prefs.edit().putString(orderKey(ids), before.joinToString(",")).apply()
        bump()
    }

    suspend fun undoOrder(ids: List<String>) {
        orderApplied(ids)?.let { setOrder(it) }
        prefs.edit().remove(orderKey(ids)).apply()
        bump()
    }

    /** Uklanja plan dodat iz predloga. */
    suspend fun removePlan(p: NewPlan) {
        addedPlan(p)?.let { db.routines().softDelete(it) }
        prefs.edit().remove(planKey(p)).apply()
        bump()
    }

    /** Opis stavke plana za prikaz pre i posle: "3 × 8 do 12, 80 kg". */
    suspend fun describe(change: PlanChange): Triple<String, String, String>? {
        val item = db.routines().getExercise(change.routineExerciseId) ?: return null
        val name = db.exercises().get(item.exerciseId)?.name ?: "?"
        fun line(sets: Int, a: Int?, b: Int?, kg: Double?): String {
            val reps = when { a == null -> ""; b == null || b == a -> " × $a"; else -> " × $a ${com.vukos.trening.i18n.tr("do", "to")} $b" }
            val w = kg?.let { ", " + WorkoutMath.fmtKg(it).let { v -> if (com.vukos.trening.i18n.Lang.en) v else v.replace('.', ',') } + " kg" } ?: ""
            return "$sets$reps$w"
        }
        return Triple(name, line(item.targetSets, item.repsMin, item.repsMax, item.targetKg), line(change.sets, change.repsMin, change.repsMax, change.kg))
    }

    /** Uklanja sve sto je coach zapamtio (kad se online coach iskljuci, ostaje samo istorija izmena). */
    fun clearCache() {
        val e = prefs.edit()
        // Razgovor i ono sto coach pamti o korisniku (povrede, odgovori) ostaju.
        prefs.all.keys.filter { it == "weekly" || it == "ask_keys" || it.startsWith("next_") || it.startsWith("note_") || it.startsWith("ask_") }.forEach { e.remove(it) }
        e.apply(); bump()
    }
}
