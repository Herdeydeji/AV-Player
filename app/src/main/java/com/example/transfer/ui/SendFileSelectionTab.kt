package com.example.transfer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.Song
import com.example.data.model.Video
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.VideoThumbnailContainer
import com.example.ui.components.iosSpringPress
import com.example.ui.theme.StudioMonoStyle
import java.util.Locale

@Composable
fun SendFileSelectionTab(
    songs: List<Song>,
    videos: List<Video>,
    selectedSongIds: Set<Long>,
    selectedVideoIds: Set<Long>,
    onToggleSong: (Long) -> Unit,
    onSelectAllSongs: () -> Unit,
    onDeselectAllSongs: () -> Unit,
    onToggleVideo: (Long) -> Unit,
    onSelectAllVideos: () -> Unit,
    onDeselectAllVideos: () -> Unit,
    onProceedToDiscovery: () -> Unit,
    onRescanMedia: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedCategoryTab by remember { mutableIntStateOf(0) } // 0: Music, 1: Videos
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val filteredSongs = remember(songs, searchQuery) {
        if (searchQuery.isBlank()) songs else songs.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredVideos = remember(videos, searchQuery) {
        if (searchQuery.isBlank()) videos else videos.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    val activeItemCount = if (selectedCategoryTab == 0) filteredSongs.size else filteredVideos.size
    val activeSelectedCount = if (selectedCategoryTab == 0) selectedSongIds.size else selectedVideoIds.size
    val isAllSelected = if (selectedCategoryTab == 0) {
        songs.isNotEmpty() && selectedSongIds.size == songs.size
    } else {
        videos.isNotEmpty() && selectedVideoIds.size == videos.size
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Obsidian Studio Category Pill Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryPillTab(
                label = "Music",
                totalCount = songs.size,
                selectedCount = selectedSongIds.size,
                icon = Icons.Default.MusicNote,
                isActive = selectedCategoryTab == 0,
                onClick = { selectedCategoryTab = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("transfer_music_tab")
            )
            CategoryPillTab(
                label = "Videos",
                totalCount = videos.size,
                selectedCount = selectedVideoIds.size,
                icon = Icons.Default.Movie,
                isActive = selectedCategoryTab == 1,
                onClick = { selectedCategoryTab = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("transfer_video_tab")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Frosted Glass Search Field
        AudityGlassSurface(
            shape = RoundedCornerShape(16.dp),
            tintAlpha = 0.68f,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = if (selectedCategoryTab == 0) "Search songs or artists..." else "Search videos or folders...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transfer_search_input")
            )
        }

        // Count & Select-All Utility Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val categoryUnit = if (selectedCategoryTab == 0) {
                    if (activeItemCount == 1) "SONG" else "SONGS"
                } else {
                    if (activeItemCount == 1) "VIDEO" else "VIDEOS"
                }
                Text(
                    text = "$activeItemCount $categoryUnit",
                    style = StudioMonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeSelectedCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                    ) {
                        Text(
                            text = "$activeSelectedCount SELECTED",
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            val canSelect = if (selectedCategoryTab == 0) songs.isNotEmpty() else videos.isNotEmpty()
            TextButton(
                onClick = {
                    if (selectedCategoryTab == 0) {
                        if (isAllSelected) onDeselectAllSongs() else onSelectAllSongs()
                    } else {
                        if (isAllSelected) onDeselectAllVideos() else onSelectAllVideos()
                    }
                },
                enabled = canSelect,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("transfer_select_all_button")
            ) {
                Text(
                    text = if (isAllSelected) "Deselect All" else "Select All",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canSelect) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    }
                )
            }
        }

        // Content List or Empty State
        Box(modifier = Modifier.weight(1f)) {
            if (selectedCategoryTab == 0) {
                if (filteredSongs.isEmpty()) {
                    TransferSelectionEmptyState(
                        icon = if (searchQuery.isNotBlank()) Icons.Default.SearchOff else Icons.Default.MusicNote,
                        title = if (searchQuery.isNotBlank()) "No Matching Music" else "No Music Ready to Share",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "No tracks match \"$searchQuery\". Try another keyword or clear your search."
                        } else {
                            "Add MP3, M4A, or FLAC tracks to your device storage and scan your library."
                        },
                        actionLabel = when {
                            searchQuery.isNotBlank() -> "Clear Search"
                            onRescanMedia != null -> "Scan Media Library"
                            else -> null
                        },
                        actionIcon = if (searchQuery.isNotBlank()) Icons.Default.Close else Icons.Default.Refresh,
                        onActionClick = {
                            if (searchQuery.isNotBlank()) {
                                searchQuery = ""
                            } else {
                                onRescanMedia?.invoke()
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSongs, key = { it.id }) { song ->
                            SelectableSongRow(
                                song = song,
                                isSelected = selectedSongIds.contains(song.id),
                                onToggle = { onToggleSong(song.id) }
                            )
                        }
                    }
                }
            } else {
                if (filteredVideos.isEmpty()) {
                    TransferSelectionEmptyState(
                        icon = if (searchQuery.isNotBlank()) Icons.Default.SearchOff else Icons.Default.Movie,
                        title = if (searchQuery.isNotBlank()) "No Matching Videos" else "No Videos Ready to Share",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "No videos match \"$searchQuery\". Try another keyword or clear your search."
                        } else {
                            "Add MP4, MKV, or AVI movies to your device storage and scan your library."
                        },
                        actionLabel = when {
                            searchQuery.isNotBlank() -> "Clear Search"
                            onRescanMedia != null -> "Scan Media Library"
                            else -> null
                        },
                        actionIcon = if (searchQuery.isNotBlank()) Icons.Default.Close else Icons.Default.Refresh,
                        onActionClick = {
                            if (searchQuery.isNotBlank()) {
                                searchQuery = ""
                            } else {
                                onRescanMedia?.invoke()
                            }
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredVideos, key = { it.id }) { video ->
                            SelectableVideoRow(
                                video = video,
                                isSelected = selectedVideoIds.contains(video.id),
                                onToggle = { onToggleVideo(video.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPillTab(
    label: String,
    totalCount: Int,
    selectedCount: Int,
    icon: ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AudityGlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        accentHighlight = isActive,
        tintAlpha = if (isActive) 0.85f else 0.70f,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (selectedCount > 0) "$selectedCount/$totalCount" else "$totalCount",
                style = StudioMonoStyle,
                fontWeight = FontWeight.SemiBold,
                color = if (isActive || selectedCount > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun SelectableSongRow(
    song: Song,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    var artError by remember(song.id, song.artworkUri, song.contentUri) { mutableStateOf(false) }
    val artModel = remember(song.id, song.artworkUri, song.contentUri) {
        ImageRequest.Builder(context)
            .data(song.artworkUri ?: song.contentUri)
            .crossfade(true)
            .build()
    }

    AudityGlassSurface(
        onClick = onToggle,
        shape = RoundedCornerShape(16.dp),
        accentHighlight = isSelected,
        tintAlpha = if (isSelected) 0.84f else 0.68f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!artError) {
                    AsyncImage(
                        model = artModel,
                        contentDescription = "Artwork for ${song.title}",
                        contentScale = ContentScale.Crop,
                        onError = { artError = true },
                        onSuccess = { artError = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (artError) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${song.artist} • ${formatFileSize(song.fileSize)} • ${formatDuration(song.duration)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                contentDescription = if (isSelected) "Selected" else "Select ${song.title}",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun SelectableVideoRow(
    video: Video,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    AudityGlassSurface(
        onClick = onToggle,
        shape = RoundedCornerShape(16.dp),
        accentHighlight = isSelected,
        tintAlpha = if (isSelected) 0.84f else 0.68f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VideoThumbnailContainer(
                thumbnailUri = video.thumbnailUri,
                contentUri = video.contentUri,
                title = video.title,
                modifier = Modifier
                    .width(64.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${video.displayQuality} • ${formatFileSize(video.sizeBytes)} • ${formatDuration(video.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                contentDescription = if (isSelected) "Selected" else "Select ${video.title}",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun TransferSelectionEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String?,
    actionIcon: ImageVector,
    onActionClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(26.dp),
            tintAlpha = 0.76f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (actionLabel != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onActionClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

fun formatFileSize(size: Long): String {
    if (size <= 0) return "0 B"
    val kb = size / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$size B"
    }
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
