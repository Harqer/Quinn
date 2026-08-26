package com.musically.studio.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class MaveArtist(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String
)

@Serializable
data class MaveImage(
    @SerialName("url") val url: String,
    @SerialName("height") val height: Int? = null,
    @SerialName("width") val width: Int? = null
)

@Serializable
data class MaveAlbum(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("artists") val artists: List<MaveArtist>? = null,
    @SerialName("images") val images: List<MaveImage>,
    @SerialName("description") val description: String? = null,
    @SerialName("likes") val likes: Int = 0,
    @SerialName("durationMs") val durationMs: Long = 0L
)

@Serializable
data class MaveLyricLine(
    @SerialName("text") val text: String,
    @SerialName("startMs") val startMs: Long,
    @SerialName("endMs") val endMs: Long
)

@Serializable
data class MaveHomeSection(
    val id: String,
    val title: String,
    val type: String
)

@Serializable
data class MaveUser(
    val displayName: String? = null,
    val avatarUrl: String? = null
)

@Serializable
data class UserSettings(
    val id: String = "",
    val isPremium: Boolean = false,
    val theme: String = "system",
    val parentalControlsEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val appsDevicesEnabled: Boolean = true,
    val offlineMode: Boolean = false,
    val allowAiAnalysis: Boolean = true,
    val user: MaveUser? = null
)

@Serializable
data class PaymentHistoriesItem(
    val id: String = "",
    val createdAt: String = "",
    val amount: Int = 0,
    val status: String = "completed"
)

@Serializable
data class MaveTrack(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("artists") val artists: List<MaveArtist>,
    @SerialName("album") val album: MaveAlbum,
    @SerialName("userId") val userId: String? = null, // Mave Creator UID if community track
    @SerialName("durationMs") val durationMs: Long = 0L,
    @SerialName("videoUrl") val videoUrl: String? = null,
    @SerialName("audioUrl") val audioUrl: String? = null,
    @SerialName("lyrics") val lyrics: List<MaveLyricLine>? = null,
    @SerialName("prompt") val prompt: String? = null
)

@Serializable
data class MaveTrackItem(
    @SerialName("track") val track: MaveTrack
)

@Serializable
data class MaveTracksResponse(
    @SerialName("items") val items: List<MaveTrackItem>
)

@Serializable
data class MavePlaylist(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("coverUrl") val coverUrl: String?,
    @SerialName("creator") val creator: String? = null,
    @SerialName("tracks") val tracks: List<MaveTrack> = emptyList(),
    @SerialName("likes") val likes: Int = 0,
    @SerialName("durationMs") val durationMs: Long = 0L,
    @SerialName("description") val description: String? = null
)

@Serializable
data class MaveCategory(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("colorHex") val colorHex: String?,
    @SerialName("imageUrl") val imageUrl: String?
)

@Serializable
data class MavePodcast(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("publisher") val publisher: String,
    @SerialName("imageUrl") val imageUrl: String?,
    @SerialName("description") val description: String?
)

@Serializable
data class MaveAudiobook(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("author") val author: String,
    @SerialName("narrator") val narrator: String?,
    @SerialName("imageUrl") val imageUrl: String?,
    @SerialName("duration") val duration: Int?,
    @SerialName("audioUrl") val audioUrl: String?
)

@Serializable
data class MaveEpisode(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String?,
    @SerialName("durationMs") val durationMs: Long,
    @SerialName("audioUrl") val audioUrl: String?,
    @SerialName("show") val show: MavePodcast
)
