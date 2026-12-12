/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.utils.Logger
import dev.onvoid.webrtc.CreateSessionDescriptionObserver
import dev.onvoid.webrtc.PeerConnectionFactory
import dev.onvoid.webrtc.PeerConnectionObserver
import dev.onvoid.webrtc.RTCAnswerOptions
import dev.onvoid.webrtc.RTCConfiguration
import dev.onvoid.webrtc.RTCContinualGatheringPolicy
import dev.onvoid.webrtc.RTCIceCandidate
import dev.onvoid.webrtc.RTCIceConnectionState
import dev.onvoid.webrtc.RTCIceServer
import dev.onvoid.webrtc.RTCOfferOptions
import dev.onvoid.webrtc.RTCPeerConnection
import dev.onvoid.webrtc.RTCRtpReceiver
import dev.onvoid.webrtc.RTCRtpTransceiverDirection
import dev.onvoid.webrtc.RTCSdpType
import dev.onvoid.webrtc.RTCSessionDescription
import dev.onvoid.webrtc.RTCSignalingState
import dev.onvoid.webrtc.SetSessionDescriptionObserver
import dev.onvoid.webrtc.media.MediaDevices
import dev.onvoid.webrtc.media.MediaStream
import dev.onvoid.webrtc.media.MediaStreamTrack
import dev.onvoid.webrtc.media.audio.AudioDeviceModule
import dev.onvoid.webrtc.media.audio.AudioLayer
import dev.onvoid.webrtc.media.audio.AudioOptions
import dev.onvoid.webrtc.media.audio.AudioTrack
import dev.onvoid.webrtc.media.audio.AudioTrackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executors
import kotlin.coroutines.resume

actual fun createAuDuoVoiceEngine(signalSink: AuDuoVoiceSignalSink): AuDuoVoiceEngine? = DesktopAuDuoVoiceEngine(signalSink)

/**
 * Desktop (Windows, macOS, Linux) WebRTC voice engine for one AuDuo
 * partner, on webrtc-java (dev.onvoid.webrtc, Apache-2.0). It mirrors the
 * Android engine: one audio-only [RTCPeerConnection] at a time, created
 * lazily when the user turns the mic on with a partner in the room or when
 * the partner's offer arrives (answered receive-only until the mic is
 * turned on), disposed when the partner leaves or the room is left.
 * Negotiation is the same perfect-negotiation pattern with politeness from
 * user ID comparison, over the same voice_offer, voice_answer and
 * voice_ice signaling, so a desktop client talks to an Android client
 * unchanged; see AuDuoVoiceSignaling.kt.
 *
 * The native library ships inside the platform classifier JAR on the
 * classpath and webrtc-java extracts and loads it on first use, so it
 * travels inside the single-file Windows installer with the rest of the
 * application JARs. Nothing native is touched until the mic is turned on
 * or an offer arrives: a machine where the library cannot load (or with
 * no microphone, or with microphone access denied in the Windows privacy
 * settings) reports [AuDuoVoiceMicError] instead of crashing, and music
 * keeps playing either way. Partner voice plays through the default
 * output device in shared mode, mixed with the music; echo cancellation
 * only knows the partner's voice as its reference, not the music, so on
 * loudspeakers the partner can hear the song bleed into the mic. A
 * headset avoids that; the room UI already hints at one.
 *
 * All mutable state lives on a single executor thread. Public calls and
 * WebRTC observer callbacks are posted there, so no locking is needed and
 * a callback can never run halfway through a teardown.
 */
