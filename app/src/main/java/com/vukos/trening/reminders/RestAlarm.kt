package com.vukos.trening.reminders

import com.vukos.trening.i18n.tr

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
import com.vukos.trening.R

/**
 * Kraj pauze izmedju setova: tacan alarm, pa notifikacija sa zvukom i vibracijom.
 * Radi i kad je ekran zakljucan ili je aplikacija u pozadini. Bez dozvole za notifikacije
 * telefon samo zavibrira i pusti zvuk.
 */
object RestAlarm {
    const val CHANNEL = "rest_end"
    private const val NOTIFICATION_ID = 40
    private val PATTERN = longArrayOf(0, 350, 150, 350)

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, tr("Kraj pauze", "Rest finished"), NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = PATTERN
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Zakazuje kraj pauze u trenutku [endsAt] (ms); 0 otkazuje alarm. */
    fun schedule(context: Context, endsAt: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context)
        am.cancel(pi)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        if (endsAt == 0L) return
        if (SupplementReminders.exactAllowed(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pi)
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 40, Intent(context, RestAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun fire(context: Context) {
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed && NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                PendingIntent.getActivity(context, 41, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(tr("Pauza je gotova", "Rest is over"))
                .setContentText(tr("Vreme je za sledeći set.", "Time for your next set."))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVibrate(PATTERN)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setTimeoutAfter(60_000)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        } else {
            context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(PATTERN, -1))
            runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
        }
    }
}

class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = RestAlarm.fire(context)
}
