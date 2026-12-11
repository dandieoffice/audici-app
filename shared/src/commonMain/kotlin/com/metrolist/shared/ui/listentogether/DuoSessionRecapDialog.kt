package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.audici_tagline
import com.metrolist.shared.generated.resources.background_color
import com.metrolist.shared.generated.resources.blurred_artwork
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.duo_session_recap_date
import com.metrolist.shared.generated.resources.duo_session_recap_duration
import com.metrolist.shared.generated.resources.duo_session_recap_hours_minutes
import com.metrolist.shared.generated.resources.duo_session_recap_minutes
import com.metrolist.shared.generated.resources.duo_session_recap_more_songs
import com.metrolist.shared.generated.resources.duo_session_recap_partner
import com.metrolist.shared.generated.resources.duo_session_recap_seconds
import com.metrolist.shared.generated.resources.duo_session_recap_share
import com.metrolist.shared.generated.resources.duo_session_recap_share_square
import com.metrolist.shared.generated.resources.duo_session_recap_share_story
import com.metrolist.shared.generated.resources.duo_session_recap_share_text
import com.metrolist.shared.generated.resources.duo_session_recap_songs
import com.metrolist.shared.generated.resources.duo_session_recap_title
import com.metrolist.shared.generated.resources.duo_session_recap_top_artist
import com.metrolist.shared.generated.resources.duo_session_recap_top_artist_count
import com.metrolist.shared.generated.resources.duo_session_recap_with
import com.metrolist.shared.generated.resources.gradient
import com.metrolist.shared.generated.resources.logo_transparent
import com.metrolist.shared.generated.resources.lyrics_share_content_scale
import com.metrolist.shared.generated.resources.lyrics_share_text_size
import com.metrolist.shared.generated.resources.player_background_style
import com.metrolist.shared.generated.resources.secondary_text_color
import com.metrolist.shared.generated.resources.settings_solid
import com.metrolist.shared.generated.resources.text_color
import com.metrolist.shared.listentogether.DuoSessionRecap
import com.metrolist.shared.ui.components.ExpressiveFilterChip
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.prepareLyricsArtwork
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val RecapGreen = Color(0xFF22C55E)
private val RecapPink = Color(0xFFEC4899)

/**
 * Recap Duo layar penuh gaya Wrapped: gradasi sampul lagu, logo ADS
 * Audici, angka besar, info lengkap sesi, daftar lagu bisa discroll
 * semua, kartu share bisa dicustom kayak kartu lirik (warna latar,
 * gaya latar, warna teks, ukuran teks, skala konten) format persegi
 * dan story 9:16. Tanpa lagu usulan tiap orang.
 */
