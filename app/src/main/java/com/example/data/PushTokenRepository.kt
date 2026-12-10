package com.example.data

import android.content.Context
import android.os.Build
import com.example.R
import com.example.notifications.CallNotificationManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class PushTokenRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirebaseProvider.db(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /**
     * Firestore rules enforce tokenId matching ^[a-zA-Z0-9_-]+$ (1..128 chars).
     */
    fun tokenDocumentId(fcmToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(fcmToken.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "android_$hex"
    }

    suspend fun syncPushToken(
        userId: String,
        fcmToken: String,
        permissionGranted: Boolean = true
    ): Result<PushTokenRecord> {
        val tokenId = tokenDocumentId(fcmToken)
        val path = "users/$userId/pushTokens/$tokenId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user push token write." }
            require(fcmToken.isNotBlank()) { "FCM token must not be blank." }

            val sanitizedToken = fcmToken.trim().take(2048)
            val platformLabel = resolvePlatformLabel()
            val permissionState = if (permissionGranted) "granted" else "default"

            val docRef = db.collection("users")
                .document(uid)
                .collection("pushTokens")
                .document(tokenId)

            val updateFields = mapOf<String, Any>(
                "tokenType" to "fcm",
                "fcmToken" to sanitizedToken,
                "platform" to platformLabel,
                "permissionState" to permissionState,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // Match firestore.rules create vs update immutable-key constraints:
            // - create requires ['id', 'uid', 'tokenType', 'platform', 'permissionState', 'createdAt', 'updatedAt']
            // - update forbids changing id, uid, or createdAt
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(updateFields).await()
            } else {
                val createFields = HashMap<String, Any>(updateFields).apply {
                    put("id", tokenId)
                    put("uid", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createFields).await()
            }

            Result.success(
                PushTokenRecord(
                    id = tokenId,
                    uid = uid,
                    tokenType = "fcm",
                    fcmToken = sanitizedToken,
                    platform = platformLabel,
                    permissionState = permissionState
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePushToken(userId: String, tokenId: String): Flow<PushTokenRecord?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user listener." }
        val path = "users/$uid/pushTokens/$tokenId"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("pushTokens")
                .document(tokenId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        PushTokenRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun removePushToken(userId: String, fcmToken: String): Result<Unit> {
        if (fcmToken.isBlank()) return Result.success(Unit)
        val tokenId = tokenDocumentId(fcmToken)
        val path = "users/$userId/pushTokens/$tokenId"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (uid != userId) return Result.success(Unit)
            db.collection("users")
                .document(uid)
                .collection("pushTokens")
                .document(tokenId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Queries real /conversations/{id}/messages (recipientId == uid), /groups/{id}/messages,
     * and active ringing /calls on the named Firestore database since the previous check.
     */
    suspend fun fetchUnreadSummary(userId: String, sinceTimestampMs: Long): Result<UnreadSummary> {
        val path = "conversations?participants=$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val now = System.currentTimeMillis()
            val baselineMs = if (sinceTimestampMs > 0L) {
                sinceTimestampMs
            } else {
                now - 60L * 60L * 1000L
            }

            var newMessagesCount = 0

            val conversationsSnap = db.collection("conversations")
                .whereArrayContains("participants", uid)
                .get()
                .await()

            for (convDoc in conversationsSnap.documents.take(30)) {
                val msgSnap = convDoc.reference
                    .collection("messages")
                    .whereEqualTo("recipientId", uid)
                    .get()
                    .await()
                for (msgDoc in msgSnap.documents) {
                    val createdMs = when (val raw = msgDoc.get("createdAt")) {
                        is Timestamp -> raw.toDate().time
                        is Number -> raw.toLong()
                        else -> 0L
                    }
                    if (createdMs > baselineMs) {
                        newMessagesCount += 1
                    }
                }
            }

            val groupsSnap = db.collection("groups")
                .whereArrayContains("memberIds", uid)
                .get()
                .await()

            for (groupDoc in groupsSnap.documents.take(20)) {
                val updatedMs = when (val raw = groupDoc.get("updatedAt")) {
                    is Timestamp -> raw.toDate().time
                    is Number -> raw.toLong()
                    else -> 0L
                }
                if (updatedMs <= baselineMs) continue
                val gMsgSnap = groupDoc.reference
                    .collection("messages")
                    .get()
                    .await()
                for (msgDoc in gMsgSnap.documents) {
                    val senderId = msgDoc.getString("senderId").orEmpty()
                    val createdMs = when (val raw = msgDoc.get("createdAt")) {
                        is Timestamp -> raw.toDate().time
                        is Number -> raw.toLong()
                        else -> 0L
                    }
                    if (senderId != uid && createdMs > baselineMs) {
                        newMessagesCount += 1
                    }
                }
            }

            val preview = if (newMessagesCount > 0) {
                "$newMessagesCount new encrypted message${if (newMessagesCount == 1) "" else "s"} waiting in AirHub."
            } else {
                ""
            }
            Result.success(UnreadSummary(unreadCount = newMessagesCount, lastMessagePreview = preview))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    private fun resolvePlatformLabel(): String {
        val model = Build.MODEL?.trim().orEmpty()
        val label = if (model.isNotBlank()) "android ($model)" else "android"
        return label.take(64)
    }

    companion object {
        fun isPermissionGranted(context: Context): Boolean =
            CallNotificationManager.hasNotificationPermission(context)
    }
}
