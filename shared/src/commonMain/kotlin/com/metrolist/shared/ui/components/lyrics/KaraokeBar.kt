package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.metrolist.shared.generated.resources.karaoke_pitch
import com.metrolist.shared.generated.resources.karaoke_pitch_lower
import com.metrolist.shared.generated.resources.karaoke_pitch_raise
import com.metrolist.shared.generated.resources.karaoke_pitch_reset
import com.metrolist.shared.generated.resources.karaoke_pitch_value
import com.metrolist.shared.generated.resources.karaoke_tempo
import com.metrolist.shared.generated.resources.karaoke_tempo_faster
import com.metrolist.shared.generated.resources.karaoke_tempo_reset
import com.metrolist.shared.generated.resources.karaoke_tempo_slower
import com.metrolist.shared.generated.resources.karaoke_tempo_value
import com.metrolist.shared.generated.resources.karaoke_turn_together
import com.metrolist.shared.generated.resources.karaoke_vocal_suppression
import com.metrolist.shared.generated.resources.karaoke_you
import com.metrolist.shared.generated.resources.lyrics_indonesian_translation
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.AudiciIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.player.LocalPlayerPlatform
import com.metrolist.shared.ui.theme.LocalSongAccent
import com.metrolist.shared.utils.formatPlaybackPitch
import com.metrolist.shared.utils.formatPlaybackSpeed
import com.metrolist.shared.utils.playbackPitchToSemitones
import com.metrolist.shared.utils.semitonesToPlaybackPitch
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
 * Karaoke controls in their own rounded card above the lyrics. Collapsed by
 * default so the lyrics stay visible: the header shows the title, the vocal
 * suppression percent and a clear down arrow, with the vocal suppression
 * slider right under it. Tapping the header (arrow flips up) opens the rest,
 * grouped: mic/sync/translation, pitch/tempo, lyrics style/motion, and, only
 * inside an AuDuo room with a partner, the turn pattern picker plus the
 * Kamu/Dia legend.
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
    val controller = LocalPlaybackController.current
    val playbackState by controller.state.collectAsState()
    val strength = Settings.shared.karaokeStrength
    val songAccent = LocalSongAccent.current
    val pattern = Settings.shared.karaokeTurnPattern
    // Bawaan ringkas biar kartu tidak menutupi lirik; keadaan lipat diingat
    // selama sesi pemutar.
    var collapsed by rememberSaveable { mutableStateOf(true) }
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
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val toggleDescription =
                stringResource(if (collapsed) Res.string.karaoke_expand else Res.string.karaoke_collapse)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClickLabel = toggleDescription) { collapsed = !collapsed }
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
                    text = stringResource(Res.string.karaoke_title),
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
                // Panah buka-tutup dibuat jelas: lingkaran aksen di ujung
                // header, turun saat ringkas dan naik saat terbuka. Ketuknya
                // ikut baris header, jadi tidak ada target ketuk ganda.
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(songAccent.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector =
                            if (collapsed) {
                                MetrolistIcons.Outlined.KeyboardArrowDown
                            } else {
                                MetrolistIcons.Outlined.KeyboardArrowUp
                            },
                        contentDescription = toggleDescription,
                        tint = songAccent.accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            // Slider Tekan vokal selalu tampil di atas, dekat judul dan
            // persen, supaya bisa diatur tanpa membuka kartu.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(Res.string.karaoke_vocal_suppression),
                    style = MaterialTheme.typography.labelMedium,
                    color = KaraokeCardMuted,
                )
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
                    modifier = Modifier.weight(1f),
                )
            }
            AnimatedVisibility(
                visible = !collapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
            // Isi terbuka dikelompokkan dengan pemisah, bukan ditumpuk rapat:
            // mic/sinkron/terjemahan, nada/tempo, gaya/animasi, lalu giliran.
            // Isi terbuka bisa digulir sendiri sampai Animasi lirik dan
            // monitor suara utuh. Tanpa ini kartu yang lebih tinggi dari
            // ruang lirik kepotong di bawah dan tidak terjangkau, karena
            // kolom induknya tingginya tetap. Batas tinggi di luar
            // verticalScroll supaya rentang gulirnya benar.
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier =
                    Modifier
                        .padding(top = 6.dp)
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Mic suara berdua wajib ada di layar karaoke, satu keadaan
                // dengan pemutar dan halaman Ruangan.
                LocalPlayerPlatform.current.AuDuoVoiceMicControl()
                LocalPlayerPlatform.current.KaraokeMonitorControl()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TurnChip(
                        modifier = Modifier.weight(1f),
                        selected = Settings.shared.karaokeSyncEnabled,
                        label = stringResource(Res.string.karaoke_sync),
                        onClick = { Settings.shared.karaokeSyncEnabled = !Settings.shared.karaokeSyncEnabled },
                    )
                    TurnChip(
                        modifier = Modifier.weight(1f),
                        selected = Settings.shared.lyricsIndonesianTranslation,
                        label = stringResource(Res.string.lyrics_indonesian_translation),
                        onClick = {
                            Settings.shared.updateLyricsIndonesianTranslation(
                                !Settings.shared.lyricsIndonesianTranslation,
                            )
                        },
                    )
                }
                Text(
                    text = stringResource(Res.string.karaoke_sync_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = KaraokeCardMuted,
                )
            }
            HorizontalDivider(color = KaraokeCardBorder.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Naik-turun nada buat karaoke: semiton penuh, diterapkan ke
            // pemutaran lewat PlaybackParameters dan tersimpan di preferensi
            // oleh controller. Ketuk nilai untuk kembali ke nada asli.
            val semitones = playbackPitchToSemitones(playbackState.playbackPitch).roundToInt()
            StepperRow(
                label = stringResource(Res.string.karaoke_pitch),
                value = stringResource(Res.string.karaoke_pitch_value, formatPlaybackPitch(semitones.toFloat())),
                decreaseDescription = stringResource(Res.string.karaoke_pitch_lower),
                increaseDescription = stringResource(Res.string.karaoke_pitch_raise),
                resetDescription = stringResource(Res.string.karaoke_pitch_reset),
                decreaseEnabled = playbackState.isPitchProcessingAvailable && semitones > -6,
                increaseEnabled = playbackState.isPitchProcessingAvailable && semitones < 6,
                onDecrease = {
                    controller.setPlaybackPitch(semitonesToPlaybackPitch((semitones - 1).toFloat()))
                },
                onIncrease = {
                    controller.setPlaybackPitch(semitonesToPlaybackPitch((semitones + 1).toFloat()))
                },
                onReset = { controller.setPlaybackPitch(1f) },
            )
            StepperRow(
                label = stringResource(Res.string.karaoke_tempo),
                value = stringResource(Res.string.karaoke_tempo_value, formatPlaybackSpeed(playbackState.playbackSpeed)),
                decreaseDescription = stringResource(Res.string.karaoke_tempo_slower),
                increaseDescription = stringResource(Res.string.karaoke_tempo_faster),
                resetDescription = stringResource(Res.string.karaoke_tempo_reset),
                // Tempo dikunci saat ada partner AuDuo supaya tidak
                // menggeser sinkronisasi ruangan; nada tetap bebas diubah.
                decreaseEnabled = !hasPartner && playbackState.playbackSpeed > 0.5f,
                increaseEnabled = !hasPartner && playbackState.playbackSpeed < 1.5f,
                onDecrease = {
                    controller.setPlaybackSpeed(
                        ((playbackState.playbackSpeed - 0.05f) * 20).roundToInt() / 20f,
                    )
                },
                onIncrease = {
                    controller.setPlaybackSpeed(
                        ((playbackState.playbackSpeed + 0.05f) * 20).roundToInt() / 20f,
                    )
                },
                onReset = { controller.setPlaybackSpeed(1f) },
            )
            }
            HorizontalDivider(color = KaraokeCardBorder.copy(alpha = 0.6f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            }
            AnimatedVisibility(
                visible = hasPartner,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = KaraokeCardBorder.copy(alpha = 0.6f))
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
private fun StepperRow(
    label: String,
    value: String,
    decreaseDescription: String,
    increaseDescription: String,
    resetDescription: String,
    decreaseEnabled: Boolean,
    increaseEnabled: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onReset: () -> Unit,
) {
    val songAccent = LocalSongAccent.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = KaraokeCardMuted,
            modifier = Modifier.weight(1f),
        )
        StepperButton(
            icon = MetrolistIcons.Filled.Remove,
            contentDescription = decreaseDescription,
            enabled = decreaseEnabled,
            onClick = onDecrease,
        )
        Surface(
            shape = CircleShape,
            color = Color(0xFF222822),
            contentColor = KaraokeCardContent,
            border = BorderStroke(1.dp, KaraokeCardBorder),
            modifier =
                Modifier
                    .clip(CircleShape)
                    .clickable(onClickLabel = resetDescription) { onReset() },
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = songAccent.accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp).widthIn(min = 76.dp),
            )
        }
        StepperButton(
            icon = MetrolistIcons.Filled.Add,
            contentDescription = increaseDescription,
            enabled = increaseEnabled,
            onClick = onIncrease,
        )
    }
}

@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val songAccent = LocalSongAccent.current
    Box(
        modifier =
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) songAccent.accent.copy(alpha = 0.18f) else Color(0xFF222822),
                ).clickable(enabled = enabled, onClickLabel = contentDescription) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) songAccent.accent else KaraokeCardMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun TurnChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val songAccent = LocalSongAccent.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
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
