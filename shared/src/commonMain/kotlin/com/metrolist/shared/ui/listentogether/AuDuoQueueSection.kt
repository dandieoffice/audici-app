@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.listen_together_queue_add
import com.metrolist.shared.generated.resources.listen_together_queue_empty
import com.metrolist.shared.generated.resources.listen_together_queue_more
import com.metrolist.shared.generated.resources.listen_together_queue_search_hint
import com.metrolist.shared.generated.resources.listen_together_queue_title
import com.metrolist.shared.generated.resources.listen_together_suggestion_waiting
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ModalBottomSheet
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.components.SongListItem
import com.metrolist.shared.ui.components.images.AsyncImage
import androidx.compose.ui.layout.ContentScale
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

private const val QUEUE_ROWS_SHOWN = 10

/**
 * Antrean bareng AuDuo: kelihatan di kedua sisi room, tiap lagu jelas siapa
 * yang menambahkan, dan partner bisa menambah lagu langsung dari sini
 * lewat pencarian. Lagu partner yang masih menunggu persetujuan host di
 * room ramai tampil di bawah antrean dengan keterangan menunggu.
 */
@Composable
fun AuDuoQueueSection(
    manager: ListenTogetherManager,
    roomState: RoomState,
    submittedSuggestions: Map<String, TrackInfo>,
    modifier: Modifier = Modifier,
) {
    var showAddSong by remember { mutableStateOf(false) }
    var showAllQueue by remember { mutableStateOf(false) }
    val queue = roomState.queue
    val waiting = submittedSuggestions.values.filter { track -> queue.none { it.id == track.id } }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.listen_together_queue_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Button(
                onClick = { showAddSong = true },
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(Res.string.listen_together_queue_add),
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (queue.isEmpty() && waiting.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.listen_together_queue_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
                queue.take(if (showAllQueue) queue.size else QUEUE_ROWS_SHOWN).forEachIndexed { index, track ->
                    key("queue-${track.id}-$index") {
                        QueueTrackRow(
                            position = index + 1,
                            track = track,
                            onMove = { target ->
                                manager.moveRoomQueueItem(index, target.coerceIn(0, queue.lastIndex))
                            },
                            onRemove = { manager.removeRoomQueueItem(index) },
                        )
                    }
                }
                if (queue.size > QUEUE_ROWS_SHOWN && !showAllQueue) {
                    // Antrean dibatasi 10, sisanya dibuka lewat Lihat semua.
                    // Drag urut dan geser hapus tetap jalan di semua baris.
                    Button(
                        onClick = { showAllQueue = true },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text =
                                stringResource(Res.string.see_all) +
                                    " (" +
                                    stringResource(
                                        Res.string.listen_together_queue_more,
                                        queue.size - QUEUE_ROWS_SHOWN,
                                    ) +
                                    ")",
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                waiting.forEach { track ->
                    key("waiting-${track.id}") {
                        QueueTrackRow(
                            position = null,
                            track = track,
                            waitingLabel = stringResource(Res.string.listen_together_suggestion_waiting),
                        )
                    }
                }
            }
        }
    }
    PopupVisibility(visible = showAddSong) {
        ModalBottomSheet(onDismissRequest = { showAddSong = false }) {
            AuDuoAddSongSheet(
                onDismiss = { showAddSong = false },
                onAddSong = { song ->
                    manager.addTrackToRoomQueue(song)
                    showAddSong = false
                },
            )
        }
    }
}

@Composable
private fun QueueTrackRow(
    position: Int?,
    track: TrackInfo,
    waitingLabel: String? = null,
    onMove: ((Int) -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    // Baris antrean bersih: nomor kecil, thumbnail, judul dan artis terbaca
    // utuh, pegangan drag di kanan. Urut ulang cukup seret pegangannya,
    // hapus cukup geser barisnya ke samping. Tanpa chip dan tanpa tombol
    // panah atau hapus yang makan tempat judul.
    var dragOffsetY by remember(track.id, position) { mutableFloatStateOf(0f) }
    var swipeOffsetX by remember(track.id, position) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 62.dp.toPx() }
    val swipeThresholdPx = with(density) { 96.dp.toPx() }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = dragOffsetY
                    translationX = swipeOffsetX
                    alpha = if (dragOffsetY != 0f) 0.92f else 1f
                }.then(
                    if (onRemove != null) {
                        Modifier.pointerInput(track.id, position) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (swipeOffsetX < -swipeThresholdPx || swipeOffsetX > swipeThresholdPx) {
                                        onRemove()
                                    }
                                    swipeOffsetX = 0f
                                },
                                onDragCancel = { swipeOffsetX = 0f },
                            ) { change, dragAmount ->
                                change.consume()
                                swipeOffsetX += dragAmount
                            }
                        }
                    } else {
                        Modifier
                    },
                ).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (position != null) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box(
            modifier =
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (!track.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    url = track.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Icon(
                    imageVector = MetrolistIcons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (waitingLabel != null) track.artist + " - " + waitingLabel else track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onMove != null && position != null) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .pointerInput(track.id, position) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    val steps = (dragOffsetY / rowHeightPx).roundToInt()
                                    if (steps != 0) onMove(position - 1 + steps)
                                    dragOffsetY = 0f
                                },
                                onDragCancel = { dragOffsetY = 0f },
                            ) { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount
                            }
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.DragHandle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun AuDuoAddSongSheet(
    onDismiss: () -> Unit,
    onAddSong: (SongItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun search() {
        val submitted = query.trim()
        if (submitted.isBlank()) return
        searchJob?.cancel()
        searchJob =
            scope.launch {
                isSearching = true
                failed = false
                try {
                    results =
                        GlobalYouTubeRepository.instance
                            .searchFiltered(
                                submitted,
                                SearchFilter.SONG,
                                recordSearchHistory = !Settings.shared.pauseSearchHistory,
                            ).items
                            .filterIsInstance<SongItem>()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                } finally {
                    isSearching = false
                }
            }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.listen_together_queue_add),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(stringResource(Res.string.listen_together_queue_search_hint)) },
                leadingIcon = {
                    Icon(imageVector = MetrolistIcons.Default.Search, contentDescription = null)
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                shape = RoundedCornerShape(16.dp),
            )
            Button(onClick = { search() }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.search))
            }
        }
        if (failed) {
            Text(
                text = stringResource(Res.string.error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (isSearching) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                LoadingIndicator()
            }
        } else if (results.isNotEmpty()) {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                itemsIndexed(results, key = { index, song -> "auduo-add-${song.id}-$index" }) { _, song ->
                    SongListItem(
                        song = song,
                        onClick = { onAddSong(song) },
                        onShowMenu = { onAddSong(song) },
                        showThumbnail = true,
                    )
                }
            }
        }
    }
}
