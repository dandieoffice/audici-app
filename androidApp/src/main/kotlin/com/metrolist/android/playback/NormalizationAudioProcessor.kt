package com.metrolist.android.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.metrolist.shared.playback.R128LoudnessMeter
import com.metrolist.shared.playback.normalizationBoostPcm16
import com.metrolist.shared.youtube.playback.PlaybackResource
import java.nio.ByteBuffer
import java.nio.ByteOrder

@OptIn(UnstableApi::class)
internal class NormalizationAudioProcessor(
    private val gain: (PlaybackResource?) -> Float,
    private val measureLoudness: () -> Boolean = { false },
    private val onMeasuredLoudness: ((PlaybackResource, Double) -> Unit)? = null,
) : BaseAudioProcessor() {
    var resource: PlaybackResource? = null
        @Synchronized set(value) {
            if (field === value) return
            field = value
            refreshGain()
        }

    @Volatile
    var normalizationGain: Float = 1f
        private set

    private var streamResource: PlaybackResource? = null

    @Volatile private var streamGain = 1f
    private var pendingInput = AudioProcessor.EMPTY_BUFFER
    private var pendingOutput = AudioProcessor.EMPTY_BUFFER

    // EBU R128 measurement of the PCM passing through. The integrated loudness
    // is only valid for a fully played track, so it is emitted once per
    // stream and only when the measured part covers the track.
    private var loudnessMeter: R128LoudnessMeter? = null
    private var loudnessMeterScratch = ShortArray(0)
    private var loudnessEmittedFor: PlaybackResource? = null

    @Synchronized
    fun refreshGain() {
        normalizationGain = gain(resource)
        streamGain = if (streamResource == null || streamResource === resource) normalizationGain else gain(streamResource)
    }

    @Synchronized
    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        // The next item's PCM can reach the sink before the playlist transition reaches the app.
        val nextStreamResource =
            streamMetadata.periodUid?.takeUnless { streamMetadata.timeline.isEmpty }?.let { uid ->
                val windowIndex = streamMetadata.timeline.getPeriodByUid(uid, Timeline.Period()).windowIndex
                streamMetadata.timeline
                    .getWindow(windowIndex, Timeline.Window())
                    .mediaItem.localConfiguration
                    ?.tag as? PlaybackResource
            }
        if (streamResource !== nextStreamResource) {
            emitMeasuredLoudnessIfComplete()
            streamResource = nextStreamResource
            refreshGain()
            loudnessEmittedFor = null
            resetLoudnessMeter()
        } else {
            // Seek inside the same stream: the partial measurement no longer covers the track.
            resetLoudnessMeter()
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Bypass non-PCM16 output instead of failing sink configuration.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            loudnessMeter = null
            return AudioProcessor.AudioFormat.NOT_SET
        }
        loudnessEmittedFor = null
        resetLoudnessMeter()
        return inputAudioFormat
    }

    @Synchronized
    private fun resetLoudnessMeter() {
        loudnessMeter =
            if (measureLoudness() && inputAudioFormat.encoding == C.ENCODING_PCM_16BIT &&
                inputAudioFormat.sampleRate > 0 && inputAudioFormat.channelCount > 0
            ) {
                R128LoudnessMeter(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
            } else {
                null
            }
    }

    @Synchronized
    private fun emitMeasuredLoudnessIfComplete() {
        val meter = loudnessMeter ?: return
        val measuredResource = streamResource ?: resource ?: return
        if (loudnessEmittedFor === measuredResource) return
        val lufs = meter.integratedLufs() ?: return
        // Live streams and unknown durations cannot be covered, and a skipped
        // or seeked track must not stand in for the whole recording.
        val durationMs = measuredResource.durationSeconds?.takeIf { it > 0L }?.times(1000L) ?: return
        if (meter.measuredDurationMs() < durationMs * 9L / 10L) return
        loudnessEmittedFor = measuredResource
        onMeasuredLoudness?.invoke(measuredResource, lufs)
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
        measureLoudness(inputBuffer)
        val gain = streamGain
        if (gain == 1f) {
            pendingInput = inputBuffer
            pendingOutput = inputBuffer.duplicate().order(inputBuffer.order())
            return
        }
        val output = replaceOutputBuffer(inputBuffer.remaining())
        while (inputBuffer.hasRemaining()) {
            val sample = inputBuffer.short
            output.putShort(if (gain < 1f) (sample * gain).toInt().toShort() else normalizationBoostPcm16(sample, gain))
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
        emitMeasuredLoudnessIfComplete()
        if (!pendingOutput.hasRemaining() && pendingInput !== AudioProcessor.EMPTY_BUFFER) {
            pendingInput.position(pendingInput.limit())
            pendingInput = AudioProcessor.EMPTY_BUFFER
            pendingOutput = AudioProcessor.EMPTY_BUFFER
        }
    }

    override fun onReset() {
        pendingInput = AudioProcessor.EMPTY_BUFFER
        pendingOutput = AudioProcessor.EMPTY_BUFFER
        loudnessMeter = null
        loudnessEmittedFor = null
    }

    /**
     * Feeds a copy of the incoming PCM to the loudness meter. The duplicate
     * leaves the original buffer untouched, so both the passthrough and the
     * gain path keep working exactly as before.
     */
    private fun measureLoudness(inputBuffer: ByteBuffer) {
        val meter = loudnessMeter ?: return
        val bytesPerFrame = inputAudioFormat.bytesPerFrame
        if (bytesPerFrame <= 0) return
        val frames = inputBuffer.remaining() / bytesPerFrame
        if (frames <= 0) return
        val samples = frames * inputAudioFormat.channelCount
        if (loudnessMeterScratch.size < samples) loudnessMeterScratch = ShortArray(samples)
        inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(loudnessMeterScratch, 0, samples)
        meter.process(loudnessMeterScratch, frames)
    }
}
