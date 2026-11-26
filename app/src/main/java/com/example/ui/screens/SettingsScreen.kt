package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Song
import com.example.data.model.SortOrder
import com.example.data.model.StatusItem
import com.example.data.model.ThemeMode
import com.example.ui.components.*

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    sortOrder: SortOrder,
    isScanning: Boolean,
    audioEnhancementEnabled: Boolean,
    equalizerPreset: String,
    songs: List<Song>,
    recentlyPlayed: List<Song>,
    myStatusText: String,
    statusItems: List<StatusItem>,
    vaultPin: String,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onRescanMusic: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenSoundEngine: () -> Unit,
    onOpenSmartshare: () -> Unit,
    onOpenVault: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onUpdateStatusText: (String) -> Unit,
    onAddStatusItem: (String, String?, Long?) -> Unit,
    onDeleteStatusItem: (String) -> Unit,
    onPlaySong: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    var showStatsSheet by remember { mutableStateOf(false) }
    var showVaultDialog by remember { mutableStateOf(false) }

    val activeDspSummary = remember(audioEnhancementEnabled, equalizerPreset) {
        if (!audioEnhancementEnabled) {
            "Bypassed (Original)"
        } else {
            when (equalizerPreset) {
                "STUDIO_PUNCH", "TIKTOK_PUNCH" -> "Studio Punch Active"
                "AV_ENHANCED" -> "Audity Master Active"
                "BASS" -> "Deep Bass Active"
                "VOCAL" -> "Vocal Clarity Active"
                "LOUD" -> "Club Loud Active"
                "CRISP" -> "Crisp Air Active"
                else -> "Custom DSP Active"
            }
        }
    }

    AudityCanvasBackdrop(modifier = modifier.testTag("settings_screen")) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AudityGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("studio_back_button")
                    )
                    Column {
                        Text(
                            text = "STUDIO HUB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Studio & Preferences",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                // Consolidated Studio Tools Group
                AudityInsetGroup(title = "Studio Tools") {
                    StudioHubRow(
                        icon = Icons.Default.GraphicEq,
                        title = "Sound Engine",
                        subtitle = activeDspSummary,
                        onClick = onOpenSoundEngine,
                        testTag = "studio_sound_engine_row"
                    )
                    AudityInsetDivider(startPadding = 64.dp)
                    StudioHubRow(
                        icon = Icons.Default.SwapHoriz,
                        title = "Smartshare P2P",
                        subtitle = "Offline Wi-Fi Direct media transfer",
                        onClick = onOpenSmartshare,
                        testTag = "studio_smartshare_row"
                    )
                    AudityInsetDivider(startPadding = 64.dp)
                    StudioHubRow(
                        icon = Icons.Default.Lock,
                        title = "Private Vault",
                        subtitle = "PIN-locked audio and video files",
                        onClick = { showVaultDialog = true },
                        testTag = "studio_vault_row"
                    )
                    AudityInsetDivider(startPadding = 64.dp)
                    StudioHubRow(
                        icon = Icons.Default.BarChart,
                        title = "Listening Insights",
                        subtitle = "Playback history and session log",
                        onClick = { showStatsSheet = true },
                        testTag = "studio_insights_row"
                    )
                }

                // Media Library & Guide Group
                AudityInsetGroup(title = "Media Library") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Scan Device Storage",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isScanning) "Indexing local audio & video..." else "Refresh tracks, albums, and clips",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        val scanInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = onRescanMusic,
                            enabled = !isScanning,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .iosSpringPress(enabled = !isScanning, interactionSource = scanInteraction)
                                .testTag("settings_rescan_button")
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    AudityInsetDivider(startPadding = 64.dp)

                    StudioHubRow(
                        icon = Icons.Default.Explore,
                        title = "App Walkthrough",
                        subtitle = "Replay welcome overview",
                        onClick = onReplayOnboarding,
                        testTag = "settings_open_onboarding_button"
                    )
                }

                // Appearance Inset Group
                AudityInsetGroup(title = "Appearance") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        AuditySegmentedControl(
                            options = ThemeMode.entries.map { it.displayName },
                            selectedIndex = ThemeMode.entries.indexOf(themeMode).coerceAtLeast(0),
                            onSelect = { idx -> onThemeModeChange(ThemeMode.entries[idx]) }
                        )
                    }
                }

                // Default Sorting Inset Group
                AudityInsetGroup(title = "Default Sorting") {
                    SortOrder.entries.forEachIndexed { index, order ->
                        val isSelected = sortOrder == order
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .iosSpringPress(pressedScale = 0.985f, interactionSource = rowInteraction)
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = ripple(bounded = true)
                                ) { onSortOrderChange(order) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = order.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (index < SortOrder.entries.lastIndex) {
                            AudityInsetDivider()
                        }
                    }
                }

                // Standalone Brand Footer with Geometric Emblem
                AudityGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    tintAlpha = 0.76f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF0E1014),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            shadowElevation = 10.dp,
                            modifier = Modifier.size(62.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_audity_emblem),
                                contentDescription = "Audity Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Audity",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Version 1.152",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        AudityInsetDivider(startPadding = 32.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Created by Adedeji Adebeso",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showStatsSheet) {
        AudityStatsSheet(
            songs = songs,
            recentlyPlayed = recentlyPlayed,
            myStatusText = myStatusText,
            onUpdateStatusText = onUpdateStatusText,
            statusItems = statusItems,
            onAddStatusItem = onAddStatusItem,
            onDeleteStatusItem = onDeleteStatusItem,
            onPlaySong = onPlaySong,
            onDismiss = { showStatsSheet = false }
        )
    }

    if (showVaultDialog) {
        AudityVaultDialog(
            currentVaultPin = vaultPin,
            onUnlocked = {
                showVaultDialog = false
                onOpenVault()
            },
            onDismiss = { showVaultDialog = false }
        )
    }
}

@Composable
private fun StudioHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val rowInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosSpringPress(pressedScale = 0.985f, interactionSource = rowInteraction)
            .clickable(
                interactionSource = rowInteraction,
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
