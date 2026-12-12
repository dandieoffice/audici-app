package com.metrolist.shared.listentogether

import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.db.DuoPlayRecord
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listen_together_location_custom
import com.metrolist.shared.generated.resources.listen_together_location_official
import com.metrolist.shared.listentogether.network.ApproveJoinPayload
import com.metrolist.shared.listentogether.network.ApproveSuggestionPayload
import com.metrolist.shared.listentogether.network.BufferCompletePayload
import com.metrolist.shared.listentogether.network.BufferReadyPayload
import com.metrolist.shared.listentogether.network.BufferWaitPayload
import com.metrolist.shared.listentogether.network.ChatMessagePayload
import com.metrolist.shared.listentogether.network.ClientCapabilities
import com.metrolist.shared.listentogether.network.CreateRoomPayload
import com.metrolist.shared.listentogether.network.ErrorPayload
import com.metrolist.shared.listentogether.network.HostChangedPayload
import com.metrolist.shared.listentogether.network.JoinApprovedPayload
import com.metrolist.shared.listentogether.network.JoinRejectedPayload
import com.metrolist.shared.listentogether.network.JoinRequestPayload
import com.metrolist.shared.listentogether.network.JoinRoomPayload
import com.metrolist.shared.listentogether.network.KickUserPayload
import com.metrolist.shared.listentogether.network.KickedPayload
import com.metrolist.shared.listentogether.network.ListenTogetherMessageCodec
import com.metrolist.shared.listentogether.network.MAX_CHAT_TEXT_LENGTH
import com.metrolist.shared.listentogether.network.MAX_VOICE_SIGNAL_BYTES
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.PingPayload
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.PlaybackActions
import com.metrolist.shared.listentogether.network.PongPayload
import com.metrolist.shared.listentogether.network.ProtocolFeatures
import com.metrolist.shared.listentogether.network.PublicRoomSummary
import com.metrolist.shared.listentogether.network.PublicRoomsPayload
import com.metrolist.shared.listentogether.network.ReconnectPayload
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.RejectJoinPayload
import com.metrolist.shared.listentogether.network.RejectSuggestionPayload
import com.metrolist.shared.listentogether.network.RejectionReasons
import com.metrolist.shared.listentogether.network.RoomCreatedPayload
import com.metrolist.shared.listentogether.network.RoomPrivacyPayload
import com.metrolist.shared.listentogether.network.RoomReactionPayload
import com.metrolist.shared.listentogether.network.RoomReactions
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.RoomVisibility
import com.metrolist.shared.listentogether.network.ServerCapabilities
import com.metrolist.shared.listentogether.network.SetCoHostPayload
import com.metrolist.shared.listentogether.network.ServerClock
import com.metrolist.shared.listentogether.network.ServerRestartingPayload
import com.metrolist.shared.listentogether.network.SuggestTrackPayload
import com.metrolist.shared.listentogether.network.TransferHostPayload
import com.metrolist.shared.listentogether.network.SuggestionApprovedPayload
import com.metrolist.shared.listentogether.network.SuggestionReceivedPayload
import com.metrolist.shared.listentogether.network.SuggestionRejectedPayload
import com.metrolist.shared.listentogether.network.SuggestionSubmittedPayload
import com.metrolist.shared.listentogether.network.SyncStatePayload
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.UserDisconnectedPayload
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.listentogether.network.UserJoinedPayload
import com.metrolist.shared.listentogether.network.UserLeftPayload
import com.metrolist.shared.listentogether.network.UserReconnectedPayload
import com.metrolist.shared.listentogether.network.VoiceSignalPayload
import com.metrolist.shared.listentogether.network.VoiceStatePayload
import com.metrolist.shared.listentogether.network.createListenTogetherMessageCodec
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.listentogether.network.roomStateHash
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.isRecommendationGeneratedQueueSource
import com.metrolist.shared.settings.ContentUndoHints
import com.metrolist.shared.settings.ContentUndoPage
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.ShareUrls
import com.metrolist.shared.utils.redactDiagnosticText
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.url
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.send
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import com.metrolist.shared.listentogether.toSongItem as trackInfoToSongItem

private fun defaultListenTogetherReconnectDelayMillis(attempt: Int): Long {
    // Cepat di awal (300 ms, 600 ms, 1,2 dtk, ...) supaya gangguan singkat
    // pulih nyaris seketika, lalu melambat sampai 30 dtk. Total 15 percobaan
    // sekitar 4 menit, sejalan masa tenggang relay 5 menit.
    val base = (300L shl minOf(attempt - 1, 7)).coerceAtMost(30_000L)
    return base + Random.nextLong((base / 5).coerceAtLeast(1L))
}

