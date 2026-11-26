package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlin.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MediaItem.SubtitleConfiguration
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.audio.AudioEffectsManager
import com.example.data.model.Video
import com.example.data.preferences.UserPreferencesRepository
import com.example.media.AudityMediaEngine
import com.example.ui.components.VideoDetailsBottomSheet
import com.example.ui.components.formatDuration
import com.example.ui.viewmodel.VideoViewModel
import androidx.media3.common.AudioAttributes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class VideoAspectMode(val displayName: String, val resizeMode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT),
    ORIGINAL("Original", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH)
}

enum class VideoRepeatMode(val displayName: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    OFF("Repeat Off", Icons.Default.Repeat),
    ONE("Repeat One", Icons.Default.RepeatOne),
    ALL("Repeat All", Icons.Default.RepeatOn)
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: Video,
    playlist: List<Video>,
    videoViewModel: VideoViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    // Persistent settings using SharedPreferences
    val prefs = remember { context.getSharedPreferences("video_player_prefs", Context.MODE_PRIVATE) }
    var seekAmount by remember { mutableIntStateOf(prefs.getInt("seek_amount", 10)) }
    var isBrightnessGestureEnabled by remember { mutableStateOf(prefs.getBoolean("brightness_gesture", true)) }
    var isVolumeGestureEnabled by remember { mutableStateOf(prefs.getBoolean("volume_gesture", true)) }
    var isHorizontalSeekEnabled by remember { mutableStateOf(prefs.getBoolean("horizontal_seek", true)) }
    var isDoubleTapEnabled by remember { mutableStateOf(prefs.getBoolean("double_tap", true)) }
    var isPinchZoomEnabled by remember { mutableStateOf(prefs.getBoolean("pinch_zoom", true)) }
    var rememberSpeed by remember { mutableStateOf(prefs.getBoolean("remember_speed", true)) }
    var savedSpeed by remember { mutableFloatStateOf(prefs.getFloat("saved_speed", 1.0f)) }
    var autoHideTimeoutSecs by remember { mutableIntStateOf(prefs.getInt("auto_hide_secs", 5)) }

    fun savePref(key: String, value: Any) {
        val editor = prefs.edit()
        when (value) {
            is Int -> editor.putInt(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Float -> editor.putFloat(key, value)
            is String -> editor.putString(key, value)
        }
        editor.apply()
    }

    // Playback session queue management
    var currentVideoIndex by remember { mutableIntStateOf(playlist.indexOfFirst { it.id == video.id }.coerceAtLeast(0)) }
    val currentVideo = playlist.getOrElse(currentVideoIndex) { video }

    fun createMediaItem(videoItem: Video, subtitleUri: Uri? = null): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(videoItem.contentUri)
            .setMediaId(videoItem.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(videoItem.title)
                    .setDisplayTitle(videoItem.title)
                    .build()
            )

        if (subtitleUri != null) {
            val subtitleConfig = SubtitleConfiguration.Builder(subtitleUri)
                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subtitleConfig))
        }

        return builder.build()
    }

    // Universal Decoder State (Hardware-first with automatic FFmpeg software fallback)
    var preferSoftwareDecoder by remember(currentVideo.id) { mutableStateOf(false) }
    var hasRetriedSoftware by remember(currentVideo.id) { mutableStateOf(false) }
    var pendingRecoveryPosition by remember(currentVideo.id) { mutableLongStateOf(0L) }
    var resumeCheckedForVideo by remember(currentVideo.id) { mutableStateOf(false) }

    val videoAudioEffectsManager = remember(context) { AudioEffectsManager(context) }
    val videoPrefsRepo = remember(context) { UserPreferencesRepository(context) }

    LaunchedEffect(videoAudioEffectsManager) {
        launch { videoPrefsRepo.audioEnhancementEnabled.collect { videoAudioEffectsManager.audioEnhancementEnabled = it } }
        launch { videoPrefsRepo.enhancementStrength.collect { videoAudioEffectsManager.enhancementStrength = it } }
        launch { videoPrefsRepo.equalizerPreset.collect { videoAudioEffectsManager.equalizerPreset = it } }
        launch { videoPrefsRepo.bassBoostEnabled.collect { videoAudioEffectsManager.bassBoostEnabled = it } }
        launch { videoPrefsRepo.vocalClarityEnabled.collect { videoAudioEffectsManager.vocalClarityEnabled = it } }
        launch { videoPrefsRepo.loudnessEnabled.collect { videoAudioEffectsManager.loudnessEnabled = it } }
        launch { videoPrefsRepo.stereoBalance.collect { videoAudioEffectsManager.stereoBalance = it } }
        launch { videoPrefsRepo.monoEnabled.collect { videoAudioEffectsManager.monoEnabled = it } }
        launch { videoPrefsRepo.preampGain.collect { videoAudioEffectsManager.preampGain = it } }
        launch { videoPrefsRepo.eqBands.collect { videoAudioEffectsManager.customEqBands = it } }
    }

    DisposableEffect(videoAudioEffectsManager) {
        onDispose {
            videoAudioEffectsManager.releaseEffects()
        }
    }

    // Initialize ExoPlayer with NextLib FFmpeg renderers, Studio Punch AudioProcessor & seeking-friendly extractors
    val exoPlayer = remember(preferSoftwareDecoder) {
        val renderersFactory = AudityMediaEngine.createVideoRenderersFactory(
            context = context,
            preferSoftware = preferSoftwareDecoder,
            audioProcessor = videoAudioEffectsManager.audityAudioProcessor
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(
            context,
            AudityMediaEngine.createExtractorsFactory()
        )
        val videoAudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(videoAudioAttributes, /* handleAudioFocus = */ true)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(currentVideo.durationMs) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }

    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(if (rememberSpeed) savedSpeed else 1.0f) }

    // Gesture Zoom and Translation (Pinch-to-Zoom)
    var scale by remember { mutableStateOf(1f) }
    var translation by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    // Gesture Overlay States
    var showGestureOverlay by remember { mutableStateOf(false) }
    var gestureOverlayText by remember { mutableStateOf("") }
    var gestureOverlayIcon by remember { mutableStateOf<androidx.compose.ui.graphics.vector.ImageVector?>(null) }

    // Scoped Video Brightness Controller Lifecycle Management
    val brightnessController = videoViewModel.brightnessController
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    DisposableEffect(activity, lifecycleOwner) {
        brightnessController.attach(activity)

        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    brightnessController.reapplyIfActive(activity)
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    brightnessController.restore(activity)
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            brightnessController.detach(activity)
        }
    }

    // Edge sliders/gauges
    var volumePercent by remember { mutableIntStateOf(50) }
    var isLeftSideOverlay by remember { mutableStateOf(false) }

    var doubleTapSeekFeedback by remember { mutableStateOf<String?>(null) }
    var isDoubleTapLeft by remember { mutableStateOf(false) }
    var isDoubleTapCenter by remember { mutableStateOf(false) }

    // Subtitle & Audio tracks
    var availableTracks by remember { mutableStateOf<Tracks?>(null) }
    var selectedSubtitleTrack by remember { mutableStateOf<String?>(null) }
    var selectedAudioTrack by remember { mutableStateOf<String?>(null) }
    var loadedSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var subtitleDelayMs by remember { mutableIntStateOf(0) }

    // Playback modifiers
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf(VideoRepeatMode.OFF) }

    // Sleep Timer states
    var sleepTimerMinutes by remember { mutableIntStateOf(0) }
    var sleepTimerRemainingSeconds by remember { mutableIntStateOf(0) }
    var pauseAtVideoEnd by remember { mutableStateOf(false) }

    // Dialogs & Sheets
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showResumePrompt by remember { mutableStateOf(false) }
    var savedResumePosition by remember { mutableLongStateOf(0L) }
    var showAudioTrackDialog by remember { mutableStateOf(false) }
    var showSubtitlesDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCustomSleepDialog by remember { mutableStateOf(false) }
    var showSettingsBottomSheet by remember { mutableStateOf(false) }
    var showQueueBottomSheet by remember { mutableStateOf(false) }
    var isMinimized by remember { mutableStateOf(false) }

    // Error indicators
    var playerErrorString by remember { mutableStateOf<String?>(null) }

    // Subtitle File Picker launcher
    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { subtitleUri ->
            loadedSubtitleUri = subtitleUri
            selectedSubtitleTrack = "External"
            val currentPos = exoPlayer.currentPosition
            val mediaItem = createMediaItem(currentVideo, subtitleUri)
            exoPlayer.setMediaItem(mediaItem, currentPos)
            exoPlayer.prepare()
            exoPlayer.play()

            coroutineScope.launch {
                gestureOverlayIcon = Icons.Default.Subtitles
                gestureOverlayText = "External Subtitle Loaded"
                showGestureOverlay = true
                delay(1500)
                showGestureOverlay = false
            }
        }
    }

    var isLandscape by remember {
        mutableStateOf(
            activity?.resources?.configuration?.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        )
    }

    // Capture Picture-in-Picture mode state
    var isInPip by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val act = context.findActivity()
        isInPip = act?.isInPictureInPictureMode ?: false

        val listener = object : android.content.ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
                isInPip = act?.isInPictureInPictureMode ?: false
            }
            override fun onLowMemory() {}
            override fun onTrimMemory(level: Int) {}
        }

        context.registerComponentCallbacks(listener)
        onDispose {
            context.unregisterComponentCallbacks(listener)
        }
    }

    fun toggleScreenOrientation() {
        activity?.let { act ->
            val currentOrientation = act.resources.configuration.orientation
            if (currentOrientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                isLandscape = false
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                isLandscape = true
            }
        }
    }

    fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val act = activity ?: return
            val builder = android.app.PictureInPictureParams.Builder()
            act.enterPictureInPictureMode(builder.build())
        }
    }

    // Listen to Favorites list
    val favoriteIds by videoViewModel.favoriteVideoIds.collectAsState()
    val isFavorite = remember(favoriteIds, currentVideo.id) { favoriteIds.contains(currentVideo.id) }

    // Check saved resume position on launch & prepare stream whenever decoder mode changes
    LaunchedEffect(currentVideo.id, exoPlayer) {
        if (!resumeCheckedForVideo) {
            scale = 1f
            translation = androidx.compose.ui.geometry.Offset.Zero
            loadedSubtitleUri = null
            selectedSubtitleTrack = null
            selectedAudioTrack = null
            playerErrorString = null

            if (currentVideo.id > 0L) {
                videoViewModel.recordVideoPlayed(currentVideo.id, 0L, currentVideo.durationMs)
                val savedPos = videoViewModel.getSavedResumePosition(currentVideo.id)
                if (savedPos > 5000L && savedPos < (currentVideo.durationMs * 0.90f)) {
                    savedResumePosition = savedPos
                    showResumePrompt = true
                    resumeCheckedForVideo = true
                    return@LaunchedEffect
                }
            }
            resumeCheckedForVideo = true
        }

        val mediaItem = createMediaItem(currentVideo, loadedSubtitleUri)
        if (pendingRecoveryPosition > 0L) {
            exoPlayer.setMediaItem(mediaItem, pendingRecoveryPosition)
            pendingRecoveryPosition = 0L
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }
        exoPlayer.prepare()
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.play()
    }

    // Track position update loop & save resume progress
    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) {
                duration = exoPlayer.duration
            }
            isPlaying = exoPlayer.isPlaying

            if (currentVideo.id > 0L && currentPosition > 0 && duration > 0) {
                if (currentPosition >= (duration * 0.90f)) {
                    videoViewModel.saveResumePosition(currentVideo.id, 0L, duration)
                } else {
                    videoViewModel.saveResumePosition(currentVideo.id, currentPosition, duration)
                }
            }
            delay(500)
        }
    }

    // Countdown Sleep Timer
    LaunchedEffect(sleepTimerRemainingSeconds, isPlaying) {
        if (sleepTimerRemainingSeconds > 0 && isPlaying) {
            delay(1000)
            sleepTimerRemainingSeconds--
            if (sleepTimerRemainingSeconds == 0) {
                exoPlayer.pause()
                sleepTimerMinutes = 0
            }
        }
    }

    // Auto-hide controls timeout
    LaunchedEffect(controlsVisible, isPlaying, isLocked, autoHideTimeoutSecs) {
        if (controlsVisible && isPlaying && !isLocked && autoHideTimeoutSecs > 0) {
            delay(autoHideTimeoutSecs * 1000L)
            controlsVisible = false
        }
    }

    // Control immersive system bars visibility
    LaunchedEffect(controlsVisible, isLocked) {
        activity?.let { act ->
            val window = act.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (!controlsVisible || isLocked) {
                controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            }
        }
    }

    // Keep Screen Awake while video is actively playing
    DisposableEffect(activity, isPlaying) {
        val window = activity?.window
        if (window != null && isPlaying) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Player Event Listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                videoAudioEffectsManager.updateSessionId(audioSessionId)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    videoViewModel.recordVideoPlayed(currentVideo.id, duration, duration)
                    videoViewModel.saveResumePosition(currentVideo.id, 0L, duration)

                    if (pauseAtVideoEnd) {
                        isPlaying = false
                        pauseAtVideoEnd = false
                    } else if (repeatMode == VideoRepeatMode.ONE) {
                        exoPlayer.seekTo(0L)
                        exoPlayer.prepare()
                        exoPlayer.play()
                    } else {
                        if (shuffleEnabled) {
                            if (playlist.size > 1) {
                                val otherIndices = (0 until playlist.size).filter { it != currentVideoIndex }
                                currentVideoIndex = otherIndices.random()
                            } else {
                                currentVideoIndex = 0
                            }
                        } else {
                            if (currentVideoIndex < playlist.size - 1) {
                                currentVideoIndex++
                            } else if (repeatMode == VideoRepeatMode.ALL) {
                                currentVideoIndex = 0
                            } else {
                                isPlaying = false
                            }
                        }
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                availableTracks = tracks
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (!preferSoftwareDecoder && !hasRetriedSoftware) {
                    pendingRecoveryPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
                    hasRetriedSoftware = true
                    preferSoftwareDecoder = true
                    gestureOverlayIcon = Icons.Default.Memory
                    gestureOverlayText = "Switched to FFmpeg Software Decoder"
                    showGestureOverlay = true
                    coroutineScope.launch {
                        delay(2000)
                        if (gestureOverlayText.startsWith("Switched to FFmpeg")) {
                            showGestureOverlay = false
                        }
                    }
                } else {
                    playerErrorString = "Audity couldn't decode this media file (${error.errorCodeName}). ${error.localizedMessage ?: ""}".trim()
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.let { act ->
                val window = act.window
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            }
            brightnessController.detach(activity)
            val finalPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val totalDur = exoPlayer.duration.takeIf { it > 0 } ?: duration
            if (currentVideo.id > 0L) {
                if (totalDur > 0 && finalPos >= (totalDur * 0.90f)) {
                    videoViewModel.saveResumePosition(currentVideo.id, 0L, totalDur)
                } else {
                    videoViewModel.saveResumePosition(currentVideo.id, finalPos, totalDur)
                }
                videoViewModel.recordVideoPlayed(currentVideo.id, finalPos, totalDur)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Track selections
    fun selectAudioTrack(trackGroupIndex: Int, trackIndex: Int) {
        val groups = availableTracks?.groups ?: return
        val group = groups.getOrNull(trackGroupIndex) ?: return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
            .build()
    }

    fun disableSubtitles() {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun selectSubtitleTrack(trackGroupIndex: Int, trackIndex: Int) {
        val groups = availableTracks?.groups ?: return
        val group = groups.getOrNull(trackGroupIndex) ?: return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("video_player_screen")
    ) {
        // Video Surface with support for smooth scaling & translation
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = translation.x,
                    translationY = translation.y
                )
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = aspectMode.resizeMode
                        subtitleView?.apply {
                            setBottomPaddingFraction(0.08f)
                        }
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { playerView ->
                    if (playerView.player !== exoPlayer) {
                        playerView.player = exoPlayer
                    }
                    playerView.resizeMode = aspectMode.resizeMode
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Gesture Overlay: Handles Tap, Double Tap, Drag, and Pinch gestures
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, isPinchZoomEnabled) {
                    if (!isLocked && isPinchZoomEnabled) {
                        detectTransformGestures(panZoomLock = true) { _, pan, zoom, _ ->
                            val oldScale = scale
                            scale = (scale * zoom).coerceIn(1f, 4f)
                            if (scale > 1f) {
                                translation = androidx.compose.ui.geometry.Offset(
                                    x = translation.x + pan.x * scale,
                                    y = translation.y + pan.y * scale
                                )
                            } else {
                                translation = androidx.compose.ui.geometry.Offset.Zero
                            }

                            if (scale != oldScale) {
                                gestureOverlayIcon = Icons.Default.ZoomIn
                                gestureOverlayText = "Zoom: ${(scale * 100).toInt()}%"
                                showGestureOverlay = true
                                coroutineScope.launch {
                                    delay(1500)
                                    if (showGestureOverlay && gestureOverlayText.startsWith("Zoom")) {
                                        showGestureOverlay = false
                                    }
                                }
                            }
                        }
                    }
                }
                .pointerInput(isLocked, isDoubleTapEnabled) {
                    detectTapGestures(
                        onTap = {
                            if (!isLocked) {
                                controlsVisible = !controlsVisible
                            }
                        },
                        onDoubleTap = { offset ->
                            if (!isLocked && isDoubleTapEnabled) {
                                val width = size.width
                                val leftThird = width / 3f
                                val rightThird = width * 2f / 3f

                                if (offset.x < leftThird) {
                                    val newPos = (exoPlayer.currentPosition - (seekAmount * 1000)).coerceAtLeast(0)
                                    exoPlayer.seekTo(newPos)
                                    isDoubleTapLeft = true
                                    isDoubleTapCenter = false
                                    doubleTapSeekFeedback = "-${seekAmount} sec"
                                } else if (offset.x > rightThird) {
                                    val newPos = (exoPlayer.currentPosition + (seekAmount * 1000)).coerceAtMost(duration)
                                    exoPlayer.seekTo(newPos)
                                    isDoubleTapLeft = false
                                    isDoubleTapCenter = false
                                    doubleTapSeekFeedback = "+${seekAmount} sec"
                                } else {
                                    isDoubleTapCenter = true
                                    if (exoPlayer.isPlaying) {
                                        exoPlayer.pause()
                                        doubleTapSeekFeedback = "Pause"
                                    } else {
                                        exoPlayer.play()
                                        doubleTapSeekFeedback = "Play"
                                    }
                                }
                                coroutineScope.launch {
                                    delay(800)
                                    doubleTapSeekFeedback = null
                                }
                            }
                        }
                    )
                }
                .pointerInput(
                    isLocked,
                    isBrightnessGestureEnabled,
                    isVolumeGestureEnabled,
                    isHorizontalSeekEnabled
                ) {
                    var initialTouchX = 0f
                    var initialTouchY = 0f
                    var isDragHorizontal = false
                    var startSeekPos = 0L
                    var dragTargetSeekPos = 0L

                    detectDragGestures(
                        onDragStart = { offset ->
                            initialTouchX = offset.x
                            initialTouchY = offset.y
                            startSeekPos = exoPlayer.currentPosition
                            dragTargetSeekPos = startSeekPos
                        },
                        onDrag = { change, dragAmount ->
                            if (isLocked) return@detectDragGestures
                            change.consume()

                            val totalDx = change.position.x - initialTouchX
                            val totalDy = change.position.y - initialTouchY

                            if (!showGestureOverlay && (kotlin.math.abs(totalDx) > 25 || kotlin.math.abs(totalDy) > 25)) {
                                isDragHorizontal = kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)
                                showGestureOverlay = true
                            }

                            if (showGestureOverlay) {
                                if (isDragHorizontal) {
                                    if (isHorizontalSeekEnabled) {
                                        val seekDeltaMs = (totalDx * 150).toLong()
                                        dragTargetSeekPos = (startSeekPos + seekDeltaMs).coerceIn(0, duration)
                                        val formattedTarget = formatDuration(dragTargetSeekPos)
                                        val sign = if (seekDeltaMs >= 0) "+" else ""
                                        gestureOverlayText = "Seek: $formattedTarget (${sign}${formatDuration(kotlin.math.abs(seekDeltaMs))})"
                                        gestureOverlayIcon = Icons.Default.FastForward
                                    }
                                } else {
                                    val isLeftSide = initialTouchX < (size.width / 2)
                                    isLeftSideOverlay = isLeftSide
                                    if (isLeftSide) {
                                        if (isBrightnessGestureEnabled) {
                                            val act = context.findActivity()
                                            if (act != null) {
                                                val delta = -dragAmount.y / (size.height * 0.75f)
                                                val newBrightness = brightnessController.adjustVideoBrightness(act, delta)
                                                gestureOverlayText = "Brightness: ${(newBrightness * 100).toInt()}%"
                                                gestureOverlayIcon = Icons.Default.Brightness6
                                            }
                                        }
                                    } else {
                                        if (isVolumeGestureEnabled) {
                                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                            val delta = -dragAmount.y / 30f
                                            val newVol = (curVol + delta).coerceIn(0f, maxVol.toFloat())
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol.toInt(), 0)
                                            volumePercent = if (maxVol > 0) (newVol.toInt() * 100) / maxVol else 0
                                            gestureOverlayText = "Volume: $volumePercent%"
                                            gestureOverlayIcon = if (newVol.toInt() == 0) Icons.Default.VolumeOff else Icons.Default.VolumeUp
                                        }
                                    }
                                }
                            }
                        },
                        onDragEnd = {
                            if (showGestureOverlay && isDragHorizontal && isHorizontalSeekEnabled) {
                                exoPlayer.seekTo(dragTargetSeekPos)
                            }
                            showGestureOverlay = false
                        },
                        onDragCancel = {
                            showGestureOverlay = false
                        }
                    )
                }
        )

        // Beautiful Edge Gestures Vertical Slider HUD overlays
        if (showGestureOverlay && !isLeftSideOverlay && isVolumeGestureEnabled) {
            // Volume HUD Right edge
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp)
                    .width(48.dp)
                    .height(200.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxHeight().padding(vertical = 16.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Color.White)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                            .width(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(volumePercent / 100f)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text("$volumePercent%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }

        if (showGestureOverlay && isLeftSideOverlay && isBrightnessGestureEnabled) {
            // Brightness HUD Left edge
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp)
                    .width(48.dp)
                    .height(200.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxHeight().padding(vertical = 16.dp)
                ) {
                    Icon(Icons.Default.Brightness6, contentDescription = null, tint = Color.White)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                            .width(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(brightnessController.state.currentVideoBrightness)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text("${(brightnessController.state.currentVideoBrightness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }

        // Center HUD Toast Gesture Indicator
        AnimatedVisibility(
            visible = showGestureOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.85f),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    gestureOverlayIcon?.let { icon ->
                        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                    Text(
                        text = gestureOverlayText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Animated Double-Tap Seek Feedback Indicators
        doubleTapSeekFeedback?.let { feedbackText ->
            Box(
                modifier = Modifier
                    .align(
                        when {
                            isDoubleTapCenter -> Alignment.Center
                            isDoubleTapLeft -> Alignment.CenterStart
                            else -> Alignment.CenterEnd
                        }
                    )
                    .padding(horizontal = 48.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isDoubleTapCenter -> if (feedbackText == "Pause") Icons.Default.Pause else Icons.Default.PlayArrow
                                isDoubleTapLeft -> Icons.Default.FastRewind
                                else -> Icons.Default.FastForward
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = feedbackText,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Sleep Timer Badge indicator overlay (appears at top right when active)
        if (sleepTimerRemainingSeconds > 0) {
            Surface(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 70.dp, end = 24.dp)
                    .align(Alignment.TopEnd),
                color = Color(0xFF121215).copy(alpha = 0.86f),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.HourglassEmpty,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = formatDuration((sleepTimerRemainingSeconds * 1000).toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 1. Locked Mode UI (Frosted Lock Capsule in Top Right)
        AnimatedVisibility(
            visible = isLocked && !isInPip && !isMinimized,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 16.dp, end = 16.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Surface(
                    onClick = {
                        isLocked = false
                        controlsVisible = true
                    },
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF121215).copy(alpha = 0.84f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)),
                    modifier = Modifier.testTag("video_unlock_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Unlock Controls",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tap to Unlock",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // 2. Unlocked Cinema Pro HUD Overlay
        AnimatedVisibility(
            visible = !isLocked && controlsVisible && !isInPip && !isMinimized,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
            ) {
                // Top directional cinema scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.88f),
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Bottom directional cinema scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Black.copy(alpha = 0.92f)
                                )
                            )
                        )
                )

                // Top Grouped Frosted Capsules
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .then(
                            if (isLandscape) {
                                Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                            } else {
                                Modifier
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            }
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Frosted Capsule: Back + Title + Quality Tag
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF121215).copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = onBackClick,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("video_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            ) {
                                Text(
                                    text = currentVideo.displayQuality,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Surface(
                                onClick = {
                                    pendingRecoveryPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    val nextSw = !preferSoftwareDecoder
                                    preferSoftwareDecoder = nextSw
                                    gestureOverlayIcon = Icons.Default.Memory
                                    gestureOverlayText = if (nextSw) "Decoder: FFmpeg SW" else "Decoder: Hardware + Auto"
                                    showGestureOverlay = true
                                    coroutineScope.launch {
                                        delay(1400)
                                        if (gestureOverlayText.startsWith("Decoder:")) {
                                            showGestureOverlay = false
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(6.dp),
                                color = if (preferSoftwareDecoder) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(
                                    0.75.dp,
                                    if (preferSoftwareDecoder) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                                    else Color.White.copy(alpha = 0.09f)
                                ),
                                modifier = Modifier.testTag("video_decoder_mode_pill")
                            ) {
                                Text(
                                    text = if (preferSoftwareDecoder) "SW" else "HW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (preferSoftwareDecoder) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Right Frosted Capsule: Favorite, Queue, Rotate, More
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF121215).copy(alpha = 0.78f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { videoViewModel.toggleFavorite(currentVideo.id) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = { showQueueBottomSheet = true },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = "Video Queue",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = { toggleScreenOrientation() },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ScreenRotation,
                                    contentDescription = "Rotate Screen",
                                    tint = if (isLandscape) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Box {
                                var expandedMenu by remember { mutableStateOf(false) }
                                IconButton(
                                    onClick = { expandedMenu = true },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "More Options",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = expandedMenu,
                                    onDismissRequest = { expandedMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Video Queue (${playlist.size})") },
                                        onClick = {
                                            expandedMenu = false
                                            showQueueBottomSheet = true
                                        },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Aspect Ratio (${aspectMode.displayName})") },
                                        onClick = {
                                            expandedMenu = false
                                            showAspectDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.AspectRatio, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Playback Speed (${playbackSpeed}x)") },
                                        onClick = {
                                            expandedMenu = false
                                            showSpeedDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Speed, contentDescription = null) }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Audio Tracks") },
                                        onClick = {
                                            expandedMenu = false
                                            showAudioTrackDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Subtitles / SRT") },
                                        onClick = {
                                            expandedMenu = false
                                            showSubtitlesDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sleep Timer") },
                                        onClick = {
                                            expandedMenu = false
                                            showSleepTimerDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.HourglassEmpty, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Player Settings") },
                                        onClick = {
                                            expandedMenu = false
                                            showSettingsBottomSheet = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Video Details") },
                                        onClick = {
                                            expandedMenu = false
                                            showDetailsSheet = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Center Stage Transport Cluster
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 24.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playlist.size > 1) {
                        Surface(
                            onClick = { if (currentVideoIndex > 0) currentVideoIndex-- },
                            enabled = currentVideoIndex > 0,
                            shape = CircleShape,
                            color = Color(0xFF121215).copy(alpha = 0.72f),
                            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = "Previous Video",
                                    tint = if (currentVideoIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            val newPos = (exoPlayer.currentPosition - (seekAmount * 1000)).coerceAtLeast(0)
                            exoPlayer.seekTo(newPos)
                        },
                        shape = CircleShape,
                        color = Color(0xFF121215).copy(alpha = 0.72f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.09f)),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Replay10,
                                contentDescription = "Rewind ${seekAmount}s",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Play/Pause Sphere
                    Surface(
                        onClick = {
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                            } else {
                                exoPlayer.play()
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("video_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val newPos = (exoPlayer.currentPosition + (seekAmount * 1000)).coerceAtMost(duration)
                            exoPlayer.seekTo(newPos)
                        },
                        shape = CircleShape,
                        color = Color(0xFF121215).copy(alpha = 0.72f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.09f)),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Forward10,
                                contentDescription = "Forward ${seekAmount}s",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    if (playlist.size > 1) {
                        Surface(
                            onClick = { if (currentVideoIndex < playlist.size - 1) currentVideoIndex++ },
                            enabled = currentVideoIndex < playlist.size - 1,
                            shape = CircleShape,
                            color = Color(0xFF121215).copy(alpha = 0.72f),
                            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Next Video",
                                    tint = if (currentVideoIndex < playlist.size - 1) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Cinema Dock: Seekbar + Grouped Control Pills
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            horizontal = if (isLandscape) 24.dp else 16.dp,
                            vertical = if (isLandscape) 8.dp else 14.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
                ) {
                    AudityVideoSeekBar(
                        currentPositionMs = currentPosition,
                        durationMs = duration,
                        onSeek = { targetMs -> exoPlayer.seekTo(targetMs) }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CinemaHudPill(
                            icon = Icons.Default.Speed,
                            label = "${playbackSpeed}x",
                            isActive = playbackSpeed != 1.0f,
                            onClick = { showSpeedDialog = true }
                        )
                        CinemaHudPill(
                            icon = Icons.Default.AspectRatio,
                            label = aspectMode.displayName,
                            isActive = aspectMode != VideoAspectMode.FIT,
                            onClick = { showAspectDialog = true }
                        )
                        CinemaHudPill(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Audio",
                            onClick = { showAudioTrackDialog = true }
                        )
                        CinemaHudPill(
                            icon = Icons.Default.Subtitles,
                            label = "CC",
                            isActive = selectedSubtitleTrack != "Off",
                            onClick = { showSubtitlesDialog = true }
                        )
                        CinemaHudPill(
                            icon = Icons.Default.LockOpen,
                            label = "Lock",
                            onClick = { isLocked = true }
                        )
                        CinemaHudPill(
                            icon = Icons.Default.Tune,
                            label = "Settings",
                            onClick = { showSettingsBottomSheet = true }
                        )
                        CinemaHudPill(
                            icon = Icons.Default.KeyboardArrowDown,
                            label = "Mini",
                            onClick = { isMinimized = true }
                        )
                    }
                }
            }
        }

        // 3. Compact Minimized Bottom Player Card
        AnimatedVisibility(
            visible = isMinimized,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(bottom = 86.dp)
                .statusBarsPadding()
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Surface(
                    onClick = { isMinimized = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(68.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatDuration(currentPosition)} / ${formatDuration(duration)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(onClick = { isMinimized = false }) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Restore Fullscreen"
                            )
                        }

                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Video"
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. Dialogs, Prompts & Bottom Sheets

    // Error Overlay Dialog with Retry + External Player recovery
    playerErrorString?.let { errMsg ->
        AlertDialog(
            onDismissRequest = { playerErrorString = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Playback Error") },
            text = { Text(errMsg) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            AudityMediaEngine.openInExternalPlayer(
                                context = context,
                                uri = currentVideo.contentUri,
                                mimeType = currentVideo.mimeType
                            )
                        }
                    ) {
                        Text("Open Externally")
                    }
                    Button(
                        onClick = {
                            playerErrorString = null
                            val mediaItem = createMediaItem(currentVideo, loadedSubtitleUri)
                            exoPlayer.setMediaItem(mediaItem)
                            exoPlayer.prepare()
                            exoPlayer.play()
                        }
                    ) {
                        Text("Try Again")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    playerErrorString = null
                    onBackClick()
                }) {
                    Text("Close")
                }
            }
        )
    }

    // Resume video playback dialogue
    if (showResumePrompt) {
        AlertDialog(
            onDismissRequest = {
                showResumePrompt = false
                val mediaItem = createMediaItem(currentVideo)
                exoPlayer.setMediaItem(mediaItem)
                exoPlayer.prepare()
                exoPlayer.play()
            },
            title = { Text("Resume Progress?") },
            text = { Text("Do you want to resume playing \"${currentVideo.title}\" from where you left off at ${formatDuration(savedResumePosition)}?") },
            confirmButton = {
                Button(
                    onClick = {
                        showResumePrompt = false
                        val mediaItem = createMediaItem(currentVideo)
                        exoPlayer.setMediaItem(mediaItem, savedResumePosition)
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                ) {
                    Text("Resume")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showResumePrompt = false
                        videoViewModel.saveResumePosition(currentVideo.id, 0L, duration)
                        val mediaItem = createMediaItem(currentVideo)
                        exoPlayer.setMediaItem(mediaItem, 0L)
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                ) {
                    Text("Start Over")
                }
            }
        )
    }

    // Aspect Resize Modes selector dialog
    if (showAspectDialog) {
        AlertDialog(
            onDismissRequest = { showAspectDialog = false },
            title = { Text("Aspect Ratio") },
            text = {
                Column {
                    VideoAspectMode.values().forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    aspectMode = mode
                                    showAspectDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = aspectMode == mode,
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(mode.displayName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAspectDialog = false }) { Text("Close") }
            }
        )
    }

    // Playback Speed Selector Dialog
    if (showSpeedDialog) {
        val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback Speed") },
            text = {
                Column {
                    speeds.forEach { speed ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    playbackSpeed = speed
                                    exoPlayer.playbackParameters = PlaybackParameters(speed)
                                    if (rememberSpeed) {
                                        savePref("saved_speed", speed)
                                    }
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = playbackSpeed == speed, onClick = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("${speed}x", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("Close") }
            }
        )
    }

    // Audio tracks selector dialog
    if (showAudioTrackDialog) {
        val audioTracks = remember(availableTracks) {
            val list = mutableListOf<Triple<Int, Int, String>>()
            availableTracks?.groups?.forEachIndexed { groupIndex, group ->
                if (group.type == C.TRACK_TYPE_AUDIO) {
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val language = format.language ?: "unknown"
                        val label = "Audio Track ${trackIndex + 1} (${language})"
                        list.add(Triple(groupIndex, trackIndex, label))
                    }
                }
            }
            list
        }
        AlertDialog(
            onDismissRequest = { showAudioTrackDialog = false },
            title = { Text("Audio Tracks") },
            text = {
                Column {
                    if (audioTracks.isEmpty()) {
                        Text("No multi-audio tracks found for this video.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        audioTracks.forEach { (groupIndex, trackIndex, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectAudioTrack(groupIndex, trackIndex)
                                        selectedAudioTrack = label
                                        showAudioTrackDialog = false
                                    }
                                    .padding(vertical = 12.dp, horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedAudioTrack == label,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAudioTrackDialog = false }) { Text("Close") }
            }
        )
    }

    // Subtitles track and SRT delay adjustment dialog
    if (showSubtitlesDialog) {
        val subtitleTracks = remember(availableTracks) {
            val list = mutableListOf<Triple<Int, Int, String>>()
            availableTracks?.groups?.forEachIndexed { groupIndex, group ->
                if (group.type == C.TRACK_TYPE_TEXT) {
                    for (trackIndex in 0 until group.length) {
                        val format = group.getTrackFormat(trackIndex)
                        val language = format.language ?: "unknown"
                        val label = "Subtitle Track ${trackIndex + 1} (${language})"
                        list.add(Triple(groupIndex, trackIndex, label))
                    }
                }
            }
            list
        }
        AlertDialog(
            onDismissRequest = { showSubtitlesDialog = false },
            title = { Text("Subtitles Controls") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("Subtitle delay offset", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { subtitleDelayMs -= 100 }) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease Delay")
                        }
                        Text("${subtitleDelayMs / 1000f}s", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { subtitleDelayMs += 100 }) {
                            Icon(Icons.Default.Add, contentDescription = "Increase Delay")
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                disableSubtitles()
                                selectedSubtitleTrack = "Off"
                                showSubtitlesDialog = false
                            }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedSubtitleTrack == "Off",
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Subtitles Disabled", style = MaterialTheme.typography.bodyLarge)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                subtitleFilePicker.launch("*/*")
                                showSubtitlesDialog = false
                            }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = loadedSubtitleUri != null && selectedSubtitleTrack == "External",
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(if (loadedSubtitleUri != null) "External Subtitle Loaded" else "Load External Subtitle (SRT)", style = MaterialTheme.typography.bodyLarge)
                    }

                    if (subtitleTracks.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                        Text("Embedded Subtitle Tracks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))

                        subtitleTracks.forEach { (groupIndex, trackIndex, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectSubtitleTrack(groupIndex, trackIndex)
                                        selectedSubtitleTrack = label
                                        showSubtitlesDialog = false
                                    }
                                    .padding(vertical = 12.dp, horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedSubtitleTrack == label,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSubtitlesDialog = false }) { Text("Close") }
            }
        )
    }

    // Sleep Timer Dialog
    if (showSleepTimerDialog) {
        val sleepOptions = listOf(0, 10, 15, 30, 45, 60, -1)
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column {
                    sleepOptions.forEach { opt ->
                        val label = when (opt) {
                            0 -> "Off"
                            -1 -> "End of Video"
                            else -> "$opt Minutes"
                        }
                        val isSelected = when (opt) {
                            0 -> sleepTimerMinutes == 0 && !pauseAtVideoEnd
                            -1 -> pauseAtVideoEnd
                            else -> sleepTimerMinutes == opt
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (opt == -1) {
                                        pauseAtVideoEnd = true
                                        sleepTimerMinutes = 0
                                        sleepTimerRemainingSeconds = 0
                                    } else {
                                        pauseAtVideoEnd = false
                                        sleepTimerMinutes = opt
                                        sleepTimerRemainingSeconds = opt * 60
                                    }
                                    showSleepTimerDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                showSleepTimerDialog = false
                                showCustomSleepDialog = true
                            }
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = false, onClick = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Custom Minutes...", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) { Text("Close") }
            }
        )
    }

    // Custom sleep delay selector
    if (showCustomSleepDialog) {
        var customInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomSleepDialog = false },
            title = { Text("Custom Sleep Timer") },
            text = {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it.filter { char -> char.isDigit() } },
                    label = { Text("Minutes") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val minutes = customInput.toIntOrNull() ?: 0
                        if (minutes > 0) {
                            pauseAtVideoEnd = false
                            sleepTimerMinutes = minutes
                            sleepTimerRemainingSeconds = minutes * 60
                        }
                        showCustomSleepDialog = false
                    }
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSleepDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Advanced Video Player Settings Bottom Sheet
    if (showSettingsBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsBottomSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Player Settings & Gestures",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))

                Text("Gestures Options", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Brightness Drag Gesture")
                    Switch(
                        checked = isBrightnessGestureEnabled,
                        onCheckedChange = {
                            isBrightnessGestureEnabled = it
                            savePref("brightness_gesture", it)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Volume Drag Gesture")
                    Switch(
                        checked = isVolumeGestureEnabled,
                        onCheckedChange = {
                            isVolumeGestureEnabled = it
                            savePref("volume_gesture", it)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Horizontal Swipe Seek")
                    Switch(
                        checked = isHorizontalSeekEnabled,
                        onCheckedChange = {
                            isHorizontalSeekEnabled = it
                            savePref("horizontal_seek", it)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Double-Tap Seeking")
                    Switch(
                        checked = isDoubleTapEnabled,
                        onCheckedChange = {
                            isDoubleTapEnabled = it
                            savePref("double_tap", it)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Pinch to Zoom Gesture")
                    Switch(
                        checked = isPinchZoomEnabled,
                        onCheckedChange = {
                            isPinchZoomEnabled = it
                            savePref("pinch_zoom", it)
                        }
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                Text("Seek Configuration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Double-Tap Seek Amount")
                    var expandedSeekDropdown by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { expandedSeekDropdown = true }) {
                            Text("${seekAmount} seconds")
                        }
                        DropdownMenu(expanded = expandedSeekDropdown, onDismissRequest = { expandedSeekDropdown = false }) {
                            listOf(5, 10, 15, 30).forEach { s ->
                                DropdownMenuItem(
                                    text = { Text("$s seconds") },
                                    onClick = {
                                        seekAmount = s
                                        savePref("seek_amount", s)
                                        expandedSeekDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                Text("Controls Auto-Hide", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide Controls Overlay after")
                    var expandedTimeoutDropdown by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { expandedTimeoutDropdown = true }) {
                            Text(if (autoHideTimeoutSecs == 0) "Never" else "${autoHideTimeoutSecs} seconds")
                        }
                        DropdownMenu(expanded = expandedTimeoutDropdown, onDismissRequest = { expandedTimeoutDropdown = false }) {
                            listOf(3, 5, 10, 0).forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(if (s == 0) "Never" else "$s seconds") },
                                    onClick = {
                                        autoHideTimeoutSecs = s
                                        savePref("auto_hide_secs", s)
                                        expandedTimeoutDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                Text("Speed Preference", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Remember Last Playback Speed")
                    Switch(
                        checked = rememberSpeed,
                        onCheckedChange = {
                            rememberSpeed = it
                            savePref("remember_speed", it)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { showSettingsBottomSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Settings")
                }
            }
        }
    }

    // Play Queue bottom sheet
    if (showQueueBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueBottomSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .heightIn(max = 400.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playing Queue (${playlist.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { shuffleEnabled = !shuffleEnabled }) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = {
                            val nextMode = when (repeatMode) {
                                VideoRepeatMode.OFF -> VideoRepeatMode.ALL
                                VideoRepeatMode.ALL -> VideoRepeatMode.ONE
                                VideoRepeatMode.ONE -> VideoRepeatMode.OFF
                            }
                            repeatMode = nextMode
                        }) {
                            Icon(
                                imageVector = repeatMode.icon,
                                contentDescription = repeatMode.displayName,
                                tint = if (repeatMode != VideoRepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(playlist) { index, itemVideo ->
                        val isCurrent = index == currentVideoIndex
                        val cardBg = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                        val cardContentColor = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = cardBg,
                                contentColor = cardContentColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    currentVideoIndex = index
                                    showQueueBottomSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isCurrent) Icons.Default.PlayArrow else Icons.Default.Movie,
                                    contentDescription = null,
                                    tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = itemVideo.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatDuration(itemVideo.durationMs),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { showQueueBottomSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close Queue")
                }
            }
        }
    }

    // Video Details Bottom Sheet (reused existing component)
    if (showDetailsSheet) {
        VideoDetailsBottomSheet(
            video = currentVideo,
            onDismiss = { showDetailsSheet = false }
        )
    }
}

@Composable
private fun CinemaHudPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
        } else {
            Color(0xFF18181D).copy(alpha = 0.85f)
        },
        border = BorderStroke(
            width = 0.75.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            } else {
                Color.White.copy(alpha = 0.08f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
            )
        }
    }
}

@Composable
fun AudityVideoSeekBar(
    currentPositionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val currentFraction = remember(currentPositionMs, durationMs, isDragging, dragFraction) {
        if (isDragging) {
            dragFraction
        } else if (durationMs > 0) {
            (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    val displayPosition = if (isDragging) (dragFraction * durationMs).toLong() else currentPositionMs

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = formatDuration(displayPosition),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )

        // Custom Slim Scrub Track (3dp visual height with generous 36dp touch target)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0 && size.width > 0) {
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            val targetMs = (fraction * durationMs).toLong()
                            onSeek(targetMs)
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            if (size.width > 0) {
                                dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                            }
                        },
                        onDragEnd = {
                            if (durationMs > 0) {
                                val targetMs = (dragFraction * durationMs).toLong()
                                onSeek(targetMs)
                            }
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            if (size.width > 0) {
                                dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Background Inactive Track (2.5dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.35f))
            )

            // Active Track (3dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth(currentFraction)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )

            // Scrubbing Thumb
            Box(
                modifier = Modifier
                    .fillMaxWidth(currentFraction)
                    .wrapContentWidth(Alignment.End)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isDragging) 14.dp else 9.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, Color.White, CircleShape)
                )
            }
        }

        Text(
            text = formatDuration(durationMs),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
