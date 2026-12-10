package com.example.realtime

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.math.pow

data class WsEventEnvelope(
    val event: String,
    val payload: JSONObject
)

/**
 * Native OkHttp WebSocket relay client mirroring `RealtimeClient` in `src/lib/realtimeClient.ts`:
 * Connects to `/ws`, emits presence (`presence:hello`/`presence:snapshot`/`presence:ping`),
 * typing/recording (`typing:state`), live WebRTC signaling (`rtc:signal`), and instant attachment events.
 */
object RelayWebSocketClient {
    private const val TAG = "RelayWsClient"

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .connectTimeout(12, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var accountId: String? = null
    @Volatile
    private var shouldReconnect: Boolean = false
    @Volatile
    private var consecutiveFailures: Int = 0
    @Volatile
    private var isOpen = false

    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null

    private val _wsConnected = MutableStateFlow(false)
    val wsConnected: StateFlow<Boolean> = _wsConnected.asStateFlow()

    private val _onlineAccounts = MutableStateFlow<Set<String>>(emptySet())
    val onlineAccounts: StateFlow<Set<String>> = _onlineAccounts.asStateFlow()

    private val _typingByAccount = MutableStateFlow<Map<String, String>>(emptyMap())
    val typingByAccount: StateFlow<Map<String, String>> = _typingByAccount.asStateFlow()

    private val _activityByAccount = MutableStateFlow<Map<String, String>>(emptyMap())
    val activityByAccount: StateFlow<Map<String, String>> = _activityByAccount.asStateFlow()

    private val _events = MutableSharedFlow<WsEventEnvelope>(extraBufferCapacity = 128)
    val events: SharedFlow<WsEventEnvelope> = _events.asSharedFlow()

    fun isConnected(): Boolean = isOpen && webSocket != null

    fun isOnline(uid: String): Boolean = _onlineAccounts.value.contains(uid)

    fun areAllOnline(uids: List<String>): Boolean =
        isConnected() && uids.isNotEmpty() && uids.all { _onlineAccounts.value.contains(it) }

    fun connect(uid: String?) {
        if (uid.isNullOrBlank()) return
        if (accountId == uid && (isOpen || webSocket != null)) {
            return
        }
        accountId = uid
        shouldReconnect = true
        openSocket()
    }

    fun probeOrReconnect() {
        val uid = accountId ?: return
        if (!shouldReconnect) return
        if (isOpen && webSocket != null) {
            send("presence:ping", JSONObject().put("ts", System.currentTimeMillis()))
        } else {
            consecutiveFailures = 0
            connect(uid)
        }
    }

    fun disconnect() {
        shouldReconnect = false
        accountId = null
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        isOpen = false
        _wsConnected.value = false
        _onlineAccounts.value = emptySet()
        _typingByAccount.value = emptyMap()
        _activityByAccount.value = emptyMap()
        runCatching { webSocket?.close(1000, "client-disconnect") }
        webSocket = null
    }

    fun send(event: String, payload: JSONObject) {
        val ws = webSocket ?: return
        if (!isOpen) return
        val frame = JSONObject().apply {
            put("event", event)
            put("payload", payload)
        }
        runCatching { ws.send(frame.toString()) }
    }

    fun sendTypingState(targetId: String?, peerId: String? = null, groupId: String? = null, activity: String = "typing", targetIds: List<String>? = null) {
        val obj = JSONObject().apply {
            put("targetId", targetId ?: JSONObject.NULL)
            if (peerId != null) put("peerId", peerId)
            if (groupId != null) put("groupId", groupId)
            put("activity", activity)
            if (!targetIds.isNullOrEmpty()) put("targetIds", JSONArray(targetIds))
        }
        send("typing:state", obj)
    }

    private fun openSocket() {
        if (!shouldReconnect || accountId.isNullOrBlank()) return
        reconnectJob?.cancel()
        runCatching { webSocket?.cancel() }
        webSocket = null
        isOpen = false

        val wsUrl = RelayConfig.getRelayWsUrl()
        val request = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isOpen = true
                consecutiveFailures = 0
                _wsConnected.value = true
                accountId?.let { uid ->
                    send("presence:hello", JSONObject().put("accountId", uid))
                }
                startHeartbeat()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingFrame(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleSocketClosed()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.d(TAG, "WS failure (${t.message})")
                handleSocketClosed()
            }
        })
    }

    private fun handleSocketClosed() {
        isOpen = false
        _wsConnected.value = false
        webSocket = null
        heartbeatJob?.cancel()
        if (!shouldReconnect || accountId.isNullOrBlank()) return
        consecutiveFailures += 1
        val exponent = min(4, consecutiveFailures)
        val delayMs = min(30_000L, (1200.0 * 2.0.pow(exponent)).toLong() + (0..450).random())
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            openSocket()
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (shouldReconnect && isOpen) {
                delay(20_000L)
                if (isOpen) {
                    send("presence:ping", JSONObject().put("ts", System.currentTimeMillis()))
                }
            }
        }
    }

    private fun handleIncomingFrame(raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val event = msg.optString("event")
        if (event.isBlank()) return
        val payload = msg.optJSONObject("payload") ?: JSONObject()

        when (event) {
            "presence:snapshot" -> {
                val arr = payload.optJSONArray("onlineAccounts") ?: JSONArray()
                val next = HashSet<String>()
                for (i in 0 until arr.length()) {
                    val uid = arr.optString(i)
                    if (uid.isNotBlank()) next.add(uid)
                }
                _onlineAccounts.value = next
            }
            "presence:online" -> {
                val uid = payload.optString("accountId")
                if (uid.isNotBlank()) {
                    _onlineAccounts.value = _onlineAccounts.value + uid
                }
            }
            "presence:offline" -> {
                val uid = payload.optString("accountId")
                if (uid.isNotBlank()) {
                    _onlineAccounts.value = _onlineAccounts.value - uid
                    _typingByAccount.value = _typingByAccount.value - uid
                    _activityByAccount.value = _activityByAccount.value - uid
                }
            }
            "typing:state" -> {
                val fromId = payload.optString("fromId")
                val targetId = payload.optString("targetId").takeIf { it.isNotBlank() && it != "null" }
                val groupId = payload.optString("groupId").takeIf { it.isNotBlank() && it != "null" }
                val activity = payload.optString("activity").ifBlank { if (targetId != null) "typing" else "idle" }
                if (fromId.isNotBlank()) {
                    val nextTyping = _typingByAccount.value.toMutableMap()
                    val nextAct = _activityByAccount.value.toMutableMap()
                    if (targetId != null && activity != "idle") {
                        nextTyping[fromId] = groupId ?: targetId
                        nextAct[fromId] = activity
                    } else {
                        nextTyping.remove(fromId)
                        nextAct[fromId] = "idle"
                    }
                    _typingByAccount.value = nextTyping
                    _activityByAccount.value = nextAct
                }
            }
            else -> {
                _events.tryEmit(WsEventEnvelope(event, payload))
            }
        }
    }
}
