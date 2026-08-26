/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MainViewModel+Firebase.kt (now MainViewModel+Supabase)
 */

package com.musically.studio.ui

import timber.log.Timber
import com.musically.studio.network.MaveTrack
import com.musically.studio.network.MavePlaylist
import com.musically.studio.network.MaveCategory
import com.musically.studio.network.MaveAudiobook
import com.musically.studio.network.MavePodcast
import android.content.Context
import androidx.lifecycle.viewModelScope
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import io.github.jan.supabase.functions.functions
import io.ktor.client.request.setBody
import io.ktor.client.call.body

/** Singleton OkHttpClient — reuses connection pool across all backend REST calls. */
internal val sharedOkHttpClient: okhttp3.OkHttpClient = okhttp3.OkHttpClient.Builder()
    .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
    .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
    .build()

private var audioRecordInstance: AudioRecord? = null
private var voiceRecordingJob: kotlinx.coroutines.Job? = null

fun MainViewModel.fetchPlaylists() {
    viewModelScope.launch {
        dataConnectRepository.getPlaylists()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch playlists")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch playlists"
            }
            .collectLatest { items ->
                _playlists.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchUserTracks() {
    viewModelScope.launch {
        dataConnectRepository.getUserTracks()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch user tracks")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch user tracks"
            }
            .collectLatest { items ->
                _tracks.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchLikedTracks() {
    viewModelScope.launch {
        dataConnectRepository.getLikedTracks()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch liked tracks")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch liked tracks"
            }
            .collectLatest { items ->
                _likedTracks.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchBookmarkedTracks() {
    viewModelScope.launch {
        dataConnectRepository.getBookmarkedTracks()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch bookmarked tracks")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch bookmarked tracks"
            }
            .collectLatest { items ->
                _bookmarkedTracks.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchCommunityTracks() {
    viewModelScope.launch {
        dataConnectRepository.getCommunityTracks()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch community tracks")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch community tracks"
            }
            .collectLatest { items ->
                _communityTracks.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchCategories() {
    viewModelScope.launch {
        dataConnectRepository.getCategories()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch categories")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch categories"
            }
            .collectLatest { items ->
                _categories.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchAudiobooks() {
    viewModelScope.launch {
        dataConnectRepository.getAudiobooks()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch audiobooks")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch audiobooks"
            }
            .collectLatest { items ->
                _audiobooks.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.fetchPodcasts() {
    viewModelScope.launch {
        dataConnectRepository.getPodcasts()
            .onStart { _isLoading.value = true }
            .catch { e ->
                Timber.e(e, "[MAIN_VM] Failed to fetch podcasts")
                _isLoading.value = false
                _catalogErrorMessage.value = e.message ?: "Failed to fetch podcasts"
            }
            .collectLatest { items ->
                _podcasts.value = items
                _isLoading.value = false
            }
    }
}

fun MainViewModel.generateMusicPrompts(query: String) {
    Timber.d("[MAIN_VM] Generating music prompts for query: %s", query)
    sendTextCommand("Compose music prompt for: $query")
}

fun MainViewModel.sendTextCommand(text: String) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Sending text command to Gemini Live Manager: %s", text)
        try {
            geminiLiveManager.sendTextMessage(text)
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to send text command")
        }
    }
}

fun MainViewModel.generateCoverMedia(trackId: String?, customPrompt: String, apiType: String, onComplete: (String?) -> Unit) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Generating cover media with prompt: %s, apiType: %s", customPrompt, apiType)
        try {
            val response = supabaseClient.functions.invoke("generate-cover") {
                setBody(com.musically.studio.ui.models.CoverRequest(customPrompt, apiType))
            }
            val responseBody = response.bodyAsText()
            val jsonResponse = JSONObject(responseBody)
            val imageUrl = jsonResponse.optString("url", "")
            withContext(Dispatchers.Main) {
                onComplete(imageUrl?.takeIf { it.isNotBlank() })
            }
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to generate cover media")
            withContext(Dispatchers.Main) {
                onComplete(null)
            }
        }
    }
}

fun MainViewModel.clearCatalogError() {
    Timber.d("[MAIN_VM] Clearing catalog error state")
    _catalogErrorMessage.value = null
}

fun MainViewModel.clearLiveSessionHistory() {
    Timber.d("[MAIN_VM] Clearing live session history")
    messages.clear()
}

fun MainViewModel.generateLyrics(trackId: String, audioUrl: String?) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Generating lyrics for track: %s", trackId)
        _lyrics.value = null // Reset before fetch
        try {
            val response = supabaseClient.functions.invoke("generate-lyrics") {
                setBody(com.musically.studio.ui.models.LyricsRequest(trackId, audioUrl ?: ""))
            }
            val responseBody = response.bodyAsText()
            val jsonResponse = JSONObject(responseBody)
            val newLyrics = jsonResponse.optString("lyrics", "Failed to generate lyrics. Please try again.")
            withContext(Dispatchers.Main) {
                _lyrics.value = newLyrics
            }
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to generate lyrics")
            _lyrics.value = "Failed to generate lyrics. Please try again."
        }
    }
}

@android.annotation.SuppressLint("MissingPermission")
fun MainViewModel.recordVoice(context: Context?) {
    if (context == null) return

    if (_isRecording.value) {
        stopRecording()
        return
    }

    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        Timber.e("[MAIN_VM] Missing RECORD_AUDIO permission")
        return
    }

    val sampleRate = 16000
    val channelConfig = AudioFormat.CHANNEL_IN_MONO
    val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

    try {
        audioRecordInstance = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            channelConfig,
            audioFormat,
            bufferSize
        )

        audioRecordInstance?.startRecording()
        _isRecording.value = true
        Timber.d("[MAIN_VM] Initiating voice recording session")

        voiceRecordingJob = viewModelScope.launch(Dispatchers.IO) {
            val buffer = ByteArray(bufferSize)
            while (_isRecording.value) {
                val read = audioRecordInstance?.read(buffer, 0, bufferSize) ?: 0
                if (read > 0) {
                    val pcmData = buffer.copyOfRange(0, read)
                    geminiLiveManager.sendAudio(pcmData)
                }
            }
        }
    } catch (e: Exception) {
        Timber.e(e, "[MAIN_VM] Failed to start recording")
        _isRecording.value = false
    }
}

fun MainViewModel.sendChatMessage(prompt: String) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Sending chat message: %s", prompt)
        messages.add(com.musically.studio.ui.models.ChatMessage(prompt, true))
        _isLoading.value = true
        try {
            val response = supabaseClient.functions.invoke("chat-message") {
                setBody(com.musically.studio.ui.models.ChatMessageRequest(prompt))
            }
            val responseBody = response.bodyAsText()
            val jsonResponse = JSONObject(responseBody)
            val reply = jsonResponse.optString("reply", "Failed to process request. Please check your connection and try again.")
            withContext(Dispatchers.Main) {
                messages.add(com.musically.studio.ui.models.ChatMessage(reply, false))
                _isLoading.value = false
            }
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to send chat message")
            val userMessage = "Failed to process request. Please check your connection and try again."
            messages.add(com.musically.studio.ui.models.ChatMessage(userMessage, false))
            _catalogErrorMessage.value = userMessage
            _isLoading.value = false
        }
    }
}

fun MainViewModel.generateNarrativeSeries(topic: String, type: String = "podcast", targetEpisodes: Int = 3) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Generating narrative series: %s (type=%s)", topic, type)
        messages.add(com.musically.studio.ui.models.ChatMessage("Generate a $type about $topic", true))
        _isLoading.value = true
        
        try {
            val response = supabaseClient.functions.invoke("generate-narrative") {
                setBody(com.musically.studio.ui.models.NarrativeRequest(topic, type, targetEpisodes))
            }
            val responseBody = response.bodyAsText()
            val jsonResponse = JSONObject(responseBody)
            val title = jsonResponse.optString("title", "Untitled Series")
            withContext(Dispatchers.Main) {
                messages.add(com.musically.studio.ui.models.ChatMessage("Generated series: $title", false))
                _isLoading.value = false
            }
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to generate narrative series")
            val userMessage = "Failed to process generation request. Please try again."
            messages.add(com.musically.studio.ui.models.ChatMessage(userMessage, false))
            _catalogErrorMessage.value = userMessage
            _isLoading.value = false
        }
    }
}

/**
 * Adds [trackId] to the specified playlist.
 * If [playlistId] is not provided, it falls back to bookmarking the track.
 */
fun MainViewModel.addToPlaylist(playlistId: String, trackId: String) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Adding track %s to playlist %s", trackId, playlistId)
        try {
            val success = dataConnectRepository.addTrackToPlaylist(trackId, playlistId)
            if (success) {
                Timber.d("[MAIN_VM] Successfully added track %s to playlist %s", trackId, playlistId)
            } else {
                Timber.w("[MAIN_VM] addTrackToPlaylist returned false for track %s", trackId)
                _catalogErrorMessage.value = "Couldn't add to playlist. Please try again."
            }
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to add track %s to playlist", trackId)
            _catalogErrorMessage.value = "Couldn't add to playlist. Please try again."
        }
    }
}

