/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import moe.rukamori.archivetune.R
import kotlinx.coroutines.delay
import moe.rukamori.archivetune.video.SongVideoController
import moe.rukamori.archivetune.video.SongVideoState
import java.util.Locale

@Composable
fun InlineVideoContent(
    state: SongVideoState,
    controller: SongVideoController,
    onSwitchToSong: () -> Unit,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var qualityMenuExpanded by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(state.isPlaying, controlsVisible) {
        if (state.isPlaying && controlsVisible) {
            delay(2000)
            controlsVisible = false
        }
    }
    val showControls = !state.isPlaying || controlsVisible

    val duration = state.duration.coerceAtLeast(0L)
    val displayedPosition =
        if (isScrubbing) {
            scrubPosition.toLong()
        } else {
            state.position.coerceIn(0L, duration.coerceAtLeast(0L))
        }

    Box(
        modifier =
            modifier
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (state.isPlaying) controlsVisible = !controlsVisible
                }
                .padding(top = 64.dp, bottom = 92.dp),
    ) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    player = controller.player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    keepScreenOn = true
                }
            },
            update = { view -> view.player = controller.player },
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (state.isPlaying) controlsVisible = !controlsVisible
                    },
        )

        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        state.error?.let { error ->
            Column(
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = error,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onSwitchToSong) { Text("Switch to Song") }
                    TextButton(onClick = onFullscreen) { Text("Fullscreen") }
                }
            }
        }

        if (state.error == null && showControls) {
            Row(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    TextButton(onClick = { qualityMenuExpanded = true }) {
                        Text(
                            text = state.selectedTrack?.label ?: "Auto",
                            color = Color.White,
                        )
                    }
                    DropdownMenu(
                        expanded = qualityMenuExpanded,
                        onDismissRequest = { qualityMenuExpanded = false },
                    ) {
                        state.tracks.forEach { track ->
                            DropdownMenuItem(
                                text = { Text(track.label) },
                                onClick = {
                                    qualityMenuExpanded = false
                                    controller.selectTrack(track)
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = onFullscreen) {
                    Icon(
                        painter = painterResource(R.drawable.fullscreen),
                        contentDescription = "Fullscreen",
                        tint = Color.White,
                    )
                }
            }

            IconButton(
                onClick = {
                    controller.togglePlay()
                    controlsVisible = false
                },
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .background(Color.Black.copy(alpha = 0.42f), CircleShape),
            ) {
                Icon(
                    painter =
                        painterResource(
                            if (state.isPlaying) R.drawable.pause else R.drawable.play,
                        ),
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.42f),
                shape = RoundedCornerShape(24.dp),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Slider(
                        value =
                            if (duration > 0L) {
                                (displayedPosition.toFloat() / duration).coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                        enabled = duration > 0L,
                        onValueChange = { value ->
                            isScrubbing = true
                            scrubPosition = value * duration
                        },
                        onValueChangeFinished = {
                            controller.seekTo(scrubPosition.toLong())
                            isScrubbing = false
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatTime(displayedPosition),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            text = formatTime(duration),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

    }
}

private fun formatTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
