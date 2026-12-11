/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

import kotlinx.coroutines.flow.StateFlow

/**
 * Outbound voice signaling for [AuDuoVoiceEngine]. The manager implements
 * this on top of the room connection: [type] is one of the voice message
 * types in `network/Protocol.kt` (voice_offer, voice_answer, voice_ice),
 * [targetUserId] is the room user ID of the voice partner and [data] is
 * the opaque payload (SDP text, or one ICE candidate as JSON).
 */
fun interface AuDuoVoiceSignalSink {
    fun send(
        type: String,
        targetUserId: String,
        data: String,
    )
}

/** Why turning the mic on failed, so the UI can say what to fix. */
enum class AuDuoVoiceMicError {
    /** No microphone device exists on this machine. */
    NO_MICROPHONE,

    /** A microphone exists but could not be started (permission, privacy settings, runtime). */
    UNAVAILABLE,
}

/**
 * AuDuo voice call engine: microphone capture plus the WebRTC peer
 * connection for one room. The engine owns audio only; signaling travels
 * through [ListenTogetherManager] (voice_offer, voice_answer, voice_ice),
 * which hands incoming signals to the engine through [onVoiceSignal] and
 * sends the engine's own signals through [AuDuoVoiceSignalSink].
 *
 * The mic is never opened by this interface on its own: the manager calls
 * [setMicrophoneEnabled] only after the user taps the mic button in the
 * room, and only after the platform microphone permission is granted.
 * Receiving the partner's voice does not need the local mic: an incoming
 * offer is answered receive-only until the user turns the mic on.
 */

/** Keadaan panggilan suara AuDuo gaya call, buat UI dan diagnostik. */
enum class AuDuoVoiceCallState { IDLE, CONNECTING, CONNECTED, FAILED }

interface AuDuoVoiceEngine {
    /** Menyambungkan/terhubung/gagal, jujur dari keadaan ICE. */
    val callState: StateFlow<AuDuoVoiceCallState>

    /** Baris diagnostik terakhir: ICE, kandidat, byte audio kirim/terima. */
    val diagnostics: StateFlow<String>

    /** Partner sedang bicara (level audio masuk di atas ambang). */
    val partnerSpeaking: StateFlow<Boolean>

    /** Suara partner keluar speaker (true) atau earpiece (false). */
    val speakerEnabled: StateFlow<Boolean>

    fun setSpeakerEnabled(enabled: Boolean)

    /** True while the local mic is live and sending audio to the room. */
    val micEnabled: StateFlow<Boolean>

    /** The last mic start failure, or null when the mic last started fine. */
    val micError: StateFlow<AuDuoVoiceMicError?>

    /**
     * Turns the mic on or off. Returns false when the mic could not be
     * started (no permission, no audio device, engine not ready). Turning
     * it off mutes the local track; the partner can still be heard.
     */
    suspend fun setMicrophoneEnabled(enabled: Boolean): Boolean

    /**
     * Akhiri suara beneran: jalur suara diputus, suara partner berhenti,
     * mode audio dipulihkan biar musik balik normal. Offer partner
     * diabaikan sampai user menyalakan mic lagi sendiri.
     */
    fun endCall() {}

    /** Handles one incoming signaling message from a room peer. */
    fun onVoiceSignal(
        type: String,
        fromUserId: String,
        data: String,
    )

    /**
     * Tells the engine who is in the room now, in room order (host first).
     * The voice partner is the other member of the first two connected
     * users, so a duo room pairs its two members and anyone beyond that
     * gets no voice connection. A null [selfUserId] means the room was
     * left: the peer connection and the mic are torn down.
     */
    fun updateRoomUsers(
        selfUserId: String?,
        roomUserIds: List<String>,
    )

    fun close()
}

/**
 * Returns the platform voice engine, or null when this build ships no
 * WebRTC runtime. Null means voice calls are unavailable: the room UI
 * reports that instead of pretending the mic is live.
 */
expect fun createAuDuoVoiceEngine(signalSink: AuDuoVoiceSignalSink): AuDuoVoiceEngine?
