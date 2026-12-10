package com.example.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.example.R

object NotificationChannels {
    // Versioned IDs ensure Android picks up the bundled AirHub MP3 ringtone & chime even on upgrade
    const val CALL_CHANNEL_ID = "airhub_incoming_calls_v2"
    const val MESSAGE_CHANNEL_ID = "airhub_messages_v2"
    const val CATCHUP_CHANNEL_ID = "airhub_unread_catchup_v2"
    const val SERVICE_CHANNEL_ID = "airhub_live_relay_v1"

    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CHAT_ID = "extra_chat_id"
    const val EXTRA_GROUP_ID = "extra_group_id"
    const val EXTRA_SECTION = "extra_section"
    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_CALL_TYPE = "extra_call_type"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_IS_TEST_CALL = "extra_is_test_call"

    const val ACTION_DECLINE_CALL = "com.relayline.airhub.lite.ACTION_DECLINE_CALL"
    const val ACTION_DISMISS_CALL_UI = "com.relayline.airhub.lite.ACTION_DISMISS_CALL_UI"

    fun ringtoneSoundUri(context: Context): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.airhub_ringtone}")

    fun chimeSoundUri(context: Context): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${R.raw.airhub_chime}")

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        try {
            val ringtoneUri = ringtoneSoundUri(context)
            val chimeUri = chimeSoundUri(context)

            val callAudioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val messageAudioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val callChannel = NotificationChannel(
                CALL_CHANNEL_ID,
                "Incoming AirHub Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority lockscreen wake-up notifications with AirHub ringtone"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 650, 350, 650)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                runCatching { setSound(ringtoneUri, callAudioAttributes) }
            }

            val messageChannel = NotificationChannel(
                MESSAGE_CHANNEL_ID,
                "Encrypted Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Real-time AirHub encrypted message alerts with AirHub chime"
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                runCatching { setSound(chimeUri, messageAudioAttributes) }
            }

            val catchUpChannel = NotificationChannel(
                CATCHUP_CHANNEL_ID,
                "Unread Catch-Up",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Hourly background unread message reminders"
                runCatching { setSound(chimeUri, messageAudioAttributes) }
            }

            val serviceChannel = NotificationChannel(
                SERVICE_CHANNEL_ID,
                "AirHub Live Relay",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps AirHub connected to incoming calls and encrypted messages"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            manager.createNotificationChannels(
                listOf(callChannel, messageChannel, catchUpChannel, serviceChannel)
            )
        } catch (_: Throwable) {
            // Robust fallback: basic channels without custom sounds or attributes
            runCatching {
                val fallbackCall = NotificationChannel(CALL_CHANNEL_ID, "Incoming AirHub Calls", NotificationManager.IMPORTANCE_HIGH)
                val fallbackMsg = NotificationChannel(MESSAGE_CHANNEL_ID, "Encrypted Messages", NotificationManager.IMPORTANCE_HIGH)
                val fallbackCatchup = NotificationChannel(CATCHUP_CHANNEL_ID, "Unread Catch-Up", NotificationManager.IMPORTANCE_DEFAULT)
                val fallbackService = NotificationChannel(SERVICE_CHANNEL_ID, "AirHub Live Relay", NotificationManager.IMPORTANCE_MIN)
                manager.createNotificationChannels(listOf(fallbackCall, fallbackMsg, fallbackCatchup, fallbackService))
            }
        }
    }
}
