package com.example.transfer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Song
import com.example.data.model.Video
import com.example.transfer.model.TransferMetadata
import com.example.transfer.model.TransferState
import com.example.transfer.viewmodel.FileTransferViewModel
import com.example.ui.components.AudityCanvasBackdrop
import com.example.ui.components.AudityGlassIconButton
import com.example.ui.components.AudityGlassSurface
import com.example.ui.components.iosSpringPress
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioMonoStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileTransferScreen(
    viewModel: FileTransferViewModel,
    songs: List<Song>,
    videos: List<Video>,
    onNavigateBack: () -> Unit,
    onCompleteRescanMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedModeTab by remember { mutableIntStateOf(0) } // 0: Send, 1: Receive, 2: History

    val selectedSongIds by viewModel.selectedSongIds.collectAsStateWithLifecycle()
    val selectedVideoIds by viewModel.selectedVideoIds.collectAsStateWithLifecycle()
    val discoveredDevices by viewModel.discoveredDevices.collectAsStateWithLifecycle()
    val transferState by viewModel.transferState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    val isWifiOn by viewModel.isWifiOn.collectAsStateWithLifecycle()
    val isLocationOn by viewModel.isLocationOn.collectAsStateWithLifecycle()
    val isPermissionGranted by viewModel.isPermissionGranted.collectAsStateWithLifecycle()
    val p2pSupported by viewModel.p2pSupported.collectAsStateWithLifecycle()

    val deviceName = remember { viewModel.getDeviceName() }

    val totalSelectedCount = selectedSongIds.size + selectedVideoIds.size

    val selectedSongsSize = remember(selectedSongIds, songs) {
        val map = songs.associateBy { it.id }
        selectedSongIds.sumOf { map[it]?.fileSize ?: 0L }
    }

    val selectedVideosSize = remember(selectedVideoIds, videos) {
        val map = videos.associateBy { it.id }
        selectedVideoIds.sumOf { map[it]?.sizeBytes ?: 0L }
    }

    val totalSelectedSizeBytes = selectedSongsSize + selectedVideosSize

    LaunchedEffect(selectedModeTab) {
        viewModel.checkDeviceSettings()
        if (selectedModeTab == 1 && transferState is TransferState.Idle) {
            viewModel.startReceiverMode()
        }
    }

    BackHandler {
        if (selectedModeTab == 0 && transferState !is TransferState.Idle) {
            viewModel.resetToIdle()
        } else {
            viewModel.resetToIdle()
            onNavigateBack()
        }
    }

    AudityCanvasBackdrop(modifier = modifier.testTag("file_transfer_screen")) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 10.dp, bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AudityGlassIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                onClick = {
                                    viewModel.resetToIdle()
                                    onNavigateBack()
                                },
                                visualSize = 40.dp,
                                modifier = Modifier.testTag("transfer_back_button")
                            )

                            Column {
                                Text(
                                    text = "WI-FI DIRECT P2P",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = "Smartshare",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        AudityGlassSurface(
                            shape = CircleShape,
                            tintAlpha = 0.72f
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = "OFFLINE",
                                    style = StudioMonoStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (selectedModeTab == 0 && transferState is TransferState.Idle) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        AudityGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            tintAlpha = 0.88f,
                            shadowElevation = 14.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (totalSelectedCount == 0) {
                                            "No files selected"
                                        } else {
                                            "$totalSelectedCount ${if (totalSelectedCount == 1) "file" else "files"} ready"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (totalSelectedCount > 0) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (totalSelectedCount == 0) {
                                            "Choose songs or videos above"
                                        } else {
                                            "TOTAL ${formatFileSize(totalSelectedSizeBytes)}"
                                        },
                                        style = if (totalSelectedCount > 0) StudioMonoStyle else MaterialTheme.typography.bodySmall,
                                        color = if (totalSelectedCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Button(
                                    onClick = { viewModel.startDiscovery() },
                                    enabled = totalSelectedCount > 0,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .iosSpringPress(enabled = totalSelectedCount > 0)
                                        .testTag("transfer_send_continue_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WifiTethering,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Find Devices",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Frosted Glass 3-Mode Segmented Control
                AudityGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                    tintAlpha = 0.72f
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabsList = listOf(
                            Triple(0, Icons.Default.CloudUpload, "Send"),
                            Triple(1, Icons.Default.CloudDownload, "Receive"),
                            Triple(2, Icons.Default.History, "History")
                        )

                        tabsList.forEach { (index, icon, label) ->
                            val isSelected = selectedModeTab == index
                            val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                            val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .iosSpringPress(pressedScale = 0.96f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(containerColor)
                                    .clickable {
                                        selectedModeTab = index
                                        if (index == 0) {
                                            viewModel.resetToIdle()
                                        } else if (index == 1) {
                                            viewModel.startReceiverMode()
                                        }
                                    }
                                    .testTag(
                                        when (index) {
                                            0 -> "mode_tab_send"
                                            1 -> "mode_tab_receive"
                                            else -> "mode_tab_history"
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = contentColor
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = contentColor
                                    )
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedModeTab) {
                        0 -> { // SEND MODE
                            when (val state = transferState) {
                                is TransferState.Idle -> {
                                    SendFileSelectionTab(
                                        songs = songs,
                                        videos = videos,
                                        selectedSongIds = selectedSongIds,
                                        selectedVideoIds = selectedVideoIds,
                                        onToggleSong = { viewModel.toggleSongSelection(it) },
                                        onSelectAllSongs = { viewModel.selectAllSongs(songs) },
                                        onDeselectAllSongs = { viewModel.deselectAllSongs() },
                                        onToggleVideo = { viewModel.toggleVideoSelection(it) },
                                        onSelectAllVideos = { viewModel.selectAllVideos(videos) },
                                        onDeselectAllVideos = { viewModel.deselectAllVideos() },
                                        onProceedToDiscovery = { viewModel.startDiscovery() },
                                        onRescanMedia = onCompleteRescanMedia
                                    )
                                }
                                is TransferState.Discovering -> {
                                    DeviceDiscoveryView(
                                        deviceName = deviceName,
                                        discoveredDevices = discoveredDevices,
                                        onConnectToDevice = { device ->
                                            viewModel.connectToDevice(device, songs, videos)
                                        },
                                        onCancelDiscovery = { viewModel.resetToIdle() },
                                        isWifiOn = isWifiOn,
                                        isLocationOn = isLocationOn,
                                        isPermissionGranted = isPermissionGranted,
                                        p2pSupported = p2pSupported,
                                        onOpenWifiSettings = { viewModel.openWifiSettings() },
                                        onOpenLocationSettings = { viewModel.openLocationSettings() },
                                        onOpenAppSettings = { viewModel.openAppSettings() },
                                        onRefreshSettings = { viewModel.checkDeviceSettings() },
                                        onSearchAgain = { viewModel.startDiscovery() }
                                    )
                                }
                                is TransferState.Connecting -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AudityGlassSurface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .widthIn(max = 420.dp),
                                            shape = RoundedCornerShape(26.dp),
                                            tintAlpha = 0.78f
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(28.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(16.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(48.dp),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Connecting to ${state.deviceName}...",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    textAlign = TextAlign.Center
                                                )
                                                OutlinedButton(
                                                    onClick = { viewModel.cancelTransfer() },
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .iosSpringPress()
                                                        .testTag("cancel_connecting_button")
                                                ) {
                                                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                                is TransferState.WaitingVerification -> {
                                    VerificationCodeCard(
                                        code = state.code,
                                        peerName = state.peerName,
                                        isSender = state.isSender,
                                        onCancel = { viewModel.cancelTransfer() }
                                    )
                                }
                                is TransferState.Transferring -> {
                                    TransferProgressView(
                                        state = state,
                                        onCancel = { viewModel.cancelTransfer() }
                                    )
                                }
                                is TransferState.Completed -> {
                                    TransferCompletionCard(
                                        state = state,
                                        onDone = {
                                            viewModel.resetToIdle()
                                            onCompleteRescanMedia()
                                        }
                                    )
                                }
                                is TransferState.Error -> {
                                    TransferErrorCard(
                                        message = state.message,
                                        onRetry = { viewModel.resetToIdle() }
                                    )
                                }
                                else -> {
                                    SendFileSelectionTab(
                                        songs = songs,
                                        videos = videos,
                                        selectedSongIds = selectedSongIds,
                                        selectedVideoIds = selectedVideoIds,
                                        onToggleSong = { viewModel.toggleSongSelection(it) },
                                        onSelectAllSongs = { viewModel.selectAllSongs(songs) },
                                        onDeselectAllSongs = { viewModel.deselectAllSongs() },
                                        onToggleVideo = { viewModel.toggleVideoSelection(it) },
                                        onSelectAllVideos = { viewModel.selectAllVideos(videos) },
                                        onDeselectAllVideos = { viewModel.deselectAllVideos() },
                                        onProceedToDiscovery = { viewModel.startDiscovery() },
                                        onRescanMedia = onCompleteRescanMedia
                                    )
                                }
                            }
                        }

                        1 -> { // RECEIVE MODE
                            when (val state = transferState) {
                                is TransferState.Discovering, is TransferState.Idle, is TransferState.Connecting -> {
                                    val infiniteTransition = rememberInfiniteTransition(label = "receiver_pulse")
                                    val pulseScale by infiniteTransition.animateFloat(
                                        initialValue = 0.85f,
                                        targetValue = 1.25f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(1500, easing = LinearOutSlowInEasing),
                                            repeatMode = RepeatMode.Reverse
                                        ),
                                        label = "pulse"
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AudityGlassSurface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .widthIn(max = 440.dp),
                                            shape = RoundedCornerShape(26.dp),
                                            tintAlpha = 0.78f
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(28.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(16.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.size(100.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(92.dp)
                                                            .scale(pulseScale)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                    )
                                                    Surface(
                                                        modifier = Modifier.size(64.dp),
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer,
                                                        border = BorderStroke(
                                                            0.75.dp,
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                                        )
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Default.WifiTethering,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(32.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                Text(
                                                    text = "Ready to Receive",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )

                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        0.75.dp,
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                    )
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Phonelink,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Text(
                                                            text = deviceName,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = "Keep this screen open. The sending device will select your phone to initiate a fast offline transfer.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )

                                                Spacer(modifier = Modifier.height(4.dp))

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = "LISTENING FOR PEERS",
                                                        style = StudioMonoStyle,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                is TransferState.WaitingConnectionAcceptance -> {
                                    ConnectionRequestCard(
                                        peerName = state.peerName,
                                        onAccept = { viewModel.respondToIncomingConnection(true) },
                                        onDecline = { viewModel.respondToIncomingConnection(false) }
                                    )
                                }
                                is TransferState.WaitingVerification -> {
                                    VerificationCodeCard(
                                        code = state.code,
                                        peerName = state.peerName,
                                        isSender = false,
                                        onCancel = { viewModel.cancelTransfer() }
                                    )
                                }
                                is TransferState.WaitingTransferConfirmation -> {
                                    IncomingFilesConfirmationCard(
                                        metadata = state.metadata,
                                        onAccept = {
                                            viewModel.confirmIncomingTransfer(true) {
                                                onCompleteRescanMedia()
                                            }
                                        },
                                        onDecline = {
                                            viewModel.confirmIncomingTransfer(false) {
                                                onCompleteRescanMedia()
                                            }
                                        }
                                    )
                                }
                                is TransferState.Transferring -> {
                                    TransferProgressView(
                                        state = state,
                                        onCancel = { viewModel.cancelTransfer() }
                                    )
                                }
                                is TransferState.Completed -> {
                                    TransferCompletionCard(
                                        state = state,
                                        onDone = {
                                            viewModel.resetToIdle()
                                            onCompleteRescanMedia()
                                        }
                                    )
                                }
                                is TransferState.Error -> {
                                    TransferErrorCard(
                                        message = state.message,
                                        onRetry = { viewModel.startReceiverMode() }
                                    )
                                }
                            }
                        }

                        2 -> { // HISTORY MODE
                            TransferHistoryView(history = history)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionRequestCard(
    peerName: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(26.dp),
            tintAlpha = 0.78f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Phonelink,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = "Incoming Connection",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "$peerName wants to connect and share files with this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .iosSpringPress()
                            .testTag("decline_connection_button")
                    ) {
                        Text("Decline", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = onAccept,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .iosSpringPress()
                            .testTag("accept_connection_button")
                    ) {
                        Text("Accept", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun VerificationCodeCard(
    code: String,
    peerName: String,
    isSender: Boolean,
    onCancel: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(26.dp),
            tintAlpha = 0.78f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = "Verify Connection",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "SECURITY CODE",
                    style = StudioMonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                ) {
                    Text(
                        text = code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 6.sp,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                    )
                }

                Text(
                    text = "Confirm this verification code matches the code displayed on $peerName.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .iosSpringPress()
                        .testTag("cancel_verification_button")
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun IncomingFilesConfirmationCard(
    metadata: TransferMetadata,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val musicCount = metadata.items.count { it.mediaType == "audio" }
    val videoCount = metadata.items.count { it.mediaType == "video" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(26.dp),
            tintAlpha = 0.78f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = "Incoming File Transfer",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "From ${metadata.senderDeviceName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "FILES SUMMARY",
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (musicCount > 0) {
                            Text(
                                text = "• $musicCount Music ${if (musicCount == 1) "file" else "files"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (videoCount > 0) {
                            Text(
                                text = "• $videoCount Video ${if (videoCount == 1) "file" else "files"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Size",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatFileSize(metadata.totalSize),
                                style = StudioMonoStyle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .iosSpringPress()
                            .testTag("decline_transfer_button")
                    ) {
                        Text("Decline", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = onAccept,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .iosSpringPress()
                            .testTag("accept_transfer_button")
                    ) {
                        Text("Accept", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TransferCompletionCard(
    state: TransferState.Completed,
    onDone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(26.dp),
            accentHighlight = true,
            tintAlpha = 0.80f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.20f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Text(
                    text = "Transfer Complete",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = if (state.isSender) {
                        "${state.totalItems} files sent successfully to ${state.peerName}"
                    } else {
                        "${state.totalItems} files received successfully from ${state.peerName}"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "TRANSFERRED ${formatFileSize(state.totalSizeBytes)}",
                    style = StudioMonoStyle,
                    color = MaterialTheme.colorScheme.primary
                )

                if (!state.isSender) {
                    Text(
                        text = "New files have been scanned and added to your Audity library.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .iosSpringPress()
                        .testTag("transfer_done_button")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TransferErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(26.dp),
            tintAlpha = 0.78f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Text(
                    text = "Transfer Interrupted",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .iosSpringPress()
                        .testTag("transfer_retry_button")
                ) {
                    Text("Done / Retry", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
