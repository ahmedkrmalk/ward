package com.wardiyati.plus

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import org.json.JSONObject

/** Plays the ring / adhan / salawat sound (alarm volume) and vibration, with a stop button. */
class AlarmService : Service() {

    companion object {
        const val ACTION_STOP = "com.wardiyati.plus.STOP"
        private const val NOTIF_ID = 4242
        private const val SHIFT_MAX_MS = 120_000L   // a shift alarm rings at most 2 minutes
        private const val ONESHOT_MAX_MS = 240_000L

        fun stopNow(ctx: Context) {
            try {
                ctx.startService(Intent(ctx, AlarmService::class.java).setAction(ACTION_STOP))
            } catch (e: Exception) { }
        }
    }

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audio: AudioManager? = null
    private var savedVolume = -1
    private val handler = Handler(Looper.getMainLooper())
    private val stopLater = Runnable { stopAll() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAll()
            return START_NOT_STICKY
        }
        val json = intent?.getStringExtra("json")
        if (json == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val o = JSONObject(json)
        val kind = o.optString("kind", "normal")
        val mode = o.optString("mode", "both")
        val title = o.optString("title", "وردياتي")
        val quiet = kind == "salawat"          // salawat: sound only, no visible notification

        val openPi = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopPi = PendingIntent.getService(
            this, 1, Intent(this, AlarmService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(this, if (quiet) Notify.CH_QUIET else Notify.CH_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (quiet) "وردياتي" else title)
            .setContentText(if (quiet) "" else "اضغط إيقاف التنبيه")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setPriority(if (quiet) NotificationCompat.PRIORITY_MIN else NotificationCompat.PRIORITY_MAX)
            .setCategory(if (quiet) NotificationCompat.CATEGORY_SERVICE else NotificationCompat.CATEGORY_ALARM)
            .addAction(0, "إيقاف التنبيه", stopPi)
        if (!quiet) builder.setFullScreenIntent(openPi, true)

        ServiceCompat.startForeground(
            this, NOTIF_ID, builder.build(),
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )

        val wantSound = mode == "both" || mode == "sound" || kind == "adhan" || kind == "salawat"
        val wantVibrate = (mode == "both" || mode == "vibrate") && !quiet
        val oneShot = kind == "adhan" || quiet
        if (wantSound) playSound(kind, oneShot)
        if (wantVibrate) startVibrate()

        handler.removeCallbacks(stopLater)
        handler.postDelayed(stopLater, if (oneShot) ONESHOT_MAX_MS else SHIFT_MAX_MS)
        return START_NOT_STICKY
    }

    private fun playSound(kind: String, oneShot: Boolean) {
        val am = getSystemService(AudioManager::class.java)
        audio = am
        savedVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val mp = MediaPlayer()
        mp.setAudioAttributes(attrs)
        val res = when (kind) {
            "adhan" -> R.raw.adhan
            "salawat" -> R.raw.salawat
            else -> 0
        }
        try {
            if (res != 0) {
                resources.openRawResourceFd(res).use { fd: AssetFileDescriptor ->
                    mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.declaredLength)
                }
            } else {
                mp.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            }
            mp.isLooping = !oneShot
            if (oneShot) mp.setOnCompletionListener { stopAll() }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            mp.release()
        }
    }

    private fun startVibrate() {
        val v = getSystemService(Vibrator::class.java)
        vibrator = v
        v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250, 150, 400), 0))
    }

    private fun cleanup() {
        handler.removeCallbacks(stopLater)
        try { player?.stop() } catch (e: Exception) { }
        player?.release()
        player = null
        vibrator?.cancel()
        vibrator = null
        audio?.let { if (savedVolume >= 0) it.setStreamVolume(AudioManager.STREAM_ALARM, savedVolume, 0) }
        savedVolume = -1
    }

    private fun stopAll() {
        cleanup()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }
}
