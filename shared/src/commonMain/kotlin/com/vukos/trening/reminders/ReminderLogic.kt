package com.vukos.trening.reminders

import com.vukos.trening.TreningApp
import com.vukos.trening.data.CheckInSchedule
import com.vukos.trening.data.ExerciseSearch
import com.vukos.trening.data.FoodEntry
import com.vukos.trening.data.Supplements
import com.vukos.trening.data.newId
import com.vukos.trening.i18n.tr
import com.vukos.trening.json.JSONArray
import com.vukos.trening.json.JSONObject
import com.vukos.trening.platform.Notifications
import com.vukos.trening.platform.Prefs
import com.vukos.trening.time.DayOfWeek
import com.vukos.trening.time.LocalDate
import com.vukos.trening.time.LocalDateTime
import com.vukos.trening.time.LocalTime

/*
 * Logika podsetnika koja ne zavisi od platforme. Zakazivanje i prikaz notifikacija su u
 * androidMain (AlarmManager) i iosMain (UNUserNotificationCenter).
 */

/** Podsetnik za suplement: svaki dan u zadato vreme. */
data class SuppReminder(
    val id: String = newId(),
    val name: String,
    val dose: String = "",
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val kcal: Int? = null,
    val proteinG: Int? = null,
) {
    val time: LocalTime get() = LocalTime.of(hour, minute)
    val label get() = Supplements.entryText(name, dose)

    /** Naslov i tekst notifikacije. */
    val title: String get() = tr("Vreme je za: $name", "Time for: $name")
    val body: String get() = if (dose.isBlank()) tr("Dodirni „Uzeo sam“ da se upiše u Dnevnik.", "Tap “Taken” to log it in your Journal.") else tr("Doza: $dose", "Dose: $dose")

    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("dose", dose).put("hour", hour)
        .put("minute", minute).put("enabled", enabled).put("kcal", kcal ?: JSONObject.NULL).put("protein", proteinG ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject) = SuppReminder(
            id = o.getString("id"), name = o.getString("name"), dose = o.optString("dose"),
            hour = o.getInt("hour"), minute = o.getInt("minute"), enabled = o.optBoolean("enabled", true),
            kcal = if (o.isNull("kcal")) null else o.optInt("kcal"),
            proteinG = if (o.isNull("protein")) null else o.optInt("protein"),
        )
    }
}

/**
 * Podsetnici za suplemente (lokalno, na telefonu). Notifikacija ima dugme "Uzeo sam" koje odmah upisuje
 * suplement u Dnevnik. Ako je suplement tog dana vec unet, podsetnik se preskace.
 */
object SupplementReminders {
    private const val PREFS = "supp_reminders"

    fun load(): List<SuppReminder> {
        val raw = Prefs(PREFS).getString("list", "[]") ?: "[]"
        return runCatching { JSONArray(raw).let { a -> (0 until a.length()).map { SuppReminder.fromJson(a.getJSONObject(it)) } } }
            .getOrDefault(emptyList()).sortedBy { it.time }
    }

    fun save(list: List<SuppReminder>) {
        val old = load()
        Prefs(PREFS).putString("list", JSONArray(list.map { it.toJson() }).toString())
        old.filter { o -> list.none { it.id == o.id } }.forEach { Notifications.cancelSupplement(it.id) }
        Notifications.rescheduleAll()
    }

    /** Sledece okidanje (danas ako vreme jos nije proslo, inace sutra). */
    fun nextTrigger(r: SuppReminder, now: LocalDateTime): LocalDateTime {
        val today = now.toLocalDate().atTime(r.time)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** Da li je suplement vec unet danas. */
    suspend fun takenToday(r: SuppReminder, day: LocalDate = LocalDate.now()): Boolean =
        TreningApp.instance.db.food().getDay(day.toEpochDay()).any {
            it.meal == Supplements.MEAL && ExerciseSearch.normalize(Supplements.nameOf(it.text)) == ExerciseSearch.normalize(r.name)
        }

    /** "Uzeo sam": upisuje suplement u Dnevnik (ako vec nije unet) i sklanja notifikaciju. */
    suspend fun logTaken(r: SuppReminder) {
        if (!takenToday(r)) TreningApp.instance.db.food().upsert(
            FoodEntry(epochDay = LocalDate.now().toEpochDay(), meal = Supplements.MEAL, text = r.label, kcal = r.kcal, proteinG = r.proteinG)
        )
        Notifications.cancelSupplement(r.id)
    }
}

/**
 * Podsetnici za merenje:
 *  - nedelja 08:00 i 20:00, ako merenje (kilaza / slike) nije uneto
 *  - ako je nedelja propustena: svako jutro u 08:00 dok se ne unese
 * Svaki termin ("slot") se javlja najvise jednom.
 */
object Reminders {
    const val OPEN_CHECKIN = "checkin"
    val MORNING: LocalTime = LocalTime.of(8, 0)
    val EVENING: LocalTime = LocalTime.of(20, 0)

    /** Sledece vreme provere: svaki dan 08:00 i nedeljom jos 20:00. */
    fun nextTrigger(now: LocalDateTime): LocalDateTime {
        val today = now.toLocalDate()
        val candidates = buildList {
            add(today.atTime(MORNING))
            if (today.dayOfWeek == DayOfWeek.SUNDAY) add(today.atTime(EVENING))
            add(today.plusDays(1).atTime(MORNING))
        }
        return candidates.first { it.isAfter(now) }
    }

    /**
     * Termin za koji je do sada trebalo poslati notifikaciju (npr. "2026-11-15-E"), ili null.
     *  - dan merenja: jutro od 08:00, vece od 20:00
     *  - propusteno merenje: jedno jutro dnevno, od 08:00 (i kasnije, ako alarm zakasni)
     */
    fun slotFor(due: CheckInSchedule.Due?, now: LocalDateTime): String? {
        if (due == null || !due.anythingMissing) return null
        val today = now.toLocalDate()
        val t = now.toLocalTime()
        if (t < MORNING) return null
        return if (today == due.checkInDay && t >= EVENING) "$today-E" else "$today-M"
    }

    /** Da li u ovom trenutku treba poslati notifikaciju (slot jos nije javljen). */
    fun shouldNotify(due: CheckInSchedule.Due?, now: LocalDateTime, lastSlot: String? = null): Boolean {
        val slot = slotFor(due, now) ?: return false
        return slot != lastSlot
    }

    /** Naslov i tekst notifikacije za merenje. */
    fun message(due: CheckInSchedule.Due): Pair<String, String> {
        val what = when {
            due.weightMissing && due.photosMissing -> tr("kilaža + 3 slike", "weight + 3 photos")
            due.photosMissing -> tr("3 slike (spreda, bok, leđa)", "3 photos (front, side, back)")
            else -> tr("kilaža", "weight")
        }
        val title = if (due.overdue) tr("Propušteno merenje", "Missed check-in") else tr("Danas je merenje", "Check-in today")
        return title to tr("Unesi: $what", "Log: $what")
    }
}
