package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Lyrics
import com.example.data.model.LyricsState
import com.example.data.model.Song
import com.example.ui.components.AuditySheetGrabber
import com.example.ui.components.ManualLyricsSearchDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsBottomSheet(
    song: Song,
    lyricsState: LyricsState,
    activeLineIndex: Int,
    playbackPosition: Long,
    onDismiss: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadLyrics: (Lyrics) -> Unit,
    onRemoveDownloadedLyrics: (Lyrics) -> Unit,
    onRefreshLyrics: () -> Unit,
    onSearchLyricsManually: (title: String, artist: String) -> Unit = { _, _ -> }
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var userIsScrolling by remember { mutableStateOf(false) }
    var showManualSearchDialog by remember { mutableStateOf(false) }

    // Auto-scroll to active lyric line when active line changes
    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0 && !listState.isScrollInProgress) {
            val targetScrollIndex = (activeLineIndex - 2).coerceAtLeast(0)
            coroutineScope.launch {
                listState.animateScrollToItem(targetScrollIndex)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { AuditySheetGrabber() },
        modifier = Modifier.testTag("lyrics_bottom_sheet"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(bottom = 24.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Lyrics",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        // Status Badge
                        when (lyricsState) {
                            is LyricsState.Downloaded -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.testTag("badge_lyrics_downloaded")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DownloadDone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Offline Saved",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            is LyricsState.AvailableOnline -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.testTag("badge_lyrics_online")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cloud,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (lyricsState.isSynced) "Synced • Online" else "Online",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                            else -> {}
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${song.title} • ${song.artist}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Header Action Buttons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (lyricsState is LyricsState.AvailableOnline) {
                        IconButton(
                            onClick = { onDownloadLyrics(lyricsState.lyrics) },
                            modifier = Modifier.testTag("download_lyrics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = "Save Lyrics Offline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshLyrics,
                        modifier = Modifier.testTag("refresh_lyrics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh lyrics",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Body Content based on LyricsState
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                when (lyricsState) {
                    is LyricsState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = lyricsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is LyricsState.AvailableOnline -> {
                        LyricsLinesList(
                            lines = lyricsState.lines,
                            isSynced = lyricsState.isSynced,
                            activeLineIndex = activeLineIndex,
                            listState = listState,
                            provider = lyricsState.lyrics.provider,
                            onSeekTo = onSeekTo
                        )
                    }

                    is LyricsState.Downloaded -> {
                        LyricsLinesList(
                            lines = lyricsState.lines,
                            isSynced = lyricsState.isSynced,
                            activeLineIndex = activeLineIndex,
                            listState = listState,
                            provider = lyricsState.lyrics.provider,
                            onSeekTo = onSeekTo
                        )
                    }

                    is LyricsState.OfflineNotDownloaded -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lyricsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onRefreshLyrics,
                                modifier = Modifier.testTag("retry_lyrics_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Retry Connection")
                            }
                        }
                    }

                    is LyricsState.NotFound -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Lyrics Not Found",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lyricsState.message.ifBlank { "No lyrics could be automatically matched for this song." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { showManualSearchDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("search_lyrics_manually_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Search & Download Manually")
                            }
                            OutlinedButton(
                                onClick = onRefreshLyrics,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("search_lyrics_again_button")
                            ) {
                                Text("Retry Auto Search")
                            }
                        }
                    }

                    is LyricsState.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Lyrics Not Found",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lyricsState.userMessage.ifBlank { "Could not load lyrics automatically." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { showManualSearchDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("error_search_lyrics_manually_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Search & Download Manually")
                            }
                        }
                    }

                    is LyricsState.Idle -> {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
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
}

@Composable
fun LyricsLinesList(
    lines: List<com.example.data.model.LyricLine>,
    isSynced: Boolean,
    activeLineIndex: Int,
    listState: androidx.compose.foundation.lazy.LazyListState,
    provider: String,
    onSeekTo: (Long) -> Unit
) {
    if (lines.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No lyrics text available for this track.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 60.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .testTag("lyrics_lines_list")
    ) {
        itemsIndexed(lines) { index, line ->
            val isActive = isSynced && index == activeLineIndex

            val textColor by animateColorAsState(
                targetValue = when {
                    isActive -> MaterialTheme.colorScheme.onSurface
                    isSynced && Math.abs(index - activeLineIndex) <= 1 -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    isSynced -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                },
                animationSpec = tween(durationMillis = 200),
                label = "lyric_text_color"
            )

            val fontSize = if (isActive) 19.sp else 16.sp
            val fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isActive) {
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                        } else {
                            Color.Transparent
                        }
                    )
                    .clickable(enabled = isSynced && line.timeMs >= 0) {
                        if (line.timeMs >= 0) {
                            onSeekTo(line.timeMs)
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        lineHeight = 26.sp
                    ),
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Licensed lyrics provided by $provider",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
    }
}
