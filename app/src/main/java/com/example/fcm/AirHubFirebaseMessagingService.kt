package com.example.fcm

import android.util.Log
import com.example.data.ForegroundAppState
import com.example.data.PushTokenRepository
import com.example.data.UserPreferences
import com.example.notifications.CallNotificationManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AirHubFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "FCM token refreshed")
        serviceScope.launch {
            try {
                UserPreferences(applicationContext).saveLastFcmToken(token)
                val uid = Firebase.auth.currentUser?.uid
                if (!uid.isNullOrBlank()) {
                    val granted = PushTokenRepository.isPermissionGranted(applicationContext)
                    PushTokenRepository(applicationContext).syncPushToken(uid, token, granted)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist refreshed FCM token", e)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = (data["type"] ?: data["event"] ?: "").lowercase()
        val kind = (data["kind"] ?: "").lowercase()
        val eventType = (data["eventType"] ?: "").lowercase()
        Log.d(TAG, "FCM data payload received: type=$type kind=$kind eventType=$eventType keys=${data.keys}")

        val callId = data["callId"] ?: data["call_id"] ?: data["roomId"] ?: ""
        val groupId = data["groupId"] ?: data["group_id"] ?: ""
        val chatTargetId = (data["peerUid"] ?: "").ifBlank {
            data["chatId"] ?: data["chat_id"] ?: data["conversationId"] ?: ""
        }

        when {
            type == "incoming_call" ||
                eventType == "call:ringing" ||
                (kind == "call" && type.isBlank() && callId.isNotBlank()) -> {
                val resolvedCallId = callId.ifBlank { data["id"].orEmpty() }
                if (resolvedCallId.isBlank()) {
                    Log.w(TAG, "Incoming call payload missing callId")
                    return
                }
                val callerName = data["callerName"]
                    ?: data["caller_name"]
                    ?: data["senderName"]
                    ?: data["title"]
                    ?: message.notification?.title
                    ?: "AirHub Contact"
                val callType = data["callType"]
                    ?: data["mode"]
                    ?: data["call_type"]
                    ?: if (data["isVideo"] == "true") "video" else "audio"

                if (ForegroundAppState.isAppInForeground.value && ForegroundAppState.activeCallId == resolvedCallId) {
                    return
                }
                CallNotificationManager.showIncomingCallNotification(
                    context = applicationContext,
                    callId = resolvedCallId,
                    callerName = callerName,
                    callType = callType
                )
            }

            type == "missed_call" || eventType == "call:missed" -> {
                val callerName = data["callerName"]
                    ?: data["title"]
                    ?: "AirHub Contact"
                if (callId.isNotBlank()) {
                    CallNotificationManager.showMissedCallNotification(
                        context = applicationContext,
                        callId = callId,
                        callerName = callerName
                    )
                }
            }

            type == "call_cancelled" ||
                type == "call_ended" ||
                eventType == "call:cancelled" ||
                eventType == "call:ended" ||
                eventType == "call:expired" -> {
                if (callId.isNotBlank()) {
                    CallNotificationManager.cancelCallNotification(applicationContext, callId)
                }
            }

            type == "new_message" ||
                eventType == "msg:new" ||
                kind == "message" ||
                kind == "group-message" ||
                chatTargetId.isNotBlank() ||
                groupId.isNotBlank() ||
                message.notification != null -> {
                val senderName = data["title"]
                    ?: data["callerName"]
                    ?: data["senderName"]
                    ?: data["sender_name"]
                    ?: message.notification?.title
                    ?: "AirHub"
                val preview = data["body"]
                    ?: data["preview"]
                    ?: data["message"]
                    ?: data["text"]
                    ?: message.notification?.body
                    ?: if (kind == "group-message" || groupId.isNotBlank()) {
                        "New encrypted group message"
                    } else {
                        "New encrypted message"
                    }

                val uid = Firebase.auth.currentUser?.uid.orEmpty()
                val convId = if (chatTargetId.isNotBlank() && uid.isNotBlank()) {
                    com.example.data.FirebaseProvider.makeConversationId(uid, chatTargetId)
                } else ""
                val suppressInFg = ForegroundAppState.isAppInForeground.value && (
                    (groupId.isNotBlank() && ForegroundAppState.activeGroupId == groupId) ||
                        (convId.isNotBlank() && ForegroundAppState.activeConversationId == convId)
                    )
                if (!suppressInFg) {
                    CallNotificationManager.showNewMessageNotification(
                        context = applicationContext,
                        chatId = chatTargetId,
                        groupId = groupId,
                        senderName = senderName,
                        preview = preview
                    )
                }
            }

            else -> {
                Log.d(TAG, "Unhandled FCM payload type='$type' kind='$kind' eventType='$eventType'")
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "AirHubFcmService"
    }
}
