package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.ui.components.AudityCanvasBackdrop
import com.example.ui.components.AudityGlassIconButton
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.AuditySheetGrabber
import com.example.ui.components.SongItemRow
import com.example.ui.components.iosSpringPress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    favorites: List<Song>,
    playlists: List<Playlist>,
    currentSong: Song?,
    isPlaying: Boolean,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onDeleteSong: ((Song) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var renameText by remember { mutableStateOf("") }

    AudityCanvasBackdrop(modifier = modifier.testTag("playlists_screen")) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "COLLECTIONS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = "Playlists",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    AudityGlassIconButton(
                        icon = Icons.Default.Add,
                        contentDescription = "Create Playlist",
                        active = true,
                        onClick = { showCreateDialog = true },
                        visualSize = 42.dp,
                        iconSize = 22.dp,
                        modifier = Modifier.testTag("create_playlist_header_button")
                    )
                }
            }
        ) { innerPadding ->
            PlaylistsListContent(
                favorites = favorites,
                playlists = playlists,
                onSelectPlaylist = { selectedPlaylist = it },
                onShowCreateDialog = { showCreateDialog = true },
                onStartRename = { playlist ->
                    playlistToRename = playlist
                    renameText = playlist.name
                },
                onDeletePlaylist = onDeletePlaylist,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }

    PlaylistsModalsHost(
        showCreateDialog = showCreateDialog,
        newPlaylistName = newPlaylistName,
        onNewPlaylistNameChange = { newPlaylistName = it },
        onDismissCreate = { showCreateDialog = false },
        onConfirmCreate = {
            if (newPlaylistName.isNotBlank()) {
                onCreatePlaylist(newPlaylistName.trim())
                newPlaylistName = ""
                showCreateDialog = false
            }
        },
        playlistToRename = playlistToRename,
        renameText = renameText,
        onRenameTextChange = { renameText = it },
        onDismissRename = { playlistToRename = null },
        onConfirmRename = { playlist ->
            if (renameText.isNotBlank()) {
                onRenamePlaylist(playlist.id, renameText.trim())
                playlistToRename = null
            }
        },
        selectedPlaylist = selectedPlaylist,
        onDismissSelected = { selectedPlaylist = null },
        playlists = playlists,
        currentSong = currentSong,
        isPlaying = isPlaying,
        onSongClick = onSongClick,
        onFavoriteToggle = onFavoriteToggle,
        onAddToPlaylist = onAddToPlaylist,
        onAddToQueue = onAddToQueue,
        onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
        onDeleteSong = onDeleteSong
    )
}

