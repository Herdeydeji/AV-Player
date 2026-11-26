package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.Song
import com.example.data.model.Video
import com.example.data.model.VideoProgress
import com.example.ui.components.AskAuditySheet
import com.example.ui.components.AudityCanvasBackdrop
import com.example.ui.components.AudityGlassIconButton
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.VideoProgressCard
import com.example.ui.components.VideoThumbnailContainer
import com.example.ui.components.iosSpringPress
import com.example.ui.theme.StudioMonoStyle
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeScreen(
    recentlyPlayed: List<Song>,
    recentlyAdded: List<Song>,
    videos: List<Video> = emptyList(),
    recentlyPlayedVideos: List<Video> = emptyList(),
    continueWatching: List<VideoProgress> = emptyList(),
    currentSong: Song?,
    isPlaying: Boolean,
    isScanning: Boolean,
    isVideoScanning: Boolean = false,
    allSongs: List<Song> = emptyList(),
    favorites: List<Song> = emptyList(),
    onSongClick: (Song, List<Song>) -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onVideoClick: (Video, List<Video>) -> Unit = { _, _ -> },
    onNavigateToCategory: (String) -> Unit,
    onNavigateToStudio: () -> Unit,
    onNavigateToSearch: () -> Unit = {},
    onNavigateToSoundEngine: () -> Unit = {},
    onNavigateToTransfer: () -> Unit = {},
    onScanMusic: () -> Unit,
    onOpenFileClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showSmartMixSheet by remember { mutableStateOf(false) }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..11 -> "GOOD MORNING"
            in 12..16 -> "GOOD AFTERNOON"
            else -> "GOOD EVENING"
        }
    }

    val isLibraryEmpty = recentlyAdded.isEmpty() && videos.isEmpty()
    val isAnyScanning = isScanning || isVideoScanning
    val totalSongCount = allSongs.size.coerceAtLeast(recentlyAdded.size)
    val heroSong = remember(currentSong, recentlyPlayed, recentlyAdded) {
        currentSong ?: recentlyPlayed.firstOrNull() ?: recentlyAdded.firstOrNull()
    }

    AudityCanvasBackdrop(modifier = modifier.testTag("home_screen")) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AudityGlassSurface(
                            shape = RoundedCornerShape(11.dp),
                            accentHighlight = true,
                            tintAlpha = 0.85f,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_audity_emblem),
                                contentDescription = "Audity Emblem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = "Audity",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            letterSpacing = (-0.3).sp
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AudityGlassIconButton(
                            icon = Icons.Default.Search,
                            contentDescription = "Search Music",
                            onClick = onNavigateToSearch,
                            visualSize = 38.dp,
                            modifier = Modifier.testTag("home_search_header_button")
                        )
                        AudityGlassIconButton(
                            icon = Icons.Default.Tune,
                            contentDescription = "Studio Hub & Settings",
                            onClick = onNavigateToStudio,
                            visualSize = 38.dp,
                            modifier = Modifier.testTag("settings_button")
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (isLibraryEmpty) {
                if (isAnyScanning) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AudityGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp),
                            shape = RoundedCornerShape(26.dp),
                            tintAlpha = 0.78f
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Indexing Library",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Discovering audio tracks, album art, and local videos on your device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 148.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = greeting,
                                    style = StudioMonoStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = "Listen",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        item {
                            AudityGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(26.dp),
                                tintAlpha = 0.80f,
                                shadowElevation = 16.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(68.dp),
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color(0xFF0B0C0E),
                                        border = BorderStroke(
                                            0.75.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        ),
                                        shadowElevation = 8.dp
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_audity_emblem),
                                            contentDescription = "Audity Emblem",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Text(
                                        text = "Ready for Your Media",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Text(
                                        text = "Add MP3, FLAC, or WAV audio and MP4 or MKV videos to your device, or open a file directly.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )

                                    Button(
                                        onClick = onScanMusic,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .iosSpringPress()
                                            .testTag("empty_scan_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Scan Media Library", fontWeight = FontWeight.Bold)
                                    }

                                    if (onOpenFileClick != null) {
                                        AudityGlassSurface(
                                            onClick = onOpenFileClick,
                                            shape = RoundedCornerShape(16.dp),
                                            tintAlpha = 0.65f,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("empty_open_file_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.FolderOpen,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    "Open Media File",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StudioShortcutTile(
                                    title = "Sound Engine",
                                    subtitle = "Studio Punch EQ",
                                    icon = Icons.Default.GraphicEq,
                                    onClick = onNavigateToSoundEngine,
                                    modifier = Modifier.weight(1f)
                                )
                                StudioShortcutTile(
                                    title = "Smartshare",
                                    subtitle = "Wi-Fi Direct P2P",
                                    icon = Icons.Default.SwapHoriz,
                                    onClick = onNavigateToTransfer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(bottom = 192.dp)
                ) {
                    // Editorial Greeting & Collection Telemetry
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = greeting,
                                        style = StudioMonoStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        letterSpacing = 1.2.sp
                                    )
                                    Text(
                                        text = "Listen",
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }

                                AudityGlassSurface(
                                    shape = CircleShape,
                                    tintAlpha = 0.72f
                                ) {
                                    Text(
                                        text = "$totalSongCount tracks • ${videos.size} clips",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            // Calm Editorial Hero Resume Card
                            heroSong?.let { song ->
                                val isHeroActive = currentSong?.id == song.id
                                HeroResumeCard(
                                    song = song,
                                    eyebrow = when {
                                        isHeroActive -> "NOW PLAYING"
                                        recentlyPlayed.isNotEmpty() -> "RESUME SESSION"
                                        else -> "UP NEXT"
                                    },
                                    isCurrentlyPlaying = isHeroActive && isPlaying,
                                    onPlayResume = {
                                        if (isHeroActive) {
                                            onTogglePlayPause()
                                        } else {
                                            val queue = recentlyPlayed.ifEmpty { recentlyAdded }
                                            onSongClick(song, queue)
                                        }
                                    },
                                    onQuickMix = { showSmartMixSheet = true }
                                )
                            }
                        }
                    }

                    // Continue Watching Section
                    if (continueWatching.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Continue Watching",
                                onSeeAllClick = { onNavigateToCategory("videos") }
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(continueWatching, key = { "cw_${it.video.id}" }) { prog ->
                                    VideoProgressCard(
                                        progress = prog,
                                        onVideoClick = { onVideoClick(prog.video, continueWatching.map { it.video }) }
                                    )
                                }
                            }
                        }
                    }

                    // Recently Played Section
                    if (recentlyPlayed.isNotEmpty() || recentlyPlayedVideos.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Recently Played",
                                onSeeAllClick = { onNavigateToCategory("recent") }
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentlyPlayed, key = { "recent_s_${it.id}" }) { song ->
                                    HomeSongCard(
                                        song = song,
                                        onClick = { onSongClick(song, recentlyPlayed) }
                                    )
                                }
                                items(recentlyPlayedVideos, key = { "recent_v_${it.id}" }) { video ->
                                    HomeVideoCard(
                                        video = video,
                                        onClick = { onVideoClick(video, recentlyPlayedVideos) }
                                    )
                                }
                            }
                        }
                    }

                    // Recently Added Music Shelf
                    if (recentlyAdded.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Recently Added",
                                onSeeAllClick = { onNavigateToCategory("songs") }
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentlyAdded.take(12), key = { "home_song_${it.id}" }) { song ->
                                    HomeSongCard(
                                        song = song,
                                        onClick = { onSongClick(song, recentlyAdded) }
                                    )
                                }
                            }
                        }
                    }

                    // Videos Shelf
                    if (videos.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Your Videos",
                                onSeeAllClick = { onNavigateToCategory("videos") }
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(videos.take(10), key = { "home_vid_${it.id}" }) { video ->
                                    HomeVideoCard(
                                        video = video,
                                        onClick = { onVideoClick(video, videos) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSmartMixSheet) {
        val songLibrary = if (allSongs.isNotEmpty()) allSongs else recentlyAdded
        val favList = if (favorites.isNotEmpty()) favorites else songLibrary.filter { it.isFavorite }

        AskAuditySheet(
            songs = songLibrary,
            videos = videos,
            favorites = favList,
            recentlyPlayed = recentlyPlayed,
            continueWatching = continueWatching,
            currentPlayingSong = currentSong,
            onPlaySongs = { songList, _ ->
                showSmartMixSheet = false
                if (songList.isNotEmpty()) {
                    onSongClick(songList.first(), songList)
                }
            },
            onPlayVideo = { video ->
                showSmartMixSheet = false
                onVideoClick(video, listOf(video))
            },
            onNavigateCategory = { category ->
                showSmartMixSheet = false
                onNavigateToCategory(category)
            },
            onDismiss = { showSmartMixSheet = false }
        )
    }
}

@Composable
private fun HeroResumeCard(
    song: Song,
    eyebrow: String,
    isCurrentlyPlaying: Boolean,
    onPlayResume: () -> Unit,
    onQuickMix: () -> Unit
) {
    val context = LocalContext.current
    var isError by remember(song.id, song.artworkUri, song.contentUri) { mutableStateOf(false) }
    val artModel = remember(song.id, song.artworkUri, song.contentUri) {
        ImageRequest.Builder(context)
            .data(song.artworkUri ?: song.contentUri)
            .crossfade(true)
            .build()
    }

    AudityGlassSurface(
        onClick = onPlayResume,
        shape = RoundedCornerShape(24.dp),
        accentHighlight = true,
        tintAlpha = 0.80f,
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_hero_resume_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isError) {
                        AsyncImage(
                            model = artModel,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            onError = { isError = true },
                            onSuccess = { isError = false }
                        )
                    }
                    if (isError) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = eyebrow,
                        style = StudioMonoStyle,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artist} • ${song.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlayResume,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .iosSpringPress()
                        .testTag("home_hero_play_button")
                ) {
                    Icon(
                        imageVector = if (isCurrentlyPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isCurrentlyPlaying) "Pause" else "Play",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCurrentlyPlaying) "Pause" else "Play",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                AudityGlassSurface(
                    onClick = onQuickMix,
                    shape = CircleShape,
                    tintAlpha = 0.72f,
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("home_smart_mix_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Quick Mix",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AudityGlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        tintAlpha = 0.72f,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    onSeeAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(
            onClick = onSeeAllClick,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.iosSpringPress(pressedScale = 0.94f)
        ) {
            Text(
                text = "See all",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
fun HomeSongCard(
    song: Song,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var isError by remember(song.id, song.artworkUri, song.contentUri) { mutableStateOf(false) }
    val artModel = remember(song.id, song.artworkUri, song.contentUri) {
        ImageRequest.Builder(context)
            .data(song.artworkUri ?: song.contentUri)
            .crossfade(true)
            .build()
    }

    AudityGlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        tintAlpha = 0.72f,
        modifier = Modifier.width(146.dp)
    ) {
        Column(modifier = Modifier.padding(9.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                if (!isError) {
                    AsyncImage(
                        model = artModel,
                        contentDescription = song.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onError = { isError = true },
                        onSuccess = { isError = false }
                    )
                }

                if (isError) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HomeVideoCard(
    video: Video,
    onClick: () -> Unit
) {
    AudityGlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        tintAlpha = 0.72f,
        modifier = Modifier.width(188.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
            ) {
                VideoThumbnailContainer(
                    thumbnailUri = video.thumbnailUri,
                    contentUri = video.contentUri,
                    title = video.title,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(bottomEnd = 10.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = video.displayQuality,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(topStart = 10.dp),
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Text(
                        text = formatHomeDuration(video.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = video.folderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatHomeDuration(durationMs: Long): String {
    if (durationMs <= 0) return "00:00"
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val hours = minutes / 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
