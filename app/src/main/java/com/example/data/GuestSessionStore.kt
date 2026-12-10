package com.example.data

import android.content.Context
import android.util.Log
import com.example.crypto.E2eeCryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class GuestSessionState(
    val me: UserPublicProfile,
    val users: List<UserPublicProfile>,
    val conversations: List<ConversationDoc>,
    val directMessages: List<DecryptedMessage>,
    val groups: List<GroupDoc>,
    val groupMessages: List<DecryptedGroupMessage>,
    val statuses: List<StatusUpdateDoc>,
    val calls: List<CallSessionDoc> = emptyList()
)

/**
 * Local offline Guest Sandbox mirroring `src/lib/guestSession.ts`.
 * Lets new visitors immediately test AirHub features without violating Firebase's
 * zero-anonymous-auth policy, and cleanly upgrades to Google Sign-In anytime.
 */
class GuestSessionStore(
    context: Context,
    private val crypto: E2eeCryptoManager
) {
    private val appContext = context.applicationContext
    private val storeFile = File(appContext.filesDir, "airhub_guest_session_v1.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<GuestSessionState?>(null)
    val state: StateFlow<GuestSessionState?> = _state.asStateFlow()

    init {
        loadFromDisk()
    }

    fun isActive(): Boolean = _state.value != null

    fun createGuestSession(nickname: String): GuestSessionState {
        val cleanName = nickname.trim().ifBlank { "Guest Explorer" }.take(BlueprintLimits.DISPLAY_NAME_MAX)
        val uid = "guest_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val keys = crypto.generateAndStoreIdentityKeyPair(uid)
        val now = System.currentTimeMillis()
        val handle = FirebaseProvider.normalizeHandle(cleanName, "guest")

        val me = UserPublicProfile(
            uid = uid,
            displayName = cleanName,
            handle = handle,
            accountType = AccountType.PERSONAL,
            role = "Cloud Guest Explorer",
            location = "Sandbox Mode",
            bio = "Exploring AirHub in Instant Guest Mode",
            availability = AvailabilityStatus.AVAILABLE,
            accentColor = "#10B981",
            verifiedBadge = BadgeTier.NONE,
            isGuest = true,
            guestExpiresAtMs = now + GUEST_SESSION_TTL_MS,
            phoneVerified = false,
            accountStatus = "active",
            publicKeyJwk = keys.publicKeyJwk,
            publicKeyHistory = listOf(keys.publicKeyJwk),
            createdAtMs = now,
            updatedAtMs = now
        )

        val concierge = UserPublicProfile(
            uid = CONCIERGE_UID,
            displayName = "AirHub Concierge",
            handle = "@concierge",
            accountType = AccountType.HYBRID,
            role = "Live Sandbox Assistant",
            company = "AirHub Relay",
            industry = "Encrypted Messaging",
            skills = listOf("E2EE", "WebRTC", "100MB Media"),
            openToCollab = true,
            location = "Global Edge",
            bio = "Official AirHub sandbox concierge. Say hello to test E2EE chats, GIFs, replies & attachments!",
            availability = AvailabilityStatus.AVAILABLE,
            accentColor = "#06B6D4",
            verifiedBadge = BadgeTier.GOLD,
            badgePerks = BadgeTier.GOLD.defaultPerks,
            createdAtMs = now,
            updatedAtMs = now
        )

        val convId = FirebaseProvider.makeConversationId(uid, CONCIERGE_UID)
        val welcomeConv = ConversationDoc(
            id = convId,
            participantA = minOf(uid, CONCIERGE_UID),
            participantB = maxOf(uid, CONCIERGE_UID),
            participants = listOf(uid, CONCIERGE_UID).sorted(),
            lastMessagePreview = "Welcome to AirHub Guest Sandbox!",
            requestStatus = "accepted",
            requesterId = CONCIERGE_UID,
            recipientId = uid,
            messageCount = 2,
            acceptedAtMs = now,
            createdAtMs = now,
            updatedAtMs = now
        )

        val welcomeMsg = DecryptedMessage(
            id = "msg_g_welcome_1",
            conversationId = convId,
            senderId = CONCIERGE_UID,
            recipientId = uid,
            text = "Welcome to AirHub, $cleanName! Try themes, GIFs, replies, voice notes, or tap Upgrade with Google anytime to connect globally.",
            encrypted = true,
            createdAtMs = now
        )

        val sandboxGroup = GroupDoc(
            id = SANDBOX_GROUP_ID,
            name = "Sandbox Lounge",
            kind = "community",
            description = "Try animated reactions, polls, encrypted attachments (up to 100 MB), and group features.",
            category = "Community",
            accentColor = "#0D9488",
            ownerId = CONCIERGE_UID,
            adminIds = listOf(CONCIERGE_UID),
            memberIds = listOf(CONCIERGE_UID, uid),
            isPublic = true,
            lastMessagePreview = "Sandbox community launched",
            groupKey = crypto.generateGroupSymmetricKeyBase64(),
            createdAtMs = now,
            updatedAtMs = now
        )

        val sandboxMsg = DecryptedGroupMessage(
            id = "gmsg_g_welcome",
            groupId = SANDBOX_GROUP_ID,
            senderId = CONCIERGE_UID,
            senderName = "AirHub Concierge",
            senderBadge = BadgeTier.GOLD,
            text = "Welcome to Sandbox Lounge! Drop a message, emoji reaction, or poll here.",
            encrypted = true,
            createdAtMs = now
        )

        val status = StatusUpdateDoc(
            id = "st_g_welcome",
            authorId = CONCIERGE_UID,
            authorName = "AirHub Concierge",
            authorBadge = BadgeTier.GOLD,
            text = "Guest Mode ready — full UI & E2EE preview active!",
            bgColor = "#1DAB61",
            isPublic = true,
            expiresAtMs = now + 24L * 60L * 60L * 1000L,
            createdAtMs = now
        )

        val next = GuestSessionState(
            me = me,
            users = listOf(me, concierge),
            conversations = listOf(welcomeConv),
            directMessages = listOf(welcomeMsg),
            groups = listOf(sandboxGroup),
            groupMessages = listOf(sandboxMsg),
            statuses = listOf(status)
        )
        persist(next)
        return next
    }

    fun endGuestSession() {
        _state.value = null
        runCatching { storeFile.delete() }
    }

    fun updateMyProfile(update: (UserPublicProfile) -> UserPublicProfile) {
        val st = _state.value ?: return
        val nextMe = update(st.me).copy(updatedAtMs = System.currentTimeMillis())
        persist(
            st.copy(
                me = nextMe,
                users = st.users.map { if (it.uid == nextMe.uid) nextMe else it }
            )
        )
    }

    fun sendDirectMessage(
        peerUid: String,
        text: String,
        replyTo: ReplyQuote? = null,
        forwardedFrom: String? = null
    ) {
        val st = _state.value ?: return
        val now = System.currentTimeMillis()
        val convId = FirebaseProvider.makeConversationId(st.me.uid, peerUid)
        val preview = E2eeCryptoManager.formatMessagePreviewText(text).take(BlueprintLimits.LAST_PREVIEW_MAX)
        val msg = DecryptedMessage(
            id = "msg_g_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            conversationId = convId,
            senderId = st.me.uid,
            recipientId = peerUid,
            text = text.trim(),
            replyTo = replyTo,
            forwardedFrom = forwardedFrom,
            encrypted = true,
            createdAtMs = now
        )
        val existingConv = st.conversations.firstOrNull { it.id == convId }
        val nextConvs = if (existingConv != null) {
            st.conversations.map {
                if (it.id == convId) it.copy(lastMessagePreview = preview, updatedAtMs = now, messageCount = it.messageCount + 1)
                else it
            }
        } else {
            listOf(
                ConversationDoc(
                    id = convId,
                    participantA = minOf(st.me.uid, peerUid),
                    participantB = maxOf(st.me.uid, peerUid),
                    participants = listOf(st.me.uid, peerUid).sorted(),
                    lastMessagePreview = preview,
                    requestStatus = "accepted",
                    messageCount = 1,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            ) + st.conversations
        }
        persist(st.copy(conversations = nextConvs, directMessages = st.directMessages + msg))

        if (peerUid == CONCIERGE_UID) {
            scope.launch {
                delay(650)
                val latest = _state.value ?: return@launch
                val replyText = if (text.contains("hi", ignoreCase = true) || text.contains("hello", ignoreCase = true)) {
                    "Hey there! 👋 Everything in Guest Mode works locally without cloud limits. Try emojis, GIFs, polls, or Upgrade with Google anytime!"
                } else {
                    "Received cleanly in Guest Mode ✨ When you want to chat with friends globally, tap Profile → Upgrade with Google!"
                }
                val replyTs = System.currentTimeMillis()
                val botMsg = DecryptedMessage(
                    id = "msg_bot_$replyTs",
                    conversationId = convId,
                    senderId = CONCIERGE_UID,
                    recipientId = latest.me.uid,
                    text = replyText,
                    encrypted = true,
                    createdAtMs = replyTs
                )
                persist(
                    latest.copy(
                        conversations = latest.conversations.map {
                            if (it.id == convId) it.copy(lastMessagePreview = replyText.take(80), updatedAtMs = replyTs)
                            else it
                        },
                        directMessages = latest.directMessages + botMsg
                    )
                )
            }
        }
    }

    fun upsertDirectAttachmentMessage(msg: DecryptedMessage) {
        val st = _state.value ?: return
        val idx = st.directMessages.indexOfFirst { it.id == msg.id }
        val nextMsgs = if (idx >= 0) {
            st.directMessages.toMutableList().also { it[idx] = msg }
        } else {
            st.directMessages + msg
        }
        val preview = "Attachment: ${msg.attachment?.fileName ?: "File"}".take(80)
        persist(
            st.copy(
                conversations = st.conversations.map {
                    if (it.id == msg.conversationId) it.copy(lastMessagePreview = preview, updatedAtMs = System.currentTimeMillis())
                    else it
                },
                directMessages = nextMsgs
            )
        )
    }

    fun editDirectMessage(messageId: String, nextText: String) {
        val st = _state.value ?: return
        val now = System.currentTimeMillis()
        persist(
            st.copy(
                directMessages = st.directMessages.map {
                    if (it.id == messageId) it.copy(text = nextText, editedAtMs = now) else it
                }
            )
        )
    }

    fun deleteDirectMessage(messageId: String) {
        val st = _state.value ?: return
        persist(st.copy(directMessages = st.directMessages.filterNot { it.id == messageId }))
    }

    fun toggleDirectReaction(messageId: String, uid: String, emoji: String) {
        val st = _state.value ?: return
        persist(
            st.copy(
                directMessages = st.directMessages.map { msg ->
                    if (msg.id != messageId) msg else {
                        val next = msg.reactions.toMutableMap()
                        if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
                        msg.copy(reactions = next)
                    }
                }
            )
        )
    }

    fun toggleConversationPin(convId: String, messageId: String?, preview: String?, pinnedByUid: String?) {
        val st = _state.value ?: return
        persist(
            st.copy(
                conversations = st.conversations.map { c ->
                    if (c.id != convId) c else c.copy(
                        pinnedMessageId = messageId,
                        pinnedPreview = if (messageId != null) preview else null,
                        pinnedByUid = if (messageId != null) pinnedByUid else null
                    )
                }
            )
        )
    }

    fun createGroup(
        name: String,
        kind: String,
        description: String,
        category: String,
        photoUrl: String?,
        accentColor: String,
        memberIds: List<String>,
        isPublic: Boolean
    ): GroupDoc? {
        val st = _state.value ?: return null
        val now = System.currentTimeMillis()
        val id = "${if (kind == "community") "comm" else "grp"}_g_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val grp = GroupDoc(
            id = id,
            name = name.trim().ifBlank { "Guest Room" }.take(BlueprintLimits.GROUP_NAME_MAX),
            kind = kind,
            description = description.take(BlueprintLimits.GROUP_DESC_MAX),
            category = category.ifBlank { if (kind == "community") "Community" else "Team" },
            photoUrl = photoUrl,
            accentColor = accentColor.ifBlank { "#10B981" },
            ownerId = st.me.uid,
            adminIds = listOf(st.me.uid),
            memberIds = (listOf(st.me.uid) + memberIds).distinct(),
            isPublic = if (kind == "community") isPublic else false,
            lastMessagePreview = if (kind == "community") "Community launched" else "Group created",
            groupKey = crypto.generateGroupSymmetricKeyBase64(),
            createdAtMs = now,
            updatedAtMs = now
        )
        persist(st.copy(groups = listOf(grp) + st.groups))
        return grp
    }

    fun sendGroupMessage(
        groupId: String,
        text: String,
        replyTo: ReplyQuote? = null,
        forwardedFrom: String? = null
    ) {
        val st = _state.value ?: return
        val now = System.currentTimeMillis()
        val msg = DecryptedGroupMessage(
            id = "gmsg_g_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            groupId = groupId,
            senderId = st.me.uid,
            senderName = st.me.displayName,
            senderAvatarUrl = st.me.avatarUrl,
            senderBadge = st.me.verifiedBadge,
            text = text.trim(),
            replyTo = replyTo,
            forwardedFrom = forwardedFrom,
            encrypted = true,
            createdAtMs = now
        )
        val preview = E2eeCryptoManager.formatMessagePreviewText(text).take(80)
        persist(
            st.copy(
                groups = st.groups.map {
                    if (it.id == groupId) it.copy(lastMessagePreview = preview, updatedAtMs = now) else it
                },
                groupMessages = st.groupMessages + msg
            )
        )
    }

    fun upsertGroupAttachmentMessage(msg: DecryptedGroupMessage) {
        val st = _state.value ?: return
        val idx = st.groupMessages.indexOfFirst { it.id == msg.id }
        val nextMsgs = if (idx >= 0) {
            st.groupMessages.toMutableList().also { it[idx] = msg }
        } else {
            st.groupMessages + msg
        }
        persist(st.copy(groupMessages = nextMsgs))
    }

    fun editGroupMessage(messageId: String, nextText: String) {
        val st = _state.value ?: return
        val now = System.currentTimeMillis()
        persist(
            st.copy(
                groupMessages = st.groupMessages.map {
                    if (it.id == messageId) it.copy(text = nextText, editedAtMs = now) else it
                }
            )
        )
    }

    fun deleteGroupMessage(messageId: String) {
        val st = _state.value ?: return
        persist(st.copy(groupMessages = st.groupMessages.filterNot { it.id == messageId }))
    }

    fun toggleGroupReaction(messageId: String, uid: String, emoji: String) {
        val st = _state.value ?: return
        persist(
            st.copy(
                groupMessages = st.groupMessages.map { msg ->
                    if (msg.id != messageId) msg else {
                        val next = msg.reactions.toMutableMap()
                        if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
                        msg.copy(reactions = next)
                    }
                }
            )
        )
    }

    fun toggleGroupPin(groupId: String, messageId: String?, preview: String?, pinnedByUid: String?) {
        val st = _state.value ?: return
        persist(
            st.copy(
                groups = st.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        pinnedMessageId = messageId,
                        pinnedPreview = if (messageId != null) preview else null,
                        pinnedByUid = if (messageId != null) pinnedByUid else null
                    )
                }
            )
        )
    }

    fun updateGroup(groupId: String, updater: (GroupDoc) -> GroupDoc) {
        val st = _state.value ?: return
        persist(st.copy(groups = st.groups.map { if (it.id == groupId) updater(it) else it }))
    }

    fun createStatus(text: String, bgColor: String): StatusUpdateDoc? {
        val st = _state.value ?: return null
        val now = System.currentTimeMillis()
        val item = StatusUpdateDoc(
            id = "st_g_$now",
            authorId = st.me.uid,
            authorName = st.me.displayName,
            authorAvatarUrl = st.me.avatarUrl,
            authorBadge = st.me.verifiedBadge,
            text = text.trim().take(280),
            bgColor = bgColor,
            isPublic = true,
            expiresAtMs = now + 24L * 60L * 60L * 1000L,
            createdAtMs = now
        )
        persist(st.copy(statuses = listOf(item) + st.statuses))
        return item
    }

    fun deleteStatus(statusId: String) {
        val st = _state.value ?: return
        persist(st.copy(statuses = st.statuses.filterNot { it.id == statusId }))
    }

    private fun persist(state: GuestSessionState) {
        _state.value = state
        scope.launch {
            runCatching {
                val json = serialize(state).toString()
                storeFile.writeText(json, Charsets.UTF_8)
            }.onFailure {
                Log.w(TAG, "Failed saving guest state", it)
            }
        }
    }

    private fun loadFromDisk() {
        if (!storeFile.exists()) return
        runCatching {
            val raw = storeFile.readText(Charsets.UTF_8)
            val obj = JSONObject(raw)
            val parsed = deserialize(obj)
            if (parsed != null) {
                val exp = parsed.me.guestExpiresAtMs ?: 0L
                if (exp > System.currentTimeMillis()) {
                    _state.value = parsed
                } else {
                    storeFile.delete()
                }
            }
        }.onFailure {
            Log.w(TAG, "Unable to restore guest state: ${it.message}")
        }
    }

    private fun serialize(st: GuestSessionState): JSONObject = JSONObject().apply {
        put("me", userToJson(st.me))
        put("users", JSONArray().apply { st.users.forEach { put(userToJson(it)) } })
        put("conversations", JSONArray().apply { st.conversations.forEach { put(convToJson(it)) } })
        put("directMessages", JSONArray().apply { st.directMessages.forEach { put(dmToJson(it)) } })
        put("groups", JSONArray().apply { st.groups.forEach { put(groupToJson(it)) } })
        put("groupMessages", JSONArray().apply { st.groupMessages.forEach { put(gmToJson(it)) } })
        put("statuses", JSONArray().apply { st.statuses.forEach { put(statusToJson(it)) } })
    }

    private fun deserialize(obj: JSONObject): GuestSessionState? {
        val meObj = obj.optJSONObject("me") ?: return null
        val me = jsonToUser(meObj) ?: return null
        val usersArr = obj.optJSONArray("users") ?: JSONArray()
        val users = (0 until usersArr.length()).mapNotNull { jsonToUser(usersArr.optJSONObject(it)) }
        val convArr = obj.optJSONArray("conversations") ?: JSONArray()
        val convs = (0 until convArr.length()).mapNotNull { jsonToConv(convArr.optJSONObject(it)) }
        val dmArr = obj.optJSONArray("directMessages") ?: JSONArray()
        val dms = (0 until dmArr.length()).mapNotNull { jsonToDm(dmArr.optJSONObject(it)) }
        val grpArr = obj.optJSONArray("groups") ?: JSONArray()
        val grps = (0 until grpArr.length()).mapNotNull { jsonToGroup(grpArr.optJSONObject(it)) }
        val gmArr = obj.optJSONArray("groupMessages") ?: JSONArray()
        val gms = (0 until gmArr.length()).mapNotNull { jsonToGm(gmArr.optJSONObject(it)) }
        val stArr = obj.optJSONArray("statuses") ?: JSONArray()
        val statuses = (0 until stArr.length()).mapNotNull { jsonToStatus(stArr.optJSONObject(it)) }
        return GuestSessionState(me, users, convs, dms, grps, gms, statuses)
    }

    private fun userToJson(u: UserPublicProfile): JSONObject = JSONObject().apply {
        put("uid", u.uid)
        put("displayName", u.displayName)
        put("handle", u.handle)
        put("accountType", u.accountType.wireValue)
        put("role", u.role)
        put("company", u.company)
        put("industry", u.industry)
        put("skills", JSONArray(u.skills))
        put("website", u.website)
        put("openToCollab", u.openToCollab)
        put("location", u.location)
        put("bio", u.bio)
        put("availability", u.availability.wireValue)
        put("avatarUrl", u.avatarUrl ?: "")
        put("accentColor", u.accentColor)
        put("verifiedBadge", u.verifiedBadge.wireValue)
        put("isGuest", u.isGuest)
        put("guestExpiresAtMs", u.guestExpiresAtMs ?: 0L)
        put("publicKeyJwk", E2eeCryptoManager.publicJwkToJson(u.publicKeyJwk))
        put("createdAtMs", u.createdAtMs)
        put("updatedAtMs", u.updatedAtMs)
    }

    private fun jsonToUser(obj: JSONObject?): UserPublicProfile? {
        obj ?: return null
        val uid = obj.optString("uid")
        if (uid.isBlank()) return null
        val skillsArr = obj.optJSONArray("skills") ?: JSONArray()
        val skills = (0 until skillsArr.length()).mapNotNull { skillsArr.optString(it).takeIf { s -> s.isNotBlank() } }
        val pubJwk = obj.optJSONObject("publicKeyJwk")?.let { E2eeCryptoManager.jsonToPublicJwk(it) } ?: PublicKeyJwk()
        return UserPublicProfile(
            uid = uid,
            displayName = obj.optString("displayName"),
            handle = obj.optString("handle"),
            accountType = AccountType.fromWire(obj.optString("accountType")),
            role = obj.optString("role"),
            company = obj.optString("company"),
            industry = obj.optString("industry"),
            skills = skills,
            website = obj.optString("website"),
            openToCollab = obj.optBoolean("openToCollab"),
            location = obj.optString("location"),
            bio = obj.optString("bio"),
            availability = AvailabilityStatus.fromWire(obj.optString("availability")),
            avatarUrl = obj.optString("avatarUrl").takeIf { it.isNotBlank() },
            accentColor = obj.optString("accentColor", "#10B981"),
            verifiedBadge = BadgeTier.fromWire(obj.optString("verifiedBadge")),
            isGuest = obj.optBoolean("isGuest"),
            guestExpiresAtMs = obj.optLong("guestExpiresAtMs").takeIf { it > 0L },
            publicKeyJwk = pubJwk,
            createdAtMs = obj.optLong("createdAtMs"),
            updatedAtMs = obj.optLong("updatedAtMs")
        )
    }

    private fun convToJson(c: ConversationDoc): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("participantA", c.participantA)
        put("participantB", c.participantB)
        put("participants", JSONArray(c.participants))
        put("lastMessagePreview", c.lastMessagePreview)
        put("requestStatus", c.requestStatus ?: "")
        put("requesterId", c.requesterId ?: "")
        put("recipientId", c.recipientId ?: "")
        put("messageCount", c.messageCount)
        put("pinnedMessageId", c.pinnedMessageId ?: "")
        put("pinnedPreview", c.pinnedPreview ?: "")
        put("pinnedByUid", c.pinnedByUid ?: "")
        put("createdAtMs", c.createdAtMs)
        put("updatedAtMs", c.updatedAtMs)
    }

    private fun jsonToConv(obj: JSONObject?): ConversationDoc? {
        obj ?: return null
        val id = obj.optString("id").ifBlank { return null }
        val pArr = obj.optJSONArray("participants") ?: JSONArray()
        val parts = (0 until pArr.length()).mapNotNull { pArr.optString(it).takeIf { s -> s.isNotBlank() } }
        return ConversationDoc(
            id = id,
            participantA = obj.optString("participantA"),
            participantB = obj.optString("participantB"),
            participants = parts,
            lastMessagePreview = obj.optString("lastMessagePreview"),
            requestStatus = obj.optString("requestStatus").takeIf { it.isNotBlank() },
            requesterId = obj.optString("requesterId").takeIf { it.isNotBlank() },
            recipientId = obj.optString("recipientId").takeIf { it.isNotBlank() },
            messageCount = obj.optInt("messageCount"),
            pinnedMessageId = obj.optString("pinnedMessageId").takeIf { it.isNotBlank() },
            pinnedPreview = obj.optString("pinnedPreview").takeIf { it.isNotBlank() },
            pinnedByUid = obj.optString("pinnedByUid").takeIf { it.isNotBlank() },
            createdAtMs = obj.optLong("createdAtMs"),
            updatedAtMs = obj.optLong("updatedAtMs")
        )
    }

    private fun dmToJson(m: DecryptedMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("conversationId", m.conversationId)
        put("senderId", m.senderId)
        put("recipientId", m.recipientId)
        put("text", m.text)
        put("reactions", JSONObject(m.reactions))
        put("editedAtMs", m.editedAtMs ?: 0L)
        put("forwardedFrom", m.forwardedFrom ?: "")
        put("createdAtMs", m.createdAtMs)
        m.replyTo?.let { r ->
            put("replyTo", JSONObject().apply {
                put("id", r.id)
                put("senderName", r.senderName)
                put("snippet", r.snippet)
            })
        }
        m.attachment?.let { a ->
            put("attachment", JSONObject().apply {
                put("id", a.id)
                put("fileName", a.fileName)
                put("mimeType", a.mimeType)
                put("totalBytes", a.totalBytes)
                put("status", a.status)
                put("fileUrl", a.fileUrl ?: "")
                put("localTempPath", a.localTempPath ?: "")
            })
        }
    }

    private fun jsonToDm(obj: JSONObject?): DecryptedMessage? {
        obj ?: return null
        val id = obj.optString("id").ifBlank { return null }
        val rObj = obj.optJSONObject("replyTo")
        val reply = if (rObj != null && rObj.optString("id").isNotBlank()) {
            ReplyQuote(rObj.optString("id"), rObj.optString("senderName"), rObj.optString("snippet"))
        } else null
        val reactObj = obj.optJSONObject("reactions")
        val reactions = buildMap {
            reactObj?.keys()?.forEach { k -> put(k, reactObj.optString(k)) }
        }
        val attObj = obj.optJSONObject("attachment")
        val att = if (attObj != null && attObj.optString("id").isNotBlank()) {
            AttachmentMeta(
                id = attObj.optString("id"),
                fileName = attObj.optString("fileName"),
                mimeType = attObj.optString("mimeType"),
                totalBytes = attObj.optLong("totalBytes"),
                bytesTransferred = attObj.optLong("totalBytes"),
                progress = 100,
                status = attObj.optString("status", "complete"),
                fileUrl = attObj.optString("fileUrl").takeIf { it.isNotBlank() },
                localTempPath = attObj.optString("localTempPath").takeIf { it.isNotBlank() }
            )
        } else null
        return DecryptedMessage(
            id = id,
            conversationId = obj.optString("conversationId"),
            senderId = obj.optString("senderId"),
            recipientId = obj.optString("recipientId"),
            text = obj.optString("text"),
            replyTo = reply,
            reactions = reactions,
            editedAtMs = obj.optLong("editedAtMs").takeIf { it > 0L },
            forwardedFrom = obj.optString("forwardedFrom").takeIf { it.isNotBlank() },
            encrypted = true,
            createdAtMs = obj.optLong("createdAtMs"),
            attachment = att
        )
    }

    private fun groupToJson(g: GroupDoc): JSONObject = JSONObject().apply {
        put("id", g.id)
        put("name", g.name)
        put("kind", g.kind)
        put("description", g.description)
        put("category", g.category)
        put("photoUrl", g.photoUrl ?: "")
        put("accentColor", g.accentColor)
        put("ownerId", g.ownerId)
        put("adminIds", JSONArray(g.adminIds))
        put("memberIds", JSONArray(g.memberIds))
        put("isPublic", g.isPublic)
        put("lastMessagePreview", g.lastMessagePreview)
        put("groupKey", g.groupKey)
        put("pinnedMessageId", g.pinnedMessageId ?: "")
        put("pinnedPreview", g.pinnedPreview ?: "")
        put("createdAtMs", g.createdAtMs)
        put("updatedAtMs", g.updatedAtMs)
    }

    private fun jsonToGroup(obj: JSONObject?): GroupDoc? {
        obj ?: return null
        val id = obj.optString("id").ifBlank { return null }
        fun arr(key: String) = (obj.optJSONArray(key) ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
        }
        return GroupDoc(
            id = id,
            name = obj.optString("name"),
            kind = obj.optString("kind", "group"),
            description = obj.optString("description"),
            category = obj.optString("category"),
            photoUrl = obj.optString("photoUrl").takeIf { it.isNotBlank() },
            accentColor = obj.optString("accentColor", "#10B981"),
            ownerId = obj.optString("ownerId"),
            adminIds = arr("adminIds"),
            memberIds = arr("memberIds"),
            isPublic = obj.optBoolean("isPublic"),
            lastMessagePreview = obj.optString("lastMessagePreview"),
            groupKey = obj.optString("groupKey"),
            pinnedMessageId = obj.optString("pinnedMessageId").takeIf { it.isNotBlank() },
            pinnedPreview = obj.optString("pinnedPreview").takeIf { it.isNotBlank() },
            createdAtMs = obj.optLong("createdAtMs"),
            updatedAtMs = obj.optLong("updatedAtMs")
        )
    }

    private fun gmToJson(m: DecryptedGroupMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("groupId", m.groupId)
        put("senderId", m.senderId)
        put("senderName", m.senderName)
        put("senderAvatarUrl", m.senderAvatarUrl ?: "")
        put("senderBadge", m.senderBadge.wireValue)
        put("text", m.text)
        put("reactions", JSONObject(m.reactions))
        put("editedAtMs", m.editedAtMs ?: 0L)
        put("forwardedFrom", m.forwardedFrom ?: "")
        put("createdAtMs", m.createdAtMs)
    }

    private fun jsonToGm(obj: JSONObject?): DecryptedGroupMessage? {
        obj ?: return null
        val id = obj.optString("id").ifBlank { return null }
        val reactObj = obj.optJSONObject("reactions")
        val reactions = buildMap {
            reactObj?.keys()?.forEach { k -> put(k, reactObj.optString(k)) }
        }
        return DecryptedGroupMessage(
            id = id,
            groupId = obj.optString("groupId"),
            senderId = obj.optString("senderId"),
            senderName = obj.optString("senderName"),
            senderAvatarUrl = obj.optString("senderAvatarUrl").takeIf { it.isNotBlank() },
            senderBadge = BadgeTier.fromWire(obj.optString("senderBadge")),
            text = obj.optString("text"),
            reactions = reactions,
            editedAtMs = obj.optLong("editedAtMs").takeIf { it > 0L },
            forwardedFrom = obj.optString("forwardedFrom").takeIf { it.isNotBlank() },
            encrypted = true,
            createdAtMs = obj.optLong("createdAtMs")
        )
    }

    private fun statusToJson(s: StatusUpdateDoc): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("authorId", s.authorId)
        put("authorName", s.authorName)
        put("authorAvatarUrl", s.authorAvatarUrl ?: "")
        put("authorBadge", s.authorBadge.wireValue)
        put("text", s.text)
        put("bgColor", s.bgColor)
        put("isPublic", s.isPublic)
        put("expiresAtMs", s.expiresAtMs)
        put("createdAtMs", s.createdAtMs)
    }

    private fun jsonToStatus(obj: JSONObject?): StatusUpdateDoc? {
        obj ?: return null
        val id = obj.optString("id").ifBlank { return null }
        return StatusUpdateDoc(
            id = id,
            authorId = obj.optString("authorId"),
            authorName = obj.optString("authorName"),
            authorAvatarUrl = obj.optString("authorAvatarUrl").takeIf { it.isNotBlank() },
            authorBadge = BadgeTier.fromWire(obj.optString("authorBadge")),
            text = obj.optString("text"),
            bgColor = obj.optString("bgColor", "#1DAB61"),
            isPublic = obj.optBoolean("isPublic", true),
            expiresAtMs = obj.optLong("expiresAtMs"),
            createdAtMs = obj.optLong("createdAtMs")
        )
    }

    companion object {
        private const val TAG = "GuestSessionStore"
        const val CONCIERGE_UID = "guest_bot_concierge"
        const val SANDBOX_GROUP_ID = "comm_g_sandbox"
    }
}
