package com.metrolist.shared.playback

import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.tan

/**
 * Integrated loudness meter following ITU-R BS.1770-4 (EBU R128).
 *
 * The decoded PCM is passed through the K-weighting filters (high shelving
 * pre-filter + RLB high-pass), then measured in 400 ms blocks with 75 %
 * overlap. Blocks below -70 LUFS are dropped by the absolute gate, and blocks
 * more than 10 LU below the ungated measurement are dropped by the relative
 * gate. The result is the integrated loudness in LUFS, or null when nothing
 * measurable was fed (silence, or less than one 400 ms block).
 *
 * Pure Kotlin, no platform code, so the same measurement runs on every
 * target. The filter coefficients below reproduce the BS.1770-4 table at
 * 48 kHz to machine precision and scale to other sample rates with the
 * standard bilinear design.
 */
class R128LoudnessMeter(
    sampleRate: Int,
    channelCount: Int,
) {
    init {
        require(sampleRate > 0) { "sampleRate must be positive" }
        require(channelCount > 0) { "channelCount must be positive" }
    }

    private val stepFrames = (sampleRate / 10).coerceAtLeast(1)
    private val shelfFilters = List(channelCount) { BiquadFilter(kWeightingShelfCoefficients(sampleRate)) }
    private val rlbFilters = List(channelCount) { BiquadFilter(kWeightingRlbCoefficients(sampleRate)) }
    private val stepSums = DoubleArray(channelCount)
    private var stepFramesAccumulated = 0
    private val stepQueue = mutableListOf<DoubleArray>()
    private val blockPowers = mutableListOf<Double>()
    private var completedSteps = 0L

    /**
     * Feeds interleaved PCM16 samples. [frames] is the number of audio frames
     * in [samples]; the array must hold at least `frames * channelCount`
     * values. Safe to call from an audio thread: no allocation happens here
     * beyond one small copy per completed 100 ms step.
     */
    fun process(
        samples: ShortArray,
        frames: Int,
    ) {
        if (frames <= 0 || samples.size < frames * shelfFilters.size) return
        val channels = shelfFilters.size
        var offset = 0
        repeat(frames) {
            for (channel in 0 until channels) {
                val input = samples[offset + channel] / 32768.0
                val weighted = rlbFilters[channel].process(shelfFilters[channel].process(input))
                stepSums[channel] += weighted * weighted
            }
            offset += channels
            stepFramesAccumulated++
            if (stepFramesAccumulated >= stepFrames) {
                stepFramesAccumulated = 0
                completedSteps++
                stepQueue.add(stepSums.copyOf())
                stepSums.fill(0.0)
                if (stepQueue.size > BLOCK_STEPS) stepQueue.removeAt(0)
                if (stepQueue.size == BLOCK_STEPS) {
                    blockPowers.add(blockPower())
                }
            }
        }
    }

    /** Duration actually fed through the meter, in milliseconds. */
    fun measuredDurationMs(): Long = completedSteps * STEP_MS

    /**
     * Integrated loudness in LUFS, or null when no block passed the gates.
     * Call after the whole track has been fed; partial input gives the
     * loudness of the measured part only.
     */
    fun integratedLufs(): Double? {
        if (blockPowers.isEmpty()) return null
        val absoluteGate = 10.0.pow((ABSOLUTE_GATE_LUFS - K_WEIGHTING_OFFSET_DB) / 10.0)
        val aboveAbsolute = blockPowers.filter { it > absoluteGate }
        if (aboveAbsolute.isEmpty()) return null
        val ungatedMean = aboveAbsolute.average()
        val relativeGate = ungatedMean * 10.0.pow(RELATIVE_GATE_LU / 10.0)
        val gated = aboveAbsolute.filter { it > relativeGate }
        if (gated.isEmpty()) return null
        return K_WEIGHTING_OFFSET_DB + 10.0 * log10(gated.average())
    }

    fun reset() {
        shelfFilters.forEach { it.reset() }
        rlbFilters.forEach { it.reset() }
        stepSums.fill(0.0)
        stepFramesAccumulated = 0
        stepQueue.clear()
        blockPowers.clear()
        completedSteps = 0L
    }

    private fun blockPower(): Double {
        val frames = (BLOCK_STEPS * stepFrames).toDouble()
        var power = 0.0
        for (channel in shelfFilters.indices) {
            val weight = channelWeight(channel)
            if (weight == 0.0) continue
            var sum = 0.0
            for (step in stepQueue) sum += step[channel]
            power += weight * sum / frames
        }
        return power
    }

    private companion object {
        const val STEP_MS = 100L
        const val BLOCK_STEPS = 4
        const val ABSOLUTE_GATE_LUFS = -70.0
        const val RELATIVE_GATE_LU = -10.0

        /**
         * Offset that makes a 1 kHz sine at 0 dBFS peak measure -3.01 LUFS in
         * one channel: the K-weighting itself adds +0.691 dB at 1 kHz.
         */
        const val K_WEIGHTING_OFFSET_DB = -0.691

        /** Channel weights from BS.1770-4: L/R/C = 1.0, Ls/Rs = 1.41, LFE = 0. */
        fun channelWeight(channel: Int): Double =
            when (channel) {
                3, 4 -> 1.41
                5 -> 0.0
                else -> 1.0
            }
    }
}

private class BiquadCoefficients(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
)

private class BiquadFilter(
    private val coefficients: BiquadCoefficients,
) {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun process(input: Double): Double {
        val output = coefficients.b0 * input + coefficients.b1 * x1 + coefficients.b2 * x2 -
            coefficients.a1 * y1 - coefficients.a2 * y2
        x2 = x1
        x1 = input
        y2 = y1
        y1 = output
        return output
    }

    fun reset() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }
}

/**
 * K-weighting pre-filter: high shelving filter, +4 dB at high frequencies.
 * Constants reproduce the BS.1770-4 coefficient table at 48 kHz.
 */
private fun kWeightingShelfCoefficients(sampleRate: Int): BiquadCoefficients {
    val f0 = 1681.974450955533
    val gainDb = 3.99984385397335
    val q = 0.707175236955419
    val k = tan(PI * f0 / sampleRate)
    val vh = 10.0.pow(gainDb / 20.0)
    val vb = vh.pow(0.499666774154541)
    val u = k / q
    val v = k * k
    val a0 = 1.0 + u + v
    return BiquadCoefficients(
        b0 = (vh + vb * u + v) / a0,
        b1 = 2.0 * (v - vh) / a0,
        b2 = (vh - vb * u + v) / a0,
        a1 = 2.0 * (v - 1.0) / a0,
        a2 = (1.0 - u + v) / a0,
    )
}

/**
 * K-weighting RLB filter: high-pass that models the head as a rigid sphere.
 * Constants reproduce the BS.1770-4 coefficient table at 48 kHz.
 */
private fun kWeightingRlbCoefficients(sampleRate: Int): BiquadCoefficients {
    val f0 = 38.1354705760247
    val q = 0.500327037323877
    val k = tan(PI * f0 / sampleRate)
    val u = k / q
    val v = k * k
    val a0 = 1.0 + u + v
    return BiquadCoefficients(
        b0 = 1.0 / a0,
        b1 = -2.0 / a0,
        b2 = 1.0 / a0,
        a1 = 2.0 * (v - 1.0) / a0,
        a2 = (1.0 - u + v) / a0,
    )
}
