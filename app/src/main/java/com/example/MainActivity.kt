package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ThemeMode
import com.example.transfer.ui.FileTransferScreen
import com.example.transfer.viewmodel.FileTransferViewModel
import com.example.ui.components.MiniPlayer
import com.example.ui.components.OnboardingTourOverlay
import com.example.ui.components.PermissionHandler
import androidx.compose.material.icons.filled.Movie
import com.example.data.model.Video
import com.example.ui.screens.*
import com.example.ui.viewmodel.VideoViewModel
import com.example.ui.theme.AudityTheme
import com.example.ui.viewmodel.MusicViewModel

class MainActivity : ComponentActivity() {
    private lateinit var musicViewModel: MusicViewModel
    private lateinit var videoViewModel: VideoViewModel

    private val songDeleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            musicViewModel.confirmDeleteSong()
        } else {
            musicViewModel.clearPendingSongToDelete()
        }
    }

    private val videoDeleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            videoViewModel.confirmDeleteVideo()
        } else {
            videoViewModel.clearPendingVideoToDelete()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        musicViewModel = androidx.lifecycle.ViewModelProvider(this)[MusicViewModel::class.java]
        videoViewModel = androidx.lifecycle.ViewModelProvider(this)[VideoViewModel::class.java]
        enableEdgeToEdge()
        setContent {
            val themeMode by musicViewModel.themeMode.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                musicViewModel.deleteSongIntent.collectLatest { pendingIntent ->
                    val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                    songDeleteLauncher.launch(intentSenderRequest)
                }
            }

            LaunchedEffect(Unit) {
                videoViewModel.deleteVideoIntent.collectLatest { pendingIntent ->
                    val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                    videoDeleteLauncher.launch(intentSenderRequest)
                }
            }

            val isDarkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            var isSplashFinished by remember { mutableStateOf(false) }

            AudityTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!isSplashFinished) {
                        SplashScreen(
                            onSplashFinished = { isSplashFinished = true }
                        )
                    } else {
                        PermissionHandler(
                            onPermissionGranted = { granted ->
                                musicViewModel.setPermissionGranted(granted)
                                videoViewModel.setPermissionGranted(granted)
                            }
                        ) {
                            AudityMainApp(viewModel = musicViewModel, videoViewModel = videoViewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudityMainApp(viewModel: MusicViewModel, videoViewModel: VideoViewModel) {
    val context = LocalContext.current
    val transferViewModel: FileTransferViewModel = viewModel()

    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()

    val rawVideos by videoViewModel.rawVideos.collectAsStateWithLifecycle()
    val recentlyPlayedVideos by videoViewModel.recentlyPlayedVideos.collectAsStateWithLifecycle()
    val continueWatchingVideos by videoViewModel.continueWatching.collectAsStateWithLifecycle()
    val isVideoScanning by videoViewModel.isScanning.collectAsStateWithLifecycle()

    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val playbackPosition by viewModel.playbackPosition.collectAsStateWithLifecycle()
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val shuffleModeEnabled by viewModel.shuffleModeEnabled.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val playerError by viewModel.playerError.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val activeLyricLineIndex by viewModel.activeLyricLineIndex.collectAsStateWithLifecycle()
    val downloadedLyrics by viewModel.downloadedLyrics.collectAsStateWithLifecycle()
    val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()

    // Vault & Status States
    val vaultPin by viewModel.vaultPin.collectAsStateWithLifecycle()
    val vaultSongIds by viewModel.vaultSongIds.collectAsStateWithLifecycle()
    val vaultVideoIds by viewModel.vaultVideoIds.collectAsStateWithLifecycle()
    val myStatusText by viewModel.myStatusText.collectAsStateWithLifecycle()
    val allSongs by viewModel.allSongs.collectAsStateWithLifecycle()
    val allVideos by videoViewModel.allVideos.collectAsStateWithLifecycle()
    val statusItems by viewModel.statusItems.collectAsStateWithLifecycle()

    // Audio Enhancement States
    val audioEnhancementEnabled by viewModel.audioEnhancementEnabled.collectAsStateWithLifecycle()
    val enhancementStrength by viewModel.enhancementStrength.collectAsStateWithLifecycle()
    val equalizerPreset by viewModel.equalizerPreset.collectAsStateWithLifecycle()
    val bassBoostEnabled by viewModel.bassBoostEnabled.collectAsStateWithLifecycle()
    val vocalClarityEnabled by viewModel.vocalClarityEnabled.collectAsStateWithLifecycle()
    val loudnessEnabled by viewModel.loudnessEnabled.collectAsStateWithLifecycle()
    val stereoBalance by viewModel.stereoBalance.collectAsStateWithLifecycle()
    val monoEnabled by viewModel.monoEnabled.collectAsStateWithLifecycle()
    val preampGain by viewModel.preampGain.collectAsStateWithLifecycle()
    val eqBands by viewModel.eqBands.collectAsStateWithLifecycle()

    var currentScreen by remember { mutableStateOf("home") }
    var libraryTab by remember { mutableIntStateOf(0) }
    var showNowPlayingScreen by remember { mutableStateOf(false) }
    var activeVideoPlayback by remember { mutableStateOf<Pair<Video, List<Video>>?>(null) }
    var showOnboardingTour by remember { mutableStateOf(false) }

    LaunchedEffect(hasCompletedOnboarding) {
        if (!hasCompletedOnboarding) {
            showOnboardingTour = true
        }
    }

    LaunchedEffect(playerError) {
        playerError?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            viewModel.clearPlayerError()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                if (currentScreen in listOf("home", "library", "videos", "playlists", "search") && activeVideoPlayback == null) {
                    Column {
                        // Mini Player
                        if (currentSong != null) {
                            MiniPlayer(
                                song = currentSong,
                                isPlaying = isPlaying,
                                playbackPosition = playbackPosition,
                                duration = duration,
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onSkipNext = { viewModel.skipToNext() },
                                onExpand = { showNowPlayingScreen = true }
                            )
                        }

                        // Bottom Navigation Bar
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.testTag("bottom_navigation_bar")
                        ) {
                            NavigationBarItem(
                                selected = currentScreen == "home",
                                onClick = { currentScreen = "home" },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                                label = { Text("Home") },
                                modifier = Modifier.testTag("nav_home")
                            )
                            NavigationBarItem(
                                selected = currentScreen == "library",
                                onClick = { currentScreen = "library" },
                                icon = { Icon(Icons.Default.LibraryMusic, contentDescription = "Music") },
                                label = { Text("Music") },
                                modifier = Modifier.testTag("nav_library")
                            )
                            NavigationBarItem(
                                selected = currentScreen == "videos",
                                onClick = { currentScreen = "videos" },
                                icon = { Icon(Icons.Default.Movie, contentDescription = "Videos") },
                                label = { Text("Videos") },
                                modifier = Modifier.testTag("nav_videos")
                            )
                            NavigationBarItem(
                                selected = currentScreen == "playlists",
                                onClick = { currentScreen = "playlists" },
                                icon = { Icon(Icons.Default.QueueMusic, contentDescription = "Playlists") },
                                label = { Text("Playlists") },
                                modifier = Modifier.testTag("nav_playlists")
                            )
                            NavigationBarItem(
                                selected = currentScreen == "search",
                                onClick = { currentScreen = "search" },
                                icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                                label = { Text("Search") },
                                modifier = Modifier.testTag("nav_search")
                            )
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
                when (currentScreen) {
                    "home" -> HomeScreen(
                        recentlyPlayed = recentlyPlayed,
                        recentlyAdded = songs,
                        videos = rawVideos,
                        recentlyPlayedVideos = recentlyPlayedVideos,
                        continueWatching = continueWatchingVideos,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isScanning = isScanning,
                        isVideoScanning = isVideoScanning,
                        playlists = playlists,
                        allSongs = songs,
                        favorites = favorites,
                        onSongClick = { song, list -> viewModel.playSong(song, list) },
                        onVideoClick = { video, list ->
                            if (isPlaying) {
                                viewModel.togglePlayPause()
                            }
                            activeVideoPlayback = Pair(video, list)
                        },
                        onFavoriteToggle = { song -> viewModel.toggleFavorite(song) },
                        onAddToPlaylist = { pId, sId -> viewModel.addSongToPlaylist(pId, sId) },
                        onAddToQueue = { song -> viewModel.addToQueue(song) },
                        onDeleteSong = { song -> viewModel.deleteSong(song) },
                        onNavigateToCategory = { category ->
                            when (category) {
                                "videos" -> currentScreen = "videos"
                                "favorites" -> currentScreen = "playlists"
                                "vault" -> currentScreen = "vault"
                                "recent" -> {
                                    libraryTab = 0
                                    currentScreen = "library"
                                }
                                "search" -> currentScreen = "search"
                                else -> {
                                    libraryTab = when (category) {
                                        "songs" -> 0
                                        "albums" -> 1
                                        "artists" -> 2
                                        "folders" -> 3
                                        else -> 0
                                    }
                                    currentScreen = "library"
                                }
                            }
                        },
                        onNavigateToSettings = { currentScreen = "settings" },
                        onNavigateToSearch = { currentScreen = "search" },
                        onNavigateToTransfer = { currentScreen = "transfer" },
                        onScanMusic = {
                            viewModel.rescanMusic()
                            videoViewModel.scanVideos()
                        },
                        onStartTour = { showOnboardingTour = true },
                        myStatusText = myStatusText,
                        onUpdateStatusText = { viewModel.setMyStatusText(it) },
                        statusItems = statusItems,
                        onAddStatusItem = { text, title, sId -> viewModel.addStatusItem(text, title, sId) },
                        onDeleteStatusItem = { id -> viewModel.deleteStatusItem(id) },
                        onPlaySong = { song -> viewModel.playSong(song, songs) },
                        vaultPin = vaultPin
                    )

                    "library" -> LibraryScreen(
                        songs = songs,
                        albums = albums,
                        artists = artists,
                        folders = folders,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        sortOrder = sortOrder,
                        playlists = playlists,
                        downloadedLyrics = downloadedLyrics,
                        initialTab = libraryTab,
                        isScanning = isScanning,
                        onSongClick = { song, list -> viewModel.playSong(song, list) },
                        onPlayAll = { list -> viewModel.playAll(list) },
                        onShuffleAll = { list -> viewModel.shuffleAll(list) },
                        onFavoriteToggle = { song -> viewModel.toggleFavorite(song) },
                        onAddToPlaylist = { pId, sId -> viewModel.addSongToPlaylist(pId, sId) },
                        onAddToQueue = { song -> viewModel.addToQueue(song) },
                        onDeleteSong = { song -> viewModel.deleteSong(song) },
                        onRemoveDownloadedLyrics = { lyrics -> viewModel.removeDownloadedLyrics(lyrics) },
                        onSortOrderChange = { order -> viewModel.setSortOrder(order) },
                        onNavigateToTransfer = { currentScreen = "transfer" }
                    )

                    "videos" -> VideosScreen(
                        videoViewModel = videoViewModel,
                        onPlayVideo = { video, list ->
                            if (isPlaying) {
                                viewModel.togglePlayPause()
                            }
                            activeVideoPlayback = Pair(video, list)
                        }
                    )

                    "playlists" -> PlaylistsScreen(
                        favorites = favorites,
                        playlists = playlists,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                        onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                        onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                        onRemoveSongFromPlaylist = { pId, sId -> viewModel.removeSongFromPlaylist(pId, sId) },
                        onSongClick = { song, list -> viewModel.playSong(song, list) },
                        onFavoriteToggle = { song -> viewModel.toggleFavorite(song) },
                        onAddToPlaylist = { pId, sId -> viewModel.addSongToPlaylist(pId, sId) },
                        onAddToQueue = { song -> viewModel.addToQueue(song) },
                        onDeleteSong = { song -> viewModel.deleteSong(song) }
                    )

                    "search" -> SearchScreen(
                        searchQuery = searchQuery,
                        searchResults = searchResults,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        playlists = playlists,
                        onQueryChange = { query -> viewModel.updateSearchQuery(query) },
                        onSongClick = { song, list -> viewModel.playSong(song, list) },
                        onFavoriteToggle = { song -> viewModel.toggleFavorite(song) },
                        onAddToPlaylist = { pId, sId -> viewModel.addSongToPlaylist(pId, sId) },
                        onAddToQueue = { song -> viewModel.addToQueue(song) },
                        onDeleteSong = { song -> viewModel.deleteSong(song) }
                    )

                    "settings" -> {
                        SettingsScreen(
                            themeMode = themeMode,
                            sortOrder = sortOrder,
                            isScanning = isScanning,
                            onThemeModeChange = { mode -> viewModel.setThemeMode(mode) },
                            onSortOrderChange = { order -> viewModel.setSortOrder(order) },
                            onRescanMusic = { viewModel.rescanMusic() },
                            onNavigateBack = { currentScreen = "home" },
                            audioEnhancementEnabled = audioEnhancementEnabled,
                            enhancementStrength = enhancementStrength,
                            equalizerPreset = equalizerPreset,
                            bassBoostEnabled = bassBoostEnabled,
                            vocalClarityEnabled = vocalClarityEnabled,
                            loudnessEnabled = loudnessEnabled,
                            stereoBalance = stereoBalance,
                            monoEnabled = monoEnabled,
                            preampGain = preampGain,
                            eqBands = eqBands,
                            onAudioEnhancementEnabledChange = { viewModel.setAudioEnhancementEnabled(it) },
                            onEnhancementStrengthChange = { viewModel.setEnhancementStrength(it) },
                            onEqualizerPresetChange = { viewModel.setEqualizerPreset(it) },
                            onBassBoostEnabledChange = { viewModel.setBassBoostEnabled(it) },
                            onVocalClarityEnabledChange = { viewModel.setVocalClarityEnabled(it) },
                            onLoudnessEnabledChange = { viewModel.setLoudnessEnabled(it) },
                            onStereoBalanceChange = { viewModel.setStereoBalance(it) },
                            onMonoEnabledChange = { viewModel.setMonoEnabled(it) },
                            onPreampGainChange = { viewModel.setPreampGain(it) },
                            onEqBandsChange = { viewModel.setEqBands(it) },
                            onResetAudioSettings = { viewModel.resetAudioSettings() },
                            onReplayOnboarding = { showOnboardingTour = true }
                        )
                    }
                    "transfer" -> {
                        FileTransferScreen(
                            viewModel = transferViewModel,
                            songs = songs,
                            videos = rawVideos,
                            onNavigateBack = { currentScreen = "home" },
                            onCompleteRescanMedia = {
                                viewModel.rescanMusic()
                                videoViewModel.scanVideos()
                            }
                        )
                    }
                    "vault" -> {
                        AudityVaultScreen(
                            vaultSongIds = vaultSongIds,
                            vaultVideoIds = vaultVideoIds,
                            currentPin = vaultPin,
                            allSongs = allSongs,
                            allVideos = allVideos,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onSongClick = { song, list -> viewModel.playSong(song, list) },
                            onVideoClick = { video, list ->
                                if (isPlaying) {
                                    viewModel.togglePlayPause()
                                }
                                activeVideoPlayback = Pair(video, list)
                            },
                            onToggleSongVault = { songId -> viewModel.toggleSongVault(songId) },
                            onToggleVideoVault = { videoId -> viewModel.toggleVideoVault(videoId) },
                            onChangePin = { newPin -> viewModel.setVaultPin(newPin) },
                            onNavigateBack = { currentScreen = "home" }
                        )
                    }
            }
        }
    }

        // Full Screen Video Player
        if (activeVideoPlayback != null) {
            VideoPlayerScreen(
                video = activeVideoPlayback!!.first,
                playlist = activeVideoPlayback!!.second,
                videoViewModel = videoViewModel,
                onBackClick = {
                    videoViewModel.brightnessController.detach(context as? ComponentActivity)
                    activeVideoPlayback = null
                }
            )
        }

        // Expanded Full Screen Now Playing Sheet
        AnimatedVisibility(
            visible = showNowPlayingScreen && currentSong != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            NowPlayingScreen(
                song = currentSong,
                isPlaying = isPlaying,
                playbackPosition = playbackPosition,
                duration = duration,
                shuffleModeEnabled = shuffleModeEnabled,
                repeatMode = repeatMode,
                queue = queue,
                lyricsState = lyricsState,
                activeLyricLineIndex = activeLyricLineIndex,
                onDismiss = { showNowPlayingScreen = false },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSeekTo = { pos -> viewModel.seekTo(pos) },
                onSkipNext = { viewModel.skipToNext() },
                onSkipPrevious = { viewModel.skipToPrevious() },
                onToggleShuffle = { viewModel.toggleShuffle() },
                onToggleRepeat = { viewModel.toggleRepeat() },
                onToggleFavorite = { song -> viewModel.toggleFavorite(song) },
                onRemoveFromQueue = { idx -> viewModel.removeFromQueue(idx) },
                onClearQueue = { viewModel.clearQueue() },
                onDownloadLyrics = { lyrics -> viewModel.downloadLyrics(lyrics) },
                onRemoveDownloadedLyrics = { lyrics -> viewModel.removeDownloadedLyrics(lyrics) },
                onRefreshLyrics = { viewModel.retryLyrics() },
                onSearchLyricsManually = { title, artist -> viewModel.searchLyricsManually(queryTitle = title, queryArtist = artist) }
            )
        }

        // Interactive First-Run Onboarding Tour Overlay
        AnimatedVisibility(
            visible = showOnboardingTour,
            enter = fadeIn(animationSpec = tween(300)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(animationSpec = tween(220)) + scaleOut(targetScale = 0.92f)
        ) {
            OnboardingTourOverlay(
                onFinishTour = {
                    viewModel.setHasCompletedOnboarding(true)
                    showOnboardingTour = false
                },
                onSkipTour = {
                    viewModel.setHasCompletedOnboarding(true)
                    showOnboardingTour = false
                },
                onNavigateToTab = { tab ->
                    currentScreen = tab
                }
            )
        }
    }
}
