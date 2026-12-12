package com.metrolist.shared.listentogether.network

internal fun validatePlaybackPayload(payload: Any?) {
    fun validateNumbers(
        position: Long?,
        volume: Float?,
        revision: Long,
    ) {
        require(position == null || position >= 0L) { "Invalid playback position" }
        require(volume == null || (volume.isFinite() && volume in 0f..1f)) { "Invalid playback volume" }
        require(revision >= 0L) { "Unsupported playback revision" }
    }

    when (payload) {
        is ChatMessagePayload -> {
            require(payload.text.isNotBlank()) { "Chat message text is blank" }
            require(payload.text.length <= MAX_CHAT_TEXT_LENGTH) { "Chat message text is too long" }
            require(payload.sentAtMs >= 0L) { "Invalid chat message timestamp" }
            require(payload.mentions.size <= 100) { "Too many chat mentions" }
            require(payload.mentions.all { it.isNotBlank() && it.length <= 200 }) { "Invalid chat mention" }
            require((payload.systemKind?.length ?: 0) <= 100) { "Invalid chat system kind" }
        }
        is PublicRoomsPayload -> {
            require(payload.rooms.size <= 1_000) { "Too many public rooms" }
            require(payload.rooms.all { it.roomCode.isNotBlank() && it.memberCount >= 0 }) {
                "Invalid public room summary"
            }
        }
        is SetCoHostPayload -> {
            require(payload.userId.isNotBlank()) { "Co-host update has no user" }
        }
        is RoomPrivacyPayload -> {
            require(payload.visibility in RoomVisibility.all) { "Unknown room visibility" }
            require((payload.roomName?.length ?: 0) <= 200) { "Room name is too long" }
        }
        is PlaybackActionPayload -> validateNumbers(payload.position, payload.volume, payload.revision)
        is SyncStatePayload -> validateNumbers(payload.position, payload.volume, payload.revision)
        is JoinApprovedPayload -> validateNumbers(payload.state.position, payload.state.volume, payload.state.revision)
        is ReconnectedPayload -> validateNumbers(payload.state.position, payload.state.volume, payload.state.revision)
        is VoiceSignalPayload -> {
            require(payload.targetUserId.isNotBlank()) { "Voice signal has no target user" }
            require(payload.data.isNotBlank()) { "Voice signal has no data" }
            require(payload.data.encodeToByteArray().size <= MAX_VOICE_SIGNAL_BYTES) { "Voice signal exceeds the size limit" }
        }
        is VoiceStatePayload -> {
            require(payload.userId.isNotBlank()) { "Voice state has no user" }
        }
        is RoomReactionPayload -> {
            require(payload.kind in RoomReactions.all) { "Unknown room reaction" }
            require(payload.sentAtMs >= 0L) { "Invalid room reaction timestamp" }
        }
    }
}

internal fun payloadMatchesMessageType(
    msgType: String,
    payload: Any?,
): Boolean =
    when (msgType) {
        MessageTypes.LEAVE_ROOM, MessageTypes.REQUEST_SYNC, MessageTypes.LIST_PUBLIC_ROOMS -> payload == null
        MessageTypes.PUBLIC_ROOMS -> payload is PublicRoomsPayload
        MessageTypes.SET_ROOM_PRIVACY, MessageTypes.ROOM_PRIVACY_CHANGED -> payload is RoomPrivacyPayload
        MessageTypes.SET_CO_HOST, MessageTypes.CO_HOST_CHANGED -> payload is SetCoHostPayload
        MessageTypes.CREATE_ROOM -> payload is CreateRoomPayload
        MessageTypes.JOIN_ROOM -> payload is JoinRoomPayload
        MessageTypes.APPROVE_JOIN -> payload is ApproveJoinPayload
        MessageTypes.REJECT_JOIN -> payload is RejectJoinPayload
        MessageTypes.PLAYBACK_ACTION, MessageTypes.SYNC_PLAYBACK -> payload is PlaybackActionPayload
        MessageTypes.BUFFER_READY -> payload is BufferReadyPayload
        MessageTypes.KICK_USER -> payload is KickUserPayload
        MessageTypes.TRANSFER_HOST -> payload is TransferHostPayload
        MessageTypes.PING -> payload is PingPayload
        MessageTypes.RECONNECT -> payload is ReconnectPayload
        MessageTypes.SUGGEST_TRACK -> payload is SuggestTrackPayload
        MessageTypes.CHAT_MESSAGE -> payload is ChatMessagePayload
        MessageTypes.APPROVE_SUGGESTION -> payload is ApproveSuggestionPayload
        MessageTypes.REJECT_SUGGESTION -> payload is RejectSuggestionPayload
        MessageTypes.CLIENT_CAPABILITIES -> payload is ClientCapabilities
        MessageTypes.ROOM_CREATED -> payload is RoomCreatedPayload
        MessageTypes.JOIN_REQUEST -> payload is JoinRequestPayload
        MessageTypes.JOIN_APPROVED -> payload is JoinApprovedPayload
        MessageTypes.JOIN_REJECTED -> payload is JoinRejectedPayload
        MessageTypes.USER_JOINED -> payload is UserJoinedPayload
        MessageTypes.USER_LEFT -> payload is UserLeftPayload
        MessageTypes.BUFFER_WAIT -> payload is BufferWaitPayload
        MessageTypes.BUFFER_COMPLETE -> payload is BufferCompletePayload
        MessageTypes.ERROR -> payload is ErrorPayload
        MessageTypes.PONG -> payload is PongPayload
        MessageTypes.HOST_CHANGED -> payload is HostChangedPayload
        MessageTypes.KICKED -> payload is KickedPayload
        MessageTypes.SYNC_STATE -> payload is SyncStatePayload
        MessageTypes.RECONNECTED -> payload is ReconnectedPayload
        MessageTypes.USER_RECONNECTED -> payload is UserReconnectedPayload
        MessageTypes.USER_DISCONNECTED -> payload is UserDisconnectedPayload
        MessageTypes.SUGGESTION_RECEIVED -> payload is SuggestionReceivedPayload
        MessageTypes.SUGGESTION_APPROVED -> payload is SuggestionApprovedPayload
        MessageTypes.SUGGESTION_REJECTED -> payload is SuggestionRejectedPayload
        MessageTypes.SERVER_CAPABILITIES -> payload is ServerCapabilities
        MessageTypes.ACK -> payload == null
        MessageTypes.SERVER_RESTARTING -> payload is ServerRestartingPayload
        MessageTypes.SUGGESTION_SUBMITTED -> payload is SuggestionSubmittedPayload
        MessageTypes.VOICE_OFFER, MessageTypes.VOICE_ANSWER, MessageTypes.VOICE_ICE -> payload is VoiceSignalPayload
        MessageTypes.VOICE_STATE -> payload is VoiceStatePayload
        MessageTypes.ROOM_REACTION -> payload is RoomReactionPayload
        else -> false
    }

