package com.ibrahim.arabayansit

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log

/** Ekran yakalamanın çalıştığı ön plan servisi (Android bunu zorunlu tutuyor). */
class ProjectionService : Service() {

    companion object {
        private const val CHANNEL = "yansitma"
        private const val NOTIF_ID = 42
        const val ACTION_START = "baslat"
        const val ACTION_STOP = "durdur"
        const val EXTRA_CODE = "kod"
        const val EXTRA_DATA = "veri"

        fun start(c: Context, resultCode: Int, data: Intent) {
            val i = Intent(c, ProjectionService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_CODE, resultCode)
                .putExtra(EXTRA_DATA, data)
            c.startForegroundService(i)
        }

        fun stop(c: Context) {
            c.startService(Intent(c, ProjectionService::class.java).setAction(ACTION_STOP))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                // Sıra önemli: önce ön plan (mediaProjection tipi), sonra getMediaProjection
                startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
                val code = intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra<Intent>(EXTRA_DATA)
                if (data == null || code != Activity.RESULT_OK) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                try {
                    val mpm = getSystemService(MediaProjectionManager::class.java)
                    val mp = mpm.getMediaProjection(code, data)
                    MirrorState.startProjection(mp)
                    ScreenKeeper.show(this)
                } catch (e: Exception) {
                    Log.e("ArabayaYansit", "Yansıtma başlatılamadı", e)
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                MirrorState.stopProjection()
                stopSelf()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        ScreenKeeper.hide(this)
        MirrorState.stopProjection()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Yansıtma", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stopPi = PendingIntent.getService(
            this, 1,
            Intent(this, ProjectionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Araba ekranına yansıtılıyor")
            .setContentText("Durdurmak için dokun ya da 'Durdur'a bas")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Durdur", stopPi).build())
            .build()
    }
}
