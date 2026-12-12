"""Harness uji standalone relay AuDuo (chat teks room).

Bukan bagian dari deploy; hanya untuk verifikasi lokal. Menjalankan
relay/audici_relay.py lewat `python audici_relay.py` (uvicorn di port
8791), lalu dua klien WebSocket independen (encoder protobuf ditulis
sendiri di sini, bukan memakai codec relay) membuat room, join, dan
bertukar pesan chat.

Jalankan:  AUDICI_RELAY_PORT=8791 python3 test_relay_chat.py
Live:      AUDICI_RELAY_WS_URL=wss://api.mysika.my.id/audici/relay \
           AUDICI_RELAY_STATUS_URL=https://api.mysika.my.id/audici/relay-status \
           python3 test_relay_chat.py
Relay harus sudah jalan di port itu (atau jalankan dengan --serve,
harness akan menyalakan uvicorn sendiri lalu mematikannya).
"""
import asyncio
import gzip
import os
import json
import struct
import sys
import urllib.request

PORT = 8791
WS_URL = os.getenv("AUDICI_RELAY_WS_URL", f"ws://127.0.0.1:{PORT}/audici/relay")
HTTP_STATUS = os.getenv("AUDICI_RELAY_STATUS_URL", f"http://127.0.0.1:{PORT}/audici/relay-status")

FEATURES_CHAT = ["request_id", "origin_tag", "drift_report", "desync_canary",
                 "suggestion_ack", "replace_queue", "host_sequence",
                 "track_revision", "room_chat", "voice_signaling"]


# --- encoder/decoder protobuf minimal, independen dari relay ---
def varint(v):
    v &= (1 << 64) - 1
    out = bytearray()
    while v > 0x7F:
        out.append((v & 0x7F) | 0x80)
        v >>= 7
    out.append(v)
    return bytes(out)


def read_varint(data, pos):
    value = 0
    for i in range(10):
        b = data[pos]
        pos += 1
        value |= (b & 0x7F) << (i * 7)
        if not b & 0x80:
            return value, pos
    raise ValueError("varint tidak valid")


def fields(data):
    out, pos = {}, 0
    while pos < len(data):
        tag, pos = read_varint(data, pos)
        wire = tag & 7
        if wire == 0:
            v, pos = read_varint(data, pos)
        elif wire == 2:
            ln, pos = read_varint(data, pos)
            v, pos = data[pos:pos + ln], pos + ln
        elif wire == 5:
            v = struct.unpack_from("<I", data, pos)[0]
            pos += 4
        else:
            raise ValueError(f"wire {wire}")
        out.setdefault(tag >> 3, []).append(v)
    return out


def w_str(buf, num, value):
    if value:
        b = value.encode()
        buf += varint((num << 3) | 2) + varint(len(b)) + b


def w_long(buf, num, value):
    if value:
        buf += varint(num << 3) + varint(value)


def w_bool(buf, num, value):
    if value:
        buf += varint(num << 3) + varint(1)


def encode_payload(msg_type, parts):
    """parts: list[(field, kind, value)] kind s=string l=long b=bool ss=[str]."""
    buf = bytearray()
    for num, kind, value in parts:
        if kind == "s":
            w_str(buf, num, value)
        elif kind == "l":
            w_long(buf, num, value)
        elif kind == "b":
            w_bool(buf, num, value)
        elif kind == "ss":
            for item in value or []:
                w_str(buf, num, item)
    return bytes(buf)


def envelope(msg_type, payload=b"", request_id=0):
    buf = bytearray()
    w_str(buf, 1, msg_type)
    if payload:
        buf += varint((2 << 3) | 2) + varint(len(payload)) + payload
    w_long(buf, 4, request_id)
    return bytes(buf)


def decode_envelope(data):
    f = fields(data)
    msg_type = f[1][0].decode()
    payload = f.get(2, [b""])[0]
    if f.get(3, [0])[0]:
        payload = gzip.decompress(payload)
    return msg_type, payload, f.get(4, [0])[0]


def decode_simple(payload, spec):
    """spec: {field: kind}; kembalikan dict."""
    f = fields(payload)
    out = {}
    for num, kind in spec.items():
        if kind == "s":
            out[num] = f[num][0].decode() if num in f else ""
        elif kind == "l":
            out[num] = f[num][0] if num in f else 0
        elif kind == "b":
            out[num] = bool(f[num][0]) if num in f else False
        elif kind == "ss":
            out[num] = [v.decode() for v in f.get(num, [])]
    return out


