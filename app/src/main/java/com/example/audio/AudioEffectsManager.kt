package com.example.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer

class AudioEffectsManager(private val context: Context) {

    var audioSessionId: Int = 0
        private set

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null

    val audityAudioProcessor = AudityAudioProcessor()

    // Configurable Settings
    var audioEnhancementEnabled: Boolean = true
        set(value) {
            field = value
            applyAllEffects()
        }

    var enhancementStrength: String = "MEDIUM" // "LOW", "MEDIUM", "HIGH"
        set(value) {
            field = value
            applyAllEffects()
        }

    var equalizerPreset: String = "AV_ENHANCED"
        set(value) {
            field = value
            applyAllEffects()
        }

    var bassBoostEnabled: Boolean = true
        set(value) {
            field = value
            applyAllEffects()
        }

    var vocalClarityEnabled: Boolean = true
        set(value) {
            field = value
            applyAllEffects()
        }

    var loudnessEnabled: Boolean = true
        set(value) {
            field = value
            applyAllEffects()
        }

    var stereoBalance: Float = 0f // -1f (Left) to 1f (Right)
        set(value) {
            field = value
            applyAllEffects()
        }

    var monoEnabled: Boolean = false
        set(value) {
            field = value
            applyAllEffects()
        }

    var preampGain: Float = 0f
        set(value) {
            field = value
            applyAllEffects()
        }

    var customEqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        set(value) {
            field = value
            applyAllEffects()
        }

    fun updateSessionId(sessionId: Int) {
        if (this.audioSessionId == sessionId && equalizer != null) return
        this.audioSessionId = sessionId
        releaseEffects()
        if (sessionId != 0) {
            try {
                equalizer = Equalizer(0, sessionId).apply { enabled = true }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                bassBoost = BassBoost(0, sessionId).apply { enabled = true }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = true }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                virtualizer = Virtualizer(0, sessionId).apply { enabled = true }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        applyAllEffects()
    }

    fun getActiveBands(): List<Float> {
        return when (equalizerPreset.uppercase()) {
            "ORIGINAL", "FLAT", "DIRECT", "CLEAN" -> listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
            "AV_ENHANCED", "AUDITY_ENHANCED" -> {
                val base = listOf(3.5f, 2f, -0.5f, 0.5f, 1.5f, 2.5f, 2f, 1.5f, 1f)
                if (vocalClarityEnabled) {
                    base.mapIndexed { idx, valDb ->
                        if (idx in 4..6) valDb + 2f else valDb
                    }
                } else base
            }
            "BASS", "BASS_BOOST" -> listOf(6f, 4.5f, 2f, 0.5f, 0f, 0f, 0f, 0f, 0f)
            "TREBLE", "TREBLE_BOOST", "CRISP" -> listOf(0f, 0f, 0f, 0f, 1f, 2f, 4f, 5f, 4f)
            "VOCAL", "VOCAL_CLARITY" -> listOf(-2f, -1f, 0f, 1.5f, 3.5f, 4.5f, 3f, 1.5f, 0.5f)
            "CLASSICAL" -> listOf(4f, 3f, 2f, 1f, -1f, 1f, 2.5f, 3.5f, 4f)
            "POP" -> listOf(-1f, 1.5f, 3f, 4f, 3.5f, 1.5f, -0.5f, 1f, 2f)
            "ROCK" -> listOf(4.5f, 3f, -1f, -1.5f, 0.5f, 2.5f, 4f, 4.5f, 4.5f)
            "GOSPEL" -> listOf(3f, 2.5f, 1f, 1.5f, 3f, 4f, 3.5f, 3f, 2.5f)
            "LOUD" -> listOf(2.5f, 1.5f, 0f, 0.5f, 1f, 1.5f, 2f, 2.5f, 2f)
            "CUSTOM" -> customEqBands
            else -> listOf(3.5f, 2f, -0.5f, 0.5f, 1.5f, 2.5f, 2f, 1.5f, 1f)
        }
    }

    fun applyAllEffects() {
        // 1. Update Custom Audio Processor (Mono & Balance)
        audityAudioProcessor.isMonoEnabled = monoEnabled
        audityAudioProcessor.balance = stereoBalance

        val activeBands = getActiveBands()
        val maxBoost = if (audioEnhancementEnabled) {
            activeBands.maxOrNull()?.coerceAtLeast(0f) ?: 0f
        } else {
            0f
        }

        // Apply preamp headroom protection dynamically to avoid digital clipping
        val finalPreamp = preampGain - maxBoost
        audityAudioProcessor.preampGainDb = finalPreamp

        // 2. Apply Bass Boost
        try {
            val bb = bassBoost
            if (bb != null) {
                if (audioEnhancementEnabled && bassBoostEnabled && bb.strengthSupported) {
                    bb.enabled = true
                    val strengthValue = when (enhancementStrength) {
                        "LOW" -> 300
                        "MEDIUM" -> 550
                        "HIGH" -> 850
                        else -> 550
                    }
                    bb.setStrength(strengthValue.toShort())
                } else {
                    bb.enabled = false
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 3. Apply Loudness Enhancer
        try {
            val le = loudnessEnhancer
            if (le != null) {
                if (audioEnhancementEnabled && loudnessEnabled) {
                    le.enabled = true
                    val gainmB = when (enhancementStrength) {
                        "LOW" -> 150 // +1.5 dB
                        "MEDIUM" -> 300 // +3.0 dB
                        "HIGH" -> 500 // +5.0 dB
                        else -> 300
                    }
                    le.setTargetGain(gainmB)
                } else {
                    le.enabled = false
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 4. Apply Equalizer
        try {
            val eq = equalizer
            if (eq != null) {
                if (audioEnhancementEnabled) {
                    eq.enabled = true
                    val numBands = eq.numberOfBands
                    val bandRange = eq.bandLevelRange
                    val minLevel = bandRange[0].toInt()
                    val maxLevel = bandRange[1].toInt()

                    val uiFrequencies = listOf(60, 120, 250, 500, 1000, 2000, 4000, 8000, 16000)

                    for (i in 0 until 9) {
                        val targetFreqmHz = uiFrequencies[i] * 1000
                        var closestBand: Short = 0
                        var minDiff = Int.MAX_VALUE
                        for (b in 0 until numBands) {
                            val centerFreq = eq.getCenterFreq(b.toShort())
                            val diff = Math.abs(centerFreq - targetFreqmHz)
                            if (diff < minDiff) {
                                minDiff = diff
                                closestBand = b.toShort()
                            }
                        }

                        val baseGain = activeBands[i]
                        val scaledGain = when (enhancementStrength) {
                            "LOW" -> baseGain * 0.6f
                            "MEDIUM" -> baseGain
                            "HIGH" -> baseGain * 1.3f
                            else -> baseGain
                        }

                        val levelmB = (scaledGain * 100).toInt().coerceIn(minLevel, maxLevel).toShort()
                        eq.setBandLevel(closestBand, levelmB)
                    }
                } else {
                    eq.enabled = false
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun releaseEffects() {
        try {
            equalizer?.release()
            equalizer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
        try {
            bassBoost?.release()
            bassBoost = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
        try {
            loudnessEnhancer?.release()
            loudnessEnhancer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
        try {
            virtualizer?.release()
            virtualizer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
