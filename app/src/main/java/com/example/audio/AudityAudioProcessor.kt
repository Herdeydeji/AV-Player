package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

@OptIn(UnstableApi::class)
class AudityAudioProcessor : AudioProcessor {
    private var activeFormat = AudioFormat.NOT_SET
    private var pendingActiveFormat = AudioFormat.NOT_SET
    private var buffer = AudioProcessor.EMPTY_BUFFER
    private var outputBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    var isMonoEnabled: Boolean = false
    var balance: Float = 0f // -1.0f (Full Left) to 1.0f (Full Right)
    var preampGainDb: Float = 0f

    override fun configure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != androidx.media3.common.C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        pendingActiveFormat = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        return pendingActiveFormat != AudioFormat.NOT_SET && (isMonoEnabled || balance != 0f || preampGainDb != 0f)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val position = inputBuffer.position()
        val limit = inputBuffer.limit()
        val size = limit - position
        if (size == 0) return

        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }

        val channelCount = activeFormat.channelCount
        val linearPreamp = Math.pow(10.0, preampGainDb.toDouble() / 20.0).toFloat()

        if (channelCount == 2) {
            val leftGain = if (balance <= 0f) 1.0f else (1.0f - balance)
            val rightGain = if (balance >= 0f) 1.0f else (1.0f + balance)

            while (inputBuffer.hasRemaining()) {
                val left = inputBuffer.getShort()
                val right = inputBuffer.getShort()

                var finalLeft = left
                var finalRight = right

                if (isMonoEnabled) {
                    val monoValue = ((left.toInt() + right.toInt()) / 2).coerceIn(-32768, 32767).toShort()
                    finalLeft = monoValue
                    finalRight = monoValue
                }

                // Apply balance and preamp
                val outLeft = (finalLeft * leftGain * linearPreamp).toInt().coerceIn(-32768, 32767).toShort()
                val outRight = (finalRight * rightGain * linearPreamp).toInt().coerceIn(-32768, 32767).toShort()

                buffer.putShort(outLeft)
                buffer.putShort(outRight)
            }
        } else {
            // Mono or other channel count
            while (inputBuffer.hasRemaining()) {
                val sample = inputBuffer.getShort()
                val outSample = (sample * linearPreamp).toInt().coerceIn(-32768, 32767).toShort()
                buffer.putShort(outSample)
            }
        }

        buffer.flip()
        outputBuffer = buffer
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
    }

    override fun reset() {
        flush()
        buffer = AudioProcessor.EMPTY_BUFFER
        activeFormat = AudioFormat.NOT_SET
        pendingActiveFormat = AudioFormat.NOT_SET
    }
}
