package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.*

@Composable
fun SoundEngineScreen(
    audioEnhancementEnabled: Boolean,
    enhancementStrength: String,
    equalizerPreset: String,
    bassBoostEnabled: Boolean,
    vocalClarityEnabled: Boolean,
    loudnessEnabled: Boolean,
    stereoBalance: Float,
    monoEnabled: Boolean,
    preampGain: Float,
    eqBands: List<Float>,
    onAudioEnhancementEnabledChange: (Boolean) -> Unit,
    onEnhancementStrengthChange: (String) -> Unit,
    onEqualizerPresetChange: (String) -> Unit,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onVocalClarityEnabledChange: (Boolean) -> Unit,
    onLoudnessEnabledChange: (Boolean) -> Unit,
    onStereoBalanceChange: (Float) -> Unit,
    onMonoEnabledChange: (Boolean) -> Unit,
    onPreampGainChange: (Float) -> Unit,
    onEqBandsChange: (List<Float>) -> Unit,
    onResetAudioSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AudityCanvasBackdrop(modifier = modifier.testTag("sound_engine_screen")) {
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
                        modifier = Modifier.testTag("sound_engine_back_button")
                    )
                    Column {
                        Text(
                            text = "STUDIO AUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Sound Engine",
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
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                AudityInsetGroup(
                    title = "Master Processing",
                    footer = "32-bit float Biquad DSP, harmonic sub-bass exciter, and DynamicsProcessing across Music and Video."
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Audity Sound Engine",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (audioEnhancementEnabled) "Studio DSP Active" else "Bypassed (Original)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (audioEnhancementEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        AudityIosSwitch(
                            checked = audioEnhancementEnabled,
                            onCheckedChange = onAudioEnhancementEnabledChange,
                            modifier = Modifier.testTag("audio_enhancement_switch")
                        )
                    }

                    AudityInsetDivider(startPadding = 64.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "A/B Listening Mode",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val activeLabel = if (equalizerPreset == "STUDIO_PUNCH" || equalizerPreset == "TIKTOK_PUNCH") {
                            "Studio Punch"
                        } else {
                            "DSP Enhanced"
                        }
                        AuditySegmentedControl(
                            options = listOf("Original", activeLabel),
                            selectedIndex = if (audioEnhancementEnabled) 1 else 0,
                            onSelect = { idx -> onAudioEnhancementEnabledChange(idx == 1) }
                        )
                    }

                    AnimatedVisibility(
                        visible = audioEnhancementEnabled,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AudityInsetDivider()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Enhancement Strength",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val strengthLevels = listOf("LOW", "MEDIUM", "HIGH")
                                val strengthLabels = listOf("Low", "Medium", "High")
                                val currentIdx = strengthLevels.indexOf(enhancementStrength).coerceAtLeast(1)
                                AuditySegmentedControl(
                                    options = strengthLabels,
                                    selectedIndex = currentIdx,
                                    onSelect = { idx -> onEnhancementStrengthChange(strengthLevels[idx]) }
                                )
                            }

                            AudityInsetDivider()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Equalizer Presets",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                val presets = listOf(
                                    "STUDIO_PUNCH" to "Studio Punch",
                                    "AV_ENHANCED" to "Audity Master",
                                    "BASS" to "Deep Bass",
                                    "VOCAL" to "Vocal Clarity",
                                    "LOUD" to "Club Loud",
                                    "CRISP" to "Crisp Air",
                                    "POP" to "Pop",
                                    "ROCK" to "Rock",
                                    "GOSPEL" to "Gospel",
                                    "CLASSICAL" to "Classical",
                                    "ORIGINAL" to "Original",
                                    "CUSTOM" to "Custom"
                                )
                                val normalizedPreset = if (equalizerPreset == "TIKTOK_PUNCH") "STUDIO_PUNCH" else equalizerPreset
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    presets.forEach { (presetKey, presetLabel) ->
                                        val selected = normalizedPreset == presetKey
                                        AudityGlassSurface(
                                            onClick = { onEqualizerPresetChange(presetKey) },
                                            shape = RoundedCornerShape(50),
                                            accentHighlight = selected,
                                            tintAlpha = if (selected) 0.90f else 0.65f,
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .background(
                                                        if (selected) MaterialTheme.colorScheme.primary
                                                        else Color.Transparent
                                                    )
                                                    .padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = presetLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AudityInsetDivider()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "9-Band Graphic Equalizer",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))

                                val frequencies = listOf("60 Hz", "120 Hz", "250 Hz", "500 Hz", "1 kHz", "2 kHz", "4 kHz", "8 kHz", "16 kHz")
                                frequencies.forEachIndexed { index, freq ->
                                    val currentBandValue = eqBands.getOrNull(index) ?: 0f
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = freq,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.width(56.dp)
                                        )
                                        Slider(
                                            value = currentBandValue,
                                            onValueChange = { newValue ->
                                                val mutableBands = eqBands.toMutableList()
                                                mutableBands[index] = newValue
                                                onEqBandsChange(mutableBands)
                                                if (equalizerPreset != "CUSTOM") {
                                                    onEqualizerPresetChange("CUSTOM")
                                                }
                                            },
                                            valueRange = -12f..12f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = MaterialTheme.colorScheme.primary,
                                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = String.format("%s%.1f dB", if (currentBandValue >= 0f) "+" else "", currentBandValue),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(58.dp)
                                        )
                                    }
                                }
                            }

                            AudityInsetDivider()

                            EngineToggleRow(
                                title = "Dynamic Bass Punch",
                                subtitle = "Deep sub-bass & kick transient lift",
                                checked = bassBoostEnabled,
                                onCheckedChange = onBassBoostEnabledChange
                            )
                            AudityInsetDivider()
                            EngineToggleRow(
                                title = "Vocal & Melody Clarity",
                                subtitle = "Upper-midrange presence separation",
                                checked = vocalClarityEnabled,
                                onCheckedChange = onVocalClarityEnabledChange
                            )
                            AudityInsetDivider()
                            EngineToggleRow(
                                title = "Smart Loudness Limiter",
                                subtitle = "Zero-clip studio loudness normalization",
                                checked = loudnessEnabled,
                                onCheckedChange = onLoudnessEnabledChange
                            )
                        }
                    }
                }

                AudityInsetGroup(title = "Output & Balance") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preamp",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(68.dp)
                            )
                            Slider(
                                value = preampGain,
                                onValueChange = onPreampGainChange,
                                valueRange = -12f..12f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = String.format("%s%.1f dB", if (preampGain >= 0f) "+" else "", preampGain),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(58.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Balance",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(68.dp)
                            )
                            Slider(
                                value = stereoBalance,
                                onValueChange = onStereoBalanceChange,
                                valueRange = -1f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = when {
                                    stereoBalance < -0.1f -> "Left"
                                    stereoBalance > 0.1f -> "Right"
                                    else -> "Center"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(58.dp)
                            )
                        }
                    }

                    AudityInsetDivider()

                    EngineToggleRow(
                        title = "Mono Output",
                        subtitle = "Combine left & right channels",
                        checked = monoEnabled,
                        onCheckedChange = onMonoEnabledChange
                    )

                    AudityInsetDivider()

                    val resetInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .iosSpringPress(pressedScale = 0.98f, interactionSource = resetInteraction)
                            .clickable(
                                interactionSource = resetInteraction,
                                indication = ripple(bounded = true),
                                onClick = onResetAudioSettings
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SettingsBackupRestore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reset Audio Settings",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun EngineToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AudityIosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
