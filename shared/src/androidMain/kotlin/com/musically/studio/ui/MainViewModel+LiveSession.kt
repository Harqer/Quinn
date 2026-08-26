/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MainViewModel+LiveSession.kt
 */

package com.musically.studio.ui

import androidx.lifecycle.viewModelScope
import com.musically.studio.ui.models.ChatMessage
import com.musically.studio.network.MaveTrack
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlinx.coroutines.tasks.await

fun MainViewModel.startLiveSession() {
    viewModelScope.launch {
        _isLiveSessionActive.value = true
        try {
            geminiLiveManager.connect()
        } catch (e: Exception) {
            Timber.e(e, "Error starting live session")
        }
    }
}

fun MainViewModel.stopLiveSession() {
    geminiLiveManager.disconnect()
    _isLiveSessionActive.value = false
}

fun MainViewModel.saveLiveSessionMessage(text: String, isUser: Boolean) {
    // Messages are stored in the in-memory `messages` SnapshotStateList which drives
    // the UI. Persistence to Supabase is done via sendLiveSessionMessage -> geminiLiveManager.
    // No additional write is needed here; callers append to `messages` directly.
    Timber.d("[MAIN_VM] saveLiveSessionMessage: isUser=%b, text=%s", isUser, text)
}

fun MainViewModel.refreshLiveSessionHistory() {
    viewModelScope.launch {
        try {
            // Live session messages are ephemeral and stored in `messages` in-memory.
            // Supabase persistence for full chat history is handled by ChatRepository.
            Timber.d("[MAIN_VM] refreshLiveSessionHistory: using in-memory messages list (size=%d)", messages.size)
        } catch (e: Exception) {
            Timber.e(e, "Error refreshing history")
        }
    }
}


fun MainViewModel.sendLiveSessionMessage(text: String) {
    viewModelScope.launch {
        try {
            messages.add(0, ChatMessage(text, true))
            saveLiveSessionMessage(text, true)
            geminiLiveManager.sendText(text)
        } catch (e: Exception) {
            Timber.e(e, "Error sending text to Gemini")
        }
    }
}

fun MainViewModel.sendVisionFrame(bytes: ByteArray) {
    viewModelScope.launch {
        try {
            geminiLiveManager.sendVideoFrame(bytes)
        } catch (e: Exception) {
            Timber.e(e, "Error sending video frame")
        }
    }
}

fun MainViewModel.generateFromTrack(track: MaveTrack) {
    sendTextCommand("Generate a track similar to ${track.name} by ${track.album?.artists?.firstOrNull()?.name ?: "Unknown Artist"}")
}
