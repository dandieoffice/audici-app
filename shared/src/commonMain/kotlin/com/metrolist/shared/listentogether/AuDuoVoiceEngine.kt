/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

import kotlinx.coroutines.flow.StateFlow

/**
 * AuDuo voice call engine: microphone capture plus the WebRTC peer
 * connection for one room. The engine owns audio only; signaling travels
 * through [ListenTogetherManager] (voice_offer, voice_answer, voice_ice),
 * which hands incoming signals to the engine through
 * [ListenTogetherEvent.VoiceSignalReceived].
 *
 * The mic is never opened by this interface on its own: the manager calls
 * [setMicrophoneEnabled] only after the user taps the mic button in the
 * room, and only after the platform microphone permission is granted.
 */
interface AuDuoVoiceEngine {
    /** True while the local mic is live and sending audio to the room. */
    val micEnabled: StateFlow<Boolean>

    /**
     * Turns the mic on or off. Returns false when the mic could not be
     * started (no permission, no audio device, engine not ready).
     */
    suspend fun setMicrophoneEnabled(enabled: Boolean): Boolean

    /** Handles one incoming signaling message from a room peer. */
    fun onVoiceSignal(
        type: String,
        fromUserId: String,
        data: String,
    )

    fun close()
}

/**
 * Returns the platform voice engine, or null when this build ships no
 * WebRTC runtime. Null means voice calls are unavailable: the room UI
 * reports that instead of pretending the mic is live.
 */
expect fun createAuDuoVoiceEngine(): AuDuoVoiceEngine?
