package com.musically.studio.ui.models

import kotlinx.serialization.Serializable

@Serializable
data class CoverRequest(val prompt: String, val style: String)

@Serializable
data class LyricsRequest(val track_id: String, val audio_url: String)

@Serializable
data class ChatMessageRequest(val message: String)

@Serializable
data class NarrativeRequest(val topic: String, val type: String, val target_episodes: Int)

@Serializable
class TokenRequest
