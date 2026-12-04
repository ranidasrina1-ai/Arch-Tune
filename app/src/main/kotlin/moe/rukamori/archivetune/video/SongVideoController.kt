/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.video

import android.content.Context
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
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
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.playback.ChunkedDataSource
import moe.rukamori.archivetune.playback.PlayerConnection
import moe.rukamori.archivetune.playback.stream.PlaybackHttpClient
import moe.rukamori.archivetune.utils.StreamClientUtils
import moe.rukamori.archivetune.utils.isLocalMediaId
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.TimeUnit

data class SongVideoState(
    val isActive: Boolean = false,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isReady: Boolean = false,
    val position: Long = 0L,
    val duration: Long = 0L,
    val tracks: List<VideoTrackOption> = emptyList(),
    val selectedTrack: VideoTrackOption? = null,
    val videoId: String? = null,
    val error: String? = null,
)

@Singleton
class SongVideoController
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        private val baseHttpClient =
            OkHttpClient
                .Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request()
                    val host = request.url.host
                    val isYouTubeMediaHost =
                        host.endsWith("googlevideo.com") ||
                            host.endsWith("googleusercontent.com") ||
                            host.endsWith("youtube.com") ||
                            host.endsWith("youtube-nocookie.com")
                    if (!isYouTubeMediaHost) return@addInterceptor chain.proceed(request)

                    val profile = StreamClientUtils.resolveRequestProfile(request.url)
                    val builder = request.newBuilder()
                    if (request.header("User-Agent") == null) {
                        builder.header("User-Agent", profile.userAgent)
                    }
                    if (request.header("Origin") == null && profile.origin != null) {
                        builder.header("Origin", profile.origin)
                    }
                    if (request.header("Referer") == null && profile.referer != null) {
                        builder.header("Referer", profile.referer)
                    }
                    chain.proceed(builder.build())
                }.build()

        private val playbackHttpClient = PlaybackHttpClient(context, baseHttpClient)
        private val httpDataSourceFactory = OkHttpDataSource.Factory(playbackHttpClient)
        private val chunkedDataSourceFactory =
            DataSource.Factory {
                ChunkedDataSource(httpDataSourceFactory.createDataSource(), 1024 * 1024L)
            }
        private val upstreamDataSourceFactory = DefaultDataSource.Factory(context, chunkedDataSourceFactory)
        private val mediaSourceFactory = DefaultMediaSourceFactory(upstreamDataSourceFactory)

        private var mainConnection: PlayerConnection? = null
        private var mainWasPlaying = false
        private var mainPausedForVideo = false
        private var resolveJob: Job? = null
        private var tickerJob: Job? = null
        private var currentTrackId: String? = null

        private val _state = MutableStateFlow(SongVideoState())
        val state: StateFlow<SongVideoState> = _state.asStateFlow()

        private val _isVideoMode = MutableStateFlow(false)
        val isVideoMode: StateFlow<Boolean> = _isVideoMode.asStateFlow()

        private val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    _state.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            isReady = it.isReady || playbackState == Player.STATE_READY,
                        )
                    }
                    if (playbackState == Player.STATE_READY) {
                        pauseMainForVideo()
                    }
                }

                override fun onRenderedFirstFrame() {
                    _state.update { it.copy(isReady = true) }
                    pauseMainForVideo()
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Timber.tag("SongVideoController").w(error, "Video playback failed")
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Video playback failed",
                        )
                    }
                }
            }

        val player: ExoPlayer by lazy(LazyThreadSafetyMode.NONE) {
            ExoPlayer
                .Builder(context)
                .setLooper(Looper.getMainLooper())
                .setMediaSourceFactory(mediaSourceFactory)
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_OFF
                    playWhenReady = false
                    addListener(listener)
                }
        }

        fun startVideo(
            metadata: MediaMetadata,
            connection: PlayerConnection,
        ) {
            _isVideoMode.value = true
            enter(metadata, connection)
        }

        fun stopVideo() {
            if (!_isVideoMode.value && !_state.value.isActive) return
            _isVideoMode.value = false
            exit()
        }

        fun enter(
            metadata: MediaMetadata,
            connection: PlayerConnection,
        ) {
            if (metadata.id.isBlank() || metadata.id.isLocalMediaId()) {
                _state.value =
                    SongVideoState(
                        isActive = true,
                        error = "Video is not available for local tracks",
                        videoId = metadata.id,
                    )
                return
            }

            if (_state.value.isActive && currentTrackId == metadata.id) {
                mainConnection = connection
                return
            }

            val wasActive = _state.value.isActive
            resolveJob?.cancel()
            tickerJob?.cancel()
            player.stop()
            player.clearMediaItems()

            mainConnection = connection
            currentTrackId = metadata.id
            if (!wasActive) {
                mainWasPlaying = connection.player.isPlaying
                mainPausedForVideo = false
            }
            if (connection.player.isPlaying) {
                connection.player.pause()
                mainPausedForVideo = true
            }

            _state.value =
                SongVideoState(
                    isActive = true,
                    isLoading = true,
                    videoId = metadata.id,
                )
            startTicker()

            resolveJob =
                scope.launch {
                    val resolution = SongVideoProvider.resolve(metadata)
                    val tracks = resolution.tracks
                    if (tracks.isEmpty()) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = "Video not found for this track",
                            )
                        }
                        return@launch
                    }
                    val defaultTrack =
                        tracks.firstOrNull { it.height == 1080 }
                            ?: tracks.firstOrNull { it.height == 720 }
                            ?: tracks.first()
                    _state.update {
                        it.copy(
                            videoId = resolution.videoId,
                            tracks = tracks,
                            selectedTrack = defaultTrack,
                            isLoading = false,
                            error = null,
                        )
                    }
                    prepare(defaultTrack, connection.player.currentPosition)
                }
        }

        fun selectTrack(track: VideoTrackOption) {
            val position = player.currentPosition.coerceAtLeast(0L)
            _state.update { it.copy(selectedTrack = track, error = null) }
            prepare(track, position)
        }

        fun togglePlay() {
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        }

        fun seekTo(position: Long) {
            player.seekTo(position.coerceAtLeast(0L))
            _state.update { it.copy(position = position.coerceAtLeast(0L)) }
        }

        fun clearError() {
            _state.update { it.copy(error = null) }
        }

        fun exit() {
            _isVideoMode.value = false
            val position = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.isPlaying || _state.value.isPlaying
            resolveJob?.cancel()
            tickerJob?.cancel()
            player.stop()
            player.clearMediaItems()

            mainConnection?.let { connection ->
                if (position > 0L) {
                    connection.player.seekTo(position)
                }
                if (wasPlaying || mainWasPlaying) {
                    connection.player.play()
                }
            }

            mainConnection = null
            currentTrackId = null
            mainWasPlaying = false
            mainPausedForVideo = false
            _state.value = SongVideoState()
        }

        private fun prepare(
            track: VideoTrackOption,
            startPosition: Long,
        ) {
            try {
                player.setMediaSource(buildMediaSource(track))
                player.prepare()
                if (startPosition > 0L) {
                    player.seekTo(startPosition)
                }
                player.playWhenReady = true
            } catch (error: Exception) {
                Timber.tag("SongVideoController").w(error, "Failed to prepare video")
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = error.message ?: "Could not start video",
                    )
                }
            }
        }

        private fun pauseMainForVideo() {
            if (mainPausedForVideo) return
            val connection = mainConnection ?: return
            if (connection.player.isPlaying) {
                connection.player.pause()
                mainPausedForVideo = true
            }
        }

        private fun startTicker() {
            tickerJob =
                scope.launch {
                    while (isActive) {
                        val duration =
                            player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                        _state.update {
                            it.copy(
                                position = player.currentPosition.coerceAtLeast(0L),
                                duration = duration,
                            )
                        }
                        delay(250L)
                    }
                }
        }

        private fun buildMediaSource(track: VideoTrackOption): MediaSource {
            val videoItem =
                MediaItem
                    .Builder()
                    .setUri(track.videoUrl)
                    .setMimeType(videoMimeType(track.videoUrl))
                    .build()
            val videoSource = mediaSourceFactory.createMediaSource(videoItem)

            val audioUrl = track.audioUrl
            if (audioUrl.isNullOrBlank()) return videoSource

            val audioItem =
                MediaItem
                    .Builder()
                    .setUri(audioUrl)
                    .setMimeType(audioMimeType(audioUrl))
                    .build()
            val audioSource = mediaSourceFactory.createMediaSource(audioItem)
            return MergingMediaSource(videoSource, audioSource)
        }

        private fun videoMimeType(url: String): String =
            when {
                url.contains(".m3u8", ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
                url.contains("webm", ignoreCase = true) -> MimeTypes.VIDEO_WEBM
                else -> MimeTypes.VIDEO_MP4
            }

        private fun audioMimeType(url: String): String =
            when {
                url.contains("webm", ignoreCase = true) ||
                    url.contains("opus", ignoreCase = true) -> MimeTypes.AUDIO_OPUS
                else -> MimeTypes.AUDIO_AAC
            }
    }
