package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.KaraokeTurnPattern
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.karaoke_title
import com.metrolist.shared.generated.resources.karaoke_collapse
import com.metrolist.shared.generated.resources.karaoke_expand
import com.metrolist.shared.generated.resources.karaoke_sync
import com.metrolist.shared.generated.resources.karaoke_sync_hint
import com.metrolist.shared.generated.resources.lyrics_style
import com.metrolist.shared.generated.resources.lyrics_style_classic
import com.metrolist.shared.generated.resources.lyrics_style_karaoke
import com.metrolist.shared.generated.resources.lyrics_style_minimal
import com.metrolist.shared.generated.resources.lyrics_style_stage
import com.metrolist.shared.generated.resources.lyrics_motion
import com.metrolist.shared.generated.resources.lyrics_motion_fade
import com.metrolist.shared.generated.resources.lyrics_motion_slide
import com.metrolist.shared.generated.resources.lyrics_motion_grow
import com.metrolist.shared.generated.resources.lyrics_motion_fill
import com.metrolist.shared.generated.resources.karaoke_partner
import com.metrolist.shared.generated.resources.karaoke_strength_percent
import com.metrolist.shared.generated.resources.karaoke_turn_alternating
import com.metrolist.shared.generated.resources.karaoke_turn_label
import com.metrolist.shared.generated.resources.karaoke_turn_together
import com.metrolist.shared.generated.resources.karaoke_vocal_suppression
import com.metrolist.shared.generated.resources.karaoke_you
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.AudiciIcons
import com.metrolist.shared.ui.player.LocalPlayerPlatform
import com.metrolist.shared.ui.theme.LocalSongAccent
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// The player sits on near-black (and pure-black themes flatten every surface
// container to black), so the karaoke card carries its own dark green-tinted
// surface plus a hairline border. Lyrics can never show through it.
private val KaraokeCardColor = Color(0xFF171B17)
private val KaraokeCardBorder = Color(0xFF2E3B2E)
private val KaraokeCardContent = Color(0xFFF2F5F2)
private val KaraokeCardMuted = Color(0xFFB9C4B9)

