package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time studio PCM DSP processor engineered for Studio Punch bass, sub-bass extension,
 * kick transient clarity, clean midrange separation, and non-clipping broadcast loudness.
 *
 * Supports both 16-bit integer PCM and 32-bit float PCM across mono, stereo, and multichannel streams.
 */
@OptIn(UnstableApi::class)
class AudityAudioProcessor : AudioProcessor {

    private var activeFormat = AudioFormat.NOT_SET
    private var pendingActiveFormat = AudioFormat.NOT_SET
    private var buffer = AudioProcessor.EMPTY_BUFFER
    private var outputBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    // Live DSP Controls (read on audio thread, written on main thread)
    @Volatile var isEnhancementEnabled: Boolean = true
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile var presetName: String = "STUDIO_PUNCH"
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile var enhancementStrength: String = "MEDIUM"
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile var bassBoostEnabled: Boolean = true
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile var vocalClarityEnabled: Boolean = true
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile var loudnessEnabled: Boolean = true
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile var isMonoEnabled: Boolean = false
    @Volatile var balance: Float = 0f // -1.0f (Left) to 1.0f (Right)
    @Volatile var preampGainDb: Float = 0f
    @Volatile var customEqBands: List<Float> = List(9) { 0f }
        set(value) {
            field = value
            coefficientsDirty = true
        }

    @Volatile private var coefficientsDirty = true

    // 5-stage per-channel Biquad cascade (Sub Shelf, Kick Punch, Mud Cut, Presence, Air Shelf)
    private class BiquadCoeffs {
        var b0 = 1.0
        var b1 = 0.0
        var b2 = 0.0
        var a1 = 0.0
        var a2 = 0.0
    }

    private val subCoeffs = BiquadCoeffs()
    private val kickCoeffs = BiquadCoeffs()
    private val mudCoeffs = BiquadCoeffs()
    private val presenceCoeffs = BiquadCoeffs()
    private val airCoeffs = BiquadCoeffs()

    // Per-channel state arrays [channel] (up to 8 channels)
    private val maxChannels = 8
    private val subZ1 = DoubleArray(maxChannels)
    private val subZ2 = DoubleArray(maxChannels)
    private val kickZ1 = DoubleArray(maxChannels)
    private val kickZ2 = DoubleArray(maxChannels)
    private val mudZ1 = DoubleArray(maxChannels)
    private val mudZ2 = DoubleArray(maxChannels)
    private val presZ1 = DoubleArray(maxChannels)
    private val presZ2 = DoubleArray(maxChannels)
    private val airZ1 = DoubleArray(maxChannels)
    private val airZ2 = DoubleArray(maxChannels)
    private val subLpState = DoubleArray(maxChannels)

