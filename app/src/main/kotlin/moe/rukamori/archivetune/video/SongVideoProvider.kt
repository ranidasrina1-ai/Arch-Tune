/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.video

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.YouTubeClient
import moe.rukamori.archivetune.innertube.models.response.PlayerResponse
import moe.rukamori.archivetune.innertube.pages.NewPipeUtils
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.utils.isLocalMediaId
import timber.log.Timber

/**
 * Resolves the video streams for the exact track that is currently playing.
 *
 * The current song's media id is always used as-is. No YouTube search is performed,
 * so the video can never drift to a different song. When the id points to an
 * art-track (ATV), YouTube simply returns the art-track video, which is the
 * correct visual for that exact audio track.
 */
object SongVideoProvider {
    private const val TAG = "SongVideoProvider"

    private val clients =
        listOf(
            YouTubeClient.VISIONOS,
            YouTubeClient.TVHTML5,
            YouTubeClient.ANDROID_VR_1_65_10,
        )

    suspend fun resolve(metadata: MediaMetadata): List<VideoTrackOption> =
        withContext(Dispatchers.IO) {
            if (metadata.id.isBlank() || metadata.id.isLocalMediaId()) return@withContext emptyList()
            val videoId = metadata.id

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

                    val bestAudioUrl =
                        bestAudioFormat?.let { format ->
                            NewPipeUtils
                                .getStreamUrl(format = format, videoId = videoId, client = client)
                                .getOrNull()
                        }

                    val candidates = mutableListOf<Pair<PlayerResponse.StreamingData.Format, Boolean>>()
                    streamingData.formats.orEmpty().forEach { format ->
                        if (format.height != null && format.mimeType.startsWith("video/")) {
                            candidates += format to true
                        }
                    }
                    if (bestAudioUrl != null) {
                        streamingData.adaptiveFormats.forEach { format ->
                            if (format.height != null && format.mimeType.startsWith("video/")) {
                                candidates += format to false
                            }
                        }
                    }
                    if (candidates.isEmpty()) continue

                    val selectedFormats =
                        candidates
                            .groupBy { it.first.height ?: 0 }
                            .mapNotNull { (_, formats) ->
                                formats.maxByOrNull { it.first.bitrate }
                            }.sortedByDescending { it.first.height ?: 0 }
                            .take(6)

                    val resolved = mutableListOf<VideoTrackOption>()
                    for ((format, isMuxed) in selectedFormats) {
                        val height = format.height ?: continue
                        if (height < 144) continue
                        val url =
                            NewPipeUtils
                                .getStreamUrl(format = format, videoId = videoId, client = client)
                                .getOrNull() ?: continue
                        resolved +=
                            VideoTrackOption(
                                label = "${height}p",
                                height = height,
                                videoUrl = url,
                                audioUrl = if (isMuxed) null else bestAudioUrl,
                                isMuxed = isMuxed,
                            )
                    }

                    if (resolved.isNotEmpty()) {
                        Timber.tag(TAG).d("Resolved ${resolved.size} video streams for $videoId via ${client.clientName}")
                        return@withContext resolved
                            .groupBy { it.height }
                            .mapNotNull { (_, tracks) ->
                                tracks.firstOrNull { !it.isMuxed && it.audioUrl != null }
                                    ?: tracks.firstOrNull()
                            }.sortedByDescending { it.height }
                    }
                } catch (cancellation: kotlinx.coroutines.CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    Timber.tag(TAG).w(error, "Failed to resolve video tracks for $videoId via ${client.clientName}")
                }
            }

            emptyList()
        }
}
