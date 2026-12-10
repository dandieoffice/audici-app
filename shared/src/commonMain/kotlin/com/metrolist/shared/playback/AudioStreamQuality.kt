package com.metrolist.shared.playback

import com.metrolist.shared.db.entities.FormatEntity
import com.metrolist.shared.youtube.playback.PlaybackResource

/**
 * Quality tier of an audio stream, derived from the resolved format.
 *
 * YouTube Music only serves lossy audio (Opus/AAC, at most 48 kHz), so a
 * stream can never be lossless or hi-res: [HIGH] is the best it offers.
 * True lossless and hi-res only exist for local files (FLAC/ALAC), where the
 * sample rate is read from the file itself.
 */
enum class AudioStreamQuality {
    HI_RES_LOSSLESS,
    LOSSLESS,
    HIGH,
    STANDARD,
}

fun audioStreamQuality(
    codecs: String?,
    bitrate: Int?,
    sampleRate: Int?,
): AudioStreamQuality {
    val normalizedCodecs = codecs?.lowercase() ?: ""
    val lossless = "flac" in normalizedCodecs || "alac" in normalizedCodecs
    if (lossless) {
        return if ((sampleRate ?: 0) > 48000) AudioStreamQuality.HI_RES_LOSSLESS else AudioStreamQuality.LOSSLESS
    }
    if ((sampleRate ?: 0) >= 48000 && (bitrate ?: 0) >= 128000) return AudioStreamQuality.HIGH
    return AudioStreamQuality.STANDARD
}

fun PlaybackResource.audioStreamQuality(): AudioStreamQuality = audioStreamQuality(codecs, bitrate, sampleRate)

fun FormatEntity.audioStreamQuality(): AudioStreamQuality = audioStreamQuality(codecs, bitrate, sampleRate)
