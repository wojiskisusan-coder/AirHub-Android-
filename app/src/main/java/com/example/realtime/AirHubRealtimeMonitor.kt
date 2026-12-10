package com.example.realtime

import android.content.Context
import android.util.Log
import com.example.data.FirebaseProvider
import com.example.data.ForegroundAppState
import com.example.data.OperationType
import com.example.data.UserPreferences
import com.example.data.handleFirestoreError
import com.example.notifications.CallNotificationManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class RealtimeMonitorState(
    val isListening: Boolean = false,
    val watchedConversations: Int = 0,
    val watchedGroups: Int = 0,
    val lastEventNote: String = "Idle",
    val lastError: String? = null
)

/**
 * Watches the user's named Firestore database directly for incoming calls (/calls),
 * 1:1 encrypted messages (/conversations/{id}/messages), and group messages (/groups/{id}/messages),
 * triggering native Android CallStyle & message notifications immediately even when the web host
 * does not run a Node /api/push/notify backend.
 */
object AirHubRealtimeMonitor {
    private const val TAG = "AirHubRealtimeMon"
    private const val MAX_RECENT_LOOKBACK_MS = 5 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(RealtimeMonitorState())
    val state: StateFlow<RealtimeMonitorState> = _state.asStateFlow()

    @Volatile
    private var activeUid: String? = null
    @Volatile
    private var sessionStartMs: Long = 0L

    private var callsRegistration: ListenerRegistration? = null
    private var conversationsRegistration: ListenerRegistration? = null
    private var groupsRegistration: ListenerRegistration? = null

    private val conversationMessageListeners = ConcurrentHashMap<String, ListenerRegistration>()
    private val groupMessageListeners = ConcurrentHashMap<String, ListenerRegistration>()
    private val groupNames = ConcurrentHashMap<String, String>()
    private val userNameCache = ConcurrentHashMap<String, String>()

    private val alertedCallIds: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val completedCallIds: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val seenMessageIds: MutableSet<String> = Collections.synchronizedSet(HashSet())
    private val seenRequestConvIds: MutableSet<String> = Collections.synchronizedSet(HashSet())

    @Synchronized
    fun start(context: Context) {
        val appContext = context.applicationContext
        val user = Firebase.auth.currentUser
        if (user == null) {
            stop()
            return
        }
        val uid = user.uid
        if (activeUid == uid && callsRegistration != null) {
            return
        }
        stopInternal()

        activeUid = uid
        val now = System.currentTimeMillis()
        sessionStartMs = now
        val db = FirebaseProvider.db(appContext)
        val prefs = UserPreferences(appContext)

        scope.launch {
            val savedWatermark = prefs.getLastRealtimeSeenMs()
            val floor = now - MAX_RECENT_LOOKBACK_MS
            val effectiveWatermark = maxOf(savedWatermark, floor)
            sessionStartMs = effectiveWatermark
            prefs.updateLastRealtimeSeenMs(now)
        }

        _state.value = RealtimeMonitorState(
            isListening = true,
            lastEventNote = "Connected to AirHub live stream"
        )

        attachCallsListener(appContext, db, uid)
        attachConversationsListener(appContext, db, prefs, uid)
        attachGroupsListener(appContext, db, prefs, uid)
    }

    @Synchronized
    fun stop() {
        stopInternal()
        _state.value = RealtimeMonitorState(
            isListening = false,
            lastEventNote = "Stopped"
        )
    }

    private fun stopInternal() {
        activeUid = null
        callsRegistration?.remove()
        callsRegistration = null
        conversationsRegistration?.remove()
        conversationsRegistration = null
        groupsRegistration?.remove()
        groupsRegistration = null

        conversationMessageListeners.values.forEach { it.remove() }
        conversationMessageListeners.clear()
        groupMessageListeners.values.forEach { it.remove() }
        groupMessageListeners.clear()
        groupNames.clear()
        alertedCallIds.clear()
        completedCallIds.clear()
        seenMessageIds.clear()
        seenRequestConvIds.clear()
    }

