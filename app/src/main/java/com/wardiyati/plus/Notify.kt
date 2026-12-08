package com.wardiyati.plus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat

object Notify {
    const val CH_ALARM = "wardiyati_alarm"
    const val CH_QUIET = "wardiyati_quiet"
    const val CH_NORMAL = "wardiyati_normal"

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        // the alarm channel has no sound of its own: AlarmService plays the ring itself (alarm stream)
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "تنبيهات الورديات", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_QUIET, "صلاة على النبي (صوت فقط)", NotificationManager.IMPORTANCE_MIN)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_NORMAL, "إشعارات الورديات", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
                )
            }
        )
    }

    fun plain(ctx: Context, msg: String) {
        ensureChannels(ctx)
        val pi = PendingIntent.getActivity(
            ctx, 3, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CH_NORMAL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("وردياتي")
            .setContentText(msg)
            .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java)
            .notify((System.currentTimeMillis() and 0x7fffffff).toInt(), n)
    }
}
