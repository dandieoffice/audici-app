package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.duo_session_recap_duration
import com.metrolist.shared.generated.resources.duo_session_recap_hours_minutes
import com.metrolist.shared.generated.resources.duo_session_recap_minutes
import com.metrolist.shared.generated.resources.duo_session_recap_share
import com.metrolist.shared.generated.resources.duo_session_recap_songs
import com.metrolist.shared.generated.resources.duo_session_recap_suggestions
import com.metrolist.shared.generated.resources.duo_session_recap_title
import com.metrolist.shared.generated.resources.duo_session_recap_top_artist
import com.metrolist.shared.generated.resources.duo_session_recap_with
import com.metrolist.shared.listentogether.DuoSessionRecap
import com.metrolist.shared.ui.components.images.AsyncImage
import org.jetbrains.compose.resources.stringResource

private val RecapGreen = Color(0xFF22C55E)
private val RecapPink = Color(0xFFEC4899)
private val RecapDark = Color(0xFF0B120C)

@Composable
internal fun DuoSessionRecapDialog(
    recap: DuoSessionRecap,
    onDismiss: () -> Unit,
    onShareText: ((String) -> Unit)? = null,
) {
    val durationLabel = duoRecapDurationLabel(recap.totalDurationMs)
    val title = stringResource(Res.string.duo_session_recap_title)
    val withLabel = stringResource(Res.string.duo_session_recap_with, recap.partners.joinToString(", "))
    val shareText =
        buildString {
            appendLine("Audici $title $withLabel")
            appendLine("$durationLabel, ${recap.totalSongs} lagu")
            recap.topArtist?.let { appendLine("Artis teratas: $it") }
            recap.tracks.forEachIndexed { index, track ->
                appendLine("${index + 1}. ${track.title} - ${track.artist}")
            }
        }.trim()
    Dialog(onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Kartu persegi gaya Wrapped: gradasi, angka besar, daftar lagu.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(RecapDark, Color(0xFF14532D), RecapPink.copy(alpha = 0.85f)),
                            ),
                        ),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(Res.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = RecapGreen,
                        )
                        Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Text(
                        text = withLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RecapStat(
                            value = durationLabel,
                            label = stringResource(Res.string.duo_session_recap_duration),
                            modifier = Modifier.weight(1f),
                        )
                        RecapStat(
                            value = recap.totalSongs.toString(),
                            label = stringResource(Res.string.duo_session_recap_songs),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    recap.topArtist?.let { artist ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Black.copy(alpha = 0.28f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(Res.string.duo_session_recap_top_artist),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RecapGreen,
                                )
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recap.tracks.forEachIndexed { index, track ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = (index + 1).toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = RecapGreen,
                                    modifier = Modifier.size(22.dp),
                                )
                                AsyncImage(
                                    url = track.thumbnailUrl,
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (recap.suggestionsByPerson.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(Res.string.duo_session_recap_suggestions),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                        recap.suggestionsByPerson.forEach { (person, songs) ->
                            Text(
                                text = "$person: ${songs.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel), maxLines = 1, softWrap = false)
                }
                if (onShareText != null) {
                    Button(
                        onClick = { onShareText(shareText) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) {
                        Text(
                            stringResource(Res.string.duo_session_recap_share),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun duoRecapDurationLabel(totalDurationMs: Long): String {
    val totalMinutes = (totalDurationMs / 60_000L).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        stringResource(Res.string.duo_session_recap_hours_minutes, hours, minutes)
    } else {
        stringResource(Res.string.duo_session_recap_minutes, minutes)
    }
}