@Composable
internal fun DuoSessionRecapDialog(
    recap: DuoSessionRecap,
    onDismiss: () -> Unit,
    onShareText: ((String) -> Unit)? = null,
    onShareImage: (suspend (ImageBitmap) -> Boolean)? = null,
) {
    val durationLabel = duoRecapDurationLabel(recap.effectiveDurationMs)
    val title = stringResource(Res.string.duo_session_recap_title)
    val partnerNames = recap.partners.joinToString(", ")
    val withLabel = stringResource(Res.string.duo_session_recap_with, partnerNames)
    val dateLabel = remember(recap.startedAtMs) { duoRecapDateLabel(recap.startedAtMs) }
    val countLabels =
        (0..recap.totalSongs).associateWith { count ->
            stringResource(Res.string.duo_session_recap_top_artist_count, count)
        }
    val moreLabels =
        (0..recap.totalSongs).associateWith { count ->
            stringResource(Res.string.duo_session_recap_more_songs, count)
        }
    val topArtistCountLabel: (Int) -> String = { count -> countLabels[count].orEmpty() }
    val moreSongsLabel: (Int) -> String = { count -> moreLabels[count].orEmpty() }
    val labels =
        DuoRecapLabels(
            appName = stringResource(Res.string.app_name),
            title = title,
            withPartner = withLabel,
            dateLabel = dateLabel,
            durationValue = durationLabel,
            durationLabel = stringResource(Res.string.duo_session_recap_duration),
            songsValue = recap.totalSongs.toString(),
            songsLabel = stringResource(Res.string.duo_session_recap_songs),
            topArtistLabel = stringResource(Res.string.duo_session_recap_top_artist),
            topArtistCountLabel = topArtistCountLabel,
            moreSongsLabel = moreSongsLabel,
            tagline = stringResource(Res.string.audici_tagline),
        )
    val shareText =
        buildString {
            appendLine("Audici $title $withLabel")
            appendLine(dateLabel)
            appendLine("$durationLabel, ${recap.totalSongs} lagu")
            recap.topArtists.forEachIndexed { index, (artist, count) ->
                appendLine("${index + 1}. $artist (${topArtistCountLabel(count)})")
            }
            recap.tracks.forEachIndexed { index, track ->
                appendLine("${index + 1}. ${track.title} - ${track.artist}")
            }
        }.trim()

    var style by remember { mutableStateOf(DuoRecapCardStyle()) }
    var story by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalPlatformContext.current
    val direction = LocalLayoutDirection.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val logo = painterResource(Res.drawable.logo_transparent)

    var thumbnails by remember(recap) { mutableStateOf<List<ImageBitmap?>>(emptyList()) }
    var cover by remember(recap) { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember(recap) { mutableStateOf(emptyList<Color>()) }
    LaunchedEffect(recap) {
        val loaded =
            recap.tracks.map { track ->
                track.thumbnailUrl?.let { url ->
                    runCatching {
                        SingletonImageLoader
                            .get(context)
                            .execute(ImageRequest.Builder(context).data(url).size(256).build())
                            .image
                            ?.toImageBitmap()
                    }.getOrNull()
                }
            }
        thumbnails = loaded
        loaded.firstOrNull { it != null }?.let { first ->
            val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(first) }
            palette = prepared.first
            cover = prepared.second
        }
    }

    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(recap, labels, thumbnails, cover, style, story) {
        preview =
            withContext(Dispatchers.Default) {
                renderDuoRecapImage(
                    recap = recap,
                    labels = labels,
                    thumbnails = thumbnails,
                    logo = logo,
                    textMeasurer = measurer,
                    layoutDirection = direction,
                    story = story,
                    style = style,
                    cover = cover,
                )
            }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B120C)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header gradasi sampul lagu pertama + logo ADS statis.
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        url = recap.tracks.firstOrNull()?.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.55f),
                                            Color(0xFF14532D).copy(alpha = 0.88f),
                                            Color(0xFF0B120C),
                                        ),
                                    ),
                                ),
                    )
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = logo,
                                contentDescription = null,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = labels.appName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium,
                                color = RecapGreen,
                            )
                            Spacer(Modifier.weight(1f))
                            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.16f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = MetrolistIcons.Default.Close,
                                    contentDescription = stringResource(Res.string.close),
                                    tint = Color.White,
                                )
                            }
                        }
                        Text(
                            text = withLabel,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                        Text(
                            text = "${stringResource(Res.string.duo_session_recap_partner)}: $partnerNames",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Text(
                            text = "${stringResource(Res.string.duo_session_recap_date)}: $dateLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RecapStat(durationLabel, labels.durationLabel, Modifier.weight(1f))
                            RecapStat(recap.totalSongs.toString(), labels.songsLabel, Modifier.weight(1f))
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding =
                        androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 20.dp,
                            vertical = 16.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Pratinjau kartu share + format persegi / story.
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExpressiveFilterChip(
                                modifier = Modifier.weight(1f),
                                selected = !story,
                                onClick = { story = false },
                                label = {
                                    Text(
                                        stringResource(Res.string.duo_session_recap_share_square),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                            ExpressiveFilterChip(
                                modifier = Modifier.weight(1f),
                                selected = story,
                                onClick = { story = true },
                                label = {
                                    Text(
                                        stringResource(Res.string.duo_session_recap_share_story),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        preview?.let { bitmap ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = title,
                                contentScale = ContentScale.FillWidth,
                                modifier =
                                    Modifier
                                        .fillMaxWidth(if (story) 0.62f else 1f)
                                        .aspectRatio(if (story) 9f / 16f else 1f)
                                        .clip(RoundedCornerShape(20.dp)),
                            )
                            }
                        }
                    }

                    // Custom kartu kayak kartu lirik.
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                stringResource(Res.string.player_background_style),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DuoRecapBackground.entries.forEach { background ->
                                    ExpressiveFilterChip(
                                        selected = style.background == background,
                                        enabled = background != DuoRecapBackground.BLUR || cover != null,
                                        onClick = { style = style.copy(background = background) },
                                        label = {
                                            Text(
                                                stringResource(
                                                    when (background) {
                                                        DuoRecapBackground.SOLID -> Res.string.settings_solid
                                                        DuoRecapBackground.BLUR -> Res.string.blurred_artwork
                                                        DuoRecapBackground.GRADIENT -> Res.string.gradient
                                                    },
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        },
                                    )
                                }
                            }
                            RecapColorSwatches(
                                stringResource(Res.string.background_color),
                                (
                                    palette +
                                        listOf(
                                            Color(0xFF14532D),
                                            Color(0xFF242424),
                                            Color(0xFF121212),
                                            Color.White,
                                            Color.Black,
                                            RecapPink,
                                        )
                                ).distinct(),
                                style.backgroundColor,
                            ) { style = style.copy(backgroundColor = it) }
                            RecapColorSwatches(
                                stringResource(Res.string.text_color),
                                (palette + listOf(Color.White, Color.Black, RecapGreen)).distinct(),
                                style.textColor,
                            ) { style = style.copy(textColor = it) }
                            RecapColorSwatches(
                                stringResource(Res.string.secondary_text_color),
                                (
                                    palette.map { it.copy(alpha = 0.8f) } +
                                        listOf(
                                            Color.White.copy(alpha = 0.8f),
                                            Color.Black.copy(alpha = 0.7f),
                                            RecapGreen,
                                        )
                                ).distinct(),
                                style.secondaryColor,
                            ) { style = style.copy(secondaryColor = it) }
                            Text(
                                stringResource(
                                    Res.string.lyrics_share_text_size,
                                    (style.textScale * 100).roundToInt(),
                                ),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Slider(
                                value = style.textScale,
                                onValueChange = { style = style.copy(textScale = it) },
                                valueRange = 0.6f..1.6f,
                                modifier = Modifier.height(28.dp),
                            )
                            Text(
                                stringResource(
                                    Res.string.lyrics_share_content_scale,
                                    (style.contentScale * 100).roundToInt(),
                                ),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Slider(
                                value = style.contentScale,
                                onValueChange = { style = style.copy(contentScale = it) },
                                valueRange = 0.6f..1.35f,
                                modifier = Modifier.height(28.dp),
                            )
                        }
                    }

                    // Lima artis teratas + jumlah lagunya.
                    if (recap.topArtists.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = labels.topArtistLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = RecapGreen,
                                    )
                                    recap.topArtists.forEachIndexed { index, (artist, count) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${index + 1}. $artist",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = topArtistCountLabel(count),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.8f),
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Daftar lagu lengkap, semua bisa discroll.
                    itemsIndexed(recap.tracks) { index, track ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = (index + 1).toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = RecapGreen,
                                modifier = Modifier.size(24.dp),
                            )
                            AsyncImage(
                                url = track.thumbnailUrl,
                                contentDescription = null,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge,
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
                            if (track.durationMs > 0) {
                                Text(
                                    text = duoTrackDurationLabel(track.durationMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Tombol bawah jelas: Tutup, teks, Bagikan kartu.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(Res.string.close), maxLines = 1, softWrap = false)
                    }
                    if (onShareText != null) {
                        OutlinedButton(
                            onClick = { onShareText(shareText) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(
                                stringResource(Res.string.duo_session_recap_share_text),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    if (onShareImage != null) {
                        Button(
                            enabled = !busy && preview != null,
                            onClick = {
                                val bitmap = preview ?: return@Button
                                busy = true
                                scope.launch {
                                    runCatching { onShareImage(bitmap) }
                                    busy = false
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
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
private fun RecapColorSwatches(
    label: String,
    colors: List<Color>,
    selected: Color,
    onSelect: (Color) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Color.White, maxLines = 1, softWrap = false)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            colors.forEach { color ->
                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(color)
                            .clickable { onSelect(color) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (color == selected) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(RecapGreen),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun duoRecapDurationLabel(totalDurationMs: Long): String {
    val totalSeconds = (totalDurationMs / 1_000L).toInt()
    val totalMinutes = totalSeconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> stringResource(Res.string.duo_session_recap_hours_minutes, hours, minutes)
        totalMinutes > 0 -> stringResource(Res.string.duo_session_recap_minutes, totalMinutes)
        else -> stringResource(Res.string.duo_session_recap_seconds, totalSeconds)
    }
}

private fun duoTrackDurationLabel(durationMs: Long): String {
    val totalSeconds = (durationMs / 1_000L).toInt()
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}

private fun duoRecapDateLabel(startedAtMs: Long): String {
    if (startedAtMs <= 0L) return ""
    val dateTime =
        Instant.fromEpochMilliseconds(startedAtMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val day = dateTime.day.toString().padStart(2, '0')
    val month = (dateTime.month.ordinal + 1).toString().padStart(2, '0')
    val hour = dateTime.hour.toString().padStart(2, '0')
    val minute = dateTime.minute.toString().padStart(2, '0')
    return "$day/$month/${dateTime.year} $hour.$minute"
}
