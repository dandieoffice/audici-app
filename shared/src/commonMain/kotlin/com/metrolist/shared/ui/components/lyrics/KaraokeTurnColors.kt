package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.constants.KaraokeTurnPattern
import com.metrolist.shared.model.LyricsEntry

/**
 * Karaoke turn colors. Green is the Audici theme green; partner blue and
 * together yellow are standard bright tones that stay readable on the
 * near-black player background.
 */
val KaraokeYouColor: Color = Color(0xFF22C55E)
val KaraokePartnerColor: Color = Color(0xFF60A5FA)
val KaraokeTogetherColor: Color = Color(0xFFFACC15)

/**
 * Turn color for one lyrics line while karaoke is on, null when karaoke is
 * off so plain lyrics stay exactly as before.
 *
 * ALTERNATING: the first distinct agent sings green (you), the second blue
 * (partner). Without at least two distinct agents in the song, lines
 * alternate green/blue by visible line index. TOGETHER: every line yellow.
 */
fun karaokeLineColor(
    entry: LyricsEntry,
    lineIndex: Int,
    agentOrder: List<String>,
    pattern: KaraokeTurnPattern,
    karaokeEnabled: Boolean,
): Color? {
    if (!karaokeEnabled) return null
    if (pattern == KaraokeTurnPattern.TOGETHER) return KaraokeTogetherColor
    val agentIndex = entry.agent?.let { agentOrder.indexOf(it) }
    if (agentIndex != null && agentIndex >= 0 && agentOrder.size >= 2) {
        return if (agentIndex == 0) KaraokeYouColor else KaraokePartnerColor
    }
    return if (lineIndex % 2 == 0) KaraokeYouColor else KaraokePartnerColor
}

/** Distinct agent ids in first-appearance order, for turn coloring. */
fun karaokeAgentOrder(lyrics: List<LyricsEntry>): List<String> = lyrics.mapNotNull { it.agent }.distinct()
