package com.vukos.trening.ui.body

import com.vukos.trening.time.format

import com.vukos.trening.i18n.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vukos.trening.data.BodyEntry
import com.vukos.trening.data.CheckInSchedule
import com.vukos.trening.ui.theme.Danger
import com.vukos.trening.time.LocalDate
import com.vukos.trening.time.Locale

private val en get() = com.vukos.trening.i18n.Lang.en
private val DAYS get() = if (en) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") else listOf("pon", "uto", "sre", "čet", "pet", "sub", "ned")
private val DAYS_FULL get() = if (en) listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    else listOf("ponedeljak", "utorak", "sreda", "četvrtak", "petak", "subota", "nedelja")
private val MONTHS_GEN get() = if (en) listOf("January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December")
    else listOf("januar", "februar", "mart", "april", "maj", "jun", "jul", "avgust", "septembar", "oktobar", "novembar", "decembar")

fun LocalDate.sr(): String = if (en) "${DAYS[dayOfWeek.value - 1]} $dayOfMonth/$monthValue/$year" else "${DAYS[dayOfWeek.value - 1]} $dayOfMonth.$monthValue.$year."
fun LocalDate.srShort(): String = if (en) "$dayOfMonth/$monthValue" else "$dayOfMonth.$monthValue."

/** "12. novembar" / "November 12" (godina samo ako nije tekuca). */
fun LocalDate.srDate(): String = if (en)
    "${MONTHS_GEN[monthValue - 1]} $dayOfMonth" + if (year != LocalDate.now().year) ", $year" else ""
else "$dayOfMonth. ${MONTHS_GEN[monthValue - 1]}" + if (year != LocalDate.now().year) " $year." else ""

/** "četvrtak, 12. novembar" / "Thursday, November 12" */
fun LocalDate.srLong(): String = "${DAYS_FULL[dayOfWeek.value - 1]}, ${srDate()}"

/** "danas", "sutra", "za 3 dana", "pre 2 dana"... */
fun LocalDate.srRelative(today: LocalDate = LocalDate.now()): String {
    val d = toEpochDay() - today.toEpochDay()
    return if (en) when {
        d == 0L -> "today"
        d == 1L -> "tomorrow"
        d == -1L -> "yesterday"
        d > 1 -> "in $d days"
        d > -7 -> "${-d} days ago"
        d > -14 -> "a week ago"
        d > -60 -> "${-d / 7} weeks ago"
        else -> "${-d / 30} months ago"
    } else when {
        d == 0L -> "danas"
        d == 1L -> "sutra"
        d == -1L -> "juče"
        d > 1 -> "za $d dana"
        d > -7 -> "pre ${-d} dana"
        d > -14 -> "pre nedelju dana"
        d > -60 -> "pre ${-d / 7} nedelje"
        else -> "pre ${-d / 30} meseci"
    }
}
fun Double.kg(): String = String.format(Locale.US, "%.1f", this).removeSuffix(".0") + " kg"

fun parseKg(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }

fun CheckInSchedule.Due.whatMissing(): String = when {
    weightMissing && photosMissing -> tr("kilaža + 3 slike", "weight + 3 photos")
    photosMissing -> tr("3 slike (spreda, bok, leđa)", "3 photos (front, side, back)")
    else -> tr("kilaža", "weight")
}

/**
 * Traka na vrhu aplikacije. Nedelja (termin): narandzasta "Danas je merenje".
 * Propusteno (od ponedeljka): crvena dok se ne unese.
 */