internal val knownMessageTypes =
    setOf(
        MessageTypes.CREATE_ROOM,
        MessageTypes.JOIN_ROOM,
        MessageTypes.LEAVE_ROOM,
        MessageTypes.APPROVE_JOIN,
        MessageTypes.REJECT_JOIN,
        MessageTypes.PLAYBACK_ACTION,
        MessageTypes.BUFFER_READY,
        MessageTypes.KICK_USER,
        MessageTypes.TRANSFER_HOST,
        MessageTypes.PING,
        MessageTypes.REQUEST_SYNC,
        MessageTypes.RECONNECT,
        MessageTypes.SUGGEST_TRACK,
        MessageTypes.APPROVE_SUGGESTION,
        MessageTypes.REJECT_SUGGESTION,
        MessageTypes.ROOM_CREATED,
        MessageTypes.JOIN_REQUEST,
        MessageTypes.JOIN_APPROVED,
        MessageTypes.JOIN_REJECTED,
        MessageTypes.USER_JOINED,
        MessageTypes.USER_LEFT,
        MessageTypes.SYNC_PLAYBACK,
        MessageTypes.BUFFER_WAIT,
        MessageTypes.BUFFER_COMPLETE,
        MessageTypes.ERROR,
        MessageTypes.PONG,
        MessageTypes.HOST_CHANGED,
        MessageTypes.KICKED,
        MessageTypes.SYNC_STATE,
        MessageTypes.RECONNECTED,
        MessageTypes.USER_RECONNECTED,
        MessageTypes.USER_DISCONNECTED,
        MessageTypes.SUGGESTION_RECEIVED,
        MessageTypes.SUGGESTION_APPROVED,
        MessageTypes.SUGGESTION_REJECTED,
        MessageTypes.CLIENT_CAPABILITIES,
        MessageTypes.SERVER_CAPABILITIES,
        MessageTypes.ACK,
        MessageTypes.SERVER_RESTARTING,
        MessageTypes.SUGGESTION_SUBMITTED,
        MessageTypes.CHAT_MESSAGE,
        MessageTypes.VOICE_OFFER,
        MessageTypes.VOICE_ANSWER,
        MessageTypes.VOICE_ICE,
        MessageTypes.VOICE_STATE,
        MessageTypes.ROOM_REACTION,
        MessageTypes.LIST_PUBLIC_ROOMS,
        MessageTypes.PUBLIC_ROOMS,
        MessageTypes.SET_ROOM_PRIVACY,
        MessageTypes.ROOM_PRIVACY_CHANGED,
        MessageTypes.SET_CO_HOST,
        MessageTypes.CO_HOST_CHANGED,
    )

internal val payloadlessMessageTypes =
    setOf(MessageTypes.LEAVE_ROOM, MessageTypes.REQUEST_SYNC, MessageTypes.ACK, MessageTypes.LIST_PUBLIC_ROOMS)