fun MainViewModel.viewArtist(context: Context, track: MaveTrack) {
    val artistId = track.artists.firstOrNull()?.id
    if (artistId != null) {
        navigateTo(com.musically.studio.ui.navigation.Route.UserProfile(artistId))
    } else {
        Timber.w("No artist ID found for track %s", track.id)
    }
}

fun MainViewModel.sendFrame(base64: String) {
    viewModelScope.launch {
        try {
            geminiLiveManager.sendVideoFrame(base64)
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to send frame")
        }
    }
}

fun MainViewModel.fetchCatalog() {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Fetching music catalog")
        fetchCategories()
        fetchAudiobooks()
        fetchPodcasts()
        fetchCommunityTracks()
    }
}

/**
 * Loads the home sections layout from DataConnect.
 *
 * This is a suspend function so the UI can call it within a [LaunchedEffect] while
 * keeping DataConnect access inside the ViewModel (MVVM compliance — screens must not
 * access DataConnect directly).
 *
 * @return the list of home section definitions, or an empty list on error.
 */
suspend fun MainViewModel.loadHomeSections(): List<com.musically.studio.network.MaveHomeSection> {
    return try {
        // TODO: Load from Supabase edge function or query
        emptyList()
    } catch (e: Exception) {
        Timber.e(e, "[MAIN_VM] Failed to load home sections")
        emptyList()
    }
}


