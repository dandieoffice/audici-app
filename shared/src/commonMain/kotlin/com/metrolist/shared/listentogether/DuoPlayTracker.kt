package com.metrolist.shared.listentogether

import com.metrolist.shared.db.DuoPlayRecord
import com.metrolist.shared.listentogether.network.RoomState

/** Minimum listened time before a Duo track counts toward Recap Duo. Short skips do not count. */
const val MIN_DUO_PLAY_MS = 30_000L

/**
 * Turns room-state observations into finished Duo plays. The manager feeds it
 * every [RoomState] it sees; listening time only accumulates while the room
 * is playing, so pauses and time between sparse guest updates are not
 * counted. A track is reported once, when it ends, the room is left, or
 * another track or room takes over. Only tracks heard with at least one
 * partner present count: a host alone in the room is solo listening, not
 * Duo, and partners who join mid-track are remembered for that track.
 */
class DuoPlayTracker {
    private var currentTrackId: String? = null
    private var currentRoomCode: String? = null
    private var currentTitle: String = ""
    private var currentArtists: String = ""
    private var currentAlbum: String? = null
    private var currentThumbnailUrl: String? = null
    private var currentDurationMs: Long = 0L
    private var currentPartners: List<String> = emptyList()
    private var startedAtMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var lastSeenMs: Long? = null

    fun onRoomState(
        state: RoomState?,
        nowMs: Long,
        ownUsername: String,
    ): DuoPlayRecord? {
        val track = state?.currentTrack
        if (state == null || track == null || track.id != currentTrackId || state.roomCode != currentRoomCode) {
            val finished = finish()
            if (state != null && track != null) {
                currentTrackId = track.id
                currentRoomCode = state.roomCode
                currentTitle = track.title
                currentArtists = track.artist
                currentAlbum = track.album
                currentThumbnailUrl = track.thumbnail
                currentDurationMs = track.duration
                currentPartners = partnerNames(state, ownUsername)
                startedAtMs = nowMs
                accumulatedMs = 0L
                lastSeenMs = nowMs.takeIf { state.isPlaying }
            }
            return finished
        }
        currentPartners = (currentPartners + partnerNames(state, ownUsername)).distinct()
        if (state.isPlaying) {
            lastSeenMs?.let { accumulatedMs += (nowMs - it).coerceAtLeast(0L) }
            lastSeenMs = nowMs
        } else {
            lastSeenMs = null
        }
        return null
    }

    private fun partnerNames(
        state: RoomState,
        ownUsername: String,
    ): List<String> =
        state.users
            .map { it.username.trim() }
            .filter { it.isNotBlank() && it != ownUsername.trim() }
            .distinct()

    private fun finish(): DuoPlayRecord? {
        val trackId = currentTrackId ?: return null
        val playTimeMs =
            if (currentDurationMs > 0) minOf(accumulatedMs, currentDurationMs) else accumulatedMs
        val record =
            if (accumulatedMs >= MIN_DUO_PLAY_MS && currentPartners.isNotEmpty()) {
                DuoPlayRecord(
                    songId = trackId,
                    title = currentTitle,
                    artists = currentArtists,
                    album = currentAlbum,
                    thumbnailUrl = currentThumbnailUrl,
                    durationMs = currentDurationMs,
                    playTimeMs = playTimeMs,
                    playedAtMs = startedAtMs,
                    roomCode = requireNotNull(currentRoomCode),
                    partners = currentPartners,
                )
            } else {
                null
            }
        currentTrackId = null
        currentRoomCode = null
        currentTitle = ""
        currentArtists = ""
        currentAlbum = null
        currentThumbnailUrl = null
        currentDurationMs = 0L
        currentPartners = emptyList()
        startedAtMs = 0L
        accumulatedMs = 0L
        lastSeenMs = null
        return record
    }
}

@kotlinx.serialization.Serializable
data class DuoSessionTrack(
    val title: String,
    val artist: String,
    val suggestedBy: String? = null,
    val thumbnailUrl: String? = null,
    val durationMs: Long = 0L,
)

