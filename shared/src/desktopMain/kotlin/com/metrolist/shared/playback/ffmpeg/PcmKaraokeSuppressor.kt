package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.playback.KaraokeSuppressor

/**
 * Karaoke vocal suppression on little-endian PCM16 bytes: mid-side
 * cancellation, applied in place between the equalizer and the silence
 * skipper. Mirrors [PcmSilenceSkipper]: a plain class, no allocation per
 * chunk. Mono input passes through untouched.
 */
internal class PcmKaraokeSuppressor(
    private val channels: Int,
    sampleRate: Int,
) {
    private val suppressor = KaraokeSuppressor(sampleRate)
    fun process(
        data: ByteArray,
        enabled: Boolean,
        strength: Float,
    ): ByteArray {
        if (!enabled || strength <= 0f || channels != 2) {
            // Total bypass, byte for byte, with clean state for re-enabling.
            suppressor.reset()
            return data
        }
        var offset = 0
        while (offset + 4 <= data.size) {
            val left = ((data[offset].toInt() and 0xff) or (data[offset + 1].toInt() shl 8)).toShort()
            val right = ((data[offset + 2].toInt() and 0xff) or (data[offset + 3].toInt() shl 8)).toShort()
            val packed = suppressor.processFrame(left, right, strength)
            val newLeft = (packed shr 32).toInt()
            val newRight = packed.toInt()
            data[offset] = newLeft.toByte()
            data[offset + 1] = (newLeft shr 8).toByte()
            data[offset + 2] = newRight.toByte()
            data[offset + 3] = (newRight shr 8).toByte()
            offset += 4
        }
        return data
    }
}
