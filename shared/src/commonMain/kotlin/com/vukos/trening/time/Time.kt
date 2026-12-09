package com.vukos.trening.time

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.offsetAt

/*
 * Mala zamena za java.time (radi i na iOS-u): isti nazivi i ponasanje za ono sto aplikacija koristi.
 * Kalendarska racunica je cist Kotlin (gregorijanski kalendar), a vremenska zona dolazi iz kotlinx-datetime.
 */

private fun pad(n: Int, width: Int = 2): String = n.toString().padStart(width, '0')

private fun isLeap(y: Int): Boolean = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

private fun monthLength(y: Int, m: Int): Int = when (m) {
    2 -> if (isLeap(y)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}

/** Broj dana od 1970-01-01 (algoritam H. Hinnant). */
private fun daysFromCivil(year: Int, m: Int, d: Int): Long {
    val y = (if (m <= 2) year - 1 else year).toLong()
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}

enum class DayOfWeek {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;

    /** 1 = ponedeljak ... 7 = nedelja. */
    val value: Int get() = ordinal + 1
    fun plus(days: Long): DayOfWeek = entries[((ordinal + days) % 7 + 7).toInt() % 7]
    fun minus(days: Long): DayOfWeek = plus(-days)

    companion object {
        fun of(v: Int): DayOfWeek = entries[v - 1]
    }
}

enum class Month {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;

    val value: Int get() = ordinal + 1
    fun plus(months: Long): Month = entries[((ordinal + months) % 12 + 12).toInt() % 12]

    companion object {
        fun of(v: Int): Month = entries[v - 1]
    }
}

class ZoneId internal constructor(internal val tz: TimeZone) {
    override fun equals(other: Any?) = other is ZoneId && other.tz == tz
    override fun hashCode() = tz.hashCode()
    override fun toString() = tz.id

    companion object {
        fun systemDefault(): ZoneId = ZoneId(TimeZone.currentSystemDefault())
        fun of(id: String): ZoneId = ZoneId(TimeZone.of(id))
    }
}

object ZoneOffset {
    val UTC: ZoneId = ZoneId(TimeZone.UTC)
}

fun interface TemporalAdjuster {
    fun adjustInto(date: LocalDate): LocalDate
}

object TemporalAdjusters {
    fun previousOrSame(dow: DayOfWeek) = TemporalAdjuster { d -> d.minusDays(((d.dayOfWeek.value - dow.value + 7) % 7).toLong()) }
    fun nextOrSame(dow: DayOfWeek) = TemporalAdjuster { d -> d.plusDays(((dow.value - d.dayOfWeek.value + 7) % 7).toLong()) }
    fun previous(dow: DayOfWeek) = TemporalAdjuster { d -> d.minusDays(((d.dayOfWeek.value - dow.value + 6) % 7 + 1).toLong()) }
    fun next(dow: DayOfWeek) = TemporalAdjuster { d -> d.plusDays(((dow.value - d.dayOfWeek.value + 6) % 7 + 1).toLong()) }
    fun firstDayOfMonth() = TemporalAdjuster { d -> d.withDayOfMonth(1) }
    fun lastDayOfMonth() = TemporalAdjuster { d -> d.withDayOfMonth(d.lengthOfMonth()) }
}

enum class IsoFields { WEEK_OF_WEEK_BASED_YEAR }

enum class ChronoUnit {
    DAYS, WEEKS, MONTHS, YEARS;

    fun between(a: LocalDate, b: LocalDate): Long = when (this) {
        DAYS -> b.toEpochDay() - a.toEpochDay()
        WEEKS -> (b.toEpochDay() - a.toEpochDay()) / 7
        MONTHS -> monthsBetween(a, b)
        YEARS -> monthsBetween(a, b) / 12
    }

    private fun monthsBetween(a: LocalDate, b: LocalDate): Long {
        var m = (b.year - a.year) * 12L + (b.monthValue - a.monthValue)
        if (m > 0 && b.dayOfMonth < a.dayOfMonth) m-- else if (m < 0 && b.dayOfMonth > a.dayOfMonth) m++
        return m
    }
}

class LocalDate private constructor(val year: Int, val monthValue: Int, val dayOfMonth: Int) : Comparable<LocalDate> {
    val month: Month get() = Month.of(monthValue)
    val dayOfWeek: DayOfWeek get() = DayOfWeek.of(((toEpochDay() + 3) % 7 + 7).toInt() % 7 + 1)
    val dayOfYear: Int get() = (toEpochDay() - daysFromCivil(year, 1, 1)).toInt() + 1

    fun toEpochDay(): Long = daysFromCivil(year, monthValue, dayOfMonth)
    fun lengthOfMonth(): Int = monthLength(year, monthValue)
    fun lengthOfYear(): Int = if (isLeap(year)) 366 else 365
    fun isLeapYear(): Boolean = isLeap(year)

    fun plusDays(n: Long): LocalDate = if (n == 0L) this else ofEpochDay(toEpochDay() + n)
    fun minusDays(n: Long): LocalDate = plusDays(-n)
    fun plusWeeks(n: Long): LocalDate = plusDays(n * 7)
    fun minusWeeks(n: Long): LocalDate = plusDays(-n * 7)
    fun plusMonths(n: Long): LocalDate {
        if (n == 0L) return this
        val total = year * 12L + (monthValue - 1) + n
        val y = Math2.floorDiv(total, 12).toInt()
        val m = Math2.floorMod(total, 12).toInt() + 1
        return of(y, m, minOf(dayOfMonth, monthLength(y, m)))
    }
    fun minusMonths(n: Long): LocalDate = plusMonths(-n)
    fun plusYears(n: Long): LocalDate = plusMonths(n * 12)
    fun minusYears(n: Long): LocalDate = plusMonths(-n * 12)

    fun withDayOfMonth(d: Int): LocalDate = of(year, monthValue, d)
    fun withMonth(m: Int): LocalDate = of(year, m, minOf(dayOfMonth, monthLength(year, m)))
    fun withYear(y: Int): LocalDate = of(y, monthValue, minOf(dayOfMonth, monthLength(y, monthValue)))
    fun with(adjuster: TemporalAdjuster): LocalDate = adjuster.adjustInto(this)

    fun isBefore(o: LocalDate) = this < o
    fun isAfter(o: LocalDate) = this > o
    fun isEqual(o: LocalDate) = this == o

    fun atTime(t: LocalTime): LocalDateTime = LocalDateTime(this, t)
    fun atTime(h: Int, m: Int): LocalDateTime = LocalDateTime(this, LocalTime.of(h, m))
    fun atStartOfDay(): LocalDateTime = LocalDateTime(this, LocalTime.MIDNIGHT)
    fun atStartOfDay(zone: ZoneId): ZonedDateTime = ZonedDateTime(atStartOfDay(), zone)

    /** ISO nedelja u godini (ponedeljak je prvi dan, nedelja 1 sadrzi prvi cetvrtak). */
    fun get(field: IsoFields): Int {
        val thursday = plusDays((4 - dayOfWeek.value).toLong())
        return (thursday.dayOfYear - 1) / 7 + 1
    }

    override fun compareTo(other: LocalDate): Int = toEpochDay().compareTo(other.toEpochDay())
    override fun equals(other: Any?) = other is LocalDate && other.year == year && other.monthValue == monthValue && other.dayOfMonth == dayOfMonth
    override fun hashCode() = (year * 31 + monthValue) * 31 + dayOfMonth
    override fun toString() = (if (year in 0..9999) pad(year, 4) else year.toString()) + "-" + pad(monthValue) + "-" + pad(dayOfMonth)

    companion object {
        val MIN: LocalDate = LocalDate(-999_999, 1, 1)
        val MAX: LocalDate = LocalDate(999_999, 12, 31)
        val EPOCH: LocalDate = LocalDate(1970, 1, 1)

        fun of(year: Int, month: Int, day: Int): LocalDate {
            require(month in 1..12) { "Invalid month $month" }
            require(day in 1..monthLength(year, month)) { "Invalid day $day for $year-$month" }
            return LocalDate(year, month, day)
        }
        fun of(year: Int, month: Month, day: Int): LocalDate = of(year, month.value, day)

        fun ofEpochDay(epochDay: Long): LocalDate {
            var z = epochDay + 719468
            val era = (if (z >= 0) z else z - 146096) / 146097
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
            val y = (yoe + era * 400 + (if (m <= 2) 1 else 0)).toInt()
            return LocalDate(y, m, d)
        }

        fun ofYearDay(year: Int, dayOfYear: Int): LocalDate = ofEpochDay(daysFromCivil(year, 1, 1) + dayOfYear - 1)

        fun parse(s: String): LocalDate {
            val p = s.trim().split('-')
            require(p.size == 3) { "Invalid date $s" }
            return of(p[0].toInt(), p[1].toInt(), p[2].toInt())
        }

        fun now(): LocalDate = LocalDateTime.now().toLocalDate()
        fun now(zone: ZoneId): LocalDate = Instant.now().atZone(zone).toLocalDate()
    }
}

class LocalTime private constructor(val hour: Int, val minute: Int, val second: Int) : Comparable<LocalTime> {
    fun toSecondOfDay(): Int = hour * 3600 + minute * 60 + second
    fun plusMinutes(n: Long): LocalTime = ofSecondOfDay(Math2.floorMod(toSecondOfDay() + n * 60, 86400L).toInt())
    fun minusMinutes(n: Long): LocalTime = plusMinutes(-n)
    fun plusHours(n: Long): LocalTime = plusMinutes(n * 60)
    fun minusHours(n: Long): LocalTime = plusMinutes(-n * 60)
    fun withHour(h: Int) = of(h, minute, second)
    fun withMinute(m: Int) = of(hour, m, second)
    fun withSecond(s: Int) = of(hour, minute, s)
    fun isBefore(o: LocalTime) = this < o
    fun isAfter(o: LocalTime) = this > o
    fun atDate(d: LocalDate): LocalDateTime = LocalDateTime(d, this)

    override fun compareTo(other: LocalTime): Int = toSecondOfDay().compareTo(other.toSecondOfDay())
    override fun equals(other: Any?) = other is LocalTime && other.toSecondOfDay() == toSecondOfDay()
    override fun hashCode() = toSecondOfDay()
    override fun toString() = pad(hour) + ":" + pad(minute) + (if (second != 0) ":" + pad(second) else "")

    companion object {
        val MIDNIGHT: LocalTime = LocalTime(0, 0, 0)
        val MIN: LocalTime = MIDNIGHT
        val NOON: LocalTime = LocalTime(12, 0, 0)
        val MAX: LocalTime = LocalTime(23, 59, 59)

        fun of(hour: Int, minute: Int, second: Int = 0): LocalTime {
            require(hour in 0..23 && minute in 0..59 && second in 0..59) { "Invalid time $hour:$minute:$second" }
            return LocalTime(hour, minute, second)
        }
        fun ofSecondOfDay(s: Int): LocalTime = of(s / 3600, s / 60 % 60, s % 60)
        fun parse(s: String): LocalTime {
            val p = s.trim().split(':')
            return of(p[0].toInt(), p.getOrNull(1)?.toInt() ?: 0, p.getOrNull(2)?.substringBefore('.')?.toInt() ?: 0)
        }
        fun now(): LocalTime = LocalDateTime.now().toLocalTime()
    }
}

class LocalDateTime(private val date: LocalDate, private val time: LocalTime) : Comparable<LocalDateTime> {
    fun toLocalDate(): LocalDate = date
    fun toLocalTime(): LocalTime = time
    val year get() = date.year
    val monthValue get() = date.monthValue
    val month get() = date.month
    val dayOfMonth get() = date.dayOfMonth
    val dayOfWeek get() = date.dayOfWeek
    val hour get() = time.hour
    val minute get() = time.minute
    val second get() = time.second

    fun plusDays(n: Long) = LocalDateTime(date.plusDays(n), time)
    fun minusDays(n: Long) = LocalDateTime(date.minusDays(n), time)
    fun plusWeeks(n: Long) = LocalDateTime(date.plusWeeks(n), time)
    fun plusMonths(n: Long) = LocalDateTime(date.plusMonths(n), time)
    fun plusSeconds(n: Long): LocalDateTime {
        val total = time.toSecondOfDay() + n
        return LocalDateTime(date.plusDays(Math2.floorDiv(total, 86400L)), LocalTime.ofSecondOfDay(Math2.floorMod(total, 86400L).toInt()))
    }
    fun plusMinutes(n: Long) = plusSeconds(n * 60)
    fun minusMinutes(n: Long) = plusSeconds(-n * 60)
    fun plusHours(n: Long) = plusSeconds(n * 3600)
    fun minusHours(n: Long) = plusSeconds(-n * 3600)
    fun with(t: LocalTime) = LocalDateTime(date, t)
    fun with(adjuster: TemporalAdjuster) = LocalDateTime(date.with(adjuster), time)
    fun withHour(h: Int) = LocalDateTime(date, time.withHour(h))
    fun withMinute(m: Int) = LocalDateTime(date, time.withMinute(m))
    fun withSecond(s: Int) = LocalDateTime(date, time.withSecond(s))
    fun withNano(@Suppress("UNUSED_PARAMETER") n: Int) = this
    fun isBefore(o: LocalDateTime) = this < o
    fun isAfter(o: LocalDateTime) = this > o
    fun atZone(zone: ZoneId) = ZonedDateTime(this, zone)
    fun toInstant(zone: ZoneId): Instant = atZone(zone).toInstant()

    override fun compareTo(other: LocalDateTime): Int = compareValuesBy(this, other, { it.date }, { it.time })
    override fun equals(other: Any?) = other is LocalDateTime && other.date == date && other.time == time
    override fun hashCode() = date.hashCode() * 31 + time.hashCode()
    override fun toString() = "${date}T$time"

    companion object {
        fun of(date: LocalDate, time: LocalTime) = LocalDateTime(date, time)
        fun of(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0) = LocalDateTime(LocalDate.of(y, m, d), LocalTime.of(h, min, s))
        fun now(): LocalDateTime = Instant.now().atZone(ZoneId.systemDefault()).toLocalDateTime()
        fun parse(s: String): LocalDateTime = LocalDateTime(LocalDate.parse(s.substringBefore('T')), LocalTime.parse(s.substringAfter('T')))
    }
}

class ZonedDateTime(private val local: LocalDateTime, val zone: ZoneId) {
    fun toLocalDateTime() = local
    fun toLocalDate() = local.toLocalDate()
    fun toLocalTime() = local.toLocalTime()
    val year get() = local.year
    val monthValue get() = local.monthValue
    val dayOfMonth get() = local.dayOfMonth
    val dayOfWeek get() = local.dayOfWeek
    val hour get() = local.hour
    val minute get() = local.minute

    fun toInstant(): Instant {
        val d = local.toLocalDate(); val t = local.toLocalTime()
        val k = kotlinx.datetime.LocalDateTime(d.year, d.monthValue, d.dayOfMonth, t.hour, t.minute, t.second, 0)
        return Instant(k.toInstant(zone.tz).toEpochMilliseconds())
    }
    fun toEpochSecond(): Long = toInstant().toEpochMilli() / 1000
    override fun toString() = "$local[$zone]"
}

class Instant(private val epochMs: Long) : Comparable<Instant> {
    fun toEpochMilli(): Long = epochMs
    val epochSecond: Long get() = Math2.floorDiv(epochMs, 1000L)
    fun atZone(zone: ZoneId): ZonedDateTime {
        val k = kotlinx.datetime.Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone.tz)
        return ZonedDateTime(LocalDateTime(LocalDate.of(k.year, k.monthNumber, k.dayOfMonth), LocalTime.of(k.hour, k.minute, k.second)), zone)
    }
    fun plusMillis(n: Long) = Instant(epochMs + n)
    fun isBefore(o: Instant) = epochMs < o.epochMs
    fun isAfter(o: Instant) = epochMs > o.epochMs
    override fun compareTo(other: Instant) = epochMs.compareTo(other.epochMs)
    override fun equals(other: Any?) = other is Instant && other.epochMs == epochMs
    override fun hashCode() = epochMs.hashCode()
    override fun toString() = kotlinx.datetime.Instant.fromEpochMilliseconds(epochMs).toString()

    companion object {
        fun ofEpochMilli(ms: Long) = Instant(ms)
        fun ofEpochSecond(s: Long) = Instant(s * 1000)
        fun now() = Instant(nowMillis())
    }
}

