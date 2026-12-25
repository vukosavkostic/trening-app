package com.vukos.trening.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vukos.trening.MainActivity
import com.vukos.trening.R
import com.vukos.trening.TreningApp
import com.vukos.trening.data.Coach
import com.vukos.trening.data.DeloadStore
import com.vukos.trening.data.JournalStats
import com.vukos.trening.i18n.tr
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Obavestenja coacha, proverava ih jutarnji alarm (08:00), najvise jedno dnevno:
 *  - predlog za danas (bolji plan) ili predlog lakše nedelje
 *  - blizu rekorda na vezbi iz plana koji je danas na redu
 *  - 5 dana bez treninga (jednom za isti prekid)
 *  - ponedeljkom: koliko saveta coach ima za ovu nedelju
 */
object CoachNotify {
    const val CHANNEL = "coach"
    const val OPEN_COACH = "coach"
    private const val PREFS = "coach_notify"

    /** Cisto pravilo (testira se): dani bez treninga za koje se javlja, ili null. */
    fun daysOff(today: LocalDate, last: LocalDate?): Int? =
        last?.let { ChronoUnit.DAYS.between(it, today).toInt() }?.takeIf { it >= 5 }

    suspend fun checkAndNotify(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        if (now.hour < 8) return
        val today = now.toLocalDate()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong("day", Long.MIN_VALUE) == today.toEpochDay()) return
        val db = (context.applicationContext as TreningApp).db
        val workouts = db.workouts().observeFinished().first()
        val sets = db.workouts().observeAllDoneSets().first()
        val exercises = db.exercises().observeAll().first().associateBy { it.id }
        val routines = db.routines().observeAll().first()
        val items = db.routines().observeAllExercises().first()
        val lastDay = workouts.filter { !it.deleted && it.finishedAt != null }.maxOfOrNull { JournalStats.dateOf(it) }
        val weekly = Coach.weekly(today, workouts, sets, exercises, db.body().observeAll().first(), db.food().observeRecent().first())
            .filter { it.id != "deload" || DeloadStore.canSuggest(today) }
        val deload = weekly.firstOrNull { it.id == "deload" }
        val todayTip = Coach.today(today, routines, items, workouts, sets, exercises)
        val off = daysOff(today, lastDay)
        val nearPr = Coach.nearRecord(today, routines, items, workouts, sets, exercises,
            planId = todayTip?.let { t -> routines.firstOrNull { !it.deleted && t.title.contains(it.name) }?.id })
        val noteTip = com.vukos.trening.data.Notes.special(com.vukos.trening.data.NoteStore.all(), today)
        val progTip = com.vukos.trening.data.Progression.tip(routines, items, workouts, sets, exercises,
            com.vukos.trening.data.ProgressStore::seen, com.vukos.trening.data.CoachStore.enabled)
            ?.takeIf { prefs.getString("prog", "") != it.id }
        val msg: Pair<String, String>? = when {
            noteTip != null -> tr("Coach ima update za tebe", "Coach has an update for you") to
                (if (noteTip.id.startsWith("note_ask")) noteTip.title + " " + tr("Javi, pa ti kažem šta danas da radiš.", "Let me know, and I will tell you what to do today.") else noteTip.title)
            deload != null && prefs.getLong("deload", Long.MIN_VALUE) < today.minusDays(6).toEpochDay() ->
                tr("Coach predlaže lakšu nedelju", "Coach suggests a lighter week") to deload.text.also { prefs.edit().putLong("deload", today.toEpochDay()).apply() }
            progTip != null -> ("Coach: " + progTip.title) to
                (if (progTip.id.startsWith("prog_easy")) tr("Vreme je za teži plan. Otvori da vidiš predlog.", "Time for a harder plan. Open it to see the suggestion.") else progTip.text)
                    .also { prefs.edit().putString("prog", progTip.id).apply() }
            todayTip != null -> todayTip.title to todayTip.text
            nearPr != null -> nearPr.title to nearPr.text
            off != null && prefs.getLong("off_for", Long.MIN_VALUE) != lastDay!!.toEpochDay() ->
                tr("$off dana bez treninga", "$off days without a workout") to
                    tr("I kratak trening danas čuva snagu koju si stekao.", "Even a short workout today keeps the strength you built.").also {
                        prefs.edit().putLong("off_for", lastDay.toEpochDay()).apply()
                    }
            today.dayOfWeek == DayOfWeek.MONDAY && weekly.isNotEmpty() ->
                tr("Coach ima ${Coach.countText(weekly.size)} za ovu nedelju", "Coach has ${Coach.countText(weekly.size)} for this week") to weekly.first().title
            else -> null
        }
        if (msg != null && notify(context, msg.first, msg.second)) prefs.edit().putLong("day", today.toEpochDay()).apply()
    }

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, tr("Coach", "Coach"), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun notify(context: Context, title: String, text: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        val open = PendingIntent.getActivity(
            context, 3,
            Intent(context, MainActivity::class.java).putExtra(Reminders.EXTRA_OPEN, OPEN_COACH)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(3, n)
        return true
    }
}
