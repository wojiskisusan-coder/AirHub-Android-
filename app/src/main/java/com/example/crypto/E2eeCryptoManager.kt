package com.example.crypto

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.data.PublicKeyJwk
import com.example.data.ReplyQuote
import com.example.data.SyncedPrivateKeyJwk
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class StoredIdentityRecord(
    val uid: String,
    val publicKeyJwk: PublicKeyJwk,
    val privateKeyJwk: SyncedPrivateKeyJwk,
    val keyRing: List<SyncedPrivateKeyJwk> = listOf(privateKeyJwk)
)

data class ImportedIdentityEntry(
    val x: String,
    val privateKey: PrivateKey,
    val publicKeyJwk: PublicKeyJwk,
    val syncedKeyJwk: SyncedPrivateKeyJwk
)

data class ActiveIdentityKeys(
    val privateKey: PrivateKey,
    val publicKeyJwk: PublicKeyJwk,
    val syncedKeyJwk: SyncedPrivateKeyJwk
)

data class EncryptedPayload(
    val ciphertext: String,
    val iv: String
)

data class EncryptedEnvelopeResult(
    val text: String,
    val replyTo: ReplyQuote? = null
)

data class GifPayload(
    val url: String,
    val preview: String? = null,
    val title: String? = null
)

/**
 * Exact 1-to-1 wire-compatible E2EE implementation matching AirHub web (`src/lib/e2ee.ts`):
 * - ECDH P-256 keys exported with fixed 32-byte unsigned coordinates in Base64URL (no padding)
 * - Raw 32-byte ECDH shared secret used directly as AES-256-GCM key (NO HKDF/SHA-256 derivation)
 * - 12-byte random IV + AES/GCM/NoPadding + Standard Base64 (NO_WRAP) ciphertext & IV
 * - Up to 12 historical identity keys cached per UID in EncryptedSharedPreferences
 */
class E2eeCryptoManager(context: Context) {

    private val appContext = context.applicationContext
    private val secureRandom = SecureRandom()
    private val derivedKeyCache = ConcurrentHashMap<String, SecretKey>()
    private val groupKeyCache = ConcurrentHashMap<String, SecretKey>()

