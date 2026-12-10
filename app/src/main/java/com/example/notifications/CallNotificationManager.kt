package com.example.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object CallNotificationManager {
    private const val TAG = "CallNotifMgr"
    private const val CATCHUP_NOTIFICATION_ID = 7001

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val manager = context.getSystemService(NotificationManager::class.java)
            return manager?.canUseFullScreenIntent() ?: true
        }
        return true
    }

    fun callNotificationId(callId: String): Int = 4000 + (callId.hashCode() and 0x0FFF)

    fun messageNotificationId(chatKey: String): Int = 5000 + (chatKey.hashCode() and 0x0FFF)

    fun launchIncomingCallScreen(
        context: Context,
        callId: String,
        callerName: String,
        callType: String,
        isTestPreview: Boolean = false
    ) {
        val notifId = if (isTestPreview) -1 else callNotificationId(callId)
        val intent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
            putExtra(NotificationChannels.EXTRA_CALLER_NAME, callerName.ifBlank { "AirHub Contact" })
            putExtra(NotificationChannels.EXTRA_CALL_TYPE, callType)
            putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, notifId)
            putExtra(NotificationChannels.EXTRA_IS_TEST_CALL, isTestPreview)
        }
        context.startActivity(intent)
    }

    fun playMessageChime(context: Context) {
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context.applicationContext, NotificationChannels.chimeSoundUri(context.applicationContext))
                setOnPreparedListener { it.start() }
                setOnCompletionListener { it.release() }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    true
                }
                prepareAsync()
            }
            player.setVolume(0.9f, 0.9f)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play AirHub message chime preview", e)
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        callType: String,
        isTestPreview: Boolean = false
    ): Boolean {
        NotificationChannels.ensureCreated(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping incoming call notification")
            return false
        }

        val notifId = callNotificationId(callId)
        val displayCaller = callerName.ifBlank { "AirHub Contact" }

        val fullScreenIntent = Intent(context, IncomingCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
            putExtra(NotificationChannels.EXTRA_CALLER_NAME, displayCaller)
            putExtra(NotificationChannels.EXTRA_CALL_TYPE, callType)
            putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, notifId)
            putExtra(NotificationChannels.EXTRA_IS_TEST_CALL, isTestPreview)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!isTestPreview) {
                putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
            }
            putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, notifId)
        }
        val answerPendingIntent = PendingIntent.getActivity(
            context,
            notifId + 1,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = NotificationChannels.ACTION_DECLINE_CALL
            putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
            putExtra(NotificationChannels.EXTRA_NOTIFICATION_ID, notifId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(displayCaller)
            .setImportant(true)
            .build()

        val callStyle = NotificationCompat.CallStyle.forIncomingCall(
            callerPerson,
            declinePendingIntent,
            answerPendingIntent
        )

        val subtitle = if (callType.equals("video", ignoreCase = true)) {
            if (isTestPreview) "Test · Incoming Encrypted Video Call" else "Incoming Encrypted Video Call"
        } else {
            if (isTestPreview) "Test · Incoming Encrypted Voice Call" else "Incoming Encrypted Voice Call"
        }

        val notification = NotificationCompat.Builder(context, NotificationChannels.CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(displayCaller)
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(ContextCompat.getColor(context, R.color.airhub_emerald))
            .setOngoing(true)
            .setAutoCancel(false)
            .setStyle(callStyle)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing permission to post call notification", se)
            false
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        val notifId = callNotificationId(callId)
        NotificationManagerCompat.from(context).cancel(notifId)
        context.sendBroadcast(
            Intent(NotificationChannels.ACTION_DISMISS_CALL_UI).apply {
                setPackage(context.packageName)
                putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
            }
        )
    }

    fun showMissedCallNotification(
        context: Context,
        callId: String,
        callerName: String
    ) {
        cancelCallNotification(context, callId)
        NotificationChannels.ensureCreated(context)
        if (!hasNotificationPermission(context)) return

        val notifId = messageNotificationId("missed_$callId")
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationChannels.EXTRA_SECTION, "calls")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.MESSAGE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Missed AirHub Call")
            .setContentText("Missed encrypted call from ${callerName.ifBlank { "AirHub Contact" }}")
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setColor(ContextCompat.getColor(context, R.color.airhub_emerald))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing permission to post missed call notification", se)
        }
    }

    fun showNewMessageNotification(
        context: Context,
        chatId: String,
        groupId: String,
        senderName: String,
        preview: String
    ): Boolean {
        NotificationChannels.ensureCreated(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping message notification")
            return false
        }

        val routingKey = groupId.ifBlank { chatId }.ifBlank { "default" }
        val notifId = messageNotificationId(routingKey)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (groupId.isNotBlank()) {
                putExtra(NotificationChannels.EXTRA_GROUP_ID, groupId)
            } else if (chatId.isNotBlank()) {
                putExtra(NotificationChannels.EXTRA_CHAT_ID, chatId)
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = senderName.ifBlank { "AirHub" }
        val body = preview.ifBlank { "New encrypted message" }

        val notification = NotificationCompat.Builder(context, NotificationChannels.MESSAGE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setColor(ContextCompat.getColor(context, R.color.airhub_emerald))
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing permission to post message notification", se)
            false
        }
    }

    fun showCatchUpNotification(context: Context, unreadCount: Int, preview: String) {
        NotificationChannels.ensureCreated(context)
        if (!hasNotificationPermission(context) || unreadCount <= 0) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            CATCHUP_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (preview.isNotBlank()) {
            preview
        } else {
            "You have $unreadCount unread message${if (unreadCount == 1) "" else "s"} waiting in AirHub."
        }

        val notification = NotificationCompat.Builder(context, NotificationChannels.CATCHUP_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("AirHub Unread Messages")
            .setContentText(text)
            .setColor(ContextCompat.getColor(context, R.color.airhub_emerald))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(CATCHUP_NOTIFICATION_ID, notification)
        } catch (se: SecurityException) {
            Log.e(TAG, "Missing permission to post catch-up notification", se)
        }
    }
}
