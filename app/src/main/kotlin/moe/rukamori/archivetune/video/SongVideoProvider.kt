/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.video

import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.innertube.NewPipeUtils
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.SongItem
import moe.rukamori.archivetune.innertube.models.YouTubeClient
import moe.rukamori.archivetune.innertube.models.response.PlayerResponse
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.utils.isLocalMediaId
import timber.log.Timber

data class SongVideoResolution(
    val videoId: String,
    val tracks: List<VideoTrackOption>,
)

/**
 * Resolves a real YouTube video for the current track.
 *
 * Art tracks (ATV) are rejected, because their "video" is only the static cover
 * artwork. When the current media id is an art track we search YouTube for the
 * matching music video, verify the title/artist/duration, and use the first
 * verified result. If nothing matches, an empty result is returned so the UI can
 * show "Video not found".
 */
object SongVideoProvider {
    private const val TAG = "SongVideoProvider"
    private const val CACHE_TTL_MS = 30 * 60 * 1000L
    private const val ATV_TYPE = "MUSIC_VIDEO_TYPE_ATV"

    private val clients =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.TVHTML5,
            YouTubeClient.ANDROID_VR_1_65_10,
        )

    private val cache = ConcurrentHashMap<String, CachedResolution>()

    private data class CachedResolution(
        val resolution: SongVideoResolution,
        val createdAt: Long,
    )

    private data class ResolvedStreams(
        val videoId: String,
        val tracks: List<VideoTrackOption>,
        val musicVideoType: String?,
    ) {
        val isArtTrack: Boolean
            get() = musicVideoType == ATV_TYPE
    }

    private data class ScoredCandidate(
        val item: SongItem,
        val score: Int,
    )

    suspend fun resolve(metadata: MediaMetadata): SongVideoResolution =
        withContext(Dispatchers.IO) {
            if (metadata.id.isBlank() || metadata.id.isLocalMediaId()) {
                return@withContext SongVideoResolution(metadata.id, emptyList())
            }

            val now = System.currentTimeMillis()
            cache[metadata.id]
                ?.takeIf { now - it.createdAt < CACHE_TTL_MS }
                ?.let { return@withContext it.resolution }

            val resolution =
                if (metadata.isMusicVideo) {
                    resolveMusicVideo(metadata)
                } else {
                    resolveBySearch(metadata)
                        ?: resolveStreams(metadata.id)
                            ?.takeIf { !it.isArtTrack }
                            ?.toResolution()
                } ?: SongVideoResolution(metadata.id, emptyList())

            if (resolution.tracks.isNotEmpty()) {
                cache[metadata.id] = CachedResolution(resolution, now)
            }
            resolution
        }

    private suspend fun resolveMusicVideo(metadata: MediaMetadata): SongVideoResolution? =
        coroutineScope {
            val search = async { resolveBySearch(metadata) }
            val exact =
                resolveStreams(metadata.id)
                    ?.takeIf { !it.isArtTrack }
                    ?.toResolution()

            if (exact != null) {
                search.cancel()
                exact
            } else {
                search.await()
            }
        }

    private suspend fun resolveBySearch(metadata: MediaMetadata): SongVideoResolution? {
        val query = buildQuery(metadata)
        if (query.isBlank()) return null

        val results =
            YouTube
                .search(
                    query = query,
                    filter = YouTube.SearchFilter.FILTER_VIDEO,
                    useAccountContext = false,
                ).getOrNull()
                ?: return null

        val candidates =
            results.items
                .asSequence()
                .filterIsInstance<SongItem>()
                .mapNotNull { item ->
                    scoreCandidate(metadata, item)?.let { ScoredCandidate(item, it) }
                }.sortedByDescending { it.score }
                .take(4)
                .toList()

        for (candidate in candidates) {
            val streams = resolveStreams(candidate.item.id) ?: continue
            if (streams.isArtTrack) continue
            if (streams.tracks.isEmpty()) continue
            return streams.toResolution()
        }
        return null
    }

    private fun buildQuery(metadata: MediaMetadata): String =
        buildString {
            append(metadata.title)
            metadata.artists
                .asSequence()
                .map { it.name.trim() }
                .filter { it.isNotBlank() }
                .take(2)
                .forEach { artist ->
                    append(' ')
                    append(artist)
                }
        }.trim()

    private fun scoreCandidate(
        metadata: MediaMetadata,
        item: SongItem,
    ): Int? {
        val targetTitle = metadata.title.normalizeTitle()
        val candidateTitle = item.title.normalizeTitle()
        if (targetTitle.isBlank() || candidateTitle.isBlank()) return null

        val titleScore =
            when {
                candidateTitle == targetTitle -> 80
                candidateTitle.contains(targetTitle) -> 65
                targetTitle.contains(candidateTitle) && candidateTitle.length > 3 -> 55
                else -> return null
            }

        val targetArtists =
            metadata.artists
                .map { it.name.normalizeForMatch() }
                .filter { it.length >= 2 }
        val candidateText =
            buildList {
                addAll(item.artists.map { it.name })
                add(item.title)
            }.joinToString(" ").normalizeForMatch()

        val artistScore =
            if (targetArtists.isEmpty()) {
                20
            } else {
                val matched = targetArtists.count { candidateText.contains(it) }
                if (matched == 0) return null
                20 + (matched * 10).coerceAtMost(30)
            }

        val candidateDuration = item.duration
        val durationScore =
            if (candidateDuration != null && candidateDuration > 0 && metadata.duration > 0) {
                val diff = abs(candidateDuration - metadata.duration)
                val tolerance = max(25, metadata.duration / 5)
                if (diff > tolerance) return null
                (30 - (diff * 30 / tolerance)).coerceAtLeast(0)
            } else {
                0
            }

        return titleScore + artistScore + durationScore
    }

    private suspend fun resolveStreams(videoId: String): ResolvedStreams? {
        for (client in clients) {
            try {
                val response =
                    YouTube
                        .player(videoId = videoId, client = client)
                        .getOrNull() ?: continue
                val streamingData = response.streamingData ?: continue

                val bestAudioFormat =
                    streamingData.adaptiveFormats
                        .filter { it.isAudio && (it.url != null || it.signatureCipher != null || it.cipher != null) }
                        .maxByOrNull { it.bitrate }

                val candidates = mutableListOf<Pair<PlayerResponse.StreamingData.Format, Boolean>>()
                streamingData.formats.orEmpty().forEach { format ->
                    if (format.height != null && format.mimeType.startsWith("video/")) {
                        candidates += format to true
                    }
                }
                streamingData.adaptiveFormats.forEach { format ->
                    if (format.height != null && format.mimeType.startsWith("video/")) {
                        candidates += format to false
                    }
                }
                if (candidates.isEmpty()) continue

                val selectedFormats =
                    candidates
                        .groupBy { it.first.height ?: 0 }
                        .mapNotNull { (_, formats) -> formats.maxByOrNull { it.first.bitrate } }
                        .sortedByDescending { it.first.height ?: 0 }
                        .take(4)

                val (rawTracks, audioUrl) =
                    coroutineScope {
                        val audioDeferred =
                            bestAudioFormat
                                ?.takeIf { selectedFormats.any { (_, isMuxed) -> !isMuxed } }
                                ?.let { format ->
                                    async {
                                        NewPipeUtils
                                            .getStreamUrl(format = format, videoId = videoId, client = client)
                                            .getOrNull()
                                    }
                                }
                        val videoTracks =
                            selectedFormats
                                .map { (format, isMuxed) ->
                                    async {
                                        val height = format.height ?: return@async null
                                        if (height < 144) return@async null
                                        val url =
                                            NewPipeUtils
                                                .getStreamUrl(
                                                    format = format,
                                                    videoId = videoId,
                                                    client = client,
                                                ).getOrNull() ?: return@async null
                                        VideoTrackOption(
                                            label = "${height}p",
                                            height = height,
                                            videoUrl = url,
                                            audioUrl = null,
                                            isMuxed = isMuxed,
                                        )
                                    }
                                }.awaitAll()
                                .filterNotNull()
                        videoTracks to audioDeferred?.await()
                    }

                val tracks =
                    rawTracks.mapNotNull { track ->
                        if (track.isMuxed) {
                            track
                        } else {
                            audioUrl?.let { track.copy(audioUrl = it) }
                        }
                    }

                if (tracks.isNotEmpty()) {
                    Timber.tag(TAG).d("Resolved ${tracks.size} video streams for $videoId via ${client.clientName}")
                    return ResolvedStreams(
                        videoId = videoId,
                        tracks =
                            tracks
                                .groupBy { it.height }
                                .mapNotNull { (_, options) ->
                                    options.firstOrNull { !it.isMuxed && it.audioUrl != null } ?: options.firstOrNull()
                                }.sortedByDescending { it.height },
                        musicVideoType = response.videoDetails?.musicVideoType,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.tag(TAG).w(error, "Failed to resolve video tracks for $videoId via ${client.clientName}")
            }
        }
        return null
    }

    private fun ResolvedStreams.toResolution(): SongVideoResolution = SongVideoResolution(videoId, tracks)
}

private val bracketRegex = Regex("\\(([^)]*)\\)|\\[([^]]*)\\]")
private val noiseWords =
    Regex(
        "\\b(official|video|music|lyric|lyrics|audio|visualizer|visualiser|mv|m/v|hd|hq|4k|8k|" +
            "remastered|remaster|explicit|clean|topic|feat|ft|featuring)\\b",
    )

private fun String.normalizeTitle(): String {
    val withoutNoiseBrackets =
        bracketRegex.replace(this) { match ->
            if (noiseWords.containsMatchIn(match.value.lowercase(Locale.ROOT))) " " else match.value
        }
    return withoutNoiseBrackets.normalizeForMatch()
}

private fun String.normalizeForMatch(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFKD)
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
