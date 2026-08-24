package com.example.transfer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.example.transfer.model.TransferState
import com.example.transfer.viewmodel.FileTransferViewModel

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
    val pendingIncomingConnection by viewModel.pendingIncomingConnection.collectAsStateWithLifecycle()
    val pendingIncomingMetadata by viewModel.pendingIncomingMetadata.collectAsStateWithLifecycle()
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
        if (selectedModeTab == 1 && transferState is TransferState.Idle) {
            viewModel.startReceiverMode()
        }
    }

    Scaffold(
        modifier = modifier.testTag("file_transfer_screen"),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.resetToIdle()
                                onNavigateBack()
                            },
                            modifier = Modifier.testTag("transfer_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Smartshare",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 0.5.sp
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "P2P",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Text(
                                text = "High-Speed Peer-to-Peer File Sharing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (selectedModeTab == 0 && transferState is TransferState.Idle) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "$totalSelectedCount items selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total: ${formatFileSize(totalSelectedSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { viewModel.startDiscovery() },
                            enabled = totalSelectedCount > 0,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("transfer_send_continue_button")
                        ) {
                            Text("Find Devices")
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
            // Beautiful modern capsule segmented control
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 1.dp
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
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(containerColor)
                                .clickable {
                                    selectedModeTab = index
                                    if (index == 0) {
                                        viewModel.resetToIdle()
                                    } else if (index == 1) {
                                        viewModel.startReceiverMode()
                                    }
                                }
                                .testTag(if (index == 0) "mode_tab_send" else if (index == 1) "mode_tab_receive" else "mode_tab_history"),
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
                                    onProceedToDiscovery = {
                                        viewModel.startDiscovery()
                                    }
                                )
                            }
                            is TransferState.Discovering -> {
                                DeviceDiscoveryView(
                                    deviceName = deviceName,
                                    discoveredDevices = discoveredDevices,
                                    onConnectToDevice = { device ->
                                        viewModel.connectToDevice(device, songs, videos)
                                    },
                                    onCancelDiscovery = {
                                        viewModel.resetToIdle()
                                    }
                                )
                            }
                            is TransferState.Connecting -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(48.dp))
                                        Text(
                                            text = "Connecting to ${state.deviceName}...",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        OutlinedButton(
                                            onClick = { viewModel.cancelTransfer() },
                                            modifier = Modifier.testTag("cancel_connecting_button")
                                        ) {
                                            Text("Cancel")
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
                                    onProceedToDiscovery = { viewModel.startDiscovery() }
                                )
                            }
                        }
                    }

                    1 -> { // RECEIVE MODE
                        when (val state = transferState) {
                            is TransferState.Discovering, is TransferState.Idle, is TransferState.Connecting -> {
                                val infiniteTransition = rememberInfiniteTransition(label = "receiver_pulse")
                                val pulseScale by infiniteTransition.animateFloat(
                                    initialValue = 0.8f,
                                    targetValue = 1.25f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1500, easing = LinearOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "pulse"
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                        shape = RoundedCornerShape(28.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                                                        .size(90.dp)
                                                        .scale(pulseScale)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(64.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.WifiTethering,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(36.dp)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "Ready to Receive",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )

                                            Surface(
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }

                                            Text(
                                                text = "Keep this screen open. The sending device will select your device to initiate a fast offline transfer.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )

                                            Spacer(modifier = Modifier.height(8.dp))
                                            
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "Waiting for connections...",
                                                    style = MaterialTheme.typography.bodySmall,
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Phonelink,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = "Incoming Connection Request",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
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
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("decline_connection_button")
                    ) {
                        Text("Decline")
                    }

                    Button(
                        onClick = onAccept,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("accept_connection_button")
                    ) {
                        Text("Accept")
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = "Verify Connection",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Security Verification Code:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = code,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        letterSpacing = 4.sp,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                }

                Text(
                    text = "Make sure this verification code matches the code displayed on $peerName.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_verification_button")
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
fun IncomingFilesConfirmationCard(
    metadata: com.example.transfer.model.TransferMetadata,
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = "Incoming File Transfer",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "From: ${metadata.senderDeviceName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Files Summary:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (musicCount > 0) {
                            Text(
                                text = "• $musicCount Music files",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (videoCount > 0) {
                            Text(
                                text = "• $videoCount Video files",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Total Size:",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatFileSize(metadata.totalSize),
                                style = MaterialTheme.typography.titleSmall,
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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("decline_transfer_button")
                    ) {
                        Text("Decline")
                    }

                    Button(
                        onClick = onAccept,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("accept_transfer_button")
                    ) {
                        Text("Accept Transfer")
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Text(
                    text = "Transfer Complete!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = if (state.isSender)
                        "${state.totalItems} files sent successfully to ${state.peerName}"
                    else
                        "${state.totalItems} files received successfully from ${state.peerName}",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Total transferred: ${formatFileSize(state.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!state.isSender) {
                    Text(
                        text = "New files have been scanned and added to your Audity library.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_done_button")
                ) {
                    Text("Done")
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
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            ),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    text = "Transfer Interrupted",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onErrorContainer,
                        contentColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_retry_button")
                ) {
                    Text("Done / Retry")
                }
            }
        }
    }
}
