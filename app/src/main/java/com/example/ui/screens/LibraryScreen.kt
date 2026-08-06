package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.FolderItemRow
import com.example.ui.components.SongItemRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    songs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
    folders: List<Folder>,
    currentSong: Song?,
    isPlaying: Boolean,
    sortOrder: SortOrder,
    playlists: List<Playlist>,
    initialTab: Int = 0,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffleAll: (List<Song>) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onDeleteSong: ((Song) -> Unit)? = null,
    onSortOrderChange: (SortOrder) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showSortMenu by remember { mutableStateOf(false) }

    var selectedAlbum by remember { mutableStateOf<Album?>(null) }
    var selectedArtist by remember { mutableStateOf<Artist?>(null) }
    var selectedFolder by remember { mutableStateOf<Folder?>(null) }

    val tabs = listOf("Songs", "Albums", "Artists", "Folders")

    Scaffold(
        modifier = modifier.testTag("library_screen"),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Text(
                    text = "Music Library",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Segmented Row
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 16.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                    divider = {}
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }

                // Control Bar (Sort & Quick Actions)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showSortMenu = true }) {
                        Icon(imageVector = Icons.Default.Sort, contentDescription = "Sort")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sort: ${sortOrder.displayName}")
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.displayName) },
                                onClick = {
                                    onSortOrderChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { onShuffleAll(songs) },
                            modifier = Modifier.testTag("shuffle_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Shuffle All",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onPlayAll(songs) },
                            modifier = Modifier.testTag("play_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play All",
                                tint = MaterialTheme.colorScheme.primary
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
            when (selectedTab) {
                0 -> {
                    // SONGS TAB
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(songs, key = { it.id }) { song ->
                            SongItemRow(
                                song = song,
                                isPlaying = isPlaying,
                                isCurrentSong = currentSong?.id == song.id,
                                onSongClick = { onSongClick(song, songs) },
                                onFavoriteToggle = { onFavoriteToggle(song) },
                                playlists = playlists,
                                onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, song.id) },
                                onAddToQueue = { onAddToQueue(song) },
                                onDeleteSong = onDeleteSong?.let { { it(song) } }
                            )
                        }
                    }
                }
                1 -> {
                    // ALBUMS TAB
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(albums, key = { it.name }) { album ->
                            AlbumCard(
                                album = album,
                                onAlbumClick = { selectedAlbum = album }
                            )
                        }
                    }
                }
                2 -> {
                    // ARTISTS TAB
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(artists, key = { it.name }) { artist ->
                            ArtistCard(
                                artist = artist,
                                onArtistClick = { selectedArtist = artist }
                            )
                        }
                    }
                }
                3 -> {
                    // FOLDERS TAB
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(folders, key = { it.path }) { folder ->
                            FolderItemRow(
                                folder = folder,
                                onFolderClick = { selectedFolder = folder }
                            )
                        }
                    }
                }
            }
        }
    }

    // ALBUM DETAIL DIALOG / SHEET
    selectedAlbum?.let { album ->
        CategoryDetailSheet(
            title = album.name,
            subtitle = album.artist,
            songs = album.songs,
            currentSong = currentSong,
            isPlaying = isPlaying,
            onDismiss = { selectedAlbum = null },
            onSongClick = onSongClick,
            onFavoriteToggle = onFavoriteToggle,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onDeleteSong = onDeleteSong
        )
    }

    // ARTIST DETAIL DIALOG / SHEET
    selectedArtist?.let { artist ->
        CategoryDetailSheet(
            title = artist.name,
            subtitle = "${artist.songCount} Songs",
            songs = artist.songs,
            currentSong = currentSong,
            isPlaying = isPlaying,
            onDismiss = { selectedArtist = null },
            onSongClick = onSongClick,
            onFavoriteToggle = onFavoriteToggle,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onDeleteSong = onDeleteSong
        )
    }

    // FOLDER DETAIL DIALOG / SHEET
    selectedFolder?.let { folder ->
        CategoryDetailSheet(
            title = folder.name,
            subtitle = folder.path,
            songs = folder.songs,
            currentSong = currentSong,
            isPlaying = isPlaying,
            onDismiss = { selectedFolder = null },
            onSongClick = onSongClick,
            onFavoriteToggle = onFavoriteToggle,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onDeleteSong = onDeleteSong
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailSheet(
    title: String,
    subtitle: String,
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    playlists: List<Playlist>,
    onAddToPlaylist: (Long, Long) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onDeleteSong: ((Song) -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        if (songs.isNotEmpty()) {
                            onSongClick(songs.first(), songs)
                        }
                    },
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play All")
                }
            }

            HorizontalDivider()

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(songs, key = { it.id }) { song ->
                    SongItemRow(
                        song = song,
                        isPlaying = isPlaying,
                        isCurrentSong = currentSong?.id == song.id,
                        onSongClick = { onSongClick(song, songs) },
                        onFavoriteToggle = { onFavoriteToggle(song) },
                        playlists = playlists,
                        onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, song.id) },
                        onAddToQueue = { onAddToQueue(song) },
                        onDeleteSong = onDeleteSong?.let { { it(song) } }
                    )
                }
            }
        }
    }
}
