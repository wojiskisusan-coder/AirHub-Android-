package com.example.data

import javax.crypto.SecretKey

const val SUPER_ADMIN_EMAIL = "mahmudnil48@gmail.com"
const val GUEST_SESSION_TTL_MS = 2L * 60L * 60L * 1000L
const val PHONE_VERIFICATION_GRACE_MS = 3L * 24L * 60L * 60L * 1000L

object BlueprintLimits {
    const val DISPLAY_NAME_MAX = 60
    const val HANDLE_MAX = 32
    const val ROLE_MAX = 60
    const val COMPANY_MAX = 60
    const val INDUSTRY_MAX = 48
    const val SKILL_MAX = 32
    const val SKILLS_MAX_COUNT = 12
    const val WEBSITE_MAX = 160
    const val LOCATION_MAX = 60
    const val BIO_MAX = 240
    const val LAST_PREVIEW_MAX = 140
    const val CIPHERTEXT_MAX = 12000
    const val GROUP_NAME_MAX = 60
    const val GROUP_DESC_MAX = 240
    const val ATTACHMENT_NAME_MAX = 180
    const val ATTACHMENT_MIME_MAX = 96
    const val ATTACHMENT_MAX_BYTES = 104_857_600L // 100 MB
    const val AVATAR_URL_MAX = 220_000
    const val PHONE_MAX = 24
    val HANDLE_PATTERN = Regex("^@[a-zA-Z0-9_]{1,31}$")
    val ACCENT_COLOR_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")
    val PHONE_PATTERN = Regex("^\\+?[0-9\\s\\-()]{6,22}$")
}

enum class AvailabilityStatus(val wireValue: String, val label: String) {
    AVAILABLE("available", "Available"),
    IN_CALL("in-call", "In a call"),
    BUSY("busy", "Busy"),
    AWAY("away", "Away");

    companion object {
        fun fromWire(value: String?): AvailabilityStatus =
            entries.firstOrNull { it.wireValue == value } ?: AVAILABLE
    }
}

enum class AccountType(val wireValue: String, val label: String) {
    PERSONAL("personal", "Personal"),
    HYBRID("hybrid", "Hybrid Pro"),
    ENTERPRISE("enterprise", "Enterprise");

    companion object {
        fun fromWire(value: String?): AccountType =
            entries.firstOrNull { it.wireValue == value } ?: PERSONAL
    }
}

