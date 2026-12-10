package com.example.data

import android.content.Context
import android.util.Log
import com.example.crypto.ActiveIdentityKeys
import com.example.crypto.E2eeCryptoManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AirHubRepository(
    context: Context,
    val crypto: E2eeCryptoManager
) {
    private val appContext = context.applicationContext
    val db: FirebaseFirestore get() = FirebaseProvider.db(appContext)

    fun observeUserProfile(uid: String): Flow<UserPublicProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { if (it.exists()) snapshotToUser(it) else null }
            .catch { err ->
                handleFirestoreError(err, OperationType.GET, "users/$uid")
                emit(null)
            }

    fun observePrivateSettings(uid: String): Flow<UserPrivateAccount?> =
        db.collection("users").document(uid).collection("private").document("settings")
            .snapshots()
            .map { if (it.exists()) snapshotToPrivateAccount(it) else null }
            .catch { err ->
                handleFirestoreError(err, OperationType.GET, "users/$uid/private/settings")
                emit(null)
            }

    fun observeDirectoryUsers(limitCount: Long = 200L): Flow<List<UserPublicProfile>> =
        db.collection("users").limit(limitCount)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { snapshotToUser(it) } }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, "users")
                emit(emptyList())
            }

    fun observeSharedPhones(myUid: String): Flow<List<PhoneShareGrant>> = flow {
        val f1 = db.collection("sharedPhones").whereEqualTo("ownerId", myUid).snapshots()
        val f2 = db.collection("sharedPhones").whereEqualTo("viewerUid", myUid).snapshots()
        emitAll(
            combine(f1, f2) { s1, s2 ->
                val map = LinkedHashMap<String, PhoneShareGrant>()
                for (doc in s1.documents + s2.documents) {
                    snapshotToPhoneGrant(doc)?.let { map[it.id] = it }
                }
                map.values.toList()
            }.catch { err ->
                handleFirestoreError(err, OperationType.LIST, "sharedPhones")
                emit(emptyList())
            }
        )
    }

    fun observeStatuses(): Flow<List<StatusUpdateDoc>> =
        db.collection("statuses")
            .whereEqualTo("isPublic", true)
            .limit(100)
            .snapshots()
            .map { snap ->
                val now = System.currentTimeMillis()
                snap.documents.mapNotNull { snapshotToStatus(it) }
                    .filter { it.expiresAtMs > now }
                    .sortedByDescending { it.createdAtMs }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, "statuses")
                emit(emptyList())
            }

    suspend fun searchUsersByQuery(rawQuery: String): List<UserPublicProfile> {
        val clean = rawQuery.trim().lowercase()
        if (clean.isBlank()) return emptyList()
        return try {
            val snap = db.collection("users").limit(250).get().await()
            snap.documents.mapNotNull { snapshotToUser(it) }.filter { u ->
                u.uid.lowercase() == clean ||
                    u.handle.lowercase().contains(clean) ||
                    u.displayName.lowercase().contains(clean) ||
                    u.company.lowercase().contains(clean) ||
                    u.role.lowercase().contains(clean)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            emptyList()
        }
    }

    suspend fun fetchUserByUid(uid: String): UserPublicProfile? {
        return try {
            val snap = db.collection("users").document(uid).get().await()
            if (snap.exists()) snapshotToUser(snap) else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun createUserAccountDocs(
        uid: String,
        email: String,
        displayName: String,
        handle: String,
        accountType: AccountType,
        role: String,
        company: String,
        industry: String,
        skills: List<String>,
        website: String,
        openToCollab: Boolean,
        location: String,
        bio: String,
        avatarUrl: String?,
        accentColor: String,
        keys: ActiveIdentityKeys
    ) {
        val cleanName = displayName.trim().take(BlueprintLimits.DISPLAY_NAME_MAX)
        require(cleanName.isNotBlank()) { "Display name is required" }
        val cleanHandle = FirebaseProvider.normalizeHandle(handle, cleanName)
        val cleanAccent = if (BlueprintLimits.ACCENT_COLOR_PATTERN.matches(accentColor)) accentColor else "#10B981"
        val cleanSkills = skills.map { it.trim().take(BlueprintLimits.SKILL_MAX) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(BlueprintLimits.SKILLS_MAX_COUNT)

        val isSuperAdmin = FirebaseProvider.isSuperAdminEmail(email)
        val publicDoc = hashMapOf<String, Any>(
            "uid" to uid,
            "displayName" to cleanName,
            "handle" to cleanHandle,
            "accountType" to accountType.wireValue,
            "role" to role.trim().take(BlueprintLimits.ROLE_MAX),
            "company" to company.trim().take(BlueprintLimits.COMPANY_MAX),
            "industry" to industry.trim().take(BlueprintLimits.INDUSTRY_MAX),
            "skills" to cleanSkills,
            "website" to website.trim().take(BlueprintLimits.WEBSITE_MAX),
            "openToCollab" to openToCollab,
            "location" to location.trim().take(BlueprintLimits.LOCATION_MAX),
            "bio" to bio.trim().take(BlueprintLimits.BIO_MAX),
            "availability" to AvailabilityStatus.AVAILABLE.wireValue,
            "accentColor" to cleanAccent,
            "isGuest" to false,
            "phoneVerified" to false,
            "accountStatus" to "active",
            "publicKeyJwk" to E2eeCryptoManager.publicJwkToMap(keys.publicKeyJwk),
            "publicKeyHistory" to listOf(E2eeCryptoManager.publicJwkToMap(keys.publicKeyJwk)),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!avatarUrl.isNullOrBlank() && avatarUrl.length <= BlueprintLimits.AVATAR_URL_MAX) {
            publicDoc["avatarUrl"] = avatarUrl.trim()
        }
        if (isSuperAdmin) {
            publicDoc["verifiedBadge"] = BadgeTier.GOLD.wireValue
            publicDoc["badgePerks"] = BadgeTier.GOLD.defaultPerks
            publicDoc["badgeGrantedBy"] = uid
        }

        val privateDoc = hashMapOf<String, Any>(
            "uid" to uid,
            "email" to email.ifBlank { "$uid@airhub.app" },
            "phoneVerificationRequested" to false,
            "accountStatus" to "active",
            "relayOnlyMode" to false,
            "autoReconnect" to true,
            "chatTheme" to "slate",
            "e2eeSyncedKey" to E2eeCryptoManager.syncedJwkToMap(keys.syncedKeyJwk),
            "e2eeKeyHistory" to listOf(E2eeCryptoManager.syncedJwkToMap(keys.syncedKeyJwk)),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("users").document(uid).set(publicDoc).await()
        db.collection("users").document(uid).collection("private").document("settings").set(privateDoc).await()
    }

    suspend fun updateMyPublicProfile(uid: String, fields: Map<String, Any>) {
        val sanitized = HashMap<String, Any>(fields)
        sanitized["updatedAt"] = FieldValue.serverTimestamp()
        db.collection("users").document(uid).update(sanitized).await()
    }

    suspend fun updatePrivateSettings(uid: String, fields: Map<String, Any>) {
        val sanitized = HashMap<String, Any>(fields)
        sanitized["uid"] = uid
        sanitized["updatedAt"] = FieldValue.serverTimestamp()
        db.collection("users").document(uid).collection("private").document("settings")
            .set(sanitized, SetOptions.merge()).await()
    }

    suspend fun syncKeysWithCloud(uid: String, email: String, cloudPriv: UserPrivateAccount?, cloudPub: UserPublicProfile?): ActiveIdentityKeys {
        val localKeys = crypto.loadStoredIdentityKeyPair(uid)
        val cloudSynced = cloudPriv?.e2eeSyncedKey
        val cloudHistory = cloudPriv?.e2eeKeyHistory.orEmpty()

        if (cloudSynced != null) {
            val active = if (localKeys == null) {
                crypto.importSyncedPrivateKeyJwk(uid, cloudSynced, cloudHistory)
            } else {
                crypto.cacheLocalKeyRing(uid, listOf(cloudSynced) + cloudHistory)
                if (localKeys.publicKeyJwk.x != cloudSynced.x && cloudPub?.publicKeyJwk?.x == cloudSynced.x) {
                    crypto.importSyncedPrivateKeyJwk(uid, cloudSynced, cloudHistory)
                } else localKeys
            }
            return active
        }

        val generatedOrLocal = localKeys ?: crypto.generateAndStoreIdentityKeyPair(uid)
        runCatching {
            val historyMaps = crypto.loadAllLocalIdentityKeys(uid).map { E2eeCryptoManager.syncedJwkToMap(it.syncedKeyJwk) }
            updatePrivateSettings(
                uid,
                mapOf(
                    "email" to email.ifBlank { "$uid@airhub.app" },
                    "e2eeSyncedKey" to E2eeCryptoManager.syncedJwkToMap(generatedOrLocal.syncedKeyJwk),
                    "e2eeKeyHistory" to historyMaps
                )
            )
            if (cloudPub != null && cloudPub.publicKeyJwk.x != generatedOrLocal.publicKeyJwk.x) {
                val pubHist = crypto.dedupePublicKeys(listOf(generatedOrLocal.publicKeyJwk) + cloudPub.publicKeyHistory)
                updateMyPublicProfile(
                    uid,
                    mapOf(
                        "publicKeyJwk" to E2eeCryptoManager.publicJwkToMap(generatedOrLocal.publicKeyJwk),
                        "publicKeyHistory" to pubHist.map { E2eeCryptoManager.publicJwkToMap(it) }
                    )
                )
            }
        }
        return generatedOrLocal
    }

    suspend fun rotateIdentityKeyPair(uid: String, currentProfile: UserPublicProfile, currentPrivate: UserPrivateAccount?): ActiveIdentityKeys {
        val next = crypto.generateAndStoreIdentityKeyPair(uid)
        val allPrivs = crypto.dedupeSyncedPrivateKeys(
            listOf(next.syncedKeyJwk) +
                listOfNotNull(currentPrivate?.e2eeSyncedKey) +
                (currentPrivate?.e2eeKeyHistory.orEmpty())
        )
        val allPubs = crypto.dedupePublicKeys(
            listOf(next.publicKeyJwk) + listOf(currentProfile.publicKeyJwk) + currentProfile.publicKeyHistory
        )
        updateMyPublicProfile(
            uid,
            mapOf(
                "publicKeyJwk" to E2eeCryptoManager.publicJwkToMap(next.publicKeyJwk),
                "publicKeyHistory" to allPubs.map { E2eeCryptoManager.publicJwkToMap(it) }
            )
        )
        updatePrivateSettings(
            uid,
            mapOf(
                "e2eeSyncedKey" to E2eeCryptoManager.syncedJwkToMap(next.syncedKeyJwk),
                "e2eeKeyHistory" to allPrivs.map { E2eeCryptoManager.syncedJwkToMap(it) }
            )
        )
        return next
    }

    suspend fun grantPhoneShare(ownerUid: String, viewerUid: String, phoneNumber: String) {
        val docId = "${ownerUid}__${viewerUid}"
        db.collection("sharedPhones").document(docId).set(
            mapOf(
                "id" to docId,
                "ownerId" to ownerUid,
                "viewerUid" to viewerUid,
                "phoneNumber" to phoneNumber.trim().take(BlueprintLimits.PHONE_MAX),
                "grantedAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun revokePhoneShare(ownerUid: String, viewerUid: String) {
        val docId = "${ownerUid}__${viewerUid}"
        db.collection("sharedPhones").document(docId).delete().await()
    }

    suspend fun requestPhoneVerification(uid: String, phoneNumber: String) {
        val clean = phoneNumber.trim().take(BlueprintLimits.PHONE_MAX)
        require(BlueprintLimits.PHONE_PATTERN.matches(clean)) { "Please enter a valid E.164 phone number" }
        updatePrivateSettings(
            uid,
            mapOf("phoneNumber" to clean, "phoneVerificationRequested" to true)
        )
        updateMyPublicProfile(uid, mapOf("phoneVerificationRequested" to true))
    }

    suspend fun grantUserBadge(targetUid: String, tier: BadgeTier, perks: List<String>, grantedByUid: String) {
        val update = if (tier == BadgeTier.NONE) {
            mapOf(
                "verifiedBadge" to "none",
                "badgePerks" to emptyList<String>(),
                "badgeGrantedBy" to grantedByUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "verifiedBadge" to tier.wireValue,
                "badgePerks" to perks.ifEmpty { tier.defaultPerks },
                "badgeGrantedBy" to grantedByUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        db.collection("users").document(targetUid).update(update).await()
    }

    suspend fun adminApprovePhoneVerification(targetUid: String, phoneNumber: String) {
        val clean = phoneNumber.trim().take(BlueprintLimits.PHONE_MAX)
        require(BlueprintLimits.PHONE_PATTERN.matches(clean)) { "Invalid phone number" }
        val now = System.currentTimeMillis()
        db.collection("users").document(targetUid).collection("private").document("settings").update(
            mapOf(
                "phoneNumber" to clean,
                "phoneVerifiedAtMs" to now,
                "phoneVerificationRequested" to false,
                "accountStatus" to "active",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("users").document(targetUid).update(
            mapOf(
                "phoneVerified" to true,
                "phoneVerificationRequested" to false,
                "accountStatus" to "active",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun createStatusUpdate(author: UserPublicProfile, text: String, bgColor: String): StatusUpdateDoc {
        val clean = text.trim().take(280)
        require(clean.isNotBlank()) { "Status text cannot be empty" }
        val statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val safeBg = if (BlueprintLimits.ACCENT_COLOR_PATTERN.matches(bgColor)) bgColor else "#1DAB61"
        val expiresAt = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
        val payload = hashMapOf<String, Any>(
            "id" to statusId,
            "authorId" to author.uid,
            "authorName" to author.displayName.take(BlueprintLimits.DISPLAY_NAME_MAX),
            "text" to clean,
            "bgColor" to safeBg,
            "isPublic" to true,
            "expiresAtMs" to expiresAt,
            "createdAt" to FieldValue.serverTimestamp()
        )
        author.avatarUrl?.takeIf { it.isNotBlank() && it.length <= BlueprintLimits.AVATAR_URL_MAX }?.let {
            payload["authorAvatarUrl"] = it
        }
        if (author.verifiedBadge != BadgeTier.NONE) {
            payload["authorBadge"] = author.verifiedBadge.wireValue
        }
        db.collection("statuses").document(statusId).set(payload).await()
        return StatusUpdateDoc(
            id = statusId,
            authorId = author.uid,
            authorName = author.displayName,
            authorAvatarUrl = author.avatarUrl,
            authorBadge = author.verifiedBadge,
            text = clean,
            bgColor = safeBg,
            isPublic = true,
            expiresAtMs = expiresAt,
            createdAtMs = System.currentTimeMillis()
        )
    }

    suspend fun deleteStatusUpdate(statusId: String) {
        db.collection("statuses").document(statusId).delete().await()
    }

    companion object {
        private const val TAG = "AirHubRepository"

        fun snapshotToUser(doc: DocumentSnapshot): UserPublicProfile? {
            val uid = doc.getString("uid")?.takeIf { it.isNotBlank() } ?: doc.id
            val displayName = doc.getString("displayName") ?: return null
            val handle = doc.getString("handle") ?: "@user"
            val pubJwk = E2eeCryptoManager.mapToPublicJwk(doc.get("publicKeyJwk")) ?: PublicKeyJwk()
            val hist = (doc.get("publicKeyHistory") as? List<*>)?.mapNotNull { E2eeCryptoManager.mapToPublicJwk(it) }.orEmpty()
            val skills = (doc.get("skills") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val perks = (doc.get("badgePerks") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            return UserPublicProfile(
                uid = uid,
                displayName = displayName,
                handle = handle,
                accountType = AccountType.fromWire(doc.getString("accountType")),
                role = doc.getString("role").orEmpty(),
                company = doc.getString("company").orEmpty(),
                industry = doc.getString("industry").orEmpty(),
                skills = skills,
                website = doc.getString("website").orEmpty(),
                openToCollab = doc.getBoolean("openToCollab") == true,
                location = doc.getString("location").orEmpty(),
                bio = doc.getString("bio").orEmpty(),
                availability = AvailabilityStatus.fromWire(doc.getString("availability")),
                avatarUrl = doc.getString("avatarUrl")?.takeIf { it.isNotBlank() },
                accentColor = doc.getString("accentColor") ?: "#10B981",
                verifiedBadge = BadgeTier.fromWire(doc.getString("verifiedBadge")),
                badgePerks = perks,
                badgeGrantedBy = doc.getString("badgeGrantedBy"),
                isGuest = doc.getBoolean("isGuest") == true,
                guestExpiresAtMs = (doc.get("guestExpiresAtMs") as? Number)?.toLong(),
                phoneVerified = doc.getBoolean("phoneVerified") == true,
                phoneVerificationRequested = doc.getBoolean("phoneVerificationRequested") == true,
                accountStatus = doc.getString("accountStatus") ?: "active",
                publicKeyJwk = pubJwk,
                publicKeyHistory = hist,
                createdAtMs = extractMs(doc.get("createdAt")),
                updatedAtMs = extractMs(doc.get("updatedAt"))
            )
        }

        fun snapshotToPrivateAccount(doc: DocumentSnapshot): UserPrivateAccount? {
            val uid = doc.getString("uid")?.takeIf { it.isNotBlank() } ?: return null
            val synced = E2eeCryptoManager.mapToSyncedJwk(doc.get("e2eeSyncedKey"))
            val hist = (doc.get("e2eeKeyHistory") as? List<*>)?.mapNotNull { E2eeCryptoManager.mapToSyncedJwk(it) }.orEmpty()
            return UserPrivateAccount(
                uid = uid,
                email = doc.getString("email").orEmpty(),
                phoneNumber = doc.getString("phoneNumber").orEmpty(),
                phoneVerifiedAtMs = (doc.get("phoneVerifiedAtMs") as? Number)?.toLong(),
                phoneDeadlineAtMs = (doc.get("phoneDeadlineAtMs") as? Number)?.toLong(),
                phoneVerificationRequested = doc.getBoolean("phoneVerificationRequested") == true,
                accountStatus = doc.getString("accountStatus") ?: "active",
                suspendedAtMs = (doc.get("suspendedAtMs") as? Number)?.toLong(),
                suspensionEmailSentAtMs = (doc.get("suspensionEmailSentAtMs") as? Number)?.toLong(),
                relayOnlyMode = doc.getBoolean("relayOnlyMode") == true,
                autoReconnect = doc.getBoolean("autoReconnect") != false,
                chatTheme = doc.getString("chatTheme") ?: "slate",
                e2eeSyncedKey = synced,
                e2eeKeyHistory = hist,
                updatedAtMs = extractMs(doc.get("updatedAt"))
            )
        }

        fun snapshotToPhoneGrant(doc: DocumentSnapshot): PhoneShareGrant? {
            val ownerId = doc.getString("ownerId") ?: return null
            val viewerUid = doc.getString("viewerUid") ?: return null
            val phone = doc.getString("phoneNumber") ?: return null
            return PhoneShareGrant(
                id = doc.getString("id") ?: doc.id,
                ownerId = ownerId,
                viewerUid = viewerUid,
                phoneNumber = phone,
                grantedAtMs = (doc.get("grantedAtMs") as? Number)?.toLong() ?: extractMs(doc.get("updatedAt"))
            )
        }

        fun snapshotToStatus(doc: DocumentSnapshot): StatusUpdateDoc? {
            val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
            val authorId = doc.getString("authorId") ?: return null
            val text = doc.getString("text") ?: return null
            return StatusUpdateDoc(
                id = id,
                authorId = authorId,
                authorName = doc.getString("authorName") ?: "AirHub User",
                authorAvatarUrl = doc.getString("authorAvatarUrl"),
                authorBadge = BadgeTier.fromWire(doc.getString("authorBadge")),
                text = text,
                bgColor = doc.getString("bgColor") ?: "#1DAB61",
                isPublic = doc.getBoolean("isPublic") != false,
                expiresAtMs = (doc.get("expiresAtMs") as? Number)?.toLong() ?: 0L,
                createdAtMs = extractMs(doc.get("createdAt"))
            )
        }

        fun extractMs(raw: Any?): Long = when (raw) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> 0L
        }
    }
}
