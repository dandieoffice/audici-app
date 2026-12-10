package com.metrolist.shared.listentogether

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuDuoVoiceSignalingTest {
    @Test
    fun duoMembersPairWithEachOther() {
        val room = listOf("host", "guest")
        assertEquals("guest", auDuoVoicePartner("host", room))
        assertEquals("host", auDuoVoicePartner("guest", room))
    }

    @Test
    fun thirdMemberAndMissingRoomGetNoPartner() {
        val room = listOf("host", "guest", "third")
        assertEquals("guest", auDuoVoicePartner("host", room))
        assertNull(auDuoVoicePartner("third", room))
        assertNull(auDuoVoicePartner("host", listOf("host")))
        assertNull(auDuoVoicePartner(null, room))
        assertNull(auDuoVoicePartner("", room))
        assertNull(auDuoVoicePartner("host", emptyList()))
    }

    @Test
    fun exactlyOneSideIsPolite() {
        assertTrue(auDuoVoiceIsPolite("aaa", "bbb"))
        assertFalse(auDuoVoiceIsPolite("bbb", "aaa"))
        assertTrue(auDuoVoiceIsPolite(null, "aaa"))
    }

    @Test
    fun iceCandidateRoundTrips() {
        val candidate =
            AuDuoIceCandidate(
                sdpMid = "0",
                sdpMLineIndex = 0,
                candidate = "candidate:1 1 udp 2122260223 192.168.1.2 54321 typ host",
            )
        assertEquals(candidate, decodeAuDuoIceCandidate(encodeAuDuoIceCandidate(candidate)))
        val withoutMid = candidate.copy(sdpMid = null, sdpMLineIndex = 2)
        assertEquals(withoutMid, decodeAuDuoIceCandidate(encodeAuDuoIceCandidate(withoutMid)))
    }

    @Test
    fun unusableIcePayloadsAreRejected() {
        assertNull(decodeAuDuoIceCandidate(""))
        assertNull(decodeAuDuoIceCandidate("not json"))
        assertNull(decodeAuDuoIceCandidate("{}"))
        assertNull(decodeAuDuoIceCandidate("""{"candidate":""}"""))
        assertNull(decodeAuDuoIceCandidate("""{"candidate":42}"""))
    }
}
