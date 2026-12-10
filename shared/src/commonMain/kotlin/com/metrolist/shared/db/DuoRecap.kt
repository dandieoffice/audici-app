package com.metrolist.shared.db

import com.metrolist.shared.db.entities.DuoPlay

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
