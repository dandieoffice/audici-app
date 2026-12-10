/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

// No WebRTC runtime is bundled on desktop yet, so voice calls are
// unavailable there: the room UI says so instead of pretending the mic is
// live. Android ships the real engine; see AuDuoVoiceEngine.android.kt.
actual fun createAuDuoVoiceEngine(signalSink: AuDuoVoiceSignalSink): AuDuoVoiceEngine? = null