@Composable
fun PlaylistsTabContent(
    favorites: List<Song>,
    playlists: List<Playlist>,
    currentSong: Song?,
    isPlaying: Boolean,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onDeleteSong: ((Song) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var renameText by remember { mutableStateOf("") }

    PlaylistsListContent(
        favorites = favorites,
        playlists = playlists,
        onSelectPlaylist = { selectedPlaylist = it },
        onShowCreateDialog = { showCreateDialog = true },
        onStartRename = { playlist ->
            playlistToRename = playlist
            renameText = playlist.name
        },
        onDeletePlaylist = onDeletePlaylist,
        modifier = modifier.fillMaxSize()
    )

    PlaylistsModalsHost(
        showCreateDialog = showCreateDialog,
        newPlaylistName = newPlaylistName,
        onNewPlaylistNameChange = { newPlaylistName = it },
        onDismissCreate = { showCreateDialog = false },
        onConfirmCreate = {
            if (newPlaylistName.isNotBlank()) {
                onCreatePlaylist(newPlaylistName.trim())
                newPlaylistName = ""
                showCreateDialog = false
            }
        },
        playlistToRename = playlistToRename,
        renameText = renameText,
        onRenameTextChange = { renameText = it },
        onDismissRename = { playlistToRename = null },
        onConfirmRename = { playlist ->
            if (renameText.isNotBlank()) {
                onRenamePlaylist(playlist.id, renameText.trim())
                playlistToRename = null
            }
        },
        selectedPlaylist = selectedPlaylist,
        onDismissSelected = { selectedPlaylist = null },
        playlists = playlists,
        currentSong = currentSong,
        isPlaying = isPlaying,
        onSongClick = onSongClick,
        onFavoriteToggle = onFavoriteToggle,
        onAddToPlaylist = onAddToPlaylist,
        onAddToQueue = onAddToQueue,
        onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
        onDeleteSong = onDeleteSong
    )
}

@Composable
private fun PlaylistsListContent(
    favorites: List<Song>,
    playlists: List<Playlist>,
    onSelectPlaylist: (Playlist) -> Unit,
    onShowCreateDialog: () -> Unit,
    onStartRename: (Playlist) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
            LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 192.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // FAVORITES GLASS HERO CARD
                item {
                    AudityGlassSurface(
                        onClick = {
                            onSelectPlaylist(
                                Playlist(
                                    id = -1L,
                                    name = "Favorites",
                                    songCount = favorites.size,
                                    songs = favorites
                                )
                            )
                        },
                        shape = RoundedCornerShape(22.dp),
                        accentHighlight = true,
                        tintAlpha = 0.80f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("favorites_playlist_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Favorites",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${favorites.size} songs • Auto-updated",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // USER CREATED PLAYLISTS HEADER
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Your Playlists",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        TextButton(
                            onClick = onShowCreateDialog,
                            modifier = Modifier.iosSpringPress(pressedScale = 0.94f)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Playlist", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (playlists.isEmpty()) {
                    item {
                        AudityGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            tintAlpha = 0.72f
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlaylistAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(38.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "No Playlists Created Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Create playlists to organize your favorite tracks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(playlists, key = { it.id }) { playlist ->
                        var showItemMenu by remember { mutableStateOf(false) }

                        AudityGlassSurface(
                            onClick = { onSelectPlaylist(playlist) },
                            shape = RoundedCornerShape(18.dp),
                            tintAlpha = 0.72f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("playlist_item_${playlist.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QueueMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${playlist.songCount} songs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Box {
                                    IconButton(onClick = { showItemMenu = true }) {
                                        Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Options")
                                    }

                                    DropdownMenu(
                                        expanded = showItemMenu,
                                        onDismissRequest = { showItemMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename") },
                                            onClick = {
                                                showItemMenu = false
                                                onStartRename(playlist)
                                            },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete") },
                                            onClick = {
                                                showItemMenu = false
                                                onDeletePlaylist(playlist.id)
                                            },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistsModalsHost(
    showCreateDialog: Boolean,
    newPlaylistName: String,
    onNewPlaylistNameChange: (String) -> Unit,
    onDismissCreate: () -> Unit,
    onConfirmCreate: () -> Unit,
    playlistToRename: Playlist?,
    renameText: String,
    onRenameTextChange: (String) -> Unit,
    onDismissRename: () -> Unit,
    onConfirmRename: (Playlist) -> Unit,
    selectedPlaylist: Playlist?,
    onDismissSelected: () -> Unit,
    playlists: List<Playlist>,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song, List<Song>) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onAddToPlaylist: (Long, Long) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    onDeleteSong: ((Song) -> Unit)?
) {
    // CREATE PLAYLIST DIALOG
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = onDismissCreate,
            title = { Text("Create New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = onNewPlaylistNameChange,
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_playlist_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmCreate,
                    modifier = Modifier
                        .iosSpringPress()
                        .testTag("create_playlist_confirm_button")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCreate) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(26.dp)
        )
    }

    // RENAME PLAYLIST DIALOG
    playlistToRename?.let { playlist ->
        AlertDialog(
            onDismissRequest = onDismissRename,
            title = { Text("Rename Playlist") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = onRenameTextChange,
                    label = { Text("New Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmRename(playlist) },
                    modifier = Modifier.iosSpringPress()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRename) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(26.dp)
        )
    }

    // PLAYLIST DETAIL BOTTOM SHEET
    selectedPlaylist?.let { playlist ->
        ModalBottomSheet(
            onDismissRequest = onDismissSelected,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { AuditySheetGrabber() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
            tonalElevation = 0.dp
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
                            text = playlist.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${playlist.songs.size} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (playlist.songs.isNotEmpty()) {
                        Button(
                            onClick = { onSongClick(playlist.songs.first(), playlist.songs) },
                            shape = CircleShape,
                            modifier = Modifier.iosSpringPress()
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (playlist.songs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No songs in this playlist yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(playlist.songs, key = { it.id }) { song ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SongItemRow(
                                        song = song,
                                        isPlaying = isPlaying,
                                        isCurrentSong = currentSong?.id == song.id,
                                        onSongClick = { onSongClick(song, playlist.songs) },
                                        onFavoriteToggle = { onFavoriteToggle(song) },
                                        playlists = playlists,
                                        onAddToPlaylist = { pId -> onAddToPlaylist(pId, song.id) },
                                        onAddToQueue = { onAddToQueue(song) },
                                        onDeleteSong = onDeleteSong?.let { { it(song) } }
                                    )
                                }

                                if (playlist.id != -1L) {
                                    IconButton(
                                        onClick = { onRemoveSongFromPlaylist(playlist.id, song.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RemoveCircleOutline,
                                            contentDescription = "Remove from playlist",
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
