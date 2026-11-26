package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var startAnimation by remember { mutableStateOf(false) }

    val emblemScale by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0.86f,
        animationSpec = tween(
            durationMillis = 680,
            easing = FastOutSlowInEasing
        ),
        label = "splash_emblem_scale"
    )

    val contentAlpha by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0f,
        animationSpec = tween(
            durationMillis = 560,
            easing = LinearOutSlowInEasing
        ),
        label = "splash_content_alpha"
    )

    val wordmarkAlpha by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0f,
        animationSpec = tween(
            durationMillis = 640,
            delayMillis = 120,
            easing = LinearOutSlowInEasing
        ),
        label = "splash_wordmark_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_ambient")

    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "acoustic_ring_pulse"
    )

    val eqPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq_wave_phase"
    )

    LaunchedEffect(Unit) {
        startAnimation = true
        delay(1400)
        onSplashFinished()
    }

    val platinumAccent = MaterialTheme.colorScheme.primary
    val charcoalCanvas = Color(0xFF0B0C0E)
    val emblemTileColor = Color(0xFF0E1014)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(charcoalCanvas)
            .testTag("splash_screen_container"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle platinum ambient glow anchored behind the emblem
        Box(
            modifier = Modifier
                .size(320.dp)
                .alpha(0.12f * contentAlpha)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            platinumAccent,
                            platinumAccent.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(164.dp)
                    .scale(emblemScale)
                    .alpha(contentAlpha)
            ) {
                // Expanding precision hairline acoustic ring
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseRadius = 56.dp.toPx()
                    val maxExpand = 24.dp.toPx()

                    val ring1Radius = baseRadius + (maxExpand * pulseProgress)
                    val ring1Alpha = (1f - pulseProgress) * 0.28f
                    drawCircle(
                        color = platinumAccent.copy(alpha = ring1Alpha),
                        radius = ring1Radius,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    val phase2 = (pulseProgress + 0.5f) % 1f
                    val ring2Radius = baseRadius + (maxExpand * phase2)
                    val ring2Alpha = (1f - phase2) * 0.18f
                    drawCircle(
                        color = platinumAccent.copy(alpha = ring2Alpha),
                        radius = ring2Radius,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Hairline-framed geometric A + soundwave emblem tile
                Surface(
                    modifier = Modifier.size(108.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = emblemTileColor,
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = platinumAccent.copy(alpha = 0.16f)
                    )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_audity_emblem),
                        contentDescription = "Audity Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(wordmarkAlpha)
            ) {
                Text(
                    text = "Audity",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF5F6F8),
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Minimal horizontal platinum hairline accent
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(1.5.dp)
                        .clip(CircleShape)
                        .background(platinumAccent.copy(alpha = 0.65f))
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "LOSSLESS AUDIO  •  HIGH-DEF VIDEO",
                    style = MaterialTheme.typography.labelSmall,
                    color = platinumAccent.copy(alpha = 0.85f),
                    letterSpacing = 1.8.sp
                )
            }

            Spacer(modifier = Modifier.height(44.dp))

            // Synchronized platinum studio harmonic signal indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .height(22.dp)
                    .alpha(wordmarkAlpha)
            ) {
                val weights = listOf(0.42f, 0.78f, 1.0f, 0.82f, 0.52f, 0.88f, 0.45f)
                weights.forEachIndexed { index, base ->
                    val modulated = when (index % 3) {
                        0 -> 0.35f + (0.65f * eqPhase)
                        1 -> 1.0f - (0.55f * eqPhase)
                        else -> 0.5f + (0.5f * kotlin.math.abs(eqPhase - 0.5f) * 2f)
                    }
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((20.dp * base * modulated).coerceAtLeast(4.dp))
                            .clip(CircleShape)
                            .background(
                                platinumAccent.copy(
                                    alpha = if (index == 2 || index == 5) 0.92f else 0.58f
                                )
                            )
                    )
                }
            }
        }
    }
}
