/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.jetcaster.core.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.jetcaster.core.player.model.PlayerEpisode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import kotlin.reflect.KProperty

class Media3EpisodePlayer(
    context: Context,
    private val mainDispatcher: CoroutineDispatcher
) : EpisodePlayer {

    private val player = ExoPlayer.Builder(context).build()
    
    private val _playerState = MutableStateFlow(EpisodePlayerState())
    private val _currentEpisode = MutableStateFlow<PlayerEpisode?>(null)
    private val queue = MutableStateFlow<List<PlayerEpisode>>(emptyList())
    private val isPlaying = MutableStateFlow(false)
    private val timeElapsed = MutableStateFlow(Duration.ZERO)
    private val _playerSpeed = MutableStateFlow(DefaultPlaybackSpeed)
    private val coroutineScope = CoroutineScope(mainDispatcher)

    private var timerJob: Job? = null

    init {
        coroutineScope.launch {
            // Combine streams here
            combine(
                _currentEpisode,
                queue,
                isPlaying,
                timeElapsed,
                _playerSpeed,
            ) { currentEpisode, queue, isPlaying, timeElapsed, playerSpeed ->
                EpisodePlayerState(
                    currentEpisode = currentEpisode,
                    queue = queue,
                    isPlaying = isPlaying,
                    timeElapsed = timeElapsed,
                    playbackSpeed = playerSpeed,
                )
            }.catch {
                // TODO handle error state
                throw it
            }.collect {
                _playerState.value = it
            }
        }
        
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying.value = playing
                if (playing) {
                    startTimer()
                } else {
                    stopTimer()
                }
            }
            
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    timeElapsed.value = Duration.ZERO
                    if (hasNext()) {
                        next()
                    }
                }
            }
        })
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = coroutineScope.launch {
            while (isActive) {
                timeElapsed.value = Duration.ofMillis(player.currentPosition)
                delay(500)
            }
        }
    }
    
    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    override var playerSpeed: Duration = _playerSpeed.value

    override val playerState: StateFlow<EpisodePlayerState> = _playerState.asStateFlow()

    override var currentEpisode: PlayerEpisode? by _currentEpisode
    
    override fun addToQueue(episode: PlayerEpisode) {
        queue.update {
            it + episode
        }
    }

    override fun removeAllFromQueue() {
        queue.value = emptyList()
    }

    override fun play() {
        if (isPlaying.value) {
            return
        }

        val episode = _currentEpisode.value ?: return
        
        if (player.currentMediaItem?.mediaId != episode.uri) {
            val mediaItem = MediaItem.Builder()
                .setMediaId(episode.uri)
                .setUri(episode.uri)
                .build()
            player.setMediaItem(mediaItem)
            player.prepare()
        }
        
        player.play()
    }

    override fun play(playerEpisode: PlayerEpisode) {
        play(listOf(playerEpisode))
    }

    override fun play(playerEpisodes: List<PlayerEpisode>) {
        if (isPlaying.value) {
            pause()
        }

        // Keep the currently playing episode in the queue
        val playingEpisode = _currentEpisode.value
        var previousList: List<PlayerEpisode> = emptyList()
        queue.update { queue ->
            playerEpisodes.map { episode ->
                if (queue.contains(episode)) {
                    val mutableList = queue.toMutableList()
                    mutableList.remove(episode)
                    previousList = mutableList
                } else {
                    previousList = queue
                }
            }
            if (playingEpisode != null) {
                playerEpisodes + listOf(playingEpisode) + previousList
            } else {
                playerEpisodes + previousList
            }
        }

        next()
    }

    override fun pause() {
        player.pause()
    }

    override fun stop() {
        player.stop()
        timeElapsed.value = Duration.ZERO
    }

    override fun advanceBy(duration: Duration) {
        player.seekTo(player.currentPosition + duration.toMillis())
    }

    override fun rewindBy(duration: Duration) {
        player.seekTo((player.currentPosition - duration.toMillis()).coerceAtLeast(0))
    }

    override fun onSeekingStarted() {
        pause()
    }

    override fun onSeekingFinished(duration: Duration) {
        player.seekTo(duration.toMillis())
        play()
    }

    override fun increaseSpeed(speed: Duration) {
        _playerSpeed.value += speed
        player.setPlaybackSpeed((_playerSpeed.value.toMillis() / 1000f).coerceAtLeast(0.1f))
    }

    override fun decreaseSpeed(speed: Duration) {
        _playerSpeed.value -= speed
        player.setPlaybackSpeed((_playerSpeed.value.toMillis() / 1000f).coerceAtLeast(0.1f))
    }

    override fun next() {
        val q = queue.value
        if (q.isEmpty()) {
            return
        }

        timeElapsed.value = Duration.ZERO
        val nextEpisode = q[0]
        currentEpisode = nextEpisode
        queue.value = q - nextEpisode
        
        val mediaItem = MediaItem.Builder()
            .setMediaId(nextEpisode.uri)
            .setUri(nextEpisode.uri)
            .build()
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
    }

    override fun previous() {
        timeElapsed.value = Duration.ZERO
        player.seekTo(0)
        player.play()
    }

    private fun hasNext(): Boolean {
        return queue.value.isNotEmpty()
    }
}

// Used to enable property delegation
private operator fun <T> MutableStateFlow<T>.setValue(thisObj: Any?, property: KProperty<*>, value: T) {
    this.value = value
}

private operator fun <T> MutableStateFlow<T>.getValue(thisObj: Any?, property: KProperty<*>): T = this.value
