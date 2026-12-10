package com.metrolist.shared.playback

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Mid-side vocal suppression for karaoke, one stereo PCM16 frame.
 *
 * The centre-panned signal (usually the lead vocal) is removed:
 * L' = L - k*M, R' = R - k*M, M = (L+R)/2, k = strength 0..1.
 * That plain formula cannot clip, because its coefficients sum to at most 1,
 * but at high strength it also strips centre bass and kick, leaving the
 * backing hollow and phasey. [KaraokeSuppressor] therefore subtracts only
 * the mid signal above roughly 180 Hz, so low end stays solid while the
 * vocal range is suppressed, smooths strength changes so dragging the
 * slider does not zipper, and soft-limits the rare transient where the
 * preserved bass and the side signal add up past full scale.
 *
 * Both samples are packed into one Long (left in the high 32 bits, right in
 * the low 32 bits) so audio threads stay allocation-free:
 * `(packed shr 32).toInt().toShort()` recovers the left sample,
 * `packed.toInt().toShort()` recovers the right sample.
 * Mono input must be skipped by the caller: the formula needs two channels.
 */
class KaraokeSuppressor(sampleRate: Int) {
    private val lowPassAlpha: Float =
        if (sampleRate > 0) {
            (1.0 - exp(-2.0 * PI * BASS_PRESERVE_CUTOFF_HZ / sampleRate)).toFloat()
        } else {
            0f
        }
    private val strengthAlpha: Float =
        if (sampleRate > 0) {
            (1.0 - exp(-1.0 / (STRENGTH_SMOOTHING_SECONDS * sampleRate))).toFloat()
        } else {
            1f
        }

    // Two cascaded one-pole lowpasses: one pole leaves too much vocal-range
    // mid in the estimate, so suppression at 100 percent would stay weak.
    private var lowMidFirst = 0f
    private var lowMidSecond = 0f
    private var smoothedStrength = -1f

    /** Clears filter state; call on flush, format change, and when disabling. */
    fun reset() {
        lowMidFirst = 0f
        lowMidSecond = 0f
        smoothedStrength = -1f
    }

    fun processFrame(
        left: Short,
        right: Short,
        strength: Float,
    ): Long {
        val target = strength.coerceIn(0f, 1f)
        if (target <= 0f) {
            reset()
            return pack(left.toInt(), right.toInt())
        }
        // First frame after enabling jumps straight to the target instead of
        // ramping from zero; later slider moves glide over about 30 ms.
        smoothedStrength =
            if (smoothedStrength < 0f) {
                target
            } else {
                smoothedStrength + strengthAlpha * (target - smoothedStrength)
            }
        val k = smoothedStrength
        val mid = (left.toInt() + right.toInt()) * 0.5f
        lowMidFirst += lowPassAlpha * (mid - lowMidFirst)
        lowMidSecond += lowPassAlpha * (lowMidFirst - lowMidSecond)
        val vocalMid = mid - lowMidSecond
        val newLeft = softLimit(left - k * vocalMid)
        val newRight = softLimit(right - k * vocalMid)
        return pack(newLeft, newRight)
    }

    private fun softLimit(sample: Float): Int {
        val threshold = SOFT_LIMIT_THRESHOLD
        val magnitude = if (sample < 0f) -sample else sample
        val limited =
            if (magnitude <= threshold) {
                sample
            } else {
                val headroom = FULL_SCALE - threshold
                val excess = (magnitude - threshold) / headroom
                val compressed = threshold + headroom * tanh(excess)
                if (sample < 0f) -compressed else compressed
            }
        return limited.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
    }

    private fun pack(
        left: Int,
        right: Int,
    ): Long = (left.toLong() shl 32) or (right.toLong() and 0xFFFFFFFFL)

    private companion object {
        const val BASS_PRESERVE_CUTOFF_HZ = 180.0
        const val STRENGTH_SMOOTHING_SECONDS = 0.03
        const val FULL_SCALE = 32767f
        const val SOFT_LIMIT_THRESHOLD = 0.92f * FULL_SCALE
    }
}

/**
 * Stateless one-frame suppression, kept for callers without a stream.
 * Prefer [KaraokeSuppressor] in playback paths for bass preservation.
 */
fun karaokeSuppressStereoFrame(
    left: Short,
    right: Short,
    strength: Float,
): Long {
    val k = strength.coerceIn(0f, 1f)
    if (k <= 0f) {
        return (left.toInt().toLong() shl 32) or (right.toInt().toLong() and 0xFFFFFFFFL)
    }
    val mid = (left.toInt() + right.toInt()) * 0.5f
    val newLeft = (left - k * mid).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
    val newRight = (right - k * mid).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
    return (newLeft.toLong() shl 32) or (newRight.toLong() and 0xFFFFFFFFL)
}