class ListenTogetherManager(
    private val callerScope: CoroutineScope,
    private val httpClientProvider: () -> HttpClient,
    private val playback: ListenTogetherPlayback,
    private val resolver: ListenTogetherTrackResolver,
    private val monotonicClockMs: () -> Long,
    private val wallClockMs: () -> Long,
    private val timestampFormatter: (Long) -> String,
    private val presentationText: ListenTogetherPresentationText = ListenTogetherPresentationText { it.name },
    private val logger: ListenTogetherLogger = ListenTogetherLogger { _, _ -> },
    private val sessionPersistenceEnabled: Boolean = true,
    private val reconnectDelayMillis: (attempt: Int) -> Long = ::defaultListenTogetherReconnectDelayMillis,
    private val roomRequestTimeoutMs: Long = ROOM_REQUEST_TIMEOUT_MS,
    private val codecDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val onDuoPlay: ((DuoPlayRecord) -> Unit)? = null,
) {
    constructor(
        callerScope: CoroutineScope,
        httpClient: HttpClient,
        playback: ListenTogetherPlayback,
        resolver: ListenTogetherTrackResolver,
        monotonicClockMs: () -> Long,
        wallClockMs: () -> Long,
        timestampFormatter: (Long) -> String,
        presentationText: ListenTogetherPresentationText = ListenTogetherPresentationText { it.name },
        logger: ListenTogetherLogger = ListenTogetherLogger { _, _ -> },
        sessionPersistenceEnabled: Boolean = true,
        reconnectDelayMillis: (attempt: Int) -> Long = ::defaultListenTogetherReconnectDelayMillis,
        roomRequestTimeoutMs: Long = ROOM_REQUEST_TIMEOUT_MS,
        codecDispatcher: CoroutineDispatcher = Dispatchers.Default,
        onDuoPlay: ((DuoPlayRecord) -> Unit)? = null,
    ) : this(
        callerScope = callerScope,
        httpClientProvider = { httpClient },
        playback = playback,
        resolver = resolver,
        monotonicClockMs = monotonicClockMs,
        wallClockMs = wallClockMs,
        timestampFormatter = timestampFormatter,
        presentationText = presentationText,
        logger = logger,
        sessionPersistenceEnabled = sessionPersistenceEnabled,
        reconnectDelayMillis = reconnectDelayMillis,
        roomRequestTimeoutMs = roomRequestTimeoutMs,
        codecDispatcher = codecDispatcher,
        onDuoPlay = onDuoPlay,
    )

    private companion object {
        const val DEFAULT_SERVER_URL = "wss://api.mysika.my.id/audici/relay"

        // Relay cadangan (Koyeb) untuk server bawaan Audici. Room tidak berpindah
        // antar-relay: fallback hanya untuk sambungan baru, atau room baru sesudah
        // relay utama gagal dihubungi berkali-kali (lihat handleDisconnect).
        const val FALLBACK_SERVER_URL = "wss://mysika.my.id/audici/relay"
        const val MAX_RECONNECT_ATTEMPTS = 15
        // Sesi lama yang belum masuk room tidak boleh menghubungkan ulang
        // selamanya dan mengunci halaman AuDuo.
        const val SESSION_RECONNECT_DEADLINE_MS = 45_000L
        const val FALLBACK_AFTER_RECONNECT_ATTEMPTS = 5
        const val MAX_LOG_ENTRIES = 500
        const val OUTGOING_CAPACITY = 64
        const val INITIAL_PING_INTERVAL_MS = 2_000L
        const val STEADY_PING_INTERVAL_MS = 15_000L
        const val PONG_TIMEOUT_MS = 45_000L
        const val INITIAL_CLOCK_SAMPLE_COUNT = 5
        const val CAPABILITY_TIMEOUT_MS = 5_000L
        const val CLOSE_REASON_TIMEOUT_MS = 1_000L
        const val SEND_TIMEOUT_MS = 5_000L
        const val ROOM_REQUEST_TIMEOUT_MS = 5 * 60_000L
        const val PLAYER_OBSERVER_INTERVAL_MS = 800L
        const val MAX_CHAT_MESSAGES_KEPT = 100
        const val CHAT_CONFIRM_TIMEOUT_MS = 12_000L
        const val CHAT_MARKER_SEP = "\u0001"
        const val CHAT_REPLY_MARKER = "\u0001A1R\u0001"
        const val CHAT_EDIT_MARKER = "\u0001A1E\u0001"
        const val CHAT_DELETE_MARKER = "\u0001A1D\u0001"
        const val CHAT_PLAY_QUEUE_MARKER = "\u0001A1P\u0001"
        const val CHAT_MOVE_QUEUE_MARKER = "\u0001A1M\u0001"
        const val CHAT_REMOVE_QUEUE_MARKER = "\u0001A1X\u0001"
        const val CHAT_RECLAIM_HOST_MARKER = "\u0001A1H\u0001"
        // Host asli diberi waktu 5 menit buat masuk lagi. Selama itu tamu
        // stay menunggu, tidak langsung jadi host; lewat 5 menit host
        // belum balik, peran baru pindah ke tamu.
        const val HOST_RETURN_GRACE_MS = 5 * 60_000L
        const val MAX_REACTIONS_KEPT = 24
        const val REACTION_LIFETIME_MS = 3_200L
        const val REACTION_MIN_INTERVAL_MS = 250L

        // A cold resolve waits for a PO token and can exceed 10 s; a load failure still ends the wait early.
        const val READY_TIMEOUT_MS = 30_000L
        const val BARRIER_TIMEOUT_MS = 8_000L
        const val KARAOKE_SYNC_COMPENSATION_MS = 250L
        const val MAX_TRACKED_REQUESTS = 128
        const val MAX_DECIDED_SUGGESTIONS = 128
        const val MAX_FAILED_ROOM_TRACK_ATTEMPTS = 3
        const val FAILED_ROOM_TRACK_RETRY_DELAY_MS = 5_000L
        const val SYNC_RETRY_DELAY_MS = 1_100L
        val BACKGROUND_REQUEST_TYPES =
            setOf(
                MessageTypes.PLAYBACK_ACTION,
                MessageTypes.BUFFER_READY,
                MessageTypes.REQUEST_SYNC,
                MessageTypes.PING,
                // Relay lama yang belum kenal room publik menolak dua
                // permintaan ini; penolakannya dicatat saja, room dan
                // sambungan yang lagi jalan tidak boleh ikut putus.
                MessageTypes.LIST_PUBLIC_ROOMS,
                MessageTypes.SET_ROOM_PRIVACY,
                MessageTypes.SET_CO_HOST,
            )
        const val SESSION_SEPARATOR = "\n---\n"
        const val LIST_SEPARATOR = "\n"
    }

    private sealed interface PendingAction {
        data object Create : PendingAction

        data class Join(
            val roomCode: String,
        ) : PendingAction
    }

    private data class OutgoingMessage(
        val session: DefaultClientWebSocketSession,
        val bytes: ByteArray,
        val delivered: CompletableDeferred<Boolean> = CompletableDeferred(),
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is OutgoingMessage) return false

            if (session != other.session) return false
            if (!bytes.contentEquals(other.bytes)) return false
            if (delivered != other.delivered) return false

            return true
        }

        override fun hashCode(): Int {
            var result = session.hashCode()
            result = 31 * result + bytes.contentHashCode()
            result = 31 * result + delivered.hashCode()
            return result
        }
    }

    /** A sent ping and, when it reported a position, the guest timeline it described. */
    private data class OutstandingPing(
        val clientTime: Long,
        val position: Long? = null,
        val positionCapturedAt: Long = 0L,
        val playbackGeneration: Long = 0L,
    )

    private data class PendingBarrier(
        val trackId: String,
        val position: Long,
        val effectiveAtServerTime: Long?,
        val playing: Boolean,
        val generation: Long,
        val ready: Boolean = true,
    )

    private data class PendingSuggestion(
        val track: TrackInfo,
        var sentGeneration: Long = -1L,
    )

    private class QueueImportJob(
        val owner: PendingListenTogetherQueue,
        val job: Job,
    )

    private val managerJob = SupervisorJob(callerScope.coroutineContext[Job])
    private val scope = CoroutineScope(callerScope.coroutineContext + managerJob)
    private val duoPlayTracker = DuoPlayTracker()
    private val duoSessionRecorder = DuoSessionRecorder()
    private val codec = createListenTogetherMessageCodec()
    private val voiceEngine: AuDuoVoiceEngine? =
        createAuDuoVoiceEngine { type, targetUserId, data ->
            when (type) {
                MessageTypes.VOICE_OFFER -> sendVoiceOffer(targetUserId, data)
                MessageTypes.VOICE_ANSWER -> sendVoiceAnswer(targetUserId, data)
                MessageTypes.VOICE_ICE -> sendVoiceIce(targetUserId, data)
            }
        }

    /** True only when this build ships a voice call engine. */
    val voiceEngineAvailable: Boolean get() = voiceEngine != null
    private val serverClock = ServerClock(monotonicClockMs)
    private val revisionFilter = PlaybackRevisionFilter()
    private val outgoing = Channel<OutgoingMessage>(OUTGOING_CAPACITY)
    private val encodeMutex = Mutex()

    private val _connectionState = MutableStateFlow(ListenTogetherConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ListenTogetherConnectionState> = _connectionState.asStateFlow()
    private val _roomState = MutableStateFlow<RoomState?>(null)
    val roomState: StateFlow<RoomState?> = _roomState.asStateFlow()
    private val _role = MutableStateFlow(ListenTogetherRoomRole.NONE)
    val role: StateFlow<ListenTogetherRoomRole> = _role.asStateFlow()
    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()
    private val _username = MutableStateFlow(Settings.shared.listenTogetherUsername)
    val username: StateFlow<String> = _username.asStateFlow()
    private val _serverUrl =
        MutableStateFlow(
            Settings.shared.listenTogetherServerUrl.takeIf(::isAllowedListenTogetherServerUrl) ?: DEFAULT_SERVER_URL,
        )
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()
    private val _isInRoom = MutableStateFlow(false)
    val isInRoom: StateFlow<Boolean> = _isInRoom.asStateFlow()
    private val _roomRequestPending = MutableStateFlow(false)
    val roomRequestPending: StateFlow<Boolean> = _roomRequestPending.asStateFlow()
    private val _persistedRoomSession = MutableStateFlow(false)
    val persistedRoomSession: StateFlow<Boolean> = _persistedRoomSession.asStateFlow()
    private val _persistedRoomCode = MutableStateFlow<String?>(null)
    val persistedRoomCode: StateFlow<String?> = _persistedRoomCode.asStateFlow()
    private val _joinRequestPending = MutableStateFlow(false)
    val joinRequestPending: StateFlow<Boolean> = _joinRequestPending.asStateFlow()
    private val _joinRequestSubmitted = MutableStateFlow(false)
    val joinRequestSubmitted: StateFlow<Boolean> = _joinRequestSubmitted.asStateFlow()
    private val _roomAuthenticated = MutableStateFlow(false)
    val roomAuthenticated: StateFlow<Boolean> = _roomAuthenticated.asStateFlow()
    private val _failedRoomTrack = MutableStateFlow<TrackInfo?>(null)
    val failedRoomTrack: StateFlow<TrackInfo?> = _failedRoomTrack.asStateFlow()
    private val _submittedSuggestions = MutableStateFlow<Map<String, TrackInfo>>(emptyMap())
    val submittedSuggestions: StateFlow<Map<String, TrackInfo>> = _submittedSuggestions.asStateFlow()
    private val _lastDuoRecap =
        MutableStateFlow(
            Settings.shared.listenTogetherLastDuoRecap
                .takeIf { it.isNotBlank() }
                ?.let { runCatching { Json.decodeFromString<DuoSessionRecap>(it) }.getOrNull() },
        )

    /** Recap sesi duo terakhir, bisa dilihat lagi di menu duo. */
    val lastDuoRecap: StateFlow<DuoSessionRecap?> = _lastDuoRecap.asStateFlow()
    private val _pendingDuoRecap = MutableStateFlow<DuoSessionRecap?>(null)

    /** Recap yang baru selesai, ditampilkan sekali sesudah sesi berakhir. */
    val pendingDuoRecap: StateFlow<DuoSessionRecap?> = _pendingDuoRecap.asStateFlow()

    fun dismissPendingDuoRecap() {
        _pendingDuoRecap.value = null
    }

    private val _chatMessages = MutableStateFlow<List<ListenTogetherChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ListenTogetherChatMessage>> = _chatMessages.asStateFlow()
    private val _publicRooms = MutableStateFlow<List<PublicRoomSummary>>(emptyList())

    /** Public rooms from the last list_public_rooms reply, newest reply wins. */
    val publicRooms: StateFlow<List<PublicRoomSummary>> = _publicRooms.asStateFlow()
    private val _roomPrivacy =
        MutableStateFlow(RoomPrivacyPayload(RoomVisibility.PRIVATE, requireApproval = true))

    /**
     * Privacy of the current room. Defaults to private with approval and
     * resets to that when leaving; the relay's room_privacy_changed
     * broadcast is the confirmed value.
     */
    val roomPrivacy: StateFlow<RoomPrivacyPayload> = _roomPrivacy.asStateFlow()
    private val _reactions = MutableStateFlow<List<AuDuoReaction>>(emptyList())

    /** Floating room reactions, newest last; each prunes itself after its animation. */
    val reactions: StateFlow<List<AuDuoReaction>> = _reactions.asStateFlow()
    private val _favoritePartner = MutableStateFlow(readStoredPartner(favorite = true))

    /** Partner the user pinned as favorite, if any. */
    val favoritePartner: StateFlow<AuDuoPartner?> = _favoritePartner.asStateFlow()
    private val _lastPartner = MutableStateFlow(readStoredPartner(favorite = false))

    /** Most recent partner seen in a room, remembered automatically. */
    val lastPartner: StateFlow<AuDuoPartner?> = _lastPartner.asStateFlow()
    private val _pendingJoinRequests = MutableStateFlow<List<ListenTogetherJoinRequest>>(emptyList())
    val pendingJoinRequests: StateFlow<List<ListenTogetherJoinRequest>> = _pendingJoinRequests.asStateFlow()
    private val autoApprovingSuggestions = mutableMapOf<String, ListenTogetherSuggestion>()

    // Usulan yang sama bisa dikirim ulang relay sesudah reconnect atau ke
    // host dan co-host sekaligus. Catat percobaan keputusan per koneksi dan
    // usulan yang sudah diputuskan supaya satu usulan tidak di-approve
    // berulang-ulang sampai relay membalas suggestion_not_found.
    private val suggestionDecisionAttempts = mutableMapOf<String, Long>()
    private val decidedSuggestionIds = LinkedHashSet<String>()
    private val _pendingSuggestions = MutableStateFlow<List<ListenTogetherSuggestion>>(emptyList())
    val pendingSuggestions: StateFlow<List<ListenTogetherSuggestion>> = _pendingSuggestions.asStateFlow()
    private val _pendingQueueImport = MutableStateFlow<PendingListenTogetherQueue?>(null)
    val pendingQueueImport: StateFlow<PendingListenTogetherQueue?> = _pendingQueueImport.asStateFlow()
    private val _blockedUsernames = MutableStateFlow(parseSet(Settings.shared.listenTogetherBlockedUsers))
    val blockedUsernames: StateFlow<Set<String>> = _blockedUsernames.asStateFlow()
    private val _autoApproveJoinRequests = MutableStateFlow(Settings.shared.listenTogetherAutoApproveJoinRequests)
    val autoApproveJoinRequests: StateFlow<Boolean> = _autoApproveJoinRequests.asStateFlow()
    private val _autoApproveSongSuggestions = MutableStateFlow(initialAutoApproveSongSuggestions())
    val autoApproveSongSuggestions: StateFlow<Boolean> = _autoApproveSongSuggestions.asStateFlow()
    private val _syncHostVolume = MutableStateFlow(Settings.shared.listenTogetherSyncHostVolume)
    val syncHostVolume: StateFlow<Boolean> = _syncHostVolume.asStateFlow()
    private val _voiceMicEnabled = MutableStateFlow(false)
    val voiceMicEnabled: StateFlow<Boolean> = _voiceMicEnabled.asStateFlow()
    private val _peerVoiceMic = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val peerVoiceMic: StateFlow<Map<String, Boolean>> = _peerVoiceMic.asStateFlow()
    private val _voiceSignalingAvailable = MutableStateFlow(false)
    val voiceSignalingAvailable: StateFlow<Boolean> = _voiceSignalingAvailable.asStateFlow()
    private val _roomReactionsAvailable = MutableStateFlow(false)

    /** True only when the connected relay advertised floating room reactions. */
    val roomReactionsAvailable: StateFlow<Boolean> = _roomReactionsAvailable.asStateFlow()

    /** Keadaan panggilan suara gaya call; IDLE bila tidak ada mesin suara. */
    val voiceCallState: StateFlow<AuDuoVoiceCallState> =
        voiceEngine?.callState ?: MutableStateFlow(AuDuoVoiceCallState.IDLE).asStateFlow()
    val voiceDiagnostics: StateFlow<String> =
        voiceEngine?.diagnostics ?: MutableStateFlow("").asStateFlow()
    val voicePartnerSpeaking: StateFlow<Boolean> =
        voiceEngine?.partnerSpeaking ?: MutableStateFlow(false).asStateFlow()
    val voiceSpeakerEnabled: StateFlow<Boolean> =
        voiceEngine?.speakerEnabled ?: MutableStateFlow(true).asStateFlow()

    fun setVoiceSpeakerEnabled(enabled: Boolean) {
        voiceEngine?.setSpeakerEnabled(enabled)
    }

    /** Akhiri suara beneran: jalur suara putus, partner tetap di room. */
    fun endVoiceCall() {
        voiceEngine?.endCall()
        setVoiceMicEnabled(false)
    }
    private val _logs = MutableStateFlow<List<ListenTogetherLogEntry>>(emptyList())
    val logs: StateFlow<List<ListenTogetherLogEntry>> = _logs.asStateFlow()
    private val _events = MutableSharedFlow<ListenTogetherEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ListenTogetherEvent> = _events.asSharedFlow()
    private val _servers = MutableStateFlow(buildServers())
    val servers: StateFlow<List<ListenTogetherServer>> = _servers.asStateFlow()

    val isGuestPlaybackLocked: Boolean
        get() = listenTogetherControls(Settings.shared.listenTogetherEnabled, _role.value, _isInRoom.value).playbackLocked

    private val hasLoadedRoomTrack: Boolean
        get() {
            val trackId = _roomState.value?.currentTrack?.id ?: return false
            return trackId == playback.currentSong.value?.id && playback.readiness.value != PlaybackReadiness.FAILED
        }

    val hasPersistedSession: Boolean
        get() = !sessionToken.isNullOrBlank()

    private var socket: DefaultClientWebSocketSession? = null
    private var connectJob: Job? = null
    private var pingJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectDeadlineJob: Job? = null
    @Volatile private var sessionReconnectSuppressed = false
    private var remotePlaybackJob: Job? = null
    private val activeQueueImport = MutableStateFlow<QueueImportJob?>(null)
    private var sameTrackChangeJob: Job? = null
    private var readinessRecoveryJob: Job? = null
    private var driftJob: Job? = null
    private var roomRequestTimeoutJob: Job? = null
    private var roomRequestGeneration = 0L

    @Volatile
    private var closed = false

    private var applyingRemoteState = false

    @Volatile
    private var pendingAction: PendingAction? = null

    // list_public_rooms diminta tapi sambungan belum siap; dikirim begitu
    // transport tersambung, boleh dari luar room.
    @Volatile
    private var pendingPublicRoomsRequest = false

    // Pilihan privasi host buat room yang lagi dibuat / lagi jalan.
    // Dikirim sesudah room_created dan diulang pas host tersambung ulang
    // atau room dibuat ulang di relay cadangan; dibuang pas keluar room.
    @Volatile
    private var pendingRoomPrivacy: RoomPrivacyPayload? = null

    @Volatile
    private var awaitingRoomResponse = false

    @Volatile
    private var requestedRoomCode: String? = null
    private var sessionToken: String? = null
    private var sessionStartedAt = 0L

    private var reconnectAttempts = 0
    private var sessionReconnectRejected = false

    // Relay yang dipakai percobaan sambung berikutnya bila berbeda dari pilihan
    // user (fallback cadangan). Sekali pindah per episode, tidak bolak-balik:
    // direset saat permintaan room baru, keluar room, atau ganti server manual.
    @Volatile
    private var relayOverrideUrl: String? = null
    private var fallbackRelayTried = false
    @Volatile private var crossRelayJoinTried = false
    private var connectionServerUrl: String? = null
    private var pingSequence = 0L
    private var lastPongSequence = 0L
    private val outstandingPings = LinkedHashMap<Long, OutstandingPing>()
    private val pendingHostQueues = ArrayDeque<List<TrackInfo>>()
    private var connectionGeneration = 0L
    private var authenticatedConnectionGeneration = -1L
    private var playbackGeneration = 0L
    private var loadingTrackId: String? = null
    private var loadingQueue: List<TrackInfo>? = null
    private var failedRoomTrackId: String? = null
    private var failedRoomTrackRevision = 0L
    private var failedRoomTrackAttempts = 0
    private var sameTrackChangeGeneration = 0L
    private var pendingCanonicalQueue: List<TrackInfo>? = null
    private var pendingBarrier: PendingBarrier? = null
    private var lastQueueSnapshot: List<TrackInfo>? = null
    // Antrean dikosongkan sekali pas duo mulai (partner pertama join),
    // biar lagu lama tidak numpuk dan antrean bisa dicustom berdua.
    // Sambung ulang sesi yang sama tidak mengosongkan lagi.
    private var duoQueueClearedOnJoin = false
    // Host asli room ini. Kalau host asli keluar (mis. update aplikasi),
    // tamu naik jadi host sementara; pas host asli masuk lagi peran host
    // wajib balik ke dia, tamu balik jadi tamu, antrean dan lagu tetap.
    // Relay lama belum tentu mengembalikan peran itu sendiri, jadi klien
    // mengingat host aslinya dan host sementara menyerahkan kembali peran
    // lewat transfer_host begitu host asli tersambung ulang.
    private var originalHostId: String? = null
    // Sesi lama sebelum originalHostId disimpan: flag isHost tersimpan
    // cukup buat tahu kita host aslinya pas reconnect jadi tamu.
    private var restoredWasHost = false
    // Relay lama bisa mempromosikan tamu lebih cepat dari 5 menit; peran
    // host ditahan dulu di klien sampai tenggang host asli habis.
    private var interimHostJob: Job? = null
    private var duoTransitionKey: String? = null
    private var interimHostSinceMs = 0L
    private var originalHostDisconnectedAtMs = 0L
    // Lagu usulan member yang sudah disetujui relay. Snapshot antrean host
    // bisa diambil sebelum usulan ini sampai ke antrean lokal host, terutama
    // pas ganti ke lagu berikutnya; tanpa perlindungan ini snapshot lama
    // itu menimpa antrean kanonis dan lagu member hilang. Lagu di daftar
    // ini selalu digabung balik ke antrean sampai lagu itu diputar atau
    // dihapus/dikosongkan secara eksplisit.
    private val protectedQueueTracks = mutableListOf<TrackInfo>()
    private val explicitlyRemovedQueueTrackRevisions = mutableMapOf<String, Long>()
    private val rememberedQueueAddKeys = mutableSetOf<String>()
    private val processedGuestQueueMoveIds = mutableSetOf<String>()
    private var lastQueueTitle: String? = null
    private var upcomingQueueInput: List<SongItem>? = null
    private var upcomingCurrentId: String? = null
    private var upcomingCurrentIndex: Int? = null
    private var upcomingTrackInfo = emptyList<TrackInfo>()
    private var publishedQueueInput: List<TrackInfo>? = null
    private var publishedQueue = emptyList<TrackInfo>()
    private var lastVolume: Float? = null
    private var lastTrackId: String? = null
    private var lastTrackInstanceId: Long? = null
    private var lastPlaying: Boolean? = null
    private var lastPositionBucket: Long? = null
    private var driftGeneration = 0L

    // The newest change_track revision; readiness acknowledges it even when the host restarts the
    // same track while it is still loading.
    private var latestTrackRevision = 0L

    @Volatile
    private var serverFeatures: Set<String> = emptySet()
    private var requestSequence = 0L
    private val requestTypes = LinkedHashMap<Long, String>()
    private val suggestionRequests = mutableMapOf<Long, String>()
    private val suggestionDecisionRequests = mutableMapOf<Long, String>()
    private val outgoingSuggestions = mutableMapOf<String, PendingSuggestion>()

    // Who added each queued track, by track ID. The host republishes its
    // local queue as plain SongItems, which carry no attribution, so every
    // suggestedBy seen on the wire is remembered here and stamped back onto
    // the queue the host publishes; without this the partner's name vanished
    // from the shared queue one publish after their song was approved.
    private val queueSuggestedBy = mutableMapOf<String, String>()
    private var lastReactionSentAtMs = 0L
    private val suggestionSendMutex = Mutex()
    private val voiceMicMutex = Mutex()
    private var hostSequence = 0L

    @Volatile
    private var restartDelayMs: Long? = null

    init {
        if (sessionPersistenceEnabled) restoreSession()
        scope.launch {
            for (message in outgoing) {
                if (!Settings.shared.listenTogetherEnabled || socket !== message.session) {
                    message.delivered.complete(false)
                    continue
                }
                val delivered =
                    try {
                        message.session.send(Frame.Binary(true, message.bytes))
                        true
                    } catch (cancelled: CancellationException) {
                        currentCoroutineContext().ensureActive()
                        false
                    } catch (error: Exception) {
                        PlaybackEventLog.error(
                            PlaybackEventKind.SYNC,
                            "ListenTogether",
                            "WebSocket message send failed",
                            error,
                        )
                        false
                    }
                message.delivered.complete(delivered)
                if (!delivered) log(ListenTogetherLogLevel.ERROR, "Outgoing message failed")
            }
        }
        startHostObserver()
        startCoHostObserver()
        startGuestRecoveryObserver()
        startDuoPlayRecorder()
        startPartnerMemory()
        scope.launch {
            delay(500.milliseconds)
            if (hasPersistedSession && !sessionReconnectSuppressed) {
                startSessionReconnectDeadline()
                connect()
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        Settings.shared.listenTogetherEnabled = enabled
        if (!enabled) disconnectIntegration()
    }

    private fun disconnectIntegration() {
        synchronized(participationLock) {
            if (Settings.shared.listenTogetherEnabled) return
            val session = socket
            socket = null
            ++connectionGeneration
            connectJob?.cancel()
            connectJob = null
            pingJob?.cancel()
            pingJob = null
            cleanupRoom(clearSession = true)
            _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
            session?.cancel()
        }
    }

    fun connect() {
        if (sessionReconnectSuppressed && !hasPendingRoomRequest && !_isInRoom.value &&
            !pendingPublicRoomsRequest
        ) {
            return
        }
        if (!Settings.shared.listenTogetherEnabled || !playbackParticipationAllowed || closed || connectJob?.isActive == true ||
            socket != null ||
            (!hasPendingRoomRequest && !hasPersistedSession && !_isInRoom.value && !pendingPublicRoomsRequest)
        ) {
            return
        }
        val generation = ++connectionGeneration
        _connectionState.value =
            if (reconnectAttempts > 0) {
                ListenTogetherConnectionState.RECONNECTING
            } else {
                ListenTogetherConnectionState.CONNECTING
            }
        connectJob =
            scope.launch {
                var protocolRejected = false
                var transport: DefaultClientWebSocketSession? = null
                try {
                    if (!Settings.shared.listenTogetherEnabled) return@launch
                    val targetUrl = relayOverrideUrl ?: _serverUrl.value
                    connectionServerUrl = targetUrl
                    val session = httpClientProvider().webSocketSession { url(targetUrl) }
                    transport = session
                    if (!Settings.shared.listenTogetherEnabled || closed || generation != connectionGeneration) {
                        session.close()
                        return@launch
                    }
                    codec.compressionEnabled = false
                    val capabilities =
                        encode(
                            MessageTypes.CLIENT_CAPABILITIES,
                            ClientCapabilities(
                                supportsProtobuf = true,
                                supportsCompression = true,
                                clientVersion = BuildConfig.APP_VERSION,
                                features = ProtocolFeatures.supported,
                            ),
                        )
                    session.send(Frame.Binary(true, capabilities))
                    val serverCapabilities =
                        withTimeoutOrNull(CAPABILITY_TIMEOUT_MS.milliseconds) {
                            val frame = session.incoming.receive() as? Frame.Binary ?: return@withTimeoutOrNull null
                            withContext(codecDispatcher) { runCatching { codec.decodeServerCapabilities(frame.data) }.getOrNull() }
                        }
                    if (!Settings.shared.listenTogetherEnabled || closed || generation != connectionGeneration) return@launch
                    if (serverCapabilities?.supportsProtobuf != true) {
                        protocolRejected = true
                        clearRoomRequest()
                        log(ListenTogetherLogLevel.ERROR, "Server protocol is incompatible")
                        _connectionState.value = ListenTogetherConnectionState.ERROR
                        emitFailure(ListenTogetherText.CONNECTION_FAILED)
                        session.close(CloseReason(CloseReason.Codes.PROTOCOL_ERROR, "Capability negotiation failed"))
                        return@launch
                    }
                    codec.compressionEnabled = serverCapabilities.supportsCompression
                    serverFeatures = serverCapabilities.features.toSet()
                    _voiceSignalingAvailable.value =
                        ProtocolFeatures.VOICE_SIGNALING in serverFeatures
                    _roomReactionsAvailable.value =
                        ProtocolFeatures.ROOM_REACTIONS in serverFeatures
                    socket = session
                    reconnectJob?.cancel()
                    reconnectJob = null
                    if (sessionToken == null) {
                        reconnectAttempts = 0
                        sessionReconnectRejected = false
                    }
                    _connectionState.value = ListenTogetherConnectionState.CONNECTED
                    serverClock.reset()
                    pingSequence = 0L
                    synchronized(participationLock) {
                        lastPongSequence = 0L
                        outstandingPings.clear()
                    }
                    log(ListenTogetherLogLevel.INFO, "Transport connected")
                    startPing(session)
                    sendPendingAction()
                    for (frame in session.incoming) {
                        if (generation != connectionGeneration || socket !== session) break
                        if (frame is Frame.Binary) handleBinary(frame.data, generation)
                    }
                    if (generation == connectionGeneration && socket === session) {
                        val reason = withTimeoutOrNull(CLOSE_REASON_TIMEOUT_MS.milliseconds) { session.closeReason.await() }
                        log(ListenTogetherLogLevel.WARNING, "Transport closed: ${reason ?: "no close frame"}")
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (transport != null) {
                        PlaybackEventLog.error(
                            PlaybackEventKind.SYNC,
                            "ListenTogether",
                            "WebSocket connection or session failed",
                            error,
                        )
                    }
                    log(ListenTogetherLogLevel.ERROR, "Transport connection failed: ${transportFailureSummary(error)}")
                } finally {
                    transport?.cancel()
                    if (generation == connectionGeneration) {
                        connectJob = null
                        if (!protocolRejected) handleDisconnect(generation)
                    }
                }
            }
    }

    /**
     * Creates a room. [visibility] is [RoomVisibility.PUBLIC] or
     * [RoomVisibility.PRIVATE]; the chosen privacy is sent as
     * set_room_privacy right after room_created. Compatibility: the old
     * createRoom(overrideUsername) call shape still works, so a lone first
     * argument that is not a visibility value (and no other argument set)
     * is read as the username override, exactly like before.
     */
    fun createRoom(
        visibility: String = RoomVisibility.PRIVATE,
        requireApproval: Boolean = true,
        roomName: String? = null,
        overrideUsername: String? = null,
    ): Boolean {
        val normalizedVisibility = visibility.trim().lowercase()
        val legacyUsername =
            visibility.trim().takeIf {
                normalizedVisibility !in RoomVisibility.all && requireApproval && roomName == null &&
                    overrideUsername == null
            }
        if (legacyUsername == null && normalizedVisibility !in RoomVisibility.all) return false
        val effectiveUsername = overrideUsername ?: legacyUsername
        val username = effectiveUsername?.trim() ?: _username.value
        val privacy =
            RoomPrivacyPayload(
                visibility = if (legacyUsername != null) RoomVisibility.PRIVATE else normalizedVisibility,
                requireApproval = requireApproval,
                roomName = roomName?.trim()?.takeIf { it.isNotBlank() },
            )
        val requestGeneration =
            synchronized(participationLock) {
                if (!Settings.shared.listenTogetherEnabled) return false
                if (!playbackParticipationAllowed || username.isBlank() || closed) return false
                // Buat ruang tetap bisa walau sesi lama masih menghubungkan
                // ulang: sesi lama dibuang, sambungan lama dihentikan.
                if (_isInRoom.value || hasPendingRoomRequest) return false
                discardOldSessionLocked()
                if (effectiveUsername != null) setUsername(username)
                pendingAction = PendingAction.Create
                pendingRoomPrivacy = privacy
                relayOverrideUrl = null
                fallbackRelayTried = false
                crossRelayJoinTried = false
                awaitingRoomResponse = false
                requestedRoomCode = null
                ++roomRequestGeneration
            }
        startRoomRequestTimeout(requestGeneration)
        if (socket != null) scope.launch { sendPendingAction() } else connect()
        return true
    }

    /**
     * Asks the relay for the public room list; the reply lands in
     * [publicRooms]. Works outside a room and connects first when needed.
     * Returns false only when Listen Together is off or closed.
     */
    fun requestPublicRooms(): Boolean {
        if (!Settings.shared.listenTogetherEnabled || !playbackParticipationAllowed || closed) return false
        pendingPublicRoomsRequest = true
        if (socket != null) {
            scope.launch {
                if (send(MessageTypes.LIST_PUBLIC_ROOMS)) pendingPublicRoomsRequest = false
            }
        } else if (connectJob?.isActive != true) {
            connect()
        }
        return true
    }

    /**
     * Changes the current room's privacy. Host only, inside a room.
     * [roomPrivacy] updates right away; the relay's room_privacy_changed
     * broadcast confirms it for every member.
     */
    fun setRoomPrivacy(
        visibility: String,
        requireApproval: Boolean,
        roomName: String? = null,
    ): Boolean {
        val normalizedVisibility = visibility.trim().lowercase()
        if (normalizedVisibility !in RoomVisibility.all) return false
        if (!_isInRoom.value || !_roomAuthenticated.value || _role.value != ListenTogetherRoomRole.HOST) {
            return false
        }
        val privacy =
            RoomPrivacyPayload(
                visibility = normalizedVisibility,
                requireApproval = requireApproval,
                roomName = roomName?.trim()?.takeIf { it.isNotBlank() },
            )
        pendingRoomPrivacy = privacy
        _roomPrivacy.value = privacy
        launchSend(MessageTypes.SET_ROOM_PRIVACY, privacy)
        return true
    }

    fun joinRoom(
        roomCode: String,
        overrideUsername: String? = null,
    ): Boolean {
        val username = overrideUsername?.trim() ?: _username.value
        val requestGeneration =
            synchronized(participationLock) {
                if (!Settings.shared.listenTogetherEnabled) return false
                if (!playbackParticipationAllowed || username.isBlank() || closed) return false
                if (_isInRoom.value || hasPendingRoomRequest) return false
                discardOldSessionLocked()
                val code = sanitizeRoomCode(roomCode)
                if (code.isBlank()) return false
                if (overrideUsername != null) setUsername(username)
                pendingAction = PendingAction.Join(code)
                relayOverrideUrl = null
                fallbackRelayTried = false
                crossRelayJoinTried = false
                _joinRequestPending.value = true
                awaitingRoomResponse = false
                requestedRoomCode = code
                ++roomRequestGeneration
            }
        startRoomRequestTimeout(requestGeneration)
        if (socket != null) scope.launch { sendPendingAction() } else connect()
        return true
    }


    /**
     * Putuskan sesi lama: berhenti menghubungkan ulang sekarang juga.
     * Sesi tersimpan tidak dihapus, tapi tidak disambung ulang otomatis
     * lagi di proses ini. User bebas buat atau gabung ruang baru.
     */
    fun disconnectSession() {
        var session: DefaultClientWebSocketSession? = null
        var connection: Job? = null
        synchronized(participationLock) {
            sessionReconnectSuppressed = true
            reconnectDeadlineJob?.cancel()
            reconnectDeadlineJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            session = socket
            connection = connectJob
            socket = null
            connectJob = null
            ++connectionGeneration
            pingJob?.cancel()
            pingJob = null
            reconnectAttempts = 0
            _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
        }
        session?.cancel()
        connection?.cancel()
    }

    /** Hapus sesi lama sepenuhnya, termasuk yang tersimpan di perangkat. */
    fun deleteSession() {
        disconnectSession()
        synchronized(participationLock) {
            sessionReconnectSuppressed = false
            cleanupRoom(clearSession = true)
            _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
        }
    }

    // Buang sesi lama sebelum permintaan room baru. Dipanggil di dalam
    // participationLock; transport lama dibatalkan di luar kunci lewat
    // generation baru supaya frame lama tidak ikut campur.
    private fun discardOldSessionLocked() {
        if (!hasPersistedSession && reconnectJob?.isActive != true && socket == null) return
        sessionReconnectSuppressed = false
        reconnectDeadlineJob?.cancel()
        reconnectDeadlineJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        val session = socket
        val connection = connectJob
        socket = null
        connectJob = null
        ++connectionGeneration
        pingJob?.cancel()
        pingJob = null
        sessionToken = null
        restoredRoomCode = null
        originalHostId = null
        restoredWasHost = false
        _persistedRoomSession.value = false
        _persistedRoomCode.value = null
        if (sessionPersistenceEnabled) Settings.shared.listenTogetherDesktopSession = ""
        reconnectAttempts = 0
        sessionReconnectRejected = false
        relayOverrideUrl = null
        fallbackRelayTried = false
        session?.cancel()
        connection?.cancel()
    }

    // Batas waktu sambung ulang sesi lama yang belum masuk room. Lewat batas,
    // berhenti dan status jujur ERROR; kartu sesi di UI menawarkan putuskan
    // atau hapus sesi, dan tombol buat/gabung ruang tetap hidup.
    private fun startSessionReconnectDeadline() {
        reconnectDeadlineJob?.cancel()
        reconnectDeadlineJob =
            scope.launch {
                delay(SESSION_RECONNECT_DEADLINE_MS.milliseconds)
                var session: DefaultClientWebSocketSession? = null
                var connection: Job? = null
                synchronized(participationLock) {
                    if (_isInRoom.value || hasPendingRoomRequest || !hasPersistedSession) return@launch
                    sessionReconnectSuppressed = true
                    reconnectJob?.cancel()
                    reconnectJob = null
                    session = socket
                    connection = connectJob
                    socket = null
                    connectJob = null
                    ++connectionGeneration
                    pingJob?.cancel()
                    pingJob = null
                    _connectionState.value = ListenTogetherConnectionState.ERROR
                }
                session?.cancel()
                connection?.cancel()
                log(ListenTogetherLogLevel.WARNING, "Session reconnect timed out")
            }
    }

    fun cancelJoinRequest() {
        synchronized(participationLock) {
            if (!_joinRequestPending.value || _isInRoom.value) return
            clearRoomRequest()
            disconnectIfIdle()
        }
    }

    private fun disconnectIfIdle() {
        synchronized(participationLock) {
            if (_isInRoom.value || hasPendingRoomRequest) return
            val session = socket
            val connection = connectJob
            ++connectionGeneration
            socket = null
            connectJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            pingJob?.cancel()
            pingJob = null
            reconnectAttempts = 0
            _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
            session?.cancel()
            connection?.cancel()
        }
    }

    /**
     * Buka lagi aplikasi langsung sambung ulang sesi AuDuo terakhir tanpa
     * acc ulang, host dan tamu sama. Dipanggil pas halaman AuDuo dibuka,
     * juga memulihkan sambung ulang yang sempat timeout di proses ini.
     */
    fun reconnectPersistedSession() {
        if (_isInRoom.value || hasPendingRoomRequest || !hasPersistedSession) return
        if (socket != null || connectJob?.isActive == true) return
        sessionReconnectSuppressed = false
        sessionReconnectRejected = false
        reconnectAttempts = 0
        startSessionReconnectDeadline()
        connect()
    }

    fun retryConnection() {
        if (_connectionState.value != ListenTogetherConnectionState.ERROR || !_isInRoom.value) return
        reconnectAttempts = 0
        reconnectJob?.cancel()
        reconnectJob = null
        connect()
    }

    fun retryRoomTrack() {
        if (!_roomAuthenticated.value || !_role.value.isRoomFollower) return
        val state = _roomState.value ?: return
        val track = state.currentTrack ?: return
        startRemotePlayback(track, state.queue, state.position, state.isPlaying, state.lastUpdate, barrier = false)
    }

    fun leaveRoom() {
        scope.launch { leaveRoomAndWait() }
    }

    suspend fun leaveRoomAndWait() {
        val session = socket
        val connection = connectJob
        ++connectionGeneration
        clearRoomRequest()
        if (_voiceMicEnabled.value) {
            _voiceMicEnabled.value = false
            _userId.value?.let { userId ->
                runCatching { send(MessageTypes.VOICE_STATE, VoiceStatePayload(userId, false)) }
            }
        }
        val leaveSent = runCatching { send(MessageTypes.LEAVE_ROOM) }.getOrDefault(false)
        if (socket === session) socket = null
        closeTransport(session, connection, "User disconnected".takeIf { leaveSent })
        if (connectJob === connection) connectJob = null
        cleanupRoom(clearSession = true)
        _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
    }

    fun requestSync() {
        if (
            socket == null ||
            !_isInRoom.value ||
            !_role.value.isRoomFollower ||
            authenticatedConnectionGeneration != connectionGeneration
        ) {
            return
        }
        launchSend(MessageTypes.REQUEST_SYNC)
    }

    fun approveJoin(userId: String) {
        if (!_role.value.canManageRoom) return
        _pendingJoinRequests.value.firstOrNull { it.userId == userId }?.let {
            rememberKnownPartner(it.username)
        }
        launchSend(MessageTypes.APPROVE_JOIN, ApproveJoinPayload(userId)) {
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == userId }
        }
    }

    fun rejectJoin(
        userId: String,
        reason: String? = null,
    ) {
        if (!_role.value.canManageRoom) return
        launchSend(MessageTypes.REJECT_JOIN, RejectJoinPayload(userId, reason)) {
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == userId }
        }
    }

    fun kickUser(
        userId: String,
        reason: String? = null,
    ) = launchSend(MessageTypes.KICK_USER, KickUserPayload(userId, reason))

    /**
     * Angkat member jadi co-host atau turunkan lagi. Hanya host; relay
     * menyiarkan update state-nya (set_co_host/co_host_changed) ke semua
     * member, dan state itulah yang mengubah badge serta peran lokal,
     * bukan tebakan optimistis di sini.
     */
    fun setCoHost(
        userId: String,
        isCoHost: Boolean,
    ): Boolean {
        if (!_isInRoom.value || !_roomAuthenticated.value || _role.value != ListenTogetherRoomRole.HOST) {
            return false
        }
        if (userId.isBlank() || userId == _userId.value || userId == _roomState.value?.hostId) return false
        if (_roomState.value?.users?.none { it.userId == userId } == true) return false
        launchSend(MessageTypes.SET_CO_HOST, SetCoHostPayload(userId, isCoHost))
        return true
    }

    private fun rememberDecidedSuggestion(suggestionId: String) {
        synchronized(participationLock) {
            suggestionDecisionAttempts.remove(suggestionId)
            decidedSuggestionIds.remove(suggestionId)
            decidedSuggestionIds.add(suggestionId)
            while (decidedSuggestionIds.size > MAX_DECIDED_SUGGESTIONS) {
                decidedSuggestionIds.remove(decidedSuggestionIds.first())
            }
        }
    }

    private fun claimSuggestionDecision(suggestionId: String): Boolean {
        if (socket == null || authenticatedConnectionGeneration != connectionGeneration) return false
        return synchronized(participationLock) {
            if (suggestionId in decidedSuggestionIds) {
                false
            } else if (suggestionDecisionAttempts[suggestionId] == connectionGeneration) {
                false
            } else {
                suggestionDecisionAttempts[suggestionId] = connectionGeneration
                true
            }
        }
    }

    fun approveSuggestion(suggestionId: String) {
        if (!_role.value.canManageRoom) return
        synchronized(participationLock) { autoApprovingSuggestions.remove(suggestionId) }
        sendSuggestionApproval(suggestionId)
    }

    /** Setujui semua saran yang menunggu sekaligus. */
    fun approveAllSuggestions() {
        if (!_role.value.canManageRoom) return
        _pendingSuggestions.value.forEach { approveSuggestion(it.id) }
    }

    private fun sendSuggestionApproval(suggestionId: String) {
        if (!claimSuggestionDecision(suggestionId)) return
        launchSend(
            MessageTypes.APPROVE_SUGGESTION,
            ApproveSuggestionPayload(suggestionId),
            onFailed = {
                synchronized(participationLock) { suggestionDecisionAttempts.remove(suggestionId) }
            },
        ) {
            if (ProtocolFeatures.REQUEST_ID !in serverFeatures) {
                rememberDecidedSuggestion(suggestionId)
                _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == suggestionId }
            }
        }
    }

    fun rejectSuggestion(
        suggestionId: String,
        reason: String? = null,
    ) {
        if (!_role.value.canManageRoom) return
        if (!claimSuggestionDecision(suggestionId)) return
        synchronized(participationLock) { autoApprovingSuggestions.remove(suggestionId) }
        launchSend(
            MessageTypes.REJECT_SUGGESTION,
            RejectSuggestionPayload(suggestionId, reason),
            onFailed = {
                synchronized(participationLock) { suggestionDecisionAttempts.remove(suggestionId) }
            },
        ) {
            if (ProtocolFeatures.REQUEST_ID !in serverFeatures) {
                rememberDecidedSuggestion(suggestionId)
                _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == suggestionId }
            }
        }
    }

    fun suggestTrack(song: SongItem) {
        suggestTrack(song.toTrackInfo())
    }

    fun suggestTrack(track: TrackInfo) {
        if (_role.value != ListenTogetherRoomRole.GUEST || !_isInRoom.value) return
        if (_submittedSuggestions.value.values.any { it.id == track.id }) return
        rememberSuggestedBy(track.id, _username.value)
        // The server deduplicates pending suggestions and returns the existing ID, so a decision lost
        // in transit never blocks suggesting the track again.
        synchronized(participationLock) { outgoingSuggestions.getOrPut(track.id) { PendingSuggestion(track) } }
        sendPendingSuggestions()
    }

    /**
     * Adds a track to the shared room queue from either side of the room.
     * The host appends to its own queue, which the host observer publishes
     * to the room; a co-host publishes the enlarged canonical queue itself
     * because the host observer only follows the host's local queue; a
     * guest suggests the track, which a duo room approves immediately (see
     * handleSuggestion). Either way the track carries the adder's name so
     * both sides can see who added it. Returns false when not in a room.
     */
    fun addTrackToRoomQueue(song: SongItem): Boolean {
        if (!_isInRoom.value) return false
        return when (_role.value) {
            ListenTogetherRoomRole.HOST -> {
                rememberSuggestedBy(song.id, _username.value)
                scope.launch { playback.addToQueueFromRemote(song) }
                true
            }

            ListenTogetherRoomRole.CO_HOST -> {
                rememberSuggestedBy(song.id, _username.value)
                publishRoomQueue(
                    _roomState.value?.queue.orEmpty() + song.toTrackInfo(),
                    action = PlaybackActions.QUEUE_ADD,
                )
            }

            ListenTogetherRoomRole.GUEST -> {
                suggestTrack(song)
                true
            }

            ListenTogetherRoomRole.NONE -> false
        }
    }

    /**
     * Urut ulang antrean bareng. Host dan tamu boleh menaikkan/menggeser
     * urutan lagu; tamu mengirim permintaan ke host lewat penanda chat
     * karena relay hanya menerima aksi pemutaran dari host, lalu host
     * menerapkan dan menyiarkan antrean finalnya ke kedua sisi.
     */
    fun moveRoomQueueItem(fromIndex: Int, toIndex: Int): Boolean {
        if (!_isInRoom.value || _role.value == ListenTogetherRoomRole.NONE) return false
        val queue = _roomState.value?.queue.orEmpty().toMutableList()
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return false
        val track = queue[fromIndex]
        queue.add(toIndex, queue.removeAt(fromIndex))
        return publishRoomQueue(
            queue,
            guestQueueMove = GuestQueueMove(fromIndex, toIndex, track.id),
        )
    }

    /**
     * Hapus lagu dari antrean bareng, tersinkron ke partner lewat relay.
     * Host/co-host boleh hapus lagu mana pun. Guest hanya boleh hapus
     * lagu yang dia tambahkan sendiri, dikirim sebagai penanda ke host
     * dan host memverifikasi penambahnya sebelum menerapkan.
     */
    fun removeRoomQueueItem(index: Int): Boolean {
        if (!_isInRoom.value || _role.value == ListenTogetherRoomRole.NONE) return false
        val queue = _roomState.value?.queue.orEmpty().toMutableList()
        if (index !in queue.indices) return false
        val track = queue[index]
        val ownTrack =
            track.suggestedBy?.trim()?.equals(_username.value.trim(), ignoreCase = true) == true
        if (!_role.value.canManageRoom && !ownTrack) return false
        queue.removeAt(index)
        return if (_role.value == ListenTogetherRoomRole.GUEST) {
            publishRoomQueue(
                queue,
                action = PlaybackActions.QUEUE_REMOVE,
                guestQueueRemove = GuestQueueRemove(index, track.id),
            )
        } else {
            publishRoomQueue(queue, action = PlaybackActions.QUEUE_REMOVE)
        }
    }

    /** Hapus beberapa lagu yang ditandai sekaligus, tersinkron ke partner. */
    fun removeRoomQueueItems(indexes: Set<Int>): Boolean {
        if (!_isInRoom.value || !_role.value.canManageRoom || indexes.isEmpty()) return false
        val queue = _roomState.value?.queue.orEmpty()
        val remaining = queue.filterIndexed { index, _ -> index !in indexes }
        if (remaining.size == queue.size) return false
        return publishRoomQueue(remaining, action = PlaybackActions.QUEUE_REMOVE)
    }

    /** Tamu nambah lagu saat host idle/habis: langsung jalan kayak host nambah. */
    private fun maybeStartDuoQueueAfterGuestAdd() {
        if (_role.value != ListenTogetherRoomRole.HOST || !_isInRoom.value) return
        val queue = _roomState.value?.queue.orEmpty()
        val first = queue.firstOrNull() ?: return
        val current = playback.currentSong.value
        val durationMs = playback.durationMs.value
        val ended = current != null && !playback.playing.value && durationMs > 0L &&
            playback.currentPositionMs() >= durationMs - 2_000L
        if (current == null || ended) {
            val index = queue.indexOfFirst { it.id == first.id }
            if (index >= 0) playRoomQueueItem(index)
        }
    }

    /**
     * Putar langsung lagu di antrean bareng, tersinkron ke partner.
     * Dipilih dari tengah, putaran lanjut ke lagu sesudah yang dipilih
     * sampai habis, tidak balik lagi ke antrean yang di atas.
     * Host dan co-host boleh memutar dari antrean. Tamu hanya bisa
     * menyarankan lagu dan menaikkan urutan antrean.
     */
    fun playRoomQueueItem(index: Int): Boolean {
        if (!_isInRoom.value || !_roomAuthenticated.value || !_role.value.canManageRoom) {
            return false
        }
        val queue = _roomState.value?.queue.orEmpty()
        val track = queue.getOrNull(index) ?: return false
        return when (_role.value) {
            ListenTogetherRoomRole.HOST, ListenTogetherRoomRole.CO_HOST -> {
                scope.launch {
                    val remaining = queue.drop(index + 1)
                    val songs = listOf(track.toSongItem()) + remaining.map { it.toSongItem() }
                    val selected =
                        playback.playQueueFromRemote(
                            songs,
                            startIndex = 0,
                            title = _roomState.value?.queueTitle,
                        )
                    if (selected == null) {
                        emitFailure(ListenTogetherText.TRACK_LOAD_FAILED)
                        return@launch
                    }
                    playback.setPlayingFromRemote(true)
                    // Lagu yang diplay manual keluar dari daftar antrean
                    // biar tidak double, sama lagu di atasnya. Antrean
                    // room sesudah ini cuma sisa di bawah lagu yang
                    // dipilih, lanjut ke bawah sampai habis.
                    dropProtectedQueueTracks(queue.take(index + 1))
                    if (_role.value == ListenTogetherRoomRole.CO_HOST) {
                        // Observer host tidak mengikuti pemutar co-host,
                        // jadi ganti lagu diterbitkan eksplisit ke room.
                        _roomState.value =
                            _roomState.value?.copy(
                                currentTrack = track,
                                isPlaying = true,
                                position = 0L,
                                lastUpdate = serverClock.serverTimeNow() ?: wallClockMs(),
                                queue = remaining,
                            )
                        sendPlaybackAction(
                            PlaybackActionPayload(
                                action = PlaybackActions.CHANGE_TRACK,
                                trackId = track.id,
                                position = 0L,
                                trackInfo = track,
                                queue = remaining,
                                queueTitle = _roomState.value?.queueTitle,
                                replaceQueue = true,
                                capturedAtServerTime = serverClock.serverTimeNow(),
                            ),
                        )
                        sendPlaybackAction(
                            PlaybackActionPayload(
                                PlaybackActions.PLAY,
                                track.id,
                                0L,
                                hostSequence = nextHostSequence(),
                                capturedAtServerTime = serverClock.serverTimeNow(),
                            ),
                        )
                    } else {
                        publishRoomQueue(remaining, preserveProtectedTracks = true)
                    }
                }
                true
            }

            ListenTogetherRoomRole.GUEST,
            ListenTogetherRoomRole.NONE,
            -> false
        }
    }

    /** Kosongkan seluruh antrean bareng, tersinkron ke partner. */
    fun clearRoomQueue(): Boolean {
        if (!_isInRoom.value || !_role.value.canManageRoom) return false
        if (_roomState.value?.queue.isNullOrEmpty()) return false
        return publishRoomQueue(emptyList(), action = PlaybackActions.QUEUE_CLEAR)
    }

    private data class GuestQueueMove(
        val fromIndex: Int,
        val toIndex: Int,
        val trackId: String,
    )

    private data class GuestQueueRemove(
        val index: Int,
        val trackId: String,
    )

    private fun publishRoomQueue(
        queue: List<TrackInfo>,
        preserveProtectedTracks: Boolean = false,
        action: String = PlaybackActions.SYNC_QUEUE,
        guestQueueMove: GuestQueueMove? = null,
        guestQueueRemove: GuestQueueRemove? = null,
    ): Boolean {
        val effectiveQueue = if (preserveProtectedTracks) mergeProtectedQueueTracks(queue) else queue
        retainProtectedQueueTracks(effectiveQueue)
        _roomState.value = _roomState.value?.copy(queue = effectiveQueue)
        scope.launch {
            // Serial dengan publikasi host biar pengosongan antrean pas
            // join tidak ketimpa snapshot antrean lama dari observer.
            hostPublicationMutex.withLock {
                applyCanonicalQueue(effectiveQueue)
                if (_role.value == ListenTogetherRoomRole.GUEST) {
                    // Relay menolak aksi pemutaran dari tamu. Satu-satunya
                    // perubahan antrean tamu yang boleh adalah menaikkan
                    // urutan lagu, dikirim sebagai penanda chat ke host.
                    if (guestQueueMove != null || guestQueueRemove != null) {
                        val markerId = "${wallClockMs()}-${Random.nextLong().toString(radix = 16)}"
                        send(
                            MessageTypes.CHAT_MESSAGE,
                            ChatMessagePayload(
                                messageId = markerId,
                                text =
                                    if (guestQueueMove != null) {
                                        CHAT_MOVE_QUEUE_MARKER + guestQueueMove.fromIndex +
                                            CHAT_MARKER_SEP + guestQueueMove.toIndex +
                                            CHAT_MARKER_SEP + guestQueueMove.trackId
                                    } else {
                                        CHAT_REMOVE_QUEUE_MARKER + guestQueueRemove!!.index +
                                            CHAT_MARKER_SEP + guestQueueRemove.trackId
                                    },
                            ),
                        )
                    }
                } else {
                    sendPlaybackAction(
                        PlaybackActionPayload(
                            action,
                            trackId = playback.currentSong.value?.id,
                            queue = effectiveQueue,
                            queueTitle = _roomState.value?.queueTitle,
                        ),
                    )
                }
            }
        }
        return true
    }

    private fun rememberProtectedQueueTrack(
        track: TrackInfo,
        revision: Long,
    ): Boolean =
        synchronized(participationLock) {
            val addKey = "$revision:${track.id}"
            if (revision > 0L && !rememberedQueueAddKeys.add(addKey)) return@synchronized false
            val removedAtRevision = explicitlyRemovedQueueTrackRevisions[track.id]
            if (revision > 0L && removedAtRevision != null && revision <= removedAtRevision) {
                false
            } else {
                if (revision > 0L) explicitlyRemovedQueueTrackRevisions.remove(track.id)
                protectedQueueTracks += track
                true
            }
        }

    private fun mergeProtectedQueueTracks(queue: List<TrackInfo>): List<TrackInfo> {
        val protected = synchronized(participationLock) { protectedQueueTracks.toList() }
        if (protected.isEmpty()) return queue
        val present = queue.groupingBy { it.id }.eachCount().toMutableMap()
        val missing =
            protected.filter { track ->
                val count = present[track.id] ?: 0
                if (count > 0) {
                    present[track.id] = count - 1
                    false
                } else {
                    true
                }
            }
        return if (missing.isEmpty()) queue else queue + missing
    }

    private fun retainProtectedQueueTracks(queue: List<TrackInfo>) {
        synchronized(participationLock) {
            if (protectedQueueTracks.isEmpty()) return
            val protectedCounts = protectedQueueTracks.groupingBy { it.id }.eachCount().toMutableMap()
            val retained =
                queue.filter { track ->
                    val count = protectedCounts[track.id] ?: 0
                    if (count > 0) {
                        protectedCounts[track.id] = count - 1
                        true
                    } else {
                        false
                    }
                }
            protectedCounts.forEach { (trackId, missingCount) ->
                if (missingCount > 0) {
                    explicitlyRemovedQueueTrackRevisions[trackId] = revisionFilter.revision
                }
            }
            protectedQueueTracks.clear()
            protectedQueueTracks += retained
        }
    }

    private fun dropProtectedQueueTracks(tracks: List<TrackInfo>) {
        synchronized(participationLock) {
            tracks.forEach { track ->
                val index = protectedQueueTracks.indexOfFirst { it.id == track.id }
                if (index >= 0) protectedQueueTracks.removeAt(index)
                explicitlyRemovedQueueTrackRevisions[track.id] = revisionFilter.revision
            }
        }
    }

    private fun seedProtectedQueueTracks(queue: List<TrackInfo>) {
        synchronized(participationLock) {
            protectedQueueTracks.clear()
            protectedQueueTracks += queue
            explicitlyRemovedQueueTrackRevisions.clear()
            rememberedQueueAddKeys.clear()
        }
    }

    private fun clearProtectedQueueTracks() {
        synchronized(participationLock) {
            protectedQueueTracks.clear()
            explicitlyRemovedQueueTrackRevisions.clear()
            rememberedQueueAddKeys.clear()
        }
    }

    private fun pruneProtectedQueueTrackNowPlaying(
        trackId: String?,
        previousTrackId: String?,
    ) {
        if (trackId == null || trackId == previousTrackId) return
        synchronized(participationLock) {
            val index = protectedQueueTracks.indexOfFirst { it.id == trackId }
            if (index >= 0) protectedQueueTracks.removeAt(index)
        }
    }

    /**
     * Sends one floating room reaction. The icon shows locally right away as
     * unconfirmed; it only counts as delivered when the relay echoes it
     * back, and an old relay that rejects the message removes it again.
     * Returns false when not in a room, the kind is unknown, or reactions
     * are being sent faster than [REACTION_MIN_INTERVAL_MS].
     */
    fun sendReaction(kind: String): Boolean {
        if (!_isInRoom.value || !_roomAuthenticated.value || kind !in RoomReactions.all) return false
        val now = wallClockMs()
        if (now - lastReactionSentAtMs < REACTION_MIN_INTERVAL_MS) return false
        lastReactionSentAtMs = now
        val reactionId = "$now-${Random.nextLong().toString(radix = 16)}"
        addReaction(
            AuDuoReaction(
                reactionId = reactionId,
                fromUserId = _userId.value.orEmpty(),
                fromUsername = _username.value,
                kind = kind,
                sentAtMs = now,
                confirmed = false,
            ),
        )
        launchSend(MessageTypes.ROOM_REACTION, RoomReactionPayload(reactionId = reactionId, kind = kind))
        return true
    }

    private fun addReaction(reaction: AuDuoReaction) {
        _reactions.update { current -> (current + reaction).takeLast(MAX_REACTIONS_KEPT) }
        scope.launch {
            delay(REACTION_LIFETIME_MS.milliseconds)
            _reactions.update { current -> current.filterNot { it.reactionId == reaction.reactionId } }
        }
    }

    private fun handleRoomReaction(payload: RoomReactionPayload) {
        if (!_isInRoom.value || payload.kind !in RoomReactions.all) return
        val existing = _reactions.value.firstOrNull { it.reactionId == payload.reactionId }
        if (existing != null) {
            // Relay echo of our own reaction: the delivery confirmation.
            if (!existing.confirmed) {
                _reactions.update { current ->
                    current.map { reaction ->
                        if (reaction.reactionId == payload.reactionId) {
                            reaction.copy(
                                fromUserId = payload.fromUserId.ifBlank { reaction.fromUserId },
                                fromUsername = payload.fromUsername.ifBlank { reaction.fromUsername },
                                sentAtMs = payload.sentAtMs.takeIf { it > 0 } ?: reaction.sentAtMs,
                                confirmed = true,
                            )
                        } else {
                            reaction
                        }
                    }
                }
            }
            return
        }
        if (payload.fromUserId.isBlank() || payload.fromUserId == _userId.value) return
        addReaction(
            AuDuoReaction(
                reactionId = payload.reactionId.ifBlank { "${payload.sentAtMs}-${payload.fromUserId}" },
                fromUserId = payload.fromUserId,
                fromUsername = payload.fromUsername,
                kind = payload.kind,
                sentAtMs = payload.sentAtMs,
            ),
        )
    }

    /** Pins [username] as the favorite partner with the room code last shared with them. */
    fun setFavoritePartner(
        username: String,
        roomCode: String,
    ) {
        val partner = AuDuoPartner(username.trim(), sanitizeRoomCode(roomCode))
        if (partner.username.isBlank() || partner.roomCode.isBlank()) return
        _favoritePartner.value = partner
        Settings.shared.listenTogetherFavoritePartnerName = partner.username
        Settings.shared.listenTogetherFavoritePartnerRoomCode = partner.roomCode
    }

    fun clearFavoritePartner() {
        _favoritePartner.value = null
        Settings.shared.listenTogetherFavoritePartnerName = ""
        Settings.shared.listenTogetherFavoritePartnerRoomCode = ""
    }

    /** One-tap rejoin of the room last shared with [partner], without typing the code. */
    fun quickJoinPartner(partner: AuDuoPartner): Boolean = joinRoom(partner.roomCode)

    private fun readStoredPartner(favorite: Boolean): AuDuoPartner? {
        val username =
            if (favorite) {
                Settings.shared.listenTogetherFavoritePartnerName
            } else {
                Settings.shared.listenTogetherLastPartnerName
            }.trim()
        val roomCode =
            sanitizeRoomCode(
                if (favorite) {
                    Settings.shared.listenTogetherFavoritePartnerRoomCode
                } else {
                    Settings.shared.listenTogetherLastPartnerRoomCode
                },
            )
        return AuDuoPartner(username, roomCode).takeIf { it.username.isNotBlank() && it.roomCode.isNotBlank() }
    }

    /**
     * Remembers the most recent room partner automatically, so the favorite
     * card can offer one-tap rejoin even before the user pins anyone. The
     * favorite's room code follows the same partner into newer rooms.
     */
    private fun startPartnerMemory() {
        scope.launch {
            combine(_roomState, _userId) { state, selfUserId -> state to selfUserId }
                .collect { (state, selfUserId) ->
                    if (state == null || selfUserId == null) return@collect
                    val partner =
                        state.users.firstOrNull { it.userId != selfUserId && it.username.isNotBlank() }
                            ?: return@collect
                    val remembered = AuDuoPartner(partner.username.trim(), sanitizeRoomCode(state.roomCode))
                    if (remembered.roomCode.isBlank()) return@collect
                    if (_lastPartner.value != remembered) {
                        _lastPartner.value = remembered
                        Settings.shared.listenTogetherLastPartnerName = remembered.username
                        Settings.shared.listenTogetherLastPartnerRoomCode = remembered.roomCode
                    }
                    val favorite = _favoritePartner.value
                    if (favorite != null && favorite.username == remembered.username &&
                        favorite.roomCode != remembered.roomCode
                    ) {
                        setFavoritePartner(remembered.username, remembered.roomCode)
                    }
                }
        }
    }

    private fun rememberSuggestedBy(
        trackId: String,
        username: String?,
    ) {
        val name = username?.trim().orEmpty()
        if (trackId.isBlank() || name.isBlank()) return
        synchronized(participationLock) {
            if (queueSuggestedBy[trackId] != name) {
                queueSuggestedBy[trackId] = name
                // The cached upcoming queue was built without this name.
                upcomingQueueInput = null
            }
        }
    }

    private fun rememberQueueAttribution(
        queue: List<TrackInfo>,
        fallbackUsername: String? = null,
    ) {
        queue.forEach { track -> rememberSuggestedBy(track.id, track.suggestedBy ?: fallbackUsername) }
    }

    /**
     * Usernames mentioned as @name in [text] that match a current room
     * member, in order of appearance, without duplicates and never the
     * sender themself. Matching is case-insensitive and the name must end
     * at a word boundary, so @dandie2 does not mention dandie and an email
     * address does not mention anyone.
     */
    private fun parseChatMentions(text: String): List<String> {
        val members =
            _roomState.value?.users.orEmpty()
                .filter { it.userId != _userId.value && it.username.isNotBlank() }
                .sortedByDescending { it.username.length }
        if (members.isEmpty() || '@' !in text) return emptyList()
        val found = mutableListOf<Pair<Int, String>>()
        for (member in members) {
            val needle = "@" + member.username
            var from = 0
            while (true) {
                val index = text.indexOf(needle, from, ignoreCase = true)
                if (index < 0) break
                val before = text.getOrNull(index - 1)
                val after = text.getOrNull(index + needle.length)
                val boundaryBefore = before == null || !(before.isLetterOrDigit() || before == '_')
                val boundaryAfter = after == null || !(after.isLetterOrDigit() || after == '_')
                if (boundaryBefore && boundaryAfter) {
                    found.add(index to member.username)
                    break
                }
                from = index + 1
            }
        }
        return found.sortedBy { it.first }.map { it.second }.distinctBy { it.lowercase() }
    }

    /**
     * Sends a room chat message. Returns false when not in a room or the text is blank or
     * over [MAX_CHAT_TEXT_LENGTH]. The relay echoes the message back to the whole room,
     * including the sender, so the local list is only updated when the echo arrives.
     */
    fun sendChatMessage(
        text: String,
        replyTo: ListenTogetherChatMessage? = null,
    ): Boolean {
        val trimmed = text.trim()
        if (!_isInRoom.value || !_roomAuthenticated.value || trimmed.isBlank() ||
            trimmed.length > MAX_CHAT_TEXT_LENGTH
        ) {
            return false
        }
        // Pesan system tidak bisa dibalas; perlakukan seperti tanpa reply.
        val effectiveReplyTo = replyTo?.takeIf { !it.system }
        // Reply/edit/hapus dikirim sebagai penanda di teks chat yang
        // diteruskan relay apa adanya, jadi tidak perlu restart relay
        // yang lagi dipakai room aktif. Klien baru menerjemahkannya.
        val wireText =
            if (effectiveReplyTo == null) {
                trimmed
            } else {
                CHAT_REPLY_MARKER + effectiveReplyTo.messageId + CHAT_MARKER_SEP +
                    effectiveReplyTo.fromUsername.replace(CHAT_MARKER_SEP, " ").replace("\n", " ") +
                    CHAT_MARKER_SEP +
                    effectiveReplyTo.text.replace(CHAT_MARKER_SEP, " ").replace("\n", " ").take(120) +
                    "\n" + trimmed
            }
        val mentions = parseChatMentions(trimmed)
        if (wireText.length > MAX_CHAT_TEXT_LENGTH) return false
        val messageId = "${wallClockMs()}-${Random.nextLong().toString(radix = 16)}"
        // Show the bubble right away as SENDING. It only becomes SENT when the
        // relay echoes it back, so the UI never claims delivery it cannot prove.
        _chatMessages.update { current ->
            (
                current +
                    ListenTogetherChatMessage(
                        messageId = messageId,
                        fromUserId = _userId.value.orEmpty(),
                        fromUsername = _username.value,
                        text = trimmed,
                        sentAtMs = wallClockMs(),
                        status = ListenTogetherChatStatus.SENDING,
                        replyToId = effectiveReplyTo?.messageId,
                        replyToUsername = effectiveReplyTo?.fromUsername,
                        replyToText = effectiveReplyTo?.text?.take(120),
                        mentions = mentions,
                    )
            ).takeLast(MAX_CHAT_MESSAGES_KEPT)
        }
        launchSend(
            MessageTypes.CHAT_MESSAGE,
            ChatMessagePayload(messageId = messageId, text = wireText, mentions = mentions),
        )
        scope.launch {
            delay(CHAT_CONFIRM_TIMEOUT_MS.milliseconds)
            failPendingChatMessage(messageId, notify = true)
        }
        return true
    }

    /** Resends a FAILED chat bubble with a fresh id; the old bubble is replaced. */
    fun resendChatMessage(messageId: String): Boolean {
        val failed = _chatMessages.value.firstOrNull {
            it.messageId == messageId && it.status == ListenTogetherChatStatus.FAILED
        } ?: return false
        _chatMessages.update { current -> current.filterNot { it.messageId == messageId } }
        if (!sendChatMessage(failed.text, replyTo = failed.takeIf { it.replyToId != null }?.let {
                ListenTogetherChatMessage(
                    messageId = it.replyToId.orEmpty(),
                    fromUserId = "",
                    fromUsername = it.replyToUsername.orEmpty(),
                    text = it.replyToText.orEmpty(),
                    sentAtMs = 0L,
                )
            })) {
            _chatMessages.update { current -> (current + failed).takeLast(MAX_CHAT_MESSAGES_KEPT) }
            return false
        }
        return true
    }

    /** Edit pesan sendiri, tersinkron ke partner dengan tanda diedit. */
    fun editChatMessage(
        messageId: String,
        newText: String,
    ): Boolean {
        val trimmed = newText.trim()
        if (!_isInRoom.value || !_roomAuthenticated.value || trimmed.isBlank() ||
            trimmed.length > MAX_CHAT_TEXT_LENGTH
        ) {
            return false
        }
        val own =
            _chatMessages.value.firstOrNull {
                it.messageId == messageId && it.fromUserId == _userId.value && !it.system
            } ?: return false
        if (own.text == trimmed) return false
        val mentions = parseChatMentions(trimmed)
        _chatMessages.update { current ->
            current.map {
                if (it.messageId == messageId) {
                    it.copy(text = trimmed, edited = true, mentions = mentions)
                } else {
                    it
                }
            }
        }
        val markerId = "${wallClockMs()}-${Random.nextLong().toString(radix = 16)}"
        launchSend(
            MessageTypes.CHAT_MESSAGE,
            ChatMessagePayload(
                messageId = markerId,
                text = CHAT_EDIT_MARKER + messageId + "\n" + trimmed,
                mentions = mentions,
            ),
        )
        return true
    }

    /** Hapus pesan sendiri, tersinkron ke partner. */
    fun deleteChatMessage(messageId: String): Boolean {
        if (!_isInRoom.value || !_roomAuthenticated.value) return false
        val own =
            _chatMessages.value.firstOrNull {
                it.messageId == messageId && it.fromUserId == _userId.value && !it.system
            } ?: return false
        _chatMessages.update { current -> current.filterNot { it.messageId == own.messageId } }
        val markerId = "${wallClockMs()}-${Random.nextLong().toString(radix = 16)}"
        launchSend(
            MessageTypes.CHAT_MESSAGE,
            ChatMessagePayload(messageId = markerId, text = CHAT_DELETE_MARKER + messageId),
        )
        return true
    }

    /** Marks one still-unconfirmed chat bubble FAILED. Returns true when it changed. */
    private fun failPendingChatMessage(
        messageId: String,
        notify: Boolean,
    ): Boolean {
        var changed = false
        _chatMessages.update { current ->
            current.map { message ->
                if (message.messageId == messageId && message.status == ListenTogetherChatStatus.SENDING) {
                    changed = true
                    message.copy(status = ListenTogetherChatStatus.FAILED)
                } else {
                    message
                }
            }
        }
        if (changed && notify) emitFailure(ListenTogetherText.CHAT_SEND_FAILED)
        return changed
    }

    /** Fails every unconfirmed chat bubble, for example when the server rejects chat. */
    private fun failAllPendingChatMessages(notify: Boolean) {
        var changed = false
        _chatMessages.update { current ->
            current.map { message ->
                if (message.status == ListenTogetherChatStatus.SENDING) {
                    changed = true
                    message.copy(status = ListenTogetherChatStatus.FAILED)
                } else {
                    message
                }
            }
        }
        if (changed && notify) emitFailure(ListenTogetherText.CHAT_SEND_FAILED)
    }

    /** User-facing reconnect for the room banner; safe to tap while already connected. */
    fun reconnectRoom() {
        if (!_isInRoom.value) return
        val state = _connectionState.value
        if (state == ListenTogetherConnectionState.CONNECTED ||
            state == ListenTogetherConnectionState.CONNECTING ||
            state == ListenTogetherConnectionState.RECONNECTING
        ) {
            return
        }
        reconnectAttempts = 0
        reconnectJob?.cancel()
        reconnectJob = null
        connect()
    }

    private fun sendPendingSuggestions() {
        scope.launch {
            suggestionSendMutex.withLock {
                val pending = synchronized(participationLock) { outgoingSuggestions.values.toList() }
                for (suggestion in pending) {
                    if (_role.value != ListenTogetherRoomRole.GUEST || !_isInRoom.value || socket == null ||
                        authenticatedConnectionGeneration != connectionGeneration
                    ) {
                        return@withLock
                    }
                    val generation = connectionGeneration
                    if (synchronized(participationLock) {
                            outgoingSuggestions[suggestion.track.id] !== suggestion || suggestion.sentGeneration == generation
                        }
                    ) {
                        continue
                    }
                    if (!send(MessageTypes.SUGGEST_TRACK, SuggestTrackPayload(suggestion.track))) return@withLock
                    synchronized(participationLock) {
                        if (outgoingSuggestions[suggestion.track.id] === suggestion) {
                            if (ProtocolFeatures.SUGGESTION_ACK in serverFeatures) {
                                suggestion.sentGeneration = generation
                            } else {
                                outgoingSuggestions.remove(suggestion.track.id)
                            }
                        }
                    }
                }
            }
        }
    }

    fun sendSeek(positionMs: Long) {
        if (!_role.value.canManageRoom || !_isInRoom.value || applyingRemoteState) return
        launchPlaybackAction(
            PlaybackActionPayload(PlaybackActions.SEEK, playback.currentSong.value?.id, positionMs, hostSequence = nextHostSequence()),
        )
    }

    fun prepareQueueImport(
        title: String,
        songs: List<SongItem>,
    ) {
        _pendingQueueImport.value = PendingListenTogetherQueue(title, songs.distinctBy { it.id })
    }

    fun cancelQueueImport() {
        val pending = _pendingQueueImport.value ?: return
        val active = activeQueueImport.getAndUpdate { if (it?.owner === pending) null else it }
        if (active != null && active.owner === pending) {
            active.job.cancel()
        }
        _pendingQueueImport.update { if (it === pending) null else it }
    }

    fun addPendingQueueImport() {
        val pending = _pendingQueueImport.value ?: return
        scope.launch {
            when (_role.value) {
                ListenTogetherRoomRole.HOST -> pending.songs.forEach { playback.addToQueueFromRemote(it) }
                ListenTogetherRoomRole.CO_HOST -> {
                    pending.songs.forEach { rememberSuggestedBy(it.id, _username.value) }
                    publishRoomQueue(
                        _roomState.value?.queue.orEmpty() + pending.songs.map { it.toTrackInfo() },
                        action = PlaybackActions.QUEUE_ADD,
                    )
                }
                ListenTogetherRoomRole.GUEST -> pending.songs.forEach(::suggestTrack)
                ListenTogetherRoomRole.NONE -> return@launch
            }
            _pendingQueueImport.update { if (it === pending) null else it }
        }
    }

    fun replaceWithPendingQueueImport() {
        if (!_role.value.canManageRoom) return
        val pending = _pendingQueueImport.value ?: return
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                try {
                    if (pending.songs.isNotEmpty()) {
                        val selectedTrackId = playback.playQueueFromRemote(pending.songs, title = pending.title)
                        if (selectedTrackId == null || !awaitReady(selectedTrackId)) {
                            emitFailure(ListenTogetherText.TRACK_LOAD_FAILED)
                            return@launch
                        }
                        currentCoroutineContext().ensureActive()
                        if (!_role.value.canManageRoom || !_isInRoom.value) return@launch
                        playback.setPlayingFromRemote(true)
                        if (_role.value == ListenTogetherRoomRole.CO_HOST) {
                            // Sama seperti putar dari antrean: co-host
                            // menerbitkan ganti lagu + antrean barunya
                            // sendiri karena observer host tidak
                            // mengikuti pemutar co-host.
                            val first = pending.songs.first().toTrackInfo()
                            val remaining = pending.songs.drop(1).map { it.toTrackInfo() }
                            _roomState.value =
                                _roomState.value?.copy(
                                    currentTrack = first,
                                    isPlaying = true,
                                    position = 0L,
                                    lastUpdate = serverClock.serverTimeNow() ?: wallClockMs(),
                                    queue = remaining,
                                    queueTitle = pending.title,
                                )
                            sendPlaybackAction(
                                PlaybackActionPayload(
                                    action = PlaybackActions.CHANGE_TRACK,
                                    trackId = first.id,
                                    position = 0L,
                                    trackInfo = first,
                                    queue = remaining,
                                    queueTitle = pending.title,
                                    replaceQueue = true,
                                    capturedAtServerTime = serverClock.serverTimeNow(),
                                ),
                            )
                            sendPlaybackAction(
                                PlaybackActionPayload(
                                    PlaybackActions.PLAY,
                                    first.id,
                                    0L,
                                    hostSequence = nextHostSequence(),
                                    capturedAtServerTime = serverClock.serverTimeNow(),
                                ),
                            )
                        }
                    }
                    _pendingQueueImport.update { if (it === pending) null else it }
                } finally {
                    val active = activeQueueImport.value
                    if (active?.job === currentCoroutineContext()[Job]) activeQueueImport.compareAndSet(active, null)
                }
            }
        val active = QueueImportJob(pending, job)
        activeQueueImport.getAndUpdate { active }?.job?.cancel()
        job.start()
    }

    fun setUsername(value: String) {
        _username.value = value.trim()
        Settings.shared.listenTogetherUsername = _username.value
    }

    fun setServerUrl(value: String) {
        val normalized = value.trim().ifBlank { DEFAULT_SERVER_URL }
        if (!isAllowedListenTogetherServerUrl(normalized)) return
        synchronized(participationLock) {
            if (closed || normalized == _serverUrl.value) return
            val session = socket
            val connection = connectJob
            ++connectionGeneration
            socket = null
            connectJob = null
            pingJob?.cancel()
            pingJob = null
            cleanupRoom(clearSession = true)
            serverFeatures = emptySet()
            _voiceSignalingAvailable.value = false
            _roomReactionsAvailable.value = false
            requestTypes.clear()
            outstandingPings.clear()
            restartDelayMs = null
            relayOverrideUrl = null
            fallbackRelayTried = false
            _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
            _serverUrl.value = normalized
            Settings.shared.listenTogetherServerUrl = normalized
            session?.cancel()
            connection?.cancel()
        }
    }

    fun addCustomServer(value: String) {
        val normalized = value.trim()
        if (!isAllowedListenTogetherServerUrl(normalized)) return
        val values = parseSet(Settings.shared.listenTogetherCustomServers) + normalized
        Settings.shared.listenTogetherCustomServers = persistSet(values)
        _servers.value = buildServers()
        setServerUrl(normalized)
    }

    fun removeCustomServer(value: String) {
        val values = parseSet(Settings.shared.listenTogetherCustomServers).filterNot { it == value }.toSet()
        Settings.shared.listenTogetherCustomServers = persistSet(values)
        Settings.shared.listenTogetherServerMetadata = Json.encodeToString(customServerMetadata() - value)
        if (_serverUrl.value == value) setServerUrl(DEFAULT_SERVER_URL)
        _servers.value = buildServers()
    }

    fun updateCustomServerMetadata(
        url: String,
        name: String,
        operator: String,
    ): Boolean {
        if (_servers.value.none { it.url == url && it.isCustom } || name.isBlank() || operator.isBlank()) return false
        val metadata = customServerMetadata() + (url to ListenTogetherServerMetadata(name.trim(), operator.trim()))
        Settings.shared.listenTogetherServerMetadata = Json.encodeToString(metadata)
        _servers.value = buildServers()
        return true
    }

    fun setAutoApproveJoinRequests(enabled: Boolean) {
        if (_isInRoom.value && !_role.value.canManageRoom) return
        _autoApproveJoinRequests.value = enabled
        Settings.shared.listenTogetherAutoApproveJoinRequests = enabled
    }

    fun setAutoApproveSongSuggestions(enabled: Boolean) {
        if (_isInRoom.value && !_role.value.canManageRoom) return
        _autoApproveSongSuggestions.value = enabled
        Settings.shared.listenTogetherAutoApproveSongSuggestions = enabled
        Settings.shared.listenTogetherAutoApproveSongSuggestionsDefaultApplied = true
    }

    // Default tanpa acc: saran lagu tamu langsung masuk antrean.
    // Instalasi lama yang belum pernah menyentuh pengaturan ini
    // (nilainya masih default lama mati) dinyalakan sekali; sesudah
    // itu pilihan host sendiri yang berlaku.
    private fun initialAutoApproveSongSuggestions(): Boolean {
        if (!Settings.shared.listenTogetherAutoApproveSongSuggestionsDefaultApplied) {
            Settings.shared.listenTogetherAutoApproveSongSuggestionsDefaultApplied = true
            Settings.shared.listenTogetherAutoApproveSongSuggestions = true
            return true
        }
        return Settings.shared.listenTogetherAutoApproveSongSuggestions
    }

    fun setSyncHostVolume(enabled: Boolean) {
        if (_isInRoom.value && !_role.value.canManageRoom) return
        _syncHostVolume.value = enabled
        Settings.shared.listenTogetherSyncHostVolume = enabled
    }

    /**
     * Mic toggle from the room UI. The mic is off by default and only turns
     * on from this explicit call, after the UI has the microphone permission.
     * Turning it on without a voice engine, or against a relay that does not
     * advertise voice signaling, emits [ListenTogetherEvent.VoiceUnavailable]
     * and leaves the mic off instead of pretending it is live. Leaving the
     * room or losing the connection always turns the mic off again.
     */
    fun setVoiceMicEnabled(enabled: Boolean) {
        if (!_isInRoom.value) return
        if (enabled && (voiceEngine == null || !_voiceSignalingAvailable.value)) {
            _events.tryEmit(ListenTogetherEvent.VoiceUnavailable)
            return
        }
        scope.launch {
            // Toggle mic diserialisasi: nyala mati cepat tidak balapan
            // sampai keadaan akhir beda dari yang user tekan.
            voiceMicMutex.withLock {
            if (!_isInRoom.value) return@withLock
            val engine = voiceEngine
            if (enabled) {
                if (engine?.setMicrophoneEnabled(true) != true) {
                    // An engine that exists but could not start the mic
                    // (none connected, privacy settings, runtime failure)
                    // says so; VoiceUnavailable is for builds or relays
                    // without voice at all.
                    val micError = engine?.micError?.value
                    if (micError == null) {
                        _events.tryEmit(ListenTogetherEvent.VoiceUnavailable)
                    } else {
                        _events.tryEmit(
                            ListenTogetherEvent.Failure(
                                if (micError == AuDuoVoiceMicError.NO_MICROPHONE) {
                                    ListenTogetherText.VOICE_MIC_NOT_FOUND
                                } else {
                                    ListenTogetherText.VOICE_MIC_UNAVAILABLE
                                },
                            ),
                        )
                    }
                    return@withLock
                }
                _voiceMicEnabled.value = true
                broadcastVoiceState(true)
            } else {
                engine?.setMicrophoneEnabled(false)
                if (_voiceMicEnabled.value) {
                    _voiceMicEnabled.value = false
                    broadcastVoiceState(false)
                }
            }
            }
        }
    }

    /** Called by the room UI when the user refuses the microphone permission. */
    fun onVoiceMicPermissionDenied() {
        _events.tryEmit(ListenTogetherEvent.Failure(ListenTogetherText.VOICE_MIC_PERMISSION_DENIED))
    }

    /** WebRTC signaling for the voice engine: SDP offer, answer, ICE candidate. */
    fun sendVoiceOffer(
        targetUserId: String,
        sdp: String,
    ) = sendVoiceSignal(MessageTypes.VOICE_OFFER, targetUserId, sdp)

    fun sendVoiceAnswer(
        targetUserId: String,
        sdp: String,
    ) = sendVoiceSignal(MessageTypes.VOICE_ANSWER, targetUserId, sdp)

    fun sendVoiceIce(
        targetUserId: String,
        candidateJson: String,
    ) = sendVoiceSignal(MessageTypes.VOICE_ICE, targetUserId, candidateJson)

    private fun sendVoiceSignal(
        type: String,
        targetUserId: String,
        data: String,
    ) {
        if (!_isInRoom.value) return
        if (targetUserId.isBlank() || data.isBlank()) return
        if (data.encodeToByteArray().size > MAX_VOICE_SIGNAL_BYTES) return
        launchSend(type, VoiceSignalPayload(targetUserId = targetUserId, data = data))
    }

    private fun broadcastVoiceState(enabled: Boolean) {
        val userId = _userId.value ?: return
        launchSend(MessageTypes.VOICE_STATE, VoiceStatePayload(userId, enabled))
    }

    fun blockUser(username: String) {
        val updated = ListenTogetherModeration.add(username, _blockedUsernames.value)
        val added = updated != _blockedUsernames.value
        _blockedUsernames.value = updated
        Settings.shared.listenTogetherBlockedUsers = persistSet(_blockedUsernames.value)
        _pendingJoinRequests.value =
            _pendingJoinRequests.value.filterNot {
                ListenTogetherModeration.isBlocked(it.username, _blockedUsernames.value)
            }
        if (added) ContentUndoHints.request(ContentUndoPage.BLOCKED_USERS)
    }

    fun blockUser(user: UserInfo) {
        blockUser(user.username)
        if (_role.value == ListenTogetherRoomRole.HOST) kickUser(user.userId, RejectionReasons.BLOCKED_BY_HOST)
    }

    fun unblockUser(username: String) {
        _blockedUsernames.value = ListenTogetherModeration.remove(username, _blockedUsernames.value)
        Settings.shared.listenTogetherBlockedUsers = persistSet(_blockedUsernames.value)
    }

    fun roomLink(useParty: Boolean = false): String? = _roomState.value?.roomCode?.let { ShareUrls.party(it, useParty) }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun close() {
        val shouldClose =
            synchronized(participationLock) {
                if (closed) return@synchronized false
                closed = true
                true
            }
        if (!shouldClose) return
        val restorePlaybackSpeed = _isInRoom.value
        val session = socket
        socket = null
        ++connectionGeneration
        cleanupRoom(clearSession = false)
        _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
        val _ = runCatching { session?.cancel() }
        outgoing.close()
        voiceEngine?.close()
        managerJob.cancel()
        if (restorePlaybackSpeed) {
            callerScope.launch {
                playback.setPlaybackSpeedFromRemote(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))
            }
        }
    }

    private var restoredRoomCode: String? = null
    private val hostPublicationMutex = Mutex()
    private val participationLock = SynchronizedObject()

    @Volatile private var playbackParticipationAllowed = true

    init {
        scope.launch {
            snapshotFlow { Settings.shared.listenTogetherEnabled }.collect { enabled ->
                if (!enabled) disconnectIntegration()
            }
        }
        // Keep the voice engine's view of the room current: it pairs the
        // first two connected members and tears the call down when the
        // partner leaves or the room state clears.
        voiceEngine?.let { engine ->
            scope.launch {
                engine.diagnostics.collect { line ->
                    if (line.isNotBlank()) log(ListenTogetherLogLevel.INFO, line)
                }
            }
            scope.launch {
                combine(_roomState, _userId) { state, selfUserId ->
                    selfUserId to
                        state
                            ?.users
                            ?.filter { it.isConnected }
                            ?.map { it.userId }
                            .orEmpty()
                }.distinctUntilChanged()
                    .collect { (selfUserId, roomUserIds) ->
                        engine.updateRoomUsers(selfUserId, roomUserIds)
                    }
            }
        }
    }

    val hasActiveOrPendingRoom: Boolean
        get() =
            _isInRoom.value || hasPendingRoomRequest ||
                (hasPersistedSession && _connectionState.value != ListenTogetherConnectionState.ERROR) ||
                reconnectJob?.isActive == true

    val hasPendingRoomRequest: Boolean
        get() = pendingAction != null || awaitingRoomResponse

    val pendingRoomCode: String?
        get() = requestedRoomCode

    fun setPlaybackParticipationAllowed(allowed: Boolean): Boolean =
        synchronized(participationLock) {
            if (!allowed && hasActiveOrPendingRoom) return@synchronized false
            playbackParticipationAllowed = allowed
            true
        }

    fun publishHostPlaybackChange(
        trackChanged: Boolean,
        seekPositionMs: Long? = null,
    ) {
        scope.launch {
            publishHostPlayback(trackChanged)
            seekPositionMs?.let(::sendSeek)
        }
    }

    private fun startGuestRecoveryObserver() {
        scope.launch {
            combine(_role, _isInRoom, _connectionState) { role, inRoom, connection ->
                role.isRoomFollower && inRoom && connection == ListenTogetherConnectionState.CONNECTED
            }.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                var failedTrackId: String? = null
                var retryCount = 0
                combine(playback.readiness, _roomState.map { it?.currentTrack?.id }.distinctUntilChanged()) { readiness, trackId ->
                    trackId to (readiness == PlaybackReadiness.FAILED)
                }.distinctUntilChanged().collectLatest recovery@{ (trackId, failed) ->
                    if (trackId != failedTrackId) {
                        failedTrackId = trackId
                        retryCount = 0
                    }
                    if (!failed || trackId == null) return@recovery
                    while (retryCount < 3) {
                        delay(PLAYER_OBSERVER_INTERVAL_MS.milliseconds)
                        remotePlaybackJob?.join()
                        if (playback.readiness.value != PlaybackReadiness.FAILED) return@recovery
                        val state = _roomState.value ?: return@recovery
                        val track = state.currentTrack ?: return@recovery
                        retryCount++
                        startRemotePlayback(
                            track = track,
                            queue = state.queue,
                            position = state.position,
                            playing = state.isPlaying,
                            effectiveAtServerTime = state.lastUpdate,
                            barrier = false,
                        )
                    }
                }
            }
        }
    }

    /**
     * Records Duo plays for Recap Duo from room-state observations. Leaving
     * the room clears the state, which flushes the track in progress.
     */
    private fun startDuoPlayRecorder() {
        scope.launch {
            _roomState.collect { state ->
                val nowMs = wallClockMs()
                duoPlayTracker.onRoomState(state, nowMs, _username.value)?.let { record ->
                    onDuoPlay?.invoke(record)
                }
                duoSessionRecorder.onRoomState(state, nowMs, _username.value)?.let { recap ->
                    // Recap disimpan buat dibuka manual dari menu duo.
                    // Akhiri/keluar sesi tidak langsung menampilkannya.
                    _lastDuoRecap.value = recap
                    Settings.shared.listenTogetherLastDuoRecap = Json.encodeToString(recap)
                }
            }
        }
    }

    private fun startHostObserver() {
        scope.launch {
            combine(_role, _isInRoom, _connectionState) { role, inRoom, connection ->
                role == ListenTogetherRoomRole.HOST && inRoom && connection == ListenTogetherConnectionState.CONNECTED
            }.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                observeHostPlayback(
                    changes =
                        combine(
                            playback.currentSong,
                            playback.playing,
                            playback.queue,
                            playback.volume,
                            playback.connected,
                        ) { _, playing, _, _, _ -> playing },
                    intervalMs = PLAYER_OBSERVER_INTERVAL_MS,
                    publish = { publishHostPlayback() },
                )
            }
        }
    }

    /**
     * Co-host tidak dikunci playback-nya, tapi juga tidak menerbitkan
     * snapshot periodik seperti host (dua penerbit periodik akan balapan
     * posisi). Yang diterbitkan hanya perubahan lokal yang menyimpang dari
     * state room terakhir: play/pause, ganti lagu, atau ubah antrean dari
     * pemutar. Perubahan yang datang dari host sudah lebih dulu masuk
     * state room, jadi tidak ikut diterbitkan ulang sebagai echo.
     */
    private fun startCoHostObserver() {
        scope.launch {
            combine(_role, _isInRoom, _connectionState) { role, inRoom, connection ->
                role == ListenTogetherRoomRole.CO_HOST && inRoom &&
                    connection == ListenTogetherConnectionState.CONNECTED
            }.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                combine(
                    playback.currentSong,
                    playback.playing,
                    playback.queue,
                    playback.connected,
                ) { song, playing, _, connected -> Triple(song?.id, playing, connected) }
                    .distinctUntilChanged()
                    .collect {
                        if (_role.value != ListenTogetherRoomRole.CO_HOST || applyingRemoteState) {
                            return@collect
                        }
                        val state = _roomState.value ?: return@collect
                        val deviates =
                            playback.currentSong.value?.id != state.currentTrack?.id ||
                                playback.playing.value != state.isPlaying ||
                                currentUpcomingTrackInfo() != state.queue
                        if (deviates) publishHostPlayback()
                    }
            }
        }
    }

    private suspend fun publishHostPlayback(forceTrackChange: Boolean = false) =
        hostPublicationMutex.withLock {
            if (!_role.value.canManageRoom || !_isInRoom.value || applyingRemoteState) return@withLock
            val isCoHost = _role.value == ListenTogetherRoomRole.CO_HOST
            if (!playback.connected.value) return@withLock
            if (
                socket == null ||
                _connectionState.value != ListenTogetherConnectionState.CONNECTED ||
                authenticatedConnectionGeneration != connectionGeneration
            ) {
                return@withLock
            }
            if (abs(playback.playbackSpeed() - 1f) > 0.001f) playback.setPlaybackSpeedFromRemote(1f)
            val song = playback.currentSong.value
            val trackId = song?.id
            val instanceId = playback.playbackInstanceId()
            val playing = playback.playing.value
            val position = playback.currentPositionMs()
            // Sends below can wait on delivery, so the server must age the position from when it was read.
            val capturedAt = serverClock.serverTimeNow()
            val observedSequence = nextHostSequence()
            val positionBucket = position / 3_000L
            val previousTrackId = lastTrackId ?: _roomState.value?.currentTrack?.id
            pruneProtectedQueueTrackNowPlaying(trackId, previousTrackId)
            // Snapshot lokal host bisa belum memuat usulan member yang baru
            // disetujui relay. Gabung balik sebelum diterbitkan, terutama
            // pada change_track, biar antrean host tidak menimpa usulan itu.
            val upcoming = mergeProtectedQueueTracks(publishedUpcomingTrackInfo())
            // Lagu sebelum duo bisa di luar antrean duo. Sesudah habis,
            // pemutar lokal kadang tidak punya next walau tamu sudah
            // nambah lagu, jadi host lanjut sendiri ke antrean duo.
            val durationMs = playback.durationMs.value
            val roomQueue = _roomState.value?.queue.orEmpty()
            val nextDuoTrack = roomQueue.firstOrNull { it.id != trackId }
            if (!isCoHost && !playing && lastPlaying == true && trackId != null && durationMs > 0L &&
                position >= durationMs - 2_000L && nextDuoTrack != null
            ) {
                val key = "$trackId->${nextDuoTrack.id}"
                if (duoTransitionKey != key) {
                    duoTransitionKey = key
                    scope.launch {
                        delay(1_200L)
                        if (_role.value == ListenTogetherRoomRole.HOST && _isInRoom.value &&
                            playback.currentSong.value?.id == trackId && !playback.playing.value
                        ) {
                            val index = _roomState.value?.queue.orEmpty().indexOfFirst { it.id == nextDuoTrack.id }
                            if (index >= 0) playRoomQueueItem(index)
                        }
                    }
                }
            }
            _roomState.value =
                _roomState.value?.copy(
                    currentTrack = song?.toTrackInfo(),
                    isPlaying = playing,
                    position = position,
                    lastUpdate = serverClock.serverTimeNow() ?: wallClockMs(),
                    volume = playback.volume.value,
                    queue = upcoming,
                    queueTitle = playback.currentQueueTitle(),
                )
            if (trackId == null && previousTrackId != null) {
                if (sendPlaybackAction(
                        PlaybackActionPayload(
                            PlaybackActions.PAUSE,
                            previousTrackId,
                            position,
                            hostSequence = observedSequence,
                            capturedAtServerTime = capturedAt,
                        ),
                    )
                ) {
                    lastTrackId = null
                    lastTrackInstanceId = null
                    lastPlaying = false
                    lastPositionBucket = null
                }
            } else if (trackId != null &&
                (
                    trackId != lastTrackId || (instanceId != null && instanceId != lastTrackInstanceId) ||
                        (forceTrackChange && instanceId == null)
                )
            ) {
                if (
                    sendPlaybackAction(
                        PlaybackActionPayload(
                            action = PlaybackActions.CHANGE_TRACK,
                            trackId = trackId,
                            position = position,
                            trackInfo = song.toTrackInfo(),
                            queue = upcoming,
                            queueTitle = playback.currentQueueTitle(),
                            replaceQueue = true,
                            capturedAtServerTime = capturedAt,
                        ),
                    )
                ) {
                    lastQueueSnapshot = upcoming
                    lastTrackId = trackId
                    lastTrackInstanceId = instanceId
                    lastPositionBucket = null
                    // Kirim PLAY/PAUSE saat itu juga, jangan tunggu tick
                    // pengamat berikutnya: tamu menunggu di barrier dan
                    // transisi lagu terasa macet kalau PLAY telat.
                    if (
                        sendPlaybackAction(
                            PlaybackActionPayload(
                                if (playing) PlaybackActions.PLAY else PlaybackActions.PAUSE,
                                trackId,
                                position,
                                hostSequence = nextHostSequence(),
                                capturedAtServerTime = capturedAt,
                            ),
                        )
                    ) {
                        lastPlaying = playing
                    } else {
                        lastPlaying = null
                    }
                }
            }
            sendQueueSnapshot(upcoming)
            val volume = playback.volume.value
            if (!isCoHost && (lastVolume == null || abs(lastVolume!! - volume) > 0.01f)) {
                if (sendPlaybackAction(PlaybackActionPayload(PlaybackActions.SET_VOLUME, volume = volume))) {
                    lastVolume = volume
                }
            }
            if (trackId != null && lastPlaying != playing) {
                if (
                    sendPlaybackAction(
                        PlaybackActionPayload(
                            if (playing) PlaybackActions.PLAY else PlaybackActions.PAUSE,
                            trackId,
                            position,
                            hostSequence = observedSequence,
                            capturedAtServerTime = capturedAt,
                        ),
                    )
                ) {
                    lastPlaying = playing
                }
            } else if (!isCoHost && trackId != null && playing && lastPositionBucket != positionBucket) {
                if (
                    sendPlaybackAction(
                        PlaybackActionPayload(
                            PlaybackActions.PLAY,
                            trackId,
                            position,
                            hostSequence = observedSequence,
                            capturedAtServerTime = capturedAt,
                        ),
                    )
                ) {
                    lastPositionBucket = positionBucket
                }
            }
        }

    private fun publishedUpcomingTrackInfo(): List<TrackInfo> {
        val upcoming = currentUpcomingTrackInfo()
        if (upcoming !== publishedQueueInput) {
            publishedQueueInput = upcoming
            publishedQueue = publishableQueue(upcoming)
        }
        return publishedQueue
    }

    private fun currentUpcomingTrackInfo(): List<TrackInfo> {
        val snapshot = playback.currentQueueSnapshot()
        val queue = snapshot.displayedItems
        val currentId = playback.currentSong.value?.id
        val currentIndex = snapshot.currentIndex
        if (queue == upcomingQueueInput && currentId == upcomingCurrentId && currentIndex == upcomingCurrentIndex) {
            return upcomingTrackInfo
        }
        val index =
            currentIndex.takeIf { it in queue.indices && (currentId == null || queue[it].id == currentId) }
                ?: queue.indexOfFirst { it.id == currentId }
        upcomingQueueInput = queue
        upcomingCurrentId = currentId
        upcomingCurrentIndex = currentIndex
        // Antrean bareng tidak pernah nambah lagu otomatis: lagu hasil
        // radio/rekomendasi/auto-mix lokal tidak diterbitkan ke room.
        // Yang masuk antrean bareng hanya yang diminta eksplisit
        // (tambah lagu, usulan member, impor yang dikonfirmasi).
        upcomingTrackInfo =
            queue
                .drop(if (index >= 0) index + 1 else 0)
                .filterNot { it.queueSourceTitle.isRecommendationGeneratedQueueSource() }
                .map { it.toTrackInfo() }
        return upcomingTrackInfo
    }

    private suspend fun sendQueueSnapshot(queue: List<TrackInfo> = publishedUpcomingTrackInfo()) {
        val title = playback.currentQueueTitle()
        if (queue == lastQueueSnapshot && title == lastQueueTitle) return
        if (
            sendPlaybackAction(
                PlaybackActionPayload(
                    PlaybackActions.SYNC_QUEUE,
                    trackId = playback.currentSong.value?.id,
                    queue = queue,
                    queueTitle = title,
                ),
            )
        ) {
            lastQueueSnapshot = queue
            lastQueueTitle = title
        }
    }

    private fun startPing(session: DefaultClientWebSocketSession) {
        pingJob?.cancel()
        pingJob =
            scope.launch {
                while (socket === session) {
                    val pongTimedOut =
                        synchronized(participationLock) {
                            outstandingPings.values.firstOrNull()?.let { monotonicClockMs() - it.clientTime >= PONG_TIMEOUT_MS } == true
                        }
                    if (pongTimedOut) {
                        log(ListenTogetherLogLevel.WARNING, presentationText.text(ListenTogetherText.CONNECTION_FAILED))
                        session.cancel()
                        return@launch
                    }
                    send(MessageTypes.PING, pingPayload())
                    val interval =
                        if (serverClock.sampleCount() < INITIAL_CLOCK_SAMPLE_COUNT) {
                            INITIAL_PING_INTERVAL_MS
                        } else {
                            STEADY_PING_INTERVAL_MS
                        }
                    delay(interval.milliseconds)
                }
            }
    }

    private fun pingPayload(): PingPayload {
        val ping = buildPingPayload()
        synchronized(participationLock) {
            outstandingPings[ping.sequence] =
                OutstandingPing(
                    ping.clientTime,
                    ping.position.takeIf { ping.hasPosition },
                    ping.positionCapturedAtServerTime,
                    playbackGeneration,
                )
            if (outstandingPings.size > MAX_TRACKED_REQUESTS) outstandingPings.remove(outstandingPings.keys.first())
        }
        return ping
    }

    private fun buildPingPayload(): PingPayload {
        val ping = PingPayload(monotonicClockMs(), ++pingSequence)
        val state = _roomState.value
        if (!_role.value.isRoomFollower || !_isInRoom.value || state == null) return ping
        val withCanary =
            if (ProtocolFeatures.DESYNC_CANARY in serverFeatures) {
                ping.copy(hasStateHash = true, stateHash = roomStateHash(playback.currentSong.value?.id, currentUpcomingTrackInfo()))
            } else {
                ping
            }
        val serverNow = serverClock.serverTimeNow()
        val settled = loadingTrackId == null && pendingBarrier == null && hasLoadedRoomTrack && driftJob?.isActive != true
        if (ProtocolFeatures.DRIFT_REPORT !in serverFeatures || serverNow == null || !settled || !state.isPlaying) return withCanary
        return withCanary.copy(
            hasPosition = true,
            trackId = playback.currentSong.value?.id,
            position = playback.currentPositionMs(),
            positionCapturedAtServerTime = serverNow,
        )
    }

    private fun nextHostSequence(): Long = synchronized(participationLock) { ++hostSequence }

    private suspend fun sendPendingAction() {
        val action = pendingAction
        val delivered =
            when {
                action is PendingAction.Create -> send(MessageTypes.CREATE_ROOM, CreateRoomPayload(_username.value))
                action is PendingAction.Join -> send(MessageTypes.JOIN_ROOM, JoinRoomPayload(action.roomCode, _username.value))
                // Sesi yang sengaja diputus user tidak dihidupkan lagi cuma
                // buat melihat daftar room publik.
                sessionToken != null && !sessionReconnectSuppressed ->
                    send(MessageTypes.RECONNECT, ReconnectPayload(sessionToken!!))

                else -> true
            }
        if (delivered && pendingAction == action) {
            synchronized(participationLock) {
                if (pendingAction == action) {
                    pendingAction = null
                    awaitingRoomResponse = action != null
                    _joinRequestSubmitted.value = action is PendingAction.Join
                }
            }
        }
        if (pendingPublicRoomsRequest && socket != null &&
            send(MessageTypes.LIST_PUBLIC_ROOMS)
        ) {
            pendingPublicRoomsRequest = false
        }
    }

    private fun startRoomRequestTimeout(requestGeneration: Long) {
        synchronized(participationLock) {
            roomRequestTimeoutJob?.cancel()
            _roomRequestPending.value = true
        }
        roomRequestTimeoutJob =
            scope.launch {
                delay(roomRequestTimeoutMs.coerceAtLeast(1L).milliseconds)
                val (session, connection, reconnect) =
                    synchronized(participationLock) {
                        if (roomRequestGeneration != requestGeneration || !hasPendingRoomRequest) {
                            return@launch
                        }
                        val expiredSession = socket
                        val expiredConnection = connectJob
                        val expiredReconnect = reconnectJob
                        socket = null
                        connectJob = null
                        reconnectJob = null
                        ++connectionGeneration
                        pendingAction = null
                        _joinRequestPending.value = false
                        _joinRequestSubmitted.value = false
                        awaitingRoomResponse = false
                        _roomRequestPending.value = false
                        requestedRoomCode = null
                        roomRequestTimeoutJob = null
                        ++roomRequestGeneration
                        _connectionState.value = ListenTogetherConnectionState.ERROR
                        Triple(expiredSession, expiredConnection, expiredReconnect)
                    }
                session?.cancel()
                withTimeoutOrNull(SEND_TIMEOUT_MS.milliseconds) { reconnect?.cancelAndJoin() }
                withTimeoutOrNull(SEND_TIMEOUT_MS.milliseconds) { connection?.cancelAndJoin() }
                emitFailure(ListenTogetherText.CONNECTION_FAILED)
            }
    }

    private fun handleDisconnect(generation: Long) {
        synchronized(participationLock) {
            if (generation != connectionGeneration || closed) return
            socket = null
            authenticatedConnectionGeneration = -1L
            _roomAuthenticated.value = false
            pingJob?.cancel()
            pingJob = null
            cancelDrift()
            cancelRemotePlayback()
            _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
            if (awaitingRoomResponse && requestedRoomCode != null) {
                pendingAction = PendingAction.Join(requestedRoomCode!!)
                awaitingRoomResponse = false
                _joinRequestSubmitted.value = false
            }
            val shouldReconnect =
                (sessionToken != null && !sessionReconnectSuppressed) || _isInRoom.value || pendingAction != null
            if (!shouldReconnect) {
                val publicRoomsOnly = pendingPublicRoomsRequest && !_isInRoom.value && pendingAction == null
                pendingPublicRoomsRequest = false
                clearRoomRequest()
                if (publicRoomsOnly) {
                    // Gagal memuat daftar room publik bukan kegagalan room:
                    // diam saja, UI bisa meminta lagi.
                    _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
                } else {
                    _connectionState.value = ListenTogetherConnectionState.ERROR
                    emitFailure(ListenTogetherText.CONNECTION_FAILED)
                }
                return
            }
            if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
                if (sessionReconnectRejected) cleanupRoom(clearSession = true)
                _connectionState.value = ListenTogetherConnectionState.ERROR
                emitFailure(ListenTogetherText.CONNECTION_FAILED)
                return
            }
            val announcedDelay = restartDelayMs
            restartDelayMs = null
            if (announcedDelay == null) reconnectAttempts++
            // Fallback relay cadangan, hanya untuk server bawaan Audici dan
            // sekali per episode supaya tidak loop pindah-pindah.
            // - Buat/gabung room baru: relay utama gagal sekali, langsung coba
            //   cadangan (room memang belum ada di mana pun).
            // - Sudah di dalam room: coba relay asal room dulu sampai
            //   FALLBACK_AFTER_RECONNECT_ATTEMPTS kali. Sesudah itu host membuat
            //   room BARU di cadangan (kode baru, harus dibagikan ulang) dan tamu
            //   mencoba gabung kode yang sama di cadangan; sesi lama dibuang
            //   karena tokennya tidak dikenal relay cadangan.
            val fallbackAvailable =
                _serverUrl.value == DEFAULT_SERVER_URL && !fallbackRelayTried &&
                    connectionServerUrl == DEFAULT_SERVER_URL
            if (fallbackAvailable && pendingAction != null && !_isInRoom.value) {
                fallbackRelayTried = true
                relayOverrideUrl = FALLBACK_SERVER_URL
                emitNotice(ListenTogetherText.FALLBACK_RELAY)
            } else if (fallbackAvailable && _isInRoom.value &&
                reconnectAttempts >= FALLBACK_AFTER_RECONNECT_ATTEMPTS
            ) {
                fallbackRelayTried = true
                relayOverrideUrl = FALLBACK_SERVER_URL
                val wasHost = _role.value == ListenTogetherRoomRole.HOST
                val oldRoomCode = _roomState.value?.roomCode ?: restoredRoomCode
                sessionToken = null
                _persistedRoomSession.value = false
                _persistedRoomCode.value = null
                if (sessionPersistenceEnabled) Settings.shared.listenTogetherDesktopSession = ""
                pendingAction =
                    if (wasHost || oldRoomCode.isNullOrBlank()) {
                        PendingAction.Create
                    } else {
                        PendingAction.Join(oldRoomCode)
                    }
                awaitingRoomResponse = false
                _joinRequestSubmitted.value = false
                _joinRequestPending.value = pendingAction is PendingAction.Join
                requestedRoomCode = (pendingAction as? PendingAction.Join)?.roomCode
                emitNotice(ListenTogetherText.FALLBACK_RELAY_NEW_ROOM)
            }
            val attempt = reconnectAttempts.coerceAtLeast(1)
            val delayMs = (announcedDelay ?: reconnectDelayMillis(attempt)).coerceAtLeast(0L)
            _connectionState.value = ListenTogetherConnectionState.RECONNECTING
            _events.tryEmit(ListenTogetherEvent.Reconnecting(attempt, MAX_RECONNECT_ATTEMPTS))
            reconnectJob?.cancel()
            reconnectJob =
                scope.launch {
                    delay(delayMs.milliseconds)
                    connect()
                }
        }
    }

    internal suspend fun handleBinary(
        data: ByteArray,
        expectedConnectionGeneration: Long? = null,
    ) {
        if (!Settings.shared.listenTogetherEnabled) return
        val generation = expectedConnectionGeneration ?: connectionGeneration
        if (generation != connectionGeneration) return
        val decoded =
            try {
                withContext(codecDispatcher) { codec.decodeEnvelope(data) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                log(ListenTogetherLogLevel.WARNING, "Invalid protocol envelope")
                return
            }
        if (generation != connectionGeneration) return
        val type = decoded.type
        val payload =
            try {
                withContext(codecDispatcher) { codec.decodePayload(type, decoded.payload) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                log(ListenTogetherLogLevel.WARNING, "Invalid protocol payload")
                return
            }
        if (generation != connectionGeneration || !Settings.shared.listenTogetherEnabled) return
        val requestType = takeRequestType(decoded.requestId)
        val suggestedTrackId = synchronized(participationLock) { suggestionRequests.remove(decoded.requestId) }
        val decidedSuggestionId = synchronized(participationLock) { suggestionDecisionRequests.remove(decoded.requestId) }
        when (type) {
            MessageTypes.ACK -> {
                if (decidedSuggestionId != null) {
                    rememberDecidedSuggestion(decidedSuggestionId)
                    _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == decidedSuggestionId }
                    val automatic = synchronized(participationLock) { autoApprovingSuggestions.remove(decidedSuggestionId) }
                    if (automatic != null && requestType == MessageTypes.APPROVE_SUGGESTION &&
                        _role.value.canManageRoom && _isInRoom.value
                    ) {
                        _events.emit(ListenTogetherEvent.SuggestionAutoApproved(automatic))
                    }
                }
            }

            MessageTypes.SERVER_RESTARTING -> {
                val restart = payload as? ServerRestartingPayload ?: return
                val eta = restart.etaMs.coerceIn(0L, 60_000L)
                restartDelayMs = eta + Random.nextLong(eta / 2 + 1)
                log(ListenTogetherLogLevel.INFO, "Server restarting; reconnecting in ${restartDelayMs}ms")
            }

            MessageTypes.SUGGESTION_SUBMITTED -> {
                if (payload is SuggestionSubmittedPayload && _role.value.isRoomFollower) {
                    synchronized(participationLock) { outgoingSuggestions.remove(payload.trackInfo.id) }
                    // A resubmission after a lost decision gets a new ID; drop the stale entry for the same track.
                    _submittedSuggestions.value = _submittedSuggestions.value.filterValues { it.id != payload.trackInfo.id } +
                        (payload.suggestionId to payload.trackInfo)
                    emitNotice(ListenTogetherText.SUGGESTION_SUBMITTED)
                }
            }

            MessageTypes.CHAT_MESSAGE -> {
                handleChatMessage(payload as? ChatMessagePayload ?: return)
            }

            MessageTypes.ROOM_REACTION -> {
                handleRoomReaction(payload as? RoomReactionPayload ?: return)
            }

            MessageTypes.PUBLIC_ROOMS -> {
                _publicRooms.value = (payload as? PublicRoomsPayload ?: return).rooms
            }

            MessageTypes.ROOM_PRIVACY_CHANGED -> {
                _roomPrivacy.value = payload as? RoomPrivacyPayload ?: return
            }

            MessageTypes.SET_CO_HOST, MessageTypes.CO_HOST_CHANGED -> {
                handleCoHostChanged(payload as? SetCoHostPayload ?: return)
            }

            MessageTypes.ROOM_CREATED -> {
                handleRoomCreated(payload as? RoomCreatedPayload ?: return)
            }

            MessageTypes.JOIN_REQUEST -> {
                handleJoinRequest(payload as? JoinRequestPayload ?: return)
            }

            MessageTypes.JOIN_APPROVED -> {
                handleJoinApproved(payload as? JoinApprovedPayload ?: return)
            }

            MessageTypes.JOIN_REJECTED -> {
                if (claimRoomRequest()) {
                    emitFailure(ListenTogetherText.JOIN_REJECTED, (payload as? JoinRejectedPayload)?.reason)
                    disconnectIfIdle()
                }
            }

            MessageTypes.USER_JOINED -> {
                handleUserJoined(payload as? UserJoinedPayload ?: return)
            }

            MessageTypes.USER_LEFT -> {
                handleUserLeft(payload as? UserLeftPayload ?: return)
            }

            MessageTypes.HOST_CHANGED -> {
                handleHostChanged(payload as? HostChangedPayload ?: return)
            }

            MessageTypes.SYNC_PLAYBACK -> {
                handlePlaybackAction(payload as? PlaybackActionPayload ?: return)
            }

            MessageTypes.SYNC_STATE -> {
                handleSyncState(payload as? SyncStatePayload ?: return)
            }

            MessageTypes.PONG -> {
                handlePong(payload as? PongPayload ?: return)
            }

            MessageTypes.BUFFER_WAIT -> {
                if (payload is BufferWaitPayload) {
                    log(ListenTogetherLogLevel.DEBUG, presentationText.text(ListenTogetherText.BUFFER_WAIT))
                }
            }

            MessageTypes.BUFFER_COMPLETE -> {
                if (payload is BufferCompletePayload) completeBarrier(payload.trackId)
            }

            MessageTypes.RECONNECTED -> {
                handleReconnected(payload as? ReconnectedPayload ?: return)
            }

            MessageTypes.USER_RECONNECTED -> {
                val reconnected = payload as? UserReconnectedPayload ?: return
                updateConnected(reconnected, true)
                maybeHandBackHost(reconnected.userId)
            }

            MessageTypes.USER_DISCONNECTED -> {
                updateConnected(payload as? UserDisconnectedPayload ?: return, false)
            }

            MessageTypes.SUGGESTION_RECEIVED -> {
                handleSuggestion(payload as? SuggestionReceivedPayload ?: return)
            }

            MessageTypes.SUGGESTION_APPROVED -> {
                if (payload is SuggestionApprovedPayload) {
                    rememberDecidedSuggestion(payload.suggestionId)
                    rememberSuggestedBy(payload.trackInfo.id, payload.trackInfo.suggestedBy)
                    val autoApproved = synchronized(participationLock) { autoApprovingSuggestions.remove(payload.suggestionId) }
                    val approvedSuggestion =
                        autoApproved ?: _pendingSuggestions.value.firstOrNull { it.id == payload.suggestionId }
                    if (approvedSuggestion != null && _role.value.canManageRoom && _isInRoom.value) {
                        _events.emit(ListenTogetherEvent.SuggestionAutoApproved(approvedSuggestion))
                    }
                    if (payload.suggestionId in _submittedSuggestions.value) {
                        _submittedSuggestions.value -= payload.suggestionId
                        emitNotice(ListenTogetherText.SUGGESTION_APPROVED)
                    }
                    _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId }
                }
            }

            MessageTypes.SUGGESTION_REJECTED -> {
                if (payload is SuggestionRejectedPayload) {
                    rememberDecidedSuggestion(payload.suggestionId)
                    synchronized(participationLock) { autoApprovingSuggestions.remove(payload.suggestionId) }
                    if (payload.suggestionId in _submittedSuggestions.value) {
                        _submittedSuggestions.value -= payload.suggestionId
                        emitNotice(ListenTogetherText.SUGGESTION_REJECTED)
                    }
                    _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId }
                }
            }

            MessageTypes.KICKED -> {
                val reason = (payload as? KickedPayload)?.reason
                cleanupRoom(clearSession = true)
                emitFailure(ListenTogetherText.KICKED, reason)
            }

            MessageTypes.ERROR -> {
                val error = payload as? ErrorPayload ?: return
                if (decidedSuggestionId != null) {
                    if (error.code == "suggestion_not_found") {
                        // Pengelola lain sudah memutuskan usulan ini, atau
                        // keputusan kita sebelumnya sudah sampai relay.
                        // Ini bukan error server buat user dan tidak boleh
                        // memicu reconnect yang mengirim usulan itu lagi.
                        rememberDecidedSuggestion(decidedSuggestionId)
                        synchronized(participationLock) { autoApprovingSuggestions.remove(decidedSuggestionId) }
                        _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == decidedSuggestionId }
                        log(ListenTogetherLogLevel.WARNING, "$requestType already decided: ${error.code}")
                        return
                    }
                    synchronized(participationLock) {
                        // Error sementara: pertahankan niat auto-approve
                        // supaya kiriman ulang relay bisa retry sekali,
                        // bukan hilang atau berputar tanpa henti.
                        suggestionDecisionAttempts.remove(decidedSuggestionId)
                    }
                }
                if (suggestedTrackId != null) {
                    synchronized(participationLock) { outgoingSuggestions.remove(suggestedTrackId) }
                    if (error.code == "duplicate_suggestion") {
                        emitNotice(ListenTogetherText.SUGGESTION_SUBMITTED)
                        return
                    }
                }
                if (error.code == "suggestion_not_found" || error.code == "duplicate_suggestion") {
                    log(ListenTogetherLogLevel.WARNING, "$requestType ignored: ${error.code}")
                    return
                }
                if (requestType == MessageTypes.ROOM_REACTION) {
                    // Relay lama belum kenal room_reaction: buang reaksi lokal
                    // yang belum terkonfirmasi, room tetap jalan.
                    log(ListenTogetherLogLevel.WARNING, "Room reaction rejected: ${error.code}")
                    _reactions.update { current ->
                        current.filterNot { !it.confirmed && it.fromUserId == _userId.value }
                    }
                    return
                }
                if (requestType == MessageTypes.CHAT_MESSAGE) {
                    // Chat ditolak server (relay lama belum kenal chat_message, pesan
                    // tidak valid, atau sebab lain): tandai gelembungnya gagal dan
                    // beri pesan manusiawi, jangan tampilkan teks mentah server dan
                    // jangan putuskan room.
                    log(ListenTogetherLogLevel.WARNING, "Room chat rejected: ${error.code}")
                    failAllPendingChatMessages(notify = true)
                    return
                }
                if (isBackgroundRequestError(requestType, error)) {
                    log(ListenTogetherLogLevel.WARNING, "$requestType rejected: ${error.code}")
                    if (error.code == "sync_rate_limited") {
                        scope.launch {
                            delay(SYNC_RETRY_DELAY_MS.milliseconds)
                            requestSync()
                        }
                    }
                    return
                }
                val joinCode = requestedRoomCode ?: (pendingAction as? PendingAction.Join)?.roomCode
                if (error.code == "room_not_found" && joinCode != null && !_isInRoom.value &&
                    _serverUrl.value == DEFAULT_SERVER_URL && !crossRelayJoinTried
                ) {
                    // Ruang bisa hidup di relay satunya: host di VPS, tamu
                    // kebawa fallback ke Koyeb (atau sebaliknya). Coba relay
                    // lain dulu sebelum menyerah, sekali saja.
                    crossRelayJoinTried = true
                    val otherRelay =
                        if (connectionServerUrl == FALLBACK_SERVER_URL) DEFAULT_SERVER_URL else FALLBACK_SERVER_URL
                    log(
                        ListenTogetherLogLevel.WARNING,
                        "Room not found on $connectionServerUrl, trying other relay for join",
                    )
                    val session = socket
                    val connection = connectJob
                    synchronized(participationLock) {
                        relayOverrideUrl = otherRelay
                        fallbackRelayTried = true
                        pendingAction = PendingAction.Join(joinCode)
                        awaitingRoomResponse = false
                        _joinRequestPending.value = true
                        _joinRequestSubmitted.value = false
                        requestedRoomCode = joinCode
                        socket = null
                        connectJob = null
                        ++connectionGeneration
                        pingJob?.cancel()
                        pingJob = null
                        reconnectAttempts = 0
                    }
                    session?.cancel()
                    connection?.cancel()
                    connect()
                    return
                }
                if (sessionToken != null &&
                    (error.code == "session_not_found" || error.code == "session_expired" ||
                        (error.code == "room_not_found" && joinCode == null))
                ) {
                    // Sesi lama ruangnya sudah mati: berhenti mencoba,
                    // bersihkan sesi, kasih tahu user bisa buat baru.
                    sessionReconnectRejected = true
                    val session = socket
                    val connection = connectJob
                    synchronized(participationLock) {
                        socket = null
                        connectJob = null
                        ++connectionGeneration
                        pingJob?.cancel()
                        pingJob = null
                        reconnectJob?.cancel()
                        reconnectJob = null
                        reconnectDeadlineJob?.cancel()
                        reconnectDeadlineJob = null
                    }
                    cleanupRoom(clearSession = true)
                    _connectionState.value = ListenTogetherConnectionState.DISCONNECTED
                    session?.cancel()
                    connection?.cancel()
                    log(ListenTogetherLogLevel.WARNING, "Old session gone: ${error.code}")
                    emitFailure(ListenTogetherText.SESSION_GONE)
                } else {
                    val failedRoomRequest = hasPendingRoomRequest
                    if (
                        error.code == "user_not_found" ||
                        error.code == "session_not_found" ||
                        error.code == "session_expired" ||
                        error.code == "room_not_found" ||
                        error.code == "not_in_room" ||
                        error.message == "User not found in room" ||
                        error.message == "You are not in a room"
                    ) {
                        cleanupRoom(clearSession = true)
                    } else {
                        clearRoomRequest()
                    }
                    val key =
                        when (error.code) {
                            "queue_too_large" -> ListenTogetherText.QUEUE_TOO_LARGE
                            "room_not_found", "invalid_room_code", "not_in_room", "user_not_found" ->
                                ListenTogetherText.ROOM_NOT_FOUND

                            "room_full", "max_members", "room_is_full" -> ListenTogetherText.ROOM_FULL
                            "session_not_found", "session_expired" -> ListenTogetherText.SESSION_GONE
                            else -> ListenTogetherText.SERVER_ERROR
                        }
                    // Raw server text goes to the log only, never to the user.
                    log(ListenTogetherLogLevel.WARNING, "Server rejected $requestType: ${error.code} ${error.message}")
                    emitFailure(key)
                    if (failedRoomRequest || !hasPersistedSession) {
                        disconnectIfIdle()
                    } else if (!_roomAuthenticated.value) {
                        socket?.cancel()
                        connectJob?.cancel()
                    }
                }
            }

            MessageTypes.SERVER_CAPABILITIES -> {
                val capabilities = payload as? ServerCapabilities ?: return
                _voiceSignalingAvailable.value = ProtocolFeatures.VOICE_SIGNALING in capabilities.features
                _roomReactionsAvailable.value = ProtocolFeatures.ROOM_REACTIONS in capabilities.features
                if (capabilities.supportsProtobuf) {
                    codec.compressionEnabled = capabilities.supportsCompression
                } else {
                    log(ListenTogetherLogLevel.ERROR, "Server protocol became incompatible")
                    val session = socket
                    socket = null
                    ++connectionGeneration
                    _roomAuthenticated.value = false
                    pingJob?.cancel()
                    clearRoomRequest()
                    _connectionState.value = ListenTogetherConnectionState.ERROR
                    emitFailure(ListenTogetherText.CONNECTION_FAILED)
                    val _ =
                        runCatching {
                            session?.close(CloseReason(CloseReason.Codes.PROTOCOL_ERROR, "Protobuf support required"))
                        }
                }
            }

            MessageTypes.VOICE_OFFER, MessageTypes.VOICE_ANSWER, MessageTypes.VOICE_ICE -> {
                val signal = payload as? VoiceSignalPayload ?: return
                if (signal.fromUserId.isBlank() || signal.fromUserId == _userId.value) return
                voiceEngine?.onVoiceSignal(type, signal.fromUserId, signal.data)
                _events.emit(ListenTogetherEvent.VoiceSignalReceived(type, signal.fromUserId, signal.data))
            }

            MessageTypes.VOICE_STATE -> {
                val state = payload as? VoiceStatePayload ?: return
                if (state.userId.isBlank() || state.userId == _userId.value) return
                _peerVoiceMic.value = _peerVoiceMic.value + (state.userId to state.micEnabled)
            }
        }
    }

    private fun handleChatMessage(payload: ChatMessagePayload) {
        if (!_isInRoom.value) return
        if (payload.text.isBlank() || payload.text.length > MAX_CHAT_TEXT_LENGTH) return
        // Putar ulang riwayat sesudah reconnect bisa membawa chat dari
        // sebelum kita join room (host sudah ngobrol duluan). Chat itu
        // bukan riwayat kita: jangan tampilkan. joinedAtMs kita dari
        // snapshot relay dan sentAtMs sama-sama epoch server.
        val selfJoinedAtMs =
            _roomState.value?.users?.firstOrNull { it.userId == _userId.value }?.joinedAtMs ?: 0L
        if (selfJoinedAtMs > 0L && payload.sentAtMs in 1 until selfJoinedAtMs - 2_000L &&
            payload.fromUserId != _userId.value
        ) {
            return
        }
        // Pesan system dari relay tampil apa adanya: tidak pernah kena
        // penanda reply/edit/hapus maupun penanda internal lain.
        if (payload.system) {
            val systemMessage =
                ListenTogetherChatMessage(
                    messageId = payload.messageId,
                    fromUserId = payload.fromUserId,
                    fromUsername = payload.fromUsername,
                    text = payload.text,
                    sentAtMs = payload.sentAtMs,
                    mentions = payload.mentions,
                    system = true,
                    systemKind = payload.systemKind,
                )
            _chatMessages.update { current ->
                if (current.any {
                        (systemMessage.messageId.isNotBlank() &&
                            it.messageId == systemMessage.messageId) ||
                            (it.system && it.fromUserId == systemMessage.fromUserId &&
                                it.sentAtMs == systemMessage.sentAtMs &&
                                it.systemKind == systemMessage.systemKind)
                    }
                ) {
                    current
                } else {
                    // Riwayat putar ulang masuk di urutan waktunya di atas,
                    // bukan nempel di bawah pesan yang lebih baru.
                    (current + systemMessage)
                        .sortedBy { it.sentAtMs }
                        .takeLast(MAX_CHAT_MESSAGES_KEPT)
                }
            }
            return
        }
        // Penanda putar antrean dari tamu versi lama diabaikan: putar dari
        // antrean hanya host, jangan tampilkan sebagai gelembung.
        if (payload.text.startsWith(CHAT_PLAY_QUEUE_MARKER)) return
        // Penanda host asli minta peran host balik sesudah reconnect.
        // Host sementara menyerahkan peran lewat transfer_host; antrean
        // dan lagu yang lagi jalan tidak disentuh.
        if (payload.text.startsWith(CHAT_RECLAIM_HOST_MARKER)) {
            maybeHandBackHost(payload.fromUserId)
            return
        }
        // Penanda naikkan urutan antrean dari tamu: host menerapkan ke
        // antrean kanonis lalu menyiarkannya, jadi urutan di HP tamu
        // beneran berpengaruh di host. Indeks dan id lagu harus cocok
        // dengan antrean sekarang biar tidak salah lagu; kalau sudah
        // tidak cocok, host menerbitkan ulang antrean sekarang buat
        // meluruskan tampilan tamu.
        if (payload.text.startsWith(CHAT_MOVE_QUEUE_MARKER)) {
            if (_role.value == ListenTogetherRoomRole.HOST &&
                payload.fromUserId != _userId.value &&
                synchronized(participationLock) { processedGuestQueueMoveIds.add(payload.messageId) }
            ) {
                val parts =
                    payload.text.removePrefix(CHAT_MOVE_QUEUE_MARKER).split(CHAT_MARKER_SEP)
                val fromIndex = parts.getOrNull(0)?.toIntOrNull()
                val toIndex = parts.getOrNull(1)?.toIntOrNull()
                val trackId = parts.getOrNull(2)
                val queue = _roomState.value?.queue.orEmpty().toMutableList()
                if (
                    fromIndex != null && toIndex != null &&
                    fromIndex in queue.indices && toIndex in queue.indices &&
                    fromIndex != toIndex && queue[fromIndex].id == trackId
                ) {
                    queue.add(toIndex, queue.removeAt(fromIndex))
                    publishRoomQueue(queue, preserveProtectedTracks = true)
                } else {
                    publishRoomQueue(queue, preserveProtectedTracks = true)
                }
            }
            return
        }
        // Penanda guest hapus lagu antrean tambahannya sendiri: host
        // verifikasi indeks, id lagu, dan penambahnya memang pengirim
        // penanda, baru hapus dan siarkan antrean final. Kalau tidak
        // cocok, terbitkan ulang antrean sekarang buat meluruskan guest.
        if (payload.text.startsWith(CHAT_REMOVE_QUEUE_MARKER)) {
            if (_role.value == ListenTogetherRoomRole.HOST &&
                payload.fromUserId != _userId.value &&
                synchronized(participationLock) { processedGuestQueueMoveIds.add(payload.messageId) }
            ) {
                val parts =
                    payload.text.removePrefix(CHAT_REMOVE_QUEUE_MARKER).split(CHAT_MARKER_SEP)
                val index = parts.getOrNull(0)?.toIntOrNull()
                val trackId = parts.getOrNull(1)
                val queue = _roomState.value?.queue.orEmpty().toMutableList()
                val track = index?.let { queue.getOrNull(it) }
                if (
                    index != null && track != null && track.id == trackId &&
                    track.suggestedBy?.trim()
                        ?.equals(payload.fromUsername.trim(), ignoreCase = true) == true
                ) {
                    queue.removeAt(index)
                    dropProtectedQueueTracks(listOf(track))
                }
                publishRoomQueue(queue, preserveProtectedTracks = true)
            }
            return
        }
        // Penanda edit/hapus: terapkan ke pesan asal, jangan tampilkan
        // sebagai gelembung baru. Hanya pengirim asal yang boleh.
        if (payload.text.startsWith(CHAT_EDIT_MARKER) || payload.text.startsWith(CHAT_DELETE_MARKER)) {
            val deleting = payload.text.startsWith(CHAT_DELETE_MARKER)
            val rest =
                payload.text.removePrefix(if (deleting) CHAT_DELETE_MARKER else CHAT_EDIT_MARKER)
            val targetId = rest.substringBefore("\n")
            val newText = rest.substringAfter("\n", "").trim()
            _chatMessages.update { current ->
                val target = current.firstOrNull { it.messageId == targetId }
                when {
                    target == null || target.system || target.fromUserId != payload.fromUserId -> current
                    deleting -> current.filterNot { it.messageId == targetId }
                    newText.isBlank() -> current
                    else ->
                        current.map {
                            if (it.messageId == targetId) {
                                it.copy(text = newText, edited = true, mentions = payload.mentions)
                            } else {
                                it
                            }
                        }
                }
            }
            return
        }
        var replyToId: String? = null
        var replyToUsername: String? = null
        var replyToText: String? = null
        var bodyText = payload.text
        if (payload.text.startsWith(CHAT_REPLY_MARKER)) {
            val header = payload.text.substringBefore("\n")
            val parts = header.removePrefix(CHAT_REPLY_MARKER).split(CHAT_MARKER_SEP)
            if (parts.size >= 3) {
                replyToId = parts[0]
                replyToUsername = parts[1]
                replyToText = parts[2]
                bodyText = payload.text.substringAfter("\n", "")
            }
        }
        if (bodyText.isBlank()) return
        val message =
            ListenTogetherChatMessage(
                messageId = payload.messageId,
                fromUserId = payload.fromUserId,
                fromUsername = payload.fromUsername,
                text = bodyText,
                sentAtMs = payload.sentAtMs,
                replyToId = replyToId,
                replyToUsername = replyToUsername,
                replyToText = replyToText,
                mentions = payload.mentions,
                system = payload.system,
                systemKind = payload.systemKind,
            )
        _chatMessages.update { current ->
            val pendingIndex =
                if (message.messageId.isBlank()) {
                    -1
                } else {
                    current.indexOfFirst { it.messageId == message.messageId }
                }
            when {
                // Relay echo of our own bubble: this is the delivery confirmation.
                pendingIndex >= 0 && current[pendingIndex].status != ListenTogetherChatStatus.SENT ->
                    current.mapIndexed { index, existing ->
                        if (index == pendingIndex) {
                            message.copy(
                                status = ListenTogetherChatStatus.SENT,
                                edited = existing.edited,
                                text = if (existing.edited) existing.text else message.text,
                                // Relay lama bisa membuang mentions pas echo;
                                // mention lokal jangan ikut hilang.
                                mentions = message.mentions.ifEmpty { existing.mentions },
                            )
                        } else {
                            existing
                        }
                    }.sortedBy { it.sentAtMs }

                pendingIndex >= 0 -> current
                // Putar ulang dengan ID beda tetap duplikat bila pengirim,
                // waktu server, dan isi persis sama.
                current.any {
                    it.fromUserId == message.fromUserId &&
                        it.sentAtMs == message.sentAtMs && it.text == message.text
                } -> current

                else ->
                    (current + message)
                        .sortedBy { it.sentAtMs }
                        .takeLast(MAX_CHAT_MESSAGES_KEPT)
            }
        }
    }

    /**
     * Peran lokal dari state room: host bila id kita host room, co-host
     * bila member kita ditandai is_co_host, selain itu tamu. Dipakai saat
     * join, reconnect, dan update co-host dari relay.
     */
    private fun roleFromRoomState(state: RoomState): ListenTogetherRoomRole {
        val self = state.users.firstOrNull { it.userId == _userId.value }
        return when {
            _userId.value != null && _userId.value == state.hostId -> ListenTogetherRoomRole.HOST
            self?.isHost == true -> ListenTogetherRoomRole.HOST
            self?.isCoHost == true -> ListenTogetherRoomRole.CO_HOST
            else -> ListenTogetherRoomRole.GUEST
        }
    }

    /**
     * Update state co-host dari relay: badge member berubah dan, bila yang
     * diubah kita sendiri, peran lokal ikut naik/turun saat itu juga.
     * Host tidak pernah jadi co-host.
     */
    private fun handleCoHostChanged(payload: SetCoHostPayload) {
        if (!_isInRoom.value || payload.userId.isBlank()) return
        val state = _roomState.value ?: return
        if (payload.userId == state.hostId) return
        _roomState.value =
            state.copy(
                users =
                    state.users.map { user ->
                        if (user.userId == payload.userId) {
                            user.copy(isCoHost = payload.isCoHost && !user.isHost)
                        } else {
                            user
                        }
                    },
            )
        if (payload.userId == _userId.value && _role.value != ListenTogetherRoomRole.HOST) {
            _role.value =
                if (payload.isCoHost) ListenTogetherRoomRole.CO_HOST else ListenTogetherRoomRole.GUEST
        }
    }

    private fun handleRoomCreated(payload: RoomCreatedPayload) {
        if (!claimRoomRequest()) return
        sessionToken = payload.sessionToken
        _persistedRoomSession.value = !sessionToken.isNullOrBlank()
        restoredRoomCode = payload.roomCode
        _persistedRoomCode.value = payload.roomCode
        sessionStartedAt = wallClockMs()
        _userId.value = payload.userId
        _role.value = ListenTogetherRoomRole.HOST
        authenticatedConnectionGeneration = connectionGeneration
        _roomAuthenticated.value = true
        resetHostObservation()
        revisionFilter.reset()
        _chatMessages.value = emptyList()
        duoQueueClearedOnJoin = false
        originalHostId = payload.userId
        clearProtectedQueueTracks()
        playback.currentSong.value?.let { rememberSuggestedBy(it.id, _username.value) }
        _roomState.value =
            RoomState(
                roomCode = payload.roomCode,
                hostId = payload.userId,
                users =
                    listOf(
                        UserInfo(
                            payload.userId,
                            _username.value,
                            true,
                            joinedAtMs = wallClockMs(),
                        ),
                    ),
                currentTrack = playback.currentSong.value?.toTrackInfo(),
                isPlaying = playback.playing.value,
                position = playback.currentPositionMs(),
                lastUpdate = wallClockMs(),
                volume = playback.volume.value,
                queue = emptyList(),
                queueTitle = null,
            )
        persistSession(isHost = true)
        markRoomActive()
        // Privasi pilihan host dikirim begitu room jadi; room_privacy_changed
        // dari relay mengonfirmasinya ke semua member.
        pendingRoomPrivacy?.let { privacy ->
            _roomPrivacy.value = privacy
            launchSend(MessageTypes.SET_ROOM_PRIVACY, privacy)
        }
        // Duo mulai dari antrean kosong, lagu lama host tidak ikut numpuk.
        publishRoomQueue(emptyList())
        emitNotice(ListenTogetherText.ROOM_CREATED)
    }

    // Partner yang pernah diterima masuk langsung tanpa acc ulang.
    // Persetujuan hanya buat yang baru pertama kali join.
    private fun isKnownPartner(username: String): Boolean {
        val name = username.trim()
        if (name.isBlank()) return false
        if (_favoritePartner.value?.username.equals(name, ignoreCase = true)) return true
        if (_lastPartner.value?.username.equals(name, ignoreCase = true)) return true
        return parseSet(Settings.shared.listenTogetherKnownPartners)
            .any { it.equals(name, ignoreCase = true) }
    }

    private fun rememberKnownPartner(username: String) {
        val name = username.trim()
        if (name.isBlank() || isKnownPartner(name)) return
        val known = parseSet(Settings.shared.listenTogetherKnownPartners) + name
        Settings.shared.listenTogetherKnownPartners = persistSet(known)
    }

    private fun handleJoinRequest(payload: JoinRequestPayload) {
        if (!_role.value.canManageRoom) return
        if (ListenTogetherModeration.isBlocked(payload.username, _blockedUsernames.value)) {
            rejectJoin(payload.userId, RejectionReasons.USER_IS_BLOCKED)
        } else if (_autoApproveJoinRequests.value || isKnownPartner(payload.username)) {
            approveJoin(payload.userId)
        } else {
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == payload.userId } +
                ListenTogetherJoinRequest(payload.userId, payload.username)
        }
    }

    private suspend fun handleJoinApproved(payload: JoinApprovedPayload) {
        if (!claimRoomRequest()) return
        cancelRemotePlayback()
        sessionToken = payload.sessionToken
        _persistedRoomSession.value = !sessionToken.isNullOrBlank()
        restoredRoomCode = payload.roomCode
        _persistedRoomCode.value = payload.roomCode
        sessionStartedAt = wallClockMs()
        _userId.value = payload.userId
        _role.value = roleFromRoomState(payload.state)
        authenticatedConnectionGeneration = connectionGeneration
        _roomAuthenticated.value = true
        revisionFilter.reset(payload.state.revision)
        _chatMessages.value = emptyList()
        pendingRoomPrivacy = null
        _roomPrivacy.value = RoomPrivacyPayload(RoomVisibility.PRIVATE, requireApproval = true)
        rememberQueueAttribution(
            payload.state.queue,
            fallbackUsername = payload.state.users.firstOrNull { it.userId == payload.state.hostId }?.username,
        )
        payload.state.currentTrack?.let { track ->
            rememberSuggestedBy(
                track.id,
                track.suggestedBy
                    ?: payload.state.users.firstOrNull { it.userId == payload.state.hostId }?.username,
            )
        }
        // Pas join duo antrean dikosongkan, biar bisa custom sendiri
        // berdua tanpa lagu lama yang numpuk.
        originalHostId = payload.state.hostId
        val dedupedState = payload.state.copy(users = dedupeRoomUsers(payload.state.users))
        val duoJoin = dedupedState.users.size <= 2
        duoQueueClearedOnJoin = duoJoin
        if (duoJoin) clearProtectedQueueTracks() else seedProtectedQueueTracks(payload.state.queue)
        val joinedState = if (duoJoin) dedupedState.copy(queue = emptyList()) else dedupedState
        _roomState.value = joinedState
        persistSession(isHost = false)
        markRoomActive()
        emitNotice(ListenTogetherText.JOINED_ROOM)
        applyRoomState(joinedState, barrier = false)
        if (duoJoin) publishRoomQueue(emptyList())
    }

    private fun handleUserJoined(payload: UserJoinedPayload) {
        if (_role.value.canManageRoom) {
            rememberKnownPartner(payload.username)
            // Partner pertama join: antrean dikosongkan biar custom berdua.
            // Join lagi di sesi yang sama tidak mengosongkan antrean custom.
            if (_role.value == ListenTogetherRoomRole.HOST &&
                !duoQueueClearedOnJoin && (_roomState.value?.users?.size ?: 0) < 2
            ) {
                duoQueueClearedOnJoin = true
                // Usulan yang sudah masuk sesudah partner join tidak ikut
                // terhapus oleh pengosongan awal ini.
                publishRoomQueue(emptyList(), preserveProtectedTracks = true)
            }
        }
        _roomState.value =
            _roomState.value?.let { state ->
                val existing = state.users.firstOrNull { it.userId == payload.userId }
                state.copy(
                    users =
                        dedupeRoomUsers(
                            state.users.filterNot { it.userId == payload.userId } +
                                UserInfo(
                                    payload.userId,
                                    payload.username,
                                    isHost = payload.userId == state.hostId,
                                    isCoHost = existing?.isCoHost == true && payload.userId != state.hostId,
                                    // Relay lama tidak mengirim joined_at_ms di
                                    // user_joined; cap waktu terima sebagai awal
                                    // durasi bergabung member itu.
                                    joinedAtMs = existing?.joinedAtMs?.takeIf { it > 0L } ?: wallClockMs(),
                                ),
                        ),
                )
            }
        _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == payload.userId }
        log(ListenTogetherLogLevel.INFO, presentationText.text(ListenTogetherText.USER_JOINED))
    }

    private fun handleUserLeft(payload: UserLeftPayload) {
        _roomState.value = _roomState.value?.let { it.copy(users = it.users.filterNot { user -> user.userId == payload.userId }) }
        _peerVoiceMic.value = _peerVoiceMic.value - payload.userId
        log(ListenTogetherLogLevel.INFO, presentationText.text(ListenTogetherText.USER_LEFT))
    }

    // Host sementara menyerahkan peran balik ke host asli yang baru
    // tersambung ulang. Antrean dan lagu tidak disentuh, room tidak putus.
    private fun maybeHandBackHost(returningUserId: String) {
        if (_role.value != ListenTogetherRoomRole.HOST && interimHostJob == null) return
        if (returningUserId.isBlank() || returningUserId == _userId.value) return
        if (originalHostId != null && originalHostId != returningUserId) return
        if (_roomState.value?.users?.none { it.userId == returningUserId } == true) return
        originalHostId = returningUserId
        interimHostJob?.cancel()
        interimHostJob = null
        launchSend(MessageTypes.TRANSFER_HOST, TransferHostPayload(returningUserId))
    }

    private suspend fun handleHostChanged(payload: HostChangedPayload) {
        val becameHost = _userId.value == payload.newHostId
        val wasCoHost =
            _roomState.value?.users?.firstOrNull { it.userId == _userId.value }?.isCoHost == true
        val previousHostId = _roomState.value?.hostId
        if (becameHost && previousHostId != null && previousHostId != payload.newHostId &&
            originalHostId == null
        ) {
            // Naik jadi host sementara karena host asli keluar; ingat siapa
            // host aslinya biar peran bisa diserahkan balik pas dia kembali.
            originalHostId = previousHostId
        }
        if (!becameHost && payload.newHostId == originalHostId) {
            // Host asli sudah mengambil alih lagi; tidak ada yang perlu
            // diserahkan lagi sesudah ini.
            originalHostId = payload.newHostId
        }
        if (becameHost) {
            cancelRemotePlayback()
            _failedRoomTrack.value = null
        }
        _roomState.value =
            _roomState.value?.let { state ->
                state.copy(
                    hostId = payload.newHostId,
                    users =
                        state.users.map {
                            it.copy(
                                isHost = it.userId == payload.newHostId,
                                isCoHost = it.isCoHost && it.userId != payload.newHostId,
                            )
                        },
                )
            }
        if (!becameHost) synchronized(participationLock) { autoApprovingSuggestions.clear() }
        val interimPromotion = becameHost && originalHostId != null && originalHostId != payload.newHostId
        if (interimPromotion) {
            // Host asli baru keluar: kasih waktu 5 menit buat masuk lagi.
            // Tamu stay menunggu sebagai tamu; kalau host asli balik,
            // peran diserahkan kembali, kalau tidak, sesudah 5 menit
            // tamu baru beneran jadi host. Co-host yang naik sementara
            // tetap co-host selama masa tenggang, hak kelolanya tidak hilang.
            _role.value =
                if (wasCoHost) ListenTogetherRoomRole.CO_HOST else ListenTogetherRoomRole.GUEST
            interimHostSinceMs = wallClockMs()
            val disconnectedAt = originalHostDisconnectedAtMs.takeIf { it > 0L } ?: interimHostSinceMs
            val remainingGraceMs =
                (HOST_RETURN_GRACE_MS - (interimHostSinceMs - disconnectedAt)).coerceAtLeast(0L)
            interimHostJob?.cancel()
            interimHostJob =
                scope.launch {
                    delay(remainingGraceMs)
                    interimHostJob = null
                    if (_role.value == ListenTogetherRoomRole.HOST) return@launch
                    if (_roomState.value?.hostId != _userId.value) return@launch
                    cancelRemotePlayback()
                    _failedRoomTrack.value = null
                    _role.value = ListenTogetherRoomRole.HOST
                    resetHostObservation()
                    _roomState.value?.let { applyRoomState(it, barrier = false) }
                    persistSession(isHost = true)
                    emitNotice(ListenTogetherText.BECAME_HOST)
                }
            persistSession(isHost = false)
            return
        }
        interimHostJob?.cancel()
        interimHostJob = null
        _role.value =
            if (becameHost) {
                ListenTogetherRoomRole.HOST
            } else {
                _roomState.value?.let(::roleFromRoomState) ?: ListenTogetherRoomRole.GUEST
            }
        if (becameHost) {
            resetHostObservation()
            _roomState.value?.let { applyRoomState(it, barrier = false) }
        }
        persistSession(isHost = becameHost)
        emitNotice(if (becameHost) ListenTogetherText.BECAME_HOST else ListenTogetherText.HOST_CHANGED)
    }

    private suspend fun handlePlaybackAction(payload: PlaybackActionPayload) {
        rememberQueueAttribution(payload.queue.orEmpty())
        payload.trackInfo?.let { rememberSuggestedBy(it.id, it.suggestedBy) }
        val protectedSuggestion =
            payload.action == PlaybackActions.QUEUE_ADD &&
                payload.trackInfo?.let { rememberProtectedQueueTrack(it, payload.revision) } == true
        if (hasOlderRevisionTimestamp(payload.revision, payload.serverTime)) return
        if (!revisionFilter.accept(payload.revision)) {
            // Echo change_track/sync_queue host bisa sampai lebih dulu dan
            // menaikkan revisi, padahal snapshotnya diambil sebelum usulan
            // member disetujui. Queue_add yang terlambat ini bukan sampah:
            // gabung lagunya balik dan, di host, terbitkan ulang antrean
            // yang benar ke relay biar tidak hilang di kedua sisi.
            if (protectedSuggestion) {
                hostPublicationMutex.withLock {
                    val currentQueue = _roomState.value?.queue.orEmpty()
                    val mergedQueue = mergeProtectedQueueTracks(currentQueue)
                    if (mergedQueue != currentQueue) {
                        _roomState.value = _roomState.value?.copy(queue = mergedQueue)
                        applyCanonicalQueue(mergedQueue)
                        maybeStartDuoQueueAfterGuestAdd()
                        if (_role.value == ListenTogetherRoomRole.HOST) {
                            _roomState.value =
                                _roomState.value?.copy(queue = mergeProtectedQueueTracks(currentUpcomingTrackInfo()))
                            if (
                                sendPlaybackAction(
                                    PlaybackActionPayload(
                                        PlaybackActions.SYNC_QUEUE,
                                        trackId = playback.currentSong.value?.id,
                                        queue = mergedQueue,
                                        queueTitle = _roomState.value?.queueTitle,
                                    ),
                                )
                            ) {
                                lastQueueSnapshot = mergedQueue
                            }
                        }
                    }
                }
            }
            log(ListenTogetherLogLevel.DEBUG, "Stale playback revision ignored")
            return
        }
        if (
            payload.action == PlaybackActions.QUEUE_ADD ||
            payload.action == PlaybackActions.QUEUE_REMOVE ||
            payload.action == PlaybackActions.QUEUE_CLEAR ||
            payload.action == PlaybackActions.SYNC_QUEUE
        ) {
            hostPublicationMutex.withLock {
                val previous = _roomState.value
                _roomState.value = _roomState.value?.let { ListenTogetherProtocolReducer.reduce(it, payload) }
                if (payload.action == PlaybackActions.QUEUE_REMOVE || payload.action == PlaybackActions.QUEUE_CLEAR) {
                    retainProtectedQueueTracks(_roomState.value?.queue.orEmpty())
                } else {
                    _roomState.value =
                        _roomState.value?.copy(queue = mergeProtectedQueueTracks(_roomState.value?.queue.orEmpty()))
                }
                // Reapplying host acknowledgements could undo newer local queue edits.
                val legacyEchoIndex =
                    if (_role.value == ListenTogetherRoomRole.HOST && payload.originUserId == null &&
                        payload.action == PlaybackActions.SYNC_QUEUE
                    ) {
                        synchronized(participationLock) {
                            pendingHostQueues.indexOf(payload.queue.orEmpty()).also { index ->
                                repeat(index + 1) { pendingHostQueues.removeFirst() }
                            }
                        }
                    } else {
                        -1
                    }
                val ownEcho =
                    _role.value.canManageRoom &&
                        (payload.originUserId == _userId.value || legacyEchoIndex >= 0)
                if (ownEcho) {
                    _roomState.value =
                        _roomState.value?.copy(queue = mergeProtectedQueueTracks(currentUpcomingTrackInfo()))
                }
                if (_isInRoom.value && _role.value != ListenTogetherRoomRole.NONE && !ownEcho) {
                    val published = lastQueueSnapshot
                    val canonical =
                        if (_role.value == ListenTogetherRoomRole.HOST && payload.revision == 0L &&
                            payload.action != PlaybackActions.SYNC_QUEUE && previous != null && published != null
                        ) {
                            ListenTogetherProtocolReducer.reduce(previous.copy(queue = published), payload).queue
                        } else {
                            _roomState.value?.queue.orEmpty()
                        }
                    applyCanonicalQueue(canonical)
                    if (payload.action == PlaybackActions.QUEUE_ADD) maybeStartDuoQueueAfterGuestAdd()
                    if (_role.value == ListenTogetherRoomRole.HOST) {
                        _roomState.value =
                            _roomState.value?.copy(queue = mergeProtectedQueueTracks(currentUpcomingTrackInfo()))
                    }
                }
            }
            return
        }
        val previousCurrentTrackId = _roomState.value?.currentTrack?.id
        _roomState.value = _roomState.value?.let { ListenTogetherProtocolReducer.reduce(it, payload) }
        if (payload.action == PlaybackActions.CHANGE_TRACK) {
            pruneProtectedQueueTrackNowPlaying(payload.trackInfo?.id ?: payload.trackId, previousCurrentTrackId)
            _roomState.value =
                _roomState.value?.copy(queue = mergeProtectedQueueTracks(_roomState.value?.queue.orEmpty()))
        }
        // Tamu dan co-host menerapkan aksi room. Host juga menerapkan aksi
        // yang asalnya co-host; echo aksinya sendiri (origin kita atau
        // relay lama tanpa origin) tetap diabaikan.
        val fromCoHost =
            payload.originUserId != null && payload.originUserId != _userId.value &&
                _roomState.value?.users?.any { it.userId == payload.originUserId && it.isCoHost } == true
        if (!_role.value.isRoomFollower && !(_role.value == ListenTogetherRoomRole.HOST && fromCoHost)) return
        // Setiap aksi host menaikkan revisi server. Ack buffer_ready tamu
        // membawa revisi change_track; tanpa kirim ulang dengan revisi
        // terbaru, relay menganggap tamu belum siap dan barrier macet
        // sampai timeout belasan detik (gejala: ganti lagu harus pause dulu).
        if (payload.revision > latestTrackRevision &&
            (payload.trackId == null || payload.trackId == pendingBarrier?.trackId)
        ) {
            latestTrackRevision = payload.revision
            pendingBarrier?.takeIf { it.ready }?.let { pending ->
                scope.launch { send(MessageTypes.BUFFER_READY, BufferReadyPayload(pending.trackId, latestTrackRevision)) }
            }
        }
        when (payload.action) {
            PlaybackActions.PLAY -> {
                if (updatePendingBarrier(payload, playing = true)) return
                if (loadingTrackId == null && hasLoadedRoomTrack) {
                    payload.position?.let { syncPosition(it, payload.serverTime, true) }
                    playback.setPlayingFromRemote(true)
                }
            }

            PlaybackActions.PAUSE -> {
                if (updatePendingBarrier(payload, playing = false)) return
                cancelDrift()
                if (loadingTrackId == null && hasLoadedRoomTrack) {
                    payload.position?.let { playback.seekToFromRemote(it) }
                }
                playback.setPlayingFromRemote(false)
            }

            PlaybackActions.SEEK -> {
                if (updatePendingBarrier(payload)) return
                if (loadingTrackId == null && hasLoadedRoomTrack) {
                    payload.position?.let { syncPosition(it, payload.serverTime, _roomState.value?.isPlaying == true) }
                }
            }

            PlaybackActions.CHANGE_TRACK -> {
                payload.trackInfo?.let { track ->
                    latestTrackRevision = payload.revision
                    if (
                        (track.id == playback.currentSong.value?.id && playback.readiness.value != PlaybackReadiness.FAILED) ||
                        track.id == loadingTrackId
                    ) {
                        if (payload.replaceQueue || payload.revision > 0L) applyCanonicalQueue(_roomState.value?.queue.orEmpty())
                        if (loadingTrackId == null) acknowledgeSameTrackChange(track, payload)
                        return@let
                    }
                    startRemotePlayback(
                        track = track,
                        queue =
                            _roomState.value?.queue.orEmpty()
                                .takeIf { payload.replaceQueue || payload.revision > 0L },
                        position = payload.position ?: 0L,
                        playing = false,
                        effectiveAtServerTime = payload.serverTime,
                        barrier = true,
                    )
                }
            }

            PlaybackActions.SKIP_NEXT -> {
                if (loadingTrackId != null || !hasLoadedRoomTrack) return
                cancelRemotePlayback()
                playback.skipToNextFromRemote()
            }

            PlaybackActions.SKIP_PREV -> {
                if (loadingTrackId != null || !hasLoadedRoomTrack) return
                cancelRemotePlayback()
                playback.skipToPreviousFromRemote()
            }

            PlaybackActions.SET_VOLUME -> {
                applyHostVolume(payload.volume)
            }
        }
    }

    private suspend fun handleSyncState(payload: SyncStatePayload) {
        rememberQueueAttribution(payload.queue.orEmpty())
        payload.currentTrack?.let { rememberSuggestedBy(it.id, it.suggestedBy) }
        if (hasOlderRevisionTimestamp(payload.revision, payload.lastUpdate)) return
        if (!revisionFilter.accept(payload.revision)) return
        pruneProtectedQueueTrackNowPlaying(payload.currentTrack?.id, _roomState.value?.currentTrack?.id)
        val mergedQueue =
            mergeProtectedQueueTracks(payload.queue ?: _roomState.value?.queue.orEmpty())
        _roomState.value =
            _roomState.value?.copy(
                currentTrack = payload.currentTrack,
                isPlaying = payload.isPlaying,
                position = payload.position,
                lastUpdate = payload.lastUpdate,
                queue = mergedQueue,
                volume = payload.volume ?: _roomState.value?.volume ?: 1f,
                revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                queueTitle = payload.queueTitle,
            )
        if (!_role.value.isRoomFollower) return
        val track = payload.currentTrack
        if (track == null) {
            _failedRoomTrack.value = null
            cancelRemotePlayback()
            playback.setPlayingFromRemote(false)
            if (payload.queue != null) applyCanonicalQueue(mergedQueue)
            applyHostVolume(payload.volume)
            return
        }
        if (hasLoadedRoomTrack || loadingTrackId == track.id) {
            if (payload.queue != null) applyCanonicalQueue(mergedQueue)
            if (!updatePendingBarrier(track.id, payload.position, payload.lastUpdate, payload.isPlaying) && loadingTrackId == null) {
                syncPosition(payload.position, payload.lastUpdate, payload.isPlaying)
                playback.setPlayingFromRemote(payload.isPlaying)
            }
        } else {
            startRemotePlayback(
                track,
                payload.queue?.let { mergedQueue },
                payload.position,
                payload.isPlaying,
                payload.lastUpdate,
                barrier = false,
            )
        }
        applyHostVolume(payload.volume)
    }

    private fun handlePong(payload: PongPayload) {
        if (payload.sequence == 0L && payload.clientTime == 0L && payload.serverReceiveTime == 0L && payload.serverSendTime == 0L) {
            // Legacy servers answer with an empty pong without a clock sample.
            synchronized(participationLock) { outstandingPings.clear() }
            return
        }
        val ping =
            synchronized(participationLock) {
                if (payload.sequence <= lastPongSequence) return
                val tracked = outstandingPings[payload.sequence] ?: return
                if (tracked.clientTime != payload.clientTime) return
                lastPongSequence = payload.sequence
                outstandingPings.keys.removeAll { it <= payload.sequence }
                tracked
            }
        val previousSampleCount = serverClock.sampleCount()
        val firstSample = serverClock.recordSample(payload.clientTime, payload.serverReceiveTime, payload.serverSendTime)
        if (serverClock.sampleCount() == previousSampleCount) return
        if (payload.driftValid) correctReportedDrift(ping, payload.driftMs)
        if (
            firstSample &&
            _isInRoom.value &&
            _role.value.isRoomFollower &&
            authenticatedConnectionGeneration == connectionGeneration
        ) {
            requestSync()
        }
    }

    private fun correctReportedDrift(
        ping: OutstandingPing,
        driftMs: Long,
    ) {
        val position = ping.position ?: return
        val state = _roomState.value ?: return
        if (!_role.value.isRoomFollower || !_isInRoom.value || !state.isPlaying) return
        if (loadingTrackId != null || pendingBarrier != null || !hasLoadedRoomTrack) return
        val generation = ping.playbackGeneration

        // A host action after the ping (a seek can arrive before its pong) starts a newer timeline.
        fun current() =
            generation == playbackGeneration &&
                ping.positionCapturedAt >= (_roomState.value?.lastUpdate ?: Long.MAX_VALUE)
        if (ping.positionCapturedAt <= 0L || !current()) return
        // Anchor the host timeline at the ping's capture time; local corrections made while the pong
        // was in flight must not be applied twice.
        scope.launch {
            if (!current() || loadingTrackId != null) return@launch
            syncPosition(position - driftMs, ping.positionCapturedAt, true)
        }
    }

    internal suspend fun handleReconnected(payload: ReconnectedPayload) {
        cancelRemotePlayback()
        synchronized(participationLock) {
            if (closed) return
            if (!payload.isHost || _roomState.value?.roomCode != payload.roomCode) autoApprovingSuggestions.clear()
            restoredRoomCode = payload.roomCode
        _persistedRoomCode.value = payload.roomCode
            _userId.value = payload.userId
            _role.value =
                if (payload.isHost) ListenTogetherRoomRole.HOST else roleFromRoomState(payload.state)
            // Clear before publications can see authentication, so markers they add afterwards survive.
            if (payload.isHost) pendingHostQueues.clear()
            authenticatedConnectionGeneration = connectionGeneration
            _roomAuthenticated.value = true
            revisionFilter.reset(payload.state.revision)
            rememberQueueAttribution(
                payload.state.queue,
                fallbackUsername = payload.state.users.firstOrNull { it.userId == payload.state.hostId }?.username,
            )
            payload.state.currentTrack?.let { track -> rememberSuggestedBy(track.id, track.suggestedBy) }
            seedProtectedQueueTracks(payload.state.queue)
            _roomState.value = payload.state.copy(users = dedupeRoomUsers(payload.state.users))
            persistSession(payload.isHost)
            markRoomActive()
            reconnectAttempts = 0
            sessionReconnectRejected = false
        }
        emitNotice(ListenTogetherText.RECONNECTED)
        if (ProtocolFeatures.VOICE_SIGNALING in serverFeatures) {
            // Relay menandai mic mati selama putus; laporkan status asli
            // (menyala bila proses tidak mati, mati bila aplikasi baru dibuka).
            broadcastVoiceState(_voiceMicEnabled.value)
        }
        if (payload.isHost) {
            originalHostId = payload.userId
            persistSession(isHost = true)
            // Pilihan privasi yang belum sempat terkirim sebelum putus
            // (atau room dibuat ulang) diterapkan lagi di sini.
            pendingRoomPrivacy?.let { privacy ->
                _roomPrivacy.value = privacy
                launchSend(MessageTypes.SET_ROOM_PRIVACY, privacy)
            }
            syncHostReconnectedPlayback(payload.state)
        } else {
            applyRoomState(payload.state, barrier = false)
            sendPendingSuggestions()
            if (originalHostId == payload.userId || restoredWasHost) {
                originalHostId = payload.userId
                // Kita host aslinya tapi peran lagi dipegang host sementara
                // karena tadi keluar. Minta peran itu balik; host sementara
                // menyerahkannya lewat transfer_host tanpa memutus room.
                val markerId = "${wallClockMs()}-${Random.nextLong().toString(radix = 16)}"
                launchSend(
                    MessageTypes.CHAT_MESSAGE,
                    ChatMessagePayload(messageId = markerId, text = CHAT_RECLAIM_HOST_MARKER),
                )
            }
        }
    }

    private suspend fun syncHostReconnectedPlayback(roomState: RoomState) {
        val resumed =
            hostPublicationMutex.withLock {
                resetHostObservation(clearPendingQueues = false)
                val song = playback.currentSong.value
                val trackId = song?.id
                if (trackId == null || trackId != roomState.currentTrack?.id) {
                    return@withLock false
                }
                val playing = playback.playing.value
                val position = playback.currentPositionMs()
                val capturedAt = serverClock.serverTimeNow()
                val positionBucket = position / 3_000L
                val upcoming = mergeProtectedQueueTracks(publishedUpcomingTrackInfo())
                val volume = playback.volume.value
                lastTrackId = trackId
                lastTrackInstanceId = playback.playbackInstanceId()
                lastPlaying = playing
                lastPositionBucket = positionBucket
                lastQueueSnapshot = roomState.queue
                lastVolume = roomState.volume
                _roomState.value =
                    _roomState.value?.copy(
                        currentTrack = song.toTrackInfo(),
                        isPlaying = playing,
                        position = position,
                        lastUpdate = capturedAt ?: wallClockMs(),
                        volume = volume,
                        queue = upcoming,
                        queueTitle = playback.currentQueueTitle(),
                    )
                sendPlaybackAction(
                    PlaybackActionPayload(
                        action = if (playing) PlaybackActions.PLAY else PlaybackActions.PAUSE,
                        trackId = trackId,
                        position = position,
                        hostSequence = nextHostSequence(),
                        capturedAtServerTime = capturedAt,
                    ),
                )
                sendQueueSnapshot(upcoming)
                true
            }
        // The host observer started before authentication and skipped publishing, and a paused
        // player emits nothing new, so publish a track change made while disconnected now.
        if (!resumed) publishHostPlayback()
    }

    private fun updateConnected(
        payload: Any,
        connected: Boolean,
    ) {
        val id =
            when (payload) {
                is UserReconnectedPayload -> payload.userId
                is UserDisconnectedPayload -> payload.userId
                else -> return
            }
        _roomState.value =
            _roomState.value?.let { state ->
                state.copy(users = state.users.map { if (it.userId == id) it.copy(isConnected = connected) else it })
            }
        if (!connected) _peerVoiceMic.value = _peerVoiceMic.value - id
        if (!connected && id == originalHostId) originalHostDisconnectedAtMs = wallClockMs()
        if (connected && id == originalHostId) originalHostDisconnectedAtMs = 0L
    }

    private fun handleSuggestion(payload: SuggestionReceivedPayload) {
        if (!_role.value.canManageRoom) return
        val duplicate =
            synchronized(participationLock) {
                payload.suggestionId in decidedSuggestionIds ||
                    suggestionDecisionAttempts[payload.suggestionId] == connectionGeneration
            } || _pendingSuggestions.value.any { it.id == payload.suggestionId }
        if (duplicate) {
            // Kiriman ulang relay sesudah reconnect atau ke beberapa
            // pengelola: jangan log dan jangan approve lagi. Bila percobaan
            // sebelumnya gagal dengan error selain suggestion_not_found,
            // attempt sudah dibersihkan dan kiriman ulang ini boleh retry.
            val retryAutoApproval =
                synchronized(participationLock) {
                    payload.suggestionId !in decidedSuggestionIds &&
                        suggestionDecisionAttempts[payload.suggestionId] != connectionGeneration &&
                        payload.suggestionId in autoApprovingSuggestions
                }
            if (retryAutoApproval) sendSuggestionApproval(payload.suggestionId)
            return
        }
        rememberSuggestedBy(payload.trackInfo.id, payload.trackInfo.suggestedBy ?: payload.fromUsername)
        val suggestion =
            ListenTogetherSuggestion(
                payload.suggestionId,
                payload.fromUserId,
                payload.fromUsername,
                payload.trackInfo,
            )
        _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId } + suggestion
        // Antrean bareng AuDuo: di room berdua, lagu partner langsung masuk
        // antrean tanpa menunggu persetujuan host. Room yang lebih ramai
        // tetap memakai pengaturan persetujuan otomatis host.
        val duoRoom = (_roomState.value?.users?.size ?: 0) <= 2
        if (_autoApproveSongSuggestions.value || duoRoom) {
            synchronized(participationLock) { autoApprovingSuggestions[payload.suggestionId] = suggestion }
            sendSuggestionApproval(payload.suggestionId)
        }
        log(ListenTogetherLogLevel.INFO, presentationText.text(ListenTogetherText.SUGGESTION_RECEIVED))
    }

    private suspend fun applyRoomState(
        state: RoomState,
        barrier: Boolean,
    ) {
        if (_role.value == ListenTogetherRoomRole.NONE) return
        val track = state.currentTrack
        if (track != null && (hasLoadedRoomTrack || loadingTrackId == track.id)) {
            applyCanonicalQueue(state.queue)
            if (!updatePendingBarrier(track.id, state.position, state.lastUpdate, state.isPlaying) && loadingTrackId == null) {
                syncPosition(state.position, state.lastUpdate, state.isPlaying)
                playback.setPlayingFromRemote(state.isPlaying)
            }
        } else if (track != null) {
            startRemotePlayback(track, state.queue, state.position, state.isPlaying, state.lastUpdate, barrier)
        } else {
            if (_role.value.isRoomFollower) applyCanonicalQueue(state.queue)
            playback.setPlayingFromRemote(false)
        }
        applyHostVolume(state.volume)
    }

    private fun startRemotePlayback(
        track: TrackInfo,
        queue: List<TrackInfo>?,
        position: Long,
        playing: Boolean,
        effectiveAtServerTime: Long?,
        barrier: Boolean,
    ) {
        if (failedRoomTrackId == track.id &&
            failedRoomTrackAttempts >= MAX_FAILED_ROOM_TRACK_ATTEMPTS &&
            revisionFilter.revision <= failedRoomTrackRevision
        ) {
            // Sync berulang dengan revisi yang sama tidak boleh memuat
            // lagu gagal yang sama terus-menerus. Aksi host berikutnya
            // menaikkan revisi dan membuka percobaan baru.
            return
        }
        remotePlaybackJob?.cancel()
        cancelSameTrackChange()
        readinessRecoveryJob?.cancel()
        cancelDrift()
        val generation = ++playbackGeneration
        pendingBarrier = null
        pendingCanonicalQueue = null
        loadingTrackId = track.id
        _failedRoomTrack.value = null
        val currentStateQueue = _roomState.value?.takeIf { it.currentTrack?.id == track.id }?.queue
        val effectiveQueue = if (queue == null) null else currentStateQueue ?: queue
        loadingQueue = effectiveQueue
        remotePlaybackJob =
            scope.launch {
                applyingRemoteState = true
                try {
                    playback.setPlayingFromRemote(false)
                    val queuedSong = playback.currentQueueSnapshot().displayedItems.firstOrNull { it.id == track.id }
                    val currentSong =
                        queuedSong?.let { track.mergeInto(it) }
                            ?: resolver.resolve(track) ?: return@launch recoverFromLoadFailure(track.id)
                    if (generation != playbackGeneration) return@launch
                    val songs =
                        if (effectiveQueue == null) {
                            listOf(currentSong)
                        } else {
                            listOf(currentSong) + effectiveQueue.map { it.toSongItem() }
                        }
                    val selectedTrackId = playback.playQueueFromRemote(songs, startIndex = 0, title = _roomState.value?.queueTitle)
                    if (selectedTrackId != track.id || !awaitReady(track.id) || generation != playbackGeneration) {
                        recoverFromLoadFailure(track.id)
                        return@launch
                    }
                    failedRoomTrackId = null
                    failedRoomTrackRevision = 0L
                    failedRoomTrackAttempts = 0
                    val latest = _roomState.value?.takeIf { it.currentTrack?.id == track.id }
                    val latestPosition = latest?.position ?: position
                    val latestTime = latest?.lastUpdate ?: effectiveAtServerTime
                    val latestPlaying = latest?.isPlaying ?: playing
                    if (barrier) {
                        pendingBarrier = PendingBarrier(track.id, latestPosition, latestTime, latestPlaying, generation)
                        playback.seekToFromRemote(adjustedPosition(latestPosition, latestTime, latestPlaying))
                        // Restarts of this track that arrive during a send skip their own acknowledgement.
                        do {
                            val revision = latestTrackRevision
                            if (!send(MessageTypes.BUFFER_READY, BufferReadyPayload(track.id, revision))) break
                        } while (latestTrackRevision != revision && generation == playbackGeneration)
                        loadingTrackId = null
                        loadingQueue = null
                        applyPendingCanonicalQueue()
                        startBarrierTimeout(track.id)
                    } else {
                        loadingTrackId = null
                        loadingQueue = null
                        applyPendingCanonicalQueue()
                        syncPosition(latestPosition, latestTime, latestPlaying)
                        playback.setPlayingFromRemote(latestPlaying)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (generation == playbackGeneration) recoverFromLoadFailure(track.id)
                } finally {
                    if (generation == playbackGeneration) {
                        applyingRemoteState = false
                        loadingTrackId = null
                        loadingQueue = null
                        remotePlaybackJob = null
                    }
                }
            }
    }

    private fun acknowledgeSameTrackChange(
        track: TrackInfo,
        payload: PlaybackActionPayload,
    ) {
        val generation = playbackGeneration
        val pending = pendingBarrier?.takeIf { it.trackId == track.id && it.generation == generation }
        val roomState = _roomState.value?.takeIf { it.currentTrack?.id == track.id }
        val position = roomState?.position ?: payload.position ?: 0L
        val effectiveAtServerTime = roomState?.lastUpdate ?: payload.serverTime
        val playing = roomState?.isPlaying ?: false
        if (pending != null) {
            pendingBarrier = pending.copy(position = position, effectiveAtServerTime = effectiveAtServerTime, playing = playing)
            // The server waits for readiness at the new revision; an earlier acknowledgement no longer counts.
            if (pending.ready) scope.launch { send(MessageTypes.BUFFER_READY, BufferReadyPayload(track.id, latestTrackRevision)) }
            return
        }

        cancelSameTrackChange()
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob = null
        pendingBarrier = PendingBarrier(track.id, position, effectiveAtServerTime, playing, generation, ready = false)
        val requestGeneration = sameTrackChangeGeneration
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                try {
                    if (!awaitReady(track.id)) {
                        if (generation == playbackGeneration && requestGeneration == sameTrackChangeGeneration) {
                            recoverFromLoadFailure(track.id)
                        }
                        return@launch
                    }
                    if (
                        generation != playbackGeneration ||
                        requestGeneration != sameTrackChangeGeneration ||
                        !_role.value.isRoomFollower ||
                        !_isInRoom.value ||
                        playback.currentSong.value?.id != track.id
                    ) {
                        if (generation == playbackGeneration && pendingBarrier?.trackId == track.id && pendingBarrier?.ready == false) {
                            pendingBarrier = null
                        }
                        return@launch
                    }
                    val latest =
                        pendingBarrier?.takeIf { it.trackId == track.id && it.generation == generation && !it.ready } ?: return@launch
                    cancelDrift()
                    playback.seekToFromRemote(adjustedPosition(latest.position, latest.effectiveAtServerTime, latest.playing))
                    if (
                        generation != playbackGeneration ||
                        requestGeneration != sameTrackChangeGeneration ||
                        !_role.value.isRoomFollower ||
                        !_isInRoom.value ||
                        playback.currentSong.value?.id != track.id
                    ) {
                        if (generation == playbackGeneration && pendingBarrier?.trackId == track.id && pendingBarrier?.ready == false) {
                            pendingBarrier = null
                        }
                        return@launch
                    }
                    val readyPending =
                        pendingBarrier?.takeIf { it.trackId == track.id && it.generation == generation && !it.ready }
                            ?: return@launch
                    pendingBarrier = readyPending.copy(ready = true)
                    playback.setPlayingFromRemote(false)
                    send(MessageTypes.BUFFER_READY, BufferReadyPayload(track.id, latestTrackRevision))
                    startBarrierTimeout(track.id)
                } finally {
                    if (sameTrackChangeJob === coroutineContext[Job]) sameTrackChangeJob = null
                }
            }
        sameTrackChangeJob = job
        job.start()
    }

    private suspend fun awaitReady(trackId: String): Boolean =
        withTimeoutOrNull(READY_TIMEOUT_MS.milliseconds) {
            while (
                playback.currentSong.value?.id != trackId ||
                playback.readiness.value != PlaybackReadiness.READY
            ) {
                if (playback.readiness.value == PlaybackReadiness.FAILED) return@withTimeoutOrNull false
                delay(50.milliseconds)
            }
            true
        } == true

    private suspend fun recoverFromLoadFailure(trackId: String) {
        if (loadingTrackId != trackId && pendingBarrier?.trackId != trackId) return
        playback.setPlayingFromRemote(false)
        if (failedRoomTrackId != trackId || revisionFilter.revision > failedRoomTrackRevision) {
            failedRoomTrackId = trackId
            failedRoomTrackRevision = revisionFilter.revision
            failedRoomTrackAttempts = 0
        }
        failedRoomTrackAttempts += 1
        _failedRoomTrack.value = _roomState.value?.currentTrack?.takeIf { it.id == trackId }
        if (failedRoomTrackAttempts == 1) {
            emitFailure(ListenTogetherText.TRACK_LOAD_FAILED)
        }
        pendingBarrier = null
        loadingTrackId = null
        loadingQueue = null
        pendingCanonicalQueue = null
        readinessRecoveryJob?.cancel()
        if (failedRoomTrackAttempts >= MAX_FAILED_ROOM_TRACK_ATTEMPTS) return
        readinessRecoveryJob =
            scope.launch {
                delay(FAILED_ROOM_TRACK_RETRY_DELAY_MS.milliseconds)
                if (_role.value.isRoomFollower && _isInRoom.value &&
                    _roomState.value?.currentTrack?.id == trackId
                ) {
                    requestSync()
                }
            }
    }

    private fun startBarrierTimeout(trackId: String) {
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob =
            scope.launch {
                delay(BARRIER_TIMEOUT_MS.milliseconds)
                val pending = pendingBarrier?.takeIf { it.trackId == trackId }
                if (pending != null) {
                    // Barrier tidak kunjung selesai dari server: jangan
                    // diam membeku. Mainkan sesuai status terakhir host
                    // lalu minta sinkron buat koreksi posisi.
                    log(ListenTogetherLogLevel.WARNING, "Buffer barrier timeout, starting locally")
                    pendingBarrier = null
                    if (pending.playing) {
                        syncPosition(pending.position, pending.effectiveAtServerTime, true)
                    }
                    playback.setPlayingFromRemote(pending.playing)
                    requestSync()
                }
            }
    }

    private suspend fun completeBarrier(trackId: String) {
        val pending = pendingBarrier?.takeIf { it.trackId == trackId && it.generation == playbackGeneration && it.ready }
        if (pending == null) return
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob = null
        pendingBarrier = null
        if (pending.playing) {
            syncPosition(pending.position, pending.effectiveAtServerTime, true)
        } else {
            cancelDrift()
            playback.seekToFromRemote(adjustedPosition(pending.position, pending.effectiveAtServerTime, false))
        }
        playback.setPlayingFromRemote(pending.playing)
    }

    private suspend fun applyCanonicalQueue(queue: List<TrackInfo>) {
        val canonical = mergeProtectedQueueTracks(canonicalUpcomingQueue(queue))
        // An idle room has no loaded track, so the guest loading guard would defer the clear forever
        // and leave a queue from an earlier session saved on disk. Handle that confirmed clear first.
        if (clearIdleGuestQueue(canonical)) return
        if (loadingTrackId != null || (_role.value.isRoomFollower && !hasLoadedRoomTrack)) {
            pendingCanonicalQueue = canonical.takeIf { it != loadingQueue }
            return
        }
        val currentId = playback.currentSong.value?.id
        val snapshot = playback.currentQueueSnapshot()
        val currentQueue = snapshot.displayedItems
        val currentIndex =
            snapshot.currentIndex.takeIf { it in currentQueue.indices && currentQueue[it].id == currentId }
                ?: currentQueue.indexOfFirst { it.id == currentId }
        val localUpcoming = if (currentId == null) currentQueue else currentQueue.drop(currentIndex + 1)
        val published = lastQueueSnapshot
        val target =
            mergeProtectedQueueTracks(
                if (_role.value == ListenTogetherRoomRole.HOST && published != null && currentUpcomingTrackInfo() != published) {
                    reconcileHostQueue(published, currentUpcomingTrackInfo(), canonical)
                } else {
                    canonical
                },
            )
        val localById = localUpcoming.groupBy { it.id }.mapValues { (_, songs) -> ArrayDeque(songs) }
        val merged = target.map { track -> track.mergeInto(localById[track.id]?.removeFirstOrNull()) }
        // An idle room with no playable tracks is an explicit clear even when the live queue is already empty;
        // a queue saved from an earlier session must not survive it.
        if (merged != localUpcoming || (merged.isEmpty() && currentId == null)) {
            playback.replaceUpcomingQueueFromRemote(merged)
        }
        if (_role.value.isRoomFollower) playback.setQueueTitleFromRemote(_roomState.value?.queueTitle)
        if (_role.value == ListenTogetherRoomRole.HOST) {
            lastQueueSnapshot = canonical
        }
    }

    private suspend fun clearIdleGuestQueue(queue: List<TrackInfo>): Boolean {
        if (!_role.value.isRoomFollower || queue.isNotEmpty()) return false
        if (loadingTrackId != null || _roomState.value?.currentTrack != null) return false
        // Always issue the clear: the platform call also removes persisted state when nothing is loaded,
        // so a queue saved by an earlier session cannot come back after a restart.
        playback.replaceUpcomingQueueFromRemote(emptyList())
        playback.setQueueTitleFromRemote(_roomState.value?.queueTitle)
        return true
    }

    private suspend fun applyPendingCanonicalQueue() {
        val pending = pendingCanonicalQueue ?: return
        pendingCanonicalQueue = null
        applyCanonicalQueue(pending)
    }

    private fun hasOlderRevisionTimestamp(
        revision: Long,
        timestamp: Long?,
    ): Boolean {
        val state = _roomState.value ?: return false
        return revision > 0L && revision == state.revision && timestamp != null && timestamp < state.lastUpdate
    }

    private suspend fun syncPosition(
        position: Long,
        effectiveAtServerTime: Long?,
        playing: Boolean,
    ) {
        val target = adjustedPosition(position, effectiveAtServerTime, playing)
        when (
            val correction =
                driftCorrection(
                    playback.currentPositionMs(),
                    target,
                    playing,
                    effectiveAtServerTime != null && serverClock.serverTimeNow() != null,
                )
        ) {
            DriftCorrection.None -> {
                cancelDrift()
            }

            is DriftCorrection.Seek -> {
                cancelDrift()
                playback.seekToFromRemote(correction.positionMs)
            }

            is DriftCorrection.Soft -> {
                startDrift(position, effectiveAtServerTime ?: return, correction)
            }
        }
    }

    private fun adjustedPosition(
        position: Long,
        effectiveAtServerTime: Long?,
        playing: Boolean,
    ): Long {
        val adjusted = serverClock.positionAt(position, effectiveAtServerTime, playing, playback.durationMs.value)
        // Mode sinkron karaoke: suara partner sampai telat karena jaringan
        // dan WebRTC. Musik sisi tamu digeser mundur sebesar kompensasi
        // biar suara partner mendarat pas di lirik yang dia nyanyikan.
        // Mati secara bawaan dan tidak dipakai buat ngobrol biasa.
        return if (playing && Settings.shared.karaokeSyncEnabled) {
            (adjusted - KARAOKE_SYNC_COMPENSATION_MS).coerceAtLeast(0L)
        } else {
            adjusted
        }
    }

    private fun startDrift(
        anchor: Long,
        effectiveAt: Long,
        correction: DriftCorrection.Soft,
    ) {
        // A newer anchor or direction replaces the running correction; the old job's cleanup sees the
        // generation change and leaves the new speed alone.
        driftJob?.cancel()
        val generation = ++driftGeneration
        driftJob =
            scope.launch {
                try {
                    playback.setPlaybackSpeedFromRemote(correction.speed)
                    val deadline = monotonicClockMs() + correction.durationMs
                    while (monotonicClockMs() < deadline) {
                        val drift = adjustedPosition(anchor, effectiveAt, true) - playback.currentPositionMs()
                        if (abs(drift) < 50L || (drift > 0) != (correction.speed > 1f)) break
                        delay(100.milliseconds)
                    }
                } finally {
                    if (generation == driftGeneration) {
                        playback.setPlaybackSpeedFromRemote(1f)
                        driftJob = null
                    }
                }
            }
    }

    private fun cancelDrift() {
        if (driftJob == null) return
        val generation = ++driftGeneration
        driftJob?.cancel()
        driftJob = null
        scope.launch {
            if (generation == driftGeneration) playback.setPlaybackSpeedFromRemote(1f)
        }
    }

    internal fun setGuestRoomStateForTesting(inRoom: Boolean = true) {
        _role.value = ListenTogetherRoomRole.GUEST
        _isInRoom.value = inRoom
    }

    internal suspend fun applyHostVolume(volume: Float?) {
        if (!_syncHostVolume.value || !_role.value.isRoomFollower || !_isInRoom.value) return
        if (playback.volume.value <= 0.01f) return
        playback.setVolumeFromRemote(volume?.coerceIn(0f, 1f) ?: return)
    }

    private fun updatePendingBarrier(
        payload: PlaybackActionPayload,
        playing: Boolean? = null,
    ): Boolean =
        updatePendingBarrier(
            trackId = payload.trackId ?: playback.currentSong.value?.id,
            position = payload.position,
            effectiveAtServerTime = payload.serverTime,
            playing = playing,
        )

    private fun updatePendingBarrier(
        trackId: String?,
        position: Long?,
        effectiveAtServerTime: Long?,
        playing: Boolean?,
    ): Boolean {
        val pending = pendingBarrier ?: return false
        val activeTrackId = playback.currentSong.value?.id ?: loadingTrackId
        if (pending.trackId != trackId || (activeTrackId != null && activeTrackId != pending.trackId)) return false
        pendingBarrier =
            pending.copy(
                position = position ?: pending.position,
                effectiveAtServerTime = effectiveAtServerTime ?: pending.effectiveAtServerTime,
                playing = playing ?: pending.playing,
            )
        return true
    }

    private fun cancelSameTrackChange() {
        sameTrackChangeGeneration++
        sameTrackChangeJob?.cancel()
        sameTrackChangeJob = null
        if (pendingBarrier?.ready == false) pendingBarrier = null
    }

    private fun cancelRemotePlayback() {
        remotePlaybackJob?.cancel()
        cancelSameTrackChange()
        cancelDrift()
        remotePlaybackJob = null
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob = null
        ++playbackGeneration
        loadingTrackId = null
        loadingQueue = null
        pendingCanonicalQueue = null
        pendingBarrier = null
        applyingRemoteState = false
    }

    private fun markRoomActive() {
        reconnectDeadlineJob?.cancel()
        reconnectDeadlineJob = null
        sessionReconnectSuppressed = false
        _isInRoom.value = true
        scope.launch { playback.setPlaybackSpeedFromRemote(1f) }
    }

    private fun cleanupRoom(clearSession: Boolean) {
        if (clearSession) {
            sessionToken = null
            restoredRoomCode = null
            sessionStartedAt = 0L
            _persistedRoomSession.value = false
            _persistedRoomCode.value = null
        }
        val wasInRoom = _isInRoom.value
        clearRoomRequest()
        reconnectJob?.cancel()
        reconnectJob = null
        cancelRemotePlayback()
        activeQueueImport.getAndUpdate { null }?.job?.cancel()
        cancelDrift()
        _roomState.value = null
        _role.value = ListenTogetherRoomRole.NONE
        _userId.value = null
        authenticatedConnectionGeneration = -1L
        _roomAuthenticated.value = false
        _isInRoom.value = false
        _joinRequestPending.value = false
        _joinRequestSubmitted.value = false
        _pendingJoinRequests.value = emptyList()
        synchronized(participationLock) {
            autoApprovingSuggestions.clear()
            suggestionDecisionAttempts.clear()
            decidedSuggestionIds.clear()
        }
        failedRoomTrackId = null
        failedRoomTrackRevision = 0L
        failedRoomTrackAttempts = 0
        _pendingSuggestions.value = emptyList()
        _submittedSuggestions.value = emptyMap()
        _chatMessages.value = emptyList()
        _reactions.value = emptyList()
        pendingRoomPrivacy = null
        _roomPrivacy.value = RoomPrivacyPayload(RoomVisibility.PRIVATE, requireApproval = true)
        duoQueueClearedOnJoin = false
        clearProtectedQueueTracks()
        synchronized(participationLock) {
            queueSuggestedBy.clear()
            processedGuestQueueMoveIds.clear()
        }
        synchronized(participationLock) {
            outgoingSuggestions.clear()
            suggestionRequests.clear()
            suggestionDecisionRequests.clear()
        }
        _failedRoomTrack.value = null
        _pendingQueueImport.value = null
        _voiceMicEnabled.value = false
        _peerVoiceMic.value = emptyMap()
        voiceEngine?.let { engine ->
            scope.launch { runCatching { engine.setMicrophoneEnabled(false) } }
        }
        reconnectAttempts = 0
        sessionReconnectRejected = false
        relayOverrideUrl = null
        fallbackRelayTried = false
        resetHostObservation()
        revisionFilter.reset()
        serverClock.reset()
        if (wasInRoom) {
            scope.launch {
                playback.setPlaybackSpeedFromRemote(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))
            }
        }
        if (clearSession && sessionPersistenceEnabled) Settings.shared.listenTogetherDesktopSession = ""
        if (clearSession) disconnectIfIdle()
    }

    private fun clearRoomRequest() {
        synchronized(participationLock) {
            roomRequestTimeoutJob?.cancel()
            roomRequestTimeoutJob = null
            pendingAction = null
            _joinRequestPending.value = false
            _joinRequestSubmitted.value = false
            awaitingRoomResponse = false
            _roomRequestPending.value = false
            requestedRoomCode = null
            ++roomRequestGeneration
        }
    }

    private fun claimRoomRequest(): Boolean =
        synchronized(participationLock) {
            if (!hasPendingRoomRequest) {
                false
            } else {
                roomRequestTimeoutJob?.cancel()
                roomRequestTimeoutJob = null
                pendingAction = null
                _joinRequestPending.value = false
                _joinRequestSubmitted.value = false
                _roomRequestPending.value = false
                awaitingRoomResponse = false
                requestedRoomCode = null
                ++roomRequestGeneration
                true
            }
        }

    private fun launchPlaybackAction(payload: PlaybackActionPayload) {
        scope.launch { sendPlaybackAction(payload) }
    }

    private suspend fun sendPlaybackAction(payload: PlaybackActionPayload): Boolean {
        if (socket == null || authenticatedConnectionGeneration != connectionGeneration) return false
        if (ProtocolFeatures.ORIGIN_TAG !in serverFeatures &&
            payload.action == PlaybackActions.SYNC_QUEUE
        ) {
            synchronized(participationLock) {
                pendingHostQueues.addLast(payload.queue.orEmpty())
                if (pendingHostQueues.size > MAX_TRACKED_REQUESTS) pendingHostQueues.removeFirst()
            }
        }
        return send(
            MessageTypes.PLAYBACK_ACTION,
            payload.copy(capturedAtServerTime = payload.capturedAtServerTime ?: serverClock.serverTimeNow()),
        )
    }

    private fun launchSend(
        type: String,
        payload: Any? = null,
        onFailed: () -> Unit = {},
        onDelivered: () -> Unit = {},
    ) {
        if (socket == null || authenticatedConnectionGeneration != connectionGeneration) {
            onFailed()
            return
        }
        val generation = connectionGeneration
        scope.launch {
            if (generation == connectionGeneration && send(type, payload) && generation == connectionGeneration) {
                onDelivered()
            } else {
                onFailed()
            }
        }
    }

    private suspend fun closeTransport(
        session: DefaultClientWebSocketSession?,
        connection: Job?,
        closeMessage: String?,
    ) {
        if (session != null) {
            val closedCleanly =
                closeMessage?.let { message ->
                    withTimeoutOrNull(SEND_TIMEOUT_MS.milliseconds) {
                        runCatching { session.close(CloseReason(CloseReason.Codes.NORMAL, message)) }.isSuccess
                    }
                } == true
            if (!closedCleanly) session.cancel()
        }
        withTimeoutOrNull(SEND_TIMEOUT_MS.milliseconds) { connection?.cancelAndJoin() }
    }

    private suspend fun encode(
        type: String,
        payload: Any?,
        requestId: Long = 0L,
        compressionEnabled: Boolean = codec.compressionEnabled,
    ): ByteArray =
        withContext(codecDispatcher) {
            createListenTogetherMessageCodec().apply { this.compressionEnabled = compressionEnabled }.encode(type, payload, requestId)
        }

    private suspend fun send(
        type: String,
        payload: Any? = null,
    ): Boolean {
        val session = socket ?: return false
        val generation = connectionGeneration
        val compressionEnabled = codec.compressionEnabled
        val requestId = if (ProtocolFeatures.REQUEST_ID in serverFeatures) trackRequest(type) else 0L
        if (requestId != 0L && payload is SuggestTrackPayload) {
            synchronized(participationLock) { suggestionRequests[requestId] = payload.trackInfo.id }
        }
        val decisionId =
            when (payload) {
                is ApproveSuggestionPayload -> payload.suggestionId
                is RejectSuggestionPayload -> payload.suggestionId
                else -> null
            }
        if (requestId != 0L && decisionId != null) {
            synchronized(participationLock) { suggestionDecisionRequests[requestId] = decisionId }
        }
        val message =
            encodeMutex.withLock {
                if (generation != connectionGeneration || socket !== session) return false
                val bytes =
                    try {
                        encode(type, payload, requestId, compressionEnabled)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        log(ListenTogetherLogLevel.ERROR, "Protocol encoding failed")
                        return false
                    }
                if (generation != connectionGeneration || socket !== session) return false
                OutgoingMessage(session, bytes).also {
                    if (outgoing.trySend(it).isFailure) {
                        log(ListenTogetherLogLevel.ERROR, "Outgoing queue full")
                        socket = null
                        session.cancel()
                        return false
                    }
                }
            }
        val delivered =
            withTimeoutOrNull(SEND_TIMEOUT_MS.milliseconds) {
                message.delivered.await()
            } == true
        if (!delivered && socket === session) {
            socket = null
            session.cancel()
        }
        return delivered
    }

    private fun trackRequest(type: String): Long =
        synchronized(participationLock) {
            val id = ++requestSequence
            requestTypes[id] = type
            if (requestTypes.size > MAX_TRACKED_REQUESTS) {
                val oldest = requestTypes.keys.first()
                requestTypes.remove(oldest)
                suggestionRequests.remove(oldest)
                suggestionDecisionRequests.remove(oldest)
            }
            id
        }

    private fun takeRequestType(requestId: Long): String? =
        if (requestId == 0L) null else synchronized(participationLock) { requestTypes.remove(requestId) }

    private fun isBackgroundRequestError(
        requestType: String?,
        error: ErrorPayload,
    ): Boolean = requestType in BACKGROUND_REQUEST_TYPES && error.code != "queue_too_large"

    private fun resetHostObservation(clearPendingQueues: Boolean = true) {
        if (clearPendingQueues) synchronized(participationLock) { pendingHostQueues.clear() }
        lastTrackId = null
        lastTrackInstanceId = null
        lastPlaying = null
        lastPositionBucket = null
        lastQueueSnapshot = null
        lastQueueTitle = null
        lastVolume = null
    }

    private fun persistSession(isHost: Boolean) {
        if (!sessionPersistenceEnabled) return
        val token = sessionToken ?: return
        val roomCode = restoredRoomCode ?: return
        Settings.shared.listenTogetherDesktopSession =
            listOf(
                token,
                roomCode,
                _username.value,
                isHost.toString(),
                sessionStartedAt.toString(),
                connectionServerUrl ?: _serverUrl.value,
                originalHostId.orEmpty(),
            ).joinToString(SESSION_SEPARATOR)
    }

    private fun restoreSession() {
        val fields = Settings.shared.listenTogetherDesktopSession.split(SESSION_SEPARATOR)
        if (fields.size !in 6..7) return
        val restoredUrl = fields[5].takeIf(::isAllowedListenTogetherServerUrl) ?: return
        sessionToken = fields[0].takeIf { it.isNotBlank() }
        restoredRoomCode = fields[1].takeIf { it.isNotBlank() }
        _persistedRoomSession.value = !sessionToken.isNullOrBlank() && !restoredRoomCode.isNullOrBlank()
        _persistedRoomCode.value = restoredRoomCode.takeIf { _persistedRoomSession.value }
        if (sessionToken == null || restoredRoomCode == null) {
            sessionToken = null
            restoredRoomCode = null
            _persistedRoomSession.value = false
            _persistedRoomCode.value = null
            return
        }
        if (_username.value.isBlank()) _username.value = fields[2]
        originalHostId = fields.getOrNull(6)?.takeIf { it.isNotBlank() }
        restoredWasHost = fields[3] == "true"
        sessionStartedAt = fields[4].toLongOrNull() ?: 0L
        if (restoredUrl == FALLBACK_SERVER_URL && _serverUrl.value == DEFAULT_SERVER_URL) {
            // Sesi hidup di relay cadangan; pilihan server user tetap utama,
            // sambung ulang diarahkan ke cadangan tempat room berada.
            relayOverrideUrl = FALLBACK_SERVER_URL
            fallbackRelayTried = true
        } else {
            _serverUrl.value = restoredUrl
        }
    }

    private fun emitNotice(key: ListenTogetherText) {
        _events.tryEmit(ListenTogetherEvent.Notice(key))
        log(ListenTogetherLogLevel.INFO, presentationText.text(key))
    }

    private fun emitFailure(
        key: ListenTogetherText,
        reason: String? = null,
    ) {
        _events.tryEmit(ListenTogetherEvent.Failure(key, reason))
        log(ListenTogetherLogLevel.ERROR, reason?.let { "${presentationText.text(key)}: $it" } ?: presentationText.text(key))
    }

    private fun log(
        level: ListenTogetherLogLevel,
        message: String,
    ) {
        val entry = ListenTogetherLogEntry(timestampFormatter(wallClockMs()), level, message)
        _logs.value = (_logs.value + entry).takeLast(MAX_LOG_ENTRIES)
        logger.log(level, message)
    }

    private fun SongItem.toTrackInfo(): TrackInfo =
        TrackInfo(
            id = id,
            title = title,
            artist = artists.joinToString(", ") { it.name },
            album = album?.name,
            duration = (duration ?: 0L) * 1_000L,
            thumbnail = thumbnail,
            suggestedBy = synchronized(participationLock) { queueSuggestedBy[id] },
        )

    private fun TrackInfo.toSongItem(): SongItem = trackInfoToSongItem(omitNonPositiveDuration = true)

    private fun customServerMetadata(): Map<String, ListenTogetherServerMetadata> =
        runCatching { Json.decodeFromString<Map<String, ListenTogetherServerMetadata>>(Settings.shared.listenTogetherServerMetadata) }
            .getOrDefault(emptyMap())

    private fun buildServers(): List<ListenTogetherServer> {
        val metadata = customServerMetadata()
        return listOf(ListenTogetherServer("Audici", DEFAULT_SERVER_URL, Res.string.listen_together_location_official, "Ahmad Dandi Subhani")) +
            parseSet(Settings.shared.listenTogetherCustomServers)
                .filter(::isAllowedListenTogetherServerUrl)
                .filterNot { it == DEFAULT_SERVER_URL }
                .map { url ->
                    val entry = metadata[url]
                    ListenTogetherServer(entry?.name, url, Res.string.listen_together_location_custom, entry?.operator, isCustom = true)
                }
    }

    private fun sanitizeRoomCode(value: String): String = value.filter { it.isLetterOrDigit() }.take(8).uppercase()

    private fun parseSet(raw: String): Set<String> =
        raw
            .split(LIST_SEPARATOR)
            .map(String::trim)
            .filter(String::isNotBlank)
            .toSet()

    private fun persistSet(values: Set<String>): String = values.sorted().joinToString(LIST_SEPARATOR)
}

internal fun ListenTogetherMessageCodec.decodeServerCapabilities(data: ByteArray): ServerCapabilities? {
    val (type, payloadBytes) = decode(data)
    if (type != MessageTypes.SERVER_CAPABILITIES) return null
    return decodePayload(type, payloadBytes) as? ServerCapabilities
}

/** Exception chain for the shareable connection log, e.g. "SSLHandshakeException: ... <- EOFException: ...". */
internal fun transportFailureSummary(error: Throwable): String =
    redactDiagnosticText(
        generateSequence(error) { current -> current.cause?.takeUnless { it === current } }
            .take(4)
            .joinToString(" <- ") { current ->
                val type = current::class.simpleName ?: "Throwable"
                current.message?.let { "$type: $it" } ?: type
            },
    )
