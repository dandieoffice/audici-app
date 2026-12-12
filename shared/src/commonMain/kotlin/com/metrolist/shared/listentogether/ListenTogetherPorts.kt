package com.metrolist.shared.listentogether

import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource

enum class PlaybackReadiness {
    IDLE,
    BUFFERING,
    READY,
    FAILED,
}

interface ListenTogetherPlayback {
    val connected: StateFlow<Boolean>
    val currentSong: StateFlow<SongItem?>
    val playing: StateFlow<Boolean>
    val positionMs: StateFlow<Long>
    val durationMs: StateFlow<Long>
    val volume: StateFlow<Float>
    val queue: StateFlow<List<SongItem>>
    val readiness: StateFlow<PlaybackReadiness>

    fun currentPositionMs(): Long = positionMs.value

    fun currentQueueTitle(): String?

    fun currentQueueIndex(): Int?

    fun currentQueueSnapshot(): MusicQueueSnapshot =
        MusicQueueSnapshot(
            displayedItems = queue.value,
            currentIndex =
                currentQueueIndex() ?: -1,
        )

    fun playbackSpeed(): Float

    fun playbackInstanceId(): Long? = null

    /** Returns the track selected after filtering. Readiness is reported separately. */
    suspend fun playQueueFromRemote(
        songs: List<SongItem>,
        startIndex: Int = 0,
        title: String? = null,
    ): String?

    fun setQueueTitleFromRemote(title: String?)

    suspend fun replaceUpcomingQueueFromRemote(songs: List<SongItem>)

    suspend fun addToQueueFromRemote(song: SongItem)

    suspend fun skipToNextFromRemote()

    suspend fun skipToPreviousFromRemote()

    suspend fun setPlayingFromRemote(playing: Boolean)

    suspend fun seekToFromRemote(positionMs: Long)

    suspend fun setPlaybackSpeedFromRemote(speed: Float)

    suspend fun setVolumeFromRemote(volume: Float)
}

fun interface ListenTogetherTrackResolver {
    suspend fun resolve(track: TrackInfo): SongItem?
}

fun interface ListenTogetherLogger {
    fun log(
        level: ListenTogetherLogLevel,
        message: String,
    )
}

fun interface ListenTogetherPresentationText {
    fun text(key: ListenTogetherText): String
}

enum class ListenTogetherText {
    CONNECTION_FAILED,
    ROOM_CREATED,
    JOINED_ROOM,
    JOIN_REJECTED,
    KICKED,
    SERVER_ERROR,
    BLOCKED_BY_HOST,
    BUFFER_WAIT,
    HOST_CHANGED,
    USER_JOINED,
    USER_LEFT,
    RECONNECTED,
    SUGGESTION_RECEIVED,
    SUGGESTION_SUBMITTED,
    SUGGESTION_APPROVED,
    SUGGESTION_REJECTED,
    QUEUE_TOO_LARGE,
    TRACK_LOAD_FAILED,
    BECAME_HOST,
    VOICE_MIC_PERMISSION_DENIED,
    FALLBACK_RELAY,
    FALLBACK_RELAY_NEW_ROOM,
    VOICE_MIC_NOT_FOUND,
    VOICE_MIC_UNAVAILABLE,
    CHAT_SEND_FAILED,
    SERVER_REJECTED,
    ROOM_NOT_FOUND,
    ROOM_FULL,
    SESSION_GONE,
}

enum class ListenTogetherLogLevel { INFO, WARNING, ERROR, DEBUG }

data class ListenTogetherLogEntry(
    val timestamp: String,
    val level: ListenTogetherLogLevel,
    val message: String,
)

@Serializable
enum class ListenTogetherConnectionState { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, ERROR }

@Serializable
enum class ListenTogetherRoomRole { HOST, CO_HOST, GUEST, NONE }

/** Host dan co-host: hak kelola antrean serta acc member/saran sama. */
internal val ListenTogetherRoomRole.canManageRoom: Boolean
    get() = this == ListenTogetherRoomRole.HOST || this == ListenTogetherRoomRole.CO_HOST

/**
 * Pengikut sinkronisasi room: tamu dan co-host sama-sama menerapkan state
 * dari host. Bedanya co-host tidak dikunci playback-nya dan boleh mengelola
 * antrean, jadi perubahan lokalnya diterbitkan balik ke room.
 */
internal val ListenTogetherRoomRole.isRoomFollower: Boolean
    get() = this == ListenTogetherRoomRole.GUEST || this == ListenTogetherRoomRole.CO_HOST

@Serializable
data class ListenTogetherServerMetadata(
    val name: String,
    val operator: String,
)

data class ListenTogetherServer(
    val name: String?,
    val url: String,
    val location: StringResource,
    val operator: String?,
    val isCustom: Boolean = false,
)

data class ListenTogetherJoinRequest(
    val userId: String,
    val username: String,
)

enum class ListenTogetherChatStatus { SENDING, SENT, FAILED }

data class ListenTogetherChatMessage(
    val messageId: String,
    val fromUserId: String,
    val fromUsername: String,
    val text: String,
    val sentAtMs: Long,
    // SENDING until the relay echoes the message back; only then is it SENT.
    val status: ListenTogetherChatStatus = ListenTogetherChatStatus.SENT,
    val replyToId: String? = null,
    val replyToUsername: String? = null,
    val replyToText: String? = null,
    val edited: Boolean = false,
    // Usernames mentioned with @name in [text], matched against room members.
    val mentions: List<String> = emptyList(),
    // Relay-generated system notice; reply/edit/delete never apply to it.
    val system: Boolean = false,
    val systemKind: String? = null,
)

/**
 * One floating room reaction as shown by the UI. [kind] is one of
 * [com.metrolist.shared.listentogether.network.RoomReactions]. A reaction
 * the user just sent starts unconfirmed and only becomes [confirmed] when
 * the relay echoes it back, mirroring room chat delivery.
 */
data class AuDuoReaction(
    val reactionId: String,
    val fromUserId: String,
    val fromUsername: String,
    val kind: String,
    val sentAtMs: Long,
    val confirmed: Boolean = true,
)

/**
 * A remembered AuDuo partner: display name plus the last room code shared
 * with them, so one tap can rejoin that room or create a room to invite
 * them without typing a code again.
 */
data class AuDuoPartner(
    val username: String,
    val roomCode: String,
)

data class ListenTogetherSuggestion(
    val id: String,
    val fromUserId: String,
    val fromUsername: String,
    val trackInfo: TrackInfo,
)

data class PendingListenTogetherQueue(
    val title: String,
    val songs: List<SongItem>,
)

sealed interface ListenTogetherEvent {
    data class SuggestionAutoApproved(
        val suggestion: ListenTogetherSuggestion,
    ) : ListenTogetherEvent

    data class Notice(
        val key: ListenTogetherText,
    ) : ListenTogetherEvent

    data class Failure(
        val key: ListenTogetherText,
        val reason: String? = null,
    ) : ListenTogetherEvent

    data class Reconnecting(
        val attempt: Int,
        val maxAttempts: Int,
    ) : ListenTogetherEvent

    /**
     * One incoming WebRTC signaling message. The voice engine consumes it;
     * [type] is one of voice_offer, voice_answer or voice_ice.
     */
    data class VoiceSignalReceived(
        val type: String,
        val fromUserId: String,
        val data: String,
    ) : ListenTogetherEvent

    /** The mic was requested but this build ships no voice call engine. */
    data object VoiceUnavailable : ListenTogetherEvent
}
