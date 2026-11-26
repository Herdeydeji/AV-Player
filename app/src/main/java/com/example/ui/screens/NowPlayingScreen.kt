package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.Lyrics
import com.example.data.model.LyricsState
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.ui.components.AudityGlassIconButton
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.AuditySheetGrabber
import com.example.ui.components.ManualLyricsSearchDialog
import com.example.ui.components.formatDuration
import com.example.ui.components.iosBackdropBlur
import com.example.ui.components.iosSpringPress
import com.example.ui.components.isAudityDarkSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    song: Song?,
    isPlaying: Boolean,
    playbackPosition: Long,
    duration: Long,
    shuffleModeEnabled: Boolean,
    repeatMode: RepeatMode,
    queue: List<Song>,
    lyricsState: LyricsState = LyricsState.Idle,
    activeLyricLineIndex: Int = -1,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onDownloadLyrics: (Lyrics) -> Unit = {},
    onRemoveDownloadedLyrics: (Lyrics) -> Unit = {},
    onRefreshLyrics: () -> Unit = {},
    onSearchLyricsManually: (title: String, artist: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    if (song == null) return

    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showManualSearchDialog by remember { mutableStateOf(false) }
    var isLyricsModeView by remember { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }

    val currentTrackIndex = remember(song.id, queue) { queue.indexOfFirst { it.id == song.id } }
    val trackPositionText = if (currentTrackIndex >= 0 && queue.isNotEmpty()) {
        "${currentTrackIndex + 1}/${queue.size}"
    } else {
        "NOW PLAYING"
    }
    val albumText = song.album.ifBlank { "Unknown Album" }

    val inlineLyricsListState = rememberLazyListState()

    LaunchedEffect(activeLyricLineIndex, isLyricsModeView) {
        if (isLyricsModeView && activeLyricLineIndex >= 0 && !inlineLyricsListState.isScrollInProgress) {
            val targetIndex = (activeLyricLineIndex - 2).coerceAtLeast(0)
            inlineLyricsListState.animateScrollToItem(targetIndex)
        }
    }

    LaunchedEffect(playbackPosition, duration) {
        if (!isSeeking) {
            sliderValue = if (duration > 0) playbackPosition.toFloat() else 0f
        }
    }

    val context = LocalContext.current
    var isArtworkError by remember(song.id, song.artworkUri, song.contentUri) { mutableStateOf(false) }
    val artModel = remember(song.id, song.artworkUri, song.contentUri) {
        ImageRequest.Builder(context)
            .data(song.artworkUri ?: song.contentUri)
            .crossfade(true)
            .build()
    }

    val isDark = isAudityDarkSurface()
    val bgColor = MaterialTheme.colorScheme.background
    val platinum = MaterialTheme.colorScheme.primary

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.93f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "now_playing_art_scale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("now_playing_screen")
    ) {
        // Blurred ambient album art backdrop
        if (!isArtworkError) {
            AsyncImage(
                model = artModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .iosBackdropBlur(46.dp)
                    .alpha(if (isDark) 0.40f else 0.20f)
            )
        }

        // Deep Matte Charcoal atmospheric veil for crisp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xFF0B0C0E).copy(alpha = 0.66f),
                                Color(0xFF111317).copy(alpha = 0.80f),
                                Color(0xFF0B0C0E).copy(alpha = 0.97f)
                            )
                        } else {
                            listOf(
                                bgColor.copy(alpha = 0.74f),
                                bgColor.copy(alpha = 0.88f),
                                bgColor.copy(alpha = 0.98f)
                            )
                        }
                    )
                )
        )

        // Subtle Platinum top mist
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-80).dp)
                .size(360.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            platinum.copy(alpha = if (isDark) 0.08f else 0.05f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // iOS sheet grabber + top bar
            Column(modifier = Modifier.fillMaxWidth()) {
                AuditySheetGrabber()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AudityGlassIconButton(
                        icon = Icons.Default.ExpandMore,
                        contentDescription = "Collapse player",
                        onClick = onDismiss,
                        visualSize = 40.dp,
                        iconSize = 24.dp,
                        modifier = Modifier.testTag("dismiss_now_playing")
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = trackPositionText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = albumText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AudityGlassIconButton(
                            icon = Icons.Outlined.Lyrics,
                            contentDescription = "Lyrics",
                            active = isLyricsModeView,
                            onClick = {
                                isLyricsModeView = !isLyricsModeView
                                if (isLyricsModeView && (lyricsState is LyricsState.Idle || lyricsState is LyricsState.Error)) {
                                    onRefreshLyrics()
                                }
                            },
                            visualSize = 40.dp,
                            modifier = Modifier.testTag("now_playing_lyrics_button")
                        )

                        AudityGlassIconButton(
                            icon = Icons.Default.QueueMusic,
                            contentDescription = "Queue",
                            onClick = { showQueueSheet = true },
                            visualSize = 40.dp,
                            modifier = Modifier.testTag("now_playing_queue_button")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Center Artwork or Lyrics Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLyricsModeView) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Transparent)
                    ) {
                        when (lyricsState) {
                            is LyricsState.AvailableOnline -> {
                                LyricsLinesList(
                                    lines = lyricsState.lines,
                                    isSynced = lyricsState.isSynced,
                                    activeLineIndex = activeLyricLineIndex,
                                    listState = inlineLyricsListState,
                                    provider = lyricsState.lyrics.provider,
                                    onSeekTo = onSeekTo
                                )
                            }
                            is LyricsState.Downloaded -> {
                                LyricsLinesList(
                                    lines = lyricsState.lines,
                                    isSynced = lyricsState.isSynced,
                                    activeLineIndex = activeLyricLineIndex,
                                    listState = inlineLyricsListState,
                                    provider = lyricsState.lyrics.provider,
                                    onSeekTo = onSeekTo
                                )
                            }
                            is LyricsState.Loading -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.align(Alignment.Center)
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = lyricsState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            else -> {
                                AudityGlassSurface(
                                    shape = RoundedCornerShape(24.dp),
                                    tintAlpha = 0.72f,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = "Lyrics Not Found",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (lyricsState is LyricsState.NotFound) lyricsState.message else "Lyrics not found for this song automatically.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Button(
                                            onClick = { showManualSearchDialog = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .iosSpringPress()
                                                .testTag("inline_search_lyrics_manually_button")
                                        ) {
                                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Search & Download Manually")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = artworkScale
                                scaleY = artworkScale
                            }
                            .iosSpringPress(pressedScale = 0.96f)
                            .shadow(
                                elevation = if (isPlaying) 28.dp else 12.dp,
                                shape = RoundedCornerShape(26.dp),
                                ambientColor = platinum.copy(alpha = 0.14f),
                                spotColor = platinum.copy(alpha = 0.18f)
                            )
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                width = if (isDark) 0.65.dp else 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isDark) 0.08f else 0.75f),
                                        platinum.copy(alpha = if (isDark) (if (isPlaying) 0.12f else 0.04f) else (if (isPlaying) 0.28f else 0.10f))
                                    )
                                ),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .clickable { isLyricsModeView = true }
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!isArtworkError) {
                            AsyncImage(
                                model = artModel,
                                contentDescription = "Artwork for ${song.title}",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                onError = { isArtworkError = true },
                                onSuccess = { isArtworkError = false }
                            )
                        }

                        if (isArtworkError) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(96.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Track Metadata & Favorites Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${song.artist} • ${song.album}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AudityGlassIconButton(
                        icon = if (song.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        active = song.isFavorite,
                        onClick = { onToggleFavorite(song) },
                        visualSize = 42.dp,
                        iconSize = 22.dp,
                        modifier = Modifier.testTag("now_playing_favorite_button")
                    )

                    if (lyricsState is LyricsState.AvailableOnline) {
                        IconButton(
                            onClick = { onDownloadLyrics(lyricsState.lyrics) },
                            modifier = Modifier
                                .size(36.dp)
                                .iosSpringPress(pressedScale = 0.9f)
                                .testTag("now_playing_download_lyrics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = "Save Lyrics Offline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // High-Res Audio Quality Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QualityBadge(text = "LOSSLESS")
                QualityBadge(text = "96kHz/24bit")
                when (lyricsState) {
                    is LyricsState.Downloaded -> {
                        QualityBadge(
                            text = "LYRICS (OFFLINE)",
                            isHighlighted = isLyricsModeView,
                            onClick = { isLyricsModeView = !isLyricsModeView }
                        )
                    }
                    is LyricsState.AvailableOnline -> {
                        QualityBadge(
                            text = if (lyricsState.isSynced) "SYNCED LYRICS" else "LYRICS",
                            isHighlighted = isLyricsModeView,
                            onClick = { isLyricsModeView = !isLyricsModeView }
                        )
                    }
                    else -> {
                        QualityBadge(
                            text = "FETCH LYRICS",
                            isHighlighted = false,
                            onClick = {
                                onRefreshLyrics()
                                isLyricsModeView = true
                            }
                        )
                    }
                }
            }

            // Seek Bar Slider
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = sliderValue,
                    onValueChange = {
                        isSeeking = true
                        sliderValue = it
                    },
                    onValueChangeFinished = {
                        isSeeking = false
                        onSeekTo(sliderValue.toLong())
                    },
                    valueRange = 0f..(if (duration > 0) duration.toFloat() else 100f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = if (isDark) 0.16f else 0.12f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("now_playing_seek_bar")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(sliderValue.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatDuration(duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Playback Controls Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .iosSpringPress(pressedScale = 0.88f)
                        .testTag("now_playing_shuffle")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleModeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .iosSpringPress(pressedScale = 0.88f)
                        .testTag("now_playing_previous")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(38.dp)
                    )
                }

                // Play / Pause Platinum Sphere
                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .size(74.dp)
                        .iosSpringPress(pressedScale = 0.90f)
                        .testTag("now_playing_play_pause")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .iosSpringPress(pressedScale = 0.88f)
                        .testTag("now_playing_next")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = onToggleRepeat,
                        modifier = Modifier
                            .iosSpringPress(pressedScale = 0.88f)
                            .testTag("now_playing_repeat")
                    ) {
                        Icon(
                            imageVector = when (repeatMode) {
                                RepeatMode.ONE -> Icons.Default.RepeatOne
                                else -> Icons.Default.Repeat
                            },
                            contentDescription = "Repeat mode",
                            tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (repeatMode != RepeatMode.OFF) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .align(Alignment.TopEnd)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = queue,
            currentSong = song,
            isPlaying = isPlaying,
            onDismiss = { showQueueSheet = false },
            onSongClick = { /* Click handled inside sheet */ },
            onRemoveFromQueue = onRemoveFromQueue,
            onClearQueue = onClearQueue,
            onFavoriteToggle = onToggleFavorite
        )
    }

    if (showLyricsSheet) {
        LyricsBottomSheet(
            song = song,
            lyricsState = lyricsState,
            activeLineIndex = activeLyricLineIndex,
            playbackPosition = playbackPosition,
            onDismiss = { showLyricsSheet = false },
            onSeekTo = onSeekTo,
            onDownloadLyrics = onDownloadLyrics,
            onRemoveDownloadedLyrics = onRemoveDownloadedLyrics,
            onRefreshLyrics = onRefreshLyrics,
            onSearchLyricsManually = onSearchLyricsManually
        )
    }

    if (showManualSearchDialog) {
        ManualLyricsSearchDialog(
            initialTitle = song.title,
            initialArtist = song.artist,
            onDismiss = { showManualSearchDialog = false },
            onSearch = { title, artist ->
                onSearchLyricsManually(title, artist)
            }
        )
    }
}

@Composable
fun QualityBadge(
    text: String,
    isHighlighted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    AudityGlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        accentHighlight = isHighlighted,
        tintAlpha = 0.68f
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}
