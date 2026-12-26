package app.xenon.android.data

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

interface RealtimeCallbacks {
    fun onMessageInsert(record: JSONObject)
    fun onMessageUpdate(record: JSONObject)
    fun onMessageDelete(oldRecord: JSONObject)
    fun onProfileInsert(record: JSONObject)
    fun onProfileUpdate(record: JSONObject)
    fun onPresenceSync(onlineUserIds: Set<String>)
    fun onPresenceLeave(userId: String)
    fun onTypingBroadcast(senderId: String, target: String)
    fun onConnectionChanged(connected: Boolean) {}
}

class SupabaseRealtime(
    private val http: OkHttpClient,
    private val supabaseUrl: String,
    private val apiKey: String,
    private val callbacks: RealtimeCallbacks
) {
    private val handler = Handler(Looper.getMainLooper())
    private val refCounter = AtomicInteger(1)
    private var webSocket: WebSocket? = null
    private var currentToken: String? = null
    private var currentUserId: String? = null
    private var hideStatus: Boolean = false
    private var shouldRun: Boolean = false
    private var reconnectDelayMs: Long = 2_000L
    private val presenceKeys = mutableSetOf<String>()

    private val msgTopic = "realtime:public:messages_android"
    private val profTopic = "realtime:public:profiles_android"
    private val presenceTopic = "realtime:online_users"
    private val typingTopic = "realtime:typing_room"

    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            if (!shouldRun) return
            sendFrame("phoenix", "heartbeat", JSONObject())
            handler.postDelayed(this, 25_000L)
        }
    }

    private val reconnectRunnable = Runnable {
        if (shouldRun) openSocket()
    }

    fun start(accessToken: String, userId: String, hideOnlineStatus: Boolean) {
        currentToken = accessToken
        currentUserId = userId
        hideStatus = hideOnlineStatus
        shouldRun = true
        reconnectDelayMs = 2_000L
        openSocket()
    }

    fun updateAccessToken(accessToken: String) {
        currentToken = accessToken
        val payload = JSONObject().put("access_token", accessToken)
        listOf(msgTopic, profTopic, presenceTopic, typingTopic).forEach { topic ->
            sendFrame(topic, "access_token", payload)
        }
    }

    fun updatePresenceVisibility(hidden: Boolean) {
        hideStatus = hidden
        if (hidden) {
            sendFrame(presenceTopic, "presence", JSONObject().put("type", "presence").put("event", "untrack"))
        } else {
            trackPresence()
        }
    }

    fun sendTyping(senderId: String, target: String) {
        val payload = JSONObject()
            .put("type", "broadcast")
            .put("event", "typing")
            .put("payload", JSONObject().put("senderId", senderId).put("target", target))
        sendFrame(typingTopic, "broadcast", payload)
    }

    fun stop() {
        shouldRun = false
        handler.removeCallbacks(heartbeatRunnable)
        handler.removeCallbacks(reconnectRunnable)
        webSocket?.close(1000, "Closing")
        webSocket = null
        presenceKeys.clear()
        callbacks.onConnectionChanged(false)
    }

    private fun openSocket() {
        handler.removeCallbacks(reconnectRunnable)
        webSocket?.cancel()
        val wsBase = supabaseUrl
            .replace("https://", "wss://")
            .replace("http://", "ws://")
            .trimEnd('/')
        val encKey = URLEncoder.encode(apiKey, "UTF-8")
        val req = Request.Builder()
            .url("$wsBase/realtime/v1/websocket?apikey=$encKey&vsn=1.0.0")
            .build()
        webSocket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectDelayMs = 2_000L
                callbacks.onConnectionChanged(true)
                handler.removeCallbacks(heartbeatRunnable)
                handler.postDelayed(heartbeatRunnable, 25_000L)
                joinChannels()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleFrame(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                callbacks.onConnectionChanged(false)
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                callbacks.onConnectionChanged(false)
                if (code != 1000) scheduleReconnect()
            }
        })
    }

    private fun scheduleReconnect() {
        handler.removeCallbacks(heartbeatRunnable)
        if (!shouldRun) return
        handler.removeCallbacks(reconnectRunnable)
        val delay = reconnectDelayMs
        reconnectDelayMs = (reconnectDelayMs * 2L).coerceAtMost(app.xenon.android.BuildConfig.WS_MAX_BACKOFF_MS)
        handler.postDelayed(reconnectRunnable, delay)
    }

    private fun joinChannels() {
        val token = currentToken ?: return

        val msgChanges = JSONArray().apply {
            put(pgChange("INSERT", "messages"))
            put(pgChange("UPDATE", "messages"))
            put(pgChange("DELETE", "messages"))
        }
        sendFrame(
            msgTopic,
            "phx_join",
            JSONObject()
                .put("config", JSONObject().put("postgres_changes", msgChanges))
                .put("access_token", token)
        )

        val profChanges = JSONArray().apply {
            put(pgChange("INSERT", "profiles"))
            put(pgChange("UPDATE", "profiles"))
        }
        sendFrame(
            profTopic,
            "phx_join",
            JSONObject()
                .put("config", JSONObject().put("postgres_changes", profChanges))
                .put("access_token", token)
        )

        val uid = currentUserId ?: ""
        sendFrame(
            presenceTopic,
            "phx_join",
            JSONObject()
                .put(
                    "config",
                    JSONObject().put("presence", JSONObject().put("key", uid))
                )
                .put("access_token", token)
        )

        sendFrame(
            typingTopic,
            "phx_join",
            JSONObject()
                .put("config", JSONObject().put("broadcast", JSONObject().put("self", false)))
                .put("access_token", token)
        )

        handler.postDelayed({ if (shouldRun && !hideStatus) trackPresence() }, 1000L)
    }

    private fun trackPresence() {
        val payload = JSONObject()
            .put("type", "presence")
            .put("event", "track")
            .put("payload", JSONObject().put("online_at", Instant.now().toString()))
        sendFrame(presenceTopic, "presence", payload)
    }

    private fun pgChange(event: String, table: String): JSONObject =
        JSONObject()
            .put("event", event)
            .put("schema", "public")
            .put("table", table)

    private fun sendFrame(topic: String, event: String, payload: JSONObject) {
        val frame = JSONObject()
            .put("topic", topic)
            .put("event", event)
            .put("payload", payload)
            .put("ref", refCounter.getAndIncrement().toString())
        webSocket?.send(frame.toString())
    }

    private fun handleFrame(raw: String) {
        try {
            val frame = JSONObject(raw)
            val topic = frame.optString("topic")
            val event = frame.optString("event")
            val payload = frame.optJSONObject("payload") ?: return

            when (event) {
                "postgres_changes" -> {
                    val data = payload.optJSONObject("data") ?: return
                    val table = data.optString("table")
                    val type = data.optString("type")
                    val record = data.optJSONObject("record")
                    val oldRecord = data.optJSONObject("old_record")
                    if (table == "messages") {
                        when (type) {
                            "INSERT" -> record?.let { callbacks.onMessageInsert(it) }
                            "UPDATE" -> record?.let { callbacks.onMessageUpdate(it) }
                            "DELETE" -> oldRecord?.let { callbacks.onMessageDelete(it) }
                        }
                    } else if (table == "profiles") {
                        when (type) {
                            "INSERT" -> record?.let { callbacks.onProfileInsert(it) }
                            "UPDATE" -> record?.let { callbacks.onProfileUpdate(it) }
                        }
                    }
                }
                "presence_state" -> {
                    presenceKeys.clear()
                    val keys = payload.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k.isNotBlank()) presenceKeys.add(k)
                    }
                    callbacks.onPresenceSync(presenceKeys.toSet())
                }
                "presence_diff" -> {
                    val joins = payload.optJSONObject("joins")
                    if (joins != null) {
                        val jk = joins.keys()
                        while (jk.hasNext()) {
                            val k = jk.next()
                            if (k.isNotBlank()) presenceKeys.add(k)
                        }
                    }
                    val leaves = payload.optJSONObject("leaves")
                    if (leaves != null) {
                        val lk = leaves.keys()
                        while (lk.hasNext()) {
                            val k = lk.next()
                            presenceKeys.remove(k)
                            callbacks.onPresenceLeave(k)
                        }
                    }
                    callbacks.onPresenceSync(presenceKeys.toSet())
                }
                "broadcast" -> {
                    if (topic == typingTopic && payload.optString("event") == "typing") {
                        val inner = payload.optJSONObject("payload") ?: return
                        val senderId = inner.optString("senderId")
                        val target = inner.optString("target")
                        if (senderId.isNotBlank() && senderId != currentUserId) {
                            callbacks.onTypingBroadcast(senderId, target)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
}