CAPS = {1: "b", 2: "b", 3: "s", 4: "ss", 5: "b"}
CHAT = {1: "s", 2: "s", 3: "s", 4: "s", 5: "l", 6: "ss", 7: "b", 8: "s"}


async def recv_type(ws, want, timeout=5.0):
    """Terima frame sampai tipe yang diminta (frame lain dikembalikan)."""
    others = []
    while True:
        raw = await asyncio.wait_for(ws.recv(), timeout)
        msg_type, payload, _ = decode_envelope(raw)
        if msg_type == want:
            return payload, others
        others.append((msg_type, payload))


async def assert_no_type(ws, forbidden, timeout=0.8):
    """Pastikan tidak ada frame tipe `forbidden` datang dalam timeout."""
    try:
        while True:
            raw = await asyncio.wait_for(ws.recv(), timeout)
            msg_type, _, _ = decode_envelope(raw)
            assert msg_type != forbidden, f"frame {forbidden} tidak boleh sampai ke sini"
    except asyncio.TimeoutError:
        pass


VOICE = {1: "s", 2: "s", 3: "s"}
VSTATE = {1: "s", 2: "b"}


async def main():
    import websockets

    async with websockets.connect(WS_URL, max_size=2 * 1024 * 1024) as host:
        await host.send(envelope("client_capabilities", encode_payload("", [
            (1, "b", True), (2, "b", False), (3, "s", "test"),
            (4, "ss", FEATURES_CHAT)])))
        raw, _ = await recv_type(host, "server_capabilities")
        caps = decode_simple(raw, CAPS)
        assert caps[1] is True and caps[2] is False, caps
        assert "room_chat" in caps[4], f"fitur room_chat tidak diiklankan: {caps[4]}"
        assert "voice_signaling" in caps[4], f"fitur voice_signaling tidak diiklankan: {caps[4]}"
        print("PASS server_capabilities mengiklankan room_chat + voice_signaling")

        await host.send(envelope("create_room", encode_payload("", [(1, "s", "Host")])))
        raw, _ = await recv_type(host, "room_created")
        created = decode_simple(raw, {1: "s", 2: "s", 3: "s"})
        code, host_id = created[1], created[2]
        assert len(code) == 8 and host_id, created
        print(f"PASS room dibuat: {code}")

        async with websockets.connect(WS_URL, max_size=2 * 1024 * 1024) as guest:
            await guest.send(envelope("client_capabilities", encode_payload("", [
                (1, "b", True), (2, "b", False), (3, "s", "test"),
                (4, "ss", FEATURES_CHAT)])))
            await recv_type(guest, "server_capabilities")
            await guest.send(envelope("join_room", encode_payload("", [
                (1, "s", code), (2, "s", "Guest")])))
            raw, _ = await recv_type(host, "join_request")
            req = decode_simple(raw, {1: "s", 2: "s"})
            assert req[2] == "Guest", req
            await host.send(envelope("approve_join", encode_payload("", [(1, "s", req[1])])))
            raw, _ = await recv_type(guest, "join_approved")
            guest_id = decode_simple(raw, {1: "s", 2: "s"})[2]
            assert guest_id, "guest_id kosong"
            print("PASS guest join disetujui host")

            # relay menyiarkan pesan system joined ke host dan guest
            for ws in (host, guest):
                raw, _ = await recv_type(ws, "chat_message")
                joined = decode_simple(raw, CHAT)
                assert joined[3] == "Guest" and joined[4] == "Guest", joined
                assert joined[7] is True and joined[8] == "joined", joined
            print("PASS system chat joined sampai ke host dan guest")

            # guest kirim chat, host dan guest (echo) harus terima
            await guest.send(envelope("chat_message", encode_payload("", [
                (1, "s", "m1"), (4, "s", "Halo room!")])))
            raw, _ = await recv_type(host, "chat_message")
            msg = decode_simple(raw, CHAT)
            assert msg[1] == "m1" and msg[2] != "" and msg[3] == "Guest", msg
            assert msg[4] == "Halo room!" and msg[5] > 0, msg
            print(f"PASS chat guest->host diteruskan: {msg[3]}: {msg[4]} (id={msg[1]}, ts={msg[5]})")
            raw, _ = await recv_type(guest, "chat_message")
            echo = decode_simple(raw, CHAT)
            assert echo[1] == "m1" and echo[4] == "Halo room!", echo
            print("PASS pengirim menerima echo pesannya sendiri")

            # host balas
            await host.send(envelope("chat_message", encode_payload("", [
                (1, "s", "m2"), (4, "s", "Balasan host")])))
            raw, _ = await recv_type(guest, "chat_message")
            msg = decode_simple(raw, CHAT)
            assert msg[3] == "Host" and msg[4] == "Balasan host", msg
            print("PASS chat host->guest diteruskan dengan nama pengirim")

            # pesan lama tetap jalan: ping/pong
            await guest.send(envelope("ping", encode_payload("", [
                (1, "l", 123), (2, "l", 7)])))
            raw, _ = await recv_type(guest, "pong")
            pong = decode_simple(raw, {1: "l", 4: "l"})
            assert pong[1] == 123 and pong[4] == 7, pong
            print("PASS ping/pong lama tetap jalan sesudah chat")

            # --- voice signaling: offer/answer/ice tertarget, state broadcast ---
            # guest -> host offer (from_user_id palsu harus distempel ulang relay)
            await guest.send(envelope("voice_offer", encode_payload("", [
                (1, "s", "palsu"), (2, "s", host_id), (3, "s", "v=0 SDP-OFFER")])))
            raw, _ = await recv_type(host, "voice_offer")
            sig = decode_simple(raw, VOICE)
            assert sig[1] == guest_id and sig[2] == host_id and sig[3] == "v=0 SDP-OFFER", sig
            print("PASS voice_offer guest->host, from distempel relay")
            await assert_no_type(guest, "voice_offer")
            print("PASS voice_offer tidak balik ke pengirim")

            await host.send(envelope("voice_answer", encode_payload("", [
                (2, "s", guest_id), (3, "s", "v=0 SDP-ANSWER")])))
            raw, _ = await recv_type(guest, "voice_answer")
            sig = decode_simple(raw, VOICE)
            assert sig[1] == host_id and sig[3] == "v=0 SDP-ANSWER", sig
            await assert_no_type(host, "voice_answer")
            print("PASS voice_answer host->guest, tidak balik ke pengirim")

            await guest.send(envelope("voice_ice", encode_payload("", [
                (2, "s", host_id), (3, "s", '{"candidate":"candidate:1 udp"}')])))
            raw, _ = await recv_type(host, "voice_ice")
            sig = decode_simple(raw, VOICE)
            assert sig[1] == guest_id and "candidate:1" in sig[3], sig
            await assert_no_type(guest, "voice_ice")
            print("PASS voice_ice guest->host, tidak balik ke pengirim")

            await host.send(envelope("voice_state", encode_payload("", [
                (1, "s", "palsu"), (2, "b", True)])))
            raw, _ = await recv_type(guest, "voice_state")
            st = decode_simple(raw, VSTATE)
            assert st[1] == host_id and st[2] is True, st
            await assert_no_type(host, "voice_state")
            print("PASS voice_state mic=true host->guest, user distempel, tidak balik")

            await guest.send(envelope("voice_state", encode_payload("", [
                (1, "s", guest_id), (2, "b", False)])))
            raw, _ = await recv_type(host, "voice_state")
            st = decode_simple(raw, VSTATE)
            assert st[1] == guest_id and st[2] is False, st
            print("PASS voice_state mic=false guest->host")

            # data voice >32KB ditolak, peer tidak menerima
            await guest.send(envelope("voice_offer", encode_payload("", [
                (2, "s", host_id), (3, "s", "x" * (32 * 1024 + 1))])))
            raw, _ = await recv_type(guest, "error")
            err = decode_simple(raw, {1: "s", 2: "s"})
            assert err[1] == "invalid_payload", err
            await assert_no_type(host, "voice_offer")
            print("PASS voice_offer >32KB ditolak invalid_payload, peer tidak menerima")

            # target tidak dikenal: dibuang diam-diam, tanpa error ke pengirim
            await guest.send(envelope("voice_ice", encode_payload("", [
                (2, "s", "tidak-ada"), (3, "s", "candidate:x")])))
            await assert_no_type(guest, "error")
            print("PASS voice_ice target tak dikenal dibuang diam-diam")

            # validasi: teks kosong dan 1001 karakter ditolak
            await guest.send(envelope("chat_message", encode_payload("", [
                (1, "s", "m3"), (4, "s", "   ")])))
            raw, _ = await recv_type(guest, "error")
            err = decode_simple(raw, {1: "s", 2: "s"})
            assert err[1] == "invalid_payload", err
            await guest.send(envelope("chat_message", encode_payload("", [
                (1, "s", "m4"), (4, "s", "x" * 1001)])))
            raw, _ = await recv_type(guest, "error")
            err = decode_simple(raw, {1: "s", 2: "s"})
            assert err[1] == "invalid_payload", err
            print("PASS chat kosong / 1001 karakter ditolak error invalid_payload")

            # klien lama (tanpa fitur room_chat) tidak menerima pesan chat
            async with websockets.connect(WS_URL, max_size=2 * 1024 * 1024) as old:
                await old.send(envelope("client_capabilities", encode_payload("", [
                    (1, "b", True), (2, "b", False), (3, "s", "old"),
                    (4, "ss", ["request_id"])])))
                await recv_type(old, "server_capabilities")
                await old.send(envelope("join_room", encode_payload("", [
                    (1, "s", code), (2, "s", "Old")])))
                raw, _ = await recv_type(host, "join_request")
                req = decode_simple(raw, {1: "s", 2: "s"})
                await host.send(envelope("approve_join", encode_payload("", [(1, "s", req[1])])))
                await recv_type(old, "join_approved")
                await guest.send(envelope("chat_message", encode_payload("", [
                    (1, "s", "m5"), (4, "s", "pesan untuk yang baru saja")])))
                # host (punya fitur) terima system joined Old lalu m5;
                # old tidak boleh terima apa-apa
                raw, _ = await recv_type(host, "chat_message")
                joined = decode_simple(raw, CHAT)
                assert joined[7] is True and joined[8] == "joined" \
                    and joined[4] == "Old", joined
                raw, _ = await recv_type(host, "chat_message")
                assert decode_simple(raw, CHAT)[1] == "m5"
                try:
                    raw_old = await asyncio.wait_for(old.recv(), 1.0)
                    t, _, _ = decode_envelope(raw_old)
                    raise AssertionError(f"klien lama menerima {t}, harusnya tidak ada chat")
                except asyncio.TimeoutError:
                    print("PASS klien lama tanpa room_chat tidak menerima pesan chat")
                # klien lama tidak menerima voice_state broadcast
                await guest.send(envelope("voice_state", encode_payload("", [
                    (1, "s", guest_id), (2, "b", True)])))
                raw, _ = await recv_type(host, "voice_state")
                await assert_no_type(old, "voice_state", timeout=1.0)
                print("PASS klien lama tanpa voice_signaling tidak menerima voice_state")
                # klien lama tetap bisa ping/pong
                await old.send(envelope("ping", encode_payload("", [
                    (1, "l", 9), (2, "l", 1)])))
                raw, _ = await recv_type(old, "pong")
                print("PASS klien lama tetap bisa ping/pong")

    with urllib.request.urlopen(HTTP_STATUS, timeout=5) as resp:
        status = json.loads(resp.read())
    assert status["version"] == "audici-relay/1.5", status
    assert "fast_reconnect" in status["features"], status
    assert "room_chat" in status["features"], status
    assert "voice_signaling" in status["features"], status
    assert "room_reactions" in status["features"], status
    assert "public_rooms" in status["features"], status
    print(f"PASS relay-status: {status}")
    print("SEMUA UJI RELAY LULUS")


if __name__ == "__main__":
    serve = "--serve" in sys.argv
    proc = None
    if serve:
        import os
        import subprocess
        env = dict(os.environ, AUDICI_RELAY_PORT=str(PORT))
        relay_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "audici_relay.py")
        proc = subprocess.Popen([sys.executable, relay_path], env=env,
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        import time
        for _ in range(50):
            try:
                with urllib.request.urlopen(HTTP_STATUS, timeout=1) as resp:
                    if resp.status == 200:
                        break
            except Exception:
                time.sleep(0.2)
    try:
        asyncio.run(main())
    finally:
        if proc is not None:
            proc.terminate()