    private var subLpAlpha = 0.02
    private var subHarmonicMix = 0.22
    private var subHarmonicDrive = 2.0
    private var stereoWidth = 1.16
    private var makeupGainLinear = 1.45
    private var limiterEnvelope = 1.0
    private var limiterReleaseCoeff = 0.9995

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.channelCount > maxChannels) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        pendingActiveFormat = inputAudioFormat
        coefficientsDirty = true
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        // Keep active whenever configured so A/B toggling (Original vs Enhanced) is instant and glitch-free
        return pendingActiveFormat != AudioFormat.NOT_SET
    }

    private fun updateDspCoefficients(sampleRate: Int) {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        subLpAlpha = 1.0 - exp(-2.0 * PI * 135.0 / sr)
        limiterReleaseCoeff = exp(-1.0 / (0.065 * sr)) // ~65ms smooth release

        if (!isEnhancementEnabled) {
            setUnity(subCoeffs)
            setUnity(kickCoeffs)
            setUnity(mudCoeffs)
            setUnity(presenceCoeffs)
            setUnity(airCoeffs)
            subHarmonicMix = 0.0
            stereoWidth = 1.0
            makeupGainLinear = 1.0
            coefficientsDirty = false
            return
        }

        val strengthMult = when (enhancementStrength.uppercase()) {
            "LOW" -> 0.65
            "HIGH" -> 1.30
            else -> 1.0
        }

        val preset = presetName.uppercase()
        var subDb = 0.0
        var kickDb = 0.0
        var mudCutDb = 0.0
        var presDb = 0.0
        var airDb = 0.0
        var makeupDb = 0.0
        var width = 1.0
        var harmMix = 0.0
        var harmDrive = 1.8

        when (preset) {
            "STUDIO_PUNCH", "TIKTOK_PUNCH" -> {
                subDb = 4.6
                kickDb = 4.8
                mudCutDb = -2.8
                presDb = 3.2
                airDb = 3.6
                makeupDb = 3.6
                width = 1.18
                harmMix = 0.24
                harmDrive = 2.1
            }
            "AV_ENHANCED", "AUDITY_ENHANCED" -> {
                subDb = 3.2
                kickDb = 2.8
                mudCutDb = -1.6
                presDb = 2.4
                airDb = 2.6
                makeupDb = 2.6
                width = 1.12
                harmMix = 0.14
                harmDrive = 1.7
            }
            "BASS", "BASS_BOOST" -> {
                subDb = 5.8
                kickDb = 5.2
                mudCutDb = -2.2
                presDb = 1.2
                airDb = 1.0
                makeupDb = 2.8
                width = 1.08
                harmMix = 0.30
                harmDrive = 2.3
            }
            "VOCAL", "VOCAL_CLARITY" -> {
                subDb = -1.2
                kickDb = 0.8
                mudCutDb = -2.4
                presDb = 4.4
                airDb = 2.5
                makeupDb = 2.2
                width = 1.06
                harmMix = 0.0
            }
            "LOUD" -> {
                subDb = 3.4
                kickDb = 3.2
                mudCutDb = -2.0
                presDb = 3.0
                airDb = 3.0
                makeupDb = 4.8
                width = 1.14
                harmMix = 0.18
                harmDrive = 2.0
            }
            "CRISP", "TREBLE", "TREBLE_BOOST" -> {
                subDb = 1.0
                kickDb = 1.6
                mudCutDb = -1.5
                presDb = 3.5
                airDb = 5.0
                makeupDb = 2.0
                width = 1.15
                harmMix = 0.06
            }
            "POP" -> {
                subDb = 2.5
                kickDb = 3.2
                mudCutDb = -1.4
                presDb = 2.8
                airDb = 2.4
                makeupDb = 2.4
                width = 1.12
                harmMix = 0.14
            }
            "ROCK" -> {
                subDb = 3.5
                kickDb = 3.0
                mudCutDb = -2.4
                presDb = 3.2
                airDb = 4.0
                makeupDb = 2.4
                width = 1.14
                harmMix = 0.12
            }
            "GOSPEL" -> {
                subDb = 3.0
                kickDb = 2.4
                mudCutDb = -1.2
                presDb = 3.8
                airDb = 3.2
                makeupDb = 2.8
                width = 1.16
                harmMix = 0.12
            }
            "CLASSICAL" -> {
                subDb = 2.2
                kickDb = 1.2
                mudCutDb = -0.8
                presDb = 2.0
                airDb = 3.4
                makeupDb = 1.4
                width = 1.18
                harmMix = 0.0
            }
            "CUSTOM" -> {
                val b60 = (customEqBands.getOrNull(0) ?: 0f).toDouble()
                val b120 = (customEqBands.getOrNull(1) ?: 0f).toDouble()
                val b250 = (customEqBands.getOrNull(2) ?: 0f).toDouble()
                val b2k = (customEqBands.getOrNull(5) ?: 0f).toDouble()
                val b8k = (customEqBands.getOrNull(7) ?: 0f).toDouble()
                val b16k = (customEqBands.getOrNull(8) ?: 0f).toDouble()
                subDb = b60 * 0.65
                kickDb = b120 * 0.65
                mudCutDb = b250 * 0.5
                presDb = b2k * 0.6
                airDb = ((b8k + b16k) * 0.5) * 0.6
                makeupDb = 1.5
                width = 1.08
                harmMix = if (bassBoostEnabled) 0.14 else 0.0
            }
            else -> { // ORIGINAL / FLAT / CLEAN
                subDb = 0.0
                kickDb = 0.0
                mudCutDb = 0.0
                presDb = 0.0
                airDb = 0.0
                makeupDb = 0.0
                width = 1.0
                harmMix = 0.0
            }
        }

        if (!bassBoostEnabled) {
            subDb = (subDb * 0.35).coerceAtMost(1.5)
            kickDb = (kickDb * 0.45).coerceAtMost(2.0)
            harmMix = 0.0
        }

        if (vocalClarityEnabled && preset != "ORIGINAL" && preset != "FLAT") {
            presDb += 1.4
            mudCutDb -= 0.7
        }

        if (!loudnessEnabled) {
            makeupDb *= 0.35
        }

        if (preset != "ORIGINAL" && preset != "FLAT" && preset != "CUSTOM") {
            subDb *= strengthMult
            kickDb *= strengthMult
            mudCutDb *= strengthMult
            presDb *= strengthMult
            airDb *= strengthMult
            makeupDb *= (0.75 + 0.25 * strengthMult)
            harmMix *= strengthMult
            width = 1.0 + (width - 1.0) * strengthMult
        }

        computeLowShelf(subCoeffs, sr, 55.0, subDb.coerceIn(-9.0, 9.0), 0.75)
        computePeaking(kickCoeffs, sr, 95.0, kickDb.coerceIn(-9.0, 9.0), 1.15)
        computePeaking(mudCoeffs, sr, 280.0, mudCutDb.coerceIn(-8.0, 6.0), 1.25)
        computePeaking(presenceCoeffs, sr, 2800.0, presDb.coerceIn(-6.0, 8.0), 0.85)
        computeHighShelf(airCoeffs, sr, 9500.0, airDb.coerceIn(-6.0, 8.0), 0.75)

        subHarmonicMix = harmMix.coerceIn(0.0, 0.36)
        subHarmonicDrive = harmDrive
        stereoWidth = width.coerceIn(1.0, 1.28)
        makeupGainLinear = 10.0.pow(makeupDb.coerceIn(-6.0, 7.5) / 20.0)
        coefficientsDirty = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val position = inputBuffer.position()
        val limit = inputBuffer.limit()
        val size = limit - position
        if (size == 0) return

        if (activeFormat == AudioFormat.NOT_SET) {
            activeFormat = pendingActiveFormat
        }
        if (coefficientsDirty) {
            updateDspCoefficients(activeFormat.sampleRate)
        }

        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }

        val channelCount = activeFormat.channelCount
        val isFloat = activeFormat.encoding == C.ENCODING_PCM_FLOAT
        val userPreampLinear = 10.0.pow(preampGainDb.toDouble() / 20.0)
        val totalGain = makeupGainLinear * userPreampLinear
        val enhancementOn = isEnhancementEnabled && presetName.uppercase() !in setOf("ORIGINAL", "FLAT", "DIRECT", "CLEAN")

        if (channelCount == 2) {
            val bal = balance.toDouble().coerceIn(-1.0, 1.0)
            val leftPan = if (bal <= 0.0) 1.0 else (1.0 - bal)
            val rightPan = if (bal >= 0.0) 1.0 else (1.0 + bal)

            while (inputBuffer.hasRemaining()) {
                val rawL = if (isFloat) inputBuffer.getFloat().toDouble() else inputBuffer.getShort() / 32768.0
                val rawR = if (isFloat) inputBuffer.getFloat().toDouble() else inputBuffer.getShort() / 32768.0

                var procL = rawL
                var procR = rawR

                if (enhancementOn) {
                    procL = processChannelFilters(0, procL)
                    procR = processChannelFilters(1, procR)

                    if (subHarmonicMix > 0.001) {
                        val lpL = subLpState[0] + subLpAlpha * (procL - subLpState[0])
                        subLpState[0] = lpL
                        val lpR = subLpState[1] + subLpAlpha * (procR - subLpState[1])
                        subLpState[1] = lpR

                        val satL = tanh(lpL * subHarmonicDrive) - lpL
                        val satR = tanh(lpR * subHarmonicDrive) - lpR
                        procL += satL * subHarmonicMix
                        procR += satR * subHarmonicMix
                    }

                    if (!isMonoEnabled && stereoWidth > 1.001) {
                        val mid = 0.5 * (procL + procR)
                        val side = 0.5 * (procL - procR)
                        val lowSide = 0.5 * (subLpState[0] - subLpState[1])
                        val highSide = side - lowSide
                        // Keep sub tight in mono center, widen melody & high percussion cleanly
                        val shapedSide = lowSide * 0.72 + highSide * stereoWidth
                        procL = mid + shapedSide
                        procR = mid - shapedSide
                    }
                }

                if (isMonoEnabled) {
                    val mono = 0.5 * (procL + procR)
                    procL = mono
                    procR = mono
                }

                procL *= leftPan * totalGain
                procR *= rightPan * totalGain

                // Peak-safe broadcast limiter with fast attack, smooth 65ms release
                val absPeak = maxOf(abs(procL), abs(procR))
                val ceiling = 0.94
                val targetEnv = if (absPeak > ceiling) ceiling / absPeak else 1.0
                limiterEnvelope = if (targetEnv < limiterEnvelope) {
                    0.35 * targetEnv + 0.65 * limiterEnvelope
                } else {
                    limiterReleaseCoeff * limiterEnvelope + (1.0 - limiterReleaseCoeff) * targetEnv
                }

                val outL = softLimit(procL * limiterEnvelope)
                val outR = softLimit(procR * limiterEnvelope)

                if (isFloat) {
                    buffer.putFloat(outL.toFloat())
                    buffer.putFloat(outR.toFloat())
                } else {
                    buffer.putShort((outL * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                    buffer.putShort((outR * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                }
            }
        } else {
            val frameCount = (if (isFloat) size / 4 else size / 2) / channelCount
            for (frame in 0 until frameCount) {
                for (ch in 0 until channelCount) {
                    var sample = if (isFloat) inputBuffer.getFloat().toDouble() else inputBuffer.getShort() / 32768.0
                    if (enhancementOn) {
                        sample = processChannelFilters(ch, sample)
                        if (subHarmonicMix > 0.001) {
                            val lp = subLpState[ch] + subLpAlpha * (sample - subLpState[ch])
                            subLpState[ch] = lp
                            sample += (tanh(lp * subHarmonicDrive) - lp) * subHarmonicMix
                        }
                    }
                    val out = softLimit(sample * totalGain)
                    if (isFloat) {
                        buffer.putFloat(out.toFloat())
                    } else {
                        buffer.putShort((out * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                    }
                }
            }
        }

        buffer.flip()
        outputBuffer = buffer
    }

    private fun processChannelFilters(ch: Int, input: Double): Double {
        var x = runBiquad(input, subCoeffs, subZ1, subZ2, ch)
        x = runBiquad(x, kickCoeffs, kickZ1, kickZ2, ch)
        x = runBiquad(x, mudCoeffs, mudZ1, mudZ2, ch)
        x = runBiquad(x, presenceCoeffs, presZ1, presZ2, ch)
        x = runBiquad(x, airCoeffs, airZ1, airZ2, ch)
        return x
    }

    private fun runBiquad(
        x: Double,
        c: BiquadCoeffs,
        z1Arr: DoubleArray,
        z2Arr: DoubleArray,
        ch: Int
    ): Double {
        val y = c.b0 * x + z1Arr[ch]
        z1Arr[ch] = c.b1 * x - c.a1 * y + z2Arr[ch]
        z2Arr[ch] = c.b2 * x - c.a2 * y
        return y
    }

    private fun softLimit(x: Double): Double {
        // Transparent up to 0.88, smooth tanh brickwall up to 0.96 (-0.35 dBFS)
        val ax = abs(x)
        if (ax <= 0.88) return x
        val sign = if (x >= 0.0) 1.0 else -1.0
        val excess = (ax - 0.88) / 0.12
        return sign * (0.88 + 0.08 * tanh(excess))
    }

    private fun setUnity(c: BiquadCoeffs) {
        c.b0 = 1.0; c.b1 = 0.0; c.b2 = 0.0; c.a1 = 0.0; c.a2 = 0.0
    }

    private fun computePeaking(c: BiquadCoeffs, sr: Double, freq: Double, gainDb: Double, q: Double) {
        if (abs(gainDb) < 0.05) {
            setUnity(c)
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freq.coerceIn(20.0, sr * 0.45) / sr)
        val sinW = sin(w0)
        val cosW = cos(w0)
        val alpha = sinW / (2.0 * q.coerceAtLeast(0.3))
        val a0 = 1.0 + alpha / a
        c.b0 = (1.0 + alpha * a) / a0
        c.b1 = (-2.0 * cosW) / a0
        c.b2 = (1.0 - alpha * a) / a0
        c.a1 = (-2.0 * cosW) / a0
        c.a2 = (1.0 - alpha / a) / a0
    }

    private fun computeLowShelf(c: BiquadCoeffs, sr: Double, freq: Double, gainDb: Double, slope: Double) {
        if (abs(gainDb) < 0.05) {
            setUnity(c)
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freq.coerceIn(20.0, sr * 0.45) / sr)
        val sinW = sin(w0)
        val cosW = cos(w0)
        val alpha = (sinW / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
        c.b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
        c.b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)) / a0
        c.b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
        c.a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW)) / a0
        c.a2 = ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0
    }

    private fun computeHighShelf(c: BiquadCoeffs, sr: Double, freq: Double, gainDb: Double, slope: Double) {
        if (abs(gainDb) < 0.05) {
            setUnity(c)
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * (freq.coerceIn(20.0, sr * 0.45) / sr)
        val sinW = sin(w0)
        val cosW = cos(w0)
        val alpha = (sinW / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
        c.b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)) / a0
        c.b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0
        c.b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)) / a0
        c.a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0
        c.a2 = ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val output = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        return output
    }

    override fun isEnded(): Boolean {
        return inputEnded && outputBuffer == AudioProcessor.EMPTY_BUFFER
    }

    override fun flush() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        activeFormat = pendingActiveFormat
        subZ1.fill(0.0); subZ2.fill(0.0)
        kickZ1.fill(0.0); kickZ2.fill(0.0)
        mudZ1.fill(0.0); mudZ2.fill(0.0)
        presZ1.fill(0.0); presZ2.fill(0.0)
        airZ1.fill(0.0); airZ2.fill(0.0)
        subLpState.fill(0.0)
        limiterEnvelope = 1.0
        coefficientsDirty = true
    }

    override fun reset() {
        flush()
        buffer = AudioProcessor.EMPTY_BUFFER
        activeFormat = AudioFormat.NOT_SET
        pendingActiveFormat = AudioFormat.NOT_SET
    }
}
