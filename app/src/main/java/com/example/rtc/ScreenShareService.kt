package com.example.rtc

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.notifications.NotificationChannels

/**
 * Android 14+ requires a dedicated `mediaProjection` foreground service before starting
 * WebRTC ScreenCapturerAndroid.
 */
class ScreenShareService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            isRunning = false
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }

        NotificationChannels.ensureCreated(applicationContext)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("AirHub Screen Sharing")
            .setContentText("Sharing your encrypted screen in the active call")
            .setOngoing(true)
            .setSilent(true)
            .setColor(ContextCompat.getColor(this, R.color.airhub_emerald))
            .setContentIntent(pi)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
            isRunning = true
            onReadyCallback?.invoke()
            onReadyCallback = null
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote ScreenShareService", e)
            isRunning = false
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        onReadyCallback = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ScreenShareSvc"
        private const val NOTIF_ID = 9203
        const val ACTION_START = "com.relayline.airhub.ACTION_START_SCREEN_SHARE"
        const val ACTION_STOP = "com.relayline.airhub.ACTION_STOP_SCREEN_SHARE"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        private var onReadyCallback: (() -> Unit)? = null

        fun start(context: Context, onReady: () -> Unit) {
            onReadyCallback = onReady
            val intent = Intent(context.applicationContext, ScreenShareService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.applicationContext.startForegroundService(intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            }.onFailure {
                onReadyCallback = null
            }
        }

        fun stop(context: Context) {
            onReadyCallback = null
            isRunning = false
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, ScreenShareService::class.java))
            }
        }
    }
}
