package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Video
import com.example.data.model.VideoPlaylist
import com.example.ui.components.*
import com.example.ui.viewmodel.VideoSortOrder
import com.example.ui.viewmodel.VideoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosScreen(
    videoViewModel: VideoViewModel,
    onPlayVideo: (Video, List<Video>) -> Unit,
    onOpenFileClick: (() -> Unit)? = null,
    onNavigateToStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val videos by videoViewModel.sortedVideos.collectAsStateWithLifecycle()
    val videoFolders by videoViewModel.videoFolders.collectAsStateWithLifecycle()
    val continueWatching by videoViewModel.continueWatching.collectAsStateWithLifecycle()
    val favoriteVideos by videoViewModel.favoriteVideos.collectAsStateWithLifecycle()
    val favoriteVideoIds by videoViewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val videoPlaylists by videoViewModel.videoPlaylists.collectAsStateWithLifecycle()
    val isScanning by videoViewModel.isScanning.collectAsStateWithLifecycle()
    val isGridView by videoViewModel.isGridView.collectAsStateWithLifecycle()
    val selectedFolder by videoViewModel.selectedFolder.collectAsStateWithLifecycle()
    val selectedPlaylist by videoViewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val searchQuery by videoViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by videoViewModel.searchResults.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearchField by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    var selectedVideoForDetails by remember { mutableStateOf<Video?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val tabs = listOf("All Videos", "Folders", "Continue Watching", "Favorites", "Playlists")

    AudityCanvasBackdrop(modifier = modifier.testTag("videos_screen")) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (selectedFolder != null || selectedPlaylist != null) {
                                AudityGlassIconButton(
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    onClick = {
                                        videoViewModel.selectFolder(null)
                                        videoViewModel.selectPlaylist(null)
                                    },
                                    visualSize = 38.dp
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        selectedFolder != null -> "VIDEO FOLDER"
                                        selectedPlaylist != null -> "VIDEO PLAYLIST"
                                        else -> "VIDEO LIBRARY"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = selectedFolder?.name ?: selectedPlaylist?.name ?: "Watch",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                            if (onOpenFileClick != null) {
                                AudityGlassIconButton(
                                    icon = Icons.Default.FolderOpen,
                                    contentDescription = "Open Video File",
                                    onClick = onOpenFileClick,
                                    tint = MaterialTheme.colorScheme.primary,
                                    visualSize = 38.dp,
                                    modifier = Modifier.testTag("videos_open_file_button")
                                )
                            }

                            AudityGlassIconButton(
                                icon = if (showSearchField) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search",
                                active = showSearchField,
                                onClick = {
                                    val next = !showSearchField
                                    showSearchField = next
                                    if (!next && searchQuery.isNotEmpty()) {
                                        videoViewModel.setSearchQuery("")
                                    }
                                },
                                visualSize = 38.dp,
                                modifier = Modifier.testTag("videos_search_button")
                            )

                            AudityGlassIconButton(
                                icon = if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                                contentDescription = "Toggle View",
                                onClick = { videoViewModel.toggleGridView() },
                                visualSize = 38.dp
                            )

                            Box {
                                AudityGlassIconButton(
                                    icon = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort",
                                    onClick = { showSortMenu = true },
                                    visualSize = 38.dp
                                )

                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Date Added (Newest)") },
                                        onClick = {
                                            videoViewModel.setSortOrder(VideoSortOrder.DATE_ADDED_DESC)
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Name (A-Z)") },
                                        onClick = {
                                            videoViewModel.setSortOrder(VideoSortOrder.NAME_ASC)
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duration (Longest)") },
                                        onClick = {
                                            videoViewModel.setSortOrder(VideoSortOrder.DURATION_DESC)
                                            showSortMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Size (Largest)") },
                                        onClick = {
                                            videoViewModel.setSortOrder(VideoSortOrder.SIZE_DESC)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }

                            if (onNavigateToStudio != null) {
                                AudityGlassIconButton(
                                    icon = Icons.Default.Tune,
                                    contentDescription = "Studio Hub",
                                    onClick = onNavigateToStudio,
                                    visualSize = 38.dp,
                                    modifier = Modifier.testTag("videos_studio_button")
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSearchField,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        AudityGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            tintAlpha = 0.68f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { videoViewModel.setSearchQuery(it) },
                                placeholder = {
                                    Text(
                                        "Search videos by title or folder...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("videos_search_input"),
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { videoViewModel.setSearchQuery("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent
                                )
                            )
                        }
                    }

                    if (selectedFolder == null && selectedPlaylist == null && searchQuery.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tabs.forEachIndexed { index, title ->
                                val isSelected = selectedTab == index
                                AudityGlassSurface(
                                    onClick = { selectedTab = index },
                                    shape = CircleShape,
                                    accentHighlight = isSelected,
                                    tintAlpha = if (isSelected) 0.88f else 0.66f,
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (searchQuery.isNotEmpty()) {
                    if (searchResults.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Default.SearchOff,
                            title = "No videos found",
                            subtitle = "No video matched \"$searchQuery\""
                        )
                    } else {
                        VideoListOrGrid(
                            videos = searchResults,
                            isGridView = isGridView,
                            favoriteVideoIds = favoriteVideoIds,
                            playlists = videoPlaylists,
                            onPlayVideo = { video -> onPlayVideo(video, searchResults) },
                            onFavoriteToggle = { id -> videoViewModel.toggleFavorite(id) },
                            onAddToPlaylist = { pId, vId -> videoViewModel.addVideoToPlaylist(pId, vId) },
                            onShowDetails = { video -> selectedVideoForDetails = video },
                            onDeleteVideo = { video -> videoViewModel.deleteVideo(video) }
                        )
                    }
                } else if (selectedFolder != null) {
                    VideoListOrGrid(
                        videos = videos,
                        isGridView = isGridView,
                        favoriteVideoIds = favoriteVideoIds,
                        playlists = videoPlaylists,
                        onPlayVideo = { video -> onPlayVideo(video, videos) },
                        onFavoriteToggle = { id -> videoViewModel.toggleFavorite(id) },
                        onAddToPlaylist = { pId, vId -> videoViewModel.addVideoToPlaylist(pId, vId) },
                        onShowDetails = { video -> selectedVideoForDetails = video },
                        onDeleteVideo = { video -> videoViewModel.deleteVideo(video) }
                    )
                } else if (selectedPlaylist != null) {
                    val playlistVideos by videoViewModel.getPlaylistVideos(selectedPlaylist!!.id)
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    if (playlistVideos.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Default.PlaylistPlay,
                            title = "Playlist is Empty",
                            subtitle = "Add videos to this playlist from the video menu"
                        )
                    } else {
                        VideoListOrGrid(
                            videos = playlistVideos,
                            isGridView = isGridView,
                            favoriteVideoIds = favoriteVideoIds,
                            playlists = videoPlaylists,
                            onPlayVideo = { video -> onPlayVideo(video, playlistVideos) },
                            onFavoriteToggle = { id -> videoViewModel.toggleFavorite(id) },
                            onAddToPlaylist = { pId, vId -> videoViewModel.addVideoToPlaylist(pId, vId) },
                            onShowDetails = { video -> selectedVideoForDetails = video },
                            onDeleteVideo = { video -> videoViewModel.deleteVideo(video) }
                        )
                    }
                } else {
                    when (selectedTab) {
                        0 -> {
                            if (videos.isEmpty()) {
                                if (isScanning) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = "Finding your videos...",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Scanning device storage for video files",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    EmptyStateView(
                                        icon = Icons.Default.Movie,
                                        title = "No Videos Found",
                                        subtitle = "No local videos detected on your device. Open any video file directly or tap Refresh on Home.",
                                        actionLabel = if (onOpenFileClick != null) "Open Video File" else null,
                                        onActionClick = onOpenFileClick
                                    )
                                }
                            } else {
                                VideoListOrGrid(
                                    videos = videos,
                                    isGridView = isGridView,
                                    favoriteVideoIds = favoriteVideoIds,
                                    playlists = videoPlaylists,
                                    onPlayVideo = { video -> onPlayVideo(video, videos) },
                                    onFavoriteToggle = { id -> videoViewModel.toggleFavorite(id) },
                                    onAddToPlaylist = { pId, vId -> videoViewModel.addVideoToPlaylist(pId, vId) },
                                    onShowDetails = { video -> selectedVideoForDetails = video },
                                    onDeleteVideo = { video -> videoViewModel.deleteVideo(video) }
                                )
                            }
                        }
                        1 -> {
                            if (videoFolders.isEmpty()) {
                                EmptyStateView(
                                    icon = Icons.Default.Folder,
                                    title = "No Video Folders",
                                    subtitle = "No video folders found on storage"
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 192.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(videoFolders) { folder ->
                                        VideoFolderCard(
                                            folder = folder,
                                            onClick = { videoViewModel.selectFolder(folder) }
                                        )
                                    }
                                }
                            }
                        }
                        2 -> {
                            if (continueWatching.isEmpty()) {
                                EmptyStateView(
                                    icon = Icons.Default.History,
                                    title = "No Progress Saved",
                                    subtitle = "Partially watched videos will appear here so you can resume"
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 192.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(continueWatching) { item ->
                                        VideoItemRow(
                                            video = item.video,
                                            isFavorite = favoriteVideoIds.contains(item.video.id),
                                            onVideoClick = { onPlayVideo(item.video, videos) },
                                            onFavoriteToggle = { videoViewModel.toggleFavorite(item.video.id) },
                                            onAddToPlaylist = { pId -> videoViewModel.addVideoToPlaylist(pId, item.video.id) },
                                            onAddToQueue = {},
                                            onDeleteVideo = { videoViewModel.deleteVideo(item.video) },
                                            onShowDetails = { selectedVideoForDetails = item.video },
                                            playlists = videoPlaylists
                                        )
                                    }
                                }
                            }
                        }
                        3 -> {
                            if (favoriteVideos.isEmpty()) {
                                EmptyStateView(
                                    icon = Icons.Default.FavoriteBorder,
                                    title = "No Favorite Videos",
                                    subtitle = "Tap the heart icon on any video to add it to Favorites"
                                )
                            } else {
                                VideoListOrGrid(
                                    videos = favoriteVideos,
                                    isGridView = isGridView,
                                    favoriteVideoIds = favoriteVideoIds,
                                    playlists = videoPlaylists,
                                    onPlayVideo = { video -> onPlayVideo(video, favoriteVideos) },
                                    onFavoriteToggle = { id -> videoViewModel.toggleFavorite(id) },
                                    onAddToPlaylist = { pId, vId -> videoViewModel.addVideoToPlaylist(pId, vId) },
                                    onShowDetails = { video -> selectedVideoForDetails = video },
                                    onDeleteVideo = { video -> videoViewModel.deleteVideo(video) }
                                )
                            }
                        }
                        4 -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Video Playlists",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Button(
                                        onClick = { showCreatePlaylistDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.iosSpringPress()
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("New Playlist", fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (videoPlaylists.isEmpty()) {
                                    EmptyStateView(
                                        icon = Icons.Default.PlaylistAdd,
                                        title = "No Video Playlists",
                                        subtitle = "Create custom video playlists to organize your collection"
                                    )
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 192.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(videoPlaylists) { playlist ->
                                            AudityGlassSurface(
                                                onClick = { videoViewModel.selectPlaylist(playlist) },
                                                shape = RoundedCornerShape(18.dp),
                                                tintAlpha = 0.72f,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.PlaylistPlay,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.width(14.dp))

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = playlist.name,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }

                                                    IconButton(onClick = { videoViewModel.deletePlaylist(playlist.id) }) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Delete Playlist",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedVideoForDetails != null) {
        VideoDetailsBottomSheet(
            video = selectedVideoForDetails!!,
            onDismiss = { selectedVideoForDetails = null }
        )
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Create Video Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            videoViewModel.createPlaylist(newPlaylistName.trim())
                            newPlaylistName = ""
                            showCreatePlaylistDialog = false
                        }
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(26.dp)
        )
    }
}

@Composable
private fun VideoListOrGrid(
    videos: List<Video>,
    isGridView: Boolean,
    favoriteVideoIds: List<Long>,
    playlists: List<VideoPlaylist>,
    onPlayVideo: (Video) -> Unit,
    onFavoriteToggle: (Long) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onShowDetails: (Video) -> Unit,
    onDeleteVideo: (Video) -> Unit
) {
    if (isGridView) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 192.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.id }) { video ->
                VideoItemCard(
                    video = video,
                    isFavorite = favoriteVideoIds.contains(video.id),
                    onVideoClick = { onPlayVideo(video) },
                    onFavoriteToggle = { onFavoriteToggle(video.id) },
                    onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, video.id) },
                    onAddToQueue = {},
                    onDeleteVideo = { onDeleteVideo(video) },
                    onShowDetails = { onShowDetails(video) },
                    playlists = playlists
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 192.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.id }) { video ->
                VideoItemRow(
                    video = video,
                    isFavorite = favoriteVideoIds.contains(video.id),
                    onVideoClick = { onPlayVideo(video) },
                    onFavoriteToggle = { onFavoriteToggle(video.id) },
                    onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, video.id) },
                    onAddToQueue = {},
                    onDeleteVideo = { onDeleteVideo(video) },
                    onShowDetails = { onShowDetails(video) },
                    playlists = playlists
                )
            }
        }
    }
}

@Composable
private fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 32.dp, end = 32.dp, bottom = 140.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier.size(74.dp),
            shape = RoundedCornerShape(22.dp),
            accentHighlight = true,
            tintAlpha = 0.78f
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .iosSpringPress()
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
