/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for ChatViewModel.kt
 */

package com.musically.studio.ui.screens


import android.media.MediaPlayer
import timber.log.Timber
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.musically.studio.data.repository.ChatRepository
import com.musically.studio.services.ChatGenerativeService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import com.musically.studio.network.GeminiLiveManager
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat

data class MaveChatTrack(
    val title: String,
    val artist: String,
    val trackId: String? = null
)

data class MaveChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val tracks: List<MaveChatTrack>? = null,
    val audioUrl: String? = null,
    val coverArtUrl: String? = null,
    val videoUrl: String? = null,
    val type: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val generativeService: ChatGenerativeService,
    private val geminiLiveManager: GeminiLiveManager
) : ViewModel() {
    private val _messages = MutableStateFlow<List<MaveChatMessage>>(emptyList())
    val messages: StateFlow<List<MaveChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var isRecordingVoice = false
    private var recordingJob: kotlinx.coroutines.Job? = null
    private var audioRecord: AudioRecord? = null

    init {
        viewModelScope.launch {
            collectGeminiEvents()
        }
        viewModelScope.launch {
            loadChatHistory()
        }
        viewModelScope.launch(Dispatchers.IO) {
            com.musically.studio.WearableStreamingService.cameraFrames.collect { frameBytes ->
                geminiLiveManager.sendVideoFrame(frameBytes)
            }
        }
    }

    private suspend fun collectGeminiEvents() {
        viewModelScope.launch {
            geminiLiveManager.transcripts.collect { transcript ->
                val newMsg = MaveChatMessage(
                    id = System.currentTimeMillis().toString(),
                    sender = if (transcript.startsWith("You: ")) "user" else "mave",
                    text = transcript.removePrefix("You: ").removePrefix("Mave: ")
                )
                _messages.value = _messages.value + newMsg
                saveMessage(newMsg)
            }
        }
        viewModelScope.launch {
            geminiLiveManager.functionCalls.collect { call ->
                val name = call.optString("name")
                val callId = call.optString("id")
                try {
                    val argsMap = mutableMapOf<String, Any>()
                    val argsObj = call.optJSONObject("args")
                    if (argsObj != null) {
                        val keys = argsObj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            argsObj.get(key)?.let { if (it != JSONObject.NULL) argsMap[key] = it }
                        }
                    }
                    val result = chatRepository.executeTool(name, argsMap)
                    geminiLiveManager.sendResponse(callId, name, result)
                } catch (e: Exception) {
                    val errorObj = JSONObject().apply { put("error", e.message) }
                    geminiLiveManager.sendResponse(callId, name, errorObj)
                }
            }
        }
    }

    private suspend fun loadChatHistory() {
        // Delegate to repository — returns emptyFlow() until Supabase migration is complete.
        // When the repository is wired, this will automatically populate the message list.
        chatRepository.getChatHistory(sessionId = "default").collect { history ->
            if (history.isNotEmpty()) {
                _messages.value = history.map { msg ->
                    MaveChatMessage(id = System.currentTimeMillis().toString(), sender = if (msg.isUser) "user" else "assistant", text = msg.text)
                }
            }
        }
    }

    private fun saveChatHistory() {
        // DataConnect handles messages individually as they are added, so this is unused.
        // We will call saveMessage(msg) below.
        // Intentionally empty
    }

    private fun saveMessage(msg: MaveChatMessage) {
        // NOTE: Supabase persistence migration pending — messages are not yet stored server-side.
        // Route through chatRepository when the Edge Function is deployed.
        Timber.w("[CHAT] Message not persisted (Supabase migration pending): sender=%s, id=%s", msg.sender, msg.id)
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val userMsg = MaveChatMessage(id = System.currentTimeMillis().toString(), sender = "user", text = text.trim())
        _messages.value = _messages.value + userMsg
        saveMessage(userMsg)

        // Route through GeminiLiveManager — the AI reply arrives via the transcripts flow
        // collected in collectGeminiEvents() which is already running from init{}.
        viewModelScope.launch {
            try {
                geminiLiveManager.sendTextMessage(text.trim())
            } catch (e: Exception) {
                Timber.e(e, "[CHAT] Failed to send message to Gemini Live")
                val errId = System.currentTimeMillis().toString()
                _messages.value = _messages.value + MaveChatMessage(
                    id = errId,
                    sender = "ai",
                    text = "[Error] Could not reach AI. Please check your connection and try again."
                )
            }
        }
    }

    fun generateNarrativeSeries(topic: String, type: String = "podcast", targetEpisodes: Int = 3) {
        val promptText = "Generate a $targetEpisodes-episode $type series about: $topic. " +
            "For each episode provide a title, description, and full script."
        val userMsg = MaveChatMessage(
            id = System.currentTimeMillis().toString(),
            sender = "user",
            text = "Generate a $type about $topic"
        )
        _messages.value = _messages.value + userMsg
        saveMessage(userMsg)

        // Route through GeminiLiveManager — the AI reply streams back via the transcripts flow.
        viewModelScope.launch {
            try {
                geminiLiveManager.sendTextMessage(promptText)
            } catch (e: Exception) {
                Timber.e(e, "[CHAT] generateNarrativeSeries failed for type=%s", type)
                _messages.value = _messages.value + MaveChatMessage(
                    id = System.currentTimeMillis().toString(),
                    sender = "ai",
                    text = "[Error] $type generation failed. Please try again."
                )
            }
        }
    }


    private fun handleError(e: Exception, responseId: String, addedEmptyMessage: Boolean) {
        var errMsg = e.message ?: "Unknown error"
        if (errMsg.contains("429") || errMsg.contains("quota", ignoreCase = true) || errMsg.contains("RESOURCE_EXHAUSTED")) {
            errMsg = "Quota reached. Please try again later."
        } else if (errMsg.contains("503") || errMsg.contains("overloaded", ignoreCase = true)) {
            errMsg = "Server overloaded. Please try again later."
        } else if (errMsg.startsWith("{") || errMsg.contains("\"error\"")) {
            errMsg = "An unexpected error occurred. Please try again."
        }
        if (addedEmptyMessage) {
            _messages.value = _messages.value.map {
                if (it.id == responseId) it.copy(text = "[Error] Error: $errMsg") else it
            }
        } else {
            _messages.value = _messages.value + MaveChatMessage(
                id = responseId,
                sender = "ai",
                text = "[Error] Error: $errMsg"
            )
        }
        _messages.value.lastOrNull()?.let { saveMessage(it) }
    }

    private fun handleToolCall(name: String, args: Map<String, Any?>) {
        // Note: collectGeminiEvents() is already launched from init{} — do NOT re-launch it here.
        viewModelScope.launch {
            try {
                val nonNullArgs = args.filterValues { it != null } as Map<String, Any>
                when (name) {
                    "generate_full_track" -> handleGenerateTrack(name, nonNullArgs)
                    "tweak_instrumentation" -> handleTweakInstrumentation(name, nonNullArgs)
                    "generate_cover_image" -> handleGenerateCoverArt(nonNullArgs)
                    "generate_music_video" -> handleGenerateVideo(nonNullArgs)
                    else -> handleGenericToolCall(name, nonNullArgs)
                }
            } catch (e: Exception) {
                Timber.e(e, "Tool call '$name' failed")
                _messages.value = _messages.value + MaveChatMessage(
                    id = System.currentTimeMillis().toString(),
                    sender = "ai",
                    text = "[Error] Tool error (${name}): ${e.message}"
                )
                _messages.value.lastOrNull()?.let { saveMessage(it) }
            }
        }
    }
    
    private suspend fun handleGenerateTrack(name: String, args: Map<String, Any>) {
        val result = chatRepository.executeTool(name, args)
        val resObj = result.optJSONObject("result")
        val audioUrl = resObj?.optString("audioUrl")
        val trackName = resObj?.optString("trackName")
        val artistName = resObj?.optString("artistName")
        val responseText = resObj?.optString("response").let { if (it.isNullOrBlank()) "Here is your track!" else it }
        
        val chatTracks = if (!trackName.isNullOrBlank() && !artistName.isNullOrBlank()) {
            listOf(MaveChatTrack(title = trackName, artist = artistName))
        } else {
            emptyList()
        }

        val msg = MaveChatMessage(
            id = System.currentTimeMillis().toString(),
            sender = "ai",
            text = responseText,
            tracks = chatTracks,
            audioUrl = audioUrl,
            type = "track"
        )
        _messages.value = _messages.value + msg
        _messages.value.lastOrNull()?.let { saveMessage(it) }
        
        if (!audioUrl.isNullOrBlank()) {
            withContext(Dispatchers.Main) {
                try {
                    val player = MediaPlayer()
                    player.setDataSource(audioUrl)
                    player.setOnPreparedListener { it.start() }
                    player.setOnCompletionListener { it.release() }
                    player.prepareAsync()
                } catch (e: Exception) {
                    Timber.e(e, "MediaPlayer setup failed")
                }
            }
        }
    }

    private suspend fun handleTweakInstrumentation(name: String, args: Map<String, Any>) {
        val result = chatRepository.executeTool(name, args)
        val audioUrl = result.optString("audioUrl").takeIf { it.isNotBlank() }
        _messages.value = _messages.value + MaveChatMessage(
            id = System.currentTimeMillis().toString(),
            sender = "ai",
            text = result.optString("message", "Instrumentation updated."),
            audioUrl = audioUrl,
            type = if (audioUrl != null) "track" else null
        )
        _messages.value.lastOrNull()?.let { saveMessage(it) }
    }

    private suspend fun handleGenerateCoverArt(args: Map<String, Any?>) {
        val prompt = args["prompt"] as? String ?: ""
        val hq = args["hq"] as? Boolean ?: false
        val result = chatRepository.generateCover(prompt, hq)
        val url = result.optString("imageUrl").ifBlank { result.optString("url") }
        if (url.isNotBlank()) {
            _messages.value = _messages.value + MaveChatMessage(
                id = System.currentTimeMillis().toString(),
                sender = "ai",
                text = "Cover art updated!",
                coverArtUrl = url,
                type = "cover_art"
            )
        } else {
            _messages.value = _messages.value + MaveChatMessage(
                id = System.currentTimeMillis().toString(),
                sender = "ai",
                text = "[Error] Cover art generation failed"
            )
        }
        _messages.value.lastOrNull()?.let { saveMessage(it) }
    }

    private suspend fun handleGenerateVideo(args: Map<String, Any?>) {
        val loadingId = System.currentTimeMillis().toString()
        _messages.value = _messages.value + MaveChatMessage(
            id = loadingId,
            sender = "ai",
            text = "Generating your music video..."
        )
        val prompt = args["prompt"] as? String ?: ""
        val trackId = args["trackId"] as? String ?: ""
        val result = chatRepository.generateVideo(prompt, trackId)
        val url = result.optString("videoUrl").ifBlank { result.optString("url") }
        if (url.isNotBlank()) {
            _messages.value = _messages.value.map {
                if (it.id == loadingId) it.copy(text = "Your music video is ready!", videoUrl = url, type = "video")
                else it
            }
        } else {
            _messages.value = _messages.value.map {
                if (it.id == loadingId) it.copy(text = "[Error] Video generation failed")
                else it
            }
        }
        _messages.value.lastOrNull()?.let { saveMessage(it) }
    }

    private suspend fun handleGenericToolCall(name: String, args: Map<String, Any>) {
        val result = chatRepository.executeTool(name, args)
        _messages.value = _messages.value + MaveChatMessage(
            id = System.currentTimeMillis().toString(),
            sender = "ai",
            text = result.optString("message", "Done.")
        )
        _messages.value.lastOrNull()?.let { saveMessage(it) }
    }

    fun generateCoverArt(prompt: String, hq: Boolean = false) {
        handleToolCall("generate_cover_image", mapOf("prompt" to prompt, "hq" to hq))
    }

    fun generateVideo(prompt: String) {
        handleToolCall("generate_music_video", mapOf("prompt" to prompt))
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun recordVoice(context: android.content.Context) {
        if (isRecordingVoice) {
            isRecordingVoice = false
            audioRecord?.stop()
            audioRecord?.release()
            audioRecord = null
            recordingJob?.cancel()
            _messages.value = _messages.value + MaveChatMessage(
                id = System.currentTimeMillis().toString(),
                sender = "ai",
                text = "Voice sent to live session."
            )
            return
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _messages.value = _messages.value + MaveChatMessage(
                id = System.currentTimeMillis().toString(),
                sender = "ai",
                text = "[Error] Please grant microphone permission."
            )
            return
        }

        val sampleRate = 16000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val audioFormat = AudioFormat.ENCODING_PCM_16BIT
        val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
            )

            audioRecord?.startRecording()
            isRecordingVoice = true

            recordingJob = viewModelScope.launch(Dispatchers.IO) {
                val buffer = ByteArray(bufferSize)
                while (isRecordingVoice) {
                    val read = audioRecord?.read(buffer, 0, bufferSize) ?: 0
                    if (read > 0) {
                        val pcmData = buffer.copyOfRange(0, read)
                        geminiLiveManager.sendAudio(pcmData)
                    }
                }
            }
            _messages.value = _messages.value + MaveChatMessage(
                id = System.currentTimeMillis().toString(),
                sender = "ai",
                text = "Recording voice... Tap again to stop."
            )
        } catch (e: Exception) {
            Timber.e(e, "Failed to start recording")
        }
    }

    fun sendVisionFrame(base64: String, mimeType: String) {
        viewModelScope.launch {
            geminiLiveManager.sendVideoFrame(base64, mimeType)
        }
    }
}