@kotlinx.serialization.Serializable
data class DuoSessionRecap(
    val roomCode: String,
    val partners: List<String>,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val totalDurationMs: Long,
    val tracks: List<DuoSessionTrack>,
    val suggestionsByPerson: Map<String, List<String>> = emptyMap(),
) {
    val totalSongs: Int get() = tracks.size

    /** Durasi lagu beneran dari daftar lagu, jaga-jaga total sesi tercatat 0. */
    val trackDurationMs: Long get() = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    val effectiveDurationMs: Long get() = maxOf(totalDurationMs, trackDurationMs)

    private val artistCounts: Map<String, Int>
        get() =
            tracks
                .flatMap { it.artist.split(",").map(String::trim).filter(String::isNotBlank) }
                .groupingBy { it }
                .eachCount()
    val topArtist: String? get() = artistCounts.maxByOrNull { it.value }?.key
    val topArtistCount: Int get() = artistCounts.maxByOrNull { it.value }?.value ?: 0

    /** Lima artis teratas sesi, tiap artis dengan jumlah lagunya. */
    val topArtists: List<Pair<String, Int>>
        get() = artistCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }
}

/**
 * Records one AuDuo session locally while it happens: every song that
 * actually played with a partner present, how long the room played
 * together. Finishing (leaving the room) yields
 * the recap shown right away and kept for the duo menu.
 */
class DuoSessionRecorder {
    private var roomCode: String? = null
    private var startedAtMs: Long = 0L
    private var partners = linkedSetOf<String>()
    private var tracks = mutableListOf<DuoSessionTrack>()
    private var lastTrackId: String? = null
    private var totalDurationMs: Long = 0L
    private var lastSeenMs: Long? = null
    private var wasPlayingWithPartner = false

    fun onRoomState(
        state: RoomState?,
        nowMs: Long,
        ownUsername: String,
    ): DuoSessionRecap? {
        if (state == null) return finish(nowMs)
        if (roomCode != null && roomCode != state.roomCode) {
            val finished = finish(nowMs)
            record(state, nowMs, ownUsername)
            return finished
        }
        record(state, nowMs, ownUsername)
        return null
    }

    private fun record(
        state: RoomState,
        nowMs: Long,
        ownUsername: String,
    ) {
        val partnerNames =
            state.users
                .map { it.username.trim() }
                .filter { it.isNotBlank() && it != ownUsername.trim() }
                .distinct()
        if (roomCode == null) {
            if (partnerNames.isEmpty()) return
            roomCode = state.roomCode
            startedAtMs = nowMs
        }
        partners += partnerNames
        if (wasPlayingWithPartner) {
            lastSeenMs?.let { totalDurationMs += (nowMs - it).coerceIn(0L, MAX_GAP_MS) }
        }
        lastSeenMs = nowMs
        wasPlayingWithPartner = state.isPlaying && partnerNames.isNotEmpty()

        val hostName =
            state.users.firstOrNull { it.isHost }?.username?.trim()?.takeIf { it.isNotBlank() }
                ?: ownUsername
        val current = state.currentTrack
        if (current != null && partnerNames.isNotEmpty() && current.id != lastTrackId) {
            lastTrackId = current.id
            tracks +=
                DuoSessionTrack(
                    title = current.title,
                    artist = current.artist,
                    suggestedBy = current.suggestedBy?.trim()?.takeIf { it.isNotBlank() } ?: hostName,
                    thumbnailUrl = current.thumbnail,
                    durationMs = current.duration.coerceAtLeast(0L),
                )
        }
    }

    private fun finish(nowMs: Long): DuoSessionRecap? {
        val code = roomCode ?: return null
        val recap =
            if (tracks.isNotEmpty() && partners.isNotEmpty()) {
                DuoSessionRecap(
                    roomCode = code,
                    partners = partners.toList(),
                    startedAtMs = startedAtMs,
                    endedAtMs = nowMs,
                    // Total durasi dari durasi lagu beneran bila catatan
                    // waktu main bersama kosong (update room jarang).
                    totalDurationMs = maxOf(totalDurationMs, tracks.sumOf { it.durationMs }),
                    tracks = tracks.toList(),
                )
            } else {
                null
            }
        roomCode = null
        startedAtMs = 0L
        partners = linkedSetOf()
        tracks = mutableListOf()
        lastTrackId = null
        totalDurationMs = 0L
        lastSeenMs = null
        wasPlayingWithPartner = false
        return recap
    }

    private companion object {
        const val MAX_GAP_MS = 15 * 60_000L
    }
}
