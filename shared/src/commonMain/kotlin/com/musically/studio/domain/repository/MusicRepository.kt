package com.musically.studio.domain.repository

import com.musically.studio.domain.models.Album
import com.musically.studio.domain.models.Playlist
import com.musically.studio.domain.models.Track

data class HomeFeedData(
    val discoverFeed: List<Track>,
    val recentTracks: List<Track>,
    val libraryPlaylists: List<Playlist>
)

interface MusicRepository {
    suspend fun getHomeFeed(): HomeFeedData
    suspend fun getDiscoverFeed(): List<Track>
    suspend fun getRecentTracks(): List<Track>
    suspend fun getLibraryPlaylists(): List<Playlist>
    suspend fun search(query: String): List<Track>
}