/**
 * Karaoke controls in their own rounded card above the lyrics: vocal
 * suppression slider with a percent pill, and, only inside an AuDuo room with
 * a partner, the turn pattern picker plus the Kamu/Dia legend. Solo listening
 * shows just the slider, because there is no partner to take turns with.
 *
 * The caller must place this in normal layout flow above the lyrics (see
 * LyricsViewWithPosition). It used to be emitted as a sibling of the lyrics
 * inside a box-like parent, so the lyrics drew and touched over it: lyric
 * words showed behind the slider and the chips never received taps.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KaraokeBar(
    hasPartner: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!Settings.shared.karaokeEnabled) return
    val strength = Settings.shared.karaokeStrength
    val songAccent = LocalSongAccent.current
    val pattern = Settings.shared.karaokeTurnPattern
    // Keadaan lipat diingat selama sesi pemutar, biar lirik kelihatan penuh.
    var collapsed by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        color = KaraokeCardColor,
        contentColor = KaraokeCardContent,
        border = BorderStroke(1.dp, songAccent.accent.copy(alpha = 0.35f)),
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { collapsed = !collapsed }
                        .padding(vertical = 2.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(songAccent.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AudiciIcons.Karaoke,
                        contentDescription = null,
                        tint = songAccent.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text =
                        stringResource(
                            if (collapsed) Res.string.karaoke_title else Res.string.karaoke_vocal_suppression,
                        ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = KaraokeCardContent,
                )
                Box(modifier = Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = songAccent.accent,
                    contentColor = songAccent.onAccent,
                ) {
                    Text(
                        text = stringResource(Res.string.karaoke_strength_percent, (strength * 100).roundToInt()),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp).widthIn(min = 44.dp),
                    )
                }
            }
            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Mic suara berdua wajib ada di layar karaoke, satu keadaan
            // dengan pemutar dan halaman Ruangan.
            LocalPlayerPlatform.current.AuDuoVoiceMicControl()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TurnChip(
                    selected = Settings.shared.karaokeSyncEnabled,
                    label = stringResource(Res.string.karaoke_sync),
                    onClick = { Settings.shared.karaokeSyncEnabled = !Settings.shared.karaokeSyncEnabled },
                )
                Text(
                    text = stringResource(Res.string.karaoke_sync_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = KaraokeCardMuted,
                )
            }
            Text(
                text = stringResource(Res.string.lyrics_style),
                style = MaterialTheme.typography.labelMedium,
                color = KaraokeCardMuted,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "KLASIK" to Res.string.lyrics_style_classic,
                    "KARAOKE" to Res.string.lyrics_style_karaoke,
                    "MINIMAL" to Res.string.lyrics_style_minimal,
                    "PANGGUNG" to Res.string.lyrics_style_stage,
                ).forEach { (id, label) ->
                    TurnChip(
                        selected = Settings.shared.lyricsDisplayStyle == id,
                        label = stringResource(label),
                        onClick = { Settings.shared.lyricsDisplayStyle = id },
                    )
                }
            }
            Text(
                text = stringResource(Res.string.lyrics_motion),
                style = MaterialTheme.typography.labelMedium,
                color = KaraokeCardMuted,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "PUDAR" to Res.string.lyrics_motion_fade,
                    "GESER" to Res.string.lyrics_motion_slide,
                    "MEMBESAR" to Res.string.lyrics_motion_grow,
                    "ISIAN" to Res.string.lyrics_motion_fill,
                ).forEach { (id, label) ->
                    TurnChip(
                        selected = Settings.shared.lyricsMotionStyle == id,
                        label = stringResource(label),
                        onClick = { Settings.shared.lyricsMotionStyle = id },
                    )
                }
            }
            Slider(
                value = strength,
                onValueChange = { Settings.shared.karaokeStrength = it },
                valueRange = 0f..1f,
                colors =
                    SliderDefaults.colors(
                        thumbColor = songAccent.accent,
                        activeTrackColor = songAccent.accent,
                        inactiveTrackColor = Color(0xFF334033),
                    ),
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(
                visible = hasPartner,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.karaoke_turn_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = KaraokeCardMuted,
                        )
                        if (pattern == KaraokeTurnPattern.TOGETHER) {
                            LegendDot(color = KaraokeTogetherColor, label = stringResource(Res.string.karaoke_turn_together))
                        } else {
                            LegendDot(color = KaraokeYouColor, label = stringResource(Res.string.karaoke_you))
                            LegendDot(color = KaraokePartnerColor, label = stringResource(Res.string.karaoke_partner))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TurnChip(
                            selected = pattern == KaraokeTurnPattern.ALTERNATING,
                            label = stringResource(Res.string.karaoke_turn_alternating),
                            onClick = { Settings.shared.karaokeTurnPattern = KaraokeTurnPattern.ALTERNATING },
                        )
                        TurnChip(
                            selected = pattern == KaraokeTurnPattern.TOGETHER,
                            label = stringResource(Res.string.karaoke_turn_together),
                            onClick = { Settings.shared.karaokeTurnPattern = KaraokeTurnPattern.TOGETHER },
                        )
                    }
                }
            }
            }
            }
        }
    }
}

@Composable
private fun TurnChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val songAccent = LocalSongAccent.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
        shape = CircleShape,
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = Color(0xFF222822),
                labelColor = KaraokeCardMuted,
                selectedContainerColor = songAccent.accent,
                selectedLabelColor = songAccent.onAccent,
            ),
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = KaraokeCardBorder,
                selectedBorderColor = songAccent.accent,
            ),
    )
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(9.dp).clip(CircleShape).background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = KaraokeCardMuted,
        )
    }
}
