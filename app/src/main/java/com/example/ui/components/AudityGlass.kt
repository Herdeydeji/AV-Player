package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun isAudityDarkSurface(): Boolean {
    return MaterialTheme.colorScheme.background.luminance() < 0.5f
}

/**
 * Tactile iOS spring press micro-interaction. Scales softly on press and rebounds with spring physics.
 */
fun Modifier.iosSpringPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    if (!enabled) return@composed this
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ios_spring_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Applies native GPU Gaussian backdrop blur on Android 12+ (API 31+) with zero-crash fallback on older OS versions.
 */
fun Modifier.iosBackdropBlur(radiusDp: Dp = 28.dp): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val radiusPx = with(LocalDensity.current) { radiusDp.toPx() }.coerceAtLeast(1f)
        this.graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(
                radiusPx,
                radiusPx,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }
    } else {
        this
    }
}

/**
 * Atmospheric Midnight Obsidian Glass canvas with subtle Warm Amber radial lighting.
 */
@Composable
fun AudityCanvasBackdrop(
    modifier: Modifier = Modifier,
    showSecondaryGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isAudityDarkSurface()
    val baseBg = MaterialTheme.colorScheme.background
    val platinum = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E1014),
                            baseBg,
                            Color(0xFF090A0C)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            baseBg,
                            Color(0xFFEBEDF1),
                            baseBg
                        )
                    )
                }
            )
    ) {
        // Subtle Platinum Mist top-right atmospheric bloom
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 80.dp, y = (-60).dp)
                .size(380.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            platinum.copy(alpha = if (isDark) 0.10f else 0.06f),
                            platinum.copy(alpha = if (isDark) 0.03f else 0.015f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        if (showSecondaryGlow) {
            // Subtle Graphite depth shadow at bottom-left
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-90).dp, y = 20.dp)
                    .size(360.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (isDark) Color(0xFF232832).copy(alpha = 0.28f)
                                else Color(0xFFD5D9E1).copy(alpha = 0.42f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            // Subtle Platinum rim highlight behind floating pill dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 60.dp, y = 70.dp)
                    .size(280.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                platinum.copy(alpha = if (isDark) 0.06f else 0.04f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }

        content()
    }
}

/**
 * Translucent frosted glass surface with top-lit specular sheen, hairline border, and optional iOS spring tap action.
 */
@Composable
fun AudityGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    tintAlpha: Float = 0.72f,
    accentHighlight: Boolean = false,
    shadowElevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isAudityDarkSurface()
    val interactionSource = remember { MutableInteractionSource() }

    val glassTop = if (isDark) {
        if (accentHighlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = (tintAlpha + 0.12f).coerceAtMost(0.95f))
        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = (tintAlpha + 0.08f).coerceAtMost(0.92f))
    } else {
        if (accentHighlight) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
    }

    val glassBottom = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = (tintAlpha - 0.12f).coerceAtLeast(0.48f))
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
    }

    val specularSheen = if (isDark) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to if (accentHighlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.03f),
                0.38f to Color.Transparent,
                1.0f to Color.Transparent
            )
        )
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = 0.55f),
                0.4f to Color.Transparent,
                1.0f to Color.Transparent
            )
        )
    }

    val borderBrush = if (accentHighlight) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                )
            } else {
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                )
            }
        )
    } else if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.075f),
                Color.White.copy(alpha = 0.02f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.70f)
            )
        )
    }

    val pressModifier = if (onClick != null && enabled) {
        Modifier
            .iosSpringPress(enabled = true, pressedScale = 0.965f, interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(if (shadowElevation > 0.dp) Modifier.shadow(shadowElevation, shape, clip = false) else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(colors = listOf(glassTop, glassBottom)))
            .background(specularSheen)
            .then(pressModifier)
    ) {
        Surface(
            modifier = Modifier.matchParentSize(),
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(if (isDark) 0.6.dp else 0.85.dp, borderBrush)
        ) {}
        content()
    }
}

/**
 * Circular frosted glass icon button meeting 48.dp touch target accessibility with crisp iOS bounce.
 */
@Composable
fun AudityGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 40.dp,
    iconSize: Dp = 19.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    active: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .iosSpringPress(pressedScale = 0.90f, interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AudityGlassSurface(
            shape = CircleShape,
            accentHighlight = active,
            tintAlpha = 0.78f,
            modifier = Modifier.size(visualSize)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (active) MaterialTheme.colorScheme.primary else tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/**
 * Custom animated iOS-style pill toggle switch with Warm Amber active track and spring thumb motion.
 */
@Composable
fun AudityIosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAudityDarkSurface()
    val interactionSource = remember { MutableInteractionSource() }
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else if (isDark) {
            Color.White.copy(alpha = 0.14f)
        } else {
            Color.Black.copy(alpha = 0.14f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ios_switch_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ios_switch_thumb"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
            .iosSpringPress(pressedScale = 0.94f, interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(trackColor)
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(24.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

/**
 * iOS Inset Grouped section with optional header label and frosted glass card wrapper.
 */
@Composable
fun AudityInsetGroup(
    title: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        AudityGlassSurface(
            shape = RoundedCornerShape(22.dp),
            tintAlpha = 0.72f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
fun AudityInsetDivider(startPadding: Dp = 16.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startPadding, end = 16.dp),
        thickness = 0.6.dp,
        color = if (isAudityDarkSurface()) Color.White.copy(alpha = 0.055f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

/**
 * iOS-style frosted segmented capsule control.
 */
@Composable
fun AuditySegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    AudityGlassSurface(
        shape = RoundedCornerShape(16.dp),
        tintAlpha = 0.65f,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val bgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "seg_bg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .iosSpringPress(pressedScale = 0.96f, interactionSource = interactionSource)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Centered iOS grabber handle for sheets and expanded modals.
 */
@Composable
fun AuditySheetGrabber(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(
                    if (isAudityDarkSurface()) Color.White.copy(alpha = 0.16f)
                    else Color.Black.copy(alpha = 0.20f)
                )
        )
    }
}
