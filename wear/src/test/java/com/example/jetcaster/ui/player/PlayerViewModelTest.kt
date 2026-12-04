package com.example.jetcaster.ui.player

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.musically.studio.ui.jetcaster.core.model.EpisodeInfo
import com.musically.studio.ui.jetcaster.core.model.PodcastInfo
import com.musically.studio.ui.jetcaster.core.player.RealEpisodePlayer
import com.musically.studio.ui.jetcaster.core.player.model.PlayerEpisode
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerViewModelTest {
    @Test
    fun `playback speed cycles from one to two seconds and back`() {
        val player = realPlayer()
        val viewModel = PlayerViewModel(player)

        viewModel.onPlaybackSpeedChange()
        assertEquals(Duration.ofMillis(1500), player.playerSpeed)

        viewModel.onPlaybackSpeedChange()
        assertEquals(Duration.ofSeconds(2), player.playerSpeed)

        viewModel.onPlaybackSpeedChange()
        assertEquals(Duration.ofSeconds(1), player.playerSpeed)
    }

    @Test
    fun `next and previous controls move through the real player queue`() {
        val player = realPlayer()
        val first = playerEpisode("first")
        val second = playerEpisode("second")
        player.addToQueue(first)
        player.addToQueue(second)
        val viewModel = PlayerViewModel(player)

        assertEquals(first, player.playerState.value.currentEpisode)

        viewModel.onNext()
        assertEquals(second, player.playerState.value.currentEpisode)

        viewModel.onPrevious()
        assertEquals(first, player.playerState.value.currentEpisode)
    }

    private fun realPlayer(): RealEpisodePlayer {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return RealEpisodePlayer(context)
    }

    private fun playerEpisode(id: String) = PlayerEpisode(
        podcastInfo = PodcastInfo(
            uri = "podcast://production-behavior",
            title = "Production behavior",
        ),
        episodeInfo = EpisodeInfo(
            uri = "episode://$id",
            podcastUri = "podcast://production-behavior",
            title = "Episode $id",
            duration = Duration.ofMinutes(30),
            mediaUrls = listOf("https://example.com/$id.mp3"),
        ),
    )
}
