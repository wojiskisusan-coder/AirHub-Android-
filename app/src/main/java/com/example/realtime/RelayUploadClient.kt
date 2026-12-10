package com.example.realtime

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.data.FirebaseProvider
import com.example.data.GifItem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class PushDispatchRequest(
    val kind: String, // "message" | "group-message" | "call"
    val eventType: String, // "msg:new" | "call:ringing" | "call:cancelled" | "call:ended" | "call:expired" | "call:missed"
    val eventId: String,
    val recipientUids: List<String>,
    val conversationId: String? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val callId: String? = null,
    val mode: String? = null,
    val expiresAtMs: Long? = null,
    val senderDisplayName: String? = null
)

object RelayUploadClient {
    private const val TAG = "RelayUploadClient"
    private const val AVATAR_CHUNK_CHAR_LIMIT = 500_000

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val avatarCache = ConcurrentHashMap<String, File>()

    suspend fun uploadAvatarMedia(
        context: Context,
        uid: String,
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        isVideo: Boolean,
        compactDataUrl: String? = null,
        posterDataUrl: String? = null,
        onProgress: (Int) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val fragment = when {
            isVideo && !posterDataUrl.isNullOrBlank() -> "#type=video&poster=${Uri.encode(posterDataUrl)}"
            isVideo -> "#type=video"
            else -> ""
        }

        // 1. Try external relay server raw endpoint (up to 100 MB)
        val user = Firebase.auth.currentUser
        if (RelayConfig.hasExternalRelay() && user != null) {
            try {
                val idToken = user.getIdToken(false).await().token
                if (!idToken.isNullOrBlank()) {
                    val req = Request.Builder()
                        .url(RelayConfig.getRelayHttpUrl("/api/avatars/raw"))
                        .addHeader("Authorization", "Bearer $idToken")
                        .addHeader("x-file-name", fileName.take(120))
                        .post(bytes.toRequestBody(mimeType.toMediaType()))
                        .build()
                    http.newCall(req).execute().use { res ->
                        if (res.isSuccessful) {
                            val bodyStr = res.body?.string().orEmpty()
                            val avatarUrl = runCatching { JSONObject(bodyStr).optString("avatarUrl") }.getOrDefault("")
                            if (avatarUrl.isNotBlank()) {
                                onProgress(100)
                                return@withContext "$avatarUrl$fragment"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Relay avatar upload failed, using Firestore fallback: ${e.message}")
            }
        }

        // 2. Inline data URL if image is compact enough
        if (!isVideo && !compactDataUrl.isNullOrBlank() && compactDataUrl.length <= 215_000) {
            onProgress(100)
            return@withContext compactDataUrl
        }

        // 3. Firestore chunked avatarMedia fallback (airhub-avatar://<mediaId>?mime=...)
        if (user != null) {
            val db = FirebaseProvider.db(context)
            val mediaId = "av_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val chunkCount = ((b64.length + AVATAR_CHUNK_CHAR_LIMIT - 1) / AVATAR_CHUNK_CHAR_LIMIT).coerceAtLeast(1)

            db.collection("avatarMedia").document(mediaId).set(
                mapOf(
                    "id" to mediaId,
                    "ownerId" to uid,
                    "mimeType" to mimeType.take(96),
                    "totalBytes" to bytes.size.toLong(),
                    "chunkCount" to chunkCount,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            for (idx in 0 until chunkCount) {
                val start = idx * AVATAR_CHUNK_CHAR_LIMIT
                val end = minOf(b64.length, start + AVATAR_CHUNK_CHAR_LIMIT)
                val slice = b64.substring(start, end)
                val chunkId = "chk_${idx.toString().padStart(4, '0')}"
                db.collection("avatarMedia").document(mediaId)
                    .collection("chunks").document(chunkId)
                    .set(mapOf("index" to idx, "data" to slice))
                    .await()
                onProgress(((idx + 1) * 100 / chunkCount).coerceIn(5, 100))
            }
            return@withContext "airhub-avatar://$mediaId?mime=${Uri.encode(mimeType)}$fragment"
        }

        compactDataUrl ?: ""
    }

    suspend fun resolveAvatarToLocalFile(context: Context, rawUrl: String): File? = withContext(Dispatchers.IO) {
        val parsed = RelayConfig.parseAvatarUrl(rawUrl)
        val mediaId = parsed.mediaId ?: return@withContext null
        avatarCache[rawUrl]?.takeIf { it.exists() && it.length() > 0L }?.let { return@withContext it }

        runCatching {
            val db = FirebaseProvider.db(context)
            val chunksSnap = db.collection("avatarMedia")
                .document(mediaId)
                .collection("chunks")
                .get()
                .await()
            val sorted = chunksSnap.documents.sortedBy {
                (it.get("index") as? Number)?.toInt() ?: 0
            }
            val sb = StringBuilder()
            for (d in sorted) {
                sb.append(d.getString("data").orEmpty())
            }
            val decoded = Base64.decode(sb.toString(), Base64.DEFAULT)
            val ext = if (parsed.mimeType?.contains("webm", true) == true) "webm" else if (parsed.isVideo) "mp4" else "webp"
            val dir = File(context.cacheDir, "airhub_avatars").apply { mkdirs() }
            val outFile = File(dir, "$mediaId.$ext")
            outFile.writeBytes(decoded)
            avatarCache[rawUrl] = outFile
            outFile
        }.getOrNull()
    }

    suspend fun initAttachmentUpload(
        attachmentId: String,
        messageId: String,
        conversationId: String,
        senderId: String,
        recipientId: String? = null,
        recipientIds: List<String>? = null,
        fileName: String,
        mimeType: String,
        totalBytes: Long
    ): Boolean = withContext(Dispatchers.IO) {
        if (!RelayConfig.hasExternalRelay()) return@withContext false
        runCatching {
            val json = JSONObject().apply {
                put("attachmentId", attachmentId)
                put("messageId", messageId)
                put("conversationId", conversationId)
                put("senderId", senderId)
                if (recipientId != null) put("recipientId", recipientId)
                if (!recipientIds.isNullOrEmpty()) put("recipientIds", JSONArray(recipientIds))
                put("fileName", fileName)
                put("mimeType", mimeType)
                put("totalBytes", totalBytes)
            }
            val req = Request.Builder()
                .url(RelayConfig.getRelayHttpUrl("/api/attachments/init"))
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun uploadAttachmentChunkBinary(
        attachmentId: String,
        chunkIndex: Int,
        bytes: ByteArray
    ): Boolean = withContext(Dispatchers.IO) {
        if (!RelayConfig.hasExternalRelay()) return@withContext false
        runCatching {
            val req = Request.Builder()
                .url(RelayConfig.getRelayHttpUrl("/api/attachments/${Uri.encode(attachmentId)}/chunk-bin"))
                .addHeader("x-chunk-index", chunkIndex.toString())
                .post(bytes.toRequestBody("application/octet-stream".toMediaType()))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun completeAttachmentUpload(attachmentId: String): String? = withContext(Dispatchers.IO) {
        if (!RelayConfig.hasExternalRelay()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url(RelayConfig.getRelayHttpUrl("/api/attachments/${Uri.encode(attachmentId)}/complete"))
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                JSONObject(res.body?.string().orEmpty()).optString("fileUrl").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    suspend fun failAttachmentUpload(attachmentId: String, errorMessage: String) = withContext(Dispatchers.IO) {
        if (!RelayConfig.hasExternalRelay()) return@withContext
        runCatching {
            val req = Request.Builder()
                .url(RelayConfig.getRelayHttpUrl("/api/attachments/${Uri.encode(attachmentId)}/fail"))
                .post(JSONObject().put("errorMessage", errorMessage).toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().close()
        }
    }

    suspend fun downloadBytesFromRelay(fileUrl: String): ByteArray? = withContext(Dispatchers.IO) {
        val resolved = RelayConfig.resolveMediaUrl(fileUrl) ?: return@withContext null
        runCatching {
            val req = Request.Builder().url(resolved).get().build()
            http.newCall(req).execute().use { res ->
                if (res.isSuccessful) res.body?.bytes() else null
            }
        }.getOrNull()
    }

    suspend fun dispatchBackgroundPush(reqModel: PushDispatchRequest) = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser ?: return@withContext
        if (reqModel.recipientUids.isEmpty() || !RelayConfig.hasExternalRelay()) return@withContext
        runCatching {
            val idToken = user.getIdToken(false).await().token ?: return@withContext
            val body = JSONObject().apply {
                put("kind", reqModel.kind)
                put("eventType", reqModel.eventType)
                put("eventId", reqModel.eventId)
                put("recipientUids", JSONArray(reqModel.recipientUids))
                reqModel.conversationId?.let { put("conversationId", it) }
                reqModel.groupId?.let { put("groupId", it) }
                reqModel.groupName?.let { put("groupName", it) }
                reqModel.callId?.let { put("callId", it) }
                reqModel.mode?.let { put("mode", it) }
                reqModel.expiresAtMs?.let { put("expiresAtMs", it) }
                reqModel.senderDisplayName?.let { put("senderDisplayName", it) }
            }
            val request = Request.Builder()
                .url(RelayConfig.getRelayHttpUrl("/api/push/notify"))
                .addHeader("Authorization", "Bearer $idToken")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(request).execute().close()
        }
    }

    suspend fun searchGifs(query: String): List<GifItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (RelayConfig.hasExternalRelay()) {
            val remote = runCatching {
                val url = RelayConfig.getRelayHttpUrl("/api/gifs?q=${Uri.encode(clean)}")
                val req = Request.Builder().url(url).get().build()
                http.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use emptyList()
                    val obj = JSONObject(res.body?.string().orEmpty())
                    val arr = obj.optJSONArray("items") ?: JSONArray()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val gifUrl = item.optString("gifUrl")
                            if (gifUrl.startsWith("https://")) {
                                add(
                                    GifItem(
                                        id = item.optString("id").ifBlank { "gif_$i" },
                                        title = item.optString("title", "GIF"),
                                        previewUrl = item.optString("previewUrl").ifBlank { gifUrl },
                                        gifUrl = gifUrl
                                    )
                                )
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (remote.isNotEmpty()) return@withContext remote
        }

        val lower = clean.lowercase()
        val filtered = FALLBACK_GIFS.filter {
            lower.isBlank() || it.title.lowercase().contains(lower) || it.category.lowercase().contains(lower)
        }
        filtered.ifEmpty { FALLBACK_GIFS }
    }

    val GIF_CATEGORIES = listOf(
        "Trending" to "",
        "Reactions" to "reaction",
        "Haha" to "laughing funny",
        "Love" to "love heart",
        "Party" to "celebrate party",
        "Clap" to "applause clap",
        "Sad" to "sad crying",
        "Wow" to "mind blown shocked",
        "Yes" to "thumbs up agree",
        "Dance" to "happy dance",
        "Gaming" to "gaming gg"
    )

    val FALLBACK_GIFS = listOf(
        GifItem("uo6y8vuwoZI", "Happy Happy Happy", "https://media.tenor.com/uo6y8vuwoZIAAAAM/happy-happy-happy.gif", "https://media1.tenor.com/m/uo6y8vuwoZIAAAAC/happy-happy-happy.gif", "trending"),
        GifItem("nb9yRj8rHo4", "Excited Cheer", "https://media1.tenor.com/m/nb9yRj8rHo4AAAAC/excited-ah.gif", "https://media1.tenor.com/m/nb9yRj8rHo4AAAAC/excited-ah.gif", "celebrate"),
        GifItem("HXHCV0LpqN", "Hilarious Laugh", "https://media1.tenor.com/m/HXHCV0LpqNAAAAAC/hilarious-so-funny.gif", "https://media1.tenor.com/m/HXHCV0LpqNAAAAAC/hilarious-so-funny.gif", "laugh"),
        GifItem("qsvu86PKZks", "Happy Smile", "https://media.tenor.com/qsvu86PKZksAAAAM/happy-baby.gif", "https://media1.tenor.com/m/qsvu86PKZksAAAAC/happy-baby.gif", "love"),
        GifItem("l4FGGafc93s9", "Thumbs Up Agree", "https://media1.tenor.com/m/6g2M2bZ0W0wAAAAC/thumbs-up.gif", "https://media1.tenor.com/m/6g2M2bZ0W0wAAAAC/thumbs-up.gif", "yes"),
        GifItem("clap_1", "Standing Ovation", "https://media1.tenor.com/m/3b2X3W_oG0cAAAAC/clap-applause.gif", "https://media1.tenor.com/m/3b2X3W_oG0cAAAAC/clap-applause.gif", "clap"),
        GifItem("wow_1", "Mind Blown", "https://media1.tenor.com/m/X4t6Y8H_0KAAAAAC/mind-blown.gif", "https://media1.tenor.com/m/X4t6Y8H_0KAAAAAC/mind-blown.gif", "wow"),
        GifItem("dance_1", "Victory Dance", "https://media1.tenor.com/m/T3vZ5b-vQ7YAAAAC/happy-dance.gif", "https://media1.tenor.com/m/T3vZ5b-vQ7YAAAAC/happy-dance.gif", "dance"),
        GifItem("sad_1", "Aww Sad", "https://media1.tenor.com/m/N1y3G-i0Q7kAAAAC/sad-cat.gif", "https://media1.tenor.com/m/N1y3G-i0Q7kAAAAC/sad-cat.gif", "sad"),
        GifItem("gg_1", "GG Well Played", "https://media1.tenor.com/m/B3r9U1c9Q-8AAAAC/gg-gaming.gif", "https://media1.tenor.com/m/B3r9U1c9Q-8AAAAC/gg-gaming.gif", "gaming")
    )
}
