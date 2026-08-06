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
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.model.Video
import com.example.ui.components.VideoDetailsBottomSheet
import com.example.ui.components.formatDuration
import com.example.ui.viewmodel.VideoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class VideoAspectMode(val displayName: String, val resizeMode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT),
    ORIGINAL("Original", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH)
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: Video,
    playlist: List<Video>,
    videoViewModel: VideoViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var currentVideoIndex by remember { mutableIntStateOf(playlist.indexOfFirst { it.id == video.id }.coerceAtLeast(0)) }
    val currentVideo = playlist.getOrElse(currentVideoIndex) { video }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(currentVideo.durationMs) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }

    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    // Gesture Overlay States
    var showGestureOverlay by remember { mutableStateOf(false) }
    var gestureOverlayText by remember { mutableStateOf("") }
    var gestureOverlayIcon by remember { mutableStateOf<androidx.compose.ui.graphics.vector.ImageVector?>(null) }

    var doubleTapSeekFeedback by remember { mutableStateOf<String?>(null) }
    var isDoubleTapLeft by remember { mutableStateOf(false) }

    // Subtitle & Audio tracks
    var availableTracks by remember { mutableStateOf<Tracks?>(null) }
    var selectedSubtitleTrack by remember { mutableStateOf<String?>(null) }
    var selectedAudioTrack by remember { mutableStateOf<String?>(null) }

    // Dialogs & Sheets
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAspectDialog by remember { mutableStateOf(false) }
    var showTrackMenu by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showResumePrompt by remember { mutableStateOf(false) }
    var savedResumePosition by remember { mutableLongStateOf(0L) }

    // SRT File Picker launcher
    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Re-prepare player with external subtitle config
        }
    }

    val activity = remember(context) { context.findActivity() }
    var isLandscape by remember {
        mutableStateOf(
            activity?.resources?.configuration?.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        )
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

    fun createMediaItem(videoItem: Video): MediaItem {
        return MediaItem.Builder()
            .setUri(videoItem.contentUri)
            .setMediaId(videoItem.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(videoItem.title)
                    .setDisplayTitle(videoItem.title)
                    .build()
            )
            .build()
    }

    // Initialize ExoPlayer
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // Check saved resume position on launch
    LaunchedEffect(currentVideo.id) {
        videoViewModel.recordVideoPlayed(currentVideo.id, 0L, currentVideo.durationMs)
        val savedPos = videoViewModel.getSavedResumePosition(currentVideo.id)
        if (savedPos > 5000L) {
            savedResumePosition = savedPos
            showResumePrompt = true
        } else {
            val mediaItem = createMediaItem(currentVideo)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    // Track position update loop & save resume progress
    LaunchedEffect(exoPlayer) {
        while (true) {
            currentPosition = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) {
                duration = exoPlayer.duration
            }
            isPlaying = exoPlayer.isPlaying

            if (currentPosition > 0 && duration > 0) {
                videoViewModel.saveResumePosition(currentVideo.id, currentPosition, duration)
            }
            delay(500)
        }
    }

    // Auto-hide controls timeout
    LaunchedEffect(controlsVisible, isPlaying, isLocked) {
        if (controlsVisible && isPlaying && !isLocked) {
            delay(3500)
            controlsVisible = false
        }
    }

    // Player Event Listener
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    videoViewModel.recordVideoPlayed(currentVideo.id, duration, duration)
                    if (currentVideoIndex < playlist.size - 1) {
                        currentVideoIndex++
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                availableTracks = tracks
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            videoViewModel.saveResumePosition(currentVideo.id, exoPlayer.currentPosition, exoPlayer.duration)
            videoViewModel.recordVideoPlayed(currentVideo.id, exoPlayer.currentPosition, exoPlayer.duration)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("video_player_screen")
    ) {
        // Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = aspectMode.resizeMode
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                playerView.resizeMode = aspectMode.resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Touch & Gesture Interaction Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked) {
                    detectTapGestures(
                        onTap = { offset ->
                            controlsVisible = !controlsVisible
                        },
                        onDoubleTap = { offset ->
                            if (!isLocked) {
                                val isLeft = offset.x < (size.width / 2)
                                if (isLeft) {
                                    val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                                    exoPlayer.seekTo(newPos)
                                    isDoubleTapLeft = true
                                    doubleTapSeekFeedback = "⏪ 10s"
                                } else {
                                    val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(duration)
                                    exoPlayer.seekTo(newPos)
                                    isDoubleTapLeft = false
                                    doubleTapSeekFeedback = "10s ⏩"
                                }
                                coroutineScope.launch {
                                    delay(1000)
                                    doubleTapSeekFeedback = null
                                }
                            }
                        }
                    )
                }
                .pointerInput(isLocked) {
                    var initialTouchX = 0f
                    var initialTouchY = 0f
                    var isDragHorizontal = false
                    var startSeekPos = 0L

                    detectDragGestures(
                        onDragStart = { offset ->
                            initialTouchX = offset.x
                            initialTouchY = offset.y
                            startSeekPos = exoPlayer.currentPosition
                        },
                        onDrag = { change, dragAmount ->
                            if (isLocked) return@detectDragGestures
                            change.consume()

                            val totalDx = change.position.x - initialTouchX
                            val totalDy = change.position.y - initialTouchY

                            if (!showGestureOverlay && (kotlin.math.abs(totalDx) > 20 || kotlin.math.abs(totalDy) > 20)) {
                                isDragHorizontal = kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)
                                showGestureOverlay = true
                            }

                            if (showGestureOverlay) {
                                if (isDragHorizontal) {
                                    val seekDeltaMs = (totalDx * 200).toLong()
                                    val targetPos = (startSeekPos + seekDeltaMs).coerceIn(0, duration)
                                    exoPlayer.seekTo(targetPos)
                                    val formattedTarget = formatDuration(targetPos)
                                    val sign = if (seekDeltaMs >= 0) "+" else ""
                                    gestureOverlayText = "$formattedTarget (${sign}${formatDuration(kotlin.math.abs(seekDeltaMs))})"
                                    gestureOverlayIcon = Icons.Default.FastForward
                                } else {
                                    val isLeftSide = initialTouchX < (size.width / 2)
                                    if (isLeftSide) {
                                        // Screen Brightness Gesture
                                        val activity = context.findActivity()
                                        if (activity != null) {
                                            val window = activity.window
                                            val lp = window.attributes
                                            val currentBrightness = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                                            val newBrightness = (currentBrightness - (dragAmount.y / size.height)).coerceIn(0.05f, 1.0f)
                                            lp.screenBrightness = newBrightness
                                            window.attributes = lp
                                            gestureOverlayText = "Brightness: ${(newBrightness * 100).toInt()}%"
                                            gestureOverlayIcon = Icons.Default.Brightness6
                                        }
                                    } else {
                                        // System Volume Gesture
                                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val delta = -dragAmount.y / 20
                                        val newVol = (curVol + delta).toInt().coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                        val volPercent = if (maxVol > 0) (newVol * 100) / maxVol else 0
                                        gestureOverlayText = "Volume: $volPercent%"
                                        gestureOverlayIcon = if (newVol == 0) Icons.Default.VolumeOff else Icons.Default.VolumeUp
                                    }
                                }
                            }
                        },
                        onDragEnd = {
                            showGestureOverlay = false
                        },
                        onDragCancel = {
                            showGestureOverlay = false
                        }
                    )
                }
        )

        // Gesture Feedback Indicator Overlay
        AnimatedVisibility(
            visible = showGestureOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gestureOverlayIcon?.let { icon ->
                        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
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

        // Double Tap Seek Feedback Overlay
        doubleTapSeekFeedback?.let { feedbackText ->
            Box(
                modifier = Modifier
                    .align(if (isDoubleTapLeft) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(32.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.75f),
                    shape = CircleShape
                ) {
                    Text(
                        text = feedbackText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                    )
                }
            }
        }

        // Full Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                // Top Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }

                    Text(
                        text = currentVideo.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )

                    Row {
                        IconButton(onClick = { toggleScreenOrientation() }) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = "Rotate Screen",
                                tint = if (isLandscape) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }

                        IconButton(onClick = { isLocked = !isLocked }) {
                            Icon(
                                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = "Lock",
                                tint = if (isLocked) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }

                        if (!isLocked) {
                            Box {
                                IconButton(onClick = { showTrackMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = Color.White)
                                }

                                DropdownMenu(
                                    expanded = showTrackMenu,
                                    onDismissRequest = { showTrackMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Aspect Ratio ($aspectMode)") },
                                        onClick = {
                                            showTrackMenu = false
                                            showAspectDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.AspectRatio, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Speed (${playbackSpeed}x)") },
                                        onClick = {
                                            showTrackMenu = false
                                            showSpeedDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Speed, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("External Subtitles (SRT)") },
                                        onClick = {
                                            showTrackMenu = false
                                            subtitleFilePicker.launch("application/x-subrip")
                                        },
                                        leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Video Information") },
                                        onClick = {
                                            showTrackMenu = false
                                            showDetailsSheet = true
                                        },
                                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Center Media Controls (Play/Pause, Prev, Next)
                if (!isLocked) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentVideoIndex > 0) currentVideoIndex--
                            },
                            enabled = currentVideoIndex > 0
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Previous",
                                tint = if (currentVideoIndex > 0) Color.White else Color.Gray,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                                exoPlayer.seekTo(newPos)
                            }
                        ) {
                            Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .pointerInput(Unit) {
                                    detectTapGestures {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                        } else {
                                            exoPlayer.play()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(duration)
                                exoPlayer.seekTo(newPos)
                            }
                        ) {
                            Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                        }

                        IconButton(
                            onClick = {
                                if (currentVideoIndex < playlist.size - 1) currentVideoIndex++
                            },
                            enabled = currentVideoIndex < playlist.size - 1
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Next",
                                tint = if (currentVideoIndex < playlist.size - 1) Color.White else Color.Gray,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                } else {
                    // Lock Indicator Notice
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.Black.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Screen Locked • Tap lock icon at top to unlock", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        }
                    }
                }

                // Bottom Timeline & Quick Controls
                if (!isLocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDuration(currentPosition),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { toggleScreenOrientation() }) {
                                    Icon(
                                        imageVector = Icons.Default.ScreenRotation,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isLandscape) "Landscape" else "Portrait", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { showAspectDialog = true }) {
                                    Text(aspectMode.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { showSpeedDialog = true }) {
                                    Text("${playbackSpeed}x", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }

                            Text(
                                text = formatDuration(duration),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Slider(
                            value = if (duration > 0) (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f,
                            onValueChange = { percent ->
                                val targetMs = (percent * duration).toLong()
                                exoPlayer.seekTo(targetMs)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    // Resume Dialog Prompt
    if (showResumePrompt) {
        AlertDialog(
            onDismissRequest = {
                showResumePrompt = false
                val mediaItem = createMediaItem(currentVideo)
                exoPlayer.setMediaItem(mediaItem)
                exoPlayer.prepare()
                exoPlayer.play()
            },
            title = { Text("Resume Video?") },
            text = { Text("Do you want to resume playback from ${formatDuration(savedResumePosition)}?") },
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

    // Aspect Mode Dialog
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

    // Playback Speed Dialog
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

    // Video Details Sheet
    if (showDetailsSheet) {
        VideoDetailsBottomSheet(
            video = currentVideo,
            onDismiss = { showDetailsSheet = false }
        )
    }
}

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