class YearMonth private constructor(val year: Int, val monthValue: Int) : Comparable<YearMonth> {
    val month: Month get() = Month.of(monthValue)
    fun lengthOfMonth(): Int = monthLength(year, monthValue)
    fun atDay(d: Int): LocalDate = LocalDate.of(year, monthValue, d)
    fun atEndOfMonth(): LocalDate = atDay(lengthOfMonth())
    fun plusMonths(n: Long): YearMonth {
        val total = year * 12L + (monthValue - 1) + n
        return YearMonth(Math2.floorDiv(total, 12).toInt(), Math2.floorMod(total, 12).toInt() + 1)
    }
    fun minusMonths(n: Long) = plusMonths(-n)
    fun plusYears(n: Long) = plusMonths(n * 12)
    fun minusYears(n: Long) = plusMonths(-n * 12)
    fun isBefore(o: YearMonth) = this < o
    fun isAfter(o: YearMonth) = this > o

    override fun compareTo(other: YearMonth): Int = (year * 12 + monthValue).compareTo(other.year * 12 + other.monthValue)
    override fun equals(other: Any?) = other is YearMonth && other.year == year && other.monthValue == monthValue
    override fun hashCode() = year * 12 + monthValue
    override fun toString() = pad(year, 4) + "-" + pad(monthValue)

