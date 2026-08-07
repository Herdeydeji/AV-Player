package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var responseType by remember { mutableStateOf("info") } // info, success, play
    var activeResult by remember { mutableStateOf<AudityAgentEngine.AgentResult?>(null) }
    var showDiagnosticLogs by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current

    val samplePrompts = listOf(
        "⚡ Play energetic tracks",
        "😌 Play something chill",
        "🔥 Play my most played songs",
        "❤️ Play my favorites",
        "🎬 Resume my movie",
        "🌙 Late night listening",
        "📹 Show my videos"
    )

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
            AudityAgentEngine.ActionType.ASK_CLARIFICATION -> {
                responseType = "info"
            }
            AudityAgentEngine.ActionType.NO_MATCH -> {
                responseType = "info"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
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
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Ask Audity",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Autonomous Library-Grounded Media Agent",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Diagnostics Toggle
                IconButton(onClick = { showDiagnosticLogs = !showDiagnosticLogs }) {
                    Icon(
                        imageVector = Icons.Default.BugReport,
                        contentDescription = "Toggle Agent Logs",
                        tint = if (showDiagnosticLogs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
            }

            // Input TextField
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        "Ask Audity... (e.g. 'Play energetic tracks')",
                        style = MaterialTheme.typography.bodyMedium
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
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Submit",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { executeQuery(query) }),
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick suggestion chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Suggested Prompts",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(samplePrompts) { prompt ->
                        SuggestionChip(
                            onClick = {
                                query = prompt.substringAfter(" ")
                                executeQuery(query)
                            },
                            label = {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = SuggestionChipDefaults.suggestionChipBorder(
                                enabled = true,
                                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                        )
                    }
                }
            }

            // Response Feedback Box
            AnimatedVisibility(visible = responseMessage != null) {
                Surface(
                    color = if (responseType == "success") {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = RoundedCornerShape(16.dp),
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
                                tint = if (responseType == "success") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = responseMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (responseType == "success") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Clarification Options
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
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text("Play Song")
                                }
                                Button(
                                    onClick = {
                                        activeResult?.selectedVideo?.let {
                                            onPlayVideo(it)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary
                                    )
                                ) {
                                    Text("Play Video")
                                }
                            }
                        }
                    }
                }
            }

            // Developer / Agent Inspection Log
            AnimatedVisibility(visible = showDiagnosticLogs && activeResult != null) {
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "🛠️ AGENT DIAGNOSTIC LOG (OBSERVE -> PLAN -> SEARCH -> VERIFY)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Green
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            Text(
                                text = activeResult?.diagnosticLog ?: "No diagnostic log available.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                ),
                                color = Color.LightGray
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

