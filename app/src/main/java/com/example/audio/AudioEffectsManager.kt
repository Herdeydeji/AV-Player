package com.example.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlin.math.abs

class AudioEffectsManager(private val context: Context) {

    var audioSessionId: Int = 0
        private set

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null

    val audityAudioProcessor = AudityAudioProcessor()

    var isDynamicsProcessingActive: Boolean = false
        private set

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

    var equalizerPreset: String = "STUDIO_PUNCH"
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
        if (this.audioSessionId == sessionId && (dynamicsProcessing != null || equalizer != null)) return
        this.audioSessionId = sessionId
        releaseEffects()
        if (sessionId != 0) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    val config = buildDynamicsConfig(
                        strength = enhancementStrength,
                        bassOn = bassBoostEnabled,
                        loudnessOn = loudnessEnabled,
                        vocalOn = vocalClarityEnabled
                    )
                    dynamicsProcessing = DynamicsProcessing(0, sessionId, config).apply {
                        enabled = audioEnhancementEnabled
                    }
                    isDynamicsProcessingActive = true
                } catch (_: Throwable) {
                    isDynamicsProcessingActive = false
                    dynamicsProcessing = null
                }
            }

            try {
                equalizer = Equalizer(0, sessionId).apply { enabled = true }
            } catch (_: Throwable) {
            }
            try {
                bassBoost = BassBoost(0, sessionId).apply { enabled = true }
            } catch (_: Throwable) {
            }
            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId).apply { enabled = true }
            } catch (_: Throwable) {
            }
            try {
                virtualizer = Virtualizer(0, sessionId).apply { enabled = true }
            } catch (_: Throwable) {
            }
        }
        applyAllEffects()
    }

    fun getActiveBands(): List<Float> {
        return when (equalizerPreset.uppercase()) {
            "ORIGINAL", "FLAT", "DIRECT", "CLEAN" -> listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
            "STUDIO_PUNCH", "TIKTOK_PUNCH" -> {
                val base = listOf(4.8f, 4.5f, -2.5f, -0.5f, 1.0f, 3.0f, 2.8f, 2.5f, 3.4f)
                if (vocalClarityEnabled) {
                    base.mapIndexed { idx, valDb -> if (idx in 4..6) valDb + 1.2f else valDb }
                } else base
            }
            "AV_ENHANCED", "AUDITY_ENHANCED" -> {
                val base = listOf(3.5f, 2.2f, -1.0f, 0.5f, 1.5f, 2.5f, 2.2f, 1.8f, 1.4f)
                if (vocalClarityEnabled) {
                    base.mapIndexed { idx, valDb -> if (idx in 4..6) valDb + 1.5f else valDb }
                } else base
            }
            "BASS", "BASS_BOOST" -> listOf(6.0f, 4.8f, 1.5f, 0f, 0.5f, 1.0f, 0.5f, 0f, 0.5f)
            "TREBLE", "TREBLE_BOOST", "CRISP" -> listOf(0f, 0f, -0.5f, 0f, 1.2f, 2.5f, 4.0f, 5.0f, 4.2f)
            "VOCAL", "VOCAL_CLARITY" -> listOf(-1.5f, -0.5f, -1.0f, 1.5f, 3.5f, 4.5f, 3.0f, 1.5f, 0.5f)
            "CLASSICAL" -> listOf(3.5f, 2.5f, 1.5f, 0.5f, -0.5f, 1.0f, 2.5f, 3.5f, 4.0f)
            "POP" -> listOf(1.5f, 2.5f, 1.0f, 2.5f, 3.0f, 2.0f, 0.5f, 1.5f, 2.2f)
            "ROCK" -> listOf(4.2f, 3.0f, -1.5f, -1.5f, 0.5f, 2.5f, 4.0f, 4.2f, 4.0f)
            "GOSPEL" -> listOf(3.0f, 2.5f, 0.5f, 1.5f, 3.0f, 4.0f, 3.5f, 3.0f, 2.5f)
            "LOUD" -> listOf(3.0f, 2.5f, -1.0f, 0.5f, 1.5f, 2.0f, 2.5f, 2.8f, 2.5f)
            "CUSTOM" -> customEqBands
            else -> listOf(4.8f, 4.5f, -2.5f, -0.5f, 1.0f, 3.0f, 2.8f, 2.5f, 3.4f)
        }
    }

    fun applyAllEffects() {
        // 1. Update Custom 32-bit Float PCM DSP Processor
        audityAudioProcessor.isEnhancementEnabled = audioEnhancementEnabled
        audityAudioProcessor.presetName = equalizerPreset
        audityAudioProcessor.enhancementStrength = enhancementStrength
        audityAudioProcessor.bassBoostEnabled = bassBoostEnabled
        audityAudioProcessor.vocalClarityEnabled = vocalClarityEnabled
        audityAudioProcessor.loudnessEnabled = loudnessEnabled
        audityAudioProcessor.isMonoEnabled = monoEnabled
        audityAudioProcessor.balance = stereoBalance
        audityAudioProcessor.preampGainDb = preampGain
        audityAudioProcessor.customEqBands = customEqBands

        val isFlat = !audioEnhancementEnabled ||
            equalizerPreset.uppercase() in setOf("ORIGINAL", "FLAT", "DIRECT", "CLEAN")

        // 2. Update Android DynamicsProcessing (API 28+) for multiband compression + limiting
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val dp = dynamicsProcessing
                if (dp != null) {
                    if (!isFlat) {
                        dp.enabled = true
                        configureDynamicsBands(
                            dp = dp,
                            strength = enhancementStrength,
                            bassOn = bassBoostEnabled,
                            loudnessOn = loudnessEnabled,
                            vocalOn = vocalClarityEnabled
                        )
                    } else {
                        dp.enabled = false
                    }
                }
            } catch (_: Throwable) {
            }
        }

        // 3. Apply complementary BassBoost (moderate strength since Float DSP handles precision sub/kick)
        try {
            val bb = bassBoost
            if (bb != null) {
                if (!isFlat && bassBoostEnabled && bb.strengthSupported) {
                    bb.enabled = true
                    val strengthValue = when (enhancementStrength.uppercase()) {
                        "LOW" -> 180
                        "MEDIUM" -> 320
                        "HIGH" -> 480
                        else -> 320
                    }
                    bb.setStrength(strengthValue.toShort())
                } else {
                    bb.enabled = false
                }
            }
        } catch (_: Throwable) {
        }

        // 4. Apply subtle complementary LoudnessEnhancer when DynamicsProcessing is unavailable
        try {
            val le = loudnessEnhancer
            if (le != null) {
                if (!isFlat && loudnessEnabled && !isDynamicsProcessingActive) {
                    le.enabled = true
                    val gainmB = when (enhancementStrength.uppercase()) {
                        "LOW" -> 120
                        "MEDIUM" -> 240
                        "HIGH" -> 380
                        else -> 240
                    }
                    le.setTargetGain(gainmB)
                } else {
                    le.enabled = false
                }
            }
        } catch (_: Throwable) {
        }

        // 5. Apply light hardware Equalizer trim only when DynamicsProcessing is absent
        try {
            val eq = equalizer
            if (eq != null) {
                if (!isFlat && !isDynamicsProcessingActive) {
                    eq.enabled = true
                    val activeBands = getActiveBands()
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
                            val diff = abs(centerFreq - targetFreqmHz)
                            if (diff < minDiff) {
                                minDiff = diff
                                closestBand = b.toShort()
                            }
                        }

                        // Scale to 35% because AudityAudioProcessor already drives the main biquad curve
                        val baseGain = activeBands[i] * 0.35f
                        val scaledGain = when (enhancementStrength.uppercase()) {
                            "LOW" -> baseGain * 0.65f
                            "HIGH" -> baseGain * 1.25f
                            else -> baseGain
                        }
                        val levelmB = (scaledGain * 100).toInt().coerceIn(minLevel, maxLevel).toShort()
                        eq.setBandLevel(closestBand, levelmB)
                    }
                } else {
                    eq.enabled = false
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun buildDynamicsConfig(
        strength: String,
        bassOn: Boolean,
        loudnessOn: Boolean,
        vocalOn: Boolean
    ): DynamicsProcessing.Config {
        val builder = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            1,
            true,
            5,
            true,
            3,
            false,
            0,
            true
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val mbc = DynamicsProcessing.Mbc(true, true, 3)
            configureMbcObject(mbc, strength, bassOn, loudnessOn, vocalOn)
            builder.setMbcAllChannelsTo(mbc)

            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                1.0f,
                55.0f,
                8.0f,
                -1.5f,
                if (loudnessOn) 0.8f else 0.0f
            )
            builder.setLimiterAllChannelsTo(limiter)
        }
        return builder.build()
    }

    private fun configureDynamicsBands(
        dp: DynamicsProcessing,
        strength: String,
        bassOn: Boolean,
        loudnessOn: Boolean,
        vocalOn: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val mbc = DynamicsProcessing.Mbc(true, true, 3)
        configureMbcObject(mbc, strength, bassOn, loudnessOn, vocalOn)
        dp.setMbcAllChannelsTo(mbc)

        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            1.0f,
            55.0f,
            8.0f,
            -1.5f,
            if (loudnessOn) 0.8f else 0.0f
        )
        dp.setLimiterAllChannelsTo(limiter)
    }

    private fun configureMbcObject(
        mbc: DynamicsProcessing.Mbc,
        strength: String,
        bassOn: Boolean,
        loudnessOn: Boolean,
        vocalOn: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val postMult = when (strength.uppercase()) {
            "LOW" -> 0.65f
            "HIGH" -> 1.25f
            else -> 1.0f
        }
        // Band 0: Sub & Kick Punch (< 180 Hz)
        mbc.getBand(0).apply {
            isEnabled = true
            cutoffFrequency = 180f
            attackTime = 4.0f
            releaseTime = 90.0f
            ratio = 2.6f
            threshold = -18.0f
            kneeWidth = 6.0f
            noiseGateThreshold = -70f
            expanderRatio = 1.0f
            preGain = if (bassOn) 1.2f * postMult else 0f
            postGain = (if (bassOn) 2.2f else 0.5f) * postMult
        }
        // Band 1: Vocals & Melody (180 Hz - 3800 Hz)
        mbc.getBand(1).apply {
            isEnabled = true
            cutoffFrequency = 3800f
            attackTime = 6.0f
            releaseTime = 110.0f
            ratio = 2.1f
            threshold = -16.0f
            kneeWidth = 6.0f
            noiseGateThreshold = -70f
            expanderRatio = 1.0f
            preGain = 0f
            postGain = (if (vocalOn) 1.6f else 0.8f) * postMult
        }
        // Band 2: Air & Hi-Hats (> 3800 Hz)
        mbc.getBand(2).apply {
            isEnabled = true
            cutoffFrequency = 20000f
            attackTime = 2.5f
            releaseTime = 70.0f
            ratio = 2.2f
            threshold = -17.0f
            kneeWidth = 5.0f
            noiseGateThreshold = -70f
            expanderRatio = 1.0f
            preGain = 0f
            postGain = (if (loudnessOn) 1.5f else 0.8f) * postMult
        }
    }

    fun releaseEffects() {
        try {
            dynamicsProcessing?.release()
            dynamicsProcessing = null
            isDynamicsProcessingActive = false
        } catch (_: Throwable) {
        }
        try {
            equalizer?.release()
            equalizer = null
        } catch (_: Throwable) {
        }
        try {
            bassBoost?.release()
            bassBoost = null
        } catch (_: Throwable) {
        }
        try {
            loudnessEnhancer?.release()
            loudnessEnhancer = null
        } catch (_: Throwable) {
        }
        try {
            virtualizer?.release()
            virtualizer = null
        } catch (_: Throwable) {
        }
    }
}
