package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.*
import com.example.ui.theme.StudioMonoStyle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val eyebrow: String,
    val title: String,
    val description: String,
    val badgeText: String,
    val icon: ImageVector,
    @DrawableRes val heroRes: Int,
    val highlights: List<Pair<String, String>>
)

private val ONBOARDING_SLIDES = listOf(
    OnboardingSlide(
        eyebrow = "01 • PERSONAL STUDIO",
        title = "Music & Cinema, Crafted for Focus",
        description = "Browse local songs, albums, folders, and videos inside a clean glassmorphic workspace. Follow time-synced LRC lyrics, save them locally, or lock private files in your PIN Vault.",
        badgeText = "MUSIC • CINEMA • VAULT",
        icon = Icons.Default.Headphones,
        heroRes = R.drawable.img_onboarding_hub,
        highlights = listOf(
            "LYRICS" to "Tap-to-seek synced LRC",
            "VAULT" to "PIN-protected private media",
            "PLAYBACK" to "Instant gapless local engine"
        )
    ),
    OnboardingSlide(
        eyebrow = "02 • SOUND ENGINEERING",
        title = "Studio Punch Bass, Kick & Clarity",
        description = "Driven by a real-time 32-bit float Biquad DSP and Android DynamicsProcessing. Sub-bass hits deeper, kicks snap tightly, low-mid mud is cleared, and vocals shine without clipping.",
        badgeText = "STUDIO PUNCH • ACTIVE BY DEFAULT",
        icon = Icons.Default.GraphicEq,
        heroRes = R.drawable.img_onboarding_sound,
        highlights = listOf(
            "SUB & KICK" to "+4.8 dB tight low-end punch",
            "CLARITY" to "-2.8 dB mud cut @ 280 Hz",
            "LIMITER" to "Zero-clip studio headroom"
        )
    ),
    OnboardingSlide(
        eyebrow = "03 • UNIVERSAL CODECS & P2P",
        title = "Play Any File. Share With Zero Data.",
        description = "Hardware-first decoding with automatic FFmpeg fallback plays MKV, AVI, FLAC, AC3, and DTS smoothly. Send songs and movies between nearby phones via Wi-Fi Direct Smartshare.",
        badgeText = "FFMPEG + SMARTSHARE P2P",
        icon = Icons.Default.SwapHoriz,
        heroRes = R.drawable.img_onboarding_share,
        highlights = listOf(
            "FORMATS" to "MKV, AVI, FLAC, AC3, DTS",
            "OPEN WITH" to "Direct file picker & intents",
            "P2P" to "High-speed Wi-Fi Direct sharing"
        )
    ),
    OnboardingSlide(
        eyebrow = "04 • LIBRARY SETUP",
        title = "Connect Your Media Library",
        description = "Allow storage access so Audity can index your music and videos directly on your device—or skip scanning and open individual files anytime.",
        badgeText = "ON-DEVICE INDEXING",
        icon = Icons.Default.LibraryMusic,
        heroRes = R.drawable.img_onboarding_library,
        highlights = listOf(
            "AUDIO" to "MP3, M4A, FLAC, OPUS, WAV",
            "VIDEO" to "MP4, MKV, AVI, MOV, TS",
            "EQ" to "9-band studio tuner in Settings"
        )
    )
)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun OnboardingScreen(
    isReplay: Boolean = false,
    onFinishOnboarding: (scanLibrary: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_SLIDES.size })
    val coroutineScope = rememberCoroutineScope()

    val mediaPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VIDEO
            )
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    val permissionsState = rememberMultiplePermissionsState(permissions = mediaPermissions)
    var awaitingPermissionAutoFinish by remember { mutableStateOf(false) }

    LaunchedEffect(permissionsState.allPermissionsGranted, awaitingPermissionAutoFinish) {
        if (awaitingPermissionAutoFinish && permissionsState.allPermissionsGranted) {
            awaitingPermissionAutoFinish = false
            onFinishOnboarding(true)
        }
    }

    BackHandler(enabled = pagerState.currentPage > 0 || isReplay) {
        if (pagerState.currentPage > 0) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
        } else if (isReplay) {
            onFinishOnboarding(false)
        }
    }

    val isLastPage = pagerState.currentPage == ONBOARDING_SLIDES.lastIndex

    AudityCanvasBackdrop(modifier = modifier.testTag("onboarding_screen")) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0B0C0D),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_audity_emblem),
                            contentDescription = "Audity Emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = "AUDITY",
                        style = StudioMonoStyle,
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (!isLastPage) {
                    val skipInteraction = remember { MutableInteractionSource() }
                    AudityGlassSurface(
                        onClick = {
                            if (isReplay) {
                                onFinishOnboarding(false)
                            } else {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(ONBOARDING_SLIDES.lastIndex)
                                }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        tintAlpha = 0.68f,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isReplay) "Close" else "Skip",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    AudityGlassSurface(
                        shape = RoundedCornerShape(50),
                        tintAlpha = 0.72f
                    ) {
                        Text(
                            text = "04 / 04",
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Swipeable Full-Screen Slides
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val slide = ONBOARDING_SLIDES[page]
                OnboardingSlidePage(
                    slide = slide,
                    isPermissionGranted = permissionsState.allPermissionsGranted,
                    isSetupPage = page == ONBOARDING_SLIDES.lastIndex
                )
            }

            // Bottom Frosted Controls Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isLastPage) {
                    val primaryInteraction = remember { MutableInteractionSource() }
                    if (permissionsState.allPermissionsGranted) {
                        Button(
                            onClick = { onFinishOnboarding(true) },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .iosSpringPress(interactionSource = primaryInteraction)
                                .testTag("onboarding_finish_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isReplay) "Scan & Return to Audity" else "Scan Library & Get Started",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                awaitingPermissionAutoFinish = true
                                permissionsState.launchMultiplePermissionRequest()
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .iosSpringPress(interactionSource = primaryInteraction)
                                .testTag("onboarding_allow_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LibraryMusic,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Allow Access & Scan Library",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    AudityGlassSurface(
                        onClick = { onFinishOnboarding(false) },
                        shape = RoundedCornerShape(18.dp),
                        tintAlpha = 0.65f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_continue_without_scan_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (permissionsState.allPermissionsGranted) "Enter Without Rescanning" else "Continue Without Scanning",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Spring Capsule Pager Indicators
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(ONBOARDING_SLIDES.size) { idx ->
                                val isSelected = pagerState.currentPage == idx
                                val pillWidth by animateDpAsState(
                                    targetValue = if (isSelected) 28.dp else 8.dp,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "indicator_width"
                                )
                                val pillColor by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "indicator_color"
                                )
                                Box(
                                    modifier = Modifier
                                        .width(pillWidth)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(pillColor)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (pagerState.currentPage > 0) {
                                AudityGlassIconButton(
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Previous slide",
                                    onClick = {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    },
                                    visualSize = 48.dp,
                                    modifier = Modifier.testTag("onboarding_back_button")
                                )
                            }

                            val nextInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .iosSpringPress(interactionSource = nextInteraction)
                                    .testTag("onboarding_next_button")
                            ) {
                                Text(
                                    text = "Next",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingSlidePage(
    slide: OnboardingSlide,
    isPermissionGranted: Boolean,
    isSetupPage: Boolean
) {
    val bgColor = MaterialTheme.colorScheme.background

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Framed Obsidian Glass Hero Visual
        AudityGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
            shape = RoundedCornerShape(26.dp),
            tintAlpha = 0.78f,
            shadowElevation = 16.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(id = slide.heroRes),
                    contentDescription = slide.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    1.0f to bgColor.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                AudityGlassSurface(
                    shape = RoundedCornerShape(50),
                    accentHighlight = true,
                    tintAlpha = 0.85f,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = slide.badgeText,
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Copy Block
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = slide.eyebrow,
                style = StudioMonoStyle,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = slide.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = slide.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Inset Glass Spec Strip
        AudityGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            tintAlpha = 0.72f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                slide.highlights.forEachIndexed { index, (key, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = key,
                            style = StudioMonoStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (index < slide.highlights.lastIndex) {
                        AudityInsetDivider(startPadding = 0.dp)
                    }
                }
            }
        }

        if (isSetupPage && isPermissionGranted) {
            AudityGlassSurface(
                accentHighlight = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Media permission already granted — tap below to scan your files.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
