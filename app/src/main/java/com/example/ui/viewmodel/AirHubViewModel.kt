package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.GoogleSignInHelper
import com.example.crypto.ActiveIdentityKeys
import com.example.crypto.E2eeCryptoManager
import com.example.data.AccountType
import com.example.data.AirHubMessagingRepository
import com.example.data.AirHubRepository
import com.example.data.AvailabilityStatus
import com.example.data.BadgeTier
import com.example.data.CallSessionDoc
import com.example.data.CompanionPreferences
import com.example.data.ConversationDoc
import com.example.data.DecryptedGroupMessage
import com.example.data.DecryptedMessage
import com.example.data.FirebaseProvider
import com.example.data.ForegroundAppState
import com.example.data.GroupDoc
import com.example.data.GroupPermissions
import com.example.data.GuestSessionStore
import com.example.data.PhoneShareGrant
import com.example.data.PushTokenRepository
import com.example.data.ReplyQuote
import com.example.data.StatusUpdateDoc
import com.example.data.UserPrivateAccount
import com.example.data.UserPublicProfile
import com.example.data.UserPreferences
import com.example.data.VrtPrefs
import com.example.notifications.CallNotificationManager
import com.example.realtime.AirHubCompanionService
import com.example.realtime.AirHubRealtimeMonitor
import com.example.realtime.RelayWebSocketClient
import com.example.rtc.CallForegroundService
import com.example.rtc.CallTransportManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

enum class MainNavTab(val label: String) {
    CHATS("Chats"),
    UPDATES("Updates"),
    COMMUNITIES("Communities"),
    CALLS("Calls"),
    PROFILE("Profile")
}

class AirHubViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val crypto = E2eeCryptoManager(appContext)
    val userRepo = AirHubRepository(appContext, crypto)
    val msgRepo = AirHubMessagingRepository(appContext, crypto)
    val guestStore = GuestSessionStore(appContext, crypto)
    val userPrefs = UserPreferences(appContext)
    val pushRepo = PushTokenRepository(appContext)
    val callTransport = CallTransportManager(appContext)

    private val _firebaseUser = MutableStateFlow(Firebase.auth.currentUser)
    val firebaseUser: StateFlow<FirebaseUser?> = _firebaseUser.asStateFlow()

    private val _signingIn = MutableStateFlow(false)
    val signingIn: StateFlow<Boolean> = _signingIn.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _myProfile = MutableStateFlow<UserPublicProfile?>(null)
    val myProfile: StateFlow<UserPublicProfile?> = _myProfile.asStateFlow()

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    private val _myPrivate = MutableStateFlow<UserPrivateAccount?>(null)
    val myPrivate: StateFlow<UserPrivateAccount?> = _myPrivate.asStateFlow()

    private val _activeKeys = MutableStateFlow<ActiveIdentityKeys?>(null)
    val activeKeys: StateFlow<ActiveIdentityKeys?> = _activeKeys.asStateFlow()

    private val _cloudUsers = MutableStateFlow<List<UserPublicProfile>>(emptyList())
    private val _cloudConvs = MutableStateFlow<List<ConversationDoc>>(emptyList())
    private val _cloudGroups = MutableStateFlow<List<GroupDoc>>(emptyList())
    private val _cloudPublicComms = MutableStateFlow<List<GroupDoc>>(emptyList())
    private val _cloudStatuses = MutableStateFlow<List<StatusUpdateDoc>>(emptyList())
    private val _cloudSharedPhones = MutableStateFlow<List<PhoneShareGrant>>(emptyList())
    private val _cloudCalls = MutableStateFlow<List<CallSessionDoc>>(emptyList())

    private val _directMessages = MutableStateFlow<List<DecryptedMessage>>(emptyList())
    private val _groupMessages = MutableStateFlow<List<DecryptedGroupMessage>>(emptyList())

    private val _selectedTab = MutableStateFlow(MainNavTab.CHATS)
    val selectedTab: StateFlow<MainNavTab> = _selectedTab.asStateFlow()

    private val _activePeerUid = MutableStateFlow<String?>(null)
    val activePeerUid: StateFlow<String?> = _activePeerUid.asStateFlow()

    private val _activeGroupId = MutableStateFlow<String?>(null)
    val activeGroupId: StateFlow<String?> = _activeGroupId.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)
    val activeCallId: StateFlow<String?> = _activeCallId.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _toastEvent = MutableStateFlow<String?>(null)
    val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()

    private val _uploadProgressMap = MutableStateFlow<Map<String, Pair<Int, Long>>>(emptyMap())
    val uploadProgressMap: StateFlow<Map<String, Pair<Int, Long>>> = _uploadProgressMap.asStateFlow()

    private val _decryptedCache = MutableStateFlow<Map<String, File>>(emptyMap())
    val decryptedCache: StateFlow<Map<String, File>> = _decryptedCache.asStateFlow()

    val preferences: StateFlow<CompanionPreferences> = userPrefs.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, CompanionPreferences())

    val isGuestMode: StateFlow<Boolean> = combine(_firebaseUser, guestStore.state) { fb, g ->
        fb == null && g != null
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val allUsers: StateFlow<List<UserPublicProfile>> = combine(isGuestMode, guestStore.state, _cloudUsers) { guest, g, cloud ->
        if (guest) g?.users.orEmpty() else cloud
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val effectiveMe: StateFlow<UserPublicProfile?> = combine(isGuestMode, guestStore.state, _myProfile) { guest, g, cloud ->
        if (guest) g?.me else cloud
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val conversations: StateFlow<List<ConversationDoc>> = combine(isGuestMode, guestStore.state, _cloudConvs) { guest, g, cloud ->
        if (guest) g?.conversations.orEmpty() else cloud
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val groups: StateFlow<List<GroupDoc>> = combine(isGuestMode, guestStore.state, _cloudGroups) { guest, g, cloud ->
        if (guest) g?.groups.orEmpty() else cloud
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val publicCommunities: StateFlow<List<GroupDoc>> = combine(isGuestMode, guestStore.state, _cloudPublicComms) { guest, g, cloud ->
        if (guest) g?.groups?.filter { it.isPublic }.orEmpty() else cloud
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val statuses: StateFlow<List<StatusUpdateDoc>> = combine(isGuestMode, guestStore.state, _cloudStatuses) { guest, g, cloud ->
        if (guest) g?.statuses.orEmpty() else cloud
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sharedPhones: StateFlow<List<PhoneShareGrant>> = _cloudSharedPhones.asStateFlow()
    val calls: StateFlow<List<CallSessionDoc>> = _cloudCalls.asStateFlow()

    val currentDirectMessages: StateFlow<List<DecryptedMessage>> =
        combine(isGuestMode, guestStore.state, _activePeerUid, _directMessages) { guest, g, peerUid, cloudMsgs ->
            if (guest && g != null && !peerUid.isNullOrBlank()) {
                val convId = FirebaseProvider.makeConversationId(g.me.uid, peerUid)
                g.directMessages.filter { it.conversationId == convId }
            } else {
                cloudMsgs
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val currentGroupMessages: StateFlow<List<DecryptedGroupMessage>> =
        combine(isGuestMode, guestStore.state, _activeGroupId, _groupMessages) { guest, g, grpId, cloudMsgs ->
            if (guest && g != null && !grpId.isNullOrBlank()) {
                g.groupMessages.filter { it.groupId == grpId }
            } else {
                cloudMsgs
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeCallSession: StateFlow<CallSessionDoc?> = combine(_activeCallId, _cloudCalls) { id, list ->
        if (id.isNullOrBlank()) null else list.firstOrNull { it.id == id && it.status != "ended" }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val incomingRingingCall: StateFlow<CallSessionDoc?> = combine(effectiveMe, _cloudCalls, _activeCallId) { me, list, activeId ->
        val uid = me?.uid ?: return@combine null
        val now = System.currentTimeMillis()
        list.firstOrNull { call ->
            call.id != activeId &&
                call.status == "ringing" &&
                call.callerId != uid &&
                !call.activeParticipantIds.contains(uid) &&
                (call.expiresAtMs <= 0L || call.expiresAtMs > now - 3000L)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var userSessionJobs = mutableListOf<Job>()
    private var dmMessagesJob: Job? = null
    private var groupMessagesJob: Job? = null
    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        _firebaseUser.value = user
        if (user != null) {
            guestStore.endGuestSession()
            startCloudSession(user)
        } else {
            stopCloudSession()
        }
    }

    init {
        Firebase.auth.addAuthStateListener(authListener)
        Firebase.auth.currentUser?.let { startCloudSession(it) }
        registerConnectivityMonitor()
    }

    override fun onCleared() {
        Firebase.auth.removeAuthStateListener(authListener)
        stopCloudSession()
        callTransport.stop()
        super.onCleared()
    }

    fun selectTab(tab: MainNavTab) {
        _selectedTab.value = tab
    }

    fun openDirectChat(peerUid: String?) {
        _activeGroupId.value = null
        ForegroundAppState.activeGroupId = null
        _activePeerUid.value = peerUid
        val meUid = effectiveMe.value?.uid
        ForegroundAppState.activeConversationId = if (!peerUid.isNullOrBlank() && !meUid.isNullOrBlank()) {
            FirebaseProvider.makeConversationId(meUid, peerUid)
        } else null

        dmMessagesJob?.cancel()
        if (peerUid.isNullOrBlank() || isGuestMode.value || _firebaseUser.value == null) {
            _directMessages.value = emptyList()
            return
        }
        val uid = _firebaseUser.value?.uid ?: return
        dmMessagesJob = viewModelScope.launch {
            val peer = allUsers.value.firstOrNull { it.uid == peerUid } ?: userRepo.fetchUserByUid(peerUid) ?: return@launch
            msgRepo.observeConversationMessages(
                myUid = uid,
                peer = peer,
                myPrivateKey = _activeKeys.value?.privateKey,
                myPublicKeyX = _activeKeys.value?.publicKeyJwk?.x
            ).collect { msgs ->
                _directMessages.value = msgs
            }
        }
    }

    fun openGroupChat(groupId: String?) {
        _activePeerUid.value = null
        ForegroundAppState.activeConversationId = null
        _activeGroupId.value = groupId
        ForegroundAppState.activeGroupId = groupId

        groupMessagesJob?.cancel()
        if (groupId.isNullOrBlank() || isGuestMode.value || _firebaseUser.value == null) {
            _groupMessages.value = emptyList()
            return
        }
        groupMessagesJob = viewModelScope.launch {
            val grp = (groups.value + publicCommunities.value).firstOrNull { it.id == groupId } ?: return@launch
            msgRepo.observeGroupMessages(grp).collect { msgs ->
                _groupMessages.value = msgs
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        _signingIn.value = true
        _authError.value = null
        val cm = CredentialManager.create(activityContext)
        GoogleSignInHelper.onGoogleSignInClicked(
            context = activityContext,
            credentialManager = cm,
            onAuthSuccess = {
                _signingIn.value = false
                _firebaseUser.value = Firebase.auth.currentUser
            },
            onAuthError = { msg ->
                _signingIn.value = false
                _authError.value = msg
            },
            onAuthCancelled = { msg ->
                _signingIn.value = false
                _authError.value = msg
            },
            scope = viewModelScope
        )
    }

    fun enterGuestMode(nickname: String) {
        _authError.value = null
        guestStore.createGuestSession(nickname)
        showToast("Entered Cloud Guest Sandbox")
    }

    fun signOut(activityContext: Context) {
        if (isGuestMode.value) {
            guestStore.endGuestSession()
            openDirectChat(null)
            openGroupChat(null)
            return
        }
        val cm = CredentialManager.create(activityContext)
        AirHubCompanionService.syncServiceState(appContext, false)
        RelayWebSocketClient.disconnect()
        GoogleSignInHelper.signOut(activityContext, cm, viewModelScope) {
            _firebaseUser.value = null
        }
    }

    fun completeOnboarding(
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
        accentColor: String
    ) {
        val fb = _firebaseUser.value ?: return
        viewModelScope.launch {
            _signingIn.value = true
            _authError.value = null
            runCatching {
                val keys = crypto.generateAndStoreIdentityKeyPair(fb.uid)
                _activeKeys.value = keys
                userRepo.createUserAccountDocs(
                    uid = fb.uid,
                    email = fb.email.orEmpty(),
                    displayName = displayName,
                    handle = handle,
                    accountType = accountType,
                    role = role,
                    company = company,
                    industry = industry,
                    skills = skills,
                    website = website,
                    openToCollab = openToCollab,
                    location = location,
                    bio = bio,
                    avatarUrl = avatarUrl,
                    accentColor = accentColor,
                    keys = keys
                )
            }.onFailure { err ->
                _authError.value = FirebaseProvider.formatAppError(err, "Unable to save profile")
            }
            _signingIn.value = false
        }
    }

    // ==================== MESSAGING & ATTACHMENTS ====================

    fun sendDirectText(peer: UserPublicProfile, text: String, replyTo: ReplyQuote? = null, forwardedFrom: String? = null) {
        val me = effectiveMe.value ?: return
        if (text.isBlank()) return
        if (isGuestMode.value) {
            guestStore.sendDirectMessage(peer.uid, text, replyTo, forwardedFrom)
            return
        }
        val keys = _activeKeys.value ?: return
        viewModelScope.launch {
            runCatching {
                msgRepo.sendEncryptedTextMessage(
                    myUid = me.uid,
                    myDisplayName = me.displayName,
                    myPublicKeyX = keys.publicKeyJwk.x,
                    peer = peer,
                    myPrivateKey = keys.privateKey,
                    text = text,
                    replyTo = replyTo,
                    forwardedFrom = forwardedFrom
                )
            }.onFailure { showToast(FirebaseProvider.formatAppError(it, "Message failed")) }
        }
    }

    fun sendDirectAttachment(peer: UserPublicProfile, uri: Uri, caption: String, replyTo: ReplyQuote?) {
        val me = effectiveMe.value ?: return
        viewModelScope.launch {
            val (name, mime, bytes) = readUriMetaAndBytes(uri) ?: run {
                showToast("Unable to read selected file")
                return@launch
            }
            if (isGuestMode.value) {
                val fakeId = "msg_g_att_${System.currentTimeMillis()}"
                val file = File(appContext.cacheDir, name).apply { writeBytes(bytes) }
                guestStore.upsertDirectAttachmentMessage(
                    DecryptedMessage(
                        id = fakeId,
                        conversationId = FirebaseProvider.makeConversationId(me.uid, peer.uid),
                        senderId = me.uid,
                        recipientId = peer.uid,
                        text = caption,
                        replyTo = replyTo,
                        createdAtMs = System.currentTimeMillis(),
                        attachment = com.example.data.AttachmentMeta(
                            id = "att_$fakeId",
                            fileName = name,
                            mimeType = mime,
                            totalBytes = bytes.size.toLong(),
                            bytesTransferred = bytes.size.toLong(),
                            progress = 100,
                            status = "complete",
                            localTempPath = file.absolutePath
                        )
                    )
                )
                return@launch
            }
            val keys = _activeKeys.value ?: return@launch
            runCatching {
                msgRepo.sendEncryptedAttachmentWithProgress(
                    bytes = bytes,
                    fileName = name,
                    mimeType = mime,
                    myUid = me.uid,
                    myDisplayName = me.displayName,
                    myPublicKeyX = keys.publicKeyJwk.x,
                    peer = peer,
                    myPrivateKey = keys.privateKey,
                    caption = caption,
                    replyTo = replyTo
                ) { pct, _, bps ->
                    _uploadProgressMap.value = _uploadProgressMap.value + (name to (pct to bps))
                }
                _uploadProgressMap.value = _uploadProgressMap.value - name
            }.onFailure {
                _uploadProgressMap.value = _uploadProgressMap.value - name
                showToast(FirebaseProvider.formatAppError(it, "Attachment failed"))
            }
        }
    }

    fun sendVoiceNote(peer: UserPublicProfile?, group: GroupDoc?, audioFile: File) {
        val me = effectiveMe.value ?: return
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { audioFile.readBytes() }
            if (peer != null) {
                if (isGuestMode.value) {
                    val fakeId = "msg_g_voice_${System.currentTimeMillis()}"
                    guestStore.upsertDirectAttachmentMessage(
                        DecryptedMessage(
                            id = fakeId,
                            conversationId = FirebaseProvider.makeConversationId(me.uid, peer.uid),
                            senderId = me.uid,
                            recipientId = peer.uid,
                            text = "Voice note",
                            createdAtMs = System.currentTimeMillis(),
                            attachment = com.example.data.AttachmentMeta(
                                id = "att_$fakeId", fileName = audioFile.name, mimeType = "audio/mp4",
                                totalBytes = bytes.size.toLong(), bytesTransferred = bytes.size.toLong(),
                                progress = 100, status = "complete", localTempPath = audioFile.absolutePath
                            )
                        )
                    )
                } else {
                    val keys = _activeKeys.value ?: return@launch
                    msgRepo.sendEncryptedAttachmentWithProgress(
                        bytes = bytes, fileName = audioFile.name, mimeType = "audio/mp4",
                        myUid = me.uid, myDisplayName = me.displayName, myPublicKeyX = keys.publicKeyJwk.x,
                        peer = peer, myPrivateKey = keys.privateKey, caption = "", replyTo = null
                    ) { _, _, _ -> }
                }
            } else if (group != null) {
                if (!isGuestMode.value) {
                    msgRepo.sendGroupAttachmentWithProgress(
                        bytes = bytes, fileName = audioFile.name, mimeType = "audio/mp4",
                        group = group, sender = me, caption = "", replyTo = null
                    ) { _, _, _ -> }
                }
            }
        }
    }

    suspend fun decryptDirectAttachment(msg: DecryptedMessage, peer: UserPublicProfile): File? {
        _decryptedCache.value[msg.id]?.takeIf { it.exists() }?.let { return it }
        if (isGuestMode.value) {
            return msg.attachment?.localTempPath?.let { File(it) }?.takeIf { it.exists() }
        }
        val uid = effectiveMe.value?.uid ?: return null
        val file = msgRepo.downloadAndDecryptAttachment(uid, msg, peer, _activeKeys.value?.privateKey)
        if (file != null) _decryptedCache.value = _decryptedCache.value + (msg.id to file)
        return file
    }

    suspend fun decryptGroupAttachment(group: GroupDoc, msg: DecryptedGroupMessage): File? {
        _decryptedCache.value[msg.id]?.takeIf { it.exists() }?.let { return it }
        val file = msgRepo.downloadAndDecryptGroupAttachment(group, msg)
        if (file != null) _decryptedCache.value = _decryptedCache.value + (msg.id to file)
        return file
    }

    fun sendGroupText(group: GroupDoc, text: String, replyTo: ReplyQuote? = null, forwardedFrom: String? = null) {
        val me = effectiveMe.value ?: return
        if (text.isBlank()) return
        if (isGuestMode.value) {
            guestStore.sendGroupMessage(group.id, text, replyTo, forwardedFrom)
            return
        }
        viewModelScope.launch {
            runCatching { msgRepo.sendGroupTextMessage(group, me, text, replyTo, forwardedFrom) }
                .onFailure { showToast(FirebaseProvider.formatAppError(it, "Unable to send")) }
        }
    }

    fun sendGroupAttachment(group: GroupDoc, uri: Uri, caption: String, replyTo: ReplyQuote?) {
        val me = effectiveMe.value ?: return
        viewModelScope.launch {
            val (name, mime, bytes) = readUriMetaAndBytes(uri) ?: return@launch
            if (isGuestMode.value) {
                val fakeId = "gmsg_g_att_${System.currentTimeMillis()}"
                guestStore.upsertGroupAttachmentMessage(
                    DecryptedGroupMessage(
                        id = fakeId, groupId = group.id, senderId = me.uid, senderName = me.displayName,
                        text = caption, replyTo = replyTo, createdAtMs = System.currentTimeMillis(),
                        attachment = com.example.data.AttachmentMeta(
                            id = "att_$fakeId", fileName = name, mimeType = mime,
                            totalBytes = bytes.size.toLong(), bytesTransferred = bytes.size.toLong(),
                            progress = 100, status = "complete"
                        )
                    )
                )
                return@launch
            }
            runCatching {
                msgRepo.sendGroupAttachmentWithProgress(bytes, name, mime, group, me, caption, replyTo) { pct, _, bps ->
                    _uploadProgressMap.value = _uploadProgressMap.value + (name to (pct to bps))
                }
                _uploadProgressMap.value = _uploadProgressMap.value - name
            }.onFailure {
                _uploadProgressMap.value = _uploadProgressMap.value - name
                showToast(FirebaseProvider.formatAppError(it, "Upload failed"))
            }
        }
    }

    // ==================== CALLS & WEBRTC ====================

    fun startCall(
        calleeIds: List<String>,
        mode: String,
        isGroupCall: Boolean = false,
        groupId: String? = null,
        groupName: String? = null,
        hasMicPermission: Boolean,
        hasCameraPermission: Boolean
    ) {
        val me = effectiveMe.value ?: return
        if (isGuestMode.value) {
            showToast("Sign in with Google to place live encrypted WebRTC calls")
            return
        }
        viewModelScope.launch {
            runCatching {
                val relayOnly = _myPrivate.value?.relayOnlyMode == true
                val call = msgRepo.createCallSession(me, calleeIds, mode, relayOnly, isGroupCall, groupId, groupName)
                _activeCallId.value = call.id
                ForegroundAppState.activeCallId = call.id
                CallForegroundService.start(appContext, call.id, groupName ?: "AirHub Call", mode == "video")
                callTransport.start(
                    callId = call.id,
                    myUid = me.uid,
                    participantIds = call.participantIds,
                    mode = mode,
                    callActive = false,
                    relayOnly = relayOnly,
                    hasMicPermission = hasMicPermission,
                    hasCameraPermission = hasCameraPermission
                )
            }.onFailure { showToast(FirebaseProvider.formatAppError(it, "Unable to start call")) }
        }
    }

    fun acceptIncomingCall(call: CallSessionDoc, hasMicPermission: Boolean, hasCameraPermission: Boolean) {
        val me = effectiveMe.value ?: return
        viewModelScope.launch {
            CallNotificationManager.cancelCallNotification(appContext, call.id)
            runCatching {
                msgRepo.acceptCallSession(call.id, me.uid)
                _activeCallId.value = call.id
                ForegroundAppState.activeCallId = call.id
                CallForegroundService.start(appContext, call.id, call.groupName ?: "AirHub Call", call.mode == "video")
                callTransport.start(
                    callId = call.id,
                    myUid = me.uid,
                    participantIds = call.participantIds,
                    mode = call.mode,
                    callActive = true,
                    relayOnly = call.relayOnly || (_myPrivate.value?.relayOnlyMode == true),
                    hasMicPermission = hasMicPermission,
                    hasCameraPermission = hasCameraPermission
                )
            }.onFailure { showToast(FirebaseProvider.formatAppError(it, "Unable to join call")) }
        }
    }

    fun declineIncomingCall(call: CallSessionDoc) {
        val uid = effectiveMe.value?.uid ?: return
        CallNotificationManager.cancelCallNotification(appContext, call.id)
        viewModelScope.launch {
            msgRepo.endOrLeaveCallSession(call, uid, "declined")
        }
    }

    fun hangUpActiveCall() {
        val call = activeCallSession.value ?: run {
            _activeCallId.value = null
            ForegroundAppState.activeCallId = null
            callTransport.stop()
            CallForegroundService.stop(appContext)
            return
        }
        val uid = effectiveMe.value?.uid ?: return
        val reason = if (call.status == "ringing" && call.callerId == uid) "cancelled" else "hangup"
        _activeCallId.value = null
        ForegroundAppState.activeCallId = null
        callTransport.stop()
        CallForegroundService.stop(appContext)
        viewModelScope.launch {
            msgRepo.endOrLeaveCallSession(call, uid, reason)
        }
    }

    fun handleDeepLinkOrQr(rawTarget: String) {
        val clean = rawTarget.trim()
        if (clean.isBlank()) return
        val uri = runCatching { Uri.parse(clean) }.getOrNull()
        val callId = uri?.getQueryParameter("callId")
        if (!callId.isNullOrBlank()) {
            val action = uri.getQueryParameter("action")
            viewModelScope.launch {
                val target = _cloudCalls.value.firstOrNull { it.id == callId }
                if (target != null && action == "decline") {
                    declineIncomingCall(target)
                } else if (target != null) {
                    _activeCallId.value = target.id
                    acceptIncomingCall(target, hasMicPermission = true, hasCameraPermission = target.mode == "video")
                } else {
                    _selectedTab.value = MainNavTab.CALLS
                }
            }
            return
        }
        val paramChat = uri?.getQueryParameter("chatId") ?: uri?.getQueryParameter("chat") ?: clean
        val meUid = effectiveMe.value?.uid
        val matchedGroup = (groups.value + publicCommunities.value).firstOrNull { it.id == paramChat }
        if (matchedGroup != null) {
            _selectedTab.value = MainNavTab.CHATS
            openGroupChat(matchedGroup.id)
            return
        }
        val resolvedPeerId = if (paramChat.contains("__") && !meUid.isNullOrBlank()) {
            paramChat.split("__").firstOrNull { it != meUid } ?: paramChat
        } else paramChat

        val matchedUser = allUsers.value.firstOrNull {
            it.uid == resolvedPeerId || it.handle.equals(resolvedPeerId, ignoreCase = true)
        }
        if (matchedUser != null && matchedUser.uid != meUid) {
            _selectedTab.value = MainNavTab.CHATS
            openDirectChat(matchedUser.uid)
        } else {
            viewModelScope.launch {
                val fetched = userRepo.fetchUserByUid(resolvedPeerId) ?: userRepo.searchUsersByQuery(resolvedPeerId).firstOrNull()
                if (fetched != null) {
                    _selectedTab.value = MainNavTab.CHATS
                    openDirectChat(fetched.uid)
                } else {
                    showToast("No AirHub user matched \"$paramChat\"")
                }
            }
        }
    }

    // ==================== LIFECYCLE & SESSION WIRING ====================

    private fun startCloudSession(user: FirebaseUser) {
        stopCloudSession()
        val uid = user.uid
        RelayWebSocketClient.connect(uid)

        userSessionJobs += viewModelScope.launch {
            userRepo.observeUserProfile(uid).collect { prof ->
                _myProfile.value = prof
                _profileLoaded.value = true
                if (prof != null) {
                    val keys = userRepo.syncKeysWithCloud(uid, user.email.orEmpty(), _myPrivate.value, prof)
                    _activeKeys.value = keys
                }
            }
        }
        userSessionJobs += viewModelScope.launch {
            userRepo.observePrivateSettings(uid).collect { priv ->
                _myPrivate.value = priv
                val prof = _myProfile.value
                if (priv != null && prof != null) {
                    val keys = userRepo.syncKeysWithCloud(uid, user.email.orEmpty(), priv, prof)
                    _activeKeys.value = keys
                }
            }
        }
        userSessionJobs += viewModelScope.launch { userRepo.observeDirectoryUsers().collect { _cloudUsers.value = it } }
        userSessionJobs += viewModelScope.launch { msgRepo.observeConversations(uid).collect { _cloudConvs.value = it } }
        userSessionJobs += viewModelScope.launch { msgRepo.observeGroups(uid).collect { _cloudGroups.value = it } }
        userSessionJobs += viewModelScope.launch { msgRepo.observePublicCommunities().collect { _cloudPublicComms.value = it } }
        userSessionJobs += viewModelScope.launch { userRepo.observeStatuses().collect { _cloudStatuses.value = it } }
        userSessionJobs += viewModelScope.launch { userRepo.observeSharedPhones(uid).collect { _cloudSharedPhones.value = it } }
        userSessionJobs += viewModelScope.launch {
            msgRepo.observeCalls(uid).collect { list ->
                _cloudCalls.value = list
                val currentCall = list.firstOrNull { it.id == _activeCallId.value }
                if (currentCall != null && currentCall.status == "active") {
                    callTransport.setCallActive(true)
                    callTransport.updateParticipants(currentCall.participantIds)
                } else if (currentCall != null && currentCall.status == "ended") {
                    _activeCallId.value = null
                    ForegroundAppState.activeCallId = null
                    callTransport.stop()
                    CallForegroundService.stop(appContext)
                }
            }
        }

        // Sync FCM token to /users/{uid}/pushTokens/{tokenId} + enable live relay service
        viewModelScope.launch {
            runCatching {
                val fcmToken = FirebaseMessaging.getInstance().token.await()
                if (fcmToken.isNotBlank()) {
                    userPrefs.saveLastFcmToken(fcmToken)
                    val granted = PushTokenRepository.isPermissionGranted(appContext)
                    pushRepo.syncPushToken(uid, fcmToken, granted)
                }
            }
            if (preferences.value.liveRelayEnabled) {
                AirHubCompanionService.syncServiceState(appContext, true)
            }
        }
    }

    private fun stopCloudSession() {
        userSessionJobs.forEach { it.cancel() }
        userSessionJobs.clear()
        dmMessagesJob?.cancel()
        groupMessagesJob?.cancel()
        _myProfile.value = null
        _myPrivate.value = null
        _profileLoaded.value = false
        _activeKeys.value = null
        _cloudConvs.value = emptyList()
        _cloudGroups.value = emptyList()
        _cloudCalls.value = emptyList()
        _directMessages.value = emptyList()
        _groupMessages.value = emptyList()
    }

    private fun registerConnectivityMonitor() {
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOffline.value = false
                    RelayWebSocketClient.probeOrReconnect()
                }
                override fun onLost(network: Network) {
                    _isOffline.value = true
                }
            })
        }
    }

    private suspend fun readUriMetaAndBytes(uri: Uri): Triple<String, String, ByteArray>? = withContext(Dispatchers.IO) {
        runCatching {
            var name = "attachment"
            appContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
            val mime = appContext.contentResolver.getType(uri) ?: "application/octet-stream"
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            Triple(name, mime, bytes)
        }.getOrNull()
    }

    fun showToast(msg: String) {
        _toastEvent.value = msg
    }

    fun clearToast() {
        _toastEvent.value = null
    }

    fun updateVrtPrefs(vrt: VrtPrefs) { viewModelScope.launch { userPrefs.setVrtPrefs(vrt) } }
    fun updateAppTheme(themeId: String) {
        viewModelScope.launch {
            userPrefs.setAppThemeId(themeId)
            val uid = effectiveMe.value?.uid
            if (uid != null && !isGuestMode.value) {
                runCatching { userRepo.updatePrivateSettings(uid, mapOf("chatTheme" to com.example.data.AirHubThemeId.fromAny(themeId).firestoreTheme)) }
            }
        }
    }
    fun updateColorMode(mode: String) { viewModelScope.launch { userPrefs.setColorMode(mode) } }
    fun updateCallBackground(bgId: String) { viewModelScope.launch { userPrefs.setCallBackgroundId(bgId) } }
    fun updateFontId(fontId: String) { viewModelScope.launch { userPrefs.setFontId(fontId) } }
    fun togglePinChat(chatKey: String) { viewModelScope.launch { userPrefs.togglePinnedChat(chatKey) } }
    fun recordRecentEmoji(emoji: String) { viewModelScope.launch { userPrefs.recordRecentEmoji(emoji) } }
    fun setSkinTone(mod: String) { viewModelScope.launch { userPrefs.setEmojiSkinTone(mod) } }
    fun setChatThemeOverride(chatKey: String, themeId: String?) { viewModelScope.launch { userPrefs.setChatThemeOverride(chatKey, themeId) } }
}