    private val encryptedPrefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            Log.w(TAG, "EncryptedSharedPreferences fallback to private prefs: ${e.message}")
            appContext.getSharedPreferences(PREFS_FILE_FALLBACK, Context.MODE_PRIVATE)
        }
    }

    private val p256Params: ECParameterSpec by lazy {
        val params = AlgorithmParameters.getInstance("EC")
        params.init(ECGenParameterSpec("secp256r1"))
        params.getParameterSpec(ECParameterSpec::class.java)
    }

    fun generateAndStoreIdentityKeyPair(uid: String): ActiveIdentityKeys {
        val existing = loadExistingRecord(uid)
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val kp = kpg.generateKeyPair()
        val ecPub = kp.public as ECPublicKey
        val ecPriv = kp.private as ECPrivateKey

        val xB64 = base64UrlEncode(toFixed32UnsignedBytes(ecPub.w.affineX))
        val yB64 = base64UrlEncode(toFixed32UnsignedBytes(ecPub.w.affineY))
        val dB64 = base64UrlEncode(toFixed32UnsignedBytes(ecPriv.s))

        val pubJwk = PublicKeyJwk(
            kty = "EC",
            crv = "P-256",
            x = xB64,
            y = yB64,
            ext = true,
            keyOps = emptyList()
        )
        val syncedJwk = SyncedPrivateKeyJwk(
            kty = "EC",
            crv = "P-256",
            x = xB64,
            y = yB64,
            d = dB64,
            ext = true,
            keyOps = listOf("deriveKey", "deriveBits")
        )

        val mergedRing = dedupeSyncedPrivateKeys(
            listOf(syncedJwk) +
                listOfNotNull(existing?.privateKeyJwk) +
                (existing?.keyRing.orEmpty())
        )
        val record = StoredIdentityRecord(
            uid = uid,
            publicKeyJwk = pubJwk,
            privateKeyJwk = syncedJwk,
            keyRing = mergedRing
        )
        saveRecord(record)
        derivedKeyCache.clear()
        return ActiveIdentityKeys(kp.private, pubJwk, syncedJwk)
    }

    fun loadStoredIdentityKeyPair(uid: String): ActiveIdentityKeys? {
        val record = loadExistingRecord(uid) ?: return null
        return try {
            val synced = sanitizeSyncedPrivateKeyJwk(record.privateKeyJwk)
            val pub = sanitizePublicKeyJwk(record.publicKeyJwk)
            val priv = importPrivateKey(synced)
            ActiveIdentityKeys(priv, pub, synced)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to load stored identity keypair: ${e.message}")
            null
        }
    }

    fun loadAllLocalIdentityKeys(uid: String): List<ImportedIdentityEntry> {
        val record = loadExistingRecord(uid) ?: return emptyList()
        val candidates = dedupeSyncedPrivateKeys(listOf(record.privateKeyJwk) + record.keyRing)
        return candidates.mapNotNull { item ->
            try {
                ImportedIdentityEntry(
                    x = item.x,
                    privateKey = importPrivateKey(item),
                    publicKeyJwk = sanitizePublicKeyJwk(item),
                    syncedKeyJwk = item
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun cacheLocalKeyRing(uid: String, keys: List<SyncedPrivateKeyJwk>) {
        val existing = loadExistingRecord(uid)
        val merged = dedupeSyncedPrivateKeys(
            listOfNotNull(existing?.privateKeyJwk) +
                (existing?.keyRing.orEmpty()) +
                keys
        )
        if (merged.isEmpty()) return
        val active = existing?.privateKeyJwk?.let {
            runCatching { sanitizeSyncedPrivateKeyJwk(it) }.getOrNull()
        } ?: merged.first()
        val pub = existing?.publicKeyJwk?.let {
            runCatching { sanitizePublicKeyJwk(it) }.getOrNull()
        } ?: sanitizePublicKeyJwk(active)
        saveRecord(
            StoredIdentityRecord(
                uid = uid,
                publicKeyJwk = pub,
                privateKeyJwk = active,
                keyRing = merged
            )
        )
    }

    fun importSyncedPrivateKeyJwk(
        uid: String,
        jwk: SyncedPrivateKeyJwk,
        extraHistory: List<SyncedPrivateKeyJwk> = emptyList()
    ): ActiveIdentityKeys {
        val existing = loadExistingRecord(uid)
        val synced = sanitizeSyncedPrivateKeyJwk(jwk)
        val pub = sanitizePublicKeyJwk(synced)
        val priv = importPrivateKey(synced)
        val mergedRing = dedupeSyncedPrivateKeys(
            listOf(synced) +
                extraHistory +
                listOfNotNull(existing?.privateKeyJwk) +
                (existing?.keyRing.orEmpty())
        )
        saveRecord(
            StoredIdentityRecord(
                uid = uid,
                publicKeyJwk = pub,
                privateKeyJwk = synced,
                keyRing = mergedRing
            )
        )
        derivedKeyCache.clear()
        return ActiveIdentityKeys(priv, pub, synced)
    }

    fun exportRecoveryKeyString(uid: String): String? {
        val record = loadExistingRecord(uid) ?: return null
        val json = recordToJson(record).toString()
        return Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun importRecoveryKeyString(uid: String, encoded: String): ActiveIdentityKeys {
        val decoded = String(
            Base64.decode(encoded.trim(), Base64.DEFAULT),
            Charsets.UTF_8
        )
        val json = JSONObject(decoded)
        val parsed = jsonToRecord(json, uid)
            ?: throw IllegalArgumentException("Invalid recovery key format")
        return importSyncedPrivateKeyJwk(uid, parsed.privateKeyJwk, parsed.keyRing)
    }

    fun deriveConversationAesKey(
        myPrivateKey: PrivateKey,
        peerPublicKeyJwk: PublicKeyJwk,
        cacheKey: String
    ): SecretKey {
        derivedKeyCache[cacheKey]?.let { return it }
        val peerPublicKey = importPublicKey(peerPublicKeyJwk)
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivateKey)
        agreement.doPhase(peerPublicKey, true)
        val sharedSecret = agreement.generateSecret()
        val fixedSecret = if (sharedSecret.size == 32) {
            sharedSecret
        } else {
            toFixed32UnsignedBytes(BigInteger(1, sharedSecret))
        }
        val key = SecretKeySpec(fixedSecret, "AES")
        derivedKeyCache[cacheKey] = key
        return key
    }

    fun encryptText(aesKey: SecretKey, plaintext: String): EncryptedPayload {
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            ciphertext = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            iv = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    fun decryptText(aesKey: SecretKey, ciphertextB64: String, ivB64: String): String {
        val iv = Base64.decode(ivB64, Base64.DEFAULT)
        val cipherBytes = Base64.decode(ciphertextB64, Base64.DEFAULT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun encryptBytes(aesKey: SecretKey, plainBytes: ByteArray): Pair<ByteArray, String> {
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val encBytes = cipher.doFinal(plainBytes)
        return encBytes to Base64.encodeToString(iv, Base64.NO_WRAP)
    }

    fun decryptBytes(aesKey: SecretKey, encryptedBytes: ByteArray, ivB64: String): ByteArray {
        val iv = Base64.decode(ivB64, Base64.DEFAULT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        return cipher.doFinal(encryptedBytes)
    }

    fun generateGroupSymmetricKeyBase64(): String {
        val raw = ByteArray(32).also { secureRandom.nextBytes(it) }
        return Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    fun importGroupSymmetricAesKey(keyBase64: String): SecretKey {
        groupKeyCache[keyBase64]?.let { return it }
        val raw = Base64.decode(keyBase64, Base64.DEFAULT)
        val fixed = if (raw.size == 32) raw else raw.copyOf(32)
        val key = SecretKeySpec(fixed, "AES")
        groupKeyCache[keyBase64] = key
        return key
    }

    fun importPublicKey(jwk: PublicKeyJwk): PublicKey {
        val xBytes = base64UrlDecode(jwk.x)
        val yBytes = base64UrlDecode(jwk.y)
        val point = ECPoint(BigInteger(1, xBytes), BigInteger(1, yBytes))
        val keySpec = ECPublicKeySpec(point, p256Params)
        return KeyFactory.getInstance("EC").generatePublic(keySpec)
    }

    fun importPrivateKey(jwk: SyncedPrivateKeyJwk): PrivateKey {
        val dBytes = base64UrlDecode(jwk.d)
        val keySpec = ECPrivateKeySpec(BigInteger(1, dBytes), p256Params)
        return KeyFactory.getInstance("EC").generatePrivate(keySpec)
    }

    fun sanitizePublicKeyJwk(jwk: PublicKeyJwk): PublicKeyJwk {
        val x = base64UrlEncode(toFixed32UnsignedBytes(BigInteger(1, base64UrlDecode(jwk.x))))
        val y = base64UrlEncode(toFixed32UnsignedBytes(BigInteger(1, base64UrlDecode(jwk.y))))
        return PublicKeyJwk(kty = "EC", crv = "P-256", x = x, y = y, ext = true, keyOps = emptyList())
    }

    fun sanitizePublicKeyJwk(jwk: SyncedPrivateKeyJwk): PublicKeyJwk {
        return sanitizePublicKeyJwk(PublicKeyJwk(kty = jwk.kty, crv = jwk.crv, x = jwk.x, y = jwk.y))
    }

    fun sanitizeSyncedPrivateKeyJwk(jwk: SyncedPrivateKeyJwk): SyncedPrivateKeyJwk {
        val x = base64UrlEncode(toFixed32UnsignedBytes(BigInteger(1, base64UrlDecode(jwk.x))))
        val y = base64UrlEncode(toFixed32UnsignedBytes(BigInteger(1, base64UrlDecode(jwk.y))))
        val d = base64UrlEncode(toFixed32UnsignedBytes(BigInteger(1, base64UrlDecode(jwk.d))))
        return SyncedPrivateKeyJwk(
            kty = "EC",
            crv = "P-256",
            x = x,
            y = y,
            d = d,
            ext = true,
            keyOps = listOf("deriveKey", "deriveBits")
        )
    }

    fun dedupePublicKeys(keys: List<PublicKeyJwk?>): List<PublicKeyJwk> {
        val seen = HashSet<String>()
        val out = ArrayList<PublicKeyJwk>()
        for (k in keys) {
            if (k == null || k.x.isBlank() || k.y.isBlank()) continue
            val clean = runCatching { sanitizePublicKeyJwk(k) }.getOrNull() ?: continue
            if (seen.add(clean.x)) {
                out.add(clean)
                if (out.size >= MAX_KEY_HISTORY) break
            }
        }
        return out
    }

    fun dedupeSyncedPrivateKeys(keys: List<SyncedPrivateKeyJwk?>): List<SyncedPrivateKeyJwk> {
        val seen = HashSet<String>()
        val out = ArrayList<SyncedPrivateKeyJwk>()
        for (k in keys) {
            if (k == null || k.x.isBlank() || k.y.isBlank() || k.d.isBlank()) continue
            val clean = runCatching { sanitizeSyncedPrivateKeyJwk(k) }.getOrNull() ?: continue
            if (seen.add(clean.x)) {
                out.add(clean)
                if (out.size >= MAX_KEY_HISTORY) break
            }
        }
        return out
    }

    fun clearDerivedCache() {
        derivedKeyCache.clear()
    }

    private fun loadExistingRecord(uid: String): StoredIdentityRecord? {
        val raw = encryptedPrefs.getString(keyForUid(uid), null) ?: return null
        return runCatching { jsonToRecord(JSONObject(raw), uid) }.getOrNull()
    }

    private fun saveRecord(record: StoredIdentityRecord) {
        encryptedPrefs.edit()
            .putString(keyForUid(record.uid), recordToJson(record).toString())
            .apply()
    }

    private fun recordToJson(record: StoredIdentityRecord): JSONObject {
        return JSONObject().apply {
            put("uid", record.uid)
            put("publicKeyJwk", publicJwkToJson(record.publicKeyJwk))
            put("privateKeyJwk", syncedJwkToJson(record.privateKeyJwk))
            val arr = JSONArray()
            record.keyRing.forEach { arr.put(syncedJwkToJson(it)) }
            put("keyRing", arr)
        }
    }

    private fun jsonToRecord(obj: JSONObject, fallbackUid: String): StoredIdentityRecord? {
        val pubObj = obj.optJSONObject("publicKeyJwk") ?: return null
        val privObj = obj.optJSONObject("privateKeyJwk") ?: return null
        val pub = jsonToPublicJwk(pubObj) ?: return null
        val priv = jsonToSyncedJwk(privObj) ?: return null
        val ringArr = obj.optJSONArray("keyRing")
        val ring = ArrayList<SyncedPrivateKeyJwk>()
        if (ringArr != null) {
            for (i in 0 until ringArr.length()) {
                ringArr.optJSONObject(i)?.let { jsonToSyncedJwk(it) }?.let { ring.add(it) }
            }
        }
        return StoredIdentityRecord(
            uid = obj.optString("uid").ifBlank { fallbackUid },
            publicKeyJwk = pub,
            privateKeyJwk = priv,
            keyRing = dedupeSyncedPrivateKeys(listOf(priv) + ring)
        )
    }

    companion object {
        private const val TAG = "E2eeCrypto"
        private const val PREFS_FILE = "airhub_e2ee_prefs_v1"
        private const val PREFS_FILE_FALLBACK = "airhub_e2ee_prefs_fallback"
        private const val MAX_KEY_HISTORY = 12
        const val E2EE_ENVELOPE_PREFIX = "::airhub_v2::"
        const val GIF_PAYLOAD_PREFIX = "::airhub_gif::"

        private fun keyForUid(uid: String) = "identity_keys_$uid"

        fun toFixed32UnsignedBytes(value: BigInteger): ByteArray {
            val raw = value.toByteArray()
            val out = ByteArray(32)
            val srcStart = if (raw.size > 32 && raw[0].toInt() == 0) raw.size - 32 else maxOf(0, raw.size - 32)
            val copyLen = minOf(32, raw.size - srcStart)
            System.arraycopy(raw, srcStart, out, 32 - copyLen, copyLen)
            return out
        }

        fun base64UrlEncode(bytes: ByteArray): String =
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

        fun base64UrlDecode(text: String): ByteArray {
            val padded = text.trim()
                .replace('-', '+')
                .replace('_', '/')
                .let { s ->
                    val mod = s.length % 4
                    if (mod == 0) s else s + "====".substring(mod)
                }
            return Base64.decode(padded, Base64.DEFAULT)
        }

        fun keyFingerprint(jwk: PublicKeyJwk): String {
            val combined = "${jwk.x}.${jwk.y}"
            return if (combined.length >= 18) {
                "${combined.substring(0, 6)}-${combined.substring(6, 12)}-${combined.takeLast(6)}".uppercase()
            } else {
                combined.uppercase()
            }
        }

        fun encodeEncryptedEnvelope(text: String, replyTo: ReplyQuote?): String {
            if (replyTo == null) return text
            val json = JSONObject().apply {
                put("v", 2)
                put("text", text)
                put("replyTo", JSONObject().apply {
                    put("id", replyTo.id)
                    put("senderName", replyTo.senderName)
                    put("snippet", replyTo.snippet)
                })
            }
            return "$E2EE_ENVELOPE_PREFIX$json"
        }

        fun decodeEncryptedEnvelope(plaintext: String): EncryptedEnvelopeResult {
            if (!plaintext.startsWith(E2EE_ENVELOPE_PREFIX)) {
                return EncryptedEnvelopeResult(text = plaintext)
            }
            return try {
                val obj = JSONObject(plaintext.removePrefix(E2EE_ENVELOPE_PREFIX))
                val text = obj.optString("text", "")
                val replyObj = obj.optJSONObject("replyTo")
                val reply = if (replyObj != null && replyObj.optString("id").isNotBlank()) {
                    ReplyQuote(
                        id = replyObj.optString("id"),
                        senderName = replyObj.optString("senderName"),
                        snippet = replyObj.optString("snippet")
                    )
                } else null
                EncryptedEnvelopeResult(text = text, replyTo = reply)
            } catch (_: Exception) {
                EncryptedEnvelopeResult(text = plaintext)
            }
        }

        fun encodeGifMessage(url: String, preview: String?, title: String): String {
            val obj = JSONObject().apply {
                put("url", url)
                if (!preview.isNullOrBlank() && preview != url) put("preview", preview)
                if (title.isNotBlank()) put("title", title.take(80))
            }
            return "$GIF_PAYLOAD_PREFIX$obj"
        }

        fun parseGifMessage(text: String?): GifPayload? {
            if (text.isNullOrBlank() || !text.startsWith(GIF_PAYLOAD_PREFIX)) return null
            return try {
                val obj = JSONObject(text.removePrefix(GIF_PAYLOAD_PREFIX))
                val url = obj.optString("url")
                if (!url.startsWith("https://", ignoreCase = true)) return null
                GifPayload(
                    url = url,
                    preview = obj.optString("preview").takeIf { it.isNotBlank() },
                    title = obj.optString("title").takeIf { it.isNotBlank() }
                )
            } catch (_: Exception) {
                null
            }
        }

        fun formatMessagePreviewText(text: String?): String {
            if (text.isNullOrBlank()) return ""
            val gif = parseGifMessage(text)
            if (gif != null) return if (!gif.title.isNullOrBlank()) "GIF · ${gif.title}" else "GIF"
            return text
        }

        fun publicJwkToMap(jwk: PublicKeyJwk): Map<String, Any> = mapOf(
            "kty" to "EC",
            "crv" to "P-256",
            "x" to jwk.x,
            "y" to jwk.y,
            "ext" to true,
            "key_ops" to emptyList<String>()
        )

        fun syncedJwkToMap(jwk: SyncedPrivateKeyJwk): Map<String, Any> = mapOf(
            "kty" to "EC",
            "crv" to "P-256",
            "x" to jwk.x,
            "y" to jwk.y,
            "d" to jwk.d,
            "ext" to true,
            "key_ops" to listOf("deriveKey", "deriveBits")
        )

        fun mapToPublicJwk(raw: Any?): PublicKeyJwk? {
            val map = raw as? Map<*, *> ?: return null
            val x = map["x"] as? String ?: return null
            val y = map["y"] as? String ?: return null
            if (x.isBlank() || y.isBlank()) return null
            return PublicKeyJwk(kty = "EC", crv = "P-256", x = x, y = y)
        }

        fun mapToSyncedJwk(raw: Any?): SyncedPrivateKeyJwk? {
            val map = raw as? Map<*, *> ?: return null
            val x = map["x"] as? String ?: return null
            val y = map["y"] as? String ?: return null
            val d = map["d"] as? String ?: return null
            if (x.isBlank() || y.isBlank() || d.isBlank()) return null
            return SyncedPrivateKeyJwk(kty = "EC", crv = "P-256", x = x, y = y, d = d)
        }

        fun publicJwkToJson(jwk: PublicKeyJwk): JSONObject = JSONObject().apply {
            put("kty", "EC")
            put("crv", "P-256")
            put("x", jwk.x)
            put("y", jwk.y)
            put("ext", true)
            put("key_ops", JSONArray())
        }

        fun syncedJwkToJson(jwk: SyncedPrivateKeyJwk): JSONObject = JSONObject().apply {
            put("kty", "EC")
            put("crv", "P-256")
            put("x", jwk.x)
            put("y", jwk.y)
            put("d", jwk.d)
            put("ext", true)
            put("key_ops", JSONArray(listOf("deriveKey", "deriveBits")))
        }

        fun jsonToPublicJwk(obj: JSONObject): PublicKeyJwk? {
            val x = obj.optString("x")
            val y = obj.optString("y")
            if (x.isBlank() || y.isBlank()) return null
            return PublicKeyJwk(kty = "EC", crv = "P-256", x = x, y = y)
        }

        fun jsonToSyncedJwk(obj: JSONObject): SyncedPrivateKeyJwk? {
            val x = obj.optString("x")
            val y = obj.optString("y")
            val d = obj.optString("d")
            if (x.isBlank() || y.isBlank() || d.isBlank()) return null
            return SyncedPrivateKeyJwk(kty = "EC", crv = "P-256", x = x, y = y, d = d)
        }
    }
}
