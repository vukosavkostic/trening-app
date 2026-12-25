package com.vukos.trening.data

import com.vukos.trening.i18n.Lang
import com.vukos.trening.i18n.tr

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** Jedan savet: naslov, recenica sa brojevima, razlog i izvor (razlog i izvor se otvaraju na ikonicu). */
data class CoachTip(val id: String, val title: String, val text: String, val why: String, val source: String,
    /** Tvoji podaci na kojima savet pociva (prikazuju se u "Zašto"). */
    val data: String = "")

/**
 * Coach: pravila iz istrazivanja o treningu snage, primenjena na tvoje podatke (bez interneta).
 *  - [weekly]: saveti za poslednjih 7 dana (setovi po misicu, ucestalost, otkaz, laksa nedelja,
 *    proteini, kilaza, dani bez treninga)
 *  - [nextTime]: saveti za pojedine vezbe posle treninga (tezina, plato, pauza)
 */
object Coach {
    /** Veliki misici za koje se broje nedeljni setovi. */
    val MAJOR = listOf("chest", "lats", "middle back", "shoulders", "quadriceps", "hamstrings", "glutes", "biceps", "triceps")
    const val SETS_MIN = 10
    const val SETS_MAX = 20
    const val PROTEIN_G_PER_KG = 1.6

    /** Procena trajanja jednog seta: pauza = razmak izmedju dva stiklirana seta minus ovo. */
    const val SET_WORK_SEC = 30
    /** Kraci razmak znaci da su setovi stiklirani naknadno, duzi je prekid treninga: pauza se ne cuva. */
    const val MIN_GAP_SEC = 40
    const val MAX_GAP_SEC = 15 * 60

    fun restFromGap(gapSec: Long): Int? =
        if (gapSec < MIN_GAP_SEC || gapSec > MAX_GAP_SEC) null else (gapSec - SET_WORK_SEC).toInt()

    /* ---------- Nedeljni saveti ---------- */

