package com.musically.studio.data.repository

import com.apollographql.apollo.ApolloClient
import com.musically.studio.domain.models.Album
import com.musically.studio.domain.models.Artist
import com.musically.studio.domain.models.Playlist
import com.musically.studio.domain.models.Track
import com.musically.studio.domain.repository.MusicRepository
import com.musically.studio.data.graphql.GetDiscoverFeedQuery
import com.musically.studio.data.graphql.GetLibraryPlaylistsQuery
import com.musically.studio.data.graphql.GetRecentTracksQuery
import com.musically.studio.data.graphql.SearchTracksQuery
import com.musically.studio.data.graphql.GetHomeFeedQuery
import com.musically.studio.domain.repository.HomeFeedData

class SupabaseMusicRepository(private val apolloClient: ApolloClient) : MusicRepository {
    override suspend fun getHomeFeed(): HomeFeedData {
        val response = apolloClient.query(GetHomeFeedQuery()).execute()
        
        val discoverFeed = response.data?.trackCollection?.edges?.mapNotNull { edge ->
            edge.node?.let { node ->
                Track(
                    id = node.id.toString(),
                    title = node.title ?: "",
                    artist = Artist(id = node.album?.id?.toString() ?: "", name = node.album?.title ?: "Unknown"), // Fallback: artist not in current query
                    album = node.album?.let { Album(id = it.id.toString(), title = it.title ?: "", artist = Artist(id = "", name = "Unknown"), coverUrl = "", year = 0) },
                    durationMs = node.durationMs?.toLong() ?: 0L,
                    streamUrl = node.audioUrl ?: "",
                    coverUrl = node.coverUrl ?: ""
                )
            }
        } ?: emptyList()

        val recentTracks = response.data?.playHistoryCollection?.edges?.mapNotNull { edge ->
            edge.node?.track?.let { node ->
                Track(
                    id = node.id.toString(),
                    title = node.title ?: "",
                    artist = Artist(id = node.album?.id?.toString() ?: "", name = node.album?.title ?: "Unknown"),
                    album = node.album?.let { Album(id = it.id.toString(), title = it.title ?: "", artist = Artist(id = "", name = "Unknown"), coverUrl = "", year = 0) },
                    durationMs = node.durationMs?.toLong() ?: 0L,
                    streamUrl = node.audioUrl ?: "",
                    coverUrl = node.coverUrl ?: ""
                )
            }
        } ?: emptyList()

        val libraryPlaylists = response.data?.playlistCollection?.edges?.mapNotNull { edge ->
            edge.node?.let { node ->
                Playlist(
                    id = node.id.toString(),
                    title = node.name ?: "",
                    creator = "",
                    coverUrl = node.coverUrl ?: "",
                    tracks = emptyList() // NOTE: Track list not fetched here — loaded on demand
                )
            }
        } ?: emptyList()

        return HomeFeedData(discoverFeed, recentTracks, libraryPlaylists)
    }

    override suspend fun getDiscoverFeed(): List<Track> {
        val response = apolloClient.query(GetDiscoverFeedQuery()).execute()
        return response.data?.trackCollection?.edges?.mapNotNull { edge ->
            edge.node?.let { node ->
                Track(
                    id = node.id.toString(),
                    title = node.title ?: "",
                    artist = Artist(id = node.album?.id?.toString() ?: "", name = node.album?.title ?: "Unknown"),
                    album = node.album?.let { Album(id = it.id.toString(), title = it.title ?: "", artist = Artist(id = "", name = "Unknown"), coverUrl = "", year = 0) },
                    durationMs = node.durationMs?.toLong() ?: 0L,
                    streamUrl = node.audioUrl ?: "",
                    coverUrl = node.coverUrl ?: ""
                )
            }
        } ?: emptyList()
    }

    override suspend fun getRecentTracks(): List<Track> {
        val response = apolloClient.query(GetRecentTracksQuery()).execute()
        return response.data?.playHistoryCollection?.edges?.mapNotNull { edge ->
            edge.node?.track?.let { node ->
                Track(
                    id = node.id.toString(),
                    title = node.title ?: "",
                    artist = Artist(id = node.album?.id?.toString() ?: "", name = node.album?.title ?: "Unknown"),
                    album = node.album?.let { Album(id = it.id.toString(), title = it.title ?: "", artist = Artist(id = "", name = "Unknown"), coverUrl = "", year = 0) },
                    durationMs = node.durationMs?.toLong() ?: 0L,
                    streamUrl = node.audioUrl ?: "",
                    coverUrl = node.coverUrl ?: ""
                )
            }
        } ?: emptyList()
    }

    override suspend fun getLibraryPlaylists(): List<Playlist> {
        val response = apolloClient.query(GetLibraryPlaylistsQuery()).execute()
        return response.data?.playlistCollection?.edges?.mapNotNull { edge ->
            edge.node?.let { node ->
                Playlist(
                    id = node.id.toString(),
                    title = node.name ?: "",
                    creator = "", // not available in the current graphql query
                    coverUrl = node.coverUrl ?: "",
                    tracks = emptyList() // Not fetched in this query
                )
            }
        } ?: emptyList()
    }

    override suspend fun search(query: String): List<Track> {
        val response = apolloClient.query(SearchTracksQuery("%$query%")).execute()
        return response.data?.trackCollection?.edges?.mapNotNull { edge ->
            edge.node?.let { node ->
                Track(
                    id = node.id.toString(),
                    title = node.title ?: "",
                    artist = Artist(id = node.album?.id?.toString() ?: "", name = node.album?.title ?: "Unknown"),
                    album = node.album?.let { Album(id = it.id.toString(), title = it.title ?: "", artist = Artist(id = "", name = "Unknown"), coverUrl = "", year = 0) },
                    durationMs = node.durationMs?.toLong() ?: 0L,
                    streamUrl = node.audioUrl ?: "",
                    coverUrl = node.coverUrl ?: ""
                )
            }
        } ?: emptyList()
    }
}
