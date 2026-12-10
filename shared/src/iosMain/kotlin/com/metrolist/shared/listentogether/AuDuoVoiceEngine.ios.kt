/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

// No WebRTC runtime is bundled on iOS yet, so voice calls are unavailable.
// See the JVM actual for what a real engine has to provide.
actual fun createAuDuoVoiceEngine(): AuDuoVoiceEngine? = null