fun MainViewModel.stopRecording() {
    Timber.d("[MAIN_VM] Stopping voice recording session")
    _isRecording.value = false
    audioRecordInstance?.stop()
    audioRecordInstance?.release()
    audioRecordInstance = null
    voiceRecordingJob?.cancel()
    voiceRecordingJob = null
}

fun MainViewModel.onGalleryImageSelected(base64: String) {
    sendFrame(base64)
}

fun MainViewModel.sendVisionFrame(base64: String, mimeType: String = "image/jpeg") {
    viewModelScope.launch {
        try {
            geminiLiveManager.sendVideoFrame(base64, mimeType)
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to send vision frame")
        }
    }
}

fun MainViewModel.fetchVibesByUserId(userId: String) {
    Timber.d("[MAIN_VM] Fetching vibes for user: %s", userId)
    viewModelScope.launch {
        try {
            _isLoading.value = true
            // TODO: Migrate to Supabase Edge Functions
            fetchCommunityTracks()
            fetchUserTracks()
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to fetch personalized Spotify vibe")
            fetchCommunityTracks()
        } finally {
            _isLoading.value = false
        }
    }
}

fun MainViewModel.createPlaylist(name: String) {
    viewModelScope.launch {
        Timber.d("[MAIN_VM] Creating new playlist: %s", name)
        try {
            val result = dataConnectRepository.createPlaylist(name = name)
            Timber.d("[MAIN_VM] Successfully created playlist")
            fetchPlaylists() // Refresh the user's playlists
        } catch (e: Exception) {
            Timber.e(e, "[MAIN_VM] Failed to create playlist")
            _catalogErrorMessage.value = "Couldn't create playlist. Please try again."
        }
    }
}
