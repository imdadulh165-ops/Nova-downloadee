package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.model.PlayerState
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class NovaAudioPlayer(
    private val context: Context,
    private val resolveStreamUrl: suspend (Song) -> String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var prepareJob: Job? = null

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        val httpFactory = OkHttpDataSource.Factory(okHttp)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) NovaDownloader/1.0")
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .build()
            .also { player ->
                player.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> _state.update { it.copy(isBuffering = true) }
                            Player.STATE_READY -> {
                                _state.update {
                                    it.copy(
                                        isBuffering = false,
                                        durationMs = if (player.duration > 0L) player.duration else it.durationMs,
                                        errorMessage = null
                                    )
                                }
                                startTicker()
                            }
                            Player.STATE_ENDED -> skipNext(autoTriggered = true)
                            Player.STATE_IDLE -> Unit
                        }
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        _state.update { it.copy(isPlaying = playing) }
                        if (playing) startTicker()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Playback error: ${error.errorCodeName}"
                            )
                        }
                    }
                })
                exoPlayer = player
            }
    }

    fun playSong(song: Song, queue: List<Song> = listOf(song)) {
        val safeQueue = if (queue.isEmpty()) listOf(song) else queue
        val idx = safeQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        _state.update {
            it.copy(
                currentSong = song,
                queue = safeQueue,
                queueIndex = idx,
                isBuffering = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = (song.durationSec * 1000L).coerceAtLeast(0L),
                errorMessage = null
            )
        }
        startPlayback(song)
    }

    fun togglePlayPause() {
        val player = exoPlayer
        val current = _state.value.currentSong ?: return
        if (player == null) {
            startPlayback(current)
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val target = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun skipNext(autoTriggered: Boolean = false) {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (autoTriggered && s.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            exoPlayer?.play()
            return
        }
        val nextIndex = when {
            s.shuffle && s.queue.size > 1 -> {
                val choices = s.queue.indices.filter { it != s.queueIndex }
                choices.random()
            }
            s.queueIndex + 1 < s.queue.size -> s.queueIndex + 1
            s.repeatMode == RepeatMode.ALL -> 0
            autoTriggered -> {
                _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                return
            }
            else -> 0
        }
        playSong(s.queue[nextIndex], s.queue)
    }

    fun skipPrevious() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (s.positionMs > 4000L) {
            seekTo(0L)
            return
        }
        val prevIndex = if (s.queueIndex - 1 >= 0) s.queueIndex - 1 else s.queue.lastIndex
        playSong(s.queue[prevIndex], s.queue)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    private fun startPlayback(song: Song) {
        prepareJob?.cancel()
        prepareJob = scope.launch {
            val url = runCatching { resolveStreamUrl(song) }.getOrDefault(song.streamUrl)
            if (url.isBlank()) {
                _state.update {
                    it.copy(isBuffering = false, isPlaying = false, errorMessage = "No stream URL available")
                }
                return@launch
            }
            val player = ensurePlayer()
            player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            player.playWhenReady = true
            player.prepare()
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null && player.isPlaying) {
                    _state.update { it.copy(positionMs = player.currentPosition.coerceAtLeast(0L)) }
                }
                delay(350L)
            }
        }
    }

    fun release() {
        prepareJob?.cancel()
        tickerJob?.cancel()
        tickerJob = null
        exoPlayer?.release()
        exoPlayer = null
    }
}
