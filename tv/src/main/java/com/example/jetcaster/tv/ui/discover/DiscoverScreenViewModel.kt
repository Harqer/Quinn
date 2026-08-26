package com.example.jetcaster.tv.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.musically.studio.ui.jetcaster.core.model.CategoryInfo
import com.musically.studio.ui.jetcaster.core.model.PodcastInfo
import com.musically.studio.ui.jetcaster.core.player.EpisodePlayer
import com.musically.studio.ui.jetcaster.core.player.model.PlayerEpisode
import com.example.jetcaster.tv.model.CategoryInfoList
import com.example.jetcaster.tv.model.EpisodeList
import com.example.jetcaster.tv.model.PodcastList
import com.musically.studio.data.repository.DataConnectRepository
import com.musically.studio.network.MaveCategory
import com.musically.studio.network.MavePodcast
import com.musically.studio.network.MaveEpisode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class DiscoverScreenViewModel @Inject constructor(
    private val dataConnectRepository: DataConnectRepository,
    private val episodePlayer: EpisodePlayer,
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow<CategoryInfo?>(null)

    private val categoryListFlow = dataConnectRepository.getCategories()
        .map { categoryList ->
            categoryList.map { category ->
                category.toCategoryInfo()
            }
        }

    private val selectedCategoryFlow = combine(
        categoryListFlow,
        _selectedCategory,
    ) { categoryList, category ->
        category ?: categoryList.firstOrNull()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val podcastInSelectedCategory = selectedCategoryFlow.flatMapLatest {
        dataConnectRepository.getPodcasts()
    }.map { list ->
        list.map { it.toPodcastInfo() }
    }

    private val latestEpisodeFlow = dataConnectRepository.getLatestEpisodes().map { list ->
        list.map { it.toPlayerEpisode() }
    }

    val uiState = combine(
        categoryListFlow,
        selectedCategoryFlow,
        podcastInSelectedCategory,
        latestEpisodeFlow,
    ) { categoryList: List<CategoryInfo>, category: CategoryInfo?, podcastList: List<PodcastInfo>, latestEpisodes: List<PlayerEpisode> ->
        if (category != null) {
            DiscoverScreenUiState.Ready(
                categoryList,
                category,
                podcastList,
                latestEpisodes,
            )
        } else {
            DiscoverScreenUiState.Loading
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DiscoverScreenUiState.Loading,
    )

    fun selectCategory(category: CategoryInfo) {
        _selectedCategory.value = category
    }

    fun play(playerEpisode: PlayerEpisode) {
        episodePlayer.play(playerEpisode)
    }

    private fun MavePodcast.toPodcastInfo() = PodcastInfo(
        uri = id,
        title = name,
        author = publisher,
        imageUrl = imageUrl ?: "",
        description = description ?: "",
    )

    private fun MaveCategory.toCategoryInfo() = CategoryInfo(
        id = id,
        name = name,
    )

    private fun MaveEpisode.toPlayerEpisode() = PlayerEpisode(
        podcastInfo = com.musically.studio.ui.jetcaster.core.model.PodcastInfo(
            uri = show.id,
            title = show.name,
            author = show.publisher,
            imageUrl = show.imageUrl ?: "",
            description = show.description ?: ""
        ),
        episodeInfo = com.musically.studio.ui.jetcaster.core.model.EpisodeInfo(
            uri = id,
            podcastUri = show.id,
            title = title,
            summary = description ?: "",
            published = java.time.OffsetDateTime.now(),
            duration = java.time.Duration.ofMillis(durationMs),
            author = show.publisher,
            mediaUrls = listOfNotNull(audioUrl)
        )
    )
}

sealed interface DiscoverScreenUiState {
    data object Loading : DiscoverScreenUiState
    data class Ready(
        val categoryInfoList: CategoryInfoList,
        val selectedCategory: CategoryInfo,
        val podcastList: PodcastList,
        val latestEpisodeList: EpisodeList,
    ) : DiscoverScreenUiState
}
