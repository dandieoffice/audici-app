@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.deselect_all
import com.metrolist.shared.generated.resources.listen_together_queue_clear_all
import com.metrolist.shared.generated.resources.listen_together_queue_clear_confirm_text
import com.metrolist.shared.generated.resources.listen_together_queue_clear_confirm_title
import com.metrolist.shared.generated.resources.listen_together_queue_delete_selected
import com.metrolist.shared.generated.resources.listen_together_queue_mark
import com.metrolist.shared.generated.resources.listen_together_queue_mark_all
import com.metrolist.shared.generated.resources.listen_together_queue_add
import com.metrolist.shared.generated.resources.listen_together_queue_add_selected
import com.metrolist.shared.generated.resources.listen_together_queue_added_result
import com.metrolist.shared.generated.resources.listen_together_queue_import
import com.metrolist.shared.generated.resources.listen_together_queue_playlist_empty
import com.metrolist.shared.generated.resources.listen_together_queue_select_songs
import com.metrolist.shared.generated.resources.listen_together_queue_source_playlist
import com.metrolist.shared.generated.resources.listen_together_queue_source_search
import com.metrolist.shared.generated.resources.listen_together_queue_source_spotify
import com.metrolist.shared.generated.resources.listen_together_queue_spotify_hint
import com.metrolist.shared.generated.resources.listen_together_queue_empty
import com.metrolist.shared.generated.resources.listen_together_queue_more
import com.metrolist.shared.generated.resources.listen_together_queue_search_hint
import com.metrolist.shared.generated.resources.listen_together_queue_title
import com.metrolist.shared.generated.resources.listen_together_suggestion_waiting
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.select_all
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.canManageRoom
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.UnifiedPlaylistImporter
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
    database: MusicDatabase? = null,
) {
    var showAddSong by remember { mutableStateOf(false) }
    var showAllQueue by remember { mutableStateOf(false) }
    var marking by remember { mutableStateOf(false) }
    var markedIndexes by remember { mutableStateOf(emptySet<Int>()) }
    var confirmClearAll by remember { mutableStateOf(false) }
    val role by manager.role.collectAsState()
    val myUsername by manager.username.collectAsState()
    // Co-host mengelola antrean sama seperti host: tandai, hapus,
    // kosongkan, dan putar langsung dari antrean.
    val isHost = role.canManageRoom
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
        // Tandai dan hapus semua hanya host/co-host. Tamu menyarankan lagu,
        // menaikkan urutan antrean, dan menghapus lagu tambahannya sendiri.
        if (queue.isNotEmpty() && isHost) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (marking) {
                    Button(
                        onClick = {
                            marking = false
                            markedIndexes = emptySet()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    ) {
                        Text(stringResource(Res.string.cancel), maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = { markedIndexes = queue.indices.toSet() },
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    ) {
                        Text(
                            stringResource(Res.string.listen_together_queue_mark_all),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Button(
                        onClick = {
                            manager.removeRoomQueueItems(markedIndexes)
                            marking = false
                            markedIndexes = emptySet()
                        },
                        enabled = markedIndexes.isNotEmpty(),
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                    ) {
                        Text(
                            stringResource(
                                Res.string.listen_together_queue_delete_selected,
                                markedIndexes.size,
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    Button(
                        onClick = { marking = true },
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    ) {
                        Text(
                            stringResource(Res.string.listen_together_queue_mark),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Button(
                        onClick = { confirmClearAll = true },
                        shapes = ButtonDefaults.shapes(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                    ) {
                        Text(
                            stringResource(Res.string.listen_together_queue_clear_all),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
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
                            marking = isHost && marking,
                            marked = index in markedIndexes,
                            onToggleMark =
                                if (isHost) {
                                    {
                                        markedIndexes =
                                            if (index in markedIndexes) {
                                                markedIndexes - index
                                            } else {
                                                markedIndexes + index
                                            }
                                    }
                                } else {
                                    null
                                },
                            onMove = { target ->
                                manager.moveRoomQueueItem(index, target.coerceIn(0, queue.lastIndex))
                            },
                            onRemove =
                                if (
                                    isHost ||
                                    track.suggestedBy?.trim()
                                        ?.equals(myUsername.trim(), ignoreCase = true) == true
                                ) {
                                    ({ manager.removeRoomQueueItem(index) })
                                } else {
                                    null
                                },
                            onPlay = if (isHost) ({ manager.playRoomQueueItem(index) }) else null,
                        )
                    }
                }
                if (queue.size > QUEUE_ROWS_SHOWN && !showAllQueue) {
                    // Antrean dibatasi 10, sisanya dibuka lewat Lihat semua.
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
        AuDuoMixSection(
            manager = manager,
            roomState = roomState,
            database = database,
        )
        AuDuoCollabPlaylistSection(
            roomState = roomState,
            database = database,
        )
    }
    if (confirmClearAll && isHost) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text(stringResource(Res.string.listen_together_queue_clear_confirm_title)) },
            text = { Text(stringResource(Res.string.listen_together_queue_clear_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        manager.clearRoomQueue()
                        confirmClearAll = false
                        marking = false
                        markedIndexes = emptySet()
                    },
                ) {
                    Text(stringResource(Res.string.listen_together_queue_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
    PopupVisibility(visible = showAddSong) {
        ModalBottomSheet(onDismissRequest = { showAddSong = false }) {
            AuDuoAddSongSheet(
                database = database,
                onDismiss = { showAddSong = false },
                onAddSong = { song ->
                    // Habis pilih lagu dari hasil cari, sheet dan hasil
                    // carinya tetap tampil biar bisa nambah lagu lain
                    // tanpa cari ulang.
                    manager.addTrackToRoomQueue(song)
                },
                onAddSongs = { songs ->
                    songs.forEach { manager.addTrackToRoomQueue(it) }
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
    marking: Boolean = false,
    marked: Boolean = false,
    onToggleMark: (() -> Unit)? = null,
    onMove: ((Int) -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = null,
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
                    if (onRemove != null && !marking) {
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
                ).then(
                    when {
                        marking && onToggleMark != null -> Modifier.clickable { onToggleMark() }
                        // Ketuk lagu langsung putar tersinkron partner.
                        // Seret pegangan buat urut, geser baris buat hapus.
                        onPlay != null -> Modifier.clickable { onPlay() }
                        else -> Modifier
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
            if (onPlay != null && !marking) {
                Box(
                    modifier =
                        Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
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
        if (marking) {
            Checkbox(
                checked = marked,
                onCheckedChange = { onToggleMark?.invoke() },
            )
        } else if (onMove != null && position != null) {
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

private enum class AuDuoQueueSource { SEARCH, PLAYLIST, SPOTIFY }

/**
 * Tambah lagu ke antrean bareng dari tiga sumber: cari lagu sendiri,
 * pilih lagu dari playlist yang sudah ada, atau impor link Spotify lalu
 * pilih lagunya. Antrean defaultnya kosong, tidak ada yang masuk otomatis
 * tanpa dipilih user.
 */
@Composable
private fun AuDuoAddSongSheet(
    database: MusicDatabase?,
    onDismiss: () -> Unit,
    onAddSong: (SongItem) -> Unit,
    onAddSongs: (List<SongItem>) -> Unit,
) {
    var source by remember { mutableStateOf(AuDuoQueueSource.SEARCH) }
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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QueueSourceButton(
                label = stringResource(Res.string.listen_together_queue_source_search),
                selected = source == AuDuoQueueSource.SEARCH,
                modifier = Modifier.weight(1f),
            ) { source = AuDuoQueueSource.SEARCH }
            QueueSourceButton(
                label = stringResource(Res.string.listen_together_queue_source_playlist),
                selected = source == AuDuoQueueSource.PLAYLIST,
                modifier = Modifier.weight(1f),
            ) { source = AuDuoQueueSource.PLAYLIST }
            QueueSourceButton(
                label = stringResource(Res.string.listen_together_queue_source_spotify),
                selected = source == AuDuoQueueSource.SPOTIFY,
                modifier = Modifier.weight(1f),
            ) { source = AuDuoQueueSource.SPOTIFY }
        }
        when (source) {
            AuDuoQueueSource.SEARCH -> AuDuoQueueSearch(onAddSong)
            AuDuoQueueSource.PLAYLIST -> AuDuoQueueFromPlaylist(database, onAddSongs)
            AuDuoQueueSource.SPOTIFY -> AuDuoQueueFromSpotifyLink(onAddSongs)
        }
    }
}

@Composable
private fun QueueSourceButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        colors =
            if (selected) {
                ButtonDefaults.buttonColors()
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            },
    ) {
        Text(text = label, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun AuDuoQueueSearch(onAddSong: (SongItem) -> Unit) {
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var addedIds by remember { mutableStateOf(emptySet<String>()) }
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
            Text(stringResource(Res.string.search), maxLines = 1, softWrap = false)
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
                val added = song.id in addedIds
                SongListItem(
                    song = song,
                    onClick = {
                        if (!added) {
                            addedIds = addedIds + song.id
                            onAddSong(song)
                        }
                    },
                    onShowMenu = {
                        if (!added) {
                            addedIds = addedIds + song.id
                            onAddSong(song)
                        }
                    },
                    showThumbnail = true,
                    trailingContent =
                        if (added) {
                            {
                                Icon(
                                    imageVector = MetrolistIcons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
private fun AuDuoQueueFromPlaylist(
    database: MusicDatabase?,
    onAddSongs: (List<SongItem>) -> Unit,
) {
    if (database == null) {
        Text(
            text = stringResource(Res.string.listen_together_queue_playlist_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val playlists by database.dao().playlistsByNameAsc().collectAsState(initial = emptyList())
    var opened by remember { mutableStateOf<Playlist?>(null) }
    val current = opened
    if (current == null) {
        if (playlists.isEmpty()) {
            Text(
                text = stringResource(Res.string.listen_together_queue_playlist_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return
        }
        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
            itemsIndexed(playlists, key = { _, playlist -> "auduo-playlist-${playlist.id}" }) { _, playlist ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { opened = playlist }
                            .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!playlist.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                url = playlist.thumbnailUrl,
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
                            text = playlist.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = playlist.songCount.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        return
    }
    val playlistSongs by database.dao().playlistSongs(current.id).collectAsState(initial = emptyList())
    val songs = remember(playlistSongs) { playlistSongs.map { it.toSongItem() } }
    var selectedIds by remember(current.id) { mutableStateOf(emptySet<String>()) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = current.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = { opened = null }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.back), maxLines = 1, softWrap = false)
        }
    }
    Text(
        text = stringResource(Res.string.listen_together_queue_select_songs),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (songs.isNotEmpty()) {
        val allSongIds = songs.mapTo(mutableSetOf()) { it.id }
        val allSelected = selectedIds.containsAll(allSongIds)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedIds = if (allSelected) emptySet() else allSongIds
                    }.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = allSelected,
                onCheckedChange = { checked ->
                    selectedIds = if (checked) allSongIds else emptySet()
                },
            )
            Text(
                text =
                    stringResource(
                        if (allSelected) Res.string.deselect_all else Res.string.select_all,
                    ),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
        itemsIndexed(songs, key = { index, song -> "auduo-playlist-song-${song.id}-$index" }) { _, song ->
            val checked = song.id in selectedIds
            SongListItem(
                song = song,
                onClick = {
                    selectedIds = if (checked) selectedIds - song.id else selectedIds + song.id
                },
                onShowMenu = {
                    selectedIds = if (checked) selectedIds - song.id else selectedIds + song.id
                },
                showThumbnail = true,
                trailingContent = {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { value ->
                            selectedIds = if (value) selectedIds + song.id else selectedIds - song.id
                        },
                    )
                },
            )
        }
    }
    Button(
        onClick = { onAddSongs(songs.filter { it.id in selectedIds }) },
        enabled = selectedIds.isNotEmpty(),
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(Res.string.listen_together_queue_add_selected, selectedIds.size),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun AuDuoQueueFromSpotifyLink(onAddSongs: (List<SongItem>) -> Unit) {
    var link by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf<List<PlaylistImportManager.CsvTrack>>(emptyList()) }
    var selectedIndexes by remember { mutableStateOf(emptySet<Int>()) }
    var resultText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val addedResultFormat = stringResource(Res.string.listen_together_queue_added_result, 0, 0)

    fun importLink() {
        val submitted = link.trim()
        if (submitted.isBlank() || isLoading) return
        scope.launch {
            isLoading = true
            failed = false
            resultText = null
            try {
                val parsed = UnifiedPlaylistImporter.parseFromInput(submitted).getOrThrow()
                tracks = parsed.tracks
                selectedIndexes = emptySet()
                if (tracks.isEmpty()) failed = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                isLoading = false
            }
        }
    }

    fun addSelected() {
        val chosen = tracks.filterIndexed { index, _ -> index in selectedIndexes }
        if (chosen.isEmpty() || isLoading) return
        scope.launch {
            isLoading = true
            failed = false
            var added = 0
            var notFound = 0
            val matched = mutableListOf<SongItem>()
            for (track in chosen) {
                try {
                    val song =
                        GlobalYouTubeRepository.instance
                            .searchFiltered(
                                (track.title + " " + track.artist).trim(),
                                SearchFilter.SONG,
                                recordSearchHistory = false,
                            ).items
                            .filterIsInstance<SongItem>()
                            .firstOrNull()
                    if (song == null) {
                        notFound++
                    } else {
                        matched += song
                        added++
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    notFound++
                }
            }
            isLoading = false
            if (matched.isEmpty()) {
                failed = true
            } else {
                resultText =
                    addedResultFormat
                        .replaceFirst("0", added.toString())
                        .replaceFirst("0", notFound.toString())
                onAddSongs(matched)
            }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text(stringResource(Res.string.listen_together_queue_spotify_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { importLink() }),
            shape = RoundedCornerShape(16.dp),
        )
        Button(onClick = { importLink() }, enabled = !isLoading, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.listen_together_queue_import), maxLines = 1, softWrap = false)
        }
    }
    if (failed) {
        Text(
            text = stringResource(Res.string.error),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    resultText?.let { text ->
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (isLoading) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator()
        }
    } else if (tracks.isNotEmpty()) {
        Text(
            text = stringResource(Res.string.listen_together_queue_select_songs),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val allTrackIndexes = tracks.indices.toSet()
        val allSelected = selectedIndexes.containsAll(allTrackIndexes)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedIndexes = if (allSelected) emptySet() else allTrackIndexes
                    }.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = allSelected,
                onCheckedChange = { checked ->
                    selectedIndexes = if (checked) allTrackIndexes else emptySet()
                },
            )
            Text(
                text =
                    stringResource(
                        if (allSelected) Res.string.deselect_all else Res.string.select_all,
                    ),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
        LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
            itemsIndexed(tracks, key = { index, track -> "auduo-spotify-$index-${track.title}" }) { index, track ->
                val checked = index in selectedIndexes
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIndexes =
                                    if (checked) selectedIndexes - index else selectedIndexes + index
                            }.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { value ->
                            selectedIndexes =
                                if (value) selectedIndexes + index else selectedIndexes - index
                        },
                    )
                }
            }
        }
        Button(
            onClick = { addSelected() },
            enabled = selectedIndexes.isNotEmpty() && !isLoading,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_queue_add_selected, selectedIndexes.size),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
