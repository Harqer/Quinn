package com.musically.studio.data.repository

import com.musically.studio.network.MaveAudiobook
import com.musically.studio.network.MaveCategory
import com.musically.studio.network.MavePlaylist
import com.musically.studio.network.MavePodcast
import com.musically.studio.network.MaveTrack
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataConnectRepository @Inject constructor(
    private val supabaseClient: SupabaseClient
) {

    fun getPlaylists(): Flow<List<MavePlaylist>> = flow {
        try {
            emit(supabaseClient.postgrest["playlists"].select().decodeList<MavePlaylist>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getUserTracks(): Flow<List<MaveTrack>> = flow {
        try {
            emit(supabaseClient.postgrest["tracks"].select().decodeList<MaveTrack>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getLikedTracks(): Flow<List<MaveTrack>> = flow {
        try {
            emit(supabaseClient.postgrest["tracks"].select {
                filter { eq("liked", true) }
            }.decodeList<MaveTrack>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getBookmarkedTracks(): Flow<List<MaveTrack>> = flow {
        try {
            emit(supabaseClient.postgrest["tracks"].select {
                filter { eq("bookmarked", true) }
            }.decodeList<MaveTrack>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getCommunityTracks(): Flow<List<MaveTrack>> = flow {
        try {
            emit(supabaseClient.postgrest["tracks"].select().decodeList<MaveTrack>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getCategories(): Flow<List<MaveCategory>> = flow {
        try {
            emit(supabaseClient.postgrest["categories"].select().decodeList<MaveCategory>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getAudiobooks(): Flow<List<MaveAudiobook>> = flow {
        try {
            emit(supabaseClient.postgrest["audiobooks"].select().decodeList<MaveAudiobook>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getPodcasts(): Flow<List<MavePodcast>> = flow {
        try {
            emit(supabaseClient.postgrest["podcasts"].select().decodeList<MavePodcast>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun listInstruments(): Flow<List<String>> = flow {
        try {
            emit(supabaseClient.postgrest["instruments"].select().decodeList<String>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }
    
    suspend fun getEpisode(episodeUri: String): com.musically.studio.network.MaveEpisode? {
        return try {
            supabaseClient.postgrest["episodes"].select {
                filter { eq("uri", episodeUri) }
            }.decodeSingleOrNull<com.musically.studio.network.MaveEpisode>()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getTrack(trackId: String): com.musically.studio.network.MaveTrack? {
        return try {
            supabaseClient.postgrest["tracks"].select {
                filter { eq("id", trackId) }
            }.decodeSingleOrNull<com.musically.studio.network.MaveTrack>()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun addTrackToPlaylist(trackId: String, playlistId: String): Boolean {
        return try {
            supabaseClient.postgrest["playlist_tracks"].insert(mapOf("track_id" to trackId, "playlist_id" to playlistId))
            true
        } catch (e: Exception) {
            false
        }
    }
    
    suspend fun bookmarkTrack(trackId: String): Boolean {
        return try {
            supabaseClient.postgrest["bookmarks"].insert(mapOf("track_id" to trackId))
            true
        } catch (e: Exception) {
            false
        }
    }
    
    suspend fun likeTrack(trackId: String): Boolean {
        return try {
            supabaseClient.postgrest["likes"].insert(mapOf("track_id" to trackId))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun unlikeTrack(trackId: String): Boolean {
        return try {
            supabaseClient.postgrest["likes"].delete {
                filter { eq("track_id", trackId) }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun recordPlay(trackId: String) {
        try {
            supabaseClient.postgrest["play_history"].insert(mapOf("track_id" to trackId))
        } catch (e: Exception) {
            // Ignore
        }
    }

    suspend fun createPlaylist(name: String): Boolean {
        return try {
            supabaseClient.postgrest["playlists"].insert(mapOf("name" to name))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun createJamSessionHistory(roomId: String, gameMode: String, participantCount: Int): Boolean {
        return try {
            supabaseClient.postgrest["jam_sessions"].insert(mapOf(
                "room_id" to roomId,
                "game_mode" to gameMode,
                "participant_count" to participantCount
            ))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun saveEpisodeProgress(episodeId: String, progressMs: Int): Boolean {
        return try {
            supabaseClient.postgrest["episode_progress"].upsert(mapOf(
                "episode_id" to episodeId,
                "progress_ms" to progressMs
            ))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun savePodcastEpisode(
        showId: String,
        title: String,
        description: String,
        audioUrl: String,
        durationMs: Int,
        publishDate: Any
    ): Boolean {
        return try {
            supabaseClient.postgrest["episodes"].insert(mapOf(
                "show_id" to showId,
                "title" to title,
                "description" to description,
                "audio_url" to audioUrl,
                "duration_ms" to durationMs
            ))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun updateUserPreferences(favoriteArtists: List<String>): Boolean {
        return try {
            supabaseClient.postgrest["user_preferences"].upsert(mapOf(
                "favorite_artists" to favoriteArtists
            ))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun upsertUser(username: String, email: String, displayName: String): Boolean {
        return try {
            supabaseClient.postgrest["users"].upsert(mapOf(
                "username" to username,
                "email" to email,
                "display_name" to displayName
            ))
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun searchTracks(query: String): List<MaveTrack> {
        return try {
            supabaseClient.postgrest["tracks"].select {
                filter { ilike("title", "%$query%") }
            }.decodeList<MaveTrack>()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getEpisodesForShow(showId: String): Flow<List<com.musically.studio.network.MaveEpisode>> = flow {
        try {
            emit(supabaseClient.postgrest["episodes"].select {
                filter { eq("show_id", showId) }
            }.decodeList<com.musically.studio.network.MaveEpisode>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    fun getLatestEpisodes(): Flow<List<com.musically.studio.network.MaveEpisode>> = flow {
        try {
            emit(supabaseClient.postgrest["episodes"].select().decodeList<com.musically.studio.network.MaveEpisode>())
        } catch (e: Exception) {
            emit(emptyList())
        }
    }

    suspend fun searchPodcasts(query: String): List<MavePodcast> {
        return try {
            supabaseClient.postgrest["podcasts"].select {
                filter { ilike("name", "%$query%") }
            }.decodeList<MavePodcast>()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun searchAudiobooks(query: String): List<MaveAudiobook> {
        return try {
            supabaseClient.postgrest["audiobooks"].select {
                filter { ilike("title", "%$query%") }
            }.decodeList<MaveAudiobook>()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
