/*
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.audici_about_artist
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_indonesian_translation
import com.metrolist.shared.generated.resources.lyrics_motion
import com.metrolist.shared.generated.resources.lyrics_motion_fade
import com.metrolist.shared.generated.resources.lyrics_motion_fill
import com.metrolist.shared.generated.resources.lyrics_motion_grow
import com.metrolist.shared.generated.resources.lyrics_motion_slide
import com.metrolist.shared.generated.resources.lyrics_style
import com.metrolist.shared.generated.resources.lyrics_style_classic
import com.metrolist.shared.generated.resources.lyrics_style_karaoke
import com.metrolist.shared.generated.resources.lyrics_style_minimal
import com.metrolist.shared.generated.resources.lyrics_style_stage
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource

/**
 * Di bawah kontrol pemutar: pratinjau lirik yang lagi jalan (ketuk buka
 * lirik penuh), lalu profil artis. Ringkas biar sampul tidak kegencet.
 */
@Composable
internal fun PlayerBelowCards(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    artistId: String?,
    artistName: String?,
    artistThumbnail: String?,
    onOpenLyrics: () -> Unit,
    onNavigateToArtist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs by viewModel.currentPosition.collectAsState()
    val lines = remember(lyrics) { lyrics.filter { it.text.isNotBlank() } }
    val activeIndex = remember(lines, positionMs) {
        lines.indexOfLast { it.time <= positionMs }.coerceAtLeast(0)
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (lines.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.38f),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenLyrics),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(Res.string.lyrics),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    Text(
                        text = lines[activeIndex].text.trim(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    lines.getOrNull(activeIndex + 1)?.let { next ->
                        Text(
                            text = next.text.trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (!artistName.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.38f),
                modifier =
                    Modifier.fillMaxWidth().then(
                        if (artistId != null) Modifier.clickable { onNavigateToArtist(artistId) } else Modifier,
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!artistThumbnail.isNullOrBlank()) {
                            AsyncImage(
                                url = artistThumbnail,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp).clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = artistName.trim().firstOrNull()?.uppercase() ?: "",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.audici_about_artist),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                        Text(
                            text = artistName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (artistId != null) {
                        LocalPlayerPlatform.current.ArtistFollowButton(
                            artistId = artistId,
                            artistName = artistName,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pengaturan lirik dibuka dengan ketuk area lirik di pemutar, tidak harus
 * lewat karaoke: gaya, animasi, terjemahan, bagikan, buka lirik penuh.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LyricsStyleSheet(
    onDismiss: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onShareLyrics: (() -> Unit)?,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.lyrics),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(Res.string.lyrics_style), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "KLASIK" to Res.string.lyrics_style_classic,
                    "KARAOKE" to Res.string.lyrics_style_karaoke,
                    "MINIMAL" to Res.string.lyrics_style_minimal,
                    "PANGGUNG" to Res.string.lyrics_style_stage,
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = Settings.shared.lyricsDisplayStyle == id,
                        onClick = { Settings.shared.lyricsDisplayStyle = id },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Text(stringResource(Res.string.lyrics_motion), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "PUDAR" to Res.string.lyrics_motion_fade,
                    "GESER" to Res.string.lyrics_motion_slide,
                    "MEMBESAR" to Res.string.lyrics_motion_grow,
                    "ISIAN" to Res.string.lyrics_motion_fill,
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = Settings.shared.lyricsMotionStyle == id,
                        onClick = { Settings.shared.lyricsMotionStyle = id },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = Settings.shared.lyricsIndonesianTranslation,
                    onClick = {
                        Settings.shared.updateLyricsIndonesianTranslation(
                            !Settings.shared.lyricsIndonesianTranslation,
                        )
                    },
                    label = { Text(stringResource(Res.string.lyrics_indonesian_translation)) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                Button(onClick = onOpenFullLyrics) {
                    Text(stringResource(Res.string.lyrics))
                }
                if (onShareLyrics != null) {
                    OutlinedButton(onClick = onShareLyrics) {
                        Text(stringResource(Res.string.share))
                    }
                }
            }
        }
    }
}
