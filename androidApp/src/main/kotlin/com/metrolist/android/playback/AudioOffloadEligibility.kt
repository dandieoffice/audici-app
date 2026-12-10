package com.metrolist.android.playback

import com.metrolist.shared.equalizer.EqualizerConfiguration

internal data class AudioOffloadEligibility(
    val equalizer: EqualizerConfiguration,
    val normalizationGain: Float,
    val skipSilence: Boolean,
    val speed: Float,
    val pitch: Float,
    val crossfade: Boolean,
    val meterActive: Boolean,
    val audioResourceAvailable: Boolean,
    val outputFailed: Boolean = false,
    // Karaoke vocal suppression runs in the AudioProcessor chain, which audio
    // offload bypasses entirely, so karaoke on must force offload off.
    val karaokeEnabled: Boolean = false,
) {
    val canOffload: Boolean
        get() =
            audioResourceAvailable && !outputFailed &&
                equalizer.isIdentity &&
                normalizationGain <= 1f &&
                !skipSilence &&
                speed == 1f && pitch == 1f &&
                !crossfade && !meterActive && !karaokeEnabled
}
