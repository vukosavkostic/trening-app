package com.vukos.trening.data

import com.vukos.trening.i18n.tr
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Lokalni "coach": pravila izvedena iz istrazivanja (vidi docs/AI_COACH_ISTRAZIVANJE.md).
 * Radi bez interneta, samo nad podacima iz baze. Svaki predlog ima "zasto" (izvor + brojeve).
 *
 * Pragovi (sazetak):
 *  - pauza: > 60-90 s je bolje za rast misica od kratkih pauza (Singer i sar. 2024), na teskim
 *    visezglobnim vezbama 2-3 min cuva ponavljanja (PubMed 24045632, 21993029; Schoenfeld 2016); preko ~3-5 min nema dodatne koristi
 *  - nedeljni volumen po misicu (frakcioni setovi: glavni misic 1, sporedni 0,5): ispod ~4 je malo,
 *    ~10-20 je uobicajen cilj (ACSM 2026, Schoenfeld 2017, Pelland 2024/2026), preko ~25 opada korist
 *  - po treningu: preko ~11 frakcionih setova za misic korist opada (Remmert 2025/2026)
 *  - ucestalost: svaki misic bar 2x nedeljno (ACSM 2026); uz isti volumen ucestalost malo menja (Schoenfeld 2019)
 *  - dvostruka progresija: svi radni setovi na vrhu raspona -> +2,5 kg (Plotkin 2022: oba nacina rade)
 *  - plato: bez napretka procenjenog 1RM-a 3 treninga zaredom
 *  - deload: pad performansi na vise vezbi ili 6-8+ nedelja bez lakse nedelje (Bell 2023 Delphi, Coleman 2024)
 *  - do otkaza: nije neophodno (Grgic 2022, Refalo 2023), produzava oporavak 24-48 h (Moran-Navarro 2017)
 *  - proteini: ~1,6 g/kg dnevno (Morton 2018); deficit > ~500 kcal ometa rast misica (Murphy i Koehler 2022)
 *  - povratak posle pauze: snaga i misici se brzo vracaju (Cumming 2024; periodicni trening RCT 2024)
 */
object Coach {

    enum class Kind { PROGRESS, REST, VOLUME, RECOVERY, PLATEAU, DELOAD, NUTRITION, CONSISTENCY }

    data class Tip(
        val id: String,
        val kind: Kind,
        /** 1 = najvaznije. */
        val priority: Int,
        val title: String,
        val text: String,
        /** Zasto: brojevi iz tvojih podataka + izvor. */
        val why: String,
    )

    data class Input(
        val workouts: List<Workout>,
        /** Svi uradjeni setovi (ukljucujuci trening [focusWorkoutId] ako postoji). */
        val sets: List<WorkoutSet>,
        val exercises: Map<String, Exercise>,
        /** Cilj iz plana po vezbi (raspon ponavljanja), ako postoji. */
        val targets: Map<String, RoutineExercise> = emptyMap(),
        /** Trening za koji se daju predlozi (pregled posle treninga); null = nedeljni pregled. */
        val focusWorkoutId: String? = null,
        val today: LocalDate = LocalDate.now(),
        val weeklyGoal: Int = 3,
        /** Merenja kilaze (dan -> kg). */
        val bodyWeights: Map<LocalDate, Double> = emptyMap(),
        /** Uneti proteini po danu (samo dani sa unosom hrane). */
        val proteinByDay: Map<LocalDate, Int> = emptyMap(),
        val zone: ZoneId = ZoneId.systemDefault(),
    )

    /** Grupe misica za coacha (vrednosti iz free-exercise-db). */
    enum class Group(private val sr: String, private val en: String, val muscles: Set<String>, val major: Boolean) {
        CHEST("Grudi", "Chest", setOf("chest"), true),
        BACK("Leđa", "Back", setOf("lats", "middle back"), true),
        SHOULDERS("Ramena", "Shoulders", setOf("shoulders"), true),
        QUADS("Kvadriceps", "Quads", setOf("quadriceps"), true),
        HAMSTRINGS("Zadnja loža", "Hamstrings", setOf("hamstrings"), true),
        GLUTES("Gluteus", "Glutes", setOf("glutes"), true),
        BICEPS("Biceps", "Biceps", setOf("biceps"), false),
        TRICEPS("Triceps", "Triceps", setOf("triceps"), false),
        CALVES("Listovi", "Calves", setOf("calves"), false),
        ABS("Stomak", "Abs", setOf("abdominals"), false);

