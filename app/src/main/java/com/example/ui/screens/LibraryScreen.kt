package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.AudityCanvasBackdrop
import com.example.ui.components.AudityGlassIconButton
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.AuditySheetGrabber
import com.example.ui.components.FolderItemRow
import com.example.ui.components.SongItemRow
import com.example.ui.components.iosSpringPress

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
    favorites: List<Song> = emptyList(),
    downloadedLyrics: List<Lyrics> = emptyList(),
    initialTab: Int = 0,
    isScanning: Boolean = false,
    searchQuery: String = "",
    searchResults: List<Song> = emptyList(),
    onSearchQueryChange: (String) -> Unit = {},
    initialSearchExpanded: Boolean = false,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlayAll: (List<Song>) -> Unit,
    onShuffleAll: (List<Song>) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onCreatePlaylist: (String) -> Unit = {},
    onRenamePlaylist: (Long, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (Long) -> Unit = {},
    onRemoveSongFromPlaylist: (Long, Long) -> Unit = { _, _ -> },
    onAddToQueue: (Song) -> Unit,
    onDeleteSong: ((Song) -> Unit)? = null,
    onRemoveDownloadedLyrics: (Lyrics) -> Unit = {},
    onSortOrderChange: (SortOrder) -> Unit,
    onNavigateToStudio: (() -> Unit)? = null,
    onOpenFileClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearchField by remember(initialSearchExpanded) {
        mutableStateOf(initialSearchExpanded || searchQuery.isNotEmpty())
    }

    var selectedAlbum by remember { mutableStateOf<Album?>(null) }
    var selectedArtist by remember { mutableStateOf<Artist?>(null) }
    var selectedFolder by remember { mutableStateOf<Folder?>(null) }

    val focusManager = LocalFocusManager.current
    val tabs = listOf("Songs", "Albums", "Artists", "Folders", "Playlists", "Lyrics")

    val queryTrimmed = searchQuery.trim().lowercase()
    val filteredAlbums = remember(albums, queryTrimmed) {
        if (queryTrimmed.isEmpty()) albums
        else albums.filter {
            it.name.lowercase().contains(queryTrimmed) ||
                it.artist.lowercase().contains(queryTrimmed)
        }
    }
    val filteredArtists = remember(artists, queryTrimmed) {
        if (queryTrimmed.isEmpty()) artists
        else artists.filter { it.name.lowercase().contains(queryTrimmed) }
    }
    val filteredFolders = remember(folders, queryTrimmed) {
        if (queryTrimmed.isEmpty()) folders
        else folders.filter {
            it.name.lowercase().contains(queryTrimmed) ||
                it.path.lowercase().contains(queryTrimmed)
        }
    }
    val filteredLyrics = remember(downloadedLyrics, queryTrimmed) {
        if (queryTrimmed.isEmpty()) downloadedLyrics
        else downloadedLyrics.filter {
            it.title.lowercase().contains(queryTrimmed) ||
                it.artist.lowercase().contains(queryTrimmed)
        }
    }
    val displayedSongs = if (queryTrimmed.isNotEmpty()) searchResults else songs

    AudityCanvasBackdrop(modifier = modifier.testTag("library_screen")) {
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
                            .padding(start = 20.dp, end = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "COLLECTION",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = "Library",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onOpenFileClick != null) {
                                AudityGlassIconButton(
                                    icon = Icons.Default.FolderOpen,
                                    contentDescription = "Open Audio File",
                                    onClick = onOpenFileClick,
                                    tint = MaterialTheme.colorScheme.primary,
                                    visualSize = 40.dp,
                                    modifier = Modifier.testTag("music_open_file_button")
                                )
                            }

                            AudityGlassIconButton(
                                icon = if (showSearchField) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = if (showSearchField) "Close Search" else "Search Music",
                                active = showSearchField,
                                onClick = {
                                    val next = !showSearchField
                                    showSearchField = next
                                    if (!next && searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                        focusManager.clearFocus()
                                    }
                                },
                                visualSize = 40.dp,
                                modifier = Modifier.testTag("music_search_button")
                            )

                            if (onNavigateToStudio != null) {
                                AudityGlassIconButton(
                                    icon = Icons.Default.Tune,
                                    contentDescription = "Studio Hub & Settings",
                                    onClick = onNavigateToStudio,
                                    visualSize = 40.dp,
                                    modifier = Modifier.testTag("library_studio_button")
                                )
                            }
                        }
                    }

                    // Inline Expandable Frosted Search Bar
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
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = {
                                    Text(
                                        text = "Search songs, albums, artists...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onSearchQueryChange("") },
                                            modifier = Modifier.testTag("music_search_clear_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear search",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("music_search_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // iOS Glass Pill Filter Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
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
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Utility Action Row (Sort & Quick Play / Shuffle) for Track/Catalog tabs
                    if (selectedTab in 0..3) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                AudityGlassSurface(
                                    onClick = { showSortMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    tintAlpha = 0.68f
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                            contentDescription = "Sort",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = sortOrder.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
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
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AudityGlassSurface(
                                    onClick = { onShuffleAll(displayedSongs) },
                                    enabled = displayedSongs.isNotEmpty(),
                                    shape = CircleShape,
                                    tintAlpha = 0.72f,
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("shuffle_all_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shuffle,
                                            contentDescription = "Shuffle All",
                                            tint = if (displayedSongs.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            "Shuffle",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (displayedSongs.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onPlayAll(displayedSongs) },
                                    enabled = displayedSongs.isNotEmpty(),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .iosSpringPress(enabled = displayedSongs.isNotEmpty())
                                        .testTag("play_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Play All",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play All", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isScanning && songs.isNotEmpty()) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            0 -> {
                                if (displayedSongs.isEmpty()) {
                                    if (queryTrimmed.isNotEmpty()) {
                                        MusicSearchEmptyState(query = searchQuery)
                                    } else if (isScanning) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(14.dp)
                                            ) {
                                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                                Text("Scanning music library...", style = MaterialTheme.typography.titleMedium)
                                            }
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.padding(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.MusicOff,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(44.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text("No Tracks Found", style = MaterialTheme.typography.titleLarge)
                                                Text(
                                                    "Add audio files to your device storage to browse them here.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 4.dp,
                                            bottom = 192.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(displayedSongs, key = { it.id }) { song ->
                                            SongItemRow(
                                                song = song,
                                                isPlaying = isPlaying,
                                                isCurrentSong = currentSong?.id == song.id,
                                                onSongClick = { onSongClick(song, displayedSongs) },
                                                onFavoriteToggle = { onFavoriteToggle(song) },
                                                playlists = playlists,
                                                onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, song.id) },
                                                onAddToQueue = { onAddToQueue(song) },
                                                onDeleteSong = onDeleteSong?.let { { it(song) } },
                                                showFavoriteIcon = false
                                            )
                                        }
                                    }
                                }
                            }
                            1 -> {
                                if (filteredAlbums.isEmpty()) {
                                    if (queryTrimmed.isNotEmpty()) {
                                        MusicSearchEmptyState(query = searchQuery)
                                    } else if (isScanning) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                        }
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Icon(Icons.Default.Album, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text("No Albums Found", style = MaterialTheme.typography.titleLarge)
                                            }
                                        }
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(2),
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 192.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(filteredAlbums, key = { it.name }) { album ->
                                            AlbumCard(
                                                album = album,
                                                onAlbumClick = { selectedAlbum = album }
                                            )
                                        }
                                    }
                                }
                            }
                            2 -> {
                                if (filteredArtists.isEmpty() && queryTrimmed.isNotEmpty()) {
                                    MusicSearchEmptyState(query = searchQuery)
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 192.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(filteredArtists, key = { it.name }) { artist ->
                                            ArtistCard(
                                                artist = artist,
                                                onArtistClick = { selectedArtist = artist }
                                            )
                                        }
                                    }
                                }
                            }
                            3 -> {
                                if (filteredFolders.isEmpty() && queryTrimmed.isNotEmpty()) {
                                    MusicSearchEmptyState(query = searchQuery)
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 192.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(filteredFolders, key = { it.path }) { folder ->
                                            FolderItemRow(
                                                folder = folder,
                                                onFolderClick = { selectedFolder = folder }
                                            )
                                        }
                                    }
                                }
                            }
                            4 -> {
                                PlaylistsTabContent(
                                    favorites = favorites,
                                    playlists = playlists,
                                    currentSong = currentSong,
                                    isPlaying = isPlaying,
                                    onCreatePlaylist = onCreatePlaylist,
                                    onRenamePlaylist = onRenamePlaylist,
                                    onDeletePlaylist = onDeletePlaylist,
                                    onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
                                    onSongClick = onSongClick,
                                    onFavoriteToggle = onFavoriteToggle,
                                    onAddToPlaylist = onAddToPlaylist,
                                    onAddToQueue = onAddToQueue,
                                    onDeleteSong = onDeleteSong
                                )
                            }
                            5 -> {
                                if (filteredLyrics.isEmpty()) {
                                    if (queryTrimmed.isNotEmpty()) {
                                        MusicSearchEmptyState(query = searchQuery)
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                                modifier = Modifier.padding(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CloudDownload,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(48.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "No Offline Lyrics Saved",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Save synced lyrics from Now Playing to keep them available offline.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 192.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(filteredLyrics, key = { it.trackKey }) { lyrics ->
                                            AudityGlassSurface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(18.dp),
                                                tintAlpha = 0.72f
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = MaterialTheme.colorScheme.primaryContainer,
                                                            modifier = Modifier.size(44.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = Icons.Outlined.DownloadDone,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                                )
                                                            }
                                                        }

                                                        Column {
                                                            Text(
                                                                text = lyrics.title,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = "${lyrics.artist} • ${if (lyrics.isSynced) "Synced" else "Plain"} (${lyrics.provider})",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        val matchingSong = songs.find {
                                                            it.id == lyrics.songId ||
                                                                (it.title.equals(lyrics.title, ignoreCase = true) &&
                                                                    it.artist.equals(lyrics.artist, ignoreCase = true))
                                                        }
                                                        if (matchingSong != null) {
                                                            IconButton(onClick = { onSongClick(matchingSong, songs) }) {
                                                                Icon(
                                                                    imageVector = Icons.Default.PlayArrow,
                                                                    contentDescription = "Play & View Offline Lyrics",
                                                                    tint = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        }

                                                        IconButton(onClick = { onRemoveDownloadedLyrics(lyrics) }) {
                                                            Icon(
                                                                imageVector = Icons.Default.DeleteOutline,
                                                                contentDescription = "Remove offline lyrics",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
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
    }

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

@Composable
private fun MusicSearchEmptyState(query: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SearchOff,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "No matches found",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Nothing in your music library matched \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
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
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { AuditySheetGrabber() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f)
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = {
                        if (songs.isNotEmpty()) {
                            onSongClick(songs.first(), songs)
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.iosSpringPress()
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play All")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
