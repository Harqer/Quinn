package com.example.jetcaster.core.data.network

import com.example.jetcaster.core.data.database.model.Podcast
import com.example.jetcaster.core.data.database.model.Episode
import com.example.jetcaster.core.data.database.model.Category

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import java.time.OffsetDateTime
import java.time.ZoneOffset

class PodcastsFetcher @Inject constructor(
    private val dataConnectRepository: com.musically.studio.data.repository.DataConnectRepository
) {
    suspend operator fun invoke(): Flow<PodcastRssResponse> = flow {
        try {
            dataConnectRepository.getPodcasts().collect { shows ->
                for (show in shows) {
                    val podcast = Podcast(
                        uri = show.id,
                        title = show.name,
                        author = show.publisher,
                        imageUrl = show.imageUrl,
                        description = show.description ?: ""
                    )

                    // For now, episodes are empty until getEpisodesForShow is implemented in repo
                    val episodes = emptyList<Episode>()
                    val categories = setOf(Category(name = "DataConnect", id = 1))

                    emit(PodcastRssResponse.Success(podcast, episodes, categories))
                }
            }
        } catch (e: Exception) {
            emit(PodcastRssResponse.Error(e))
        }
    }
}

sealed class PodcastRssResponse {
    data class Success(
        val podcast: Podcast,
        val episodes: List<Episode>,
        val categories: Set<Category>
    ) : PodcastRssResponse()
    data class Error(val error: Throwable) : PodcastRssResponse()
}
