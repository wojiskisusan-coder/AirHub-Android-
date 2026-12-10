package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Matches AirHub production Firestore rules for /users/{uid}/pushTokens/{tokenId}.
 * Note: `id` is stored as an explicit document field (required by firestore.rules),
 * so it must NOT use @DocumentId (which fails when the document itself contains an `id` field).
 */
@Keep
@IgnoreExtraProperties
data class PushTokenRecord(
    val id: String = "",
    val uid: String = "",
    val tokenType: String = "fcm",
    val fcmToken: String = "",
    val platform: String = "android",
    val permissionState: String = "default",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class UnreadSummary(
    val unreadCount: Int = 0,
    val lastMessagePreview: String = ""
)
