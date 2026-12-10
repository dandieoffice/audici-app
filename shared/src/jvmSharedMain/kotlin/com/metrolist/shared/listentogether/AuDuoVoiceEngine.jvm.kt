/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

// No WebRTC runtime is bundled on JVM (Android and desktop) yet, so voice
// calls are unavailable. Wiring a real engine means adding a PeerConnection
// implementation behind AuDuoVoiceEngine and returning it here; the manager,
// signaling and room UI already speak to the engine only through the
// interface above.
actual fun createAuDuoVoiceEngine(): AuDuoVoiceEngine? = null
