package uz.devprof.vibeforgepro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import uz.devprof.vibeforgepro.MainActivity
import uz.devprof.vibeforgepro.R

class GlobalDolbyForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "vibeforge_global_dolby_channel"
        private const val NOTIF_ID = 8002
        const val ACTION_STOP_GLOBAL = "uz.devprof.vibeforgepro.STOP_GLOBAL_DOLBY"

        fun startService(context: Context) {
            val intent = Intent(context, GlobalDolbyForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            context.stopService(Intent(context, GlobalDolbyForegroundService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_GLOBAL) {
            GlobalDolbyAtmosEngine.disableGlobalDolby(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        GlobalDolbyAtmosEngine.enableGlobalDolby(this)
        return START_STICKY
    }

    override fun onDestroy() {
        GlobalDolbyAtmosEngine.disableGlobalDolby(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "VibeForge Global Dolby Atmos",
            NotificationManager.IMPORTANCE_LOW
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, GlobalDolbyForegroundService::class.java).apply {
                action = ACTION_STOP_GLOBAL
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("VibeForge Dolby Atmos • FAOL")
            .setContentText("YouTube, Telegram va barcha ilovalar ovozi kuchaytirilmoqda")
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_media_pause, "O'chirish", stopIntent)
            .setOngoing(true)
            .build()
    }
}
