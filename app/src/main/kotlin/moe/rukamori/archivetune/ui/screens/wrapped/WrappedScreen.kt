/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.screens.wrapped

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.LocalPlayerConnection
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.db.entities.Album
import moe.rukamori.archivetune.db.entities.Artist
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.extensions.toMediaItem
import moe.rukamori.archivetune.playback.queues.ListQueue
import moe.rukamori.archivetune.viewmodels.ArchiveWrappedViewModel
import moe.rukamori.archivetune.wrapped.WrappedData
import moe.rukamori.archivetune.wrapped.WrappedShareHelper
import moe.rukamori.archivetune.wrapped.WrappedTimeRange
import moe.rukamori.archivetune.wrapped.WrappedUiState
import java.util.Locale
import kotlin.math.absoluteValue

private const val SLIDE_COUNT = 9
private const val SLIDE_DURATION_MS = 7000L

@Composable
fun WrappedScreen(navController: NavController) {
    val viewModel: ArchiveWrappedViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val isPlaylistSaving by viewModel.isPlaylistSaving.collectAsStateWithLifecycle()
    val playlistSaved by viewModel.playlistSaved.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current

    val background = MaterialTheme.colorScheme.surface
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

    BackHandler { navController.popBackStack() }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = 0.34f),
                            background,
                            tertiary.copy(alpha = 0.24f),
                        ),
                    ),
                ),
    ) {
        when (val state = uiState) {
            WrappedUiState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = primary,
                )
            }

            is WrappedUiState.InsufficientData -> {
                InsufficientWrappedData(
                    songsPlayed = state.songsPlayed,
                    minSongsRequired = state.minSongsRequired,
                    onBack = { navController.popBackStack() },
                    onAllTime = { viewModel.setTimeRange(WrappedTimeRange.ALL_TIME) },
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                )
            }

            is WrappedUiState.Ready -> {
                WrappedContent(
                    data = state.data,
                    selectedRange = selectedRange,
                    isPlaylistSaving = isPlaylistSaving,
                    playlistSaved = playlistSaved,
                    accent = primary,
                    onBack = { navController.popBackStack() },
                    onRangeSelected = viewModel::setTimeRange,
                    onPlayTopSongs = { start, songs ->
                        if (playerConnection != null && songs.isNotEmpty()) {
                            playerConnection.playQueue(
                                ListQueue(
                                    title = "Archive Wrapped ${state.data.yearLabel}",
                                    items = songs.map { it.toMediaItem() },
                                    startIndex = start.coerceIn(songs.indices),
                                ),
                            )
                        }
                    },
                    onShare = {
                        scope.launch {
                            runCatching {
                                WrappedShareHelper.shareWrapped(
                                    context = context,
                                    data = state.data,
                                    accentColor = primary.toArgb(),
                                    backgroundColor = background.toArgb(),
                                    textColor = onSurface.toArgb(),
                                    secondaryTextColor = secondaryText.toArgb(),
                                )
                            }.onFailure {
                                Toast
                                    .makeText(context, "Could not create Wrapped poster", Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    },
                    onSavePlaylist = {
                        viewModel.createWrappedPlaylist(state.data) { success ->
                            Toast
                                .makeText(
                                    context,
                                    if (success) "Wrapped playlist saved" else "Could not save playlist",
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WrappedContent(
    data: WrappedData,
    selectedRange: WrappedTimeRange,
    isPlaylistSaving: Boolean,
    playlistSaved: Boolean,
    accent: Color,
    onBack: () -> Unit,
    onRangeSelected: (WrappedTimeRange) -> Unit,
    onPlayTopSongs: (Int, List<Song>) -> Unit,
    onShare: () -> Unit,
    onSavePlaylist: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { SLIDE_COUNT })
    val scope = rememberCoroutineScope()
    var progress by remember { mutableFloatStateOf(0f) }
    var autoplayStarted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(data.timeRange) {
        pagerState.scrollToPage(0)
    }

    LaunchedEffect(data.timeRange) {
        if (!autoplayStarted && data.top5Songs.isNotEmpty()) {
            autoplayStarted = true
            onPlayTopSongs(0, data.top5Songs)
        }
    }

    LaunchedEffect(pagerState.currentPage, data.timeRange) {
        progress = 0f
        if (pagerState.currentPage >= SLIDE_COUNT - 1) return@LaunchedEffect
        val start = System.currentTimeMillis()
        while (progress < 1f) {
            delay(50)
            progress = ((System.currentTimeMillis() - start).toFloat() / SLIDE_DURATION_MS).coerceIn(0f, 1f)
        }
        if (pagerState.currentPage < SLIDE_COUNT - 1) {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.statusBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Archive Wrapped",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onShare) {
                Icon(
                    painter = painterResource(R.drawable.share),
                    contentDescription = "Share",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WrappedTimeRange.entries.forEach { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { onRangeSelected(range) },
                    label = { Text(range.label) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                )
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(SLIDE_COUNT) { index ->
                val fraction =
                    when {
                        index < pagerState.currentPage -> 1f
                        index == pagerState.currentPage -> progress
                        else -> 0f
                    }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction)
                                .clip(CircleShape)
                                .background(accent),
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val pageOffset =
                (pagerState.currentPage - page + pagerState.currentPageOffsetFraction)
                    .absoluteValue
                    .coerceIn(0f, 1f)
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 1f - pageOffset * 0.4f
                            translationY = pageOffset * 26.dp.toPx()
                            scaleX = 0.96f + (1f - pageOffset) * 0.04f
                            scaleY = 0.96f + (1f - pageOffset) * 0.04f
                        },
            ) {
                when (page) {
                    0 -> IntroSlide(data, accent) { onPlayTopSongs(0, data.top5Songs) }
                    1 -> MinutesSlide(data, accent)
                    2 -> ExplorationSlide(data, accent)
                    3 -> TopSongSlide(data, accent) { onPlayTopSongs(0, data.top5Songs) }
                    4 -> TopSongsSlide(data, accent) { index -> onPlayTopSongs(index, data.top5Songs) }
                    5 -> TopArtistSlide(data, accent)
                    6 -> TopArtistsSlide(data, accent)
                    7 -> PersonaSlide(data, accent)
                    else ->
                        RecapSlide(
                            data = data,
                            accent = accent,
                            isPlaylistSaving = isPlaylistSaving,
                            playlistSaved = playlistSaved,
                            onShare = onShare,
                            onSavePlaylist = onSavePlaylist,
                            onRestart = { scope.launch { pagerState.animateScrollToPage(0) } },
                        )
                }
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (pagerState.currentPage > 0) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    }
                },
                enabled = pagerState.currentPage > 0,
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = "Previous",
                    tint = if (pagerState.currentPage > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                )
            }
            Text(
                text = "${pagerState.currentPage + 1} / $SLIDE_COUNT",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(
                onClick = {
                    if (pagerState.currentPage < SLIDE_COUNT - 1) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                enabled = pagerState.currentPage < SLIDE_COUNT - 1,
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_forward),
                    contentDescription = "Next",
                    tint = if (pagerState.currentPage < SLIDE_COUNT - 1) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    },
                )
            }
        }
    }
}

@Composable
private fun SlideContainer(
    page: Int,
    label: String,
    title: String,
    subtitle: String? = null,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 16.dp),
    ) {
        Text(
            text = label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
            letterSpacing = 1.6.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(20.dp))
        content()
    }
}

@Composable
private fun IntroSlide(
    data: WrappedData,
    accent: Color,
    onPlay: () -> Unit,
) {
    SlideContainer(
        page = 0,
        label = "ArchiveTune Wrapped",
        title = "Your ${data.yearLabel} in music",
        subtitle = "A look back at everything you listened to.",
        accent = accent,
    ) {
        ArtworkCard(
            url = data.topSong?.thumbnailUrl,
            modifier = Modifier.fillMaxWidth().aspectRatio(1.15f),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = formatNumber(data.totalMinutes),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "minutes of music",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onPlay,
            enabled = data.top5Songs.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
        ) {
            Icon(painter = painterResource(R.drawable.play), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Play my top songs")
        }
    }
}

@Composable
private fun MinutesSlide(
    data: WrappedData,
    accent: Color,
) {
    val hours = data.totalMinutes / 60
    val days = data.totalMinutes / (60 * 24)
    SlideContainer(
        page = 1,
        label = "Minutes",
        title = "You kept the music playing",
        accent = accent,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    text = "${formatNumber(data.totalMinutes)} min",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "That is about $hours hours, or $days full days of listening.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Songs", data.uniqueSongsCount.toString(), accent, Modifier.weight(1f))
            StatCard("Artists", data.uniqueArtistsCount.toString(), accent, Modifier.weight(1f))
            StatCard("Albums", data.uniqueAlbumsCount.toString(), accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Every track counted. Every replay remembered.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExplorationSlide(
    data: WrappedData,
    accent: Color,
) {
    val album = data.topAlbum
    SlideContainer(
        page = 2,
        label = "Exploration",
        title = "Your listening went places",
        subtitle = "These are the corners of your music library that got the most attention.",
        accent = accent,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Songs", data.uniqueSongsCount.toString(), accent, Modifier.weight(1f))
            StatCard("Artists", data.uniqueArtistsCount.toString(), accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Albums", data.uniqueAlbumsCount.toString(), accent, Modifier.weight(1f))
            StatCard("Minutes", formatNumber(data.totalMinutes), accent, Modifier.weight(1f))
        }
        if (album != null) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = "TOP ALBUM",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = album.thumbnailUrl,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(18.dp)),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = album.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = album.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopSongSlide(
    data: WrappedData,
    accent: Color,
    onPlay: () -> Unit,
) {
    val song = data.topSong
    val stats = data.topSongStats
    SlideContainer(
        page = 3,
        label = "Top Song",
        title = song?.title ?: "No top song",
        subtitle = song?.artists?.joinToString(", ") { it.name }.orEmpty().ifBlank { null },
        accent = accent,
    ) {
        ArtworkCard(url = song?.thumbnailUrl, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Plays", (stats?.songCountListened ?: 0).toString(), accent, Modifier.weight(1f))
            StatCard(
                "Minutes",
                formatNumber(((stats?.timeListened ?: 0L) / 60000L).coerceAtLeast(0L)),
                accent,
                Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onPlay,
            enabled = song != null,
            colors = ButtonDefaults.buttonColors(containerColor = accent),
        ) {
            Icon(painter = painterResource(R.drawable.play), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Play this song")
        }
    }
}

@Composable
private fun TopSongsSlide(
    data: WrappedData,
    accent: Color,
    onPlayIndex: (Int) -> Unit,
) {
    val statsById = data.top5SongsStats.associateBy { it.id }
    SlideContainer(
        page = 4,
        label = "Top 5 Songs",
        title = "On repeat",
        accent = accent,
    ) {
        data.top5Songs.forEachIndexed { index, song ->
            RankedSongRow(
                rank = index + 1,
                song = song,
                plays = statsById[song.id]?.songCountListened ?: 0,
                accent = accent,
                onClick = { onPlayIndex(index) },
            )
            if (index != data.top5Songs.lastIndex) Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TopArtistSlide(
    data: WrappedData,
    accent: Color,
) {
    val artist = data.topArtist
    SlideContainer(
        page = 5,
        label = "Top Artist",
        title = artist?.title ?: "No top artist",
        accent = accent,
    ) {
        AsyncImage(
            model = artist?.thumbnailUrl,
            contentDescription = artist?.title,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(220.dp)
                    .clip(CircleShape)
                    .shadow(18.dp, CircleShape),
        )
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Songs", (artist?.songCount ?: 0).toString(), accent, Modifier.weight(1f))
            StatCard(
                "Minutes",
                formatNumber(((artist?.timeListened?.toLong() ?: 0L) / 60000L).coerceAtLeast(0L)),
                accent,
                Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "You kept coming back. That is a real connection.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TopArtistsSlide(
    data: WrappedData,
    accent: Color,
) {
    SlideContainer(
        page = 6,
        label = "Top 5 Artists",
        title = "The voices of your year",
        accent = accent,
    ) {
        data.top5Artists.forEachIndexed { index, artist ->
            RankedArtistRow(index + 1, artist, accent)
            if (index != data.top5Artists.lastIndex) Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PersonaSlide(
    data: WrappedData,
    accent: Color,
) {
    val traits = personaTraits(data)
    SlideContainer(
        page = 7,
        label = "Musical Persona",
        title = data.dominantVibe,
        subtitle = "This is how your listening habits add up.",
        accent = accent,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Meter("Songs", data.uniqueSongsCount / 100f, "${data.uniqueSongsCount}", accent)
                Meter("Artists", data.uniqueArtistsCount / 30f, "${data.uniqueArtistsCount}", accent)
                Meter("Albums", data.uniqueAlbumsCount / 10f, "${data.uniqueAlbumsCount}", accent)
                Meter("Minutes", data.totalMinutes / 5000f, formatNumber(data.totalMinutes), accent)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            traits.forEach { trait ->
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    shape = CircleShape,
                ) {
                    Text(
                        text = trait,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapSlide(
    data: WrappedData,
    accent: Color,
    isPlaylistSaving: Boolean,
    playlistSaved: Boolean,
    onShare: () -> Unit,
    onSavePlaylist: () -> Unit,
    onRestart: () -> Unit,
) {
    SlideContainer(
        page = 8,
        label = "That is a wrap",
        title = "Your ${data.yearLabel} Wrapped",
        subtitle = "Save it, share it, or play it all over again.",
        accent = accent,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Minutes", formatNumber(data.totalMinutes), accent, Modifier.weight(1f))
            StatCard("Songs", data.uniqueSongsCount.toString(), accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Artists", data.uniqueArtistsCount.toString(), accent, Modifier.weight(1f))
            StatCard("Albums", data.uniqueAlbumsCount.toString(), accent, Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onSavePlaylist,
            enabled = !isPlaylistSaving && !playlistSaved,
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(painter = painterResource(R.drawable.playlist_add), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    playlistSaved -> "Playlist saved"
                    isPlaylistSaving -> "Saving..."
                    else -> "Save Wrapped playlist"
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onShare,
            colors = ButtonDefaults.filledTonalButtonColors(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(painter = painterResource(R.drawable.share), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Share poster")
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onRestart,
            colors = ButtonDefaults.textButtonColors(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(painter = painterResource(R.drawable.replay), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Watch again")
        }
    }
}

@Composable
private fun InsufficientWrappedData(
    songsPlayed: Int,
    minSongsRequired: Int,
    onBack: () -> Unit,
    onAllTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.graphic_eq),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Not enough listening yet",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "You need at least $minSongsRequired songs to build a Wrapped. You have $songsPlayed right now.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onAllTime) { Text("Try All-Time") }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onBack, colors = ButtonDefaults.textButtonColors()) { Text("Go back") }
    }
}

@Composable
private fun ArtworkCard(
    url: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.32f)),
                        ),
                    ),
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        shape = RoundedCornerShape(22.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Meter(
    label: String,
    fraction: Float,
    value: String,
    accent: Color,
) {
    var animatedFraction by remember(fraction) { mutableFloatStateOf(0f) }
    LaunchedEffect(fraction) {
        animate(
            initialValue = animatedFraction,
            targetValue = fraction.coerceIn(0.02f, 1f),
            animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        ) { current, _ ->
            animatedFraction = current
        }
    }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .clip(CircleShape)
                        .background(accent),
            )
        }
    }
}

@Composable
private fun RankedSongRow(
    rank: Int,
    song: Song,
    plays: Int,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier.width(28.dp),
                textAlign = TextAlign.Center,
            )
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "$plays plays",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RankedArtistRow(
    rank: Int,
    artist: Artist,
    accent: Color,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier.width(28.dp),
                textAlign = TextAlign.Center,
            )
            AsyncImage(
                model = artist.thumbnailUrl,
                contentDescription = artist.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = artist.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${artist.songCount} songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatNumber(((artist.timeListened?.toLong() ?: 0L) / 60000L).coerceAtLeast(0L)) + " min",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun personaTraits(data: WrappedData): List<String> {
    val traits = mutableListOf<String>()
    if (data.totalMinutes > 5000) traits += "Marathon Listener"
    if (data.uniqueArtistsCount > 30) traits += "Genre Explorer"
    if (data.uniqueSongsCount > 100) traits += "Playlist Curator"
    if (data.uniqueAlbumsCount > 10) traits += "Album Devotee"
    if (data.dominantVibe == "Devoted Superfan") traits += "Artist Loyalist"
    if (traits.isEmpty()) traits += "Sonic Explorer"
    return traits.take(4)
}

private fun formatNumber(value: Long): String = String.format(Locale.US, "%,d", value)