    private fun attachCallsListener(
        context: Context,
        db: FirebaseFirestore,
        uid: String
    ) {
        callsRegistration = db.collection("calls")
            .whereArrayContains("participantIds", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "calls")
                    _state.update { it.copy(lastError = "Calls listener: ${error.localizedMessage ?: error.message}") }
                    return@addSnapshotListener
                }
                if (snapshot == null || activeUid != uid) return@addSnapshotListener

                for (change in snapshot.documentChanges) {
                    val doc = change.document
                    if (change.type == DocumentChange.Type.REMOVED) {
                        CallNotificationManager.cancelCallNotification(context, doc.id)
                        continue
                    }
                    handleCallDocument(context, db, uid, doc)
                }
            }
    }

    private fun handleCallDocument(
        context: Context,
        db: FirebaseFirestore,
        uid: String,
        doc: DocumentSnapshot
    ) {
        val callId = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        val status = doc.getString("status").orEmpty().lowercase()
        val callerId = doc.getString("callerId").orEmpty()
        val mode = doc.getString("mode") ?: "audio"
        val isGroupCall = doc.getBoolean("isGroupCall") == true
        val groupName = doc.getString("groupName").orEmpty()
        val expiresAtMs = (doc.get("expiresAtMs") as? Number)?.toLong() ?: 0L
        val activeIds = (doc.get("activeParticipantIds") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()

        val notExpired = expiresAtMs <= 0L || expiresAtMs > System.currentTimeMillis() - 4_000L
        val isIncomingRinging = status == "ringing" &&
            callerId.isNotBlank() &&
            callerId != uid &&
            !activeIds.contains(uid) &&
            notExpired

        if (isIncomingRinging && ForegroundAppState.activeCallId != callId) {
            if (alertedCallIds.add(callId)) {
                scope.launch {
                    val displayCaller = if (isGroupCall && groupName.isNotBlank()) {
                        groupName
                    } else {
                        resolveUserDisplayName(db, callerId)
                    }
                    val posted = CallNotificationManager.showIncomingCallNotification(
                        context = context,
                        callId = callId,
                        callerName = displayCaller,
                        callType = mode
                    )
                    _state.update {
                        it.copy(
                            lastEventNote = if (posted) {
                                "Incoming $mode call from $displayCaller"
                            } else {
                                "Incoming call detected (grant Notifications to ring)"
                            },
                            lastError = null
                        )
                    }
                }
            }
            return
        }

        if (status == "missed" && callerId != uid && alertedCallIds.contains(callId) && completedCallIds.add(callId)) {
            scope.launch {
                val displayCaller = if (isGroupCall && groupName.isNotBlank()) {
                    groupName
                } else {
                    resolveUserDisplayName(db, callerId)
                }
                CallNotificationManager.showMissedCallNotification(context, callId, displayCaller)
            }
            return
        }

        if (status in setOf("ended", "cancelled", "declined", "rejected", "expired", "connected", "active")) {
            if (alertedCallIds.contains(callId)) {
                CallNotificationManager.cancelCallNotification(context, callId)
            }
        }
    }

    private fun attachConversationsListener(
        context: Context,
        db: FirebaseFirestore,
        prefs: UserPreferences,
        uid: String
    ) {
        val isFirstConversationSnapshot = AtomicBoolean(true)

        conversationsRegistration = db.collection("conversations")
            .whereArrayContains("participants", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "conversations")
                    _state.update { it.copy(lastError = "Chats listener: ${error.localizedMessage ?: error.message}") }
                    return@addSnapshotListener
                }
                if (snapshot == null || activeUid != uid) return@addSnapshotListener

                val firstBatch = isFirstConversationSnapshot.getAndSet(false)
                val activeConvIds = snapshot.documents.map { it.id }.toSet()

                // Remove message listeners for deleted conversations
                val staleIds = conversationMessageListeners.keys.filter { it !in activeConvIds }
                for (staleId in staleIds) {
                    conversationMessageListeners.remove(staleId)?.remove()
                }

                for (doc in snapshot.documents) {
                    val convId = doc.id
                    if (!conversationMessageListeners.containsKey(convId)) {
                        attachConversationMessagesListener(context, db, prefs, uid, convId)
                    }

                    // Alert on newly arriving 1:1 message requests
                    val requesterId = doc.getString("requesterId").orEmpty()
                    val requestStatus = doc.getString("requestStatus").orEmpty()
                    if (!firstBatch &&
                        requestStatus == "pending" &&
                        requesterId.isNotBlank() &&
                        requesterId != uid &&
                        seenRequestConvIds.add(convId)
                    ) {
                        val createdAtMs = extractTimestampMs(doc.get("createdAt"))
                        if (createdAtMs == 0L || createdAtMs >= sessionStartMs - 10_000L) {
                            scope.launch {
                                val senderName = resolveUserDisplayName(db, requesterId)
                                CallNotificationManager.showNewMessageNotification(
                                    context = context,
                                    chatId = requesterId,
                                    groupId = "",
                                    senderName = senderName,
                                    preview = "New encrypted message request"
                                )
                                _state.update { it.copy(lastEventNote = "Message request from $senderName") }
                            }
                        }
                    } else if (firstBatch && requestStatus == "pending") {
                        seenRequestConvIds.add(convId)
                    }
                }

                _state.update {
                    it.copy(
                        watchedConversations = conversationMessageListeners.size,
                        lastError = null
                    )
                }
            }
    }

    private fun attachConversationMessagesListener(
        context: Context,
        db: FirebaseFirestore,
        prefs: UserPreferences,
        uid: String,
        convId: String
    ) {
        val isInitialBatch = AtomicBoolean(true)
        val reg = db.collection("conversations")
            .document(convId)
            .collection("messages")
            .whereEqualTo("recipientId", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "conversations/$convId/messages")
                    return@addSnapshotListener
                }
                if (snapshot == null || activeUid != uid) return@addSnapshotListener

                val initial = isInitialBatch.getAndSet(false)
                for (change in snapshot.documentChanges) {
                    if (change.type != DocumentChange.Type.ADDED) continue
                    val doc = change.document
                    val msgId = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
                    if (!seenMessageIds.add("dm:$convId:$msgId")) continue

                    val senderId = doc.getString("senderId").orEmpty()
                    if (senderId.isBlank() || senderId == uid) continue

                    val createdAtMs = extractTimestampMs(doc.get("createdAt"))
                    val isFresh = if (initial) {
                        createdAtMs > sessionStartMs
                    } else {
                        true
                    }
                    if (!isFresh) continue

                    scope.launch {
                        val eventTs = maxOf(createdAtMs, System.currentTimeMillis())
                        prefs.updateLastRealtimeSeenMs(eventTs)
                        val senderName = resolveUserDisplayName(db, senderId)
                        val hasAttachment = !doc.getString("attachmentName").isNullOrBlank()
                        val preview = if (hasAttachment) {
                            "Sent an encrypted attachment"
                        } else {
                            "New encrypted message"
                        }
                        val inForegroundHere = ForegroundAppState.isAppInForeground.value &&
                            ForegroundAppState.activeConversationId == convId
                        val posted = if (inForegroundHere) {
                            true
                        } else {
                            CallNotificationManager.showNewMessageNotification(
                                context = context,
                                chatId = senderId,
                                groupId = "",
                                senderName = senderName,
                                preview = preview
                            )
                        }
                        _state.update {
                            it.copy(
                                lastEventNote = if (posted) {
                                    "New message alert from $senderName"
                                } else {
                                    "New message from $senderName (enable Notifications)"
                                }
                            )
                        }
                    }
                }
            }
        conversationMessageListeners[convId] = reg
    }

    private fun attachGroupsListener(
        context: Context,
        db: FirebaseFirestore,
        prefs: UserPreferences,
        uid: String
    ) {
        groupsRegistration = db.collection("groups")
            .whereArrayContains("memberIds", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "groups")
                    _state.update { it.copy(lastError = "Groups listener: ${error.localizedMessage ?: error.message}") }
                    return@addSnapshotListener
                }
                if (snapshot == null || activeUid != uid) return@addSnapshotListener

                val activeGroupIds = snapshot.documents.map { it.id }.toSet()
                val staleIds = groupMessageListeners.keys.filter { it !in activeGroupIds }
                for (staleId in staleIds) {
                    groupMessageListeners.remove(staleId)?.remove()
                    groupNames.remove(staleId)
                }

                for (doc in snapshot.documents) {
                    val groupId = doc.id
                    val name = doc.getString("name").orEmpty().ifBlank { "AirHub Group" }
                    groupNames[groupId] = name
                    if (!groupMessageListeners.containsKey(groupId)) {
                        attachGroupMessagesListener(context, db, prefs, uid, groupId)
                    }
                }

                _state.update {
                    it.copy(
                        watchedGroups = groupMessageListeners.size,
                        lastError = null
                    )
                }
            }
    }

    private fun attachGroupMessagesListener(
        context: Context,
        db: FirebaseFirestore,
        prefs: UserPreferences,
        uid: String,
        groupId: String
    ) {
        val isInitialBatch = AtomicBoolean(true)
        val reg = db.collection("groups")
            .document(groupId)
            .collection("messages")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "groups/$groupId/messages")
                    return@addSnapshotListener
                }
                if (snapshot == null || activeUid != uid) return@addSnapshotListener

                val initial = isInitialBatch.getAndSet(false)
                for (change in snapshot.documentChanges) {
                    if (change.type != DocumentChange.Type.ADDED) continue
                    val doc = change.document
                    val msgId = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
                    if (!seenMessageIds.add("grp:$groupId:$msgId")) continue

                    val senderId = doc.getString("senderId").orEmpty()
                    if (senderId.isBlank() || senderId == uid) continue

                    val createdAtMs = extractTimestampMs(doc.get("createdAt"))
                    val isFresh = if (initial) {
                        createdAtMs > sessionStartMs
                    } else {
                        true
                    }
                    if (!isFresh) continue

                    scope.launch {
                        val eventTs = maxOf(createdAtMs, System.currentTimeMillis())
                        prefs.updateLastRealtimeSeenMs(eventTs)
                        val senderName = doc.getString("senderName")
                            ?.takeIf { it.isNotBlank() }
                            ?: resolveUserDisplayName(db, senderId)
                        val groupLabel = groupNames[groupId] ?: "AirHub Group"
                        val inForegroundHere = ForegroundAppState.isAppInForeground.value &&
                            ForegroundAppState.activeGroupId == groupId
                        val posted = if (inForegroundHere) {
                            true
                        } else {
                            CallNotificationManager.showNewMessageNotification(
                                context = context,
                                chatId = "",
                                groupId = groupId,
                                senderName = "$senderName · $groupLabel",
                                preview = "New encrypted group message"
                            )
                        }
                        _state.update {
                            it.copy(
                                lastEventNote = if (posted) {
                                    "Group message alert in $groupLabel"
                                } else {
                                    "Group message in $groupLabel (enable Notifications)"
                                }
                            )
                        }
                    }
                }
            }
        groupMessageListeners[groupId] = reg
    }

    private suspend fun resolveUserDisplayName(db: FirebaseFirestore, uid: String): String {
        userNameCache[uid]?.let { return it }
        return try {
            val snap = db.collection("users").document(uid).get().await()
            val name = snap.getString("displayName")
                ?.takeIf { it.isNotBlank() }
                ?: snap.getString("handle")
                ?.takeIf { it.isNotBlank() }
                ?: "AirHub Contact"
            userNameCache[uid] = name
            name
        } catch (e: Exception) {
            Log.w(TAG, "Unable to resolve displayName for $uid", e)
            "AirHub Contact"
        }
    }

    private fun extractTimestampMs(raw: Any?): Long = when (raw) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong()
        else -> 0L
    }
}
