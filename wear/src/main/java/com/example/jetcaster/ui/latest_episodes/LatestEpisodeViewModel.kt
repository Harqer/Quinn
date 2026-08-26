package com.example.jetcaster.ui.latest_episodes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.musically.studio.ui.jetcaster.core.player.EpisodePlayer
import com.musically.studio.ui.jetcaster.core.player.model.PlayerEpisode
import com.musically.studio.data.repository.DataConnectRepository
import com.musically.studio.network.MaveEpisode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.OffsetDateTime
import java.time.Duration

@HiltViewModel
class LatestEpisodeViewModel @Inject constructor(
    private val dataConnectRepository: DataConnectRepository,
    private val episodePlayer: EpisodePlayer,
) : ViewModel() {

    val uiState: StateFlow<LatestEpisodeScreenState> =
        dataConnectRepository.getLatestEpisodes().map { episodes ->
            if (episodes.isNotEmpty()) {
                LatestEpisodeScreenState.Loaded(
                    episodes.map { it.toPlayerEpisode() },
                )
            } else {
                LatestEpisodeScreenState.Empty
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            LatestEpisodeScreenState.Loading,
        )

    fun onPlayEpisodes(episodes: List<PlayerEpisode>) {
        if (episodes.isNotEmpty()) {
            episodePlayer.currentEpisode = episodes[0]
            episodePlayer.play(episodes)
        }
    }

    fun onPlayEpisode(episode: PlayerEpisode) {
        episodePlayer.currentEpisode = episode
        episodePlayer.play()
    }
}

private fun MaveEpisode.toPlayerEpisode() = PlayerEpisode(
    podcastInfo = com.musically.studio.ui.jetcaster.core.model.PodcastInfo(
        uri = show.id,
        title = show.name,
        author = show.publisher,
        imageUrl = show.imageUrl ?: "",
        description = ""
    ),
    episodeInfo = com.musically.studio.ui.jetcaster.core.model.EpisodeInfo(
        uri = id,
        podcastUri = show.id,
        title = title,
        summary = description ?: "",
        published = OffsetDateTime.now(),
        duration = Duration.ofMillis(durationMs),
        author = show.publisher,
        mediaUrls = listOfNotNull(audioUrl)
    )
)

sealed interface LatestEpisodeScreenState {
    data object Loading : LatestEpisodeScreenState
    data class Loaded(val episodeList: List<PlayerEpisode>) : LatestEpisodeScreenState
    data object Empty : LatestEpisodeScreenState
}
