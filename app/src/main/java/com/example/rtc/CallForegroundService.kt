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
 * Keeps camera and microphone hardware capture alive while an active AirHub audio/video call
 * runs in foreground or Picture-in-Picture / locked-screen state.
 */
class CallForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }

        val callId = intent?.getStringExtra(EXTRA_CALL_ID).orEmpty()
        val peerName = intent?.getStringExtra(EXTRA_PEER_NAME).orEmpty().ifBlank { "Encrypted AirHub Call" }
        val isVideo = intent?.getBooleanExtra(EXTRA_IS_VIDEO, false) == true

        NotificationChannels.ensureCreated(applicationContext)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (callId.isNotBlank()) putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
        }
        val pi = PendingIntent.getActivity(
            this,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(peerName)
            .setContentText(if (isVideo) "Ongoing encrypted video call · Tap to return" else "Ongoing encrypted voice call · Tap to return")
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setColor(ContextCompat.getColor(this, R.color.airhub_emerald))
            .setContentIntent(pi)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val type = if (isVideo) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
                ServiceCompat.startForeground(this, NOTIF_ID, notification, type)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote CallForegroundService", e)
        }

        return START_NOT_STICKY
    }

    companion object {
        private const val TAG = "CallFgService"
        private const val NOTIF_ID = 9202
        const val ACTION_START = "com.relayline.airhub.ACTION_START_CALL_FG"
        const val ACTION_STOP = "com.relayline.airhub.ACTION_STOP_CALL_FG"
        const val EXTRA_CALL_ID = "extra_fg_call_id"
        const val EXTRA_PEER_NAME = "extra_fg_peer_name"
        const val EXTRA_IS_VIDEO = "extra_fg_is_video"

        fun start(context: Context, callId: String, peerName: String, isVideo: Boolean) {
            val intent = Intent(context.applicationContext, CallForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_PEER_NAME, peerName)
                putExtra(EXTRA_IS_VIDEO, isVideo)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.applicationContext.startForegroundService(intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, CallForegroundService::class.java))
            }
        }
    }
}