enum class BadgeTier(
    val wireValue: String,
    val label: String,
    val shortLabel: String,
    val tagline: String,
    val defaultPerks: List<String>
) {
    NONE("none", "Standard", "Standard", "", emptyList()),
    GOLD(
        "gold",
        "Official Gold Verified",
        "Gold Verified",
        "Executive authority, super-admin perks & highest trust tier",
        listOf(
            "Official Authority Seal",
            "Priority Mesh & TURN Relay",
            "12-Participant HD Calls",
            "Unlimited Groups & Communities",
            "Custom Branded Pro Card"
        )
    ),
    SILVER(
        "silver",
        "Pro Silver Verified",
        "Silver Verified",
        "Verified hybrid professional & community builder",
        listOf(
            "Verified Pro Seal",
            "Priority Call Routing",
            "8-Participant Group Calls",
            "Community Host Tools"
        )
    ),
    BLUE(
        "blue",
        "Trusted Blue Verified",
        "Blue Verified",
        "Authentic identity & cross-device encrypted trust badge",
        listOf(
            "Authentic Identity Seal",
            "Multi-Device Key Sync",
            "HD Video & Screen Share"
        )
    );

    companion object {
        fun fromWire(value: String?): BadgeTier =
            entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

enum class AirHubThemeId(val wireId: String, val firestoreTheme: String, val label: String, val isLightSurface: Boolean) {
    DEFAULT("default", "slate", "Default", true),
    EMERALD("emerald", "forest", "Emerald", true),
    OCEAN("ocean", "ocean", "Ocean", true),
    SUNSET("sunset", "warm", "Sunset", true),
    MIDNIGHT("midnight", "midnight", "Midnight", false),
    ROSE("rose", "cobalt", "Rose", true);

    companion object {
        fun fromAny(value: String?): AirHubThemeId = when (value?.lowercase()) {
            "default", "slate" -> DEFAULT
            "emerald", "forest" -> EMERALD
            "ocean" -> OCEAN
            "sunset", "warm" -> SUNSET
            "midnight" -> MIDNIGHT
            "rose", "cobalt" -> ROSE
            else -> DEFAULT
        }
    }
}

enum class CallBackgroundId(val wireId: String, val label: String) {
    SPATIAL("spatial", "Spatial Nebula"),
    TELEGRAM_PATTERN("telegram-pattern", "Pattern Mesh"),
    AURORA_MESH("aurora-mesh", "Aurora Glow"),
    OBSIDIAN_GRID("obsidian-grid", "Obsidian Studio");

    companion object {
        fun fromWire(value: String?): CallBackgroundId =
            entries.firstOrNull { it.wireId == value } ?: TELEGRAM_PATTERN
    }
}

data class VrtPrefs(
    val enabled: Boolean = true,
    val durationMs: Int = 550,
    val intervalMs: Int = 3200,
    val opacityFade: Boolean = true
) {
    val clampedDurationMs: Int get() = durationMs.coerceIn(450, 650)
    val clampedIntervalMs: Int get() = intervalMs.coerceIn(1800, 7000)
}

enum class VrtDotTone { GREEN, RED, AMBER, SLATE, PRIMARY }

data class VrtStatusItem(
    val id: String,
    val dotTone: VrtDotTone? = null,
    val text: String,
    val showShieldBadge: Boolean = false
)

data class PublicKeyJwk(
    val kty: String = "EC",
    val crv: String = "P-256",
    val x: String = "",
    val y: String = "",
    val ext: Boolean = true,
    val keyOps: List<String> = emptyList()
)

data class SyncedPrivateKeyJwk(
    val kty: String = "EC",
    val crv: String = "P-256",
    val x: String = "",
    val y: String = "",
    val d: String = "",
    val ext: Boolean = true,
    val keyOps: List<String> = listOf("deriveKey", "deriveBits")
)

data class UserPublicProfile(
    val uid: String = "",
    val displayName: String = "",
    val handle: String = "",
    val accountType: AccountType = AccountType.PERSONAL,
    val role: String = "",
    val company: String = "",
    val industry: String = "",
    val skills: List<String> = emptyList(),
    val website: String = "",
    val openToCollab: Boolean = false,
    val location: String = "",
    val bio: String = "",
    val availability: AvailabilityStatus = AvailabilityStatus.AVAILABLE,
    val avatarUrl: String? = null,
    val accentColor: String = "#10B981",
    val verifiedBadge: BadgeTier = BadgeTier.NONE,
    val badgePerks: List<String> = emptyList(),
    val badgeGrantedBy: String? = null,
    val isGuest: Boolean = false,
    val guestExpiresAtMs: Long? = null,
    val phoneVerified: Boolean = false,
    val phoneVerificationRequested: Boolean = false,
    val accountStatus: String = "active",
    val publicKeyJwk: PublicKeyJwk = PublicKeyJwk(),
    val publicKeyHistory: List<PublicKeyJwk> = emptyList(),
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class UserPrivateAccount(
    val uid: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val phoneVerifiedAtMs: Long? = null,
    val phoneDeadlineAtMs: Long? = null,
    val phoneVerificationRequested: Boolean = false,
    val accountStatus: String = "active",
    val suspendedAtMs: Long? = null,
    val suspensionEmailSentAtMs: Long? = null,
    val relayOnlyMode: Boolean = false,
    val autoReconnect: Boolean = true,
    val chatTheme: String = "slate",
    val e2eeSyncedKey: SyncedPrivateKeyJwk? = null,
    val e2eeKeyHistory: List<SyncedPrivateKeyJwk> = emptyList(),
    val updatedAtMs: Long = 0L
)

data class PhoneShareGrant(
    val id: String = "",
    val ownerId: String = "",
    val viewerUid: String = "",
    val phoneNumber: String = "",
    val grantedAtMs: Long = 0L
)

data class ReplyQuote(
    val id: String = "",
    val senderName: String = "",
    val snippet: String = ""
)

data class ConversationDoc(
    val id: String = "",
    val participantA: String = "",
    val participantB: String = "",
    val participants: List<String> = emptyList(),
    val lastMessagePreview: String = "",
    val requestStatus: String? = null, // pending | accepted | declined | null
    val requesterId: String? = null,
    val recipientId: String? = null,
    val messageCount: Int = 0,
    val acceptedAtMs: Long? = null,
    val typingAUntil: Long = 0L,
    val typingBUntil: Long = 0L,
    val recordingAUntil: Long = 0L,
    val recordingBUntil: Long = 0L,
    val pinnedMessageId: String? = null,
    val pinnedPreview: String? = null,
    val pinnedByUid: String? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class AttachmentMeta(
    val id: String = "",
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = 0L,
    val bytesTransferred: Long = 0L,
    val progress: Int = 0,
    val status: String = "uploading", // uploading | complete | error
    val fileUrl: String? = null,
    val attachmentIv: String? = null,
    val speedBps: Long = 0L,
    val errorMessage: String? = null,
    val localTempPath: String? = null
)

data class DecryptedMessage(
    val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val recipientId: String = "",
    val text: String = "",
    val replyTo: ReplyQuote? = null,
    val reactions: Map<String, String> = emptyMap(),
    val editedAtMs: Long? = null,
    val forwardedFrom: String? = null,
    val encrypted: Boolean = true,
    val decryptionError: Boolean = false,
    val decryptionAesKey: SecretKey? = null,
    val decryptionKeyTag: String? = null,
    val createdAtMs: Long = 0L,
    val attachment: AttachmentMeta? = null
)

data class GroupPermissions(
    val sendMessages: Boolean = true,
    val sendMedia: Boolean = true,
    val addMembers: Boolean = false,
    val pinMessages: Boolean = false
)

data class GroupDoc(
    val id: String = "",
    val name: String = "",
    val kind: String = "group", // group | community
    val description: String = "",
    val category: String = "",
    val photoUrl: String? = null,
    val accentColor: String = "#10B981",
    val ownerId: String = "",
    val adminIds: List<String> = emptyList(),
    val memberIds: List<String> = emptyList(),
    val isPublic: Boolean = false,
    val lastMessagePreview: String = "",
    val groupKey: String = "",
    val pinnedMessageId: String? = null,
    val pinnedPreview: String? = null,
    val pinnedByUid: String? = null,
    val permissions: GroupPermissions = GroupPermissions(),
    val slowModeSec: Int = 0,
    val restrictedMemberIds: List<String> = emptyList(),
    val bannedIds: List<String> = emptyList(),
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class DecryptedGroupMessage(
    val id: String = "",
    val groupId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatarUrl: String? = null,
    val senderBadge: BadgeTier = BadgeTier.NONE,
    val text: String = "",
    val replyTo: ReplyQuote? = null,
    val reactions: Map<String, String> = emptyMap(),
    val editedAtMs: Long? = null,
    val forwardedFrom: String? = null,
    val encrypted: Boolean = true,
    val decryptionError: Boolean = false,
    val createdAtMs: Long = 0L,
    val attachment: AttachmentMeta? = null
)

data class CallSessionDoc(
    val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val participantIds: List<String> = emptyList(),
    val activeParticipantIds: List<String> = emptyList(),
    val isGroupCall: Boolean = false,
    val groupId: String? = null,
    val groupName: String? = null,
    val roomToken: String = "",
    val callerStreamToken: String = "",
    val calleeStreamToken: String = "",
    val mode: String = "audio", // audio | video
    val status: String = "ringing", // ringing | active | ended
    val endReason: String? = null,
    val expiresAtMs: Long = 0L,
    val relayOnly: Boolean = false,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class CallTransportStats(
    val state: String = "idle", // idle | connecting | connected | reconnecting | relay-active | error
    val relayed: Boolean? = null,
    val rttMs: Int? = null,
    val lossRate: Float? = null,
    val outgoingKbps: Int? = null,
    val statusLabel: String = "Connecting…",
    val connectedPeerCount: Int = 0
)

data class RemotePeerState(
    val uid: String,
    val connectionState: String = "connecting",
    val relayed: Boolean = false,
    val micMuted: Boolean = false,
    val camMuted: Boolean = false,
    val screenSharing: Boolean = false,
    val hasVideoTrack: Boolean = false,
    val hasAudioTrack: Boolean = false,
    val mediaVersion: Int = 0
)

data class StatusUpdateDoc(
    val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String? = null,
    val authorBadge: BadgeTier = BadgeTier.NONE,
    val text: String = "",
    val bgColor: String = "#1DAB61",
    val isPublic: Boolean = true,
    val expiresAtMs: Long = 0L,
    val createdAtMs: Long = 0L
)

data class ConversationTrustState(
    val isUnverified: Boolean,
    val isPendingIncoming: Boolean,
    val isPendingOutgoing: Boolean,
    val isDeclined: Boolean,
    val canSendMessages: Boolean,
    val canCall: Boolean,
    val needsRequestFirst: Boolean,
    val peerHasBadge: Boolean
)

data class GifItem(
    val id: String,
    val title: String,
    val previewUrl: String,
    val gifUrl: String,
    val category: String = ""
)

data class ChatListFilterState(
    val chip: String = "all", // all | unread | direct | groups | verified
    val query: String = ""
)

data class DirectChatRow(
    val convId: String,
    val conv: ConversationDoc?,
    val peer: UserPublicProfile,
    val lastMsg: DecryptedMessage?,
    val activityMs: Long,
    val isOnline: Boolean,
    val activity: String, // idle | typing | recording
    val unread: Int,
    val pinned: Boolean
)

data class GroupChatRow(
    val group: GroupDoc,
    val lastMsg: DecryptedGroupMessage?,
    val activityMs: Long,
    val unread: Int,
    val onlineCount: Int,
    val pinned: Boolean
)
