@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.mostPlayedHistorySongs
import com.metrolist.shared.db.upsertHistorySong
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.listen_together_collab_desc
import com.metrolist.shared.generated.resources.listen_together_collab_failed
import com.metrolist.shared.generated.resources.listen_together_collab_name
import com.metrolist.shared.generated.resources.listen_together_collab_save
import com.metrolist.shared.generated.resources.listen_together_collab_saved
import com.metrolist.shared.generated.resources.listen_together_mix_desc
import com.metrolist.shared.generated.resources.listen_together_mix_empty
import com.metrolist.shared.generated.resources.listen_together_mix_reason_both
import com.metrolist.shared.generated.resources.listen_together_mix_reason_partner
import com.metrolist.shared.generated.resources.listen_together_mix_reason_yours
import com.metrolist.shared.generated.resources.listen_together_mix_title
import com.metrolist.shared.generated.resources.refresh
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private const val MIX_SUGGESTION_LIMIT = 8

private enum class AuDuoMixReason { PARTNER, YOURS, BOTH }

private data class AuDuoMixSuggestion(
    val song: SongItem,
    val reason: AuDuoMixReason,
)

private fun artistKeys(raw: String): Set<String> =
    raw
        .split(",")
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()

private fun SongItem.artistKeys(): Set<String> =
    artists
        .map { it.name.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()

/** Lagu terkait dari API radio yang sudah ada di basis; gagal jaringan cukup jadi daftar kosong. */
private suspend fun relatedSongs(seedId: String): List<SongItem> =
    try {
        GlobalYouTubeRepository.instance.startRadio(seedId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

/**
 * Mix Berdua: saran lagu dari gabungan selera dua orang di room AuDuo.
 * Benihnya lagu partner (antrean/lagu sekarang yang suggestedBy-nya bukan
 * kita) dan lagu yang paling sering kita dengar dari riwayat lokal.
 * Keduanya diperluas lewat API related/radio yang sudah ada, lalu
 * diseling-seling supaya tidak berat sebelah. Lagu yang sudah di antrean
 * atau sedang diputar tidak disarankan lagi.
 */
@Composable
fun AuDuoMixSection(
    manager: ListenTogetherManager,
    roomState: RoomState,
    database: MusicDatabase?,
    modifier: Modifier = Modifier,
) {
    val username by manager.username.collectAsState()
    val historyFlow =
        remember(database) {
            database?.mostPlayedHistorySongs(limit = 30) ?: flowOf<List<SongItem>>(emptyList())
        }
    val history by historyFlow.collectAsState(initial = emptyList())

    val partnerTracks =
        remember(roomState.queue, roomState.currentTrack, username) {
            (listOfNotNull(roomState.currentTrack) + roomState.queue).filter { track ->
                val suggestedBy = track.suggestedBy?.trim()
                !suggestedBy.isNullOrEmpty() && !suggestedBy.equals(username.trim(), ignoreCase = true)
            }
        }
    // Benih partner: tambahan terbarunya di antrean, kalau tidak ada lagu sekarang.
    val partnerSeed =
        remember(partnerTracks, roomState.queue) {
            roomState.queue.lastOrNull { track -> partnerTracks.any { it.id == track.id } }
                ?: partnerTracks.firstOrNull()
        }
    val ownSeed = history.firstOrNull()
    val partnerArtists = remember(partnerTracks) { partnerTracks.flatMap { artistKeys(it.artist) }.toSet() }
    val ownArtists = remember(history) { history.flatMap { it.artistKeys() }.toSet() }
    val queueIds = remember(roomState.queue) { roomState.queue.map { it.id }.toSet() }

    var suggestions by remember(roomState.roomCode) { mutableStateOf<List<AuDuoMixSuggestion>>(emptyList()) }
    var loading by remember(roomState.roomCode) { mutableStateOf(false) }
    var refreshTick by remember(roomState.roomCode) { mutableIntStateOf(0) }
    var addedIds by remember(roomState.roomCode) { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(roomState.roomCode, partnerSeed?.id, ownSeed?.id, refreshTick) {
        loading = true
        try {
            // Jeda singkat biar tambahan antrean beruntun tidak memicu
            // permintaan related berkali-kali.
            delay(400)
            val excluded =
                buildSet {
                    addAll(queueIds)
                    roomState.currentTrack?.let { add(it.id) }
                    partnerSeed?.let { add(it.id) }
                    ownSeed?.let { add(it.id) }
                }
            val partnerRelated =
                partnerSeed
                    ?.let { relatedSongs(it.id) }
                    .orEmpty()
                    .map { song ->
                        AuDuoMixSuggestion(
                            song = song,
                            reason =
                                if (song.artistKeys().any { it in ownArtists }) {
                                    AuDuoMixReason.BOTH
                                } else {
                                    AuDuoMixReason.PARTNER
                                },
                        )
                    }
            val ownTop =
                history.map { song ->
                    AuDuoMixSuggestion(
                        song = song,
                        reason =
                            if (song.artistKeys().any { it in partnerArtists }) {
                                AuDuoMixReason.BOTH
                            } else {
                                AuDuoMixReason.YOURS
                            },
                    )
                }
            val ownRelated =
                ownSeed
                    ?.takeIf { it.id != partnerSeed?.id }
                    ?.let { relatedSongs(it.id) }
                    .orEmpty()
                    .map { song ->
                        AuDuoMixSuggestion(
                            song = song,
                            reason =
                                if (song.artistKeys().any { it in partnerArtists }) {
                                    AuDuoMixReason.BOTH
                                } else {
                                    AuDuoMixReason.YOURS
                                },
                        )
                    }
            // Seling-seling tiga sumber: related partner, teratas kita,
            // related kita. Yang ketemu artisnya di kedua selera naik
            // labelnya jadi selera berdua.
            val sources = listOf(partnerRelated, ownTop, ownRelated)
            val seen = excluded.toMutableSet()
            val mixed = mutableListOf<AuDuoMixSuggestion>()
            var index = 0
            while (mixed.size < MIX_SUGGESTION_LIMIT && sources.any { index < it.size }) {
                for (source in sources) {
                    val candidate = source.getOrNull(index) ?: continue
                    if (seen.add(candidate.song.id)) {
                        mixed += candidate
                        if (mixed.size >= MIX_SUGGESTION_LIMIT) break
                    }
                }
                index++
            }
            suggestions = mixed
        } finally {
            loading = false
        }
    }

    val displayed =
        suggestions.filter { suggestion ->
            suggestion.song.id !in queueIds &&
                suggestion.song.id != roomState.currentTrack?.id &&
                suggestion.song.id !in addedIds
        }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(Res.string.listen_together_mix_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            IconButton(onClick = { refreshTick++ }, enabled = !loading) {
                Icon(
                    imageVector = MetrolistIcons.Filled.Refresh,
                    contentDescription = stringResource(Res.string.refresh),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            text = stringResource(Res.string.listen_together_mix_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                when {
                    loading && displayed.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LoadingIndicator()
                        }
                    }

                    displayed.isEmpty() -> {
                        Text(
                            text = stringResource(Res.string.listen_together_mix_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }

                    else -> {
                        displayed.forEach { suggestion ->
                            key("mix-${suggestion.song.id}") {
                                MixSuggestionRow(
                                    suggestion = suggestion,
                                    onAdd = {
                                        if (manager.addTrackToRoomQueue(suggestion.song)) {
                                            addedIds = addedIds + suggestion.song.id
                                        }
                                    },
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
private fun MixSuggestionRow(
    suggestion: AuDuoMixSuggestion,
    onAdd: () -> Unit,
) {
    val song = suggestion.song
    val reasonText =
        stringResource(
            when (suggestion.reason) {
                AuDuoMixReason.PARTNER -> Res.string.listen_together_mix_reason_partner
                AuDuoMixReason.YOURS -> Res.string.listen_together_mix_reason_yours
                AuDuoMixReason.BOTH -> Res.string.listen_together_mix_reason_both
            },
        )
    val artists = song.artists.joinToString(", ") { it.name }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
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
            if (!song.thumbnail.isNullOrBlank()) {
                AsyncImage(
                    url = song.thumbnail,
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
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (artists.isBlank()) reasonText else artists + " - " + reasonText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onAdd) {
            Icon(
                imageVector = MetrolistIcons.Default.Add,
                contentDescription = stringResource(Res.string.add_to_queue),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun TrackInfo.toSongItemForPlaylist(): SongItem =
    SongItem(
        id = id,
        title = title,
        thumbnail = thumbnail,
        artists =
            artist
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { ArtistTiny(id = null, name = it) },
        album = album?.takeIf { it.isNotBlank() }?.let { AlbumTiny(id = null, name = it) },
        duration = (duration / 1_000L).takeIf { it > 0 },
    )

/**
 * Menyimpan lagu room ke playlist kolaborasi lokal. Hanya menambah yang
 * belum ada, tidak pernah menghapus, jadi playlist-nya permanen walau
 * lagu sudah keluar dari antrean. Nama pilihan user dipertahankan.
 * Mengembalikan jumlah lagu dan nama playlist yang berlaku.
 */
private suspend fun syncCollabPlaylist(
    database: MusicDatabase,
    playlistId: String,
    name: String,
    description: String,
    tracks: List<TrackInfo>,
): Pair<Int, String> =
    database.withDatabaseTransaction {
        val dao = database.dao()
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        val existing = dao.findPlaylistEntity(playlistId)
        val entity =
            PlaylistEntity(
                id = playlistId,
                name = existing?.name ?: name,
                browseId = null,
                createdAt = existing?.createdAt ?: now,
                lastUpdateTime = now,
                isEditable = true,
                bookmarkedAt = existing?.bookmarkedAt ?: now,
                thumbnailUrl =
                    tracks.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
                        ?: existing?.thumbnailUrl,
                isLocal = true,
                description = description,
                customThumbnailUrl = existing?.customThumbnailUrl,
            )
        dao.upsert(entity)
        tracks.forEach { track ->
            if (dao.checkInPlaylist(playlistId, track.id) == 0) {
                dao.upsertHistorySong(track.toSongItemForPlaylist())
                dao.insert(
                    PlaylistSongMap(
                        playlistId = playlistId,
                        songId = track.id,
                        position = dao.nextPlaylistPosition(playlistId),
                    ),
                )
            }
        }
        dao.localPlaylistSongCount(playlistId) to entity.name
    }

/**
 * Playlist kolaborasi permanen buat room AuDuo ini. Sekali disimpan,
 * antrean bareng dan lagu sekarang masuk ke playlist lokal bernama
 * Kolaborasi <nama room/kode>, dan lagu yang ditambah member sesudahnya
 * ikut masuk selama room-nya sama, termasuk kalau gabung lagi ke kode
 * room yang sama nanti. Antrean duo sendiri tidak diubah sama sekali.
 */
@Composable
fun AuDuoCollabPlaylistSection(
    roomState: RoomState,
    database: MusicDatabase?,
    modifier: Modifier = Modifier,
) {
    if (database == null) return
    val tracks =
        remember(roomState.queue, roomState.currentTrack) {
            (listOfNotNull(roomState.currentTrack) + roomState.queue).distinctBy { it.id }
        }
    val playlistId =
        remember(roomState.roomCode) {
            val suffix =
                roomState.roomCode
                    .uppercase()
                    .filter { it.isLetterOrDigit() }
                    .ifEmpty { "ROOM" }
            "LP_AUDUO_COLLAB_$suffix"
        }
    val roomLabel = roomState.queueTitle?.trim()?.takeIf { it.isNotEmpty() } ?: roomState.roomCode
    val playlistName = stringResource(Res.string.listen_together_collab_name, roomLabel)
    val playlistDescription = stringResource(Res.string.listen_together_collab_desc)

    var saved by remember(roomState.roomCode) { mutableStateOf(false) }
    var savedName by remember(roomState.roomCode) { mutableStateOf<String?>(null) }
    var songCount by remember(roomState.roomCode) { mutableIntStateOf(0) }
    var saving by remember(roomState.roomCode) { mutableStateOf(false) }
    var failed by remember(roomState.roomCode) { mutableStateOf(false) }

    // Playlist room ini mungkin sudah pernah disimpan di sesi sebelumnya.
    LaunchedEffect(database, playlistId) {
        try {
            val dao = database.dao()
            dao.findPlaylistEntity(playlistId)?.let { existing ->
                savedName = existing.name
                songCount = dao.localPlaylistSongCount(playlistId)
                saved = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Belum ketahuan tersimpan atau tidak; tombol simpan tetap tampil.
        }
    }

    // Selama room sama, tiap lagu baru di antrean/lagu sekarang ikut masuk.
    val trackIdsKey = tracks.joinToString(",") { it.id }
    LaunchedEffect(saved, playlistId, trackIdsKey) {
        if (!saved || tracks.isEmpty()) return@LaunchedEffect
        saving = true
        try {
            val (count, name) =
                syncCollabPlaylist(
                    database = database,
                    playlistId = playlistId,
                    name = playlistName,
                    description = playlistDescription,
                    tracks = tracks,
                )
            songCount = count
            savedName = name
            failed = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Jangan tampilkan status tersimpan kalau tulisnya gagal;
            // tombol simpan muncul lagi buat coba ulang.
            failed = true
            saved = false
        } finally {
            saving = false
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Filled.LibraryMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.listen_together_collab_save),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = playlistDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (saved) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text =
                            stringResource(
                                Res.string.listen_together_collab_saved,
                                savedName ?: playlistName,
                                songCount,
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Button(
                    onClick = {
                        failed = false
                        saved = true
                    },
                    enabled = tracks.isNotEmpty() && !saving,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(Res.string.listen_together_collab_save),
                        modifier = Modifier.padding(start = 4.dp),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (failed) {
                Text(
                    text = stringResource(Res.string.listen_together_collab_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
