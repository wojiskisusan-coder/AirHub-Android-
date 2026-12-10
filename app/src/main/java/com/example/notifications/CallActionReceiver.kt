package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.data.FirebaseProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotificationChannels.ACTION_DECLINE_CALL) {
            val callId = intent.getStringExtra(NotificationChannels.EXTRA_CALL_ID).orEmpty()
            val notifId = intent.getIntExtra(
                NotificationChannels.EXTRA_NOTIFICATION_ID,
                if (callId.isNotBlank()) CallNotificationManager.callNotificationId(callId) else -1
            )
            if (notifId != -1) {
                NotificationManagerCompat.from(context).cancel(notifId)
            }
            context.sendBroadcast(
                Intent(NotificationChannels.ACTION_DISMISS_CALL_UI).apply {
                    setPackage(context.packageName)
                    putExtra(NotificationChannels.EXTRA_CALL_ID, callId)
                }
            )
            val uid = Firebase.auth.currentUser?.uid
            if (callId.isNotBlank() && !uid.isNullOrBlank()) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        FirebaseProvider.db(context).collection("calls").document(callId)
                            .update(
                                mapOf(
                                    "status" to "ended",
                                    "endReason" to "declined",
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                    "endedAt" to FieldValue.serverTimestamp()
                                )
                            )
                    }
                    pending.finish()
                }
            }
        }
    }
}
