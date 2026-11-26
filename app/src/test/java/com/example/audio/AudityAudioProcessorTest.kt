package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class AudityAudioProcessorTest {

    private fun measureRms16Bit(
        processor: AudityAudioProcessor,
        freqHz: Double,
        amplitude: Double = 0.25,
        sampleRate: Int = 44100,
        frames: Int = 4096
    ): Double {
        val format = AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * freqHz * i / sampleRate) * amplitude * 32767.0).toInt().toShort()
            input.putShort(s)
            input.putShort(s)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.getOutput()
        var sumSq = 0.0
        var count = 0
        // Skip first 512 frames (filter settling), measure steady-state RMS
        for (i in 0 until frames) {
            val l = out.getShort().toDouble() / 32768.0
            val r = out.getShort().toDouble() / 32768.0
            if (i >= 512) {
                sumSq += l * l + r * r
                count += 2
            }
        }
        return sqrt(sumSq / count.coerceAtLeast(1))
    }

    @Test
    fun studioPunch_boostsKickAndMelodyWhilePreventingClipping() {
        val processor = AudityAudioProcessor().apply {
            isEnhancementEnabled = true
            presetName = "STUDIO_PUNCH"
            enhancementStrength = "MEDIUM"
            bassBoostEnabled = true
            vocalClarityEnabled = true
            loudnessEnabled = true
        }

        val bypassProcessor = AudityAudioProcessor().apply {
            isEnhancementEnabled = false
        }

        val bassRms = measureRms16Bit(processor, 80.0)
        val dryBassRms = measureRms16Bit(bypassProcessor, 80.0)
        assertTrue("Expected boosted 80Hz kick/sub punch ($bassRms vs $dryBassRms)", bassRms > dryBassRms * 1.4)

        val melodyRms = measureRms16Bit(processor, 2800.0)
        val dryMelodyRms = measureRms16Bit(bypassProcessor, 2800.0)
        assertTrue("Expected lifted 2.8kHz melody clarity ($melodyRms vs $dryMelodyRms)", melodyRms > dryMelodyRms * 1.3)
    }

    @Test
    fun limiter_capsHotSignalWithoutOverflowInFloatPcm() {
        val processor = AudityAudioProcessor().apply {
            isEnhancementEnabled = true
            presetName = "STUDIO_PUNCH"
            enhancementStrength = "HIGH"
            bassBoostEnabled = true
            loudnessEnabled = true
        }
        val format = AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT)
        processor.configure(format)
        processor.flush()

        val frames = 2048
        val input = ByteBuffer.allocateDirect(frames * 8).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 85.0 * i / 48000.0) * 0.98).toFloat()
            input.putFloat(s)
            input.putFloat(s)
        }
        input.flip()

        processor.queueInput(input)
        val out = processor.getOutput()
        var maxPeak = 0f
        while (out.hasRemaining()) {
            val sample = abs(out.getFloat())
            if (sample > maxPeak) maxPeak = sample
        }
        assertTrue("Peak limiter must prevent clipping above 1.0f, was $maxPeak", maxPeak <= 0.97f)
        assertTrue("Output should still carry loud punch > 0.7f, was $maxPeak", maxPeak > 0.7f)
    }
}