@Composable
fun CheckInBanner(due: CheckInSchedule.Due?, topInset: Boolean = true, onClick: () -> Unit) {
    if (due == null || !due.anythingMissing) return
    val bg = if (due.overdue) Danger else MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .then(if (topInset) Modifier.statusBarsPadding() else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center) {
                Icon(if (due.overdue) Icons.Filled.Warning else Icons.Filled.MonitorWeight, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (due.overdue) when {
                        // Naslov kaze sta je propusteno (kilaza i/ili slike).
                        due.weightMissing && due.photosMissing -> tr("Propušteno merenje kilaže i slika", "Missed weight & photo check-in")
                        due.photosMissing -> tr("Propuštene slike", "Missed photo check-in")
                        else -> tr("Propušteno merenje kilaže", "Missed weight check-in")
                    } else tr("Danas je merenje", "Check-in today"),
                    color = Color.White, style = MaterialTheme.typography.titleSmall,
                )
                if (due.overdue) Text(
                    tr("Rok: ${due.checkInDay.srDate()}", "Due ${due.checkInDay.srDate()}"),
                    color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, lineHeight = 14.sp,
                ) else Text(
                    tr("Unesi ${due.whatMissing()}.", "Log ${due.whatMissing()}."),
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
        }
    }
}

/** Jednostavan linijski grafikon kilaze (najstarije levo). */
@Composable
fun WeightChart(
    entries: List<BodyEntry>,
    modifier: Modifier = Modifier,
    chartHeight: androidx.compose.ui.unit.Dp = 140.dp,
    onClick: (() -> Unit)? = null,
) {
    val pts = entries.filter { it.weightKg != null }.sortedBy { it.epochDay }
    if (pts.size < 2) return
    val min = pts.minOf { it.weightKg!! }
    val max = pts.maxOf { it.weightKg!! }
    val span = (max - min).coerceAtLeast(1.0)
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Kilaža", "Weight"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            val diff = pts.last().weightKg!! - pts.first().weightKg!!
            Text(
                (if (diff >= 0) "+" else "−") + kotlin.math.abs(diff).kg() + tr(" od ${LocalDate.ofEpochDay(pts.first().epochDay).srShort()}", " since ${LocalDate.ofEpochDay(pts.first().epochDay).srShort()}"),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            if (onClick != null) Icon(Icons.Filled.ChevronRight, tr("Otvori grafikon", "Open chart"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Row {
            // Najveca i najmanja kilaza stoje na sredini gornje, odnosno donje linije (pomerene za pola reda).
            Column(Modifier.height(chartHeight).width(52.dp)) {
                Text(max.kg(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.offset(y = (-7).dp))
                Spacer(Modifier.weight(1f))
                Text(min.kg(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.offset(y = 7.dp))
            }
            Canvas(Modifier.weight(1f).height(chartHeight)) {
                val n = pts.size
                // x po datumu (ne po rednom broju): razmak izmedju merenja odgovara proteklim danima
                val d0 = pts.first().epochDay
                val dSpan = (pts.last().epochDay - d0).coerceAtLeast(1)
                fun p(i: Int): Offset {
                    val x = if (n == 1) size.width / 2 else size.width * (pts[i].epochDay - d0) / dSpan
                    val y = size.height * (1 - ((pts[i].weightKg!! - min) / span)).toFloat()
                    return Offset(x, y.coerceIn(4f, size.height - 4f))
                }
                drawLine(grid, Offset(0f, 0f), Offset(size.width, 0f))
                drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height))
                val path = Path().apply { moveTo(p(0).x, p(0).y); for (i in 1 until n) lineTo(p(i).x, p(i).y) }
                val area = Path().apply { addPath(path); lineTo(p(n - 1).x, size.height); lineTo(p(0).x, size.height); close() }
                drawPath(area, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(line.copy(alpha = 0.28f), Color.Transparent)))
                drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round))
                if (n <= 30) for (i in 0 until n) drawCircle(line, 3.5.dp.toPx(), p(i))
                drawCircle(Color.White, 5.dp.toPx(), p(n - 1)); drawCircle(line, 3.5.dp.toPx(), p(n - 1))
            }
        }
        Row(Modifier.padding(start = 52.dp)) {
            Text(LocalDate.ofEpochDay(pts.first().epochDay).srShort(), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(LocalDate.ofEpochDay(pts.last().epochDay).srShort(), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun Dot(color: Color) = Spacer(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
