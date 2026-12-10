package com.example.data

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.crypto.E2eeCryptoManager
import com.example.realtime.PushDispatchRequest
import com.example.realtime.RelayUploadClient
import com.example.realtime.RelayWebSocketClient
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.PrivateKey
import java.util.UUID
import javax.crypto.SecretKey

class AirHubMessagingRepository(
    context: Context,
    private val crypto: E2eeCryptoManager
) {
    private val appContext = context.applicationContext
    val db: FirebaseFirestore get() = FirebaseProvider.db(appContext)

    fun observeConversations(myUid: String): Flow<List<ConversationDoc>> =
        db.collection("conversations")
            .whereArrayContains("participants", myUid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { snapshotToConversation(it) } }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, "conversations")
                emit(emptyList())
            }

    /**
     * Mandatory split dual query matching `firestore.rules` allow list:
     * `senderId == auth.uid` OR `recipientId == auth.uid`.
     */
    fun observeConversationMessages(
        myUid: String,
        peer: UserPublicProfile,
        myPrivateKey: PrivateKey?,
        myPublicKeyX: String?
    ): Flow<List<DecryptedMessage>> = flow {
        val convId = FirebaseProvider.makeConversationId(myUid, peer.uid)
        val col = db.collection("conversations").document(convId).collection("messages")
        val fSent = col.whereEqualTo("senderId", myUid).snapshots()
        val fRecv = col.whereEqualTo("recipientId", myUid).snapshots()

        emitAll(
            combine(fSent, fRecv) { sSent, sRecv ->
                val byId = LinkedHashMap<String, DocumentSnapshot>()
                for (d in sSent.documents + sRecv.documents) {
                    byId[d.id] = d
                }
                val myKeys = crypto.loadAllLocalIdentityKeys(myUid)
                val peerKeys = crypto.dedupePublicKeys(listOf(peer.publicKeyJwk) + peer.publicKeyHistory)

                byId.values.map { doc ->
                    decryptDirectMessageDoc(
                        doc = doc,
                        convId = convId,
                        myUid = myUid,
                        myPrivateKey = myPrivateKey,
                        myPublicKeyX = myPublicKeyX,
                        myKeys = myKeys.map { it.x to it.privateKey },
                        peerKeys = peerKeys
                    )
                }.sortedBy { it.createdAtMs }
            }.catch { err ->
                handleFirestoreError(err, OperationType.LIST, "conversations/$convId/messages")
                emit(emptyList())
            }
        )
    }

    fun observeGroups(myUid: String): Flow<List<GroupDoc>> =
        db.collection("groups")
            .whereArrayContains("memberIds", myUid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { snapshotToGroup(it) } }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, "groups")
                emit(emptyList())
            }

    fun observePublicCommunities(): Flow<List<GroupDoc>> =
        db.collection("groups")
            .whereEqualTo("isPublic", true)
            .limit(80)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { snapshotToGroup(it) } }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, "groups")
                emit(emptyList())
            }

    fun observeGroupMessages(group: GroupDoc): Flow<List<DecryptedGroupMessage>> =
        db.collection("groups").document(group.id).collection("messages")
            .snapshots()
            .map { snap ->
                val key = runCatching { crypto.importGroupSymmetricAesKey(group.groupKey) }.getOrNull()
                snap.documents.map { doc -> decryptGroupMessageDoc(doc, group.id, key) }
                    .sortedBy { it.createdAtMs }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, "groups/${group.id}/messages")
                emit(emptyList())
            }

    fun observeCalls(myUid: String): Flow<List<CallSessionDoc>> = flow {
        val q1 = db.collection("calls").whereEqualTo("callerId", myUid).snapshots()
        val q2 = db.collection("calls").whereEqualTo("calleeId", myUid).snapshots()
        val q3 = db.collection("calls").whereArrayContains("participantIds", myUid).snapshots()
        emitAll(
            combine(q1, q2, q3) { s1, s2, s3 ->
                val byId = LinkedHashMap<String, CallSessionDoc>()
                for (doc in s1.documents + s2.documents + s3.documents) {
                    snapshotToCallSession(doc)?.let { byId[it.id] = it }
                }
                byId.values.sortedByDescending { maxOf(it.updatedAtMs, it.createdAtMs) }
            }.catch { err ->
                handleFirestoreError(err, OperationType.LIST, "calls")
                emit(emptyList())
            }
        )
    }

    fun computeConversationTrust(
        myUid: String,
        myIsGuest: Boolean,
        peer: UserPublicProfile,
        conv: ConversationDoc?
    ): ConversationTrustState {
        val peerHasBadge = peer.verifiedBadge != BadgeTier.NONE
        val status = conv?.requestStatus
        val messageCount = conv?.messageCount ?: 0

        if (myIsGuest && peerHasBadge && status != "accepted") {
            return ConversationTrustState(true, false, status == "pending", false, false, false, true, true)
        }
        if (conv != null && status == null) {
            return ConversationTrustState(false, false, false, false, true, true, false, peerHasBadge)
        }
        if (conv != null && (status == "accepted" || messageCount >= 2)) {
            return ConversationTrustState(false, false, false, false, true, true, false, peerHasBadge)
        }
        if (status == "declined") {
            return ConversationTrustState(true, false, conv.requesterId == myUid, true, false, false, true, peerHasBadge)
        }
        val isPendingIncoming = conv != null && status == "pending" && conv.recipientId == myUid
        val isPendingOutgoing = conv != null && status == "pending" && conv.requesterId == myUid
        val recipientAccepted = status == "accepted"
        val isRecipientSelf = conv?.recipientId == myUid
        val canSend = when {
            myIsGuest && !recipientAccepted -> false
            peerHasBadge && !recipientAccepted && !isRecipientSelf && messageCount < 2 -> false
            else -> true
        }
        val canCall = conv != null && (recipientAccepted || messageCount >= 2)
        return ConversationTrustState(true, isPendingIncoming, isPendingOutgoing, false, canSend, canCall, !canSend, peerHasBadge)
    }

    suspend fun sendConversationRequest(myProfile: UserPublicProfile, peer: UserPublicProfile): ConversationDoc {
        val convId = FirebaseProvider.makeConversationId(myProfile.uid, peer.uid)
        val sorted = listOf(myProfile.uid, peer.uid).sorted()
        val preview = "${myProfile.displayName.substringBefore(' ')} sent a message request".take(BlueprintLimits.LAST_PREVIEW_MAX)
        val convRef = db.collection("conversations").document(convId)
        val snap = convRef.get().await()
        if (!snap.exists()) {
            convRef.set(
                mapOf(
                    "id" to convId,
                    "participantA" to sorted[0],
                    "participantB" to sorted[1],
                    "participants" to sorted,
                    "lastMessagePreview" to preview,
                    "requestStatus" to "pending",
                    "requesterId" to myProfile.uid,
                    "recipientId" to peer.uid,
                    "messageCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (snap.getString("requestStatus") == "declined" && snap.getString("requesterId") == myProfile.uid) {
            convRef.update(
                mapOf(
                    "requestStatus" to "pending",
                    "lastMessagePreview" to preview,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        RelayUploadClient.dispatchBackgroundPush(
            PushDispatchRequest(
                kind = "message",
                eventType = "msg:new",
                eventId = "req_${convId}_${System.currentTimeMillis()}",
                conversationId = convId,
                recipientUids = listOf(peer.uid),
                senderDisplayName = "${myProfile.displayName} (Message Request)"
            )
        )
        return snapshotToConversation(convRef.get().await()) ?: ConversationDoc(
            id = convId, participantA = sorted[0], participantB = sorted[1], participants = sorted,
            lastMessagePreview = preview, requestStatus = "pending", requesterId = myProfile.uid, recipientId = peer.uid
        )
    }

    suspend fun respondToConversationRequest(myUid: String, peerUid: String, decision: String) {
        val convId = FirebaseProvider.makeConversationId(myUid, peerUid)
        val update = hashMapOf<String, Any>(
            "requestStatus" to decision,
            "lastMessagePreview" to if (decision == "accepted") "Request accepted · Start chatting" else "Message request declined",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (decision == "accepted") update["acceptedAtMs"] = System.currentTimeMillis()
        db.collection("conversations").document(convId).update(update).await()
    }

    suspend fun ensureConversationDoc(myUid: String, peerUid: String, lastPreview: String) {
        val convId = FirebaseProvider.makeConversationId(myUid, peerUid)
        val sorted = listOf(myUid, peerUid).sorted()
        val ref = db.collection("conversations").document(convId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "id" to convId,
                    "participantA" to sorted[0],
                    "participantB" to sorted[1],
                    "participants" to sorted,
                    "lastMessagePreview" to lastPreview.take(BlueprintLimits.LAST_PREVIEW_MAX),
                    "requestStatus" to "accepted",
                    "requesterId" to myUid,
                    "recipientId" to peerUid,
                    "messageCount" to 1,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val prevCount = (snap.get("messageCount") as? Number)?.toInt() ?: 0
            val nextCount = prevCount + 1
            val currentStatus = snap.getString("requestStatus")
            val update = hashMapOf<String, Any>(
                "lastMessagePreview" to lastPreview.take(BlueprintLimits.LAST_PREVIEW_MAX),
                "messageCount" to nextCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (currentStatus == "pending" && nextCount >= 2) {
                update["requestStatus"] = "accepted"
                update["acceptedAtMs"] = System.currentTimeMillis()
            }
            ref.update(update).await()
        }
    }

    suspend fun sendEncryptedTextMessage(
        myUid: String,
        myDisplayName: String,
        myPublicKeyX: String?,
        peer: UserPublicProfile,
        myPrivateKey: PrivateKey,
        text: String,
        replyTo: ReplyQuote? = null,
        forwardedFrom: String? = null
    ) {
        val convId = FirebaseProvider.makeConversationId(myUid, peer.uid)
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val myTag = myPublicKeyX ?: "active"
        val aesKey = crypto.deriveConversationAesKey(myPrivateKey, peer.publicKeyJwk, "$convId:$myTag:${peer.publicKeyJwk.x}")
        val envelope = E2eeCryptoManager.encodeEncryptedEnvelope(text.trim(), replyTo)
        val enc = crypto.encryptText(aesKey, envelope)
        val preview = E2eeCryptoManager.formatMessagePreviewText(text.trim()).take(BlueprintLimits.LAST_PREVIEW_MAX)
        ensureConversationDoc(myUid, peer.uid, preview)

        val payload = hashMapOf<String, Any>(
            "id" to msgId,
            "conversationId" to convId,
            "senderId" to myUid,
            "recipientId" to peer.uid,
            "ciphertext" to enc.ciphertext,
            "iv" to enc.iv,
            "e2eeVersion" to 1,
            "recipientKeyX" to peer.publicKeyJwk.x.take(128),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (!myPublicKeyX.isNullOrBlank()) payload["senderKeyX"] = myPublicKeyX.take(128)
        if (!forwardedFrom.isNullOrBlank()) payload["forwardedFrom"] = forwardedFrom.take(80)

        db.collection("conversations").document(convId).collection("messages").document(msgId).set(payload).await()
        RelayUploadClient.dispatchBackgroundPush(
            PushDispatchRequest(
                kind = "message",
                eventType = "msg:new",
                eventId = "dm_${convId}_$msgId",
                conversationId = convId,
                recipientUids = listOf(peer.uid),
                senderDisplayName = myDisplayName.ifBlank { "AirHub Contact" }
            )
        )
    }

    suspend fun sendEncryptedAttachmentWithProgress(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        myUid: String,
        myDisplayName: String,
        myPublicKeyX: String?,
        peer: UserPublicProfile,
        myPrivateKey: PrivateKey,
        caption: String,
        replyTo: ReplyQuote?,
        onProgress: (Int, Long, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val convId = FirebaseProvider.makeConversationId(myUid, peer.uid)
        val attachmentId = "att_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val cleanName = fileName.take(BlueprintLimits.ATTACHMENT_NAME_MAX).ifBlank { "attachment" }
        val cleanMime = mimeType.take(BlueprintLimits.ATTACHMENT_MIME_MAX).ifBlank { "application/octet-stream" }
        val totalBytes = bytes.size.toLong().coerceAtLeast(1L)

        val myTag = myPublicKeyX ?: "active"
        val aesKey = crypto.deriveConversationAesKey(myPrivateKey, peer.publicKeyJwk, "$convId:$myTag:${peer.publicKeyJwk.x}")
        val encCaption = crypto.encryptText(aesKey, E2eeCryptoManager.encodeEncryptedEnvelope(caption.trim(), replyTo))
        ensureConversationDoc(myUid, peer.uid, "Attachment: $cleanName")

        val msgRef = db.collection("conversations").document(convId).collection("messages").document(messageId)
        val initPayload = hashMapOf<String, Any>(
            "id" to messageId,
            "conversationId" to convId,
            "senderId" to myUid,
            "recipientId" to peer.uid,
            "ciphertext" to encCaption.ciphertext,
            "iv" to encCaption.iv,
            "e2eeVersion" to 1,
            "recipientKeyX" to peer.publicKeyJwk.x.take(128),
            "attachmentId" to attachmentId,
            "attachmentName" to cleanName,
            "attachmentMime" to cleanMime,
            "attachmentSize" to totalBytes,
            "attachmentStatus" to "uploading",
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (!myPublicKeyX.isNullOrBlank()) initPayload["senderKeyX"] = myPublicKeyX.take(128)
        msgRef.set(initPayload).await()

        try {
            val relayReady = RelayUploadClient.initAttachmentUpload(
                attachmentId = attachmentId,
                messageId = messageId,
                conversationId = convId,
                senderId = myUid,
                recipientId = peer.uid,
                fileName = cleanName,
                mimeType = cleanMime,
                totalBytes = totalBytes
            )
            val (encBytes, attIv) = crypto.encryptBytes(aesKey, bytes)
            val chunkSize = 480_000
            val totalChunks = ((encBytes.size + chunkSize - 1) / chunkSize).coerceAtLeast(1)
            val startedAt = System.currentTimeMillis()
            var relayOk = relayReady

            for (idx in 0 until totalChunks) {
                val start = idx * chunkSize
                val end = minOf(encBytes.size, start + chunkSize)
                val slice = encBytes.copyOfRange(start, end)
                if (relayOk) {
                    relayOk = RelayUploadClient.uploadAttachmentChunkBinary(attachmentId, idx, slice)
                }
                val b64Chunk = Base64.encodeToString(slice, Base64.NO_WRAP)
                if (b64Chunk.length <= 700_000 && idx <= 200) {
                    msgRef.collection("chunks").document("chk_${idx.toString().padStart(4, '0')}")
                        .set(mapOf("index" to idx, "data" to b64Chunk))
                        .await()
                }
                val transferred = ((idx + 1).toLong() * totalBytes / totalChunks).coerceAtMost(totalBytes)
                val elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.1)
                val bps = (transferred / elapsedSec).toLong()
                val pct = (((idx + 1) * 95) / totalChunks).coerceIn(5, 95)
                onProgress(pct, transferred, bps)
            }

            val relayUrl = if (relayOk) RelayUploadClient.completeAttachmentUpload(attachmentId) else null
            val finishUpdate = hashMapOf<String, Any>(
                "attachmentStatus" to "complete",
                "attachmentIv" to attIv
            )
            if (!relayUrl.isNullOrBlank()) finishUpdate["attachmentUrl"] = relayUrl
            msgRef.update(finishUpdate).await()
            onProgress(100, totalBytes, totalBytes)

            RelayUploadClient.dispatchBackgroundPush(
                PushDispatchRequest(
                    kind = "message",
                    eventType = "msg:new",
                    eventId = "att_${convId}_$messageId",
                    conversationId = convId,
                    recipientUids = listOf(peer.uid),
                    senderDisplayName = myDisplayName.ifBlank { "AirHub Contact" }
                )
            )
        } catch (e: Exception) {
            RelayUploadClient.failAttachmentUpload(attachmentId, e.message ?: "Upload failed")
            runCatching {
                val chunks = msgRef.collection("chunks").get().await()
                chunks.documents.forEach { it.reference.delete().await() }
                msgRef.delete().await()
            }
            throw e
        }
    }

    suspend fun downloadAndDecryptAttachment(
        myUid: String,
        message: DecryptedMessage,
        peer: UserPublicProfile,
        myPrivateKey: PrivateKey?
    ): File? = withContext(Dispatchers.IO) {
        val att = message.attachment ?: return@withContext null
        val safeName = att.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outDir = File(appContext.cacheDir, "airhub_attachments").apply { mkdirs() }
        val outFile = File(outDir, "${message.id}_$safeName")
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile

        var encBytes: ByteArray? = null
        val chunksSnap = db.collection("conversations").document(message.conversationId)
            .collection("messages").document(message.id)
            .collection("chunks").get().await()
        if (!chunksSnap.isEmpty) {
            val sb = StringBuilder()
            chunksSnap.documents.sortedBy { (it.get("index") as? Number)?.toInt() ?: 0 }
                .forEach { sb.append(it.getString("data").orEmpty()) }
            encBytes = Base64.decode(sb.toString(), Base64.DEFAULT)
        } else if (!att.fileUrl.isNullOrBlank()) {
            encBytes = RelayUploadClient.downloadBytesFromRelay(att.fileUrl)
        }
        val bytesToDecrypt = encBytes ?: return@withContext null
        val iv = att.attachmentIv ?: return@withContext null

        val key = message.decryptionAesKey ?: run {
            val priv = myPrivateKey ?: return@withContext null
            crypto.deriveConversationAesKey(priv, peer.publicKeyJwk, "${message.conversationId}:fallback:${peer.publicKeyJwk.x}")
        }
        val plain = crypto.decryptBytes(key, bytesToDecrypt, iv)
        outFile.writeBytes(plain)
        outFile
    }

    suspend fun downloadAndDecryptGroupAttachment(
        group: GroupDoc,
        message: DecryptedGroupMessage
    ): File? = withContext(Dispatchers.IO) {
        val att = message.attachment ?: return@withContext null
        val safeName = att.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val outDir = File(appContext.cacheDir, "airhub_attachments").apply { mkdirs() }
        val outFile = File(outDir, "${message.id}_$safeName")
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile

        var encBytes: ByteArray? = null
        val chunksSnap = db.collection("groups").document(group.id)
            .collection("messages").document(message.id)
            .collection("chunks").get().await()
        if (!chunksSnap.isEmpty) {
            val sb = StringBuilder()
            chunksSnap.documents.sortedBy { (it.get("index") as? Number)?.toInt() ?: 0 }
                .forEach { sb.append(it.getString("data").orEmpty()) }
            encBytes = Base64.decode(sb.toString(), Base64.DEFAULT)
        } else if (!att.fileUrl.isNullOrBlank()) {
            encBytes = RelayUploadClient.downloadBytesFromRelay(att.fileUrl)
        }
        val bytesToDecrypt = encBytes ?: return@withContext null
        val iv = att.attachmentIv ?: return@withContext null
        val key = crypto.importGroupSymmetricAesKey(group.groupKey)
        val plain = crypto.decryptBytes(key, bytesToDecrypt, iv)
        outFile.writeBytes(plain)
        outFile
    }

    suspend fun sendTypingState(myUid: String, peerUid: String, active: Boolean, activity: String = "typing") {
        val convId = FirebaseProvider.makeConversationId(myUid, peerUid)
        val isA = myUid < peerUid
        val field = if (activity == "recording") {
            if (isA) "recordingAUntil" else "recordingBUntil"
        } else {
            if (isA) "typingAUntil" else "typingBUntil"
        }
        val until = if (active) System.currentTimeMillis() + 5000L else 0L
        runCatching {
            db.collection("conversations").document(convId).update(field, until).await()
        }
        RelayWebSocketClient.sendTypingState(
            targetId = if (active) peerUid else null,
            peerId = peerUid,
            activity = if (active) activity else "idle"
        )
    }

    suspend fun editConversationMessage(
        myUid: String,
        myPublicKeyX: String?,
        peer: UserPublicProfile,
        myPrivateKey: PrivateKey,
        messageId: String,
        newText: String,
        replyTo: ReplyQuote?
    ) {
        val convId = FirebaseProvider.makeConversationId(myUid, peer.uid)
        val aesKey = crypto.deriveConversationAesKey(myPrivateKey, peer.publicKeyJwk, "$convId:${myPublicKeyX ?: "active"}:${peer.publicKeyJwk.x}")
        val enc = crypto.encryptText(aesKey, E2eeCryptoManager.encodeEncryptedEnvelope(newText.trim(), replyTo))
        db.collection("conversations").document(convId).collection("messages").document(messageId)
            .update(mapOf("ciphertext" to enc.ciphertext, "iv" to enc.iv, "editedAtMs" to System.currentTimeMillis()))
            .await()
    }

    suspend fun deleteConversationMessages(conversationId: String, messageIds: List<String>, nextPreview: String?) {
        val convRef = db.collection("conversations").document(conversationId)
        for (mid in messageIds) {
            val msgRef = convRef.collection("messages").document(mid)
            runCatching {
                msgRef.collection("chunks").get().await().documents.forEach { it.reference.delete().await() }
            }
            msgRef.delete().await()
        }
        if (nextPreview != null) {
            runCatching {
                convRef.update(
                    mapOf(
                        "lastMessagePreview" to nextPreview.take(BlueprintLimits.LAST_PREVIEW_MAX).ifBlank { "Message deleted" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun toggleConversationMessageReaction(conversationId: String, messageId: String, uid: String, emoji: String, currentEmoji: String?) {
        val value: Any = if (currentEmoji == emoji) FieldValue.delete() else emoji.take(32)
        db.collection("conversations").document(conversationId).collection("messages").document(messageId)
            .update("reactions.$uid", value).await()
    }

    suspend fun toggleConversationPin(myUid: String, peerUid: String, messageId: String?, preview: String?) {
        val convId = FirebaseProvider.makeConversationId(myUid, peerUid)
        val update = hashMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (messageId != null) {
            update["pinnedMessageId"] = messageId
            update["pinnedPreview"] = preview?.take(140).orEmpty()
            update["pinnedByUid"] = myUid
        } else {
            update["pinnedMessageId"] = FieldValue.delete()
            update["pinnedPreview"] = FieldValue.delete()
            update["pinnedByUid"] = FieldValue.delete()
        }
        db.collection("conversations").document(convId).update(update).await()
    }

    // ==================== GROUPS & COMMUNITIES ====================

    suspend fun createGroup(
        owner: UserPublicProfile,
        name: String,
        kind: String,
        description: String,
        category: String,
        photoUrl: String?,
        accentColor: String,
        memberIds: List<String>,
        isPublic: Boolean
    ): GroupDoc {
        val groupId = "${if (kind == "community") "comm" else "grp"}_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val key = crypto.generateGroupSymmetricKeyBase64()
        val members = (listOf(owner.uid) + memberIds).distinct().take(120)
        val preview = if (kind == "community") "Community launched" else "Group created"
        val payload = hashMapOf<String, Any>(
            "id" to groupId,
            "name" to name.trim().take(BlueprintLimits.GROUP_NAME_MAX).ifBlank { "AirHub Group" },
            "kind" to kind,
            "description" to description.trim().take(BlueprintLimits.GROUP_DESC_MAX),
            "category" to category.ifBlank { if (kind == "community") "Community" else "Team" },
            "accentColor" to if (BlueprintLimits.ACCENT_COLOR_PATTERN.matches(accentColor)) accentColor else "#10B981",
            "ownerId" to owner.uid,
            "adminIds" to listOf(owner.uid),
            "memberIds" to members,
            "isPublic" to (kind == "community" && isPublic),
            "lastMessagePreview" to preview,
            "groupKey" to key,
            "permissions" to mapOf("sendMessages" to true, "sendMedia" to true, "addMembers" to false, "pinMessages" to false),
            "slowModeSec" to 0,
            "restrictedMemberIds" to emptyList<String>(),
            "bannedIds" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!photoUrl.isNullOrBlank() && photoUrl.length <= BlueprintLimits.AVATAR_URL_MAX) {
            payload["photoUrl"] = photoUrl
        }
        db.collection("groups").document(groupId).set(payload).await()
        return GroupDoc(
            id = groupId,
            name = payload["name"] as String,
            kind = kind,
            description = payload["description"] as String,
            category = payload["category"] as String,
            photoUrl = photoUrl,
            accentColor = payload["accentColor"] as String,
            ownerId = owner.uid,
            adminIds = listOf(owner.uid),
            memberIds = members,
            isPublic = payload["isPublic"] as Boolean,
            lastMessagePreview = preview,
            groupKey = key,
            createdAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun joinPublicCommunity(groupId: String, uid: String) {
        db.collection("groups").document(groupId).update(
            mapOf("memberIds" to FieldValue.arrayUnion(uid), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun sendGroupTextMessage(
        group: GroupDoc,
        sender: UserPublicProfile,
        text: String,
        replyTo: ReplyQuote? = null,
        forwardedFrom: String? = null
    ) {
        val key = crypto.importGroupSymmetricAesKey(group.groupKey)
        val enc = crypto.encryptText(key, E2eeCryptoManager.encodeEncryptedEnvelope(text.trim(), replyTo))
        val msgId = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val payload = hashMapOf<String, Any>(
            "id" to msgId,
            "groupId" to group.id,
            "senderId" to sender.uid,
            "senderName" to sender.displayName.take(BlueprintLimits.DISPLAY_NAME_MAX),
            "ciphertext" to enc.ciphertext,
            "iv" to enc.iv,
            "createdAt" to FieldValue.serverTimestamp()
        )
        sender.avatarUrl?.takeIf { it.isNotBlank() && it.length <= BlueprintLimits.AVATAR_URL_MAX }?.let { payload["senderAvatarUrl"] = it }
        if (sender.verifiedBadge != BadgeTier.NONE) payload["senderBadge"] = sender.verifiedBadge.wireValue
        if (!forwardedFrom.isNullOrBlank()) payload["forwardedFrom"] = forwardedFrom.take(80)

        db.collection("groups").document(group.id).collection("messages").document(msgId).set(payload).await()
        val preview = E2eeCryptoManager.formatMessagePreviewText(text.trim()).take(BlueprintLimits.LAST_PREVIEW_MAX)
        db.collection("groups").document(group.id).update(
            mapOf("lastMessagePreview" to "${sender.displayName.substringBefore(' ')}: $preview".take(BlueprintLimits.LAST_PREVIEW_MAX), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        val recips = group.memberIds.filter { it != sender.uid }
        if (recips.isNotEmpty()) {
            RelayUploadClient.dispatchBackgroundPush(
                PushDispatchRequest(
                    kind = "group-message",
                    eventType = "msg:new",
                    eventId = "grp_${group.id}_$msgId",
                    groupId = group.id,
                    groupName = group.name,
                    recipientUids = recips,
                    senderDisplayName = "${sender.displayName} · ${group.name}"
                )
            )
        }
    }

    suspend fun sendGroupAttachmentWithProgress(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        group: GroupDoc,
        sender: UserPublicProfile,
        caption: String,
        replyTo: ReplyQuote?,
        onProgress: (Int, Long, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val attachmentId = "att_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val messageId = "gmsg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val cleanName = fileName.take(BlueprintLimits.ATTACHMENT_NAME_MAX).ifBlank { "attachment" }
        val cleanMime = mimeType.take(BlueprintLimits.ATTACHMENT_MIME_MAX).ifBlank { "application/octet-stream" }
        val totalBytes = bytes.size.toLong().coerceAtLeast(1L)
        val key = crypto.importGroupSymmetricAesKey(group.groupKey)
        val encCaption = crypto.encryptText(key, E2eeCryptoManager.encodeEncryptedEnvelope(caption.trim(), replyTo))
        val msgRef = db.collection("groups").document(group.id).collection("messages").document(messageId)
        val initPayload = hashMapOf<String, Any>(
            "id" to messageId,
            "groupId" to group.id,
            "senderId" to sender.uid,
            "senderName" to sender.displayName.take(BlueprintLimits.DISPLAY_NAME_MAX),
            "ciphertext" to encCaption.ciphertext,
            "iv" to encCaption.iv,
            "attachmentId" to attachmentId,
            "attachmentName" to cleanName,
            "attachmentMime" to cleanMime,
            "attachmentSize" to totalBytes,
            "attachmentStatus" to "uploading",
            "createdAt" to FieldValue.serverTimestamp()
        )
        sender.avatarUrl?.takeIf { it.isNotBlank() && it.length <= BlueprintLimits.AVATAR_URL_MAX }?.let { initPayload["senderAvatarUrl"] = it }
        if (sender.verifiedBadge != BadgeTier.NONE) initPayload["senderBadge"] = sender.verifiedBadge.wireValue
        msgRef.set(initPayload).await()

        try {
            val recips = group.memberIds.filter { it != sender.uid }
            val relayReady = RelayUploadClient.initAttachmentUpload(
                attachmentId = attachmentId,
                messageId = messageId,
                conversationId = group.id,
                senderId = sender.uid,
                recipientIds = recips,
                fileName = cleanName,
                mimeType = cleanMime,
                totalBytes = totalBytes
            )
            val (encBytes, attIv) = crypto.encryptBytes(key, bytes)
            val chunkSize = 480_000
            val totalChunks = ((encBytes.size + chunkSize - 1) / chunkSize).coerceAtLeast(1)
            val startedAt = System.currentTimeMillis()
            var relayOk = relayReady
            for (idx in 0 until totalChunks) {
                val start = idx * chunkSize
                val end = minOf(encBytes.size, start + chunkSize)
                val slice = encBytes.copyOfRange(start, end)
                if (relayOk) relayOk = RelayUploadClient.uploadAttachmentChunkBinary(attachmentId, idx, slice)
                val b64Chunk = Base64.encodeToString(slice, Base64.NO_WRAP)
                if (b64Chunk.length <= 700_000 && idx <= 200) {
                    msgRef.collection("chunks").document("chk_${idx.toString().padStart(4, '0')}")
                        .set(mapOf("index" to idx, "data" to b64Chunk)).await()
                }
                val transferred = ((idx + 1).toLong() * totalBytes / totalChunks).coerceAtMost(totalBytes)
                val bps = (transferred / ((System.currentTimeMillis() - startedAt) / 1000.0).coerceAtLeast(0.1)).toLong()
                onProgress(((idx + 1) * 95 / totalChunks).coerceIn(5, 95), transferred, bps)
            }
            val relayUrl = if (relayOk) RelayUploadClient.completeAttachmentUpload(attachmentId) else null
            val update = hashMapOf<String, Any>("attachmentStatus" to "complete", "attachmentIv" to attIv)
            if (!relayUrl.isNullOrBlank()) update["attachmentUrl"] = relayUrl
            msgRef.update(update).await()
            db.collection("groups").document(group.id).update(
                mapOf("lastMessagePreview" to "${sender.displayName.substringBefore(' ')}: 📎 $cleanName".take(140), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            onProgress(100, totalBytes, totalBytes)
        } catch (e: Exception) {
            RelayUploadClient.failAttachmentUpload(attachmentId, e.message ?: "Upload failed")
            runCatching {
                msgRef.collection("chunks").get().await().documents.forEach { it.reference.delete().await() }
                msgRef.delete().await()
            }
            throw e
        }
    }

    suspend fun editGroupMessage(group: GroupDoc, messageId: String, newText: String, replyTo: ReplyQuote?) {
        val key = crypto.importGroupSymmetricAesKey(group.groupKey)
        val enc = crypto.encryptText(key, E2eeCryptoManager.encodeEncryptedEnvelope(newText.trim(), replyTo))
        db.collection("groups").document(group.id).collection("messages").document(messageId)
            .update(mapOf("ciphertext" to enc.ciphertext, "iv" to enc.iv, "editedAtMs" to System.currentTimeMillis())).await()
    }

    suspend fun deleteGroupMessages(groupId: String, messageIds: List<String>, nextPreview: String?) {
        val groupRef = db.collection("groups").document(groupId)
        for (mid in messageIds) {
            val msgRef = groupRef.collection("messages").document(mid)
            runCatching { msgRef.collection("chunks").get().await().documents.forEach { it.reference.delete().await() } }
            msgRef.delete().await()
        }
        if (nextPreview != null) {
            runCatching {
                groupRef.update(mapOf("lastMessagePreview" to nextPreview.take(140).ifBlank { "Message deleted" }, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
        }
    }

    suspend fun toggleGroupMessageReaction(groupId: String, messageId: String, uid: String, emoji: String, currentEmoji: String?) {
        val value: Any = if (currentEmoji == emoji) FieldValue.delete() else emoji.take(32)
        db.collection("groups").document(groupId).collection("messages").document(messageId)
            .update("reactions.$uid", value).await()
    }

    suspend fun toggleGroupPin(groupId: String, uid: String, messageId: String?, preview: String?) {
        val update = hashMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (messageId != null) {
            update["pinnedMessageId"] = messageId
            update["pinnedPreview"] = preview?.take(140).orEmpty()
            update["pinnedByUid"] = uid
        } else {
            update["pinnedMessageId"] = FieldValue.delete()
            update["pinnedPreview"] = FieldValue.delete()
            update["pinnedByUid"] = FieldValue.delete()
        }
        db.collection("groups").document(groupId).update(update).await()
    }

    suspend fun updateGroupDetails(groupId: String, fields: Map<String, Any>) {
        val update = HashMap<String, Any>(fields)
        update["updatedAt"] = FieldValue.serverTimestamp()
        db.collection("groups").document(groupId).update(update).await()
    }

    // ==================== CALL SESSIONS ====================

    suspend fun createCallSession(
        caller: UserPublicProfile,
        calleeIds: List<String>,
        mode: String,
        relayOnly: Boolean,
        isGroupCall: Boolean = false,
        groupId: String? = null,
        groupName: String? = null
    ): CallSessionDoc {
        val cleanTargets = calleeIds.distinct().filter { it.isNotBlank() && it != caller.uid }.take(11)
        val primaryCallee = cleanTargets.firstOrNull() ?: caller.uid
        val participantIds = (listOf(caller.uid) + cleanTargets).distinct()
        val callId = "call_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val roomToken = "airhub_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = System.currentTimeMillis()
        val expiresAt = now + 45_000L

        val payload = hashMapOf<String, Any>(
            "id" to callId,
            "callerId" to caller.uid,
            "calleeId" to primaryCallee,
            "participantIds" to participantIds,
            "activeParticipantIds" to listOf(caller.uid),
            "isGroupCall" to (isGroupCall || participantIds.size > 2),
            "roomToken" to roomToken,
            "callerStreamToken" to "st_${caller.uid.take(8)}",
            "calleeStreamToken" to "st_${primaryCallee.take(8)}",
            "mode" to mode,
            "status" to "ringing",
            "expiresAtMs" to expiresAt,
            "relayOnly" to relayOnly,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!groupId.isNullOrBlank()) payload["groupId"] = groupId
        if (!groupName.isNullOrBlank()) payload["groupName"] = groupName

        db.collection("calls").document(callId).set(payload).await()
        RelayUploadClient.dispatchBackgroundPush(
            PushDispatchRequest(
                kind = "call",
                eventType = "call:ringing",
                eventId = "call:ring:$callId",
                callId = callId,
                recipientUids = cleanTargets,
                mode = mode,
                expiresAtMs = expiresAt,
                groupId = groupId,
                groupName = groupName,
                senderDisplayName = if (isGroupCall && !groupName.isNullOrBlank()) "${caller.displayName} in $groupName" else caller.displayName
            )
        )
        return CallSessionDoc(
            id = callId,
            callerId = caller.uid,
            calleeId = primaryCallee,
            participantIds = participantIds,
            activeParticipantIds = listOf(caller.uid),
            isGroupCall = (isGroupCall || participantIds.size > 2),
            groupId = groupId,
            groupName = groupName,
            roomToken = roomToken,
            callerStreamToken = payload["callerStreamToken"] as String,
            calleeStreamToken = payload["calleeStreamToken"] as String,
            mode = mode,
            status = "ringing",
            expiresAtMs = expiresAt,
            relayOnly = relayOnly,
            createdAtMs = now,
            updatedAtMs = now
        )
    }

    suspend fun acceptCallSession(callId: String, uid: String) {
        db.collection("calls").document(callId).update(
            mapOf(
                "status" to "active",
                "activeParticipantIds" to FieldValue.arrayUnion(uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun invitePeersToCall(call: CallSessionDoc, callerName: String, newPeerIds: List<String>) {
        if (newPeerIds.isEmpty()) return
        db.collection("calls").document(call.id).update(
            mapOf(
                "isGroupCall" to true,
                "participantIds" to FieldValue.arrayUnion(*newPeerIds.toTypedArray()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        RelayUploadClient.dispatchBackgroundPush(
            PushDispatchRequest(
                kind = "call",
                eventType = "call:ringing",
                eventId = "call:invite:${call.id}:${System.currentTimeMillis()}",
                callId = call.id,
                recipientUids = newPeerIds,
                mode = call.mode,
                senderDisplayName = callerName
            )
        )
    }

    suspend fun endOrLeaveCallSession(call: CallSessionDoc, uid: String, reason: String) {
        val nextActive = call.activeParticipantIds.filter { it != uid }
        val shouldEnd = !call.isGroupCall || nextActive.size <= 1 || call.status == "ringing"
        val update = if (shouldEnd) {
            mapOf(
                "status" to "ended",
                "endReason" to reason,
                "activeParticipantIds" to emptyList<String>(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "activeParticipantIds" to nextActive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        runCatching { db.collection("calls").document(call.id).update(update).await() }
        if (shouldEnd) {
            val targets = call.participantIds.filter { it != uid }
            if (targets.isNotEmpty()) {
                val eventType = when (reason) {
                    "missed" -> "call:missed"
                    "cancelled" -> "call:cancelled"
                    "expired" -> "call:expired"
                    else -> "call:ended"
                }
                RelayUploadClient.dispatchBackgroundPush(
                    PushDispatchRequest(
                        kind = "call",
                        eventType = eventType,
                        eventId = "call:end:${call.id}:$reason",
                        callId = call.id,
                        recipientUids = targets,
                        mode = call.mode
                    )
                )
            }
        }
    }

    suspend fun updateCallRelay(callId: String, relayOnly: Boolean) {
        runCatching {
            db.collection("calls").document(callId).update(
                mapOf("relayOnly" to relayOnly, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
    }

    // ==================== DECRYPTION & DOC MAPPING ====================

    private fun decryptDirectMessageDoc(
        doc: DocumentSnapshot,
        convId: String,
        myUid: String,
        myPrivateKey: PrivateKey?,
        myPublicKeyX: String?,
        myKeys: List<Pair<String, PrivateKey>>,
        peerKeys: List<PublicKeyJwk>
    ): DecryptedMessage {
        val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        val senderId = doc.getString("senderId").orEmpty()
        val recipientId = doc.getString("recipientId").orEmpty()
        val ciphertext = doc.getString("ciphertext").orEmpty()
        val iv = doc.getString("iv").orEmpty()
        val senderKeyX = doc.getString("senderKeyX")
        val recipientKeyX = doc.getString("recipientKeyX")
        val createdAtMs = AirHubRepository.extractMs(doc.get("createdAt")).takeIf { it > 0L } ?: System.currentTimeMillis()
        val reactions = (doc.get("reactions") as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
            ?.toMap().orEmpty()
        val attId = doc.getString("attachmentId")
        val att = if (!attId.isNullOrBlank()) {
            val status = doc.getString("attachmentStatus") ?: "complete"
            val total = (doc.get("attachmentSize") as? Number)?.toLong() ?: 0L
            AttachmentMeta(
                id = attId,
                fileName = doc.getString("attachmentName") ?: "file",
                mimeType = doc.getString("attachmentMime") ?: "application/octet-stream",
                totalBytes = total,
                bytesTransferred = if (status == "complete") total else 0L,
                progress = if (status == "complete") 100 else 15,
                status = status,
                fileUrl = doc.getString("attachmentUrl"),
                attachmentIv = doc.getString("attachmentIv")
            )
        } else null

        val myExpectedX = if (senderId == myUid) senderKeyX else recipientKeyX
        val peerExpectedX = if (senderId == myUid) recipientKeyX else senderKeyX

        val orderedMyKeys = buildList {
            myExpectedX?.let { x -> myKeys.firstOrNull { it.first == x }?.let { add(it) } }
            if (myPrivateKey != null) add((myPublicKeyX ?: "active") to myPrivateKey)
            addAll(myKeys)
        }.distinctBy { it.first }

        val orderedPeerKeys = buildList {
            peerExpectedX?.let { x -> peerKeys.firstOrNull { it.x == x }?.let { add(it) } }
            addAll(peerKeys)
        }.distinctBy { it.x }

        var decryptedPlain: String? = null
        var matchedKey: SecretKey? = null
        var matchedTag: String? = null

        outer@ for ((mTag, mPriv) in orderedMyKeys) {
            for (pPub in orderedPeerKeys) {
                if (pPub.x.isBlank() || pPub.y.isBlank()) continue
                val key = runCatching {
                    crypto.deriveConversationAesKey(mPriv, pPub, "$convId:$mTag:${pPub.x}")
                }.getOrNull() ?: continue
                val plain = runCatching { crypto.decryptText(key, ciphertext, iv) }.getOrNull()
                if (plain != null) {
                    decryptedPlain = plain
                    matchedKey = key
                    matchedTag = "$mTag:${pPub.x}"
                    break@outer
                }
            }
        }

        val env = decryptedPlain?.let { E2eeCryptoManager.decodeEncryptedEnvelope(it) }
        return DecryptedMessage(
            id = id,
            conversationId = convId,
            senderId = senderId,
            recipientId = recipientId,
            text = env?.text ?: "🔒 Encrypted message (key rotated or unavailable)",
            replyTo = env?.replyTo,
            reactions = reactions,
            editedAtMs = (doc.get("editedAtMs") as? Number)?.toLong(),
            forwardedFrom = doc.getString("forwardedFrom"),
            encrypted = true,
            decryptionError = decryptedPlain == null,
            decryptionAesKey = matchedKey,
            decryptionKeyTag = matchedTag,
            createdAtMs = createdAtMs,
            attachment = att
        )
    }

    private fun decryptGroupMessageDoc(doc: DocumentSnapshot, groupId: String, key: SecretKey?): DecryptedGroupMessage {
        val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        val ciphertext = doc.getString("ciphertext").orEmpty()
        val iv = doc.getString("iv").orEmpty()
        val plain = if (key != null && ciphertext.isNotBlank() && iv.isNotBlank()) {
            runCatching { crypto.decryptText(key, ciphertext, iv) }.getOrNull()
        } else null
        val env = plain?.let { E2eeCryptoManager.decodeEncryptedEnvelope(it) }
        val reactions = (doc.get("reactions") as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
            ?.toMap().orEmpty()
        val attId = doc.getString("attachmentId")
        val att = if (!attId.isNullOrBlank()) {
            val status = doc.getString("attachmentStatus") ?: "complete"
            val total = (doc.get("attachmentSize") as? Number)?.toLong() ?: 0L
            AttachmentMeta(
                id = attId,
                fileName = doc.getString("attachmentName") ?: "file",
                mimeType = doc.getString("attachmentMime") ?: "application/octet-stream",
                totalBytes = total,
                bytesTransferred = if (status == "complete") total else 0L,
                progress = if (status == "complete") 100 else 15,
                status = status,
                fileUrl = doc.getString("attachmentUrl"),
                attachmentIv = doc.getString("attachmentIv")
            )
        } else null

        return DecryptedGroupMessage(
            id = id,
            groupId = groupId,
            senderId = doc.getString("senderId").orEmpty(),
            senderName = doc.getString("senderName") ?: "Member",
            senderAvatarUrl = doc.getString("senderAvatarUrl"),
            senderBadge = BadgeTier.fromWire(doc.getString("senderBadge")),
            text = env?.text ?: "🔒 Encrypted group message",
            replyTo = env?.replyTo,
            reactions = reactions,
            editedAtMs = (doc.get("editedAtMs") as? Number)?.toLong(),
            forwardedFrom = doc.getString("forwardedFrom"),
            encrypted = true,
            decryptionError = plain == null,
            createdAtMs = AirHubRepository.extractMs(doc.get("createdAt")).takeIf { it > 0L } ?: System.currentTimeMillis(),
            attachment = att
        )
    }

    companion object {
        fun snapshotToConversation(doc: DocumentSnapshot): ConversationDoc? {
            val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
            val pA = doc.getString("participantA").orEmpty()
            val pB = doc.getString("participantB").orEmpty()
            val parts = (doc.get("participants") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            return ConversationDoc(
                id = id,
                participantA = pA,
                participantB = pB,
                participants = parts,
                lastMessagePreview = doc.getString("lastMessagePreview").orEmpty(),
                requestStatus = doc.getString("requestStatus"),
                requesterId = doc.getString("requesterId"),
                recipientId = doc.getString("recipientId"),
                messageCount = (doc.get("messageCount") as? Number)?.toInt() ?: 0,
                acceptedAtMs = (doc.get("acceptedAtMs") as? Number)?.toLong(),
                typingAUntil = (doc.get("typingAUntil") as? Number)?.toLong() ?: 0L,
                typingBUntil = (doc.get("typingBUntil") as? Number)?.toLong() ?: 0L,
                recordingAUntil = (doc.get("recordingAUntil") as? Number)?.toLong() ?: 0L,
                recordingBUntil = (doc.get("recordingBUntil") as? Number)?.toLong() ?: 0L,
                pinnedMessageId = doc.getString("pinnedMessageId"),
                pinnedPreview = doc.getString("pinnedPreview"),
                pinnedByUid = doc.getString("pinnedByUid"),
                createdAtMs = AirHubRepository.extractMs(doc.get("createdAt")),
                updatedAtMs = AirHubRepository.extractMs(doc.get("updatedAt"))
            )
        }

        fun snapshotToGroup(doc: DocumentSnapshot): GroupDoc? {
            val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
            val name = doc.getString("name") ?: return null
            val permsMap = doc.get("permissions") as? Map<*, *>
            val perms = GroupPermissions(
                sendMessages = permsMap?.get("sendMessages") as? Boolean ?: true,
                sendMedia = permsMap?.get("sendMedia") as? Boolean ?: true,
                addMembers = permsMap?.get("addMembers") as? Boolean ?: false,
                pinMessages = permsMap?.get("pinMessages") as? Boolean ?: false
            )
            fun strList(key: String) = (doc.get(key) as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            return GroupDoc(
                id = id,
                name = name,
                kind = doc.getString("kind") ?: "group",
                description = doc.getString("description").orEmpty(),
                category = doc.getString("category").orEmpty(),
                photoUrl = doc.getString("photoUrl")?.takeIf { it.isNotBlank() },
                accentColor = doc.getString("accentColor") ?: "#10B981",
                ownerId = doc.getString("ownerId").orEmpty(),
                adminIds = strList("adminIds"),
                memberIds = strList("memberIds"),
                isPublic = doc.getBoolean("isPublic") == true,
                lastMessagePreview = doc.getString("lastMessagePreview").orEmpty(),
                groupKey = doc.getString("groupKey").orEmpty(),
                pinnedMessageId = doc.getString("pinnedMessageId"),
                pinnedPreview = doc.getString("pinnedPreview"),
                pinnedByUid = doc.getString("pinnedByUid"),
                permissions = perms,
                slowModeSec = (doc.get("slowModeSec") as? Number)?.toInt() ?: 0,
                restrictedMemberIds = strList("restrictedMemberIds"),
                bannedIds = strList("bannedIds"),
                createdAtMs = AirHubRepository.extractMs(doc.get("createdAt")),
                updatedAtMs = AirHubRepository.extractMs(doc.get("updatedAt"))
            )
        }

        fun snapshotToCallSession(doc: DocumentSnapshot): CallSessionDoc? {
            val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
            val callerId = doc.getString("callerId") ?: return null
            val calleeId = doc.getString("calleeId") ?: return null
            fun strList(key: String) = (doc.get(key) as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            return CallSessionDoc(
                id = id,
                callerId = callerId,
                calleeId = calleeId,
                participantIds = strList("participantIds"),
                activeParticipantIds = strList("activeParticipantIds"),
                isGroupCall = doc.getBoolean("isGroupCall") == true,
                groupId = doc.getString("groupId"),
                groupName = doc.getString("groupName"),
                roomToken = doc.getString("roomToken").orEmpty(),
                callerStreamToken = doc.getString("callerStreamToken").orEmpty(),
                calleeStreamToken = doc.getString("calleeStreamToken").orEmpty(),
                mode = doc.getString("mode") ?: "audio",
                status = doc.getString("status") ?: "ended",
                endReason = doc.getString("endReason"),
                expiresAtMs = (doc.get("expiresAtMs") as? Number)?.toLong() ?: 0L,
                relayOnly = doc.getBoolean("relayOnly") == true,
                createdAtMs = AirHubRepository.extractMs(doc.get("createdAt")),
                updatedAtMs = AirHubRepository.extractMs(doc.get("updatedAt"))
            )
        }
    }
}
