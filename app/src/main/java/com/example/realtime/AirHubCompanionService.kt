package com.example.realtime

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
import com.example.notifications.CallNotificationManager
import com.example.notifications.NotificationChannels
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class AirHubCompanionService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || Firebase.auth.currentUser == null) {
            AirHubRealtimeMonitor.stop()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!promoteToForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }

        AirHubRealtimeMonitor.start(applicationContext)
        return START_STICKY
    }

    override fun onDestroy() {
        AirHubRealtimeMonitor.stop()
        super.onDestroy()
    }

    private fun promoteToForeground(): Boolean {
        NotificationChannels.ensureCreated(applicationContext)
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            SERVICE_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("AirHub Live Relay Active")
            .setContentText("Listening for encrypted messages & calls")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setColor(ContextCompat.getColor(this, R.color.airhub_emerald))
            .setContentIntent(pendingIntent)
            .build()

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    SERVICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
                )
            } else {
                startForeground(SERVICE_NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote AirHubCompanionService to foreground", e)
            false
        }
    }

    private fun stopForegroundCompat() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "AirHubCompanionSvc"
        private const val SERVICE_NOTIFICATION_ID = 9001
        const val ACTION_START = "com.relayline.airhub.lite.ACTION_START_RELAY"
        const val ACTION_STOP = "com.relayline.airhub.lite.ACTION_STOP_RELAY"

        fun syncServiceState(context: Context, enabled: Boolean) {
            val appContext = context.applicationContext
            val user = Firebase.auth.currentUser
            if (!enabled || user == null) {
                AirHubRealtimeMonitor.stop()
                try {
                    appContext.stopService(Intent(appContext, AirHubCompanionService::class.java))
                } catch (_: Exception) {
                }
                return
            }

            // Always run in-process real-time monitor right away
            AirHubRealtimeMonitor.start(appContext)

            // Promote to foreground service when Notification permission is granted so
            // listeners survive Chrome TWA launch and screen lock
            if (!CallNotificationManager.hasNotificationPermission(appContext)) {
                return
            }

            val intent = Intent(appContext, AirHubCompanionService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appContext.startForegroundService(intent)
                } else {
                    appContext.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService deferred (background start restriction)", e)
            }
        }
    }
}
