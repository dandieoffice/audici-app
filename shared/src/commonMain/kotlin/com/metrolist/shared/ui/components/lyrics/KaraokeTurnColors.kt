package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.constants.KaraokeTurnPattern
import com.metrolist.shared.model.LyricsEntry

/**
 * Karaoke turn colors, picked for the near-black player background: Audici
 * green for you, a bright sky blue for the partner, warm yellow for singing
 * together. Inactive lines render these at reduced alpha (see Lines.kt), so
 * the active line stands out without the rest becoming unreadable.
 */
val KaraokeYouColor: Color = Color(0xFF2FD35F)
val KaraokePartnerColor: Color = Color(0xFF5EB2FF)
val KaraokeTogetherColor: Color = Color(0xFFFFD23F)

/**
 * Turn color for one lyrics line while karaoke is on, null when karaoke is
 * off so plain lyrics stay exactly as before.
 *
 * Solo (no AuDuo partner in the room): every line is your color, whatever
 * pattern was picked earlier. There is no "Dia" when nobody else is there.
 *
 * With a partner, ALTERNATING gives the first distinct agent your color and
 * the second the partner color; without at least two distinct agents in the
 * song, lines alternate by visible line index. TOGETHER paints every line
 * the together color.
 */
fun karaokeLineColor(
    entry: LyricsEntry,
    lineIndex: Int,
    agentOrder: List<String>,
    pattern: KaraokeTurnPattern,
    karaokeEnabled: Boolean,
    hasPartner: Boolean,
    youColor: Color = KaraokeYouColor,
): Color? {
    if (!karaokeEnabled) return null
    if (!hasPartner) return youColor
    if (pattern == KaraokeTurnPattern.TOGETHER) return KaraokeTogetherColor
    val agentIndex = entry.agent?.let { agentOrder.indexOf(it) }
    if (agentIndex != null && agentIndex >= 0 && agentOrder.size >= 2) {
        return if (agentIndex == 0) youColor else KaraokePartnerColor
    }
    return if (lineIndex % 2 == 0) youColor else KaraokePartnerColor
}

/** Distinct agent ids in first-appearance order, for turn coloring. */
fun karaokeAgentOrder(lyrics: List<LyricsEntry>): List<String> = lyrics.mapNotNull { it.agent }.distinct()
