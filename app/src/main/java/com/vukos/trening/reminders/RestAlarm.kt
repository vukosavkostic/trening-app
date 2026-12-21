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
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vukos.trening.MainActivity
import com.vukos.trening.R
import com.vukos.trening.TreningApp
import com.vukos.trening.i18n.tr
import com.vukos.trening.ui.workout.RestTimer

/**
 * Kraj odmora izmedju setova: tacan alarm u trenutku kraja odmora.
 *  - aplikacija u pozadini / ekran zakljucan: notifikacija sa zvukom i vibracijom
 *  - aplikacija otvorena: samo zvuk i vibracija (bez trake preko ekrana treninga)
 * Alarm se ponovo zakazuje pri svakoj promeni odmora (+15s, -15s, preskoci, novi set).
 */
object RestAlarm {
    const val CHANNEL = "rest_end"
    private const val NOTIF_ID = 30
    private const val EXTRA_END = "end"
    private val VIBRATION = longArrayOf(0, 400, 200, 400)

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, tr("Kraj odmora", "Rest finished"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = tr("Zvuk i vibracija kada istekne odmor između setova", "Sound and vibration when the rest between sets is over")
            enableVibration(true)
            vibrationPattern = VIBRATION
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
            )
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Zakazuje alarm za [endsAt] (ms), ili ga otkazuje ako je 0. */
    fun sync(context: Context, endsAt: Long) {
        cancelNotification(context)
        val am = context.getSystemService(AlarmManager::class.java)
        if (endsAt == 0L) { am.cancel(pending(context, 0L)); return }
        val pi = pending(context, endsAt)
        if (SupplementReminders.exactAllowed(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pi)
    }

    private fun pending(context: Context, endsAt: Long): PendingIntent = PendingIntent.getBroadcast(
        context, NOTIF_ID, Intent(context, RestEndReceiver::class.java).putExtra(EXTRA_END, endsAt),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun cancelNotification(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIF_ID)

    internal fun onAlarm(context: Context, end: Long) {
        // Odmor je u medjuvremenu promenjen (ako proces jos zivi): taj alarm vise ne vazi.
        val current = RestTimer.endsAt
        if (current != 0L && current != end) return
        if (TreningApp.inForeground) playInApp(context) else notify(context)
    }

    /** Kanal iskljucen u podesavanjima telefona = bez zvuka i u aplikaciji. */
    private fun channelEnabled(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        return (nm.getNotificationChannel(CHANNEL)?.importance ?: NotificationManager.IMPORTANCE_HIGH) != NotificationManager.IMPORTANCE_NONE
    }

    private fun playInApp(context: Context) {
        if (!channelEnabled(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        val ch = nm.getNotificationChannel(CHANNEL)
        val uri = ch?.sound ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        runCatching {
            RingtoneManager.getRingtone(context, uri)?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
                play()
            }
        }
        if (ch?.shouldVibrate() != false) runCatching {
            context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(VIBRATION, -1))
        }
    }

    private fun notify(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        // Vraca postojeci zadatak (trening u toku) u prvi plan.
        val open = PendingIntent.getActivity(
            context, NOTIF_ID,
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("Odmor je gotov", "Rest is over"))
            .setContentText(tr("Vreme je za sledeći set 💪", "Time for your next set 💪"))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(VIBRATION)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(2 * 60_000L)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID, n)
    }
}

class RestEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RestAlarm.onAlarm(context, intent.getLongExtra("end", 0L))
    }
}
