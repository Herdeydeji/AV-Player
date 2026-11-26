package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ThemeMode
import com.example.data.model.Video
import com.example.media.AudityMediaEngine
import com.example.media.OpenedMedia
import com.example.transfer.ui.FileTransferScreen
import com.example.transfer.viewmodel.FileTransferViewModel
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.InlineDockMiniPlayer
import com.example.ui.components.PermissionHandler
import com.example.ui.components.iosSpringPress
import com.example.ui.components.isAudityDarkSurface
import com.example.ui.screens.*
import com.example.ui.theme.AudityTheme
import com.example.ui.viewmodel.MusicViewModel
import com.example.ui.viewmodel.VideoViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    private lateinit var musicViewModel: MusicViewModel
    private lateinit var videoViewModel: VideoViewModel
    private val pendingExternalMediaState = MutableStateFlow<Pair<Uri, String?>?>(null)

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

    private fun extractMediaFromIntent(intent: Intent?): Pair<Uri, String?>? {
        if (intent == null) return null
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
        return uri?.let { it to intent.type }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractMediaFromIntent(intent)?.let { mediaPair ->
            pendingExternalMediaState.value = mediaPair
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        musicViewModel = androidx.lifecycle.ViewModelProvider(this)[MusicViewModel::class.java]
        videoViewModel = androidx.lifecycle.ViewModelProvider(this)[VideoViewModel::class.java]
        val initialExternalMedia = extractMediaFromIntent(intent)
        if (initialExternalMedia != null) {
            pendingExternalMediaState.value = initialExternalMedia
        }
        enableEdgeToEdge()
        setContent {
            val themeMode by musicViewModel.themeMode.collectAsStateWithLifecycle()
            val pendingExternalMedia by pendingExternalMediaState.collectAsStateWithLifecycle()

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

            var isSplashFinished by remember { mutableStateOf(initialExternalMedia != null) }
            var isReplayingOnboarding by remember { mutableStateOf(false) }
            var allowBypassPermission by remember { mutableStateOf(false) }
            val hasCompletedOnboarding by musicViewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()

            AudityTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!isSplashFinished) {
                        SplashScreen(
                            onSplashFinished = { isSplashFinished = true }
                        )
                    } else if (initialExternalMedia == null && hasCompletedOnboarding == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    } else if (initialExternalMedia == null && (hasCompletedOnboarding == false || isReplayingOnboarding)) {
                        OnboardingScreen(
                            isReplay = isReplayingOnboarding,
                            onFinishOnboarding = { scanLibrary ->
                                musicViewModel.setHasCompletedOnboarding(true)
                                isReplayingOnboarding = false
                                if (scanLibrary) {
                                    musicViewModel.setPermissionGranted(true)
                                    videoViewModel.setPermissionGranted(true)
                                } else {
                                    allowBypassPermission = true
                                }
                            }
                        )
                    } else {
                        PermissionHandler(
                            onPermissionGranted = { granted ->
                                musicViewModel.setPermissionGranted(granted)
                                videoViewModel.setPermissionGranted(granted)
                            },
                            allowBypassWithoutPermission = allowBypassPermission || initialExternalMedia != null,
                            onContinueWithoutPermission = { allowBypassPermission = true }
                        ) {
                            AudityMainApp(
                                viewModel = musicViewModel,
                                videoViewModel = videoViewModel,
                                pendingExternalMedia = pendingExternalMedia,
                                onConsumeExternalMedia = { pendingExternalMediaState.value = null },
                                onOpenOnboarding = { isReplayingOnboarding = true }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudityMainApp(
    viewModel: MusicViewModel,
    videoViewModel: VideoViewModel,
    pendingExternalMedia: Pair<Uri, String?>? = null,
    onConsumeExternalMedia: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {}
) {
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

    var currentScreen by remember { mutableStateOf("listen") }
    var studioReturnRoute by remember { mutableStateOf("listen") }
    var toolReturnRoute by remember { mutableStateOf("studio") }
    var libraryTab by remember { mutableIntStateOf(0) }
    var openLibrarySearch by remember { mutableStateOf(false) }
    var showNowPlayingScreen by remember { mutableStateOf(false) }
    var activeVideoPlayback by remember { mutableStateOf<Pair<Video, List<Video>>?>(null) }

    LaunchedEffect(playerError) {
        playerError?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            viewModel.clearPlayerError()
        }
    }

    val openMediaUri: (Uri, String?) -> Unit = { uri, mimeType ->
        when (val opened = AudityMediaEngine.resolveOpenedMedia(context, uri, mimeType)) {
            is OpenedMedia.VideoItem -> {
                if (isPlaying) {
                    viewModel.togglePlayPause()
                }
                activeVideoPlayback = Pair(opened.video, listOf(opened.video))
            }
            is OpenedMedia.AudioItem -> {
                activeVideoPlayback = null
                viewModel.playSong(opened.song, listOf(opened.song))
                showNowPlayingScreen = true
            }
            null -> {
                Toast.makeText(context, "Unable to open selected file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(pendingExternalMedia) {
        pendingExternalMedia?.let { (uri, mimeType) ->
            openMediaUri(uri, mimeType)
            onConsumeExternalMedia()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    selectedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            openMediaUri(selectedUri, null)
        }
    }

    val launchFilePicker: () -> Unit = {
        openDocumentLauncher.launch(arrayOf("video/*", "audio/*", "*/*"))
    }

    BackHandler(
        enabled = (showNowPlayingScreen && currentSong != null) ||
            activeVideoPlayback != null ||
            currentScreen != "listen"
    ) {
        when {
            activeVideoPlayback != null -> {
                videoViewModel.brightnessController.detach(context as? ComponentActivity)
                activeVideoPlayback = null
            }
            showNowPlayingScreen && currentSong != null -> {
                showNowPlayingScreen = false
            }
            currentScreen in listOf("sound_engine", "transfer", "vault") -> {
                currentScreen = toolReturnRoute
            }
            currentScreen == "studio" -> {
                currentScreen = studioReturnRoute
            }
            currentScreen != "listen" -> {
                openLibrarySearch = false
                currentScreen = "listen"
            }
        }
    }

    val openStudioHub: () -> Unit = {
        if (currentScreen in listOf("listen", "watch", "library")) {
            studioReturnRoute = currentScreen
        }
        currentScreen = "studio"
    }

    val showFloatingChrome = currentScreen in listOf("listen", "watch", "library") &&
        activeVideoPlayback == null

    Box(modifier = Modifier.fillMaxSize()) {
        // Screen Host with smooth iOS-style slide/fade transitions
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                val studioSubPages = listOf("sound_engine", "transfer", "vault")
                val allSubPages = listOf("studio") + studioSubPages
                val isSubPageEnter = (targetState in allSubPages && initialState !in allSubPages) ||
                    (targetState in studioSubPages && initialState == "studio")
                val isSubPageExit = (initialState in allSubPages && targetState !in allSubPages) ||
                    (initialState in studioSubPages && targetState == "studio")
                when {
                    isSubPageEnter -> {
                        (slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { it / 3 }
                        ) + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                targetOffsetX = { -it / 6 }
                            ) + fadeOut(tween(180)))
                    }
                    isSubPageExit -> {
                        (slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { -it / 6 }
                        ) + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                targetOffsetX = { it / 3 }
                            ) + fadeOut(tween(200)))
                    }
                    else -> {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                    }
                }
            },
            label = "ios_screen_transition",
            modifier = Modifier.fillMaxSize()
        ) { screen ->
            when (screen) {
                "listen" -> HomeScreen(
                    recentlyPlayed = recentlyPlayed,
                    recentlyAdded = songs,
                    videos = rawVideos,
                    recentlyPlayedVideos = recentlyPlayedVideos,
                    continueWatching = continueWatchingVideos,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    isScanning = isScanning,
                    isVideoScanning = isVideoScanning,
                    allSongs = songs,
                    favorites = favorites,
                    onSongClick = { song, list -> viewModel.playSong(song, list) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onVideoClick = { video, list ->
                        if (isPlaying) {
                            viewModel.togglePlayPause()
                        }
                        activeVideoPlayback = Pair(video, list)
                    },
                    onNavigateToCategory = { category ->
                        when (category) {
                            "videos", "watch" -> currentScreen = "watch"
                            "favorites", "playlists" -> {
                                libraryTab = 4
                                openLibrarySearch = false
                                currentScreen = "library"
                            }
                            "vault" -> {
                                toolReturnRoute = "listen"
                                currentScreen = "vault"
                            }
                            "recent" -> {
                                libraryTab = 0
                                openLibrarySearch = false
                                currentScreen = "library"
                            }
                            "search" -> {
                                libraryTab = 0
                                openLibrarySearch = true
                                currentScreen = "library"
                            }
                            else -> {
                                libraryTab = when (category) {
                                    "songs" -> 0
                                    "albums" -> 1
                                    "artists" -> 2
                                    "folders" -> 3
                                    "playlists" -> 4
                                    "lyrics" -> 5
                                    else -> 0
                                }
                                openLibrarySearch = false
                                currentScreen = "library"
                            }
                        }
                    },
                    onNavigateToStudio = openStudioHub,
                    onNavigateToSearch = {
                        libraryTab = 0
                        openLibrarySearch = true
                        currentScreen = "library"
                    },
                    onNavigateToSoundEngine = {
                        toolReturnRoute = "listen"
                        currentScreen = "sound_engine"
                    },
                    onNavigateToTransfer = {
                        toolReturnRoute = "listen"
                        currentScreen = "transfer"
                    },
                    onScanMusic = {
                        viewModel.rescanMusic()
                        videoViewModel.scanVideos()
                    },
                    onOpenFileClick = launchFilePicker
                )

                "watch" -> VideosScreen(
                    videoViewModel = videoViewModel,
                    onPlayVideo = { video, list ->
                        if (isPlaying) {
                            viewModel.togglePlayPause()
                        }
                        activeVideoPlayback = Pair(video, list)
                    },
                    onOpenFileClick = launchFilePicker,
                    onNavigateToStudio = openStudioHub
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
                    favorites = favorites,
                    downloadedLyrics = downloadedLyrics,
                    initialTab = libraryTab,
                    isScanning = isScanning,
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    onSearchQueryChange = { query -> viewModel.updateSearchQuery(query) },
                    initialSearchExpanded = openLibrarySearch,
                    onSongClick = { song, list -> viewModel.playSong(song, list) },
                    onPlayAll = { list -> viewModel.playAll(list) },
                    onShuffleAll = { list -> viewModel.shuffleAll(list) },
                    onFavoriteToggle = { song -> viewModel.toggleFavorite(song) },
                    onAddToPlaylist = { pId, sId -> viewModel.addSongToPlaylist(pId, sId) },
                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                    onRenamePlaylist = { id, name -> viewModel.renamePlaylist(id, name) },
                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                    onRemoveSongFromPlaylist = { pId, sId -> viewModel.removeSongFromPlaylist(pId, sId) },
                    onAddToQueue = { song -> viewModel.addToQueue(song) },
                    onDeleteSong = { song -> viewModel.deleteSong(song) },
                    onRemoveDownloadedLyrics = { lyrics -> viewModel.removeDownloadedLyrics(lyrics) },
                    onSortOrderChange = { order -> viewModel.setSortOrder(order) },
                    onNavigateToStudio = openStudioHub,
                    onOpenFileClick = launchFilePicker
                )

                "studio" -> SettingsScreen(
                    themeMode = themeMode,
                    sortOrder = sortOrder,
                    isScanning = isScanning,
                    audioEnhancementEnabled = audioEnhancementEnabled,
                    equalizerPreset = equalizerPreset,
                    songs = songs,
                    recentlyPlayed = recentlyPlayed,
                    myStatusText = myStatusText,
                    statusItems = statusItems,
                    vaultPin = vaultPin,
                    onThemeModeChange = { mode -> viewModel.setThemeMode(mode) },
                    onSortOrderChange = { order -> viewModel.setSortOrder(order) },
                    onRescanMusic = {
                        viewModel.rescanMusic()
                        videoViewModel.scanVideos()
                    },
                    onNavigateBack = { currentScreen = studioReturnRoute },
                    onOpenSoundEngine = {
                        toolReturnRoute = "studio"
                        currentScreen = "sound_engine"
                    },
                    onOpenSmartshare = {
                        toolReturnRoute = "studio"
                        currentScreen = "transfer"
                    },
                    onOpenVault = {
                        toolReturnRoute = "studio"
                        currentScreen = "vault"
                    },
                    onReplayOnboarding = onOpenOnboarding,
                    onUpdateStatusText = { viewModel.setMyStatusText(it) },
                    onAddStatusItem = { text, title, sId -> viewModel.addStatusItem(text, title, sId) },
                    onDeleteStatusItem = { id -> viewModel.deleteStatusItem(id) },
                    onPlaySong = { song -> viewModel.playSong(song, songs) }
                )

                "sound_engine" -> SoundEngineScreen(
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
                    onNavigateBack = { currentScreen = toolReturnRoute }
                )

                "transfer" -> FileTransferScreen(
                    viewModel = transferViewModel,
                    songs = songs,
                    videos = rawVideos,
                    onNavigateBack = { currentScreen = toolReturnRoute },
                    onCompleteRescanMedia = {
                        viewModel.rescanMusic()
                        videoViewModel.scanVideos()
                    }
                )

                "vault" -> AudityVaultScreen(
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
                    onNavigateBack = { currentScreen = toolReturnRoute }
                )
            }
        }

        // Unified Floating Frosted Glass Pill Dock with Inline Mini Player
        AnimatedVisibility(
            visible = showFloatingChrome,
            enter = fadeIn(tween(220)) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it / 2 }
            ),
            exit = fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
                            )
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AudityGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                        shape = RoundedCornerShape(30.dp),
                        tintAlpha = 0.86f,
                        shadowElevation = 22.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = currentSong != null,
                                enter = expandVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) + fadeIn(tween(180)),
                                exit = shrinkVertically() + fadeOut(tween(140))
                            ) {
                                currentSong?.let { activeSong ->
                                    InlineDockMiniPlayer(
                                        song = activeSong,
                                        isPlaying = isPlaying,
                                        playbackPosition = playbackPosition,
                                        duration = duration,
                                        onTogglePlayPause = { viewModel.togglePlayPause() },
                                        onSkipNext = { viewModel.skipToNext() },
                                        onExpand = { showNowPlayingScreen = true }
                                    )
                                }
                            }

                            FloatingStudioNavBar(
                                currentScreen = currentScreen,
                                onSelectScreen = { target ->
                                    if (target != "library") openLibrarySearch = false
                                    currentScreen = target
                                }
                            )
                        }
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

        // Expanded Full Screen Now Playing Sheet (iOS Spring Sheet Transition)
        AnimatedVisibility(
            visible = showNowPlayingScreen && currentSong != null,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it }
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                targetOffsetY = { it }
            ) + fadeOut(tween(180))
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
                onSearchLyricsManually = { title, artist ->
                    viewModel.searchLyricsManually(queryTitle = title, queryArtist = artist)
                }
            )
        }
    }
}

private data class StudioNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun FloatingStudioNavBar(
    currentScreen: String,
    onSelectScreen: (String) -> Unit
) {
    val tabs = remember {
        listOf(
            StudioNavTab("listen", "Listen", Icons.Filled.Headphones, Icons.Outlined.Headphones, "nav_listen"),
            StudioNavTab("watch", "Watch", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, "nav_watch"),
            StudioNavTab("library", "Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library")
        )
    }

    val isDark = isAudityDarkSurface()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .testTag("bottom_navigation_bar"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val isSelected = currentScreen == tab.route
            val interactionSource = remember { MutableInteractionSource() }
            val pillColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.14f)
                } else {
                    Color.Transparent
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "dock_tab_pill"
            )
            val contentTint by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "dock_tab_tint"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .iosSpringPress(pressedScale = 0.92f, interactionSource = interactionSource)
                    .clip(RoundedCornerShape(22.dp))
                    .background(pillColor)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true)
                    ) { onSelectScreen(tab.route) }
                    .testTag(tab.testTag),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = contentTint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
