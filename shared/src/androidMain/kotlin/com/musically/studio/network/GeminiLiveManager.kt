package com.musically.studio.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import timber.log.Timber
import io.github.jan.supabase.functions.functions
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import com.musically.studio.ui.models.TokenRequest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class ConnectionState {
    DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, ERROR
}

@Singleton
class GeminiLiveManager @Inject constructor(
    private val supabaseClient: io.github.jan.supabase.SupabaseClient
) {

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _functionCalls = MutableSharedFlow<JSONObject>(extraBufferCapacity = 64)
    val functionCalls: SharedFlow<JSONObject> = _functionCalls.asSharedFlow()

    private val _transcripts = MutableStateFlow("")
    val transcripts: StateFlow<String> = _transcripts.asStateFlow()

    private val _thoughts = MutableStateFlow("")
    val thoughts: StateFlow<String> = _thoughts.asStateFlow()

    private val _audioOutput = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    val audioOutput: SharedFlow<ByteArray> = _audioOutput.asSharedFlow()

    private val client = OkHttpClient()
    private var webSocket: WebSocket? = null

    private val scope = CoroutineScope(Dispatchers.IO)

    fun connect(resume: Boolean = false, systemInstruction: String? = null) {
        if (_connectionState.value == ConnectionState.CONNECTING || _connectionState.value == ConnectionState.CONNECTED) return
        
        _connectionState.value = ConnectionState.CONNECTING
        
        scope.launch {
            try {
                // Fetch Ephemeral Token from Supabase Edge Function
                val response = supabaseClient.functions.invoke("get-live-token") {
                    setBody(TokenRequest())
                }
                val responseBody = response.bodyAsText()
                val tokenJson = JSONObject(responseBody)
                val token = tokenJson.optString("token", "")
                
                if (token.isEmpty()) {
                    Timber.e("Failed to obtain ephemeral token")
                    _connectionState.value = ConnectionState.ERROR
                    return@launch
                }
                
                // Connect directly to Gemini Live API using the Ephemeral Token
                val wsRequest = Request.Builder()
                    .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?bearer_token=$token")
                    .build()
                    
                webSocket = client.newWebSocket(wsRequest, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        Timber.d("WebSocket Connected to Gemini")
                        _connectionState.value = ConnectionState.CONNECTED
                
                // If systemInstruction is provided, send initial setup
                systemInstruction?.let {
                    val setupMsg = JSONObject().apply {
                        val setup = JSONObject().apply {
                            val sysInst = JSONObject().apply {
                                val parts = JSONObject().apply { put("text", it) }
                                put("parts", parts)
                            }
                            put("systemInstruction", sysInst)
                        }
                        put("setup", setup)
                    }
                    webSocket.send(setupMsg.toString())
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                Timber.d("Received text message: $text")
                try {
                    val json = JSONObject(text)
                    if (json.has("serverContent")) {
                        val serverContent = json.getJSONObject("serverContent")
                        val modelTurn = serverContent.optJSONObject("modelTurn")
                        val parts = modelTurn?.optJSONArray("parts")
                        if (parts != null && parts.length() > 0) {
                            for (i in 0 until parts.length()) {
                                val part = parts.getJSONObject(i)
                                if (part.has("text")) {
                                    val newText = part.getString("text")
                                    _transcripts.value = _transcripts.value + newText
                                }
                                if (part.has("inlineData")) {
                                    val inlineData = part.getJSONObject("inlineData")
                                    val base64Data = inlineData.getString("data")
                                    val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                                    _audioOutput.tryEmit(bytes)
                                }
                                if (part.has("functionCall")) {
                                    _functionCalls.tryEmit(part.getJSONObject("functionCall"))
                                } else if (part.has("toolCall")) {
                                    _functionCalls.tryEmit(part.getJSONObject("toolCall"))
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "Error parsing WebSocket text message")
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                // Audio might arrive as direct binary if the proxy optimizes it
                _audioOutput.tryEmit(bytes.toByteArray())
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Timber.d("WebSocket Closed: $code / $reason")
                _connectionState.value = ConnectionState.DISCONNECTED
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Timber.e(t, "WebSocket Failure")
                _connectionState.value = ConnectionState.ERROR
            }
        })
        } catch (e: Exception) {
            Timber.e(e, "Error connecting to Gemini")
            _connectionState.value = ConnectionState.ERROR
        }
        }
    }

    fun disconnect() {
        webSocket?.close(1000, "User disconnected")
        webSocket = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    suspend fun sendTextMessage(text: String) {
        val msg = JSONObject().apply {
            val realtimeInput = JSONObject().apply {
                val mediaChunks = JSONObject().apply {
                    put("mimeType", "text/plain")
                    put("data", text)
                }
                put("mediaChunks", org.json.JSONArray().put(mediaChunks))
            }
            put("realtimeInput", realtimeInput)
        }
        webSocket?.send(msg.toString())
    }
    
    suspend fun sendText(text: String) {
        sendTextMessage(text)
    }

    suspend fun sendAudio(pcmData: ByteArray) {
        val msg = JSONObject().apply {
            val realtimeInput = JSONObject().apply {
                val mediaChunks = JSONObject().apply {
                    put("mimeType", "audio/pcm;rate=16000")
                    put("data", android.util.Base64.encodeToString(pcmData, android.util.Base64.NO_WRAP))
                }
                put("mediaChunks", org.json.JSONArray().put(mediaChunks))
            }
            put("realtimeInput", realtimeInput)
        }
        webSocket?.send(msg.toString())
    }

    suspend fun sendVideoFrame(bytes: ByteArray) {
        val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        sendVideoFrame(base64, "image/jpeg")
    }
    
    suspend fun sendVideoFrame(base64: String, mimeType: String = "image/jpeg") {
        val msg = JSONObject().apply {
            val realtimeInput = JSONObject().apply {
                val mediaChunks = JSONObject().apply {
                    put("mimeType", mimeType)
                    put("data", base64)
                }
                put("mediaChunks", org.json.JSONArray().put(mediaChunks))
            }
            put("realtimeInput", realtimeInput)
        }
        webSocket?.send(msg.toString())
    }

    fun sendResponse(callId: String, name: String, response: JSONObject) {
        val msg = JSONObject().apply {
            val toolResponse = JSONObject().apply {
                val functionResponses = JSONObject().apply {
                    put("id", callId)
                    put("name", name)
                    put("response", response)
                }
                put("functionResponses", org.json.JSONArray().put(functionResponses))
            }
            put("toolResponse", toolResponse)
        }
        webSocket?.send(msg.toString())
    }
}
