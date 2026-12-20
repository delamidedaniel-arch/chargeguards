package com.example.chargeguard

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class AlarmService : Service() {

    companion object {
        const val ACTION_STOP = "com.example.chargeguard.STOP"
        private const val CH_ARMED = "armed"
        private const val CH_ALARM = "alarm"
        private const val ID_ARMED = 1
        private const val ID_ALARM = 2
    }

    private var player: MediaPlayer? = null
    private var receiverRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_POWER_DISCONNECTED && Prefs.isArmed(context)) {
                startAlarm()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAlarm()
            Prefs.setAlarming(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            getSystemService(NotificationManager::class.java).cancel(ID_ALARM)
            stopSelf()
            return START_NOT_STICKY
        }

        createChannels()
        val n = NotificationCompat.Builder(this, CH_ARMED)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ChargeGuard armed")
            .setContentText("Alarm sounds if the charger is unplugged")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID_ARMED, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(ID_ARMED, n)

        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                this, receiver, IntentFilter(Intent.ACTION_POWER_DISCONNECTED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
        // Service restarted mid-alarm (e.g. killed and revived): resume it.
        if (Prefs.isAlarming(this) && player == null) startAlarm()
        return START_STICKY
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_ARMED, "Armed status", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "Alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // sound is played by MediaPlayer on the alarm stream
            }
        )
    }

    private fun startAlarm() {
        Prefs.setAlarming(this, true)
        if (player != null) return

        val am = getSystemService(AudioManager::class.java)
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)

        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(this@AlarmService, uri)
            isLooping = true
            prepare()
            start()
        }

        @Suppress("DEPRECATION")
        (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            .vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 400), 0))

        val open = Intent(this, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CH_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("CHARGER UNPLUGGED")
            .setContentText("Authenticate with your biometric to stop the alarm")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .build()
        getSystemService(NotificationManager::class.java).notify(ID_ALARM, n)

        try { startActivity(open) } catch (_: Exception) { /* full-screen intent covers it */ }
    }

    private fun stopAlarm() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        @Suppress("DEPRECATION")
        (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel()
    }

    override fun onDestroy() {
        if (receiverRegistered) runCatching { unregisterReceiver(receiver) }
        stopAlarm()
        super.onDestroy()
    }
}
