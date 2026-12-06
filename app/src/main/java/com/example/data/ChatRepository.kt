package com.example.data

import android.os.Build
import com.example.domain.CHAT_URL
import com.example.domain.ChatMe
import com.example.domain.ChatMessage
import com.example.domain.PersianCalendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val me: ChatMe? = null,
    val ready: Boolean = false,
    val busy: Boolean = false,
    val active: Boolean = false,
    val error: String = "",
    val info: String = ""
)

@Serializable
private data class RegisterReq(val platform: String, val os: String, val app: String)

@Serializable
private data class RegisterRes(val token: String = "", val me: ChatMe? = null, val error: String = "")

@Serializable
private data class NickReq(val nick: String)

@Serializable
private data class MeRes(val me: ChatMe? = null, val error: String = "")

@Serializable
private data class MessagesRes(val me: ChatMe? = null, val messages: List<ChatMessage> = emptyList(), val error: String = "")

@Serializable
private data class SendReq(val text: String)

@Serializable
private data class SendRes(val me: ChatMe? = null, val message: ChatMessage? = null, val error: String = "")

@Serializable
private data class ReportReq(val id: Long)

@Serializable
private data class ReportRes(val hidden: Boolean = false, val error: String = "")

@Serializable
private data class WsAuthMsg(val t: String = "auth", val token: String, val since: Long = 0)

@Serializable
private data class WsSendMsg(val t: String = "send", val text: String)

@Serializable
private data class WsIncoming(
    val t: String = "",
    val me: ChatMe? = null,
    val messages: List<ChatMessage> = emptyList(),
    val m: ChatMessage? = null,
    val error: String = "",
    val code: String = "",
    val remaining: Int? = null
)