    fun weekly(
        today: LocalDate,
        workouts: List<Workout>,
        doneSets: List<WorkoutSet>,
        exercises: Map<String, Exercise>,
        body: List<BodyEntry>,
        food: List<FoodEntry>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<CoachTip> {
        val finished = workouts.filter { it.finishedAt != null && !it.deleted }
        val dateOf = finished.associate { it.id to JournalStats.dateOf(it, zone) }
        val working = doneSets.filter { it.workoutId in dateOf && it.done && WorkoutMath.isWorking(it) }
        val from = today.minusDays(6)
        val week = working.filter { dateOf.getValue(it.workoutId).let { d -> !d.isBefore(from) && !d.isAfter(today) } }
        // Setovi po misicu se racunaju tek kad postoji bar nedelju dana istorije.
        val fullWeek = dateOf.values.minOrNull()?.let { !it.isAfter(from) } == true
        return buildList {
            daysOff(today, dateOf.values.toList())?.let(::add)
            if (fullWeek) {
                val credit = muscleCredit(week, exercises)
                val recent = muscleCredit(working.filter { !dateOf.getValue(it.workoutId).isBefore(today.minusDays(27)) }, exercises).keys
                lowVolume(credit, recent)?.let(::add)
                frequency(week, exercises, dateOf)?.let(::add)
                highVolume(credit)?.let(::add)
            }
            protein(today, food, body)?.let(::add)
            weightRate(today, body)?.let(::add)
            failure(week)?.let(::add)
            deload(today, finished, working, dateOf)?.let(::add)
        }
    }

    /** Setovi po misicu: glavni misic ceo set, sporedni pola seta (samo veliki misici). */
    private fun muscleCredit(sets: List<WorkoutSet>, exercises: Map<String, Exercise>): Map<String, Double> {
        val out = mutableMapOf<String, Double>()
        sets.forEach { s ->
            val ex = exercises[s.exerciseId] ?: return@forEach
            if (ex.primaryMuscle in MAJOR) out[ex.primaryMuscle] = (out[ex.primaryMuscle] ?: 0.0) + 1.0
            ex.secondaryList.filter { it != ex.primaryMuscle && it in MAJOR }.forEach { m -> out[m] = (out[m] ?: 0.0) + 0.5 }
        }
        return out
    }

    private fun muscleName(m: String) = muscleLabels[m] ?: m

    private fun list(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> items.dropLast(1).joinToString(", ") + tr(" i ", " and ") + items.last()
    }

    private const val SETS_SOURCE = "Schoenfeld, Ogborn i Krieger 2017, Journal of Sports Sciences (meta-analiza); Pelland i sar. 2024, meta-analiza doze treninga"

    private fun lowVolume(credit: Map<String, Double>, recent: Set<String>): CoachTip? {
        val low = MAJOR.filter { it in recent }.map { it to (credit[it] ?: 0.0) }.filter { it.second < SETS_MIN }
            .sortedBy { it.second }.take(3)
        if (low.isEmpty()) return null
        val items = low.map { (m, v) -> "${muscleName(m)} ${num(v)}" }
        return CoachTip(
            "volume_low",
            tr("Dodaj setove", "Add sets"),
            tr("U poslednjih 7 dana: ${list(items)}. Za rast mišića cilj je $SETS_MIN do $SETS_MAX setova nedeljno po mišiću.",
                "In the last 7 days: ${list(items)}. For muscle growth aim for $SETS_MIN to $SETS_MAX sets per muscle each week."),
            tr("Više nedeljnih setova daje veći rast mišića, do oko 20 setova po mišiću. Ispod 10 rast je sporiji. Sporedni mišić u vežbi broji se kao pola seta.",
                "More weekly sets give more muscle growth, up to about 20 sets per muscle. Below 10, growth is slower. A secondary muscle in an exercise counts as half a set."),
            SETS_SOURCE,
        )
    }

    private fun highVolume(credit: Map<String, Double>): CoachTip? {
        val high = MAJOR.map { it to (credit[it] ?: 0.0) }.filter { it.second > SETS_MAX }.sortedByDescending { it.second }.take(3)
        if (high.isEmpty()) return null
        val items = high.map { (m, v) -> "${muscleName(m)} ${num(v)}" }
        return CoachTip(
            "volume_high",
            tr("Manje setova je dovoljno", "Fewer sets will do"),
            tr("U poslednjih 7 dana: ${list(items)}. Preko $SETS_MAX setova nedeljno po mišiću donosi malo više rasta, a mnogo više umora.",
                "In the last 7 days: ${list(items)}. Beyond $SETS_MAX sets per muscle each week you gain little more growth and a lot more fatigue."),
            tr("Rast mišića raste sa brojem setova, ali je svaki sledeći set vredan sve manje. Iznad oko 20 setova nedeljno umor raste brže od koristi.",
                "Growth rises with the number of sets, but each extra set is worth less. Above about 20 sets a week, fatigue grows faster than the benefit."),
            SETS_SOURCE,
        )
    }

    /** Misici sa dosta setova koji su radjeni samo jedan dan u poslednjih 7 dana. */
    private fun frequency(week: List<WorkoutSet>, exercises: Map<String, Exercise>, dateOf: Map<String, LocalDate>): CoachTip? {
        val byDay = week.groupBy { dateOf.getValue(it.workoutId) }.mapValues { (_, s) -> muscleCredit(s, exercises) }
        val once = MAJOR.mapNotNull { m ->
            val days = byDay.values.mapNotNull { it[m] }.filter { it >= 2.0 }
            val total = byDay.values.sumOf { it[m] ?: 0.0 }
            if (days.size == 1 && total >= 6.0) m else null
        }.take(3)
        if (once.isEmpty()) return null
        val names = list(once.map(::muscleName)).replaceFirstChar { it.uppercase() }
        return CoachTip(
            "frequency",
            tr("Isti mišić dva puta nedeljno", "Train each muscle twice a week"),
            tr("$names si radio samo jedan dan u poslednjih 7 dana. Podeli iste setove na dva treninga.",
                "$names got just one day in the last 7 days. Split the same sets over two workouts."),
            tr("Kad je broj setova isti, rad mišića dva puta nedeljno daje nešto veći rast nego jednom nedeljno.",
                "With the same number of sets, training a muscle twice a week gives a bit more growth than once a week."),
            "Schoenfeld, Ogborn i Krieger 2016, Sports Medicine (meta-analiza)",
        )
    }

    private fun daysOff(today: LocalDate, dates: List<LocalDate>): CoachTip? {
        if (dates.size < 3) return null
        val d = ChronoUnit.DAYS.between(dates.max(), today).toInt()
        if (d < 6) return null
        val why = tr("Snaga se za 2 do 3 nedelje pauze skoro ne menja. Posle dužih pauza opada postepeno, a vraća se brže nego što se prvi put gradila.",
            "Strength barely changes over 2 to 3 weeks off. After longer breaks it drops slowly, and it comes back faster than it was first built.")
        val src = "Bosquet i sar. 2013, Scandinavian Journal of Medicine and Science in Sports (meta-analiza)"
        return if (d >= 21) CoachTip(
            "days_off", tr("Vrati se postepeno", "Ease back in"),
            tr("Poslednji trening je bio pre $d dana. Na prvom treningu smanji težine za oko 10%, pa nastavi kao ranije.",
                "Your last workout was $d days ago. Lower the weights by about 10% in the first workout, then carry on as before."),
            why, src,
        ) else CoachTip(
            "days_off", tr("Vreme je za trening", "Time to train"),
            tr("Poslednji trening je bio pre $d dana. Snaga se drži, pa nastavi sa istim težinama.",
                "Your last workout was $d days ago. Your strength is still there, so keep the same weights."),
            why, src,
        )
    }

    private fun latestWeight(body: List<BodyEntry>): BodyEntry? = body.filter { it.weightKg != null && !it.deleted }.maxByOrNull { it.epochDay }

    private fun protein(today: LocalDate, food: List<FoodEntry>, body: List<BodyEntry>): CoachTip? {
        val kg = latestWeight(body)?.weightKg ?: return null
        val from = today.minusDays(6).toEpochDay()
        val days = food.filter { !it.deleted && it.epochDay in from..today.toEpochDay() && it.proteinG != null }
            .groupBy { it.epochDay }.mapValues { (_, f) -> f.sumOf { it.proteinG ?: 0 } }.filterValues { it > 0 }
        if (days.size < 3) return null
        val avg = days.values.average()
        val perKg = avg / kg
        if (perKg >= PROTEIN_G_PER_KG) return null
        val target = (kg * PROTEIN_G_PER_KG / 5).roundToInt() * 5
        return CoachTip(
            "protein",
            tr("Više proteina", "More protein"),
            tr("Prosečno ${avg.roundToInt()} g dnevno, ${num1(perKg)} g po kg. Cilj je oko $target g dnevno.",
                "On average ${avg.roundToInt()} g a day, ${num1(perKg)} g per kg. Aim for about $target g a day."),
            tr("Uz trening snage, oko 1,6 g proteina po kg telesne mase dnevno daje skoro ceo dobitak u mišićima. Više od toga donosi malo. Računaju se samo dani u kojima si upisao proteine.",
                "With strength training, about 1.6 g of protein per kg of body weight a day gives nearly all of the muscle gain. More than that adds little. Only days where you logged protein count."),
            "Morton i sar. 2018, British Journal of Sports Medicine (meta-analiza)",
        )
    }

    /** Brzina promene kilaze (kg nedeljno) iz merenja u poslednjih 28 dana, linearni trend. */
    fun weeklyRate(today: LocalDate, body: List<BodyEntry>): Double? {
        val from = today.minusDays(27).toEpochDay()
        val pts = body.filter { it.weightKg != null && !it.deleted && it.epochDay in from..today.toEpochDay() }.sortedBy { it.epochDay }
        if (pts.size < 3 || pts.last().epochDay - pts.first().epochDay < 14) return null
        val xs = pts.map { it.epochDay.toDouble() }
        val ys = pts.map { it.weightKg!! }
        val mx = xs.average(); val my = ys.average()
        val den = xs.sumOf { (it - mx) * (it - mx) }
        if (den == 0.0) return null
        return xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den * 7
    }

    private fun weightRate(today: LocalDate, body: List<BodyEntry>): CoachTip? {
        val rate = weeklyRate(today, body) ?: return null
        val kg = latestWeight(body)?.weightKg ?: return null
        val pct = rate / kg * 100
        return when {
            pct < -1.0 -> CoachTip(
                "weight_loss", tr("Sporije skidanje kilaže", "Lose weight more slowly"),
                tr("Gubiš oko ${num1(-rate)} kg nedeljno, ${num1(-pct)}% težine. Za očuvanje mišića drži se 0,5 do 1% nedeljno, za tebe do ${num1(kg / 100)} kg.",
                    "You are losing about ${num1(-rate)} kg a week, ${num1(-pct)}% of your weight. To keep muscle stay at 0.5 to 1% a week, for you up to ${num1(kg / 100)} kg."),
                tr("Kad se kilaža skida brže od oko 1% nedeljno, veći deo gubitka čine mišići i snaga opada. Sporije skidanje čuva mišiće.",
                    "When weight drops faster than about 1% a week, more of the loss is muscle and strength falls. A slower rate keeps muscle."),
                "Helms i sar. 2014, Journal of the International Society of Sports Nutrition; Garthe i sar. 2011, International Journal of Sport Nutrition and Exercise Metabolism",
            )
            pct > 0.5 -> CoachTip(
                "weight_gain", tr("Sporije dobijanje kilaže", "Gain weight more slowly"),
                tr("Dobijaš oko ${num1(rate)} kg nedeljno, ${num1(pct)}% težine. Za rast mišića uz malo masti dovoljno je 0,25 do 0,5% nedeljno.",
                    "You are gaining about ${num1(rate)} kg a week, ${num1(pct)}% of your weight. For muscle growth with little fat, 0.25 to 0.5% a week is enough."),
                tr("Mišići rastu sporo. Kad kilaža raste brže od oko 0,5% nedeljno, višak je uglavnom mast.",
                    "Muscle grows slowly. When weight rises faster than about 0.5% a week, the extra is mostly fat."),
                "Iraki i sar. 2019, Sports (pregled preporuka za ishranu)",
            )
            else -> null
        }
    }

    private fun failure(week: List<WorkoutSet>): CoachTip? {
        val f = week.count { it.setType == SetType.FAILURE }
        if (week.size < 8 || f * 3 <= week.size) return null
        return CoachTip(
            "failure",
            tr("Manje setova do otkaza", "Fewer sets to failure"),
            tr("$f od ${week.size} setova u poslednjih 7 dana bilo je do otkaza. Većinu setova završi 1 do 2 ponavljanja pre otkaza.",
                "$f of ${week.size} sets in the last 7 days went to failure. End most sets 1 to 2 reps short of failure."),
            tr("Setovi blizu otkaza daju skoro isti rast mišića kao setovi do otkaza, a manje umaraju. Otkaz ostavi za poslednji set vežbe.",
                "Sets close to failure give almost the same growth as sets to failure, with less fatigue. Save failure for the last set of an exercise."),
            "Refalo i sar. 2023, Sports Medicine (meta-analiza); Robinson i sar. 2024, Sports Medicine",
        )
    }

    /** Laksa nedelja: posle 8 teskih nedelja zaredom, ili posle 5 ako snaga pada na bar 2 vezbe. */
    private fun deload(today: LocalDate, finished: List<Workout>, working: List<WorkoutSet>, dateOf: Map<String, LocalDate>): CoachTip? {
        val cur = TrainingStats.weekStart(today)
        val weeks = (1..12).map { cur.minusWeeks(it.toLong()) }
        val setsByWeek = working.groupBy { TrainingStats.weekStart(dateOf.getValue(it.workoutId)) }.mapValues { it.value.size }
        val countByWeek = dateOf.values.distinct().groupingBy { TrainingStats.weekStart(it) }.eachCount()
        val volumes = weeks.mapNotNull { setsByWeek[it] }.sorted()
        if (volumes.isEmpty()) return null
        val median = volumes[volumes.size / 2]
        val streak = weeks.takeWhile { (countByWeek[it] ?: 0) >= 2 && (setsByWeek[it] ?: 0) >= median * 0.6 }.size
        val falling = fallingExercises(today, finished, working)
        if (streak < 8 && !(streak >= 5 && falling >= 2)) return null
        val drop = if (streak >= 5 && falling >= 2) tr(" Snaga je pala na $falling ${if (falling in 2..4) "vežbe" else "vežbi"}.", " Strength dropped on $falling exercises.") else ""
        return CoachTip(
            "deload",
            tr("Lakša nedelja", "Lighter week"),
            tr("Treniraš $streak nedelja zaredom bez lakše nedelje.$drop Sledeće nedelje uradi upola manje setova sa istim težinama.",
                "You have trained $streak weeks in a row without a lighter week.$drop Next week do half the sets with the same weights."),
            tr("Posle 4 do 8 teških nedelja lakša nedelja smanjuje umor, pa snaga posle nje lakše raste.",
                "After 4 to 8 hard weeks a lighter week lowers fatigue, so strength rises more easily afterwards."),
            "Bell i sar. 2023, Sports Medicine Open (konsenzus trenera i istraživača)",
            tr("Nedelja zaredom sa bar 2 treninga: $streak. Uobičajeno nedeljno: $median radnih setova.",
                "Weeks in a row with at least 2 workouts: $streak. Usual week: $median working sets.") +
                (if (falling > 0) tr(" Vežbe kod kojih je snaga pala bar 5%: $falling.", " Exercises where strength dropped at least 5%: $falling.") else ""),
        )
    }

    /** Aktivni planovi po redu, od onog koji je sledeci posle poslednjeg uradjenog. */
    fun planOrder(active: List<Routine>, finished: List<Workout>): List<Routine> {
        if (active.isEmpty()) return emptyList()
        val last = finished.filter { it.routineId != null }.maxByOrNull { it.startedAt }?.routineId
        val lastIdx = active.indexOfFirst { it.id == last }
        return (1..active.size).map { active[(lastIdx + it).mod(active.size)] }
    }

    /**
     * Blizu rekorda: u planu koji je danas na redu (ili koji coach predlaze) postoji vezba kod koje je
     * prosli trening bio na 97% do 100% najboljeg procenjenog 1RM, ali ga nije oborio. Bira se najbliza.
     */
    fun nearRecord(
        today: LocalDate,
        routines: List<Routine>,
        items: List<RoutineExercise>,
        workouts: List<Workout>,
        doneSets: List<WorkoutSet>,
        exercises: Map<String, Exercise>,
        planId: String? = null,
        zone: ZoneId = ZoneId.systemDefault(),
    ): CoachTip? {
        val active = routines.filter { !it.deleted }.sortedBy { it.sortOrder }
        val finished = workouts.filter { it.finishedAt != null && !it.deleted }
        val plan = active.firstOrNull { it.id == planId } ?: planOrder(active, finished).firstOrNull() ?: return null
        val working = doneSets.filter { it.done && WorkoutMath.isWorking(it) && (it.weightKg ?: 0.0) > 0 && (it.reps ?: 0) > 0 }
        data class Near(val ex: Exercise, val ratio: Double, val record: WorkoutSet, val last: WorkoutSet)
        val best = items.filter { it.routineId == plan.id }.mapNotNull { item ->
            val ex = exercises[item.exerciseId]?.takeIf { it.trackType == TrackType.WEIGHT } ?: return@mapNotNull null
            val ss = ExerciseStats.sessions(ex.id, finished, working, zone).filter { it.sets.isNotEmpty() }
            if (ss.size < 3 || ss.last().date.isBefore(today.minusDays(30))) return@mapNotNull null
            fun top(x: ExerciseSession) = x.sets.maxBy { ExerciseStats.epley(it.weightKg ?: 0.0, it.reps ?: 0) }
            val rec = ss.dropLast(1).map { top(it) }.maxBy { ExerciseStats.epley(it.weightKg ?: 0.0, it.reps ?: 0) }
            val recRm = ExerciseStats.epley(rec.weightKg ?: 0.0, rec.reps ?: 0)
            val lastTop = top(ss.last())
            val ratio = ExerciseStats.epley(lastTop.weightKg ?: 0.0, lastTop.reps ?: 0) / recRm
            if (recRm > 0 && ratio >= 0.97 && ratio < 1.0) Near(ex, ratio, rec, lastTop) else null
        }.maxByOrNull { it.ratio } ?: return null
        fun set(w: WorkoutSet) = "${WorkoutMath.fmtKg(w.weightKg ?: 0.0)} kg × ${w.reps}"
        return CoachTip(
            "near_pr",
            tr("Blizu rekorda: ${best.ex.name}", "Close to a record: ${best.ex.name}"),
            tr("Rekord je ${set(best.record)}, prošli put ${set(best.last)}. Danas u ${plan.name} možeš da ga oboriš.",
                "Your record is ${set(best.record)}, last time ${set(best.last)}. Today in ${plan.name} you can beat it."),
            tr("Procena maksimuma (1RM) računa se iz težine i ponavljanja. Prošli trening je bio na manje od 3% od rekorda.",
                "The max estimate (1RM) comes from weight and reps. Last workout was within 3% of the record."),
            "Epley 1985 (formula za procenu 1RM)",
        )
    }

    /* ---------- Predlog za danas ---------- */

    /**
     * Danas je bolji drugi plan: plan koji je po redu (posle poslednjeg uradjenog) opterecuje misice trenirane juce,
     * a drugi plan ih ne opterecuje. Misic se racuna kao treniran juce od 3 radna seta.
     */
    fun today(
        today: LocalDate,
        routines: List<Routine>,
        items: List<RoutineExercise>,
        workouts: List<Workout>,
        doneSets: List<WorkoutSet>,
        exercises: Map<String, Exercise>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): CoachTip? {
        val active = routines.filter { !it.deleted }.sortedBy { it.sortOrder }
        if (active.size < 2) return null
        val finished = workouts.filter { it.finishedAt != null && !it.deleted }
        val dateOf = finished.associate { it.id to JournalStats.dateOf(it, zone) }
        if (dateOf.values.any { it == today }) return null
        val yIds = dateOf.filterValues { it == today.minusDays(1) }.keys
        val ySets = doneSets.filter { it.workoutId in yIds && it.done && WorkoutMath.isWorking(it) }
        val yCredit = ySets.groupBy { exercises[it.exerciseId]?.primaryMuscle }.filterKeys { it != null && it in MAJOR }
            .mapValues { it.value.size }.filterValues { it >= 3 }
        if (yCredit.isEmpty()) return null
        fun muscles(r: Routine) = items.filter { it.routineId == r.id }.mapNotNull { exercises[it.exerciseId]?.primaryMuscle }.filter { it in MAJOR }.toSet()
        val order = planOrder(active, finished)
        val next = order.first()
        val overlap = muscles(next).filter { it in yCredit }
        if (overlap.isEmpty()) return null
        val alt = order.drop(1).firstOrNull { r -> muscles(r).isNotEmpty() && muscles(r).none { it in yCredit } } ?: return null
        val names = list(overlap.map { muscleName(it).lowercase() })
        return CoachTip(
            "today",
            tr("Danas je bolji ${alt.name}", "${alt.name} is better today"),
            tr("Po redu je ${next.name}, ali si juče trenirao $names. ${alt.name} radi druge mišiće.",
                "${next.name} is next, but you trained $names yesterday. ${alt.name} works other muscles."),
            tr("Mišiću posle teškog treninga treba oko 2 dana da se oporavi. Ako ga radiš ponovo pre toga, setovi su slabiji. Odmoran mišić radi punom snagom.",
                "After a hard workout a muscle needs about 2 days to recover. If you train it again sooner, your sets are weaker. A rested muscle works at full strength."),
            "Schoenfeld, Ogborn i Krieger 2016, Sports Medicine (meta-analiza učestalosti treninga)",
            tr("Juče: ", "Yesterday: ") + yCredit.entries.sortedByDescending { it.value }
                .joinToString(", ") { (m, n) -> "${muscleName(m!!).lowercase()} $n ${tr(if (n in 2..4) "seta" else "setova", "sets")}" } + ".",
        )
    }

    /** Vezbe radjene u poslednjih 14 dana kod kojih je poslednji 1RM bar 5% ispod najboljeg iz prethodna 3 treninga. */
    private fun fallingExercises(today: LocalDate, finished: List<Workout>, working: List<WorkoutSet>): Int =
        working.map { it.exerciseId }.distinct().count { id ->
            val s = ExerciseStats.sessions(id, finished, working)
            if (s.size < 4 || s.last().date.isBefore(today.minusDays(13))) return@count false
            val best = s.dropLast(1).takeLast(3).maxOf { it.oneRm }
            best > 0 && s.last().oneRm < best * 0.95
        }

    /* ---------- Za sledeci put (posle treninga) ---------- */

    private val COMPOUND = setOf("quadriceps", "hamstrings", "glutes", "chest", "lats", "middle back", "lower back")

    /**
     * Saveti za vezbe iz zavrsenog treninga, najvise jedan po vezbi: veca tezina, pa kratka pauza, pa plato.
     * [current] su setovi ovog treninga, [history] i [historySets] raniji treninzi.
     */
    fun nextTime(
        current: Workout,
        currentSets: List<WorkoutSet>,
        exercises: Map<String, Exercise>,
        targets: Map<String, RoutineExercise>,
        history: List<Workout>,
        historySets: List<WorkoutSet>,
        limit: Int = 3,
    ): List<CoachTip> {
        val logged = currentSets.filter { WorkoutMath.isWorking(it) && it.reps != null }.map { it.copy(done = true) }
        val allW = history.filter { it.id != current.id } + current
        val allS = historySets.filter { it.workoutId != current.id } + logged
        return logged.sortedBy { it.exercisePosition }.map { it.exerciseId }.distinct().mapNotNull { id ->
            val ex = exercises[id] ?: return@mapNotNull null
            val sets = logged.filter { it.exerciseId == id }.sortedBy { it.setIndex }
            progression(ex, sets, targets[id]) ?: rest(ex, sets) ?: plateau(ex, ExerciseStats.sessions(id, allW, allS))
        }.take(limit)
    }

    private fun progression(ex: Exercise, sets: List<WorkoutSet>, target: RoutineExercise?): CoachTip? {
        if (ex.trackType != TrackType.WEIGHT) return null
        val top = target?.repsMax ?: target?.repsMin ?: 12
        if (sets.isEmpty() || sets.any { (it.weightKg ?: 0.0) <= 0.0 }) return null
        val allTop = sets.none { (it.reps ?: 0) < top }
        val easy = !allTop && WorkoutMath.easy(sets, target)
        if (!allTop && !easy) return null
        val kg = sets.maxOf { it.weightKg!! }
        val next = kg + WorkoutMath.PROGRESSION_STEP_KG
        if (easy) return CoachTip(
            "progress_${ex.id}", ex.name,
            tr("Sledeći put ${kgText(next)} kg. U svim setovima ti je ostalo bar 3 ponavljanja u rezervi.",
                "Next time ${kgText(next)} kg. You had at least 3 reps in reserve in every set."),
            tr("Kad posle svakog seta ostane 3 ili više ponavljanja u rezervi, težina je preniska za rast. Mišić najviše dobija od setova koji se završe 0 do 3 ponavljanja pre otkaza.",
                "When 3 or more reps are left in reserve after every set, the weight is too light for growth. Muscles gain most from sets that end 0 to 3 reps before failure."),
            "Refalo i sar. 2023, Sports Medicine (meta-analiza o blizini otkaza); Helms i sar. 2016, Strength and Conditioning Journal (RIR skala)",
        )
        return CoachTip(
            "progress_${ex.id}", ex.name,
            tr("Sledeći put ${kgText(next)} kg. Uradio si $top ponavljanja u svim setovima na ${kgText(kg)} kg.",
                "Next time ${kgText(next)} kg. You did $top reps in every set at ${kgText(kg)} kg."),
            tr("Kad uradiš gornju granicu ponavljanja u svim setovima, težina je postala laka. Malo povećanje, 2 do 10%, vraća te na donju granicu i održava napredak.",
                "When you reach the top of the rep range in every set, the weight has become easy. A small increase of 2 to 10% brings you back to the bottom of the range and keeps you progressing."),
            "American College of Sports Medicine 2009, Medicine and Science in Sports and Exercise (stav o progresiji)",
        )
    }

    private fun rest(ex: Exercise, sets: List<WorkoutSet>): CoachTip? {
        val rests = sets.mapNotNull { it.restSec }
        if (rests.size < 2) return null
        val avg = rests.average().roundToInt()
        val avgReps = sets.mapNotNull { it.reps }.average()
        val heavy = ex.trackType == TrackType.WEIGHT && (avgReps <= 6 || (ex.equipment == "barbell" && ex.primaryMuscle in COMPOUND))
        val min = if (heavy) 120 else 60
        if (avg >= min * 0.85) return null
        return CoachTip(
            "rest_${ex.id}", ex.name,
            tr("Pauze su bile oko $avg s. Odmori bar ${min / 60} min između setova.",
                "Your rests were about $avg s. Rest at least ${min / 60} min between sets."),
            if (heavy) tr("Kod teških vežbi pauza od 2 do 3 minuta čuva snagu za sledeći set, pa uradiš više ponavljanja sa istom težinom. Pauza se meri od jednog stikliranog seta do sledećeg, bez trajanja seta.",
                "On heavy lifts a 2 to 3 minute rest saves strength for the next set, so you do more reps with the same weight. Rest is measured from one checked set to the next, minus the set itself.")
            else tr("Pauze kraće od 1 minuta daju nešto manji rast mišića, jer sledeći set ima manje ponavljanja. Pauza se meri od jednog stikliranog seta do sledećeg, bez trajanja seta.",
                "Rests under 1 minute give slightly less muscle growth, because the next set gets fewer reps. Rest is measured from one checked set to the next, minus the set itself."),
            "Schoenfeld i sar. 2016, Journal of Strength and Conditioning Research; Singer i sar. 2024, Frontiers in Sports and Active Living (meta-analiza)",
        )
    }

    /** Plato: najbolji 1RM u poslednja 3 treninga nije bolji od ranijeg najboljeg. */
    private fun plateau(ex: Exercise, sessions: List<ExerciseSession>): CoachTip? {
        if (ex.trackType != TrackType.WEIGHT || sessions.size < 4) return null
        val last3 = sessions.takeLast(3).maxOf { it.oneRm }
        val before = sessions.dropLast(3).maxOf { it.oneRm }
        if (before <= 0 || last3 > before * 1.005) return null
        return CoachTip(
            "plateau_${ex.id}", ex.name,
            tr("Isti rezultat 3 treninga zaredom. Promeni broj ponavljanja, na primer 6 do 8 umesto 8 do 12, ili dodaj jedan set.",
                "Same result 3 workouts in a row. Change the rep range, for example 6 to 8 instead of 8 to 12, or add one set."),
            tr("Kad isti trening prestane da donosi napredak, promena broja ponavljanja ili setova daje mišiću novi podsticaj. Mišići rastu slično u širokom opsegu ponavljanja, pa promena ne usporava rast.",
                "When the same training stops bringing progress, changing reps or sets gives the muscle a new stimulus. Muscles grow similarly across a wide rep range, so the change does not slow growth."),
            "Kraemer i Ratamess 2004, Medicine and Science in Sports and Exercise; Schoenfeld i sar. 2021, Sports",
        )
    }

    /* ---------- Format ---------- */

    private fun num(v: Double): String = if (v == Math.floor(v)) v.toInt().toString() else num1(v)

    private fun num1(v: Double): String = String.format(Locale.US, "%.1f", v).let { if (Lang.en) it else it.replace('.', ',') }

    private fun kgText(v: Double): String = WorkoutMath.fmtKg(v).let { if (Lang.en) it else it.replace('.', ',') }

    /** "1 savet", "3 saveta" / "1 tip", "3 tips". */
    fun countText(n: Int): String =
        if (Lang.en) "$n ${if (n == 1) "tip" else "tips"}"
        else "$n ${if (n % 10 == 1 && n % 100 != 11) "savet" else "saveta"}"
}
