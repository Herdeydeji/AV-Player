package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.agent.AudityAgentEngine
import com.example.data.model.Song
import com.example.data.model.Video
import com.example.data.model.VideoProgress

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskAuditySheet(
    songs: List<Song>,
    videos: List<Video>,
    favorites: List<Song>,
    recentlyPlayed: List<Song>,
    continueWatching: List<VideoProgress>,
    currentPlayingSong: Song? = null,
    onPlaySongs: (List<Song>, String) -> Unit,
    onPlayVideo: (Video) -> Unit,
    onNavigateCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var responseMessage by remember { mutableStateOf<String?>(null) }
    var responseType by remember { mutableStateOf("info") }
    var activeResult by remember { mutableStateOf<AudityAgentEngine.AgentResult?>(null) }

    val focusManager = LocalFocusManager.current

    val quickPresets = remember {
        listOf(
            "Energetic tracks",
            "Play something chill",
            "Most played songs",
            "My favorites",
            "Resume my movie",
            "Late night listening",
            "Show my videos"
        )
    }

    fun executeQuery(text: String) {
        focusManager.clearFocus()
        val result = AudityAgentEngine.processRequest(
            rawQuery = text,
            allSongs = songs,
            allVideos = videos,
            favorites = favorites,
            recentlyPlayed = recentlyPlayed,
            continueWatching = continueWatching,
            currentPlayingSong = currentPlayingSong
        )

        activeResult = result
        responseMessage = result.message

        when (result.actionType) {
            AudityAgentEngine.ActionType.PLAY_MUSIC_QUEUE -> {
                responseType = "success"
                if (result.selectedSongs.isNotEmpty()) {
                    onPlaySongs(result.selectedSongs, result.queueTitle)
                }
            }
            AudityAgentEngine.ActionType.PLAY_VIDEO -> {
                responseType = "success"
                if (result.selectedVideo != null) {
                    onPlayVideo(result.selectedVideo)
                }
            }
            AudityAgentEngine.ActionType.NAVIGATE_CATEGORY -> {
                responseType = "success"
                onNavigateCategory("videos")
                onDismiss()
            }
            AudityAgentEngine.ActionType.ASK_CLARIFICATION,
            AudityAgentEngine.ActionType.NO_MATCH -> {
                responseType = "info"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { AuditySheetGrabber() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(
                                0.75.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "QUICK MIX",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Smart Mix & Jump",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                AudityGlassIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    visualSize = 38.dp
                )
            }

            // Input TextField
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        "Type a mood, artist, or 'resume video'...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { executeQuery(query) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Submit",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { executeQuery(query) }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "INSTANT PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(quickPresets) { preset ->
                        AudityGlassSurface(
                            onClick = {
                                query = preset
                                executeQuery(preset)
                            },
                            shape = RoundedCornerShape(14.dp),
                            tintAlpha = 0.72f
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Response Feedback Box
            AnimatedVisibility(visible = responseMessage != null) {
                Surface(
                    color = if (responseType == "success") {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        0.75.dp,
                        if (responseType == "success") {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (responseType == "success") Icons.Default.CheckCircle else Icons.Default.Info,
                                contentDescription = null,
                                tint = if (responseType == "success") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = responseMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (responseType == "success") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (activeResult?.actionType == AudityAgentEngine.ActionType.ASK_CLARIFICATION) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        activeResult?.selectedSongs?.let {
                                            onPlaySongs(it, "Selected Song")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Play Song")
                                }
                                OutlinedButton(
                                    onClick = {
                                        activeResult?.selectedVideo?.let {
                                            onPlayVideo(it)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Play Video")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
