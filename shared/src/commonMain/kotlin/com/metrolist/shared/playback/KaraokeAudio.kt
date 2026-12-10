package com.metrolist.shared.playback

/**
 * Mid-side vocal suppression for karaoke, one stereo PCM16 frame.
 * Removes the centre-panned signal (usually the lead vocal):
 * L' = L - k*M, R' = R - k*M, M = (L+R)/2, k = strength 0..1.
 *
 * Both samples are returned packed into one Long (left in the high 32 bits,
 * right in the low 32 bits) so audio threads stay allocation-free:
 * `(packed shr 32).toInt().toShort()` recovers the left sample,
 * `packed.toInt().toShort()` recovers the right sample.
 * Mono input must be skipped by the caller: the formula needs two channels.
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
    val newLeft = (left - k * mid).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    val newRight = (right - k * mid).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    return (newLeft.toInt().toLong() shl 32) or (newRight.toInt().toLong() and 0xFFFFFFFFL)
}
