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
                    tr("${name(exId)}: ${WorkoutMath.fmtKg(kg)} kg",
                        "${name(exId)}: ${WorkoutMath.fmtKg(kg)} kg"),
                    tr("Svi setovi su imali ${t.repsMax ?: t.repsMin} ponavljanja. Sledeći put kreni od ${t.repsMin ?: t.repsMax}.",
                        "Every set hit ${t.repsMax ?: t.repsMin} reps. Next time start at ${t.repsMin ?: t.repsMax}."),
                    tr("Kad svi setovi stignu do vrha raspona, dodaj težinu. Plotkin i sar. 2022.",
                        "When every set reaches the top of the range, add weight. Plotkin et al. 2022."),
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
                tr("${name(exId)}: odmori ${if (compound) "2–3 min" else "1:30–2 min"}",
                    "${name(exId)}: rest ${if (compound) "2–3 min" else "1:30–2 min"}"),
                tr("Pauza je bila ${fmtSec(med)}" + (if (dropped) ", a ponavljanja su pala za $pct%." else "."),
                    "Your rest was ${fmtSec(med)}" + (if (dropped) " and reps dropped $pct%." else ".")),
                tr("Duža pauza čuva ponavljanja u sledećim setovima. Singer i sar. 2024.",
                    "Longer rest keeps reps up in later sets. Singer et al. 2024."),
                    )
                }
            }
            val allRests = focusSets.mapNotNull { it.restSec }
            val medAll = median(allRests)
            if (medAll != null && allRests.size >= 6 && medAll > LONG_REST_SEC) out += Tip(
                "rest:long", Kind.REST, 4,
                tr("Pauze mogu da budu kraće",
                    "Your rests can be shorter"),
                tr("Pauza ti je oko ${fmtSec(medAll)}. Dovoljno je 2–3 min.",
                    "Your rest is about ${fmtSec(medAll)}. 2–3 min is enough."),
                tr("Posle 90 s duža pauza ne donosi više rasta. Singer i sar. 2024.",
                    "Past 90 s, longer rest adds no growth. Singer et al. 2024."),
            )
        }

        // ---- Volumen po treningu ----
        if (focus != null) {
            fractionalSets(focusSets, input.exercises).filter { it.value > SESSION_SET_CAP }.forEach { (g, v) ->
                out += Tip(
                    "session:${g.name}", Kind.VOLUME, 4,
                tr("${g.label}: ${fmt(v)} setova danas",
                    "${g.label}: ${fmt(v)} sets today"),
                tr("Posle 11 setova korist opada. Podeli ih na 2 treninga.",
                    "Past 11 sets the benefit drops. Split them over 2 sessions."),
                tr("Korist po treningu opada posle oko 11 setova za isti mišić. Remmert i sar. 2025.",
                    "The benefit per session drops after about 11 sets for one muscle. Remmert et al. 2025."),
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
                tr("Kratak oporavak: ${hit.joinToString { it.label.lowercase() }}",
                    "Short recovery: ${hit.joinToString { it.label.lowercase() }}"),
                tr("Ove mišiće si radio pre manje od 48 h. Ostavi im 2 dana između treninga.",
                    "You trained these less than 48 h ago. Give them 2 days between sessions."),
                tr("Snaga se posle teških setova vraća za 24 do 48 h. Morán-Navarro i sar. 2017.",
                    "Strength returns 24 to 48 h after hard sets. Morán-Navarro et al. 2017."),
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
                tr("${name(exId)}: bez napretka 3 treninga",
                    "${name(exId)}: no progress in 3 sessions"),
                tr("Probaj 6–8 ponavljanja, jedan set više ili dužu pauzu.",
                    "Try 6–8 reps, one more set or a longer rest."),
                tr("Promena raspona ili broja setova često pokrene napredak. Pelland i sar. 2024.",
                    "Changing the rep range or set count often restarts progress. Pelland et al. 2024."),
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
                tr("Vreme je za lakšu nedelju",
                    "Time for an easier week"),
                tr("Slabiji si na $dropped od $evaluated vežbi. Radi pola setova sa istim težinama.",
                    "You are weaker on $dropped of $evaluated exercises. Do half the sets with the same weights."),
                tr("Lakša nedelja vraća snagu i ne smanjuje mišiće. Bell i sar. 2023.",
                    "An easier week restores strength and keeps muscle. Bell et al. 2023."),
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
                tr("$streak nedelja bez predaha",
                    "$streak weeks without a break"),
                tr("Planiraj jednu lakšu nedelju sa pola setova.",
                    "Plan one easier week with half the sets."),
                tr("Treneri ubacuju lakšu nedelju na svakih 4 do 8 nedelja. Bell i sar. 2023.",
                    "Coaches add an easier week every 4 to 8 weeks. Bell et al. 2023."),
                )
            }
        }

        // ---- Do otkaza ----
        run {
            val week = finished.filter { ChronoUnit.DAYS.between(date(it), input.today) in 0..6 }.flatMap { setsByWorkout[it.id].orEmpty() }
            val fail = week.count { it.setType == SetType.FAILURE }
            if (week.size >= 8 && fail * 2 >= week.size) out += Tip(
                "failure", Kind.RECOVERY, 3,
                tr("Mnogo setova do otkaza",
                    "Many sets to failure"),
                tr("Na teškim vežbama stani 1 do 2 ponavljanja pre otkaza.",
                    "On heavy lifts stop 1 to 2 reps before failure."),
                tr("Otkaz malo doprinosi, a oporavak traje duže. Refalo i sar. 2023.",
                    "Failure adds little and recovery takes longer. Refalo et al. 2023."),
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
                tr("Malo setova: ${low.joinToString { it.label.lowercase() }}",
                    "Few sets: ${low.joinToString { it.label.lowercase() }}"),
                tr("Ove nedelje: " + low.joinToString { "${it.label.lowercase()} ${fmt(week[it] ?: 0.0)}" } + ". Ciljaj bar 10.",
                    "This week: " + low.joinToString { "${it.label.lowercase()} ${fmt(week[it] ?: 0.0)}" } + ". Aim for at least 10."),
                tr("Mišić raste od oko 10 setova nedeljno. Schoenfeld i sar. 2017.",
                    "A muscle grows from about 10 sets a week. Schoenfeld et al. 2017."),
            )
            val high = week.filter { it.value > HIGH_WEEKLY_SETS }.keys
            if (high.isNotEmpty()) out += Tip(
                "volume:high", Kind.VOLUME, 4,
                tr("Mnogo setova: ${high.joinToString { it.label.lowercase() }}",
                    "Many sets: ${high.joinToString { it.label.lowercase() }}"),
                tr("Preko 25 setova nedeljno. Ako napredak stoji, skini par setova.",
                    "Over 25 sets a week. If progress stalls, drop a few."),
                tr("Posle mnogo setova korist je sve manja. Pelland i sar. 2024.",
                    "The more sets, the smaller the gain. Pelland et al. 2024."),
            )
            // Ucestalost: velika grupa sa dosta setova, ali samo jedan dan.
            val oncePerWeek = Group.entries.filter { g ->
                g.major && (week[g] ?: 0.0) >= 8 && last7.count { w -> (fractionalSets(setsByWorkout[w.id].orEmpty(), input.exercises)[g] ?: 0.0) >= 1 } == 1
            }
            if (oncePerWeek.isNotEmpty()) out += Tip(
                "frequency", Kind.VOLUME, 4,
                tr("Samo jednom nedeljno: ${oncePerWeek.joinToString { it.label.lowercase() }}",
                    "Only once a week: ${oncePerWeek.joinToString { it.label.lowercase() }}"),
                tr("Iste setove podeli na 2 dana.",
                    "Split the same sets over 2 days."),
                tr("Isti broj setova u 2 dana daje bar isti rast, a treninzi su kraći. Schoenfeld i sar. 2019.",
                    "The same sets over 2 days grow at least as much, with shorter sessions. Schoenfeld et al. 2019."),
            )
        }

        // ---- Doslednost i povratak ----
        if (focus != null) {
            val prev = finished.lastOrNull { it.startedAt < focus.startedAt }
            val gap = prev?.let { ChronoUnit.DAYS.between(date(it), date(focus)) } ?: 0
            if (gap >= RETURN_GAP_DAYS) out += Tip(
                "return", Kind.CONSISTENCY, 2,
                tr("Dobrodošao nazad",
                    "Welcome back"),
                tr("Pauza je bila $gap dana. Prve 2 nedelje radi sa 10 do 20% manjom težinom.",
                    "Your break was $gap days. For 2 weeks use 10 to 20% less weight."),
                tr("Snaga se posle pauze brzo vraća. Cumming i sar. 2024.",
                    "Strength comes back fast after a break. Cumming et al. 2024."),
            )
        } else {
            val last = finished.lastOrNull()
            val days = last?.let { ChronoUnit.DAYS.between(date(it), input.today) }
            if (days != null && days >= 7) out += Tip(
                "nudge", Kind.CONSISTENCY, 1,
                tr("$days dana bez treninga",
                    "$days days without training"),
                tr("I kratak trening od 30 min se računa.",
                    "Even a 30 min session counts."),
                tr("Najviše napreduje onaj ko trenira redovno. ACSM 2026.",
                    "Training regularly matters most. ACSM 2026."),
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
                tr("Proteini: ${avg.roundToInt()} g dnevno",
                    "Protein: ${avg.roundToInt()} g a day"),
                tr("Ciljaj ${(weight * PROTEIN_G_PER_KG).roundToInt()} g.",
                    "Aim for ${(weight * PROTEIN_G_PER_KG).roundToInt()} g."),
                tr("Do 1,6 g po kg kilaže proteini pomažu rast. Morton i sar. 2018.",
                    "Up to 1.6 g per kg of body weight, protein helps growth. Morton et al. 2018."),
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
                tr("Brzo gubiš kilažu",
                    "You are losing weight fast"),
                tr("Oko ${"%.1f".format(pctWeek)}% nedeljno. Da sačuvaš mišiće, gubi do 1% nedeljno.",
                    "About ${"%.1f".format(pctWeek)}% a week. To keep muscle, lose up to 1% a week."),
                tr("Veliki deficit koči rast mišića. Murphy i Koehler 2022.",
                    "A large deficit slows muscle growth. Murphy and Koehler 2022."),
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

    /** Savet za jedan trening (kraj treninga). Ostali su nedeljni (Coach ekran). */
    fun isSessionTip(t: Tip) = t.id.substringBefore(':') in setOf("progress", "rest", "session", "recovery", "plateau", "return")

    /** Savet koji se proverava u Statistici (setovi po misicu). */
    fun opensStats(t: Tip) = t.id.startsWith("volume:") || t.id == "frequency"

    /** Preporucena pauza za vezbu, za traku odmora. */
    fun restHint(e: Exercise?) = if (isCompound(e)) "2–3 min" else "1:30–2 min"
}
