package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class OnboardingStep(
    val id: Int,
    val title: String,
    val badgeText: String,
    val description: String,
    val featureTip: String,
    val icon: ImageVector,
    val demoType: OnboardingDemoType
)

enum class OnboardingDemoType {
    NAVIGATION_PREVIEW,
    EQUALIZER_BOOST,
    LYRICS_SEEK,
    SEARCH_DISCOVERY
}

private val ONBOARDING_STEPS = listOf(
    OnboardingStep(
        id = 0,
        title = "Welcome to Audity Player",
        badgeText = "STEP 1 OF 4 • MEDIA CENTER",
        description = "Your modern high-resolution audio & video hub. Easily manage local songs, albums, playlists, folders, and video streams in one unified interface.",
        featureTip = "Tap the navigation buttons below to test switching views in real-time!",
        icon = Icons.Default.Headphones,
        demoType = OnboardingDemoType.NAVIGATION_PREVIEW
    ),
    OnboardingStep(
        id = 1,
        title = "Pro Audio EQ & Enhancement",
        badgeText = "STEP 2 OF 4 • AUDIO DSP",
        description = "Elevate your sound with a custom 9-band Equalizer, Bass Boost, Vocal Clarity, Stereo Balance, and Preamp gain controls.",
        featureTip = "Toggle the interactive Bass Boost switch below to preview DSP feedback!",
        icon = Icons.Default.GraphicEq,
        demoType = OnboardingDemoType.EQUALIZER_BOOST
    ),
    OnboardingStep(
        id = 2,
        title = "Synchronized & Offline Lyrics",
        badgeText = "STEP 3 OF 4 • SYNCED LYRICS",
        description = "Enjoy real-time synchronized LRC lyrics. Tap any line to instantly jump playback to that moment, or save lyrics offline with one click.",
        featureTip = "Tap the sample lyric line below to test interactive time seeking!",
        icon = Icons.Default.FormatQuote,
        demoType = OnboardingDemoType.LYRICS_SEEK
    ),
    OnboardingStep(
        id = 3,
        title = "Smart Search & Custom Views",
        badgeText = "STEP 4 OF 4 • DISCOVERY",
        description = "Find tracks, artists, or videos instantly. Switch between list and grid view layouts anytime in Settings for optimal browsing.",
        featureTip = "Tap the search query chip below to see instant result filtering in action!",
        icon = Icons.Default.Search,
        demoType = OnboardingDemoType.SEARCH_DISCOVERY
    )
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun OnboardingTourOverlay(
    onFinishTour: () -> Unit,
    onSkipTour: () -> Unit,
    onNavigateToTab: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var currentStepIndex by remember { mutableIntStateOf(0) }
    val step = ONBOARDING_STEPS[currentStepIndex]

    // Animated border glow
    val infiniteTransition = rememberInfiniteTransition(label = "glow_transition")
    val borderAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f))
            .padding(20.dp)
            .testTag("onboarding_tour_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .shadow(elevation = 24.dp, shape = RoundedCornerShape(28.dp))
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = borderAlpha * 0.7f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = borderAlpha)
                        )
                    ),
                    shape = RoundedCornerShape(28.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Header Row (Step Badge & Skip)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = step.badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    TextButton(
                        onClick = onSkipTour,
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = "Skip Tour",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                // Step Icon Badge
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = step.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Title & Description
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) + slideInHorizontally(initialOffsetX = { 80 }) with
                                fadeOut(animationSpec = tween(180)) + slideOutHorizontally(targetOffsetX = { -80 })
                    },
                    label = "step_content_anim"
                ) { currentStep ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = currentStep.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = currentStep.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }

                // Interactive Demo Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (step.demoType) {
                        OnboardingDemoType.NAVIGATION_PREVIEW -> {
                            InteractiveNavigationDemo(onNavigateToTab = onNavigateToTab)
                        }
                        OnboardingDemoType.EQUALIZER_BOOST -> {
                            InteractiveEqualizerDemo()
                        }
                        OnboardingDemoType.LYRICS_SEEK -> {
                            InteractiveLyricsDemo()
                        }
                        OnboardingDemoType.SEARCH_DISCOVERY -> {
                            InteractiveSearchDemo()
                        }
                    }
                }

                Text(
                    text = step.featureTip,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )

                // Progress Indicator Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ONBOARDING_STEPS.forEachIndexed { index, _ ->
                        val isActive = index == currentStepIndex
                        val width by animateDpAsState(
                            targetValue = if (isActive) 24.dp else 8.dp,
                            animationSpec = tween(250),
                            label = "dot_width"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(width)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Bottom Buttons Row (Back & Next / Finish)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStepIndex > 0) {
                        OutlinedButton(
                            onClick = { currentStepIndex-- },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("onboarding_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (currentStepIndex < ONBOARDING_STEPS.size - 1) {
                        Button(
                            onClick = {
                                currentStepIndex++
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("onboarding_next_button")
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "Next",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = onFinishTour,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("onboarding_finish_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Finish",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Get Started!")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveNavigationDemo(onNavigateToTab: (String) -> Unit) {
    var selectedTab by remember { mutableStateOf("home") }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Interactive View Switcher:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "home" to "Home",
                "library" to "Music",
                "videos" to "Videos",
                "playlists" to "Playlists"
            ).forEach { (tabId, label) ->
                val isSelected = selectedTab == tabId
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedTab = tabId
                        onNavigateToTab(tabId)
                    },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
    }
}

@Composable
private fun InteractiveEqualizerDemo() {
    var isBassBoosted by remember { mutableStateOf(true) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = if (isBassBoosted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Dynamic Bass Boost (+6dB)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Switch(
                checked = isBassBoosted,
                onCheckedChange = { isBassBoosted = it }
            )
        }

        // Animated Frequency Bars
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 8.dp)
        ) {
            listOf(0.4f, 0.9f, 0.7f, 0.5f, 0.8f, 0.6f, 0.95f, 0.45f).forEachIndexed { index, baseHeight ->
                val targetFactor = if (isBassBoosted) (baseHeight * 1.3f).coerceAtMost(1f) else baseHeight * 0.4f
                val animatedHeight by animateFloatAsState(
                    targetValue = targetFactor,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "bar_height_$index"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(animatedHeight)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            if (isBassBoosted) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                )
            }
        }
    }
}

@Composable
private fun InteractiveLyricsDemo() {
    var isSeekTested by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isSeekTested) "✓ Audio Seek Triggered to [00:42.5]" else "Tap Line to Test Seek:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isSeekTested) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isSeekTested) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .clickable { isSeekTested = !isSeekTested }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "[00:42.5]",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSeekTested) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "♪ Cause you're a sky full of stars...",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSeekTested) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun InteractiveSearchDemo() {
    var isSearchTested by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Try Sample Search Query:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AssistChip(
            onClick = { isSearchTested = !isSearchTested },
            label = {
                Text(
                    text = if (isSearchTested) "Query: 'Acoustic' (3 Tracks Found)" else "Tap: Search 'Acoustic'",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = if (isSearchTested) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                labelColor = if (isSearchTested) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        )
    }
}
