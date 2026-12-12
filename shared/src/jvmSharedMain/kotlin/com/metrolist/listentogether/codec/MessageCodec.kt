/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.listentogether.codec

import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import com.google.protobuf.WireFormat
import com.metrolist.music.listentogether.proto.Listentogether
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
import com.metrolist.shared.listentogether.network.ListenTogetherEnvelope
import com.metrolist.shared.listentogether.network.ListenTogetherMessageCodec
import com.metrolist.shared.listentogether.network.MessageTypes
import com.metrolist.shared.listentogether.network.PingPayload
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.PongPayload
import com.metrolist.shared.listentogether.network.PublicRoomSummary
import com.metrolist.shared.listentogether.network.PublicRoomsPayload
import com.metrolist.shared.listentogether.network.ReconnectPayload
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.RejectJoinPayload
import com.metrolist.shared.listentogether.network.RejectSuggestionPayload
import com.metrolist.shared.listentogether.network.RoomReactionPayload
import com.metrolist.shared.listentogether.network.RoomCreatedPayload
import com.metrolist.shared.listentogether.network.RoomPrivacyPayload
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.ServerCapabilities
import com.metrolist.shared.listentogether.network.SetCoHostPayload
import com.metrolist.shared.listentogether.network.ServerRestartingPayload
import com.metrolist.shared.listentogether.network.SuggestTrackPayload
import com.metrolist.shared.listentogether.network.SuggestionApprovedPayload
import com.metrolist.shared.listentogether.network.SuggestionReceivedPayload
import com.metrolist.shared.listentogether.network.SuggestionRejectedPayload
import com.metrolist.shared.listentogether.network.SuggestionSubmittedPayload
import com.metrolist.shared.listentogether.network.SyncStatePayload
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.TransferHostPayload
import com.metrolist.shared.listentogether.network.UserDisconnectedPayload
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.listentogether.network.UserJoinedPayload
import com.metrolist.shared.listentogether.network.UserLeftPayload
import com.metrolist.shared.listentogether.network.UserReconnectedPayload
import com.metrolist.shared.listentogether.network.VoiceStatePayload
import com.metrolist.shared.listentogether.network.VoiceSignalPayload
import com.metrolist.shared.listentogether.network.knownMessageTypes
import com.metrolist.shared.listentogether.network.payloadMatchesMessageType
import com.metrolist.shared.listentogether.network.payloadlessMessageTypes
import com.metrolist.shared.listentogether.network.validatePlaybackPayload
import com.metrolist.shared.listentogether.network.validateRoomResponse
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class MessageCodec(
    override var compressionEnabled: Boolean = false,
) : ListenTogetherMessageCodec {
    companion object {
        private const val COMPRESSION_THRESHOLD = 100
        private const val MAX_ENVELOPE_BYTES = 256 * 1024
        private const val MAX_PAYLOAD_BYTES = 2 * 1024 * 1024
    }

    override fun encode(
        msgType: String,
        payload: Any?,
        requestId: Long,
    ): ByteArray = encodeProtobuf(msgType, payload, requestId)

    override fun decodeEnvelope(data: ByteArray): ListenTogetherEnvelope = decodeProtobuf(data)

    private fun encodeProtobuf(
        msgType: String,
        payload: Any?,
        requestId: Long,
    ): ByteArray {
        require(msgType in knownMessageTypes) { "Unsupported AuDuo message type: $msgType" }
        require(payloadMatchesMessageType(msgType, payload)) { "Invalid payload for AuDuo message type: $msgType" }
        var payloadBytes = byteArrayOf()
        var compressed = false

        if (payload != null) {
            // Chat, voice, reaction, and public-room payloads have no
            // generated protobuf type yet: the pinned metroproto submodule
            // revision does not include ChatMessagePayload,
            // VoiceSignalPayload, VoiceStatePayload, RoomReactionPayload,
            // PublicRoomsPayload, or RoomPrivacyPayload.
            // They are encoded by hand on the same wire format (see
            // docs/02-RELAY.md for the exact .proto additions). Replace these
            // branches with generated Listentogether types once the schema
            // gains them, keeping the field numbers unchanged.
            payloadBytes =
                toChatPayloadBytes(payload) ?: toVoicePayloadBytes(payload) ?: toReactionPayloadBytes(payload)
                    ?: toPublicRoomPayloadBytes(payload) ?: toCoHostPayloadBytes(payload)
                    ?: toProtoMessage(payload).toByteArray()
            require(payloadBytes.size <= MAX_PAYLOAD_BYTES) { "AuDuo payload exceeds the size limit" }

            if (compressionEnabled && payloadBytes.size > COMPRESSION_THRESHOLD) {
                val compressedBytes = compressData(payloadBytes)
                if (compressedBytes.size < payloadBytes.size) {
                    payloadBytes = compressedBytes
                    compressed = true
                }
            }
        }

        val envelope =
            Listentogether.Envelope
                .newBuilder()
                .setType(msgType)
                .setPayload(
                    com.google.protobuf.ByteString
                        .copyFrom(payloadBytes),
                ).setCompressed(compressed)
                .setRequestId(requestId)
                .build()

        return envelope.toByteArray().also {
            require(it.size <= MAX_ENVELOPE_BYTES) { "AuDuo envelope exceeds the size limit" }
        }
    }

    private fun decodeProtobuf(data: ByteArray): ListenTogetherEnvelope {
        require(data.size <= MAX_ENVELOPE_BYTES) { "AuDuo envelope exceeds the size limit" }
        val envelope = Listentogether.Envelope.parseFrom(data)
        require(envelope.type in knownMessageTypes) { "Unsupported AuDuo message type: ${envelope.type}" }

        var payloadBytes = envelope.payload.toByteArray()

        if (envelope.compressed) {
            payloadBytes = decompressData(payloadBytes)
        }
        require(payloadBytes.size <= MAX_PAYLOAD_BYTES) { "AuDuo payload exceeds the size limit" }

        return ListenTogetherEnvelope(envelope.type, payloadBytes, envelope.requestId)
    }

    private fun compressData(data: ByteArray): ByteArray {
        val outputStream = ByteArrayOutputStream()
        GZIPOutputStream(outputStream).use { gzip ->
            gzip.write(data)
        }
        return outputStream.toByteArray()
    }

    private fun decompressData(data: ByteArray): ByteArray {
        try {
            return GZIPInputStream(ByteArrayInputStream(data)).use { gzip ->
                val output = ByteArrayOutputStream(minOf(data.size * 4, MAX_PAYLOAD_BYTES))
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = gzip.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= MAX_PAYLOAD_BYTES) {
                        "Compressed AuDuo payload exceeds the size limit"
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid compressed AuDuo payload", e)
        }
    }

    private fun toProtoMessage(payload: Any): com.google.protobuf.MessageLite =
        when (payload) {
            is CreateRoomPayload -> {
                Listentogether.CreateRoomPayload
                    .newBuilder()
                    .setUsername(payload.username)
                    .build()
            }

            is JoinRoomPayload -> {
                Listentogether.JoinRoomPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUsername(payload.username)
                    .build()
            }

            is ApproveJoinPayload -> {
                Listentogether.ApproveJoinPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .build()
            }

            is RejectJoinPayload -> {
                Listentogether.RejectJoinPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is PlaybackActionPayload -> {
                val builder =
                    Listentogether.PlaybackActionPayload
                        .newBuilder()
                        .setAction(payload.action)
                        .setPosition(payload.position ?: 0)
                        .setInsertNext(payload.insertNext ?: false)
                        .setVolume(payload.volume ?: 1f)
                        .setServerTime(payload.serverTime ?: 0)
                        .setRevision(payload.revision)
                        .setCapturedAtServerTime(payload.capturedAtServerTime ?: 0)
                        .setReplaceQueue(payload.replaceQueue)
                        .setHostSequence(payload.hostSequence)

                payload.trackId?.let { builder.setTrackId(it) }
                payload.originUserId?.let { builder.setOriginUserId(it) }
                payload.trackInfo?.let { builder.setTrackInfo(trackInfoToProto(it)) }
                payload.queueTitle?.let { builder.setQueueTitle(it) }
                payload.queue?.forEach { track ->
                    builder.addQueue(trackInfoToProto(track))
                }

                builder.build()
            }

            is PingPayload -> {
                Listentogether.PingPayload
                    .newBuilder()
                    .setClientTime(payload.clientTime)
                    .setSequence(payload.sequence)
                    .setHasPosition(payload.hasPosition)
                    .setTrackId(payload.trackId ?: "")
                    .setPosition(payload.position)
                    .setPositionCapturedAtServerTime(payload.positionCapturedAtServerTime)
                    .setHasStateHash(payload.hasStateHash)
                    .setStateHash(payload.stateHash.toInt())
                    .build()
            }

            is BufferReadyPayload -> {
                Listentogether.BufferReadyPayload
                    .newBuilder()
                    .setTrackId(payload.trackId)
                    .setTrackRevision(payload.trackRevision)
                    .build()
            }

            is KickUserPayload -> {
                Listentogether.KickUserPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is SuggestTrackPayload -> {
                val builder = Listentogether.SuggestTrackPayload.newBuilder()
                payload.trackInfo.let { builder.setTrackInfo(trackInfoToProto(it)) }
                builder.build()
            }

            is ApproveSuggestionPayload -> {
                Listentogether.ApproveSuggestionPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .build()
            }

            is RejectSuggestionPayload -> {
                Listentogether.RejectSuggestionPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is ReconnectPayload -> {
                Listentogether.ReconnectPayload
                    .newBuilder()
                    .setSessionToken(payload.sessionToken)
                    .build()
            }

            is ClientCapabilities -> {
                Listentogether.ClientCapabilities
                    .newBuilder()
                    .setSupportsProtobuf(payload.supportsProtobuf)
                    .setSupportsCompression(payload.supportsCompression)
                    .setClientVersion(payload.clientVersion)
                    .addAllFeatures(payload.features)
                    .build()
            }

            is ServerCapabilities -> {
                Listentogether.ServerCapabilities
                    .newBuilder()
                    .setSupportsProtobuf(payload.supportsProtobuf)
                    .setSupportsCompression(payload.supportsCompression)
                    .setServerVersion(payload.serverVersion)
                    .addAllFeatures(payload.features)
                    .setCanHost(payload.canHost)
                    .build()
            }

            is ServerRestartingPayload -> {
                Listentogether.ServerRestartingPayload
                    .newBuilder()
                    .setEtaMs(payload.etaMs)
                    .setReason(payload.reason ?: "")
                    .build()
            }

            is SuggestionSubmittedPayload -> {
                Listentogether.SuggestionSubmittedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setTrackInfo(trackInfoToProto(payload.trackInfo))
                    .build()
            }

            is TransferHostPayload -> {
                Listentogether.TransferHostPayload
                    .newBuilder()
                    .setNewHostId(payload.newHostId)
                    .build()
            }

            is RoomCreatedPayload -> {
                Listentogether.RoomCreatedPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUserId(payload.userId)
                    .setSessionToken(payload.sessionToken)
                    .build()
            }

            is JoinRequestPayload -> {
                Listentogether.JoinRequestPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is JoinApprovedPayload -> {
                Listentogether.JoinApprovedPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUserId(payload.userId)
                    .setSessionToken(payload.sessionToken)
                    .setState(roomStateToProto(payload.state))
                    .build()
            }

            is JoinRejectedPayload -> {
                Listentogether.JoinRejectedPayload
                    .newBuilder()
                    .setReason(payload.reason)
                    .build()
            }

            is UserJoinedPayload -> {
                Listentogether.UserJoinedPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is UserLeftPayload -> {
                Listentogether.UserLeftPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is BufferWaitPayload -> {
                Listentogether.BufferWaitPayload
                    .newBuilder()
                    .setTrackId(payload.trackId)
                    .addAllWaitingFor(payload.waitingFor)
                    .build()
            }

            is BufferCompletePayload -> {
                Listentogether.BufferCompletePayload
                    .newBuilder()
                    .setTrackId(payload.trackId)
                    .build()
            }

            is ErrorPayload -> {
                Listentogether.ErrorPayload
                    .newBuilder()
                    .setCode(payload.code)
                    .setMessage(payload.message)
                    .build()
            }

            is PongPayload -> {
                Listentogether.PongPayload
                    .newBuilder()
                    .setClientTime(payload.clientTime)
                    .setServerReceiveTime(payload.serverReceiveTime)
                    .setServerSendTime(payload.serverSendTime)
                    .setSequence(payload.sequence)
                    .setDriftValid(payload.driftValid)
                    .setDriftMs(payload.driftMs)
                    .setStateMismatch(payload.stateMismatch)
                    .build()
            }

            is HostChangedPayload -> {
                Listentogether.HostChangedPayload
                    .newBuilder()
                    .setNewHostId(payload.newHostId)
                    .setNewHostName(payload.newHostName)
                    .build()
            }

            is KickedPayload -> {
                Listentogether.KickedPayload
                    .newBuilder()
                    .setReason(payload.reason)
                    .build()
            }

            is SyncStatePayload -> {
                val builder =
                    Listentogether.SyncStatePayload
                        .newBuilder()
                        .setIsPlaying(payload.isPlaying)
                        .setPosition(payload.position)
                        .setLastUpdate(payload.lastUpdate)
                        .setRevision(payload.revision)
                payload.currentTrack?.let { builder.setCurrentTrack(trackInfoToProto(it)) }
                payload.queue?.forEach { builder.addQueue(trackInfoToProto(it)) }
                payload.volume?.let { builder.setVolume(it) }
                payload.queueTitle?.let { builder.setQueueTitle(it) }
                builder.build()
            }

            is ReconnectedPayload -> {
                Listentogether.ReconnectedPayload
                    .newBuilder()
                    .setRoomCode(payload.roomCode)
                    .setUserId(payload.userId)
                    .setState(roomStateToProto(payload.state))
                    .setIsHost(payload.isHost)
                    .build()
            }

            is UserReconnectedPayload -> {
                Listentogether.UserReconnectedPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is UserDisconnectedPayload -> {
                Listentogether.UserDisconnectedPayload
                    .newBuilder()
                    .setUserId(payload.userId)
                    .setUsername(payload.username)
                    .build()
            }

            is SuggestionReceivedPayload -> {
                Listentogether.SuggestionReceivedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setFromUserId(payload.fromUserId)
                    .setFromUsername(payload.fromUsername)
                    .setTrackInfo(trackInfoToProto(payload.trackInfo))
                    .build()
            }

            is SuggestionApprovedPayload -> {
                Listentogether.SuggestionApprovedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setTrackInfo(trackInfoToProto(payload.trackInfo))
                    .build()
            }

            is SuggestionRejectedPayload -> {
                Listentogether.SuggestionRejectedPayload
                    .newBuilder()
                    .setSuggestionId(payload.suggestionId)
                    .setReason(payload.reason.orEmpty())
                    .build()
            }

            else -> {
                throw IllegalArgumentException("Unsupported payload type: ${payload::class.simpleName}")
            }
        }

    override fun decodePayload(
        msgType: String,
        payloadBytes: ByteArray,
    ): Any? {
        require(msgType in knownMessageTypes) { "Unsupported AuDuo message type: $msgType" }
        require(payloadBytes.size <= MAX_PAYLOAD_BYTES) { "AuDuo payload exceeds the size limit" }
        if (payloadBytes.isEmpty() && msgType in payloadlessMessageTypes) return null

        return decodeProtobufPayload(msgType, payloadBytes).also(::validatePlaybackPayload)
    }

    private fun decodeProtobufPayload(
        msgType: String,
        payloadBytes: ByteArray,
    ): Any =
        when (msgType) {
            MessageTypes.CREATE_ROOM -> {
                val pb = Listentogether.CreateRoomPayload.parseFrom(payloadBytes)
                CreateRoomPayload(pb.username)
            }

            MessageTypes.JOIN_ROOM -> {
                val pb = Listentogether.JoinRoomPayload.parseFrom(payloadBytes)
                JoinRoomPayload(pb.roomCode, pb.username)
            }

            MessageTypes.APPROVE_JOIN -> {
                val pb = Listentogether.ApproveJoinPayload.parseFrom(payloadBytes)
                ApproveJoinPayload(pb.userId)
            }

            MessageTypes.REJECT_JOIN -> {
                val pb = Listentogether.RejectJoinPayload.parseFrom(payloadBytes)
                RejectJoinPayload(pb.userId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.PLAYBACK_ACTION -> {
                decodePlaybackAction(payloadBytes)
            }

            MessageTypes.BUFFER_READY -> {
                val pb = Listentogether.BufferReadyPayload.parseFrom(payloadBytes)
                BufferReadyPayload(pb.trackId, pb.trackRevision)
            }

            MessageTypes.KICK_USER -> {
                val pb = Listentogether.KickUserPayload.parseFrom(payloadBytes)
                KickUserPayload(pb.userId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.TRANSFER_HOST -> {
                val pb = Listentogether.TransferHostPayload.parseFrom(payloadBytes)
                TransferHostPayload(pb.newHostId)
            }

            MessageTypes.PING -> {
                val pb = Listentogether.PingPayload.parseFrom(payloadBytes)
                PingPayload(
                    clientTime = pb.clientTime,
                    sequence = pb.sequence,
                    hasPosition = pb.hasPosition,
                    trackId = pb.trackId.takeIf { it.isNotEmpty() },
                    position = pb.position,
                    positionCapturedAtServerTime = pb.positionCapturedAtServerTime,
                    hasStateHash = pb.hasStateHash,
                    stateHash = pb.stateHash.toLong() and 0xFFFFFFFFL,
                )
            }

            MessageTypes.RECONNECT -> {
                val pb = Listentogether.ReconnectPayload.parseFrom(payloadBytes)
                ReconnectPayload(pb.sessionToken)
            }

            MessageTypes.SUGGEST_TRACK -> {
                val pb = Listentogether.SuggestTrackPayload.parseFrom(payloadBytes)
                SuggestTrackPayload(protoToTrackInfo(pb.trackInfo))
            }

            MessageTypes.APPROVE_SUGGESTION -> {
                val pb = Listentogether.ApproveSuggestionPayload.parseFrom(payloadBytes)
                ApproveSuggestionPayload(pb.suggestionId)
            }

            MessageTypes.REJECT_SUGGESTION -> {
                val pb = Listentogether.RejectSuggestionPayload.parseFrom(payloadBytes)
                RejectSuggestionPayload(pb.suggestionId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.ROOM_CREATED -> {
                val pb = Listentogether.RoomCreatedPayload.parseFrom(payloadBytes)
                require(pb.roomCode.isNotBlank() && pb.userId.isNotBlank() && pb.sessionToken.isNotBlank()) { "Missing room identifiers" }
                RoomCreatedPayload(pb.roomCode, pb.userId, pb.sessionToken)
            }

            MessageTypes.JOIN_REQUEST -> {
                val pb = Listentogether.JoinRequestPayload.parseFrom(payloadBytes)
                JoinRequestPayload(pb.userId, pb.username)
            }

            MessageTypes.JOIN_APPROVED -> {
                val pb = Listentogether.JoinApprovedPayload.parseFrom(payloadBytes)
                require(pb.hasState()) { "Missing room state" }
                require(pb.sessionToken.isNotBlank()) { "Missing room session token" }
                validateRoomResponse(pb.roomCode, pb.userId, protoToRoomState(pb.state))
                JoinApprovedPayload(
                    pb.roomCode,
                    pb.userId,
                    pb.sessionToken,
                    protoToRoomState(pb.state),
                )
            }

            MessageTypes.JOIN_REJECTED -> {
                val pb = Listentogether.JoinRejectedPayload.parseFrom(payloadBytes)
                JoinRejectedPayload(pb.reason)
            }

            MessageTypes.USER_JOINED -> {
                val pb = Listentogether.UserJoinedPayload.parseFrom(payloadBytes)
                UserJoinedPayload(pb.userId, pb.username)
            }

            MessageTypes.USER_LEFT -> {
                val pb = Listentogether.UserLeftPayload.parseFrom(payloadBytes)
                UserLeftPayload(pb.userId, pb.username)
            }

            MessageTypes.SYNC_PLAYBACK -> {
                decodePlaybackAction(payloadBytes)
            }

            MessageTypes.PONG -> {
                val pb = Listentogether.PongPayload.parseFrom(payloadBytes)
                PongPayload(
                    pb.clientTime,
                    pb.serverReceiveTime,
                    pb.serverSendTime,
                    pb.sequence,
                    pb.driftValid,
                    pb.driftMs,
                    pb.stateMismatch,
                )
            }

            MessageTypes.BUFFER_WAIT -> {
                val pb = Listentogether.BufferWaitPayload.parseFrom(payloadBytes)
                BufferWaitPayload(pb.trackId, pb.waitingForList)
            }

            MessageTypes.BUFFER_COMPLETE -> {
                val pb = Listentogether.BufferCompletePayload.parseFrom(payloadBytes)
                BufferCompletePayload(pb.trackId)
            }

            MessageTypes.ERROR -> {
                val pb = Listentogether.ErrorPayload.parseFrom(payloadBytes)
                ErrorPayload(pb.code, pb.message)
            }

            MessageTypes.HOST_CHANGED -> {
                val pb = Listentogether.HostChangedPayload.parseFrom(payloadBytes)
                HostChangedPayload(pb.newHostId, pb.newHostName)
            }

            MessageTypes.KICKED -> {
                val pb = Listentogether.KickedPayload.parseFrom(payloadBytes)
                KickedPayload(pb.reason)
            }

            MessageTypes.SYNC_STATE -> {
                val pb = Listentogether.SyncStatePayload.parseFrom(payloadBytes)
                SyncStatePayload(
                    currentTrack = if (pb.hasCurrentTrack()) protoToTrackInfo(pb.currentTrack) else null,
                    isPlaying = pb.isPlaying,
                    position = pb.position,
                    lastUpdate = pb.lastUpdate,
                    queue = pb.queueList.map { protoToTrackInfo(it) },
                    volume = pb.volume,
                    revision = pb.revision,
                    queueTitle = pb.queueTitle.takeIf { it.isNotEmpty() },
                )
            }

            MessageTypes.RECONNECTED -> {
                val pb = Listentogether.ReconnectedPayload.parseFrom(payloadBytes)
                require(pb.hasState()) { "Missing room state" }
                validateRoomResponse(pb.roomCode, pb.userId, protoToRoomState(pb.state))
                ReconnectedPayload(
                    pb.roomCode,
                    pb.userId,
                    protoToRoomState(pb.state),
                    pb.isHost,
                )
            }

            MessageTypes.USER_RECONNECTED -> {
                val pb = Listentogether.UserReconnectedPayload.parseFrom(payloadBytes)
                UserReconnectedPayload(pb.userId, pb.username)
            }

            MessageTypes.USER_DISCONNECTED -> {
                val pb = Listentogether.UserDisconnectedPayload.parseFrom(payloadBytes)
                UserDisconnectedPayload(pb.userId, pb.username)
            }

            MessageTypes.SUGGESTION_RECEIVED -> {
                val pb = Listentogether.SuggestionReceivedPayload.parseFrom(payloadBytes)
                SuggestionReceivedPayload(
                    pb.suggestionId,
                    pb.fromUserId,
                    pb.fromUsername,
                    protoToTrackInfo(pb.trackInfo),
                )
            }

            MessageTypes.SUGGESTION_APPROVED -> {
                val pb = Listentogether.SuggestionApprovedPayload.parseFrom(payloadBytes)
                SuggestionApprovedPayload(
                    pb.suggestionId,
                    protoToTrackInfo(pb.trackInfo),
                )
            }

            MessageTypes.SUGGESTION_REJECTED -> {
                val pb = Listentogether.SuggestionRejectedPayload.parseFrom(payloadBytes)
                SuggestionRejectedPayload(pb.suggestionId, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.CLIENT_CAPABILITIES -> {
                val pb = Listentogether.ClientCapabilities.parseFrom(payloadBytes)
                ClientCapabilities(pb.supportsProtobuf, pb.supportsCompression, pb.clientVersion, pb.featuresList)
            }

            MessageTypes.SERVER_CAPABILITIES -> {
                val pb = Listentogether.ServerCapabilities.parseFrom(payloadBytes)
                ServerCapabilities(pb.supportsProtobuf, pb.supportsCompression, pb.serverVersion, pb.featuresList, pb.canHost)
            }

            MessageTypes.SERVER_RESTARTING -> {
                val pb = Listentogether.ServerRestartingPayload.parseFrom(payloadBytes)
                ServerRestartingPayload(pb.etaMs, pb.reason.takeIf { it.isNotEmpty() })
            }

            MessageTypes.SUGGESTION_SUBMITTED -> {
                val pb = Listentogether.SuggestionSubmittedPayload.parseFrom(payloadBytes)
                SuggestionSubmittedPayload(pb.suggestionId, protoToTrackInfo(pb.trackInfo))
            }

            MessageTypes.CHAT_MESSAGE -> {
                decodeChatMessage(payloadBytes)
            }

            MessageTypes.VOICE_OFFER, MessageTypes.VOICE_ANSWER, MessageTypes.VOICE_ICE -> {
                decodeVoiceSignal(payloadBytes)
            }

            MessageTypes.VOICE_STATE -> {
                decodeVoiceState(payloadBytes)
            }

            MessageTypes.ROOM_REACTION -> {
                decodeRoomReaction(payloadBytes)
            }

            MessageTypes.PUBLIC_ROOMS -> {
                decodePublicRooms(payloadBytes)
            }

            MessageTypes.SET_ROOM_PRIVACY, MessageTypes.ROOM_PRIVACY_CHANGED -> {
                decodeRoomPrivacy(payloadBytes)
            }

            MessageTypes.SET_CO_HOST, MessageTypes.CO_HOST_CHANGED -> {
                decodeSetCoHost(payloadBytes)
            }

            else -> {
                throw IllegalArgumentException("Unsupported AuDuo message type: $msgType")
            }
        }

    // Hand-rolled protobuf wire encoding for the chat payload, matching the
    // PortableMessageCodec field-for-field: empty strings and zero sentAtMs
    // are omitted, exactly like proto3 defaults.
    private fun toChatPayloadBytes(payload: Any): ByteArray? =
        when (payload) {
            is ChatMessagePayload -> encodeChatMessage(payload)
            else -> null
        }

    private fun encodeChatMessage(payload: ChatMessagePayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        if (payload.messageId.isNotEmpty()) coded.writeString(1, payload.messageId)
        if (payload.fromUserId.isNotEmpty()) coded.writeString(2, payload.fromUserId)
        if (payload.fromUsername.isNotEmpty()) coded.writeString(3, payload.fromUsername)
        if (payload.text.isNotEmpty()) coded.writeString(4, payload.text)
        if (payload.sentAtMs != 0L) coded.writeInt64(5, payload.sentAtMs)
        payload.mentions.forEach { mention ->
            if (mention.isNotEmpty()) coded.writeString(6, mention)
        }
        if (payload.system) coded.writeBool(7, true)
        if (!payload.systemKind.isNullOrEmpty()) coded.writeString(8, payload.systemKind)
        coded.flush()
        return output.toByteArray()
    }

    private fun decodeChatMessage(payloadBytes: ByteArray): ChatMessagePayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        var messageId = ""
        var fromUserId = ""
        var fromUsername = ""
        var text = ""
        var sentAtMs = 0L
        val mentions = mutableListOf<String>()
        var system = false
        var systemKind: String? = null
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> messageId = input.readStringRequireUtf8()
                2 -> fromUserId = input.readStringRequireUtf8()
                3 -> fromUsername = input.readStringRequireUtf8()
                4 -> text = input.readStringRequireUtf8()
                5 -> sentAtMs = input.readInt64()
                6 -> mentions.add(input.readStringRequireUtf8())
                7 -> system = input.readBool()
                8 -> systemKind = input.readStringRequireUtf8().takeIf { it.isNotEmpty() }
                else -> if (!input.skipField(tag)) break
            }
        }
        return ChatMessagePayload(messageId, fromUserId, fromUsername, text, sentAtMs, mentions, system, systemKind)
    }

    // Hand-rolled protobuf wire encoding for the public-room payloads,
    // matching the PortableMessageCodec field-for-field: empty strings,
    // zero counts, and false booleans are omitted, exactly like proto3
    // defaults.
    private fun toPublicRoomPayloadBytes(payload: Any): ByteArray? =
        when (payload) {
            is PublicRoomsPayload -> encodePublicRooms(payload)
            is RoomPrivacyPayload -> encodeRoomPrivacy(payload)
            else -> null
        }

    private fun encodePublicRooms(payload: PublicRoomsPayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        payload.rooms.forEach { room ->
            val summaryOutput = ByteArrayOutputStream()
            val summary = CodedOutputStream.newInstance(summaryOutput)
            if (room.roomCode.isNotEmpty()) summary.writeString(1, room.roomCode)
            if (room.hostName.isNotEmpty()) summary.writeString(2, room.hostName)
            if (!room.roomName.isNullOrEmpty()) summary.writeString(3, room.roomName)
            if (room.memberCount != 0) summary.writeInt32(4, room.memberCount)
            if (!room.currentTrackTitle.isNullOrEmpty()) summary.writeString(5, room.currentTrackTitle)
            if (room.requireApproval) summary.writeBool(6, true)
            summary.flush()
            coded.writeByteArray(1, summaryOutput.toByteArray())
        }
        coded.flush()
        return output.toByteArray()
    }

    private fun decodePublicRooms(payloadBytes: ByteArray): PublicRoomsPayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        val rooms = mutableListOf<PublicRoomSummary>()
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> rooms.add(decodePublicRoomSummary(input.readByteArray()))
                else -> if (!input.skipField(tag)) break
            }
        }
        return PublicRoomsPayload(rooms)
    }

    private fun decodePublicRoomSummary(payloadBytes: ByteArray): PublicRoomSummary {
        val input = CodedInputStream.newInstance(payloadBytes)
        var roomCode = ""
        var hostName = ""
        var roomName: String? = null
        var memberCount = 0
        var currentTrackTitle: String? = null
        var requireApproval = false
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> roomCode = input.readStringRequireUtf8()
                2 -> hostName = input.readStringRequireUtf8()
                3 -> roomName = input.readStringRequireUtf8().takeIf { it.isNotEmpty() }
                4 -> memberCount = input.readInt32()
                5 -> currentTrackTitle = input.readStringRequireUtf8().takeIf { it.isNotEmpty() }
                6 -> requireApproval = input.readBool()
                else -> if (!input.skipField(tag)) break
            }
        }
        return PublicRoomSummary(roomCode, hostName, roomName, memberCount, currentTrackTitle, requireApproval)
    }

    private fun encodeRoomPrivacy(payload: RoomPrivacyPayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        if (payload.visibility.isNotEmpty()) coded.writeString(1, payload.visibility)
        if (payload.requireApproval) coded.writeBool(2, true)
        if (!payload.roomName.isNullOrEmpty()) coded.writeString(3, payload.roomName)
        coded.flush()
        return output.toByteArray()
    }

    private fun decodeRoomPrivacy(payloadBytes: ByteArray): RoomPrivacyPayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        var visibility = ""
        var requireApproval = false
        var roomName: String? = null
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> visibility = input.readStringRequireUtf8()
                2 -> requireApproval = input.readBool()
                3 -> roomName = input.readStringRequireUtf8().takeIf { it.isNotEmpty() }
                else -> if (!input.skipField(tag)) break
            }
        }
        return RoomPrivacyPayload(visibility, requireApproval, roomName)
    }

    // Hand-rolled protobuf wire encoding for the co-host payload, matching
    // the PortableMessageCodec field-for-field: 1 user_id, 2 is_co_host.
    private fun toCoHostPayloadBytes(payload: Any): ByteArray? =
        when (payload) {
            is SetCoHostPayload -> encodeSetCoHost(payload)
            else -> null
        }

    private fun encodeSetCoHost(payload: SetCoHostPayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        if (payload.userId.isNotEmpty()) coded.writeString(1, payload.userId)
        if (payload.isCoHost) coded.writeBool(2, true)
        coded.flush()
        return output.toByteArray()
    }

    private fun decodeSetCoHost(payloadBytes: ByteArray): SetCoHostPayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        var userId = ""
        var isCoHost = false
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> userId = input.readStringRequireUtf8()
                2 -> isCoHost = input.readBool()
                else -> if (!input.skipField(tag)) break
            }
        }
        return SetCoHostPayload(userId, isCoHost)
    }

    // Hand-rolled protobuf wire encoding for the voice payloads, matching the
    // PortableMessageCodec field-for-field: empty strings and false booleans
    // are omitted, exactly like proto3 defaults. The symmetric codec test
    // pins the byte output of both codecs against each other.
    private fun toVoicePayloadBytes(payload: Any): ByteArray? =
        when (payload) {
            is VoiceSignalPayload -> encodeVoiceSignal(payload)
            is VoiceStatePayload -> encodeVoiceState(payload)
            else -> null
        }

    private fun encodeVoiceSignal(payload: VoiceSignalPayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        if (payload.fromUserId.isNotEmpty()) coded.writeString(1, payload.fromUserId)
        if (payload.targetUserId.isNotEmpty()) coded.writeString(2, payload.targetUserId)
        if (payload.data.isNotEmpty()) coded.writeString(3, payload.data)
        coded.flush()
        return output.toByteArray()
    }

    private fun encodeVoiceState(payload: VoiceStatePayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        if (payload.userId.isNotEmpty()) coded.writeString(1, payload.userId)
        if (payload.micEnabled) coded.writeBool(2, true)
        coded.flush()
        return output.toByteArray()
    }

    private fun decodeVoiceSignal(payloadBytes: ByteArray): VoiceSignalPayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        var fromUserId = ""
        var targetUserId = ""
        var data = ""
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> fromUserId = input.readStringRequireUtf8()
                2 -> targetUserId = input.readStringRequireUtf8()
                3 -> data = input.readStringRequireUtf8()
                else -> if (!input.skipField(tag)) break
            }
        }
        return VoiceSignalPayload(fromUserId, targetUserId, data)
    }

    private fun decodeVoiceState(payloadBytes: ByteArray): VoiceStatePayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        var userId = ""
        var micEnabled = false
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> userId = input.readStringRequireUtf8()
                2 -> micEnabled = input.readBool()
                else -> if (!input.skipField(tag)) break
            }
        }
        return VoiceStatePayload(userId, micEnabled)
    }

    // Hand-rolled protobuf wire encoding for the room reaction payload,
    // matching the PortableMessageCodec field-for-field.
    private fun toReactionPayloadBytes(payload: Any): ByteArray? =
        when (payload) {
            is RoomReactionPayload -> encodeRoomReaction(payload)
            else -> null
        }

    private fun encodeRoomReaction(payload: RoomReactionPayload): ByteArray {
        val output = ByteArrayOutputStream()
        val coded = CodedOutputStream.newInstance(output)
        if (payload.reactionId.isNotEmpty()) coded.writeString(1, payload.reactionId)
        if (payload.fromUserId.isNotEmpty()) coded.writeString(2, payload.fromUserId)
        if (payload.fromUsername.isNotEmpty()) coded.writeString(3, payload.fromUsername)
        if (payload.kind.isNotEmpty()) coded.writeString(4, payload.kind)
        if (payload.sentAtMs != 0L) coded.writeInt64(5, payload.sentAtMs)
        coded.flush()
        return output.toByteArray()
    }

    private fun decodeRoomReaction(payloadBytes: ByteArray): RoomReactionPayload {
        val input = CodedInputStream.newInstance(payloadBytes)
        var reactionId = ""
        var fromUserId = ""
        var fromUsername = ""
        var kind = ""
        var sentAtMs = 0L
        while (true) {
            val tag = input.readTag()
            if (tag == 0) break
            when (WireFormat.getTagFieldNumber(tag)) {
                1 -> reactionId = input.readStringRequireUtf8()
                2 -> fromUserId = input.readStringRequireUtf8()
                3 -> fromUsername = input.readStringRequireUtf8()
                4 -> kind = input.readStringRequireUtf8()
                5 -> sentAtMs = input.readInt64()
                else -> if (!input.skipField(tag)) break
            }
        }
        return RoomReactionPayload(reactionId, fromUserId, fromUsername, kind, sentAtMs)
    }

    private fun decodePlaybackAction(payloadBytes: ByteArray): PlaybackActionPayload {
        val pb = Listentogether.PlaybackActionPayload.parseFrom(payloadBytes)
        return PlaybackActionPayload(
            action = pb.action,
            trackId = pb.trackId.takeIf { it.isNotEmpty() },
            position = pb.position,
            trackInfo = if (pb.hasTrackInfo()) protoToTrackInfo(pb.trackInfo) else null,
            insertNext = pb.insertNext.takeIf { it },
            queue = pb.queueList.map(::protoToTrackInfo),
            queueTitle = pb.queueTitle.takeIf { it.isNotEmpty() },
            volume = pb.volume,
            serverTime = pb.serverTime.takeIf { it > 0 },
            revision = pb.revision,
            capturedAtServerTime = pb.capturedAtServerTime.takeIf { it > 0 },
            replaceQueue = pb.replaceQueue,
            originUserId = pb.originUserId.takeIf { it.isNotEmpty() },
            hostSequence = pb.hostSequence,
        )
    }

    private fun trackInfoToProto(track: TrackInfo): Listentogether.TrackInfo =
        Listentogether.TrackInfo
            .newBuilder()
            .setId(track.id)
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbum(track.album ?: "")
            .setDuration(track.duration)
            .setThumbnail(track.thumbnail ?: "")
            .setSuggestedBy(track.suggestedBy ?: "")
            .build()

    private fun roomStateToProto(state: RoomState): Listentogether.RoomState {
        val builder =
            Listentogether.RoomState
                .newBuilder()
                .setRoomCode(state.roomCode)
                .setHostId(state.hostId)
                .addAllUsers(state.users.map(::userInfoToProto))
                .setIsPlaying(state.isPlaying)
                .setPosition(state.position)
                .setLastUpdate(state.lastUpdate)
                .setVolume(state.volume)
                .addAllQueue(state.queue.map(::trackInfoToProto))
                .setRevision(state.revision)
                .setQueueTitle(state.queueTitle ?: "")
        state.currentTrack?.let { builder.setCurrentTrack(trackInfoToProto(it)) }
        return builder.build()
    }

    private fun userInfoToProto(user: UserInfo): Listentogether.UserInfo {
        val builder =
            Listentogether.UserInfo
                .newBuilder()
                .setUserId(user.userId)
                .setUsername(user.username)
                .setIsHost(user.isHost)
                .setIsConnected(user.isConnected)
        // Field 5 is_co_host dan 6 joined_at_ms belum ada di skema proto
        // generated; ditempel manual sebagai varint (protobuf lite Android
        // tidak punya UnknownFieldSet), persis wire PortableMessageCodec.
        val base = builder.build()
        if (!user.isCoHost && user.joinedAtMs == 0L) return base
        val extra = java.io.ByteArrayOutputStream()
        fun varintField(field: Int, value: Long) {
            var tag = (field shl 3).toLong()
            while (true) { val b = (tag and 0x7F).toInt(); tag = tag ushr 7; if (tag == 0L) { extra.write(b); break }; extra.write(b or 0x80) }
            var v = value
            while (true) { val b = (v and 0x7F).toInt(); v = v ushr 7; if (v == 0L) { extra.write(b); break }; extra.write(b or 0x80) }
        }
        if (user.isCoHost) varintField(5, 1L)
        if (user.joinedAtMs != 0L) varintField(6, user.joinedAtMs)
        return Listentogether.UserInfo.parseFrom(base.toByteArray() + extra.toByteArray())
    }

    private fun unknownVarint(bytes: ByteArray, wantedField: Int): Long {
        var i = 0; var result = 0L
        fun readVarint(): Long { var shift = 0; var value = 0L; while (i < bytes.size) { val b = bytes[i++].toInt() and 0xFF; value = value or ((b and 0x7F).toLong() shl shift); if (b and 0x80 == 0) break; shift += 7 }; return value }
        while (i < bytes.size) {
            val tag = readVarint(); val field = (tag ushr 3).toInt(); val wire = (tag and 7).toInt()
            when (wire) {
                0 -> { val v = readVarint(); if (field == wantedField) result = v }
                1 -> i += 8
                2 -> { val len = readVarint().toInt(); i += len }
                5 -> i += 4
                else -> return result
            }
        }
        return result
    }

    private fun protoToTrackInfo(proto: Listentogether.TrackInfo): TrackInfo =
        TrackInfo(
            id = proto.id,
            title = proto.title,
            artist = proto.artist,
            album = proto.album.takeIf { it.isNotEmpty() },
            duration = proto.duration,
            thumbnail = proto.thumbnail.takeIf { it.isNotEmpty() },
            suggestedBy = proto.suggestedBy.takeIf { it.isNotEmpty() },
        )

    private fun protoToUserInfo(proto: Listentogether.UserInfo): UserInfo =
        UserInfo(
            userId = proto.userId,
            username = proto.username,
            isHost = proto.isHost,
            isConnected = proto.isConnected,
            isCoHost = unknownVarint(proto.toByteArray(), 5) != 0L,
            joinedAtMs = unknownVarint(proto.toByteArray(), 6),
        )

    private fun protoToRoomState(proto: Listentogether.RoomState): RoomState =
        RoomState(
            roomCode = proto.roomCode,
            hostId = proto.hostId,
            users = proto.usersList.map { protoToUserInfo(it) },
            currentTrack = if (proto.hasCurrentTrack()) protoToTrackInfo(proto.currentTrack) else null,
            isPlaying = proto.isPlaying,
            position = proto.position,
            lastUpdate = proto.lastUpdate,
            volume = proto.volume,
            queue = proto.queueList.map { protoToTrackInfo(it) },
            revision = proto.revision,
            queueTitle = proto.queueTitle.takeIf { it.isNotEmpty() },
        )
}