class ChatRepository(
    private val repo: ScheduleRepository,
    private val scope: CoroutineScope
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private var ws: WebSocket? = null
    private var pingJob: Job? = null
    private var pollJob: Job? = null
    private var retryJob: Job? = null
    private var wsFails = 0
    private var running = false

    private val errMap = mapOf(
        "network" to "اتصال به سرور چت برقرار نشد. اینترنت را بررسی کنید.",
        "unauthorized" to "شناسهٔ این دستگاه در سرور پیدا نشد. دوباره وصل می‌شویم.",
        "banned" to "دسترسی این دستگاه به چت بسته شده است.",
        "need_nick" to "اول یک نام مستعار انتخاب کنید.",
        "bad_nick" to "نام مستعار باید ۲ تا ۲۰ حرف یا عدد باشد (فقط عدد نباشد).",
        "reserved_nick" to "این نام مجاز نیست.",
        "nick_taken" to "این نام مستعار را کسی دیگر برداشته است.",
        "empty" to "پیام خالی است.",
        "too_long" to "پیام بیشتر از ۱۰۰ نویسه است.",
        "no_links" to "فرستادن لینک و آیدی مجاز نیست.",
        "slow_down" to "کمی صبر کنید و دوباره بفرستید.",
        "quota" to "سهمیهٔ امروز شما کم است. فردا دوباره تازه می‌شود.",
        "too_many_registrations" to "از این شبکه امروز ثبت‌نام زیادی شده است. بعداً دوباره امتحان کنید.",
        "server" to "خطای سرور. کمی بعد دوباره امتحان کنید."
    )

    private fun errText(code: String?, remaining: Int? = null): String {
        val c = code.orEmpty()
        val base = errMap[c] ?: "خطا: $c"
        return if (c == "quota" && remaining != null) {
            "$base (باقی‌مانده: ${PersianCalendar.faDigits(remaining)})"
        } else base
    }

    fun startIfEligible() {
        val prefs = repo.currentPrefs()
        if (running || !prefs.connected || prefs.lastSync <= 0L || !prefs.chat.consent) return
        running = true
        wsFails = 0
        _state.update { it.copy(active = true, error = "", info = "") }
        scope.launch {
            if (!ensureRegistered()) {
                running = false
                _state.update { it.copy(active = false) }
                return@launch
            }
            connectWsOrPoll()
        }
    }

    fun stop() {
        running = false
        retryJob?.cancel()
        pingJob?.cancel()
        pollJob?.cancel()
        ws?.close(1000, "closed")
        ws = null
        _state.update { it.copy(active = false, ready = false) }
    }

    private suspend fun ensureRegistered(): Boolean {
        val existingToken = repo.currentPrefs().chat.token
        if (existingToken.isNotBlank()) return true

        val osVer = "Android ${Build.VERSION.RELEASE}"
        val bodyStr = json.encodeToString(RegisterReq.serializer(), RegisterReq("android", osVer, "1.0"))
        val res = postJson("/v1/register", bodyStr, token = null)
        if (!res.first) {
            val errCode = extractErrorCode(res.second)
            _state.update { it.copy(error = errText(errCode)) }
            return false
        }
        val parsed = runCatching { json.decodeFromString(RegisterRes.serializer(), res.second) }.getOrNull()
        if (parsed == null || parsed.token.isBlank()) {
            _state.update { it.copy(error = errText("server")) }
            return false
        }
        repo.setChatToken(parsed.token)
        _state.update { it.copy(me = parsed.me) }
        return true
    }

    private fun connectWsOrPoll() {
        if (!running) return
        val token = repo.currentPrefs().chat.token
        if (token.isBlank()) return
        if (wsFails >= 2) {
            startPolling()
            return
        }
        val wsUrl = CHAT_URL.replaceFirst("http", "ws") + "/v1/ws"
        val req = Request.Builder().url(wsUrl).build()
        var opened = false
        val currentWs = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened = true
                val auth = json.encodeToString(WsAuthMsg.serializer(), WsAuthMsg(token = token, since = 0))
                webSocket.send(auth)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val msg = runCatching { json.decodeFromString(WsIncoming.serializer(), text) }.getOrNull() ?: return
                when (msg.t) {
                    "ready" -> {
                        wsFails = 0
                        _state.update { cur ->
                            cur.copy(
                                ready = true,
                                me = msg.me ?: cur.me,
                                messages = mergeMessages(emptyList(), msg.messages),
                                error = ""
                            )
                        }
                        pingJob?.cancel()
                        pingJob = scope.launch {
                            while (running) {
                                delay(30_000)
                                runCatching { webSocket.send("""{"t":"ping"}""") }
                            }
                        }
                    }
                    "msg" -> {
                        msg.m?.let { m ->
                            _state.update { cur -> cur.copy(messages = mergeMessages(cur.messages, listOf(m))) }
                        }
                    }
                    "me" -> {
                        _state.update { cur -> cur.copy(me = msg.me ?: cur.me) }
                    }
                    "error" -> {
                        handleApiError(msg.error.ifBlank { msg.code }, msg.remaining)
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(webSocket, opened)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnect(webSocket, opened)
            }
        })
        ws = currentWs
    }

    private fun handleDisconnect(socket: WebSocket, opened: Boolean) {
        pingJob?.cancel()
        if (!running || ws !== socket) return
        _state.update { it.copy(ready = false) }
        if (!opened) wsFails++
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(if (opened) 1500L else 3000L)
            connectWsOrPoll()
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (running) {
                val token = repo.currentPrefs().chat.token
                if (token.isBlank()) break
                val since = _state.value.messages.lastOrNull()?.id ?: 0L
                val res = getJson("/v1/messages?since=$since", token)
                if (!running) break
                if (res.first) {
                    val parsed = runCatching { json.decodeFromString(MessagesRes.serializer(), res.second) }.getOrNull()
                    if (parsed != null) {
                        _state.update { cur ->
                            cur.copy(
                                ready = true,
                                me = parsed.me ?: cur.me,
                                messages = mergeMessages(cur.messages, parsed.messages),
                                error = ""
                            )
                        }
                    }
                } else {
                    handleApiError(extractErrorCode(res.second), null)
                }
                delay(15_000L)
            }
        }
    }

    private fun mergeMessages(existing: List<ChatMessage>, incoming: List<ChatMessage>): List<ChatMessage> {
        val cut = System.currentTimeMillis() - 24L * 3_600_000L
        val map = LinkedHashMap<Long, ChatMessage>()
        for (m in existing) map[m.id] = m
        for (m in incoming) map[m.id] = m
        return map.values.filter { it.ts > cut }.sortedBy { it.id }.takeLast(300)
    }

    private fun handleApiError(code: String, remaining: Int?) {
        if (code == "unauthorized") {
            stop()
            repo.setChatToken("")
            repo.setChatNick("")
            _state.update { it.copy(me = null, ready = false, error = errText(code)) }
            scope.launch {
                delay(600)
                startIfEligible()
            }
            return
        }
        if (code == "banned") {
            stop()
            _state.update { it.copy(error = errText(code)) }
            return
        }
        _state.update { it.copy(error = errText(code, remaining)) }
    }

    fun setNick(nick: String) {
        val token = repo.currentPrefs().chat.token
        if (token.isBlank()) return
        scope.launch {
            _state.update { it.copy(busy = true, error = "") }
            val bodyStr = json.encodeToString(NickReq.serializer(), NickReq(nick.trim()))
            val res = postJson("/v1/nick", bodyStr, token)
            if (res.first) {
                val parsed = runCatching { json.decodeFromString(MeRes.serializer(), res.second) }.getOrNull()
                val me = parsed?.me
                if (me != null) {
                    repo.setChatNick(me.nick)
                    _state.update { it.copy(busy = false, me = me, error = "") }
                    if (ws == null && pollJob == null) connectWsOrPoll()
                    return@launch
                }
            }
            _state.update { it.copy(busy = false, error = errText(extractErrorCode(res.second))) }
        }
    }

    fun sendMessage(text: String, onSent: () -> Unit) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.busy) return
        scope.launch {
            _state.update { it.copy(busy = true, error = "") }
            val activeWs = ws
            if (activeWs != null && _state.value.ready) {
                val sent = runCatching {
                    activeWs.send(json.encodeToString(WsSendMsg.serializer(), WsSendMsg(text = trimmed)))
                }.getOrDefault(false)
                if (sent) {
                    onSent()
                    _state.update { it.copy(busy = false) }
                } else {
                    _state.update { it.copy(busy = false, error = errText("network")) }
                }
                return@launch
            }
            val token = repo.currentPrefs().chat.token
            val res = postJson("/v1/messages", json.encodeToString(SendReq.serializer(), SendReq(trimmed)), token)
            if (res.first) {
                val parsed = runCatching { json.decodeFromString(SendRes.serializer(), res.second) }.getOrNull()
                if (parsed != null) {
                    onSent()
                    _state.update { cur ->
                        cur.copy(
                            busy = false,
                            me = parsed.me ?: cur.me,
                            messages = parsed.message?.let { mergeMessages(cur.messages, listOf(it)) } ?: cur.messages
                        )
                    }
                    return@launch
                }
            }
            handleApiError(extractErrorCode(res.second), extractRemaining(res.second))
            _state.update { it.copy(busy = false) }
        }
    }

    fun reportMessage(id: Long) {
        val token = repo.currentPrefs().chat.token
        if (token.isBlank()) return
        scope.launch {
            val res = postJson("/v1/report", json.encodeToString(ReportReq.serializer(), ReportReq(id)), token)
            if (res.first) {
                val parsed = runCatching { json.decodeFromString(ReportRes.serializer(), res.second) }.getOrNull()
                _state.update { cur ->
                    cur.copy(
                        messages = if (parsed?.hidden == true) cur.messages.filter { it.id != id } else cur.messages,
                        error = "",
                        info = "گزارش ثبت شد."
                    )
                }
                delay(2500)
                _state.update { it.copy(info = "") }
            } else {
                handleApiError(extractErrorCode(res.second), null)
            }
        }
    }

    fun forgetChat() {
        val token = repo.currentPrefs().chat.token
        stop()
        scope.launch {
            if (token.isNotBlank()) {
                postJson("/v1/forget", "{}", token)
            }
            repo.resetChat()
            _state.value = ChatUiState()
        }
    }

    private suspend fun postJson(path: String, body: String, token: String?): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder()
                    .url(CHAT_URL + path)
                    .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("Content-Type", "application/json")
                if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
                client.newCall(builder.build()).execute().use { resp ->
                    resp.isSuccessful to (resp.body?.string() ?: "{}")
                }
            }.getOrElse { false to """{"error":"network"}""" }
        }

    private suspend fun getJson(path: String, token: String?): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(CHAT_URL + path).get()
                if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
                client.newCall(builder.build()).execute().use { resp ->
                    resp.isSuccessful to (resp.body?.string() ?: "{}")
                }
            }.getOrElse { false to """{"error":"network"}""" }
        }

    private fun extractErrorCode(raw: String): String {
        val obj = runCatching { json.decodeFromString(JsonObject.serializer(), raw) }.getOrNull() ?: return "network"
        return obj["error"]?.jsonPrimitive?.contentOrNull ?: "server"
    }

    private fun extractRemaining(raw: String): Int? {
        val obj = runCatching { json.decodeFromString(JsonObject.serializer(), raw) }.getOrNull() ?: return null
        return obj["remaining"]?.jsonPrimitive?.intOrNull
    }
}
