package com.vukos.trening.time

import kotlin.math.abs
import kotlin.math.pow

/**
 * Broj sa tacno [decimals] decimala i tackom (kao String.format(Locale.US, "%.Nf", v)).
 * Zaokruzivanje je "pola navise" od nule, kao u Javi.
 */
fun Double.fixed(decimals: Int): String {
    if (isNaN()) return "NaN"
    if (isInfinite()) return if (this > 0) "Infinity" else "-Infinity"
    val factor = 10.0.pow(decimals)
    // Mala korekcija za binarni zapis (npr. 2.675 -> 2.68 kao u Javi, koja zaokruzuje decimalni zapis).
    val exact = abs(this) * factor
    val down = kotlin.math.floor(exact)
    val scaled = if (exact - down >= 0.5 - 1e-9) down.toLong() + 1 else down.toLong()
    val neg = this < 0 && scaled != 0L
    val s = scaled.toString().padStart(decimals + 1, '0')
    val body = if (decimals == 0) s else s.dropLast(decimals) + "." + s.takeLast(decimals)
    return if (neg) "-$body" else body
}

/** Zamena za java.util.Locale (samo US/ROOT; format je uvek sa tackom). */
object Locale {
    val US: Locale get() = this
    val ROOT: Locale get() = this
    val ENGLISH: Locale get() = this
}

/**
 * printf podskup koji aplikacija koristi: %d, %s, %f, %.Nf, sirina i '0' (npr. %02d, %5.1f), %%.
 * Uvek sa tackom kao decimalnim separatorom (kao Locale.US).
 */
fun String.format(vararg args: Any?): String {
    val out = StringBuilder()
    var i = 0
    var argIdx = 0
    while (i < length) {
        val c = this[i]
        if (c != '%') { out.append(c); i++; continue }
        i++
        if (i < length && this[i] == '%') { out.append('%'); i++; continue }
        var zero = false
        var plus = false
        while (i < length && (this[i] == '0' || this[i] == '+' || this[i] == '-')) { if (this[i] == '0') zero = true; if (this[i] == '+') plus = true; i++ }
        var width = 0
        while (i < length && this[i].isDigit()) { width = width * 10 + (this[i] - '0'); i++ }
        var prec = -1
        if (i < length && this[i] == '.') {
            i++; prec = 0
            while (i < length && this[i].isDigit()) { prec = prec * 10 + (this[i] - '0'); i++ }
        }
        val conv = this[i]; i++
        val arg = args.getOrNull(argIdx++)
        var s = when (conv) {
            'd' -> (arg as Number).toLong().toString()
            'f' -> (arg as Number).toDouble().fixed(if (prec < 0) 6 else prec)
            's' -> arg.toString()
            else -> throw IllegalArgumentException("Unsupported format %$conv")
        }
        if (plus && conv != 's' && !s.startsWith("-")) s = "+$s"
        if (s.length < width) {
            s = if (zero && conv != 's') {
                val neg = s.startsWith("-") || s.startsWith("+")
                if (neg) s[0] + s.substring(1).padStart(width - 1, '0') else s.padStart(width, '0')
            } else s.padStart(width, ' ')
        }
        out.append(s)
    }
    return out.toString()
}

/** Kao String.format(Locale.US, format, args). */
fun String.Companion.format(@Suppress("UNUSED_PARAMETER") locale: Locale, format: String, vararg args: Any?): String = format.format(*args)

/** Zamena za java.lang.Math (round vraca Long za Double i Int za Float, kao u Javi). */
object Math {
    fun round(d: Double): Long = kotlin.math.floor(d + 0.5).toLong()
    fun round(f: Float): Int = kotlin.math.floor(f + 0.5f).toInt()
    fun abs(d: Double) = kotlin.math.abs(d)
    fun abs(i: Int) = kotlin.math.abs(i)
    fun abs(l: Long) = kotlin.math.abs(l)
    fun max(a: Int, b: Int) = kotlin.math.max(a, b)
    fun max(a: Long, b: Long) = kotlin.math.max(a, b)
    fun max(a: Double, b: Double) = kotlin.math.max(a, b)
    fun max(a: Float, b: Float) = kotlin.math.max(a, b)
    fun min(a: Int, b: Int) = kotlin.math.min(a, b)
    fun min(a: Long, b: Long) = kotlin.math.min(a, b)
    fun min(a: Double, b: Double) = kotlin.math.min(a, b)
    fun min(a: Float, b: Float) = kotlin.math.min(a, b)
    fun sqrt(d: Double) = kotlin.math.sqrt(d)
    fun pow(a: Double, b: Double) = a.pow(b)
    fun floor(d: Double) = kotlin.math.floor(d)
    fun ceil(d: Double) = kotlin.math.ceil(d)
    fun log10(d: Double) = kotlin.math.log10(d)
    const val PI = kotlin.math.PI
}