    companion object {
        fun of(year: Int, month: Int): YearMonth { require(month in 1..12); return YearMonth(year, month) }
        fun of(year: Int, month: Month): YearMonth = of(year, month.value)
        fun from(d: LocalDate): YearMonth = YearMonth(d.year, d.monthValue)
        fun now(): YearMonth = from(LocalDate.now())
        fun parse(s: String): YearMonth = s.trim().split('-').let { of(it[0].toInt(), it[1].toInt()) }
    }
}

/** Trenutno vreme u milisekundama (zamena za System.currentTimeMillis). */
fun nowMillis(): Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

internal object Math2 {
    fun floorDiv(a: Long, b: Long): Long = a.floorDiv(b)
    fun floorMod(a: Long, b: Long): Long = a.mod(b)
}

/** ISO datum i vreme sa ofsetom lokalne zone, npr. 2026-12-09T19:05:30.123+01:00 (za Notion). */
fun isoOffsetDateTime(epochMs: Long): String {
    val tz = TimeZone.currentSystemDefault()
    val inst = kotlinx.datetime.Instant.fromEpochMilliseconds(epochMs)
    val k = inst.toLocalDateTime(tz)
    val off = tz.offsetAt(inst).toString().let { if (it == "Z") "+00:00" else it }
    val ms = Math2.floorMod(epochMs, 1000L).toInt()
    return LocalDate.of(k.year, k.monthNumber, k.dayOfMonth).toString() + "T" +
        pad(k.hour) + ":" + pad(k.minute) + ":" + pad(k.second) + "." + pad(ms, 3) + off
}

/** Parsira ISO datum-vreme sa ofsetom ("...Z" ili "...+01:00") u milisekunde. */
fun parseIsoInstant(iso: String): Long = kotlinx.datetime.Instant.parse(iso).toEpochMilliseconds()
