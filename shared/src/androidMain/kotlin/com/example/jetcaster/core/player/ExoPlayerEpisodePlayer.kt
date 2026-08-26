/**
 * @AtomicLevel: Organism
 * @SemanticPurpose: Android Component for RealEpisodePlayer.kt
 */

package com.example.jetcaster.core.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.musically.studio.audio.PlaybackService
import com.example.jetcaster.core.player.model.PlayerEpisode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Duration
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExoPlayerEpisodePlayer @Inject constructor(
    @ApplicationContext private val context: Context
) : EpisodePlayer {

    private val _playerState = MutableStateFlow(EpisodePlayerState())
    override val playerState: StateFlow<EpisodePlayerState> = _playerState.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var progressJob: Job? = null

    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    init {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            mediaController = controllerFuture?.get()
            setupController(mediaController)
        }, MoreExecutors.directExecutor())
    }

    private fun setupController(controller: MediaController?) {
        controller?.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _playerState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    startProgressTracker()
                } else {
                    stopProgressTracker()
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    _playerState.update { it.copy(isPlaying = false) }
                    stopProgressTracker()
                    next()
                }
            }
        })
    }

    override var currentEpisode: PlayerEpisode?
        get() = _playerState.value.currentEpisode
        set(value) {
            _playerState.update { it.copy(currentEpisode = value) }
            value?.let { prepareAndPlay(it) }
        }

    override var playerSpeed: Duration
        get() = _playerState.value.playbackSpeed
        set(value) {
            _playerState.update { it.copy(playbackSpeed = value) }
            // To set playback speed in Media3, we use PlaybackParameters
            val speedFloat = value.toMillis().toFloat() / 1000f
            mediaController?.playbackParameters = PlaybackParameters(speedFloat)
        }

    private fun prepareAndPlay(episode: PlayerEpisode) {
        val contentUrl = episode.mediaUrls.firstOrNull() ?: ""
        if (contentUrl.isBlank()) {
            Timber.w("Episode audio contentUrl is blank")
            return
        }

        try {
            mediaController?.let { controller ->
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(contentUrl))
                    .setMediaId(episode.uri)
                    .build()
                controller.setMediaItem(mediaItem)
                controller.prepare()
                controller.play()
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to prepare MediaController for episode ${episode.title}")
        }
    }

    private fun startProgressTracker() {
        stopProgressTracker()
        progressJob = scope.launch {
            while (isActive) {
                mediaController?.let { controller ->
                    if (controller.isPlaying) {
                        val currentMs = controller.currentPosition
                        _playerState.update { it.copy(timeElapsed = Duration.ofMillis(currentMs)) }
                    }
                }
                delay(500)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    override fun addToQueue(episode: PlayerEpisode) {
        val currentQueue = _playerState.value.queue.toMutableList()
        if (!currentQueue.contains(episode)) {
            currentQueue.add(episode)
            _playerState.update { it.copy(queue = currentQueue) }
        }
        if (_playerState.value.currentEpisode == null) {
            currentEpisode = episode
        }
    }

    override fun removeAllFromQueue() {
        _playerState.update { it.copy(queue = emptyList()) }
        mediaController?.clearMediaItems()
    }

    override fun play() {
        mediaController?.let { controller ->
            if (!controller.isPlaying) {
                controller.play()
            }
        } ?: run {
            _playerState.value.currentEpisode?.let { prepareAndPlay(it) }
        }
    }

    override fun play(playerEpisode: PlayerEpisode) {
        currentEpisode = playerEpisode
    }

    override fun play(playerEpisodes: List<PlayerEpisode>) {
        if (playerEpisodes.isNotEmpty()) {
            _playerState.update { it.copy(queue = playerEpisodes) }
            currentEpisode = playerEpisodes.first()
        }
    }

    override fun pause() {
        mediaController?.let { controller ->
            if (controller.isPlaying) {
                controller.pause()
            }
        }
    }

    override fun stop() {
        stopProgressTracker()
        mediaController?.stop()
        _playerState.update { it.copy(isPlaying = false) }
    }

    override fun next() {
        val queue = _playerState.value.queue
        val current = _playerState.value.currentEpisode
        if (queue.isNotEmpty() && current != null) {
            val index = queue.indexOf(current)
            if (index != -1 && index + 1 < queue.size) {
                currentEpisode = queue[index + 1]
            }
        }
    }

    override fun previous() {
        mediaController?.let { controller ->
            if (controller.currentPosition > 3000) {
                controller.seekTo(0)
                _playerState.update { state -> state.copy(timeElapsed = Duration.ZERO) }
                return
            }
        }
        val queue = _playerState.value.queue
        val current = _playerState.value.currentEpisode
        if (queue.isNotEmpty() && current != null) {
            val index = queue.indexOf(current)
            if (index > 0) {
                currentEpisode = queue[index - 1]
            }
        }
    }

    override fun advanceBy(duration: Duration) {
        mediaController?.let { controller ->
            val target = controller.currentPosition + duration.toMillis()
            controller.seekTo(target.coerceAtMost(controller.duration))
            _playerState.update { it.copy(timeElapsed = Duration.ofMillis(controller.currentPosition)) }
        }
    }

    override fun rewindBy(duration: Duration) {
        mediaController?.let { controller ->
            val target = controller.currentPosition - duration.toMillis()
            controller.seekTo(target.coerceAtLeast(0))
            _playerState.update { it.copy(timeElapsed = Duration.ofMillis(controller.currentPosition)) }
        }
    }

    override fun onSeekingStarted() {
        pause()
    }

    override fun onSeekingFinished(duration: Duration) {
        mediaController?.let { controller ->
            controller.seekTo(duration.toMillis())
            _playerState.update { it.copy(timeElapsed = duration) }
            play()
        }
    }

    override fun increaseSpeed(speed: Duration) {
        val current = _playerState.value.playbackSpeed
        val next = current.plus(speed)
        playerSpeed = next
    }

    override fun decreaseSpeed(speed: Duration) {
        val current = _playerState.value.playbackSpeed
        val next = current.minus(speed)
        if (!next.isNegative && !next.isZero) {
            playerSpeed = next
        }
    }
}
