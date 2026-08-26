/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for MainViewModel+Catalog.kt
 */

package com.musically.studio.ui

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.musically.studio.network.MaveTrack
import com.musically.studio.network.MaveAlbum
import com.musically.studio.network.MaveArtist
import com.musically.studio.network.MaveImage

import kotlinx.coroutines.flow.combine

fun MainViewModel.searchCatalog(query: String) {
    if (query.isBlank()) {
        _searchResults.value = emptyList()
        return
    }
    viewModelScope.launch {
        _isLoading.value = true
        try {
            val tracks = dataConnectRepository.searchTracks(query)
            val podcasts = dataConnectRepository.searchPodcasts(query)
            val audiobooks = dataConnectRepository.searchAudiobooks(query)

            val mappedPodcasts = podcasts.map { item ->
                MaveTrack(
                    id = item.id,
                    name = item.name,
                    album = MaveAlbum(
                        id = item.id,
                        name = "Podcast",
                        artists = listOf(MaveArtist(id = "publisher", name = item.publisher)),
                        images = listOf(MaveImage(url = item.imageUrl ?: ""))
                    ),
                    artists = listOf(MaveArtist(id = "publisher", name = item.publisher)),
                    audioUrl = ""
                )
            }
            val mappedAudiobooks = audiobooks.map { item ->
                MaveTrack(
                    id = item.id,
                    name = item.title,
                    album = MaveAlbum(
                        id = item.id,
                        name = "Audiobook",
                        artists = listOf(MaveArtist(id = "author", name = item.author)),
                        images = listOf(MaveImage(url = item.imageUrl ?: ""))
                    ),
                    artists = listOf(MaveArtist(id = "author", name = item.author)),
                    audioUrl = item.audioUrl
                )
            }
            _searchResults.value = tracks + mappedPodcasts + mappedAudiobooks
        } catch (e: Exception) {
            _searchResults.value = emptyList()
        } finally {
            _isLoading.value = false
        }
    }
}

fun MainViewModel.exploreCatalog() {
    fetchCatalog()
}