private class DesktopAuDuoVoiceEngine(
    private val signalSink: AuDuoVoiceSignalSink,
) : AuDuoVoiceEngine {
    private val executor =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "auduo-voice").apply { isDaemon = true }
        }
    private val delayScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var closed = false

    private val _micEnabled = MutableStateFlow(false)
    override val micEnabled: StateFlow<Boolean> = _micEnabled.asStateFlow()

    private val _micError = MutableStateFlow<AuDuoVoiceMicError?>(null)
    override val micError: StateFlow<AuDuoVoiceMicError?> = _micError.asStateFlow()

    private val _callState = MutableStateFlow(AuDuoVoiceCallState.IDLE)
    override val callState: StateFlow<AuDuoVoiceCallState> = _callState.asStateFlow()

    private val _diagnostics = MutableStateFlow("suara: belum mulai")
    override val diagnostics: StateFlow<String> = _diagnostics.asStateFlow()

    private val _partnerSpeaking = MutableStateFlow(false)
    override val partnerSpeaking: StateFlow<Boolean> = _partnerSpeaking.asStateFlow()

    private val _speakerEnabled = MutableStateFlow(true)
    override val speakerEnabled: StateFlow<Boolean> = _speakerEnabled.asStateFlow()

    override fun setSpeakerEnabled(enabled: Boolean) {
        // Desktop tidak punya earpiece; sakelar hanya mencatat pilihan.
        _speakerEnabled.value = enabled
    }

    override fun endCall() {
        // Akhiri suara Windows beneran putus, termasuk saat ICE masih
        // checking: peer connection ditutup+dispose, status langsung
        // IDLE, offer partner diabaikan sampai mic dinyalakan lagi.
        voiceEndedByUser = true
        micWanted = false
        _micEnabled.value = false
        _partnerSpeaking.value = false
        _callState.value = AuDuoVoiceCallState.IDLE
        post {
            voiceEndedByUser = true
            micWanted = false
            localTrack?.setEnabled(false)
            peerConnection?.setAudioRecording(false)
            _micEnabled.value = false
            _partnerSpeaking.value = false
            teardownPeerConnection()
            _callState.value = AuDuoVoiceCallState.IDLE
            diag("suara: diakhiri, jalur suara putus")
        }
    }

    private fun diag(message: String) {
        _diagnostics.value = message
        Logger.i(TAG, message)
    }

    // Everything below is only touched on the executor thread.
    private var selfUserId: String? = null
    private var partnerUserId: String? = null
    private var micWanted = false
    private var voiceEndedByUser = false
    private var factory: PeerConnectionFactory? = null
    private var factoryHasNoAudioDevice = false
    private var audioSource: AudioTrackSource? = null
    private var localTrack: AudioTrack? = null
    private var peerConnection: RTCPeerConnection? = null
    private var localTrackAttached = false
    private var makingOffer = false
    private var ignoreOffer = false
    private var generation = 0
    private var iceRestartAttempts = 0
    private var disconnectedRestartJob: Job? = null
    private val pendingRemoteCandidates = mutableListOf<RTCIceCandidate>()

    override suspend fun setMicrophoneEnabled(enabled: Boolean): Boolean {
        if (closed) return false
        return suspendCancellableCoroutine { continuation ->
            post {
                val result =
                    runCatching { setMicrophoneEnabledLocked(enabled) }
                        .onFailure { error ->
                            Logger.w(TAG, "setMicrophoneEnabled($enabled) failed", error)
                            if (enabled) _micError.value = AuDuoVoiceMicError.UNAVAILABLE
                        }.getOrDefault(false)
                if (continuation.isActive) continuation.resume(result)
            }
        }
    }

    override fun onVoiceSignal(
        type: String,
        fromUserId: String,
        data: String,
    ) {
        post {
            runCatching { onVoiceSignalLocked(type, fromUserId, data) }
                .onFailure { Logger.w(TAG, "voice signal $type failed", it) }
        }
    }

    override fun updateRoomUsers(
        selfUserId: String?,
        roomUserIds: List<String>,
    ) {
        post {
            runCatching { updateRoomUsersLocked(selfUserId, roomUserIds) }
                .onFailure { Logger.w(TAG, "updateRoomUsers failed", it) }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        delayScope.cancel()
        // Queued work still runs before the executor stops, so the native
        // objects are disposed even though close() itself does not wait.
        runCatching {
            executor.execute {
                micWanted = false
                _micEnabled.value = false
                teardownPeerConnection()
                teardownAudio()
            }
        }
        executor.shutdown()
    }

    private fun post(block: () -> Unit) {
        if (closed) return
        runCatching { executor.execute(block) }
    }

    private fun setMicrophoneEnabledLocked(enabled: Boolean): Boolean {
        if (!enabled) {
            micWanted = false
            localTrack?.setEnabled(false)
            // Stop the recorder itself, not just the track, so a muted mic
            // is really released while the partner stays audible.
            peerConnection?.setAudioRecording(false)
            _micEnabled.value = false
            return true
        }
        microphoneProblem()?.let { problem ->
            _micError.value = problem
            return false
        }
        if (!ensureLocalTrack() || factoryHasNoAudioDevice) {
            _micError.value = AuDuoVoiceMicError.UNAVAILABLE
            return false
        }
        voiceEndedByUser = false
        micWanted = true
        localTrack?.setEnabled(true)
        peerConnection?.setAudioRecording(true)
        _micError.value = null
        _micEnabled.value = true
        connectToPartnerIfNeeded()
        return true
    }

    /**
     * True when the machine reports at least one capture device. Windows
     * still lists the microphone when the privacy settings deny desktop
     * apps access to it; in that case capture starts but stays silent,
     * which no API here can tell apart from a quiet room, so the
     * unavailable message points at the privacy settings as well.
     */
    private fun microphoneProblem(): AuDuoVoiceMicError? {
        val devices =
            runCatching { MediaDevices.getAudioCaptureDevices() }
                .onFailure { Logger.w(TAG, "listing microphones failed", it) }
                .getOrNull() ?: return AuDuoVoiceMicError.UNAVAILABLE
        return if (devices.isEmpty()) AuDuoVoiceMicError.NO_MICROPHONE else null
    }

    private fun updateRoomUsersLocked(
        selfUserId: String?,
        roomUserIds: List<String>,
    ) {
        val partner = auDuoVoicePartner(selfUserId, roomUserIds)
        val roomLeft = selfUserId.isNullOrBlank()
        if (selfUserId == this.selfUserId && partner == partnerUserId && !roomLeft) return
        this.selfUserId = selfUserId
        if (partner != partnerUserId) {
            teardownPeerConnection()
            partnerUserId = partner
        }
        if (roomLeft) {
            micWanted = false
            _micEnabled.value = false
            teardownAudio()
            return
        }
        if (micWanted) connectToPartnerIfNeeded()
    }

    private fun onVoiceSignalLocked(
        type: String,
        fromUserId: String,
        data: String,
    ) {
        if (voiceEndedByUser) return
        if (fromUserId.isBlank() || fromUserId == selfUserId) return
        if (partnerUserId == null) {
            // A signal can beat the room-state update that names the
            // partner; adopt the sender. updateRoomUsers tears this
            // connection down again if it names someone else.
            partnerUserId = fromUserId
        } else if (fromUserId != partnerUserId) {
            return
        }
        when (type) {
            MessageTypes.VOICE_OFFER -> onRemoteOffer(data)
            MessageTypes.VOICE_ANSWER -> onRemoteAnswer(data)
            MessageTypes.VOICE_ICE -> onRemoteIceCandidate(data)
        }
    }

    private fun onRemoteOffer(sdp: String) {
        val pc = ensurePeerConnection() ?: return
        val collision = makingOffer || pc.signalingState != RTCSignalingState.STABLE
        if (collision && !auDuoVoiceIsPolite(selfUserId, partnerUserId.orEmpty())) {
            ignoreOffer = true
            return
        }
        ignoreOffer = false
        val gen = generation
        val acceptOffer = {
            if (gen == generation) {
                pc.setRemoteDescription(
                    RTCSessionDescription(RTCSdpType.OFFER, sdp),
                    setDescriptionObserver(
                        onSuccess = {
                            flushPendingRemoteCandidates(pc)
                            createAnswer(pc, gen)
                        },
                        onFailure = { Logger.w(TAG, "setRemoteDescription(offer) failed: $it") },
                    ),
                )
            }
        }
        if (collision) {
            // Polite side of a glare: roll our own offer back first.
            pc.setLocalDescription(
                RTCSessionDescription(RTCSdpType.ROLLBACK, ""),
                setDescriptionObserver(
                    onSuccess = acceptOffer,
                    onFailure = {
                        Logger.w(TAG, "rollback failed: $it")
                        acceptOffer()
                    },
                ),
            )
        } else {
            acceptOffer()
        }
    }

    private fun onRemoteAnswer(sdp: String) {
        val pc = peerConnection ?: return
        if (pc.signalingState != RTCSignalingState.HAVE_LOCAL_OFFER) return
        val gen = generation
        pc.setRemoteDescription(
            RTCSessionDescription(RTCSdpType.ANSWER, sdp),
            setDescriptionObserver(
                onSuccess = { if (gen == generation) flushPendingRemoteCandidates(pc) },
                onFailure = { Logger.w(TAG, "setRemoteDescription(answer) failed: $it") },
            ),
        )
    }

    private fun onRemoteIceCandidate(data: String) {
        // Candidates for an offer we ignored in a glare belong to a
        // negotiation that will never happen.
        if (ignoreOffer) return
        val decoded = decodeAuDuoIceCandidate(data) ?: return
        val candidate = RTCIceCandidate(decoded.sdpMid, decoded.sdpMLineIndex, decoded.candidate)
        val pc = peerConnection
        if (pc == null || pc.remoteDescription == null) {
            if (pendingRemoteCandidates.size < MAX_PENDING_CANDIDATES) {
                pendingRemoteCandidates += candidate
            }
            return
        }
        pc.addIceCandidate(candidate)
    }

    private fun flushPendingRemoteCandidates(pc: RTCPeerConnection) {
        val queued = pendingRemoteCandidates.toList()
        pendingRemoteCandidates.clear()
        queued.forEach { pc.addIceCandidate(it) }
    }

    /**
     * With the mic on and a partner present, makes sure a peer connection
     * exists, the local track is attached to it, and an offer is on its
     * way. Safe to call repeatedly; only the missing steps run.
     */
    private fun connectToPartnerIfNeeded() {
        if (!micWanted || partnerUserId == null) return
        val existed = peerConnection != null
        val pc = ensurePeerConnection() ?: return
        var needsOffer = !existed
        if (!localTrackAttached && attachLocalTrack(pc)) needsOffer = true
        if (needsOffer) makeOffer(pc)
    }

    private fun attachLocalTrack(pc: RTCPeerConnection): Boolean {
        val track = localTrack ?: return false
        val transceivers = pc.transceivers
        try {
            val transceiver =
                transceivers.firstOrNull { candidate ->
                    val receiver = candidate.receiver
                    try {
                        receiver.track?.kind == MediaStreamTrack.AUDIO_TRACK_KIND
                    } finally {
                        receiver.dispose()
                    }
                }
            if (transceiver != null) {
                // Reuse the negotiated audio m-line (we answered
                // receive-only) instead of adding a second one.
                val sender = transceiver.sender
                try {
                    sender.replaceTrack(track)
                } finally {
                    sender.dispose()
                }
                transceiver.direction = RTCRtpTransceiverDirection.SEND_RECV
            } else {
                pc.addTrack(track, listOf(STREAM_ID)).dispose()
            }
            localTrackAttached = true
            pc.setAudioRecording(micWanted)
            return true
        } finally {
            transceivers.forEach { runCatching { it.dispose() } }
        }
    }

    private fun makeOffer(pc: RTCPeerConnection) {
        if (makingOffer || pc.signalingState == RTCSignalingState.CLOSED) return
        makingOffer = true
        val gen = generation
        pc.createOffer(
            RTCOfferOptions(),
            createDescriptionObserver(
                onSuccess = { sdp ->
                    if (gen != generation) {
                        makingOffer = false
                    } else {
                        pc.setLocalDescription(
                            sdp,
                            setDescriptionObserver(
                                onSuccess = {
                                    makingOffer = false
                                    if (gen == generation) {
                                        sendSignal(MessageTypes.VOICE_OFFER, sdp.sdp)
                                    }
                                },
                                onFailure = {
                                    makingOffer = false
                                    Logger.w(TAG, "setLocalDescription(offer) failed: $it")
                                },
                            ),
                        )
                    }
                },
                onFailure = {
                    makingOffer = false
                    Logger.w(TAG, "createOffer failed: $it")
                },
            ),
        )
    }

    private fun createAnswer(
        pc: RTCPeerConnection,
        gen: Int,
    ) {
        pc.createAnswer(
            RTCAnswerOptions(),
            createDescriptionObserver(
                onSuccess = { sdp ->
                    if (gen == generation) {
                        pc.setLocalDescription(
                            sdp,
                            setDescriptionObserver(
                                onSuccess = {
                                    if (gen == generation) {
                                        sendSignal(MessageTypes.VOICE_ANSWER, sdp.sdp)
                                    }
                                },
                                onFailure = { Logger.w(TAG, "setLocalDescription(answer) failed: $it") },
                            ),
                        )
                    }
                },
                onFailure = { Logger.w(TAG, "createAnswer failed: $it") },
            ),
        )
    }

    private fun sendSignal(
        type: String,
        data: String,
    ) {
        val partner = partnerUserId ?: return
        signalSink.send(type, partner, data)
    }

    private fun ensurePeerConnection(): RTCPeerConnection? {
        peerConnection?.let { return it }
        if (!ensureFactory()) return null
        val config =
            RTCConfiguration().apply {
                iceServers = iceServers()
                continualGatheringPolicy = RTCContinualGatheringPolicy.GATHER_CONTINUALLY
            }
        val gen = ++generation
        val pc =
            runCatching { factory?.createPeerConnection(config, peerConnectionObserver(gen)) }
                .onFailure { Logger.w(TAG, "createPeerConnection failed", it) }
                .getOrNull() ?: return null
        peerConnection = pc
        // Answering receive-only must not open the mic.
        pc.setAudioRecording(micWanted)
        localTrackAttached = false
        if (localTrack != null) attachLocalTrack(pc)
        return pc
    }

    private fun ensureLocalTrack(): Boolean {
        if (localTrack != null) return true
        if (!ensureFactory()) return false
        val options =
            AudioOptions().apply {
                // WebRTC software audio processing on the captured mic.
                echoCancellation = true
                noiseSuppression = true
                autoGainControl = true
                highpassFilter = true
            }
        val source =
            runCatching { factory?.createAudioSource(options) }
                .onFailure { Logger.w(TAG, "createAudioSource failed", it) }
                .getOrNull() ?: return false
        val track =
            runCatching { factory?.createAudioTrack(TRACK_ID, source) }
                .onFailure { Logger.w(TAG, "createAudioTrack failed", it) }
                .getOrNull()
        if (track == null) {
            runCatching { source.dispose() }
            return false
        }
        track.setEnabled(micWanted)
        audioSource = source
        localTrack = track
        return true
    }

    private fun ensureFactory(): Boolean {
        if (factory != null) return true
        // The default audio device module captures the default microphone
        // and plays the partner on the default output, in shared mode, so
        // the music keeps playing next to the voice. Constructing the
        // factory loads the native library; a load failure (missing or
        // blocked native) is reported, never thrown into the room UI.
        val created =
            runCatching { PeerConnectionFactory() }
                .onFailure { Logger.w(TAG, "default audio device module failed, retrying without audio", it) }
                .getOrNull()
        if (created != null) {
            factory = created
            factoryHasNoAudioDevice = false
            return true
        }
        // A machine with no working audio system at all cannot capture or
        // play, but the call can still be answered and negotiated instead
        // of dying here; turning the mic on reports unavailable above.
        val fallback =
            runCatching { PeerConnectionFactory(AudioDeviceModule(AudioLayer.kDummyAudio)) }
                .onFailure { Logger.w(TAG, "loading the WebRTC runtime failed", it) }
                .getOrNull() ?: return false
        factory = fallback
        factoryHasNoAudioDevice = true
        return true
    }

    private fun teardownPeerConnection() {
        generation++
        disconnectedRestartJob?.cancel()
        disconnectedRestartJob = null
        pendingRemoteCandidates.clear()
        makingOffer = false
        ignoreOffer = false
        iceRestartAttempts = 0
        localTrackAttached = false
        peerConnection?.let { pc ->
            runCatching { pc.setAudioRecording(false) }
            runCatching { pc.close() }
            runCatching<Unit> { pc.dispose() }
        }
        peerConnection = null
        _partnerSpeaking.value = false
        _callState.value = AuDuoVoiceCallState.IDLE
    }

    private fun teardownAudio() {
        localTrack?.let { track ->
            runCatching { track.setEnabled(false) }
            runCatching { track.dispose() }
        }
        localTrack = null
        audioSource?.let { runCatching { it.dispose() } }
        audioSource = null
        factory?.let { runCatching { it.dispose() } }
        factory = null
        factoryHasNoAudioDevice = false
    }

    private fun scheduleIceRestart(gen: Int) {
        if (iceRestartAttempts >= MAX_ICE_RESTARTS) {
            Logger.w(TAG, "ICE still failing after $MAX_ICE_RESTARTS restarts, giving up")
            return
        }
        iceRestartAttempts++
        post {
            if (gen != generation) return@post
            val pc = peerConnection ?: return@post
            Logger.i(TAG, "restarting ICE (attempt $iceRestartAttempts)")
            pc.restartIce()
            makeOffer(pc)
        }
    }

    private fun peerConnectionObserver(gen: Int): PeerConnectionObserver =
        object : PeerConnectionObserver {
            override fun onIceConnectionChange(state: RTCIceConnectionState) {
                post {
                    if (gen != generation) return@post
                    diag("suara: ICE " + state.name.lowercase())
                    _callState.value =
                        when (state) {
                            RTCIceConnectionState.CONNECTED,
                            RTCIceConnectionState.COMPLETED,
                            -> AuDuoVoiceCallState.CONNECTED
                            RTCIceConnectionState.FAILED -> AuDuoVoiceCallState.FAILED
                            RTCIceConnectionState.CLOSED -> AuDuoVoiceCallState.IDLE
                            else -> AuDuoVoiceCallState.CONNECTING
                        }
                    when (state) {
                        RTCIceConnectionState.CONNECTED,
                        RTCIceConnectionState.COMPLETED,
                        -> {
                            iceRestartAttempts = 0
                            disconnectedRestartJob?.cancel()
                            disconnectedRestartJob = null
                        }

                        RTCIceConnectionState.FAILED -> {
                            scheduleIceRestart(gen)
                        }

                        RTCIceConnectionState.DISCONNECTED -> {
                            disconnectedRestartJob?.cancel()
                            disconnectedRestartJob =
                                delayScope.launch {
                                    delay(DISCONNECTED_RESTART_DELAY_MS)
                                    post {
                                        if (gen != generation) return@post
                                        val pc = peerConnection ?: return@post
                                        if (pc.iceConnectionState == RTCIceConnectionState.DISCONNECTED) {
                                            scheduleIceRestart(gen)
                                        }
                                    }
                                }
                        }

                        else -> {
                            Unit
                        }
                    }
                }
            }

            override fun onIceCandidate(candidate: RTCIceCandidate) {
                post {
                    if (gen != generation) return@post
                    sendSignal(
                        MessageTypes.VOICE_ICE,
                        encodeAuDuoIceCandidate(
                            AuDuoIceCandidate(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp),
                        ),
                    )
                }
            }

            override fun onRenegotiationNeeded() {
                post {
                    if (gen != generation) return@post
                    val pc = peerConnection ?: return@post
                    // Only renegotiate for our own changes (track added,
                    // ICE restart). Answering a remote offer is driven by
                    // onRemoteOffer, not by this callback.
                    if (pc.signalingState == RTCSignalingState.STABLE && micWanted) {
                        makeOffer(pc)
                    }
                }
            }

            override fun onAddTrack(
                receiver: RTCRtpReceiver,
                streams: Array<out MediaStream>,
            ) {
                // Remote audio plays through the device module as soon as
                // it arrives; just make sure the track is not muted.
                (receiver.track as? AudioTrack)?.let { track ->
                    track.setEnabled(true)
                    track.setVolume(1.0)
                }
            }
        }

    private fun createDescriptionObserver(
        onSuccess: (RTCSessionDescription) -> Unit,
        onFailure: (String) -> Unit,
    ): CreateSessionDescriptionObserver =
        object : CreateSessionDescriptionObserver {
            override fun onSuccess(description: RTCSessionDescription) {
                post { onSuccess(description) }
            }

            override fun onFailure(error: String) {
                post { onFailure(error) }
            }
        }

    private fun setDescriptionObserver(
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ): SetSessionDescriptionObserver =
        object : SetSessionDescriptionObserver {
            override fun onSuccess() {
                post { onSuccess() }
            }

            override fun onFailure(error: String) {
                post { onFailure(error) }
            }
        }

    private companion object {
        const val TAG = "AuDuoVoice"
        const val TRACK_ID = "audici-voice"
        const val STREAM_ID = "audici-voice-stream"
        const val MAX_PENDING_CANDIDATES = 100
        const val MAX_ICE_RESTARTS = 3
        const val DISCONNECTED_RESTART_DELAY_MS = 5_000L

        /**
         * The same STUN servers and empty TURN slot as the Android
         * engine; see docs/02-RELAY.md for when TURN becomes necessary
         * and how to fill it in. No credentials live in this public repo.
         */
        val STUN_SERVERS =
            listOf(
                "stun:stun.l.google.com:19302",
                "stun:stun.cloudflare.com:3478",
            )

        val TURN_SERVERS: List<TurnServer> = emptyList()

        fun iceServers(): List<RTCIceServer> =
            STUN_SERVERS.map { url -> RTCIceServer().apply { urls = listOf(url) } } +
                TURN_SERVERS.map { turn ->
                    RTCIceServer().apply {
                        urls = turn.urls
                        username = turn.username
                        password = turn.password
                    }
                }
    }

    private data class TurnServer(
        val urls: List<String>,
        val username: String,
        val password: String,
    )
}
