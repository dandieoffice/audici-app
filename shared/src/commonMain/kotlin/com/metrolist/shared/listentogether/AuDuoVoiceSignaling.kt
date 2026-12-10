/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listentogether

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Pure voice signaling decisions shared by every platform engine: who the
 * voice partner is, who yields when both sides offer at once, and how one
 * ICE candidate is packed into the `data` field of a voice_ice message.
 * Kept free of platform WebRTC types so it can be unit tested anywhere.
 */

/**
 * The voice partner for [selfUserId] in a room whose connected members are
 * [roomUserIds] in room order (host first). Voice is a duo feature: the
 * first two members pair with each other and later members get no voice
 * connection, which both sides compute identically from the same list.
 */
internal fun auDuoVoicePartner(
    selfUserId: String?,
    roomUserIds: List<String>,
): String? {
    if (selfUserId.isNullOrBlank()) return null
    val members = roomUserIds.filter { it.isNotBlank() }.distinct()
    return when (selfUserId) {
        members.getOrNull(0) -> members.getOrNull(1)
        members.getOrNull(1) -> members.getOrNull(0)
        else -> null
    }
}

/**
 * Perfect-negotiation politeness: when both sides send an offer at the
 * same time, the polite side rolls its own offer back and answers, the
 * impolite side ignores the incoming offer. Comparing user IDs gives both
 * sides the same answer without extra signaling. An unknown own ID (a
 * signal that arrived before the room state) counts as polite so the call
 * still connects.
 */
internal fun auDuoVoiceIsPolite(
    selfUserId: String?,
    partnerUserId: String,
): Boolean = selfUserId.isNullOrBlank() || selfUserId < partnerUserId

/** One ICE candidate as carried by a voice_ice message. */
internal data class AuDuoIceCandidate(
    val sdpMid: String?,
    val sdpMLineIndex: Int,
    val candidate: String,
)

internal fun encodeAuDuoIceCandidate(candidate: AuDuoIceCandidate): String =
    buildJsonObject {
        candidate.sdpMid?.let { put("sdpMid", it) }
        put("sdpMLineIndex", candidate.sdpMLineIndex)
        put("candidate", candidate.candidate)
    }.toString()

/** Parses a voice_ice payload, or null when it is not a usable candidate. */
internal fun decodeAuDuoIceCandidate(data: String): AuDuoIceCandidate? {
    val fields =
        runCatching { Json.parseToJsonElement(data) as? JsonObject }.getOrNull() ?: return null
    val candidate =
        fields["candidate"]
            ?.jsonPrimitive
            ?.takeIf { it.isString }
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() } ?: return null
    return AuDuoIceCandidate(
        sdpMid = fields["sdpMid"]?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull,
        sdpMLineIndex = fields["sdpMLineIndex"]?.jsonPrimitive?.intOrNull ?: 0,
        candidate = candidate,
    )
}