        val label: String get() = tr(sr, en)

        companion object {
            fun of(muscle: String): Group? = entries.firstOrNull { muscle.trim().lowercase() in it.muscles }
        }
    }

    // Pragovi (vidi gore).
    const val SHORT_REST_SEC = 90
    const val VERY_SHORT_REST_SEC = 60
    const val LONG_REST_SEC = 300
    const val REP_DROP = 0.25
    const val LOW_WEEKLY_SETS = 4.0
    const val HIGH_WEEKLY_SETS = 25.0
    const val SESSION_SET_CAP = 11.0
    const val RECOVERY_HOURS = 48
    const val PROTEIN_G_PER_KG = 1.6
    const val FAST_LOSS_PCT_WEEK = 1.0
    const val RETURN_GAP_DAYS = 14
    const val DELOAD_WEEKS = 8

    private fun isWorking(s: WorkoutSet) = !s.deleted && s.done && s.setType != SetType.WARMUP

    private fun fmtSec(sec: Int) = "${sec / 60}:${"%02d".format(sec % 60)}"

    fun median(xs: List<Int>): Int? {
        if (xs.isEmpty()) return null
        val s = xs.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    /** Visezglobna vezba (pauze 2-3 min imaju najvise smisla): glavni misic + bar jedan sporedni u velikoj grupi. */
    fun isCompound(e: Exercise?): Boolean {
        if (e == null) return false
        val secondary = e.secondaryMuscles.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val big = Group.of(e.primaryMuscle)?.major == true
        return big && secondary.isNotEmpty() || secondary.size >= 2
    }

    /** Frakcioni setovi po grupi: glavni misic 1, sporedni 0,5 (najvise 1 po setu za istu grupu). */
    fun fractionalSets(sets: List<WorkoutSet>, exercises: Map<String, Exercise>): Map<Group, Double> {
        val out = mutableMapOf<Group, Double>()
        sets.filter(::isWorking).forEach { s ->
            val e = exercises[s.exerciseId] ?: return@forEach
            val credit = mutableMapOf<Group, Double>()
            Group.of(e.primaryMuscle)?.let { credit[it] = 1.0 }
            e.secondaryMuscles.split(',').mapNotNull { Group.of(it) }.forEach { g -> credit[g] = maxOf(credit[g] ?: 0.0, 0.5) }
            credit.forEach { (g, v) -> out[g] = (out[g] ?: 0.0) + v }
        }
        return out
    }

    /** Pad ponavljanja od prvog do poslednjeg radnog seta na istoj (najvecoj) tezini; null ako nema 2 takva seta. */
    fun repDrop(sets: List<WorkoutSet>): Double? {
        val w = sets.filter(::isWorking).filter { it.setType != SetType.DROP }.sortedBy { it.setIndex }
        val top = w.mapNotNull { it.weightKg }.maxOrNull() ?: return null
        val same = w.filter { it.weightKg == top && (it.reps ?: 0) > 0 }
        if (same.size < 2) return null
        val first = same.first().reps!!.toDouble()
        return (first - same.last().reps!!) / first
    }

    fun tips(input: Input): List<Tip> {
        val finished = input.workouts.filter { !it.deleted && (it.finishedAt != null || it.id == input.focusWorkoutId) }
            .sortedBy { it.startedAt }
        val byId = finished.associateBy { it.id }
        val sets = input.sets.filter { it.workoutId in byId && isWorking(it) }
        val setsByWorkout = sets.groupBy { it.workoutId }
        val focus = input.focusWorkoutId?.let { byId[it] }
        fun date(w: Workout) = JournalStats.dateOf(w, input.zone)
        val out = mutableListOf<Tip>()

        // Sesije po vezbi (najstarija prva).
        fun sessions(exId: String, upTo: Workout? = null): List<Pair<Workout, List<WorkoutSet>>> =
            finished.filter { upTo == null || it.startedAt <= upTo.startedAt }
                .mapNotNull { w -> setsByWorkout[w.id]?.filter { it.exerciseId == exId }?.takeIf { it.isNotEmpty() }?.let { w to it } }

        fun e1rm(ss: List<WorkoutSet>) = ss.maxOfOrNull { ExerciseStats.epley(it.weightKg ?: 0.0, it.reps ?: 0) } ?: 0.0
        fun name(id: String) = input.exercises[id]?.name ?: "?"

        val focusSets = focus?.let { setsByWorkout[it.id] }.orEmpty()
        val focusExercises = focusSets.sortedBy { it.exercisePosition }.map { it.exerciseId }.distinct()

        // ---- Progresija (dvostruka progresija) ----
        focusExercises.forEach { exId ->
            val t = input.targets[exId] ?: return@forEach
            val ss = focusSets.filter { it.exerciseId == exId && it.setType != SetType.DROP }
            WorkoutMath.progression(ss, t)?.let { kg ->
                out += Tip(
                    "progress:$exId", Kind.PROGRESS, 2,
                    tr("${name(exId)}: vreme je za više", "${name(exId)}: time to go up"),
                    tr("Svi setovi su stigli do ${t.repsMax ?: t.repsMin} ponavljanja. Sledeći put probaj ${WorkoutMath.fmtKg(kg)} kg i kreni od ${t.repsMin ?: t.repsMax} ponavljanja.",
                        "Every set hit ${t.repsMax ?: t.repsMin} reps. Next time try ${WorkoutMath.fmtKg(kg)} kg starting at ${t.repsMin ?: t.repsMax} reps."),
                    tr("Dvostruka progresija: prvo ponavljanja do vrha raspona, pa težina. Povećanje i težine i ponavljanja radi (Plotkin i sar. 2022).",
                        "Double progression: reps to the top of the range, then load. Both load and rep progression work (Plotkin et al. 2022)."),
                )
            }
        }

        // ---- Pauze ----
        if (focus != null) {
            val restByEx = focusExercises.associateWith { exId -> focusSets.filter { it.exerciseId == exId }.mapNotNull { it.restSec } }
            focusExercises.forEach { exId ->
                val rests = restByEx[exId].orEmpty()
                val med = median(rests) ?: return@forEach
                val drop = repDrop(focusSets.filter { it.exerciseId == exId })
                val compound = isCompound(input.exercises[exId])
                val dropped = drop != null && drop >= REP_DROP
                if (med < SHORT_REST_SEC && (dropped || (compound && med < VERY_SHORT_REST_SEC))) {
                    val pct = drop?.let { (it * 100).roundToInt() }
                    out += Tip(
                        "rest:$exId", Kind.REST, 2,
                        tr("${name(exId)}: odmaraj duže", "${name(exId)}: rest longer"),
                        tr("Pauza ti je bila oko ${fmtSec(med)}" + (if (dropped) ", a ponavljanja su pala $pct% od prvog do poslednjeg seta." else ".") +
                            " Probaj ${if (compound) "2–3 min" else "1:30–2 min"} – uradićeš više ponavljanja sa istom težinom.",
                            "Your rest was about ${fmtSec(med)}" + (if (dropped) " and reps dropped $pct% from first to last set." else ".") +
                            " Try ${if (compound) "2–3 min" else "1:30–2 min"} – you'll get more reps with the same weight."),
                        tr("Pauze duže od 60–90 s daju malo bolji rast mišića, verovatno jer čuvaju ukupan volumen (Singer i sar. 2024, meta-analiza). Sa 1 min ponavljanja padaju već od 2. seta, sa 2–3 min tek od 3.–4. (akutne studije na benč presu, PubMed 24045632 i 21993029; Schoenfeld i sar. 2016).",
                            "Rests longer than 60–90 s give slightly more growth, likely by preserving volume (Singer et al. 2024, meta-analysis). With 1 min reps drop from set 2, with 2–3 min only from set 3–4 (acute bench press studies, PubMed 24045632 and 21993029; Schoenfeld et al. 2016)."),
                    )
                }
            }
            val allRests = focusSets.mapNotNull { it.restSec }
            val medAll = median(allRests)
            if (medAll != null && allRests.size >= 6 && medAll > LONG_REST_SEC) out += Tip(
                "rest:long", Kind.REST, 4,
                tr("Pauze možeš da skratiš", "You can shorten your rests"),
                tr("Prosečna pauza ti je ${fmtSec(medAll)}. Za rast mišića 2–3 min je dovoljno – trening će biti kraći, a efekat isti.",
                    "Your typical rest is ${fmtSec(medAll)}. For muscle growth 2–3 min is enough – shorter session, same result."),
                tr("Preko ~90 s korist za rast mišića se izravnava (Singer i sar. 2024); slobodno izabrana pauza daje sličan učinak kao fiksna (studije 2023–2024).",
                    "Beyond ~90 s the hypertrophy benefit plateaus (Singer et al. 2024); self-selected rest performs similarly to fixed rest (2023–2024 studies)."),
            )
        }

        // ---- Volumen po treningu ----
        if (focus != null) {
            fractionalSets(focusSets, input.exercises).filter { it.value > SESSION_SET_CAP }.forEach { (g, v) ->
                out += Tip(
                    "session:${g.name}", Kind.VOLUME, 4,
                    tr("${g.label}: mnogo setova u jednom treningu", "${g.label}: lots of sets in one session"),
                    tr("Danas ${fmt(v)} setova za ${g.label.lowercase()}. Posle ~11 po treningu korist opada – bolje podeli na 2 treninga nedeljno.",
                        "${fmt(v)} sets for ${g.label.lowercase()} today. Past ~11 per session returns diminish – split it over 2 sessions a week."),
                    tr("Meta-regresija o volumenu po treningu: tačka opadajuće koristi ~11 frakcionih setova za hipertrofiju (Remmert i sar. 2025/2026).",
                        "Per-session volume meta-regression: diminishing returns at ~11 fractional sets for hypertrophy (Remmert et al. 2025/2026)."),
                )
            }
        }

        // ---- Oporavak: ista grupa teško radjena pre manje od 48 h ----
        if (focus != null) {
            val prev = finished.filter { it.startedAt < focus.startedAt && focus.startedAt - it.startedAt < RECOVERY_HOURS * 3_600_000L }
            val now = fractionalSets(focusSets, input.exercises)
            val before = fractionalSets(prev.flatMap { setsByWorkout[it.id].orEmpty() }, input.exercises)
            val hit = now.filter { it.value >= 4 && (before[it.key] ?: 0.0) >= 6 }.keys
            if (hit.isNotEmpty()) out += Tip(
                "recovery", Kind.RECOVERY, 3,
                tr("Kratak oporavak: ${hit.joinToString { it.label.lowercase() }}", "Short recovery: ${hit.joinToString { it.label.lowercase() }}"),
                tr("Ove mišiće si teško radio i pre manje od 48 h. Ako ti pada snaga, ostavi im bar 2 dana između treninga.",
                    "You trained these hard less than 48 h ago. If strength is dropping, give them at least 2 days between sessions."),
                tr("Posle teških setova, posebno do otkaza, snaga se vraća za 24–48 h, a nekad i 72 h (Morán-Navarro i sar. 2017; pregled 2024).",
                    "After hard sets, especially to failure, strength takes 24–48 h, sometimes 72 h, to return (Morán-Navarro et al. 2017; 2024 review)."),
            )
        }

        // ---- Plato ----
        focusExercises.forEach { exId ->
            val ss = sessions(exId, focus)
            if (ss.size < 4) return@forEach
            val span = ChronoUnit.DAYS.between(date(ss.first().first), date(ss.last().first))
            if (span < 21) return@forEach
            val last3 = ss.takeLast(3).map { e1rm(it.second) }
            val bestBefore = ss.dropLast(3).maxOf { e1rm(it.second) }
            if (bestBefore > 0 && last3.max() <= bestBefore * 1.005) out += Tip(
                "plateau:$exId", Kind.PLATEAU, 2,
                tr("${name(exId)}: stojiš u mestu", "${name(exId)}: you've stalled"),
                tr("Procenjeni 1RM nije porastao 3 treninga zaredom (najbolje ranije ${WorkoutMath.fmtKg(bestBefore.round1())} kg). Probaj jedno: dodaj 1 set, promeni raspon ponavljanja (npr. 6–8 umesto 8–12), produži pauzu ili zameni varijantu vežbe.",
                    "Estimated 1RM hasn't improved for 3 sessions (best before ${WorkoutMath.fmtKg(bestBefore.round1())} kg). Try one: add a set, change the rep range (e.g. 6–8 instead of 8–12), rest longer or swap the variation."),
                tr("Volumen ima dozni odgovor sa opadajućom koristi (Pelland i sar. 2024/2026); teži i lakši rasponi daju sličan rast, teži više snage (Lopez i sar. 2021).",
                    "Volume has a dose-response with diminishing returns (Pelland et al. 2024/2026); heavy and light ranges grow muscle similarly, heavy builds more strength (Lopez et al. 2021)."),
            )
        }

        // ---- Umor / deload ----
        run {
            val recent = finished.filter { ChronoUnit.DAYS.between(date(it), input.today) in 0..7 }
            val exIds = recent.flatMap { setsByWorkout[it.id].orEmpty() }.map { it.exerciseId }.distinct()
            var evaluated = 0
            var dropped = 0
            exIds.forEach { exId ->
                val ss = sessions(exId)
                if (ss.size < 4) return@forEach
                val last = e1rm(ss.last().second)
                val ref = ss.dropLast(1).takeLast(3).map { e1rm(it.second) }.average()
                if (ref <= 0) return@forEach
                evaluated++
                if (last < ref * 0.95) dropped++
            }
            if (evaluated >= 3 && dropped >= 3 && dropped * 2 >= evaluated) out += Tip(
                "deload:fatigue", Kind.DELOAD, 1,
                tr("Znaci umora – razmisli o lakšoj nedelji", "Signs of fatigue – consider an easier week"),
                tr("Na $dropped od $evaluated vežbi ove nedelje si slabiji 5%+ nego prošlih treninga. Jedna lakša nedelja (oko pola setova, iste težine, daleko od otkaza) obično vrati snagu.",
                    "You're 5%+ weaker on $dropped of $evaluated exercises this week vs. recent sessions. One easier week (about half the sets, same weights, far from failure) usually brings strength back."),
                tr("Međunarodni Delphi konsenzus trenera: deload smanjuje volumen i/ili intenzitet, obično svakih 4–8 nedelja ili kad padne performansa (Bell i sar. 2023). Nedelja pauze ne umanjuje rast mišića (Coleman i sar. 2024).",
                    "International coach Delphi consensus: deloads cut volume and/or intensity, typically every 4–8 weeks or when performance drops (Bell et al. 2023). A week off doesn't reduce hypertrophy (Coleman et al. 2024)."),
            )
            else {
                // Planirani deload: 8+ nedelja zaredom bez lakse nedelje.
                val weekly = (0 until 12).map { k ->
                    val ws = TrainingStats.weekStart(input.today).minusWeeks(k.toLong())
                    finished.filter { TrainingStats.weekStart(date(it)) == ws }.sumOf { setsByWorkout[it.id].orEmpty().size }
                }
                val med = median(weekly.filter { it > 0 }) ?: 0
                val streak = weekly.drop(1).takeWhile { it > 0 && it >= med * 0.6 }.size
                if (med > 0 && streak >= DELOAD_WEEKS) out += Tip(
                    "deload:planned", Kind.DELOAD, 3,
                    tr("$streak nedelja bez predaha", "$streak weeks without a break"),
                    tr("Treniraš $streak nedelja zaredom punim tempom. Planiraj jednu lakšu nedelju (oko pola setova) – nije obavezno, ali pomaže kod umora i bolova u zglobovima.",
                        "You've trained $streak weeks straight at full volume. Plan an easier week (about half the sets) – optional, but it helps with fatigue and achy joints."),
                    tr("Treneri iz Delphi studije najčešće ubacuju deload svakih 4–8 nedelja (Bell i sar. 2023).",
                        "Coaches in the Delphi study most often deload every 4–8 weeks (Bell et al. 2023)."),
                )
            }
        }

        // ---- Do otkaza ----
        run {
            val week = finished.filter { ChronoUnit.DAYS.between(date(it), input.today) in 0..6 }.flatMap { setsByWorkout[it.id].orEmpty() }
            val fail = week.count { it.setType == SetType.FAILURE }
            if (week.size >= 8 && fail * 2 >= week.size) out += Tip(
                "failure", Kind.RECOVERY, 3,
                tr("Mnogo setova do otkaza", "Lots of sets to failure"),
                tr("$fail od ${week.size} radnih setova ove nedelje je do otkaza. Na teškim vežbama stani 1–2 ponavljanja pre otkaza, a otkaz ostavi za poslednji set ili izolacione vežbe.",
                    "$fail of ${week.size} working sets this week went to failure. Stop 1–2 reps short on heavy lifts; save failure for the last set or isolation work."),
                tr("Otkaz nije neophodan za snagu i rast (Grgic i sar. 2022), korist je mala (Refalo i sar. 2023), a oporavak traje duže (Morán-Navarro 2017). ACSM 2026: otkaz nije bitan za većinu.",
                    "Failure isn't required for strength or size (Grgic et al. 2022), the benefit is small (Refalo et al. 2023) and recovery takes longer (Morán-Navarro 2017). ACSM 2026: failure doesn't matter much for most people."),
            )
        }

        // ---- Nedeljni volumen po misicu (posle bar 2 nedelje istorije) ----
        val history = finished.firstOrNull()?.let { ChronoUnit.DAYS.between(date(it), input.today) } ?: 0
        if (history >= 14) {
            val last7 = finished.filter { ChronoUnit.DAYS.between(date(it), input.today) in 0..6 }
            val week = fractionalSets(last7.flatMap { setsByWorkout[it.id].orEmpty() }, input.exercises)
            val trained28 = fractionalSets(
                finished.filter { ChronoUnit.DAYS.between(date(it), input.today) in 0..27 }.flatMap { setsByWorkout[it.id].orEmpty() },
                input.exercises,
            ).keys
            val low = Group.entries.filter { (it.major || it in trained28) && (week[it] ?: 0.0) < LOW_WEEKLY_SETS }
            if (low.isNotEmpty() && last7.isNotEmpty()) out += Tip(
                "volume:low", Kind.VOLUME, 3,
                tr("Zaostaju: ${low.joinToString { it.label.lowercase() }}", "Falling behind: ${low.joinToString { it.label.lowercase() }}"),
                tr("U poslednjih 7 dana: " + low.joinToString { "${it.label.lowercase()} ${fmt(week[it] ?: 0.0)}" } +
                    " setova. Za rast ciljaj bar ~10 nedeljno po mišiću (može i 4–6 za održavanje), podeljeno na 2 treninga.",
                    "Last 7 days: " + low.joinToString { "${it.label.lowercase()} ${fmt(week[it] ?: 0.0)}" } +
                    " sets. For growth aim for ~10 a week per muscle (4–6 maintains), split over 2 sessions."),
                tr("Setovi se broje frakciono (sporedni mišić = 0,5). Više nedeljnih setova = više rasta, sa opadajućom koristi (Pelland i sar. 2024/2026; Schoenfeld i sar. 2017). ACSM 2026: ~10 setova po mišiću nedeljno, svaki mišić 2× nedeljno.",
                    "Sets are counted fractionally (secondary muscle = 0.5). More weekly sets = more growth, with diminishing returns (Pelland et al. 2024/2026; Schoenfeld et al. 2017). ACSM 2026: ~10 sets per muscle per week, each muscle 2× a week."),
            )
            val high = week.filter { it.value > HIGH_WEEKLY_SETS }.keys
            if (high.isNotEmpty()) out += Tip(
                "volume:high", Kind.VOLUME, 4,
                tr("Puno volumena: ${high.joinToString { it.label.lowercase() }}", "High volume: ${high.joinToString { it.label.lowercase() }}"),
                tr("Preko 25 setova nedeljno za ${high.joinToString { it.label.lowercase() }}. Ako napredak stoji ili se teško oporavljaš, skini nekoliko setova.",
                    "Over 25 weekly sets for ${high.joinToString { it.label.lowercase() }}. If progress stalls or recovery suffers, drop a few sets."),
                tr("Kriva volumen–rast se izravnava pri visokim vrednostima, a nesigurnost raste (Pelland i sar. 2024/2026).",
                    "The volume–growth curve flattens at high values and uncertainty grows (Pelland et al. 2024/2026)."),
            )
            // Ucestalost: velika grupa sa dosta setova, ali samo jedan dan.
            val oncePerWeek = Group.entries.filter { g ->
                g.major && (week[g] ?: 0.0) >= 8 && last7.count { w -> (fractionalSets(setsByWorkout[w.id].orEmpty(), input.exercises)[g] ?: 0.0) >= 1 } == 1
            }
            if (oncePerWeek.isNotEmpty()) out += Tip(
                "frequency", Kind.VOLUME, 4,
                tr("Samo jednom nedeljno: ${oncePerWeek.joinToString { it.label.lowercase() }}", "Only once a week: ${oncePerWeek.joinToString { it.label.lowercase() }}"),
                tr("Iste setove podeli na 2 dana – lakše je održati kvalitet setova i manje je umora po treningu.",
                    "Split the same sets over 2 days – easier to keep set quality and less fatigue per session."),
                tr("ACSM 2026 preporučuje svaki mišić bar 2× nedeljno; uz isti volumen ucestalost malo menja (Schoenfeld i sar. 2019), ali volumen po treningu ima gornju granicu (Remmert i sar.).",
                    "ACSM 2026 recommends each muscle at least 2× a week; with equal volume frequency matters little (Schoenfeld et al. 2019), but per-session volume has a ceiling (Remmert et al.)."),
            )
        }

        // ---- Doslednost i povratak ----
        if (focus != null) {
            val prev = finished.lastOrNull { it.startedAt < focus.startedAt }
            val gap = prev?.let { ChronoUnit.DAYS.between(date(it), date(focus)) } ?: 0
            if (gap >= RETURN_GAP_DAYS) out += Tip(
                "return", Kind.CONSISTENCY, 2,
                tr("Dobrodošao nazad!", "Welcome back!"),
                tr("Pauza je bila $gap dana. Prve 1–2 nedelje idi sa ~10–20% manjom težinom i dalje od otkaza – snaga se brzo vraća.",
                    "That was a $gap-day break. For the first 1–2 weeks use ~10–20% less weight and stay further from failure – strength comes back fast."),
                tr("Posle pauze snaga i mišići se vraćaju brže nego što su prvi put stečeni (RCT periodični vs. kontinuirani trening 2024; Cumming i sar. 2024).",
                    "After a break, strength and size return faster than they were first built (2024 periodic vs. continuous RCT; Cumming et al. 2024)."),
            )
        } else {
            val last = finished.lastOrNull()
            val days = last?.let { ChronoUnit.DAYS.between(date(it), input.today) }
            if (days != null && days >= 7) out += Tip(
                "nudge", Kind.CONSISTENCY, 1,
                tr("$days dana bez treninga", "$days days without training"),
                tr("Nije bitan savršen plan – bitno je da se vratiš. I kratak trening od 30 min se računa.",
                    "A perfect plan doesn't matter – coming back does. Even a 30-minute session counts."),
                tr("ACSM 2026: najveća korist je redovno vežbanje bilo kog oblika. Rana doslednost najbolje predviđa dugoročno vežbanje (studija korisnika aplikacije 2026).",
                    "ACSM 2026: the biggest win is training regularly, in any form. Early consistency best predicts long-term adherence (2026 app-user study)."),
            )
            val ws = TrainingStats.weekStart(input.today)
            val thisWeek = finished.count { TrainingStats.weekStart(date(it)) == ws }
            val streak = TrainingStats.streak(finished.map(::date), input.weeklyGoal, input.today)
            if (streak >= 2) out += Tip(
                "streak", Kind.CONSISTENCY, 5,
                tr("$streak nedelja zaredom ispunjen cilj 🔥", "$streak weeks in a row on target 🔥"),
                tr("Ove nedelje: $thisWeek/${input.weeklyGoal}. Doslednost je najvažniji faktor napretka.",
                    "This week: $thisWeek/${input.weeklyGoal}. Consistency is the biggest driver of progress."),
                tr("ACSM 2026, pregled 137 sistematskih pregleda.", "ACSM 2026, overview of 137 systematic reviews."),
            )
        }

        // ---- Ishrana ----
        run {
            val weight = input.bodyWeights.filterKeys { !it.isAfter(input.today) }.maxByOrNull { it.key }?.value
            val days = input.proteinByDay.filterKeys { ChronoUnit.DAYS.between(it, input.today) in 0..6 }
            if (weight != null && weight > 0 && days.size >= 3) {
                val avg = days.values.average()
                val perKg = avg / weight
                if (perKg < PROTEIN_G_PER_KG * 0.9) out += Tip(
                    "protein", Kind.NUTRITION, 3,
                    tr("Malo proteina", "Low protein"),
                    tr("Prosek ${avg.roundToInt()} g dnevno (${"%.1f".format(perKg)} g/kg). Za rast mišića ciljaj ~${(weight * PROTEIN_G_PER_KG).roundToInt()} g (1,6 g/kg).",
                        "Average ${avg.roundToInt()} g a day (${"%.1f".format(perKg)} g/kg). For muscle growth aim for ~${(weight * PROTEIN_G_PER_KG).roundToInt()} g (1.6 g/kg)."),
                    tr("Meta-analiza 49 studija: korist proteina za mišićnu masu se izravnava oko 1,6 g/kg dnevno (Morton i sar. 2018).",
                        "Meta-analysis of 49 studies: the protein benefit for lean mass plateaus around 1.6 g/kg/day (Morton et al. 2018)."),
                )
            }
            // Brz gubitak kilaze: nedeljna promena iz proseka poslednjih 7 dana vs 14-20 dana ranije.
            fun avgIn(from: Long, to: Long) = input.bodyWeights.filterKeys { ChronoUnit.DAYS.between(it, input.today) in from..to }.values.takeIf { it.isNotEmpty() }?.average()
            val now = avgIn(0, 6)
            val before = avgIn(14, 20)
            if (now != null && before != null && before > 0) {
                val pctWeek = (before - now) / before * 100 / 2
                if (pctWeek > FAST_LOSS_PCT_WEEK) out += Tip(
                    "weightloss", Kind.NUTRITION, 3,
                    tr("Brzo gubiš kilažu", "You're losing weight fast"),
                    tr("Oko ${"%.1f".format(pctWeek)}% telesne mase nedeljno. Da sačuvaš mišiće, ciljaj 0,5–1% nedeljno (deficit do ~500 kcal) i drži težine na treningu.",
                        "About ${"%.1f".format(pctWeek)}% of body weight a week. To keep muscle, aim for 0.5–1% a week (deficit up to ~500 kcal) and keep your training weights."),
                    tr("Deficit energije umanjuje rast mišićne mase uz trening, a deficit veći od ~500 kcal dnevno ga može sasvim sprečiti; snaga se čuva (Murphy i Koehler 2022).",
                        "An energy deficit blunts lean-mass gains from training; deficits over ~500 kcal/day may prevent them; strength is preserved (Murphy & Koehler 2022)."),
                )
            }
        }

        return out.distinctBy { it.id }.sortedWith(compareBy<Tip> { it.priority }.thenBy { it.kind.ordinal })
    }

    private fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v).replace('.', ',')
    private fun Double.round1() = Math.round(this * 10) / 10.0

    /** Prosecna (medijan) stvarna pauza na treningu, ili null. */
    fun typicalRest(sets: List<WorkoutSet>): Int? = median(sets.filter { !it.deleted }.mapNotNull { it.restSec })

    fun fmtRest(sec: Int) = fmtSec(sec)
}
