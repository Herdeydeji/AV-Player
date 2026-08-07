package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Video
import com.example.data.model.VideoFolder
import com.example.data.model.VideoPlaylist
import com.example.ui.components.*
import com.example.ui.viewmodel.VideoSortOrder
import com.example.ui.viewmodel.VideoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosScreen(
    videoViewModel: VideoViewModel,
    onPlayVideo: (Video, List<Video>) -> Unit,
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
    val sortOrder by videoViewModel.sortOrder.collectAsStateWithLifecycle()
    val selectedFolder by videoViewModel.selectedFolder.collectAsStateWithLifecycle()
    val selectedPlaylist by videoViewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val searchQuery by videoViewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by videoViewModel.searchResults.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: All, 1: Folders, 2: Continue Watching, 3: Favorites, 4: Playlists
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearchField by remember { mutableStateOf(false) }
    var selectedVideoForDetails by remember { mutableStateOf<Video?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val tabs = listOf("All Videos", "Folders", "Continue Watching", "Favorites", "Playlists")

    Scaffold(
        modifier = modifier.testTag("videos_screen"),
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (selectedFolder != null || selectedPlaylist != null) {
                        IconButton(onClick = {
                            videoViewModel.selectFolder(null)
                            videoViewModel.selectPlaylist(null)
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }

                    Text(
                        text = selectedFolder?.name ?: selectedPlaylist?.name ?: "Video Library",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { showSearchField = !showSearchField }) {
                            Icon(
                                imageVector = if (showSearchField) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search"
                            )
                        }

                        IconButton(onClick = { videoViewModel.toggleGridView() }) {
                            Icon(
                                imageVector = if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                                contentDescription = "Toggle View"
                            )
                        }

                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.Default.Sort, contentDescription = "Sort")
                            }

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
                    }
                }

                if (showSearchField) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { videoViewModel.setSearchQuery(it) },
                        placeholder = { Text("Search videos by title or folder...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { videoViewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        shape = RoundedCornerShape(24.dp)
                    )
                }

                if (selectedFolder == null && selectedPlaylist == null && searchQuery.isEmpty()) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = 16.dp,
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = {
                                    Text(
                                        text = title,
                                        fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            )
                        }
                    }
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
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (searchQuery.isNotEmpty()) {
                // Search Results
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
                    0 -> { // All Videos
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
                                    subtitle = "No local videos detected on your device. Tap Refresh to scan."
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
                    1 -> { // Folders
                        if (videoFolders.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Default.Folder,
                                title = "No Video Folders",
                                subtitle = "No video folders found on storage"
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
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
                    2 -> { // Continue Watching
                        if (continueWatching.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Default.History,
                                title = "No Progress Saved",
                                subtitle = "Partially watched videos will appear here so you can resume"
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Text(
                                        text = "Continue Watching",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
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
                    3 -> { // Favorites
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
                    4 -> { // Playlists
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("New Playlist")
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
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(videoPlaylists) { playlist ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { videoViewModel.selectPlaylist(playlist) },
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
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
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(16.dp))

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = playlist.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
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
            }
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
            contentPadding = PaddingValues(16.dp),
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
            contentPadding = PaddingValues(16.dp),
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
