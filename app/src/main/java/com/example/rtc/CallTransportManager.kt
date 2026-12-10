package com.example.rtc

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import com.example.data.CallTransportStats
import com.example.data.FirebaseProvider
import com.example.data.RemotePeerState
import com.example.realtime.RelayWebSocketClient
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Native Stream WebRTC multi-peer mesh engine mirroring `src/lib/callTransport.ts`:
 * - Multi-peer mesh (2..12 participants) with Perfect Negotiation (`isPolite = myUid < peerUid`)
 * - Google + Cloudflare STUN + VDO.Ninja & built-in metered TURN/TURNS fallback
 * - Automatic 6.5s TURN relay escalation (`IceTransportsType.RELAY`)
 * - Dual signaling (`/ws` WebSocket + Firestore `/calls/{callId}/signals`)
 * - Camera2Enumerator flip & MediaProjection screen sharing via `ScreenShareService`
 */
class CallTransportManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).build()
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val eglBase: EglBase by lazy {
        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
        } catch (e: Throwable) {
            Log.w("CallTransport", "WebRTC early init: ${e.message}")
        }
        try {
            EglBase.create()
        } catch (e: Throwable) {
            Log.e("CallTransport", "EglBase creation failed, retrying plain config", e)
            try {
                EglBase.createEgl10(EglBase.CONFIG_PLAIN)
            } catch (_: Throwable) {
                EglBase.create()
            }
        }
    }
    val eglBaseContext: EglBase.Context get() = eglBase.eglBaseContext

    private val factory: PeerConnectionFactory by lazy {
        try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
        } catch (_: Throwable) {}
        val adm = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBaseContext))
            .createPeerConnectionFactory()
    }

    private data class PeerEntry(
        val peerUid: String,
        var pc: PeerConnection,
        var isPolite: Boolean,
        var makingOffer: Boolean = false,
        var ignoreOffer: Boolean = false,
        var forceRelay: Boolean = false,
        var relayed: Boolean = false,
        var micMuted: Boolean = false,
        var camMuted: Boolean = false,
        var screenSharing: Boolean = false,
        var remoteAudioTrack: AudioTrack? = null,
        var remoteVideoTrack: VideoTrack? = null,
        var mediaVersion: Int = 0,
        val pendingCandidates: MutableList<IceCandidate> = Collections.synchronizedList(ArrayList()),
        var escalateJob: Job? = null
    )

    private val peers = ConcurrentHashMap<String, PeerEntry>()
    private val seenSignalIds: MutableSet<String> = Collections.synchronizedSet(HashSet())

    private var activeCallId: String? = null
    private var myUid: String = ""
    private var callMode: String = "audio"
    private var callActive: Boolean = false
    private var relayOnly: Boolean = false
    private var destroyed: Boolean = false
    private var participantSet = Collections.synchronizedSet(LinkedHashSet<String>())

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackInternal: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var screenCapturer: VideoCapturer? = null
    private var surfaceHelper: SurfaceTextureHelper? = null

    private var wsCollectJob: Job? = null
    private var fsSignalsReg: ListenerRegistration? = null
    private var statsJob: Job? = null
    private var cachedTurnServers: List<PeerConnection.IceServer> = FALLBACK_ICE_SERVERS

    private val _stats = MutableStateFlow(CallTransportStats())
    val stats: StateFlow<CallTransportStats> = _stats.asStateFlow()

    private val _remotePeers = MutableStateFlow<List<RemotePeerState>>(emptyList())
    val remotePeers: StateFlow<List<RemotePeerState>> = _remotePeers.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _isCamMuted = MutableStateFlow(false)
    val isCamMuted: StateFlow<Boolean> = _isCamMuted.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _isScreenSharing = MutableStateFlow(false)
    val isScreenSharing: StateFlow<Boolean> = _isScreenSharing.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    fun getRemoteVideoTrack(uid: String): VideoTrack? = peers[uid]?.remoteVideoTrack

    fun start(
        callId: String,
        myUid: String,
        participantIds: List<String>,
        mode: String,
        callActive: Boolean,
        relayOnly: Boolean,
        hasMicPermission: Boolean,
        hasCameraPermission: Boolean
    ) {
        stop()
        this.destroyed = false
        this.activeCallId = callId
        this.myUid = myUid
        this.callMode = mode
        this.callActive = callActive
        this.relayOnly = relayOnly
        this.participantSet.clear()
        this.participantSet.addAll(participantIds.filter { it.isNotBlank() })
        this.seenSignalIds.clear()

        _isMicMuted.value = false
        _isCamMuted.value = mode != "video" || !hasCameraPermission
        _isScreenSharing.value = false
        _isFrontCamera.value = true

        configureAudioRouting(speakerOn = (mode == "video"))
        initLocalMedia(
            withAudio = hasMicPermission,
            withVideo = (mode == "video" && hasCameraPermission)
        )

        _stats.value = CallTransportStats(
            state = if (relayOnly) "relay-active" else "connecting",
            relayed = if (relayOnly) true else null,
            statusLabel = if (relayOnly) "Encrypted Relay Active" else "Connecting…"
        )

        RelayWebSocketClient.connect(myUid)
        subscribeToSignals(callId, myUid)

        scope.launch {
            cachedTurnServers = fetchTurnServersWithFallback()
            if (!destroyed && this@CallTransportManager.callActive) {
                syncMeshPeers()
            }
        }

        if (callActive) {
            syncMeshPeers()
        }
        startStatsPolling()
    }

    fun setCallActive(active: Boolean) {
        this.callActive = active
        if (active && !destroyed) {
            syncMeshPeers()
            val targets = targetPeerIds()
            if (targets.isNotEmpty()) {
                dispatchSignal(targetIds = targets, kind = "join", forceRelay = relayOnly)
            }
            broadcastMediaState()
        }
    }

    fun updateParticipants(ids: List<String>) {
        var added = false
        ids.filter { it.isNotBlank() }.forEach {
            if (participantSet.add(it)) added = true
        }
        if (added && callActive && !destroyed) {
            syncMeshPeers()
            broadcastMediaState()
        }
    }

    fun toggleMic(): Boolean {
        val next = !_isMicMuted.value
        _isMicMuted.value = next
        localAudioTrack?.setEnabled(!next)
        broadcastMediaState()
        return next
    }

    fun toggleCamera(hasCameraPermission: Boolean): Boolean {
        val nextMuted = !_isCamMuted.value
        if (!nextMuted && localVideoTrackInternal == null && hasCameraPermission) {
            initLocalVideoCapturer(preferFront = _isFrontCamera.value)
            replaceLocalVideoTrackOnPeers(localVideoTrackInternal)
        }
        _isCamMuted.value = nextMuted
        localVideoTrackInternal?.setEnabled(!nextMuted)
        broadcastMediaState()
        return nextMuted
    }

    fun switchCamera() {
        val camCapturer = videoCapturer as? CameraVideoCapturer ?: return
        CameraSwitchHelper.switchCamera(camCapturer) { isFront ->
            _isFrontCamera.value = isFront
        }
    }

    fun toggleSpeakerphone(): Boolean {
        val next = !_isSpeakerOn.value
        configureAudioRouting(next)
        return next
    }

    fun startScreenShare(resultCode: Int, data: Intent) {
        if (destroyed) return
        ScreenShareService.start(appContext) {
            scope.launch(Dispatchers.Main) {
                runCatching {
                    (videoCapturer as? CameraVideoCapturer)?.stopCapture()
                    videoCapturer?.dispose()
                    videoCapturer = null
                    surfaceHelper?.dispose()

                    val helper = SurfaceTextureHelper.create("AirHubScreenThread", eglBaseContext)
                    surfaceHelper = helper
                    val capturer = ScreenCapturerAndroid(data, object : MediaProjection.Callback() {
                        override fun onStop() {
                            stopScreenShare(restoreCamera = true)
                        }
                    })
                    screenCapturer = capturer
                    val src = factory.createVideoSource(true)
                    videoSource?.dispose()
                    videoSource = src
                    capturer.initialize(helper, appContext, src.capturerObserver)
                    capturer.startCapture(1280, 720, 24)

                    val track = factory.createVideoTrack("ah_screen_${UUID.randomUUID().toString().take(8)}", src)
                    track.setEnabled(true)
                    localVideoTrackInternal = track
                    _localVideoTrack.value = track
                    _isCamMuted.value = false
                    _isScreenSharing.value = true
                    replaceLocalVideoTrackOnPeers(track)
                    broadcastMediaState()
                }.onFailure {
                    Log.e(TAG, "Screen share start failed", it)
                    ScreenShareService.stop(appContext)
                }
            }
        }
    }

    fun stopScreenShare(restoreCamera: Boolean = true) {
        scope.launch(Dispatchers.Main) {
            runCatching { (screenCapturer as? ScreenCapturerAndroid)?.stopCapture() }
            runCatching { screenCapturer?.dispose() }
            screenCapturer = null
            ScreenShareService.stop(appContext)
            _isScreenSharing.value = false

            if (restoreCamera && callMode == "video" && !destroyed) {
                initLocalVideoCapturer(preferFront = _isFrontCamera.value)
                replaceLocalVideoTrackOnPeers(localVideoTrackInternal)
            } else {
                _isCamMuted.value = true
                localVideoTrackInternal?.setEnabled(false)
            }
            broadcastMediaState()
        }
    }

    fun forceRelayEscalation() {
        relayOnly = true
        peers.keys.toList().forEach { uid ->
            peers[uid]?.let { createOrReplacePeerConnection(uid, forceRelay = true, triggerOffer = true) }
        }
    }

    fun stop() {
        if (activeCallId != null && !destroyed) {
            val targets = targetPeerIds()
            if (targets.isNotEmpty()) {
                dispatchSignal(targetIds = targets, kind = "leave")
            }
        }
        destroyed = true
        activeCallId = null
        wsCollectJob?.cancel()
        wsCollectJob = null
        fsSignalsReg?.remove()
        fsSignalsReg = null
        statsJob?.cancel()
        statsJob = null

        peers.values.forEach { entry ->
            entry.escalateJob?.cancel()
            runCatching { entry.pc.close() }
            runCatching { entry.pc.dispose() }
        }
        peers.clear()
        _remotePeers.value = emptyList()

        runCatching { (screenCapturer as? ScreenCapturerAndroid)?.stopCapture() }
        runCatching { screenCapturer?.dispose() }
        screenCapturer = null
        ScreenShareService.stop(appContext)

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { localVideoTrackInternal?.dispose() }
        localVideoTrackInternal = null
        _localVideoTrack.value = null
        runCatching { videoSource?.dispose() }
        videoSource = null

        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { surfaceHelper?.dispose() }
        surfaceHelper = null

        runCatching {
            audioManager.mode = AudioManager.MODE_NORMAL
            audioManager.isSpeakerphoneOn = false
        }
    }

    private fun initLocalMedia(withAudio: Boolean, withVideo: Boolean) {
        if (withAudio) {
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            val src = factory.createAudioSource(constraints)
            audioSource = src
            val track = factory.createAudioTrack("ah_audio_0", src)
            track.setEnabled(true)
            localAudioTrack = track
        }
        if (withVideo) {
            initLocalVideoCapturer(preferFront = true)
        }
    }

    private fun initLocalVideoCapturer(preferFront: Boolean) {
        val (capturer, isFront) = CameraSwitchHelper.createCapturer(appContext, preferFront)
        if (capturer == null) return
        _isFrontCamera.value = isFront
        val helper = SurfaceTextureHelper.create("AirHubCamThread", eglBaseContext)
        surfaceHelper = helper
        val src = factory.createVideoSource(false)
        videoSource = src
        capturer.initialize(helper, appContext, src.capturerObserver)
        runCatching { capturer.startCapture(1280, 720, 30) }
        videoCapturer = capturer
        val track = factory.createVideoTrack("ah_video_${UUID.randomUUID().toString().take(8)}", src)
        track.setEnabled(true)
        localVideoTrackInternal = track
        _localVideoTrack.value = track
    }

    private fun replaceLocalVideoTrackOnPeers(newTrack: VideoTrack?) {
        peers.values.forEach { entry ->
            val videoSender: RtpSender? = entry.pc.senders.firstOrNull { it.track()?.kind() == "video" }
            if (videoSender != null) {
                videoSender.setTrack(newTrack, false)
            } else if (newTrack != null) {
                entry.pc.addTrack(newTrack, listOf("airhub_stream"))
                maybeSendOffer(entry)
            }
        }
    }

    private fun configureAudioRouting(speakerOn: Boolean) {
        _isSpeakerOn.value = speakerOn
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = audioManager.availableCommunicationDevices
                val targetType = if (speakerOn) AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                val chosen = devices.firstOrNull { it.type == targetType }
                if (chosen != null) audioManager.setCommunicationDevice(chosen)
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = speakerOn
            }
        }
    }

    private fun targetPeerIds(): List<String> = participantSet.filter { it != myUid }

    private fun syncMeshPeers() {
        val targets = targetPeerIds()
        targets.forEach { peerUid ->
            if (!peers.containsKey(peerUid)) {
                val initiator = myUid > peerUid
                createOrReplacePeerConnection(peerUid, forceRelay = relayOnly, triggerOffer = initiator)
            }
        }
    }

    private fun createOrReplacePeerConnection(peerUid: String, forceRelay: Boolean, triggerOffer: Boolean): PeerEntry {
        peers.remove(peerUid)?.let { old ->
            old.escalateJob?.cancel()
            runCatching { old.pc.close() }
        }
        val rtcConfig = PeerConnection.RTCConfiguration(cachedTurnServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            iceTransportsType = if (forceRelay) PeerConnection.IceTransportsType.RELAY else PeerConnection.IceTransportsType.ALL
        }

        val isPolite = myUid < peerUid
        lateinit var entry: PeerEntry
        val pc = factory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                if (state == PeerConnection.IceConnectionState.CONNECTED || state == PeerConnection.IceConnectionState.COMPLETED) {
                    entry.escalateJob?.cancel()
                }
                emitPeers()
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                if (newState == PeerConnection.PeerConnectionState.CONNECTED) {
                    entry.escalateJob?.cancel()
                }
                emitPeers()
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                dispatchSignal(targetId = peerUid, kind = "candidate", candidate = candidate)
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

            override fun onAddStream(stream: MediaStream?) {
                stream?.audioTracks?.firstOrNull()?.let { entry.remoteAudioTrack = it }
                stream?.videoTracks?.firstOrNull()?.let {
                    entry.remoteVideoTrack = it
                    entry.mediaVersion += 1
                }
                emitPeers()
            }

            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {}

            override fun onRenegotiationNeeded() {
                if (callActive && !entry.makingOffer) {
                    maybeSendOffer(entry)
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track() ?: return
                if (track is AudioTrack) entry.remoteAudioTrack = track
                if (track is VideoTrack) {
                    entry.remoteVideoTrack = track
                    entry.mediaVersion += 1
                }
                emitPeers()
            }
        })!!

        entry = PeerEntry(peerUid = peerUid, pc = pc, isPolite = isPolite, forceRelay = forceRelay)
        localAudioTrack?.let { pc.addTrack(it, listOf("airhub_stream")) }
        localVideoTrackInternal?.let { pc.addTrack(it, listOf("airhub_stream")) }
        peers[peerUid] = entry

        if (!forceRelay) {
            entry.escalateJob = scope.launch {
                delay(6500L)
                if (!destroyed && callActive) {
                    val st = entry.pc.connectionState()
                    if (st != PeerConnection.PeerConnectionState.CONNECTED) {
                        Log.i(TAG, "Escalating peer $peerUid to TURN relay after 6.5s timeout")
                        createOrReplacePeerConnection(peerUid, forceRelay = true, triggerOffer = true)
                        dispatchSignal(targetId = peerUid, kind = "join", forceRelay = true)
                    }
                }
            }
        }

        if (triggerOffer && callActive) {
            maybeSendOffer(entry)
        }
        emitPeers()
        return entry
    }

    private fun maybeSendOffer(entry: PeerEntry) {
        if (destroyed || entry.makingOffer) return
        entry.makingOffer = true
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (callMode == "video") "true" else "false"))
        }
        entry.pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp ?: run { entry.makingOffer = false; return }
                entry.pc.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        entry.makingOffer = false
                        dispatchSignal(targetId = entry.peerUid, kind = "offer", sdp = sdp)
                    }
                    override fun onSetFailure(err: String?) { entry.makingOffer = false }
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, sdp)
            }
            override fun onCreateFailure(err: String?) { entry.makingOffer = false }
            override fun onSetSuccess() {}
            override fun onSetFailure(err: String?) { entry.makingOffer = false }
        }, constraints)
    }

    private fun handleSignal(
        fromId: String,
        kind: String,
        forceRelay: Boolean?,
        sdpType: String?,
        sdpText: String?,
        candidateMap: Map<String, Any?>?,
        micMuted: Boolean?,
        camMuted: Boolean?,
        screenSharing: Boolean?
    ) {
        if (destroyed || fromId == myUid) return
        participantSet.add(fromId)

        if (kind == "leave") {
            peers.remove(fromId)?.let {
                it.escalateJob?.cancel()
                runCatching { it.pc.close() }
            }
            emitPeers()
            return
        }

        val entry = peers[fromId] ?: createOrReplacePeerConnection(
            peerUid = fromId,
            forceRelay = (forceRelay == true) || relayOnly,
            triggerOffer = false
        )

        when (kind) {
            "join" -> {
                if (forceRelay == true && !entry.forceRelay) {
                    val upgraded = createOrReplacePeerConnection(fromId, forceRelay = true, triggerOffer = true)
                    maybeSendOffer(upgraded)
                } else if (callActive && !entry.isPolite) {
                    maybeSendOffer(entry)
                }
                broadcastMediaState(fromId)
            }
            "media-state" -> {
                micMuted?.let { entry.micMuted = it }
                camMuted?.let { entry.camMuted = it }
                screenSharing?.let { entry.screenSharing = it }
                emitPeers()
            }
            "offer", "answer" -> {
                if (sdpType.isNullOrBlank() || sdpText.isNullOrBlank()) return
                val type = if (sdpType.equals("offer", true)) SessionDescription.Type.OFFER else SessionDescription.Type.ANSWER
                val offerCollision = (type == SessionDescription.Type.OFFER) &&
                    (entry.makingOffer || entry.pc.signalingState() != PeerConnection.SignalingState.STABLE)
                entry.ignoreOffer = !entry.isPolite && offerCollision
                if (entry.ignoreOffer) return

                entry.pc.setRemoteDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        synchronized(entry.pendingCandidates) {
                            entry.pendingCandidates.forEach { entry.pc.addIceCandidate(it) }
                            entry.pendingCandidates.clear()
                        }
                        if (type == SessionDescription.Type.OFFER) {
                            val ansConstraints = MediaConstraints().apply {
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (callMode == "video") "true" else "false"))
                            }
                            entry.pc.createAnswer(object : SdpObserver {
                                override fun onCreateSuccess(ans: SessionDescription?) {
                                    ans ?: return
                                    entry.pc.setLocalDescription(object : SdpObserver {
                                        override fun onSetSuccess() {
                                            dispatchSignal(targetId = fromId, kind = "answer", sdp = ans)
                                        }
                                        override fun onSetFailure(p0: String?) {}
                                        override fun onCreateSuccess(p0: SessionDescription?) {}
                                        override fun onCreateFailure(p0: String?) {}
                                    }, ans)
                                }
                                override fun onCreateFailure(p0: String?) {}
                                override fun onSetSuccess() {}
                                override fun onSetFailure(p0: String?) {}
                            }, ansConstraints)
                        }
                    }
                    override fun onSetFailure(err: String?) { Log.w(TAG, "setRemoteDesc fail: $err") }
                    override fun onCreateSuccess(p0: SessionDescription?) {}
                    override fun onCreateFailure(p0: String?) {}
                }, SessionDescription(type, sdpText))
            }
            "candidate" -> {
                if (entry.ignoreOffer || candidateMap == null) return
                val sdp = candidateMap["candidate"] as? String ?: return
                val sdpMid = candidateMap["sdpMid"] as? String ?: "0"
                val mLine = (candidateMap["sdpMLineIndex"] as? Number)?.toInt() ?: 0
                val cand = IceCandidate(sdpMid, mLine, sdp)
                if (entry.pc.remoteDescription == null) {
                    entry.pendingCandidates.add(cand)
                } else {
                    entry.pc.addIceCandidate(cand)
                }
            }
        }
    }

    private fun broadcastMediaState(specificTarget: String? = null) {
        if (destroyed) return
        val targets = if (specificTarget != null) listOf(specificTarget) else targetPeerIds()
        if (targets.isEmpty()) return
        dispatchSignal(
            targetId = specificTarget,
            targetIds = if (specificTarget == null) targets else null,
            kind = "media-state",
            micMuted = _isMicMuted.value,
            camMuted = _isCamMuted.value,
            screenSharing = _isScreenSharing.value
        )
    }

    private fun dispatchSignal(
        targetId: String? = null,
        targetIds: List<String>? = null,
        kind: String,
        forceRelay: Boolean? = null,
        sdp: SessionDescription? = null,
        candidate: IceCandidate? = null,
        micMuted: Boolean? = null,
        camMuted: Boolean? = null,
        screenSharing: Boolean? = null
    ) {
        val callId = activeCallId ?: return
        val signalId = "sig_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        seenSignalIds.add(signalId)
        val targets = (targetIds ?: listOfNotNull(targetId)).filter { it.isNotBlank() && it != myUid }
        if (targets.isEmpty()) return

        if (RelayWebSocketClient.isConnected()) {
            val wsFrame = JSONObject().apply {
                put("signalId", signalId)
                put("callId", callId)
                put("kind", kind)
                if (targetId != null) put("targetId", targetId)
                if (!targetIds.isNullOrEmpty()) put("targetIds", JSONArray(targetIds))
                forceRelay?.let { put("forceRelay", it) }
                sdp?.let {
                    put("sdp", JSONObject().apply {
                        put("type", it.type.canonicalForm())
                        put("sdp", it.description)
                    })
                }
                candidate?.let {
                    put("candidate", JSONObject().apply {
                        put("candidate", it.sdp)
                        put("sdpMid", it.sdpMid)
                        put("sdpMLineIndex", it.sdpMLineIndex)
                    })
                }
                micMuted?.let { put("micMuted", it) }
                camMuted?.let { put("camMuted", it) }
                screenSharing?.let { put("screenSharing", it) }
            }
            RelayWebSocketClient.send("rtc:signal", wsFrame)
        }

        if (!RelayWebSocketClient.areAllOnline(targets)) {
            val fsDoc = hashMapOf<String, Any>(
                "id" to signalId,
                "callId" to callId,
                "senderId" to myUid,
                "kind" to kind,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (targetId != null) fsDoc["targetId"] = targetId else fsDoc["targetIds"] = targets.take(12)
            forceRelay?.let { fsDoc["forceRelay"] = it }
            sdp?.let {
                fsDoc["sdpType"] = it.type.canonicalForm()
                fsDoc["sdpText"] = it.description.take(16000)
            }
            candidate?.let {
                fsDoc["candidate"] = mapOf(
                    "candidate" to it.sdp.take(1024),
                    "sdpMid" to it.sdpMid.take(64),
                    "sdpMLineIndex" to it.sdpMLineIndex
                )
            }
            micMuted?.let { fsDoc["micMuted"] = it }
            camMuted?.let { fsDoc["camMuted"] = it }
            screenSharing?.let { fsDoc["screenSharing"] = it }

            FirebaseProvider.db(appContext)
                .collection("calls").document(callId)
                .collection("signals").document(signalId)
                .set(fsDoc)
        }
    }

    private fun subscribeToSignals(callId: String, myUid: String) {
        wsCollectJob?.cancel()
        wsCollectJob = scope.launch {
            RelayWebSocketClient.events.collect { env ->
                if (env.event != "rtc:signal" || destroyed) return@collect
                val p = env.payload
                if (p.optString("callId") != callId) return@collect
                val fromId = p.optString("fromId")
                if (fromId.isBlank() || fromId == myUid) return@collect
                val sigId = p.optString("signalId")
                if (sigId.isNotBlank() && !seenSignalIds.add(sigId)) return@collect

                val sdpObj = p.optJSONObject("sdp")
                val candObj = p.optJSONObject("candidate")
                val candMap = candObj?.let {
                    mapOf<String, Any?>(
                        "candidate" to it.optString("candidate"),
                        "sdpMid" to it.optString("sdpMid"),
                        "sdpMLineIndex" to it.optInt("sdpMLineIndex")
                    )
                }
                handleSignal(
                    fromId = fromId,
                    kind = p.optString("kind"),
                    forceRelay = if (p.has("forceRelay")) p.optBoolean("forceRelay") else null,
                    sdpType = sdpObj?.optString("type"),
                    sdpText = sdpObj?.optString("sdp"),
                    candidateMap = candMap,
                    micMuted = if (p.has("micMuted")) p.optBoolean("micMuted") else null,
                    camMuted = if (p.has("camMuted")) p.optBoolean("camMuted") else null,
                    screenSharing = if (p.has("screenSharing")) p.optBoolean("screenSharing") else null
                )
            }
        }

        fsSignalsReg?.remove()
        fsSignalsReg = FirebaseProvider.db(appContext)
            .collection("calls").document(callId)
            .collection("signals")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (destroyed || snap == null) return@addSnapshotListener
                for (change in snap.documentChanges) {
                    val d = change.document
                    val sigId = d.getString("id") ?: d.id
                    val senderId = d.getString("senderId").orEmpty()
                    val kind = d.getString("kind").orEmpty()
                    if (senderId.isBlank() || senderId == myUid || kind.isBlank()) continue
                    if (!seenSignalIds.add(sigId)) continue
                    val targetId = d.getString("targetId")
                    val targetIds = (d.get("targetIds") as? List<*>)?.mapNotNull { it as? String }
                    val targetedOther = (!targetId.isNullOrBlank() && targetId != myUid) ||
                        (!targetIds.isNullOrEmpty() && !targetIds.contains(myUid))
                    if (targetedOther) continue

                    @Suppress("UNCHECKED_CAST")
                    handleSignal(
                        fromId = senderId,
                        kind = kind,
                        forceRelay = d.getBoolean("forceRelay"),
                        sdpType = d.getString("sdpType"),
                        sdpText = d.getString("sdpText"),
                        candidateMap = d.get("candidate") as? Map<String, Any?>,
                        micMuted = d.getBoolean("micMuted"),
                        camMuted = d.getBoolean("camMuted"),
                        screenSharing = d.getBoolean("screenSharing")
                    )
                }
            }
    }

    private fun emitPeers() {
        if (destroyed) return
        _remotePeers.value = peers.values.map { p ->
            RemotePeerState(
                uid = p.peerUid,
                connectionState = p.pc.connectionState().name.lowercase(),
                relayed = p.relayed || p.forceRelay,
                micMuted = p.micMuted,
                camMuted = p.camMuted,
                screenSharing = p.screenSharing,
                hasVideoTrack = p.remoteVideoTrack != null,
                hasAudioTrack = p.remoteAudioTrack != null,
                mediaVersion = p.mediaVersion
            )
        }
    }

    private fun startStatsPolling() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (!destroyed) {
                delay(1500L)
                var connectedCount = 0
                var anyRelayed = relayOnly
                peers.values.forEach { entry ->
                    if (entry.pc.connectionState() == PeerConnection.PeerConnectionState.CONNECTED) {
                        connectedCount += 1
                    }
                    if (entry.forceRelay || entry.relayed) anyRelayed = true
                }
                if (connectedCount > 0) {
                    _stats.value = CallTransportStats(
                        state = if (anyRelayed) "relay-active" else "connected",
                        relayed = anyRelayed,
                        statusLabel = when {
                            anyRelayed && connectedCount > 1 -> "Relay · ${connectedCount + 1} devices"
                            anyRelayed -> "Encrypted Relay Active"
                            connectedCount > 1 -> "${connectedCount + 1} devices connected"
                            else -> "Connected"
                        },
                        connectedPeerCount = connectedCount
                    )
                }
            }
        }
    }

    private fun fetchTurnServersWithFallback(): List<PeerConnection.IceServer> {
        return runCatching {
            val req = Request.Builder().url("https://turnservers.vdo.ninja/api").get().build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use FALLBACK_ICE_SERVERS
                val arr = JSONArray(res.body?.string().orEmpty())
                val list = ArrayList<PeerConnection.IceServer>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val urls = obj.opt("urls")
                    val urlStrings = when (urls) {
                        is JSONArray -> (0 until urls.length()).mapNotNull { urls.optString(it).takeIf { s -> s.isNotBlank() } }
                        is String -> listOf(urls)
                        else -> emptyList()
                    }
                    if (urlStrings.isEmpty()) continue
                    val builder = PeerConnection.IceServer.builder(urlStrings)
                    obj.optString("username").takeIf { it.isNotBlank() }?.let { builder.setUsername(it) }
                    obj.optString("credential").takeIf { it.isNotBlank() }?.let { builder.setPassword(it) }
                    list.add(builder.createIceServer())
                }
                if (list.isNotEmpty()) FALLBACK_ICE_SERVERS + list else FALLBACK_ICE_SERVERS
            }
        }.getOrDefault(FALLBACK_ICE_SERVERS)
    }

    companion object {
        private const val TAG = "CallTransportMgr"

        private val FALLBACK_ICE_SERVERS = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun.cloudflare.com:3478").createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer(),
            PeerConnection.IceServer.builder("turns:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject")
                .setPassword("openrelayproject")
                .createIceServer()
        )
    }
}
