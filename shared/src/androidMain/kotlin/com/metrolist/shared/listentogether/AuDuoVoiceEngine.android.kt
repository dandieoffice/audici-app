/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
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
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.BuiltinAudioDecoderFactoryFactory
import org.webrtc.BuiltinAudioEncoderFactoryFactory
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.AudioDeviceModule
import org.webrtc.audio.JavaAudioDeviceModule

actual fun createAuDuoVoiceEngine(signalSink: AuDuoVoiceSignalSink): AuDuoVoiceEngine? =
    AndroidAuDuoVoiceEngine(signalSink)

/**
 * Android WebRTC voice engine for one AuDuo partner.
 *
 * One audio-only [PeerConnection] at a time. It is created lazily, either
 * when the user turns the mic on with a partner in the room, or when the
 * partner's offer arrives (answered receive-only until the mic is turned
 * on), and it is disposed when the partner leaves or the room is left.
 * Both sides may offer (mic toggled on both phones, ICE restart), so
 * negotiation follows the perfect-negotiation pattern with politeness
 * decided by user ID comparison; see AuDuoVoiceSignaling.kt.
 *
 * Music keeps playing while talking: this engine never requests audio
 * focus and never switches the audio mode to MODE_IN_COMMUNICATION, either
 * of which would duck or pause the player and reroute output to the
 * earpiece. Partner voice is played with USAGE_MEDIA attributes so it
 * mixes with the music on the same output, which is what karaoke needs.
 * The trade-off is echo: WebRTC echo cancellation only knows its own
 * playout as reference, not the music, so on loudspeaker the partner can
 * hear the song bleed into the mic. A headset avoids that; the room UI
 * already hints at one while the mic is on.
 *
 * All mutable state lives on a single executor thread. Public calls and
 * WebRTC observer callbacks are posted there, so no locking is needed and
 * a callback can never run halfway through a teardown.
 */
