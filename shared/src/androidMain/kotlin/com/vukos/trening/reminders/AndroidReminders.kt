package com.vukos.trening.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vukos.trening.TreningApp
import com.vukos.trening.data.CheckInSchedule
import com.vukos.trening.i18n.tr
import com.vukos.trening.platform.AndroidPlatform
import com.vukos.trening.platform.Prefs
import com.vukos.trening.shared.R
import com.vukos.trening.time.LocalDateTime
import com.vukos.trening.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android zakazivanje podsetnika (logika je u commonMain: [Reminders], [SupplementReminders]).
 * Alarmi su tacni (setExactAndAllowWhileIdle): neprecizan alarm je Android u mirovanju odlagao satima.
 * Prijemnik pri svakom okidanju proverava bazu i zakazuje sledece.
 */
object AndroidReminders {
    const val CHECKIN_CHANNEL = "checkin"
    // Novi kanal (visok prioritet = iskace na ekranu); stari "supplements" je bio tih i brise se.
    const val SUPP_CHANNEL = "supplements_alert"
    private const val OLD_SUPP_CHANNEL = "supplements"
    const val EXTRA_OPEN = "open"
    private const val ACTION_FIRE = "com.vukos.trening.SUPP_FIRE"
    private const val ACTION_TAKEN = "com.vukos.trening.SUPP_TAKEN"
    private const val EXTRA_ID = "id"
    private const val PREFS = "checkin_reminders"
    private const val KEY_LAST = "last_slot"

    private val ctx: Context get() = AndroidPlatform.context

    fun createChannels(context: Context = ctx) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHECKIN_CHANNEL, tr("Merenje (kilaža i slike)", "Check-in (weight and photos)"), NotificationManager.IMPORTANCE_HIGH))
        nm.deleteNotificationChannel(OLD_SUPP_CHANNEL)
        nm.createNotificationChannel(NotificationChannel(SUPP_CHANNEL, tr("Suplementi", "Supplements"), NotificationManager.IMPORTANCE_HIGH))
    }

    fun rescheduleAll(context: Context = ctx) {
        scheduleCheckIn(context)
        SupplementReminders.load().forEach { if (it.enabled) scheduleSupplement(context, it) else cancelSupplement(context, it.id) }
    }

    /* ---------- dozvole ---------- */

    fun exactAllowed(context: Context = ctx): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun permissionGranted(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Notifikacije su dozvoljene i kanal za suplemente nije iskljucen. */
    fun notificationsAllowed(context: Context = ctx): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (!permissionGranted(context)) return false
        val ch = context.getSystemService(NotificationManager::class.java).getNotificationChannel(SUPP_CHANNEL)
        return ch == null || ch.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Da li Android stedi bateriju na ovoj aplikaciji (moze da kasni ili ugusi podsetnike). */
    fun batteryRestricted(context: Context = ctx): Boolean =
        !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    private fun setAlarm(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (exactAllowed(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun LocalDateTime.millis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun openAppIntent(context: Context, open: String? = null): PendingIntent {
        val i = (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (open != null) i.putExtra(EXTRA_OPEN, open)
        return PendingIntent.getActivity(context, if (open != null) 2 else 3, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /* ---------- merenje ---------- */

    private fun checkInPending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 1, Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun scheduleCheckIn(context: Context = ctx) {
        setAlarm(context, Reminders.nextTrigger(LocalDateTime.now()).millis(), checkInPending(context))
    }

    /** Proverava bazu i salje notifikaciju ako je termin dosao, a jos nije javljen. */
    suspend fun checkAndNotify(context: Context = ctx) {
        val now = LocalDateTime.now()
        val due = CheckInSchedule.dueFromDb(TreningApp.instance.db.body(), now.toLocalDate())
        val prefs = Prefs(PREFS)
        val slot = Reminders.slotFor(due, now) ?: return
        if (slot == prefs.getString(KEY_LAST, null)) return
        if (notifyCheckIn(context, due!!)) prefs.putString(KEY_LAST, slot)
    }

    /** Vraca false ako notifikacije nisu dozvoljene (termin se onda ne obelezava kao javljen). */
    fun notifyCheckIn(context: Context, due: CheckInSchedule.Due): Boolean {
        if (!permissionGranted(context)) return false
        val (title, text) = Reminders.message(due)
        val n = NotificationCompat.Builder(context, CHECKIN_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context, Reminders.OPEN_CHECKIN))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1, n)
        return true
    }

    fun cancelCheckIn(context: Context = ctx) = NotificationManagerCompat.from(context).cancel(1)

    /* ---------- suplementi ---------- */

    private fun firePending(context: Context, id: String) = PendingIntent.getBroadcast(
        context, id.hashCode(),
        Intent(context, SupplementReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleSupplement(context: Context, r: SuppReminder) {
        setAlarm(context, SupplementReminders.nextTrigger(r, LocalDateTime.now()).millis(), firePending(context, r.id))
    }

    fun cancelSupplement(context: Context, id: String) {
        context.getSystemService(AlarmManager::class.java).cancel(firePending(context, id))
        NotificationManagerCompat.from(context).cancel(notifId(id))
    }

    private fun notifId(id: String) = 1000 + (id.hashCode() and 0xFFFF)

    /** Prikazuje notifikaciju; vraca false ako Android ne dozvoljava notifikacije. */
    fun notifySupplement(context: Context, id: String, title: String, text: String): Boolean {
        if (!notificationsAllowed(context)) return false
        val taken = PendingIntent.getBroadcast(
            context, id.hashCode() + 1,
            Intent(context, SupplementReminderReceiver::class.java).setAction(ACTION_TAKEN).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, SUPP_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent(context))
            .addAction(0, tr("Uzeo sam", "Taken"), taken)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notifId(id), n)
        return true
    }

    internal suspend fun handleSupplement(context: Context, action: String?, id: String?) {
        val r = SupplementReminders.load().firstOrNull { it.id == id } ?: return
        when (action) {
            ACTION_FIRE -> {
                if (r.enabled && !SupplementReminders.takenToday(r)) notifySupplement(context, r.id, r.title, r.body)
                if (r.enabled) scheduleSupplement(context, r)
            }
            ACTION_TAKEN -> SupplementReminders.logTaken(r)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        com.vukos.trening.AndroidStart.ensureStarted(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AndroidReminders.checkAndNotify(context)
                AndroidReminders.scheduleCheckIn(context)
            } finally {
                pending.finish()
            }
        }
    }
}

class SupplementReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        com.vukos.trening.AndroidStart.ensureStarted(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { AndroidReminders.handleSupplement(context, intent.action, intent.getStringExtra("id")) } finally { pending.finish() }
        }
    }
}

/** Posle restarta telefona ili update-a aplikacije alarm mora ponovo da se zakaze. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        com.vukos.trening.AndroidStart.ensureStarted(context)
        AndroidReminders.rescheduleAll(context)
        // Ako je jutarnji termin prosao dok je telefon bio ugasen, javi odmah.
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { AndroidReminders.checkAndNotify(context) } finally { pending.finish() }
        }
    }
}
