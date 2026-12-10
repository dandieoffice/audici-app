package com.metrolist.android.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.metrolist.shared.playback.KaraokeSuppressor
import java.nio.ByteBuffer

/**
 * Karaoke vocal suppression: mid-side cancellation on stereo PCM16 frames.
 * Mirrors [NormalizationAudioProcessor]: bypasses non-PCM16 output, never
 * allocates per buffer, and passes the input through untouched when disabled,
 * when strength is zero, or for mono input.
 */
@OptIn(UnstableApi::class)
internal class KaraokeAudioProcessor : BaseAudioProcessor() {
    @Volatile var enabled: Boolean = false

    @Volatile var strength: Float = 0.8f

    private var pendingInput = AudioProcessor.EMPTY_BUFFER
    private var pendingOutput = AudioProcessor.EMPTY_BUFFER
    private var suppressor = KaraokeSuppressor(sampleRate = 0)

    fun refresh(
        enabled: Boolean,
        strength: Float,
    ) {
        this.enabled = enabled
        this.strength = strength.coerceIn(0f, 1f)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Bypass non-PCM16 output instead of failing sink configuration.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        suppressor = KaraokeSuppressor(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        suppressor.reset()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (pendingOutput.hasRemaining()) return
        if (pendingInput !== AudioProcessor.EMPTY_BUFFER) {
            pendingInput.position(pendingInput.limit())
            pendingInput = AudioProcessor.EMPTY_BUFFER
            pendingOutput = AudioProcessor.EMPTY_BUFFER
        }
        // An empty replaceOutputBuffer() can return the shared EMPTY_BUFFER that is also our input.
        if (!inputBuffer.hasRemaining()) return
        val channelCount = inputAudioFormat.channelCount
        val strength = this.strength
        if (!enabled || strength <= 0f || channelCount != 2) {
            // Total bypass: the input buffer passes through byte for byte, and
            // filter state is cleared so re-enabling starts clean.
            suppressor.reset()
            pendingInput = inputBuffer
            pendingOutput = inputBuffer.duplicate().order(inputBuffer.order())
            return
        }
        val output = replaceOutputBuffer(inputBuffer.remaining())
        while (inputBuffer.hasRemaining()) {
            val left = inputBuffer.short
            val right = inputBuffer.short
            val packed = suppressor.processFrame(left, right, strength)
            output.putShort((packed shr 32).toInt().toShort())
            output.putShort(packed.toInt().toShort())
        }
        output.flip()
    }

    override fun getOutput(): ByteBuffer {
        if (pendingInput !== AudioProcessor.EMPTY_BUFFER) {
            super.getOutput()
            return pendingOutput
        }
        return super.getOutput()
    }

    override fun isEnded(): Boolean = super.isEnded() && !pendingOutput.hasRemaining()

    override fun onQueueEndOfStream() {
        if (!pendingOutput.hasRemaining() && pendingInput !== AudioProcessor.EMPTY_BUFFER) {
            pendingInput.position(pendingInput.limit())
            pendingInput = AudioProcessor.EMPTY_BUFFER
            pendingOutput = AudioProcessor.EMPTY_BUFFER
        }
    }

    override fun onReset() {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        suppressor.reset()
    }
}