private class AndroidAuDuoVoiceEngine(
    private val signalSink: AuDuoVoiceSignalSink,
) : AuDuoVoiceEngine {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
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

    override fun endCall() {
        post {
            // Akhiri suara beneran memutus jalur suara: peer connection
            // ditutup, suara partner berhenti, mode audio dipulihkan
            // biar musik balik normal, status jelas mati. Offer partner
            // diabaikan sampai user menyalakan mic lagi sendiri.
            voiceEndedByUser = true
            micWanted = false
            localTrack?.setEnabled(false)
            _micEnabled.value = false
            _partnerSpeaking.value = false
            teardownPeerConnection()
            _callState.value = AuDuoVoiceCallState.IDLE
            restoreAudioMode()
            diag("suara: diakhiri, jalur suara putus")
        }
    }

    override fun setSpeakerEnabled(enabled: Boolean) {
        _speakerEnabled.value = enabled
        post { applyCallAudioMode() }
    }

    private fun diag(message: String) {
        _diagnostics.value = message
        Log.i(TAG, message)
    }

    // Everything below is only touched on the executor thread.
    private var selfUserId: String? = null
    private var partnerUserId: String? = null
    private var micWanted = false
    private var voiceEndedByUser = false
    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: AudioDeviceModule? = null
    private var audioSource: AudioSource? = null
    private var localTrack: AudioTrack? = null
    private var peerConnection: PeerConnection? = null
    private var localTrackAttached = false
    private var makingOffer = false
    private var ignoreOffer = false
    private var generation = 0
    private var iceRestartAttempts = 0
    private var disconnectedRestartJob: Job? = null
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var savedAudioMode: Int? = null
    private var savedSpeakerphone: Boolean? = null
    private var iceCandidatesSent = 0
    private var iceCandidatesReceived = 0
    private var statsJob: Job? = null

    override suspend fun setMicrophoneEnabled(enabled: Boolean): Boolean {
        if (closed) return false
        return suspendCancellableCoroutine { continuation ->
            post {
                val result = runCatching { setMicrophoneEnabledLocked(enabled) }
                    .onFailure { Log.w(TAG, "setMicrophoneEnabled($enabled) failed", it) }
                    .getOrDefault(false)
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
                .onFailure { Log.w(TAG, "voice signal $type failed", it) }
        }
    }

    override fun updateRoomUsers(
        selfUserId: String?,
        roomUserIds: List<String>,
    ) {
        post {
            runCatching { updateRoomUsersLocked(selfUserId, roomUserIds) }
                .onFailure { Log.w(TAG, "updateRoomUsers failed", it) }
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
            diag("suara: mic dimatikan (mute), partner tetap bisa didengar")
            return true
        }
        val context = applicationContext() ?: run {
            _micError.value = AuDuoVoiceMicError.UNAVAILABLE
            return false
        }
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _micError.value = AuDuoVoiceMicError.UNAVAILABLE
            return false
        }
        if (!ensureLocalTrack(context)) {
            _micError.value = AuDuoVoiceMicError.UNAVAILABLE
            return false
        }
        micWanted = true
        voiceEndedByUser = false
        ignoreOffer = false
        _micError.value = null
        applyCallAudioMode()
        diag("suara: izin mic ada, track audio lokal dibuat, mic dinyalakan")
        localTrack?.setEnabled(true)
        peerConnection?.setAudioRecording(true)
        _micEnabled.value = true
        connectToPartnerIfNeeded()
        return true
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
            voiceEndedByUser = false
            micWanted = false
            _micEnabled.value = false
            teardownAudio()
            restoreAudioMode()
            _callState.value = AuDuoVoiceCallState.IDLE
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
        diag("suara: offer partner diterima, m=audio=" + sdp.contains("m=audio"))
        applyCallAudioMode()
        val pc = ensurePeerConnection() ?: return
        val collision = makingOffer || pc.signalingState() != PeerConnection.SignalingState.STABLE
        if (collision && !auDuoVoiceIsPolite(selfUserId, partnerUserId.orEmpty())) {
            ignoreOffer = true
            return
        }
        ignoreOffer = false
        val gen = generation
        val acceptOffer = {
            if (gen == generation) {
                pc.setRemoteDescription(
                    sdpObserver(
                        onSetSuccess = {
                            flushPendingRemoteCandidates(pc)
                            createAnswer(pc, gen)
                        },
                        onFailure = { Log.w(TAG, "setRemoteDescription(offer) failed: $it") },
                    ),
                    SessionDescription(SessionDescription.Type.OFFER, sdp),
                )
            }
        }
        if (collision) {
            // Polite side of a glare: roll our own offer back first.
            pc.setLocalDescription(
                sdpObserver(
                    onSetSuccess = acceptOffer,
                    onFailure = {
                        Log.w(TAG, "rollback failed: $it")
                        acceptOffer()
                    },
                ),
                SessionDescription(SessionDescription.Type.ROLLBACK, ""),
            )
        } else {
            acceptOffer()
        }
    }

    private fun onRemoteAnswer(sdp: String) {
        diag("suara: answer partner diterima, m=audio=" + sdp.contains("m=audio"))
        val pc = peerConnection ?: return
        if (pc.signalingState() != PeerConnection.SignalingState.HAVE_LOCAL_OFFER) return
        val gen = generation
        pc.setRemoteDescription(
            sdpObserver(
                onSetSuccess = { if (gen == generation) flushPendingRemoteCandidates(pc) },
                onFailure = { Log.w(TAG, "setRemoteDescription(answer) failed: $it") },
            ),
            SessionDescription(SessionDescription.Type.ANSWER, sdp),
        )
    }

    private fun onRemoteIceCandidate(data: String) {
        // Candidates for an offer we ignored in a glare belong to a
        // negotiation that will never happen.
        if (ignoreOffer) return
        val decoded = decodeAuDuoIceCandidate(data) ?: return
        val candidate = IceCandidate(decoded.sdpMid, decoded.sdpMLineIndex, decoded.candidate)
        val pc = peerConnection
        if (pc == null || pc.remoteDescription == null) {
            if (pendingRemoteCandidates.size < MAX_PENDING_CANDIDATES) {
                pendingRemoteCandidates += candidate
            }
            return
        }
        iceCandidatesReceived++
        pc.addIceCandidate(candidate)
    }

    private fun flushPendingRemoteCandidates(pc: PeerConnection) {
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
        // PC sudah ada dan track sudah nempel tapi negosiasi belum beres
        // (belum ada remote description, atau ICE mati) juga wajib offer
        // baru. Tanpa ini mic kelihatan nyala tapi suara tidak kedengaran.
        if (!needsOffer &&
            pc.signalingState() == PeerConnection.SignalingState.STABLE &&
            (
                pc.remoteDescription == null ||
                    pc.iceConnectionState() == PeerConnection.IceConnectionState.FAILED ||
                    pc.iceConnectionState() == PeerConnection.IceConnectionState.DISCONNECTED ||
                    pc.iceConnectionState() == PeerConnection.IceConnectionState.NEW
                )
        ) {
            needsOffer = true
        }
        if (needsOffer) makeOffer(pc)
    }

    private fun attachLocalTrack(pc: PeerConnection): Boolean {
        val track = localTrack ?: return false
        val transceiver =
            pc.transceivers.firstOrNull { it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO }
        val attached =
            if (transceiver != null) {
                // Reuse the negotiated audio m-line (we answered
                // receive-only) instead of adding a second one.
                transceiver.sender.setTrack(track, false) &&
                    transceiver.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
            } else {
                pc.addTrack(track, listOf(STREAM_ID)) != null
            }
        if (attached) {
            diag("suara: track mic nempel ke peer connection")
            localTrackAttached = true
            pc.setAudioRecording(micWanted)
        }
        return attached
    }

    private fun makeOffer(pc: PeerConnection) {
        if (makingOffer || pc.signalingState() == PeerConnection.SignalingState.CLOSED) return
        makingOffer = true
        val gen = generation
        pc.createOffer(
            sdpObserver(
                onCreateSuccess = { sdp ->
                    if (gen != generation) {
                        makingOffer = false
                        return@sdpObserver
                    }
                    pc.setLocalDescription(
                        sdpObserver(
                            onSetSuccess = {
                                makingOffer = false
                                if (gen == generation) {
                                    diag("suara: offer terkirim, m=audio=" + sdp.description.contains("m=audio")); _callState.value = AuDuoVoiceCallState.CONNECTING; sendSignal(MessageTypes.VOICE_OFFER, sdp.description)
                                }
                            },
                            onFailure = {
                                makingOffer = false
                                Log.w(TAG, "setLocalDescription(offer) failed: $it")
                            },
                        ),
                        sdp,
                    )
                },
                onFailure = {
                    makingOffer = false
                    Log.w(TAG, "createOffer failed: $it")
                },
            ),
            offerConstraints(),
        )
    }

    private fun createAnswer(
        pc: PeerConnection,
        gen: Int,
    ) {
        pc.createAnswer(
            sdpObserver(
                onCreateSuccess = { sdp ->
                    if (gen != generation) return@sdpObserver
                    pc.setLocalDescription(
                        sdpObserver(
                            onSetSuccess = {
                                if (gen == generation) {
                                    diag("suara: answer terkirim, m=audio=" + sdp.description.contains("m=audio")); _callState.value = AuDuoVoiceCallState.CONNECTING; sendSignal(MessageTypes.VOICE_ANSWER, sdp.description)
                                }
                            },
                            onFailure = { Log.w(TAG, "setLocalDescription(answer) failed: $it") },
                        ),
                        sdp,
                    )
                },
                onFailure = { Log.w(TAG, "createAnswer failed: $it") },
            ),
            offerConstraints(),
        )
    }

    private fun offerConstraints(): MediaConstraints =
        MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }

    private fun sendSignal(
        type: String,
        data: String,
    ) {
        val partner = partnerUserId ?: return
        signalSink.send(type, partner, data)
    }

    private fun ensurePeerConnection(): PeerConnection? {
        peerConnection?.let { return it }
        val context = applicationContext() ?: return null
        if (!ensureFactory(context)) return null
        val config =
            PeerConnection.RTCConfiguration(iceServers()).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            }
        val gen = ++generation
        val pc =
            factory?.createPeerConnection(config, peerConnectionObserver(gen)) ?: return null
        peerConnection = pc
        // Answering receive-only must not open the mic.
        pc.setAudioRecording(micWanted)
        localTrackAttached = false
        if (localTrack != null) attachLocalTrack(pc)
        return pc
    }

    private fun ensureLocalTrack(context: Context): Boolean {
        if (localTrack != null) return true
        if (!ensureFactory(context)) return false
        val constraints =
            MediaConstraints().apply {
                // WebRTC software audio processing. Hardware AEC/NS are
                // enabled on the device module below when the phone has
                // them; these constraints cover the rest, including AGC.
                optional.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                optional.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                optional.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                optional.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
        val source = factory?.createAudioSource(constraints) ?: return false
        val track = factory?.createAudioTrack(TRACK_ID, source)
        if (track == null) {
            source.dispose()
            return false
        }
        track.setEnabled(micWanted)
        audioSource = source
        localTrack = track
        return true
    }

    private fun ensureFactory(context: Context): Boolean {
        if (factory != null) return true
        initializeWebRtc(context)
        val adm =
            JavaAudioDeviceModule
                .builder(context)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setUseHardwareAcousticEchoCanceler(
                    JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported(),
                ).setUseHardwareNoiseSuppressor(
                    JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported(),
                ).setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                ).createAudioDeviceModule()
        val created =
            PeerConnectionFactory
                .builder()
                .setAudioDeviceModule(adm)
                .setAudioEncoderFactoryFactory(BuiltinAudioEncoderFactoryFactory())
                .setAudioDecoderFactoryFactory(BuiltinAudioDecoderFactoryFactory())
                .createPeerConnectionFactory()
        if (created == null) {
            adm.release()
            return false
        }
        audioDeviceModule = adm
        factory = created
        return true
    }

    private fun teardownPeerConnection() {
        generation++
        statsJob?.cancel()
        statsJob = null
        _partnerSpeaking.value = false
        if (_callState.value != AuDuoVoiceCallState.FAILED) {
            _callState.value = AuDuoVoiceCallState.IDLE
        }
        disconnectedRestartJob?.cancel()
        disconnectedRestartJob = null
        pendingRemoteCandidates.clear()
        makingOffer = false
        ignoreOffer = false
        iceRestartAttempts = 0
        localTrackAttached = false
        peerConnection?.let { pc ->
            runCatching { pc.close() }
            runCatching { pc.dispose() }
        }
        peerConnection = null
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
        audioDeviceModule?.let { runCatching { it.release() } }
        audioDeviceModule = null
    }

    /**
     * Mode panggilan ala call BBM: MODE_IN_COMMUNICATION + speaker.
     * Tanpa mode ini, tangkap VOICE_COMMUNICATION di banyak HP menghasilkan
     * senyap dan audio partner ketelan routing media. Musik tetap jalan
     * lewat speaker yang sama; mode lama dipulihkan pas suara berakhir.
     */
    private fun applyCallAudioMode() {
        val context = applicationContext() ?: return
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (savedAudioMode == null) {
                savedAudioMode = audioManager.mode
                @Suppress("DEPRECATION")
                savedSpeakerphone = audioManager.isSpeakerphoneOn
            }
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = _speakerEnabled.value
        }.onFailure { Log.w(TAG, "applyCallAudioMode failed", it) }
    }

    private fun restoreAudioMode() {
        val context = applicationContext() ?: return
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            savedSpeakerphone?.let {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = it
            }
            savedAudioMode?.let { audioManager.mode = it }
        }
        savedAudioMode = null
        savedSpeakerphone = null
    }

    private fun startStatsLoop(gen: Int) {
        statsJob?.cancel()
        statsJob =
            delayScope.launch {
                while (true) {
                    delay(STATS_INTERVAL_MS)
                    post {
                        if (gen != generation) return@post
                        val pc = peerConnection ?: return@post
                        pc.getStats { report ->
                            var bytesSent = 0L
                            var bytesReceived = 0L
                            var audioLevel = 0.0
                            var pair = ""
                            for (stats in report.statsMap.values) {
                                when (stats.type) {
                                    "outbound-rtp" ->
                                        bytesSent += (stats.members["bytesSent"] as? Number)?.toLong() ?: 0L
                                    "inbound-rtp" -> {
                                        bytesReceived +=
                                            (stats.members["bytesReceived"] as? Number)?.toLong() ?: 0L
                                        audioLevel =
                                            maxOf(
                                                audioLevel,
                                                (stats.members["audioLevel"] as? Number)?.toDouble() ?: 0.0,
                                            )
                                    }
                                    "candidate-pair" -> {
                                        if (stats.members["state"]?.toString() == "succeeded" &&
                                            stats.members["nominated"] == true
                                        ) {
                                            pair = " pasangan kandidat terpilih"
                                        }
                                    }
                                }
                            }
                            _partnerSpeaking.value = audioLevel > SPEAKING_LEVEL_THRESHOLD
                            diag(
                                "suara: terhubung$pair, byte terkirim=$bytesSent diterima=$bytesReceived" +
                                    ", level partner=" + (audioLevel * 100).toInt() + "%",
                            )
                        }
                    }
                }
            }
    }

    private fun scheduleIceRestart(gen: Int) {
        if (iceRestartAttempts >= MAX_ICE_RESTARTS) {
            Log.w(TAG, "ICE still failing after $MAX_ICE_RESTARTS restarts, giving up")
            return
        }
        iceRestartAttempts++
        post {
            if (gen != generation) return@post
            val pc = peerConnection ?: return@post
            Log.i(TAG, "restarting ICE (attempt $iceRestartAttempts)")
            pc.restartIce()
            makeOffer(pc)
        }
    }

    private fun peerConnectionObserver(gen: Int): PeerConnection.Observer =
        object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                post {
                    if (gen != generation) return@post
                    diag(
                        "suara: ICE " + state.name.lowercase() +
                            ", kandidat terkirim=" + iceCandidatesSent +
                            " diterima=" + iceCandidatesReceived,
                    )
                    when (state) {
                        PeerConnection.IceConnectionState.CHECKING ->
                            _callState.value = AuDuoVoiceCallState.CONNECTING
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED,
                        -> {
                            _callState.value = AuDuoVoiceCallState.CONNECTED
                            startStatsLoop(gen)
                        }
                        PeerConnection.IceConnectionState.FAILED ->
                            _callState.value = AuDuoVoiceCallState.FAILED
                        PeerConnection.IceConnectionState.CLOSED ->
                            _callState.value = AuDuoVoiceCallState.IDLE
                        else -> Unit
                    }
                    when (state) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED,
                        -> {
                            iceRestartAttempts = 0
                            disconnectedRestartJob?.cancel()
                            disconnectedRestartJob = null
                        }
                        PeerConnection.IceConnectionState.FAILED -> scheduleIceRestart(gen)
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            disconnectedRestartJob?.cancel()
                            disconnectedRestartJob =
                                delayScope.launch {
                                    delay(DISCONNECTED_RESTART_DELAY_MS)
                                    post {
                                        if (gen != generation) return@post
                                        val pc = peerConnection ?: return@post
                                        if (
                                            pc.iceConnectionState() ==
                                            PeerConnection.IceConnectionState.DISCONNECTED
                                        ) {
                                            scheduleIceRestart(gen)
                                        }
                                    }
                                }
                        }
                        else -> Unit
                    }
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit

            override fun onIceCandidate(candidate: IceCandidate) {
                post {
                    if (gen != generation) return@post
                    iceCandidatesSent++
                    sendSignal(
                        MessageTypes.VOICE_ICE,
                        encodeAuDuoIceCandidate(
                            AuDuoIceCandidate(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp),
                        ),
                    )
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit

            override fun onAddStream(stream: MediaStream) = Unit

            override fun onRemoveStream(stream: MediaStream) = Unit

            override fun onDataChannel(channel: DataChannel) = Unit

            override fun onRenegotiationNeeded() {
                post {
                    if (gen != generation) return@post
                    val pc = peerConnection ?: return@post
                    // Only renegotiate for our own changes (track added,
                    // ICE restart). Answering a remote offer is driven by
                    // onRemoteOffer, not by this callback.
                    if (pc.signalingState() == PeerConnection.SignalingState.STABLE && micWanted) {
                        makeOffer(pc)
                    }
                }
            }

            override fun onAddTrack(
                receiver: RtpReceiver,
                streams: Array<out MediaStream>,
            ) {
                // Remote audio plays through the device module as soon as
                // it arrives; just make sure the track is not muted.
                (receiver.track() as? AudioTrack)?.let { track ->
                    track.setEnabled(true)
                    track.setVolume(1.0)
                    post {
                        applyCallAudioMode()
                        diag("suara: track audio partner diterima, diputar ke " +
                            if (_speakerEnabled.value) "speaker" else "earpiece")
                    }
                }
            }
        }

    private fun sdpObserver(
        onCreateSuccess: (SessionDescription) -> Unit = {},
        onSetSuccess: () -> Unit = {},
        onFailure: (String) -> Unit,
    ): SdpObserver =
        object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                post { onCreateSuccess(sdp) }
            }

            override fun onSetSuccess() {
                post { onSetSuccess() }
            }

            override fun onCreateFailure(error: String) {
                post { onFailure(error) }
            }

            override fun onSetFailure(error: String) {
                post { onFailure(error) }
            }
        }

    private fun applicationContext(): Context? =
        runCatching { AndroidContextProvider.applicationContext }.getOrNull()

    private companion object {
        const val TAG = "AuDuoVoice"
        const val TRACK_ID = "audici-voice"
        const val STREAM_ID = "audici-voice-stream"
        const val MAX_PENDING_CANDIDATES = 100
        const val MAX_ICE_RESTARTS = 3
        const val DISCONNECTED_RESTART_DELAY_MS = 5_000L
        const val STATS_INTERVAL_MS = 2_000L
        const val SPEAKING_LEVEL_THRESHOLD = 0.02

        val webRtcInitialized = AtomicBoolean(false)

        fun initializeWebRtc(context: Context) {
            if (!webRtcInitialized.compareAndSet(false, true)) return
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions(),
            )
        }

        /**
         * STUN is enough when at least one phone has a mappable NAT. Two
         * phones behind carrier-grade or symmetric NAT cannot reach each
         * other directly and need a TURN relay; see docs/02-RELAY.md for
         * how to fill [TURN_SERVERS] in. No credentials live in this
         * public repo, so the TURN slot ships empty.
         */
        val STUN_SERVERS =
            listOf(
                "stun:stun.l.google.com:19302",
                "stun:stun.cloudflare.com:3478",
            )

        val TURN_SERVERS: List<TurnServer> = emptyList()

        fun iceServers(): List<PeerConnection.IceServer> =
            STUN_SERVERS.map { PeerConnection.IceServer.builder(it).createIceServer() } +
                TURN_SERVERS.map {
                    PeerConnection.IceServer
                        .builder(it.urls)
                        .setUsername(it.username)
                        .setPassword(it.password)
                        .createIceServer()
                }
    }

    private data class TurnServer(
        val urls: List<String>,
        val username: String,
        val password: String,
    )
}
