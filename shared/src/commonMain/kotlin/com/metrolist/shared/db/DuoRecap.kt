package com.metrolist.shared.db

import com.metrolist.shared.db.entities.DuoPlay
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listen_together_duo_playlist_desc
import com.metrolist.shared.generated.resources.listen_together_duo_playlist_name
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock

/** One Duo track as observed by [com.metrolist.shared.listentogether.DuoPlayTracker]. */
data class DuoPlayRecord(
    val songId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val thumbnailUrl: String?,
    val durationMs: Long,
    val playTimeMs: Long,
    val playedAtMs: Long,
    val roomCode: String,
    val partners: List<String>,
)

/** Aggregated Duo listening for a period, or null when there is not enough data yet. */
data class DuoRecapSnapshot(
    val playCount: Int,
    val playTimeMs: Long,
    val topSongTitle: String,
    val topSongArtists: String,
    val topSongPlayCount: Int,
    val topArtist: String,
    val topArtistPlayCount: Int,
    val topRoomCode: String,
    val topRoomPlayCount: Int,
    val topRoomPartners: List<String>,
    val partnerCount: Int,
)

/**
 * Minimum Duo plays in the period before Recap Duo shows at all, mirroring
 * the personal Recap card's minimum-data gating (10 plays there). Duo
 * sessions are rarer than solo listening, so the bar is lower.
 */
const val MIN_DUO_RECAP_PLAYS = 5

suspend fun MusicDatabase.recordDuoPlay(record: DuoPlayRecord) {
    addToDuoPlaylist(record)
    dao().insertDuoPlay(
        DuoPlay(
            songId = record.songId,
            title = record.title,
            artists = record.artists,
            album = record.album,
            thumbnailUrl = record.thumbnailUrl,
            durationMs = record.durationMs.takeIf { it > 0 },
            playTimeMs = record.playTimeMs,
            playedAtMs = record.playedAtMs,
            roomCode = record.roomCode,
            partners = record.partners.joinToString(", "),
        ),
    )
}

private fun String.splitNames(): List<String> = split(",").map(String::trim).filter(String::isNotBlank)

suspend fun MusicDatabase.duoRecapSnapshot(
    sinceMs: Long,
    untilMs: Long,
): DuoRecapSnapshot? {
    val plays = dao().duoPlaysBetween(sinceMs, untilMs)
    if (plays.size < MIN_DUO_RECAP_PLAYS) return null
    val topSong =
        plays
            .groupBy { it.songId }
            .values
            .sortedWith(compareByDescending<List<DuoPlay>> { it.size }.thenByDescending { group -> group.sumOf { it.playTimeMs } })
            .firstOrNull()
            ?: return null
    val topArtist =
        plays
            .flatMap { it.artists.splitNames() }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?: return null
    val topRoom =
        plays
            .groupBy { it.roomCode }
            .maxByOrNull { (_, group) -> group.size }
            ?.value
            ?: return null
    return DuoRecapSnapshot(
        playCount = plays.size,
        playTimeMs = plays.sumOf { it.playTimeMs },
        topSongTitle = topSong.first().title,
        topSongArtists = topSong.first().artists,
        topSongPlayCount = topSong.size,
        topArtist = topArtist.key,
        topArtistPlayCount = topArtist.value,
        topRoomCode = topRoom.first().roomCode,
        topRoomPlayCount = topRoom.size,
        topRoomPartners = topRoom.flatMap { it.partners.splitNames() }.distinct(),
        partnerCount = plays.flatMap { it.partners.splitNames() }.distinct().size,
    )
}

/**
 * Playlist Duo otomatis: every track heard together in an AuDuo room is
 * appended to one local playlist the user can open and play again from the
 * library like any other local playlist. A track heard again moves to the
 * end instead of duplicating, so the playlist stays a clean history of
 * Duo listening, oldest first.
 */
suspend fun MusicDatabase.addToDuoPlaylist(record: DuoPlayRecord) {
    val name = getString(Res.string.listen_together_duo_playlist_name)
    val description = getString(Res.string.listen_together_duo_playlist_desc)
    val song =
        SongItem(
            id = record.songId,
            title = record.title,
            thumbnail = record.thumbnailUrl,
            artists =
                record.artists
                    .split(",")
                    .map(String::trim)
                    .filter(String::isNotBlank)
                    .ifEmpty { listOf(record.artists) }
                    .map { ArtistTiny(id = null, name = it) },
            album = record.album?.let { AlbumTiny(id = null, name = it) },
            duration = (record.durationMs / 1_000L).takeIf { it > 0 },
        )
    withDatabaseTransaction {
        val dao = dao()
        val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        val existing = dao.findPlaylistEntity(PlaylistEntity.DUO_PLAYLIST_ID)
        val entity =
            PlaylistEntity(
                id = PlaylistEntity.DUO_PLAYLIST_ID,
                // Nama pilihan user dipertahankan; nama bawaan hanya untuk playlist baru.
                name = existing?.name ?: name,
                browseId = null,
                createdAt = existing?.createdAt ?: now,
                lastUpdateTime = now,
                isEditable = true,
                bookmarkedAt = existing?.bookmarkedAt ?: now,
                thumbnailUrl = record.thumbnailUrl ?: existing?.thumbnailUrl,
                isLocal = true,
                description = description,
                customThumbnailUrl = existing?.customThumbnailUrl,
            )
        dao.upsert(entity)
        dao.upsertHistorySong(song)
        dao.playlistSongMaps(record.songId)
            .filter { it.playlistId == PlaylistEntity.DUO_PLAYLIST_ID }
            .forEach { dao.delete(it) }
        dao.insert(
            PlaylistSongMap(
                playlistId = PlaylistEntity.DUO_PLAYLIST_ID,
                songId = record.songId,
                position = dao.nextPlaylistPosition(PlaylistEntity.DUO_PLAYLIST_ID),
            ),
        )
    }
}
