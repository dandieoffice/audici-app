"""Harness uji relay AuDuo: antrean bareng + reaksi melayang.

Bukan bagian dari deploy; hanya verifikasi lokal. Menjalankan relay lewat
--serve (uvicorn port 8792) lalu klien WebSocket independen menguji:
usulan partner masuk antrean dengan nama penambah di kedua sisi, usulan
duplikat mengembalikan ID lama, usulan host langsung masuk antrean,
atribusi bertahan saat host menerbitkan ulang antrean polos, reaksi
sampai ke partner + echo pengirim, klien lama tidak menerima reaksi,
kind reaksi tidak valid ditolak, ping/pong lama tetap jalan.

Jalankan:  python3 test_relay_auduo.py --serve
"""
import asyncio
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
os.environ.setdefault("AUDICI_RELAY_PORT", "8792")

import test_relay_chat as base

base.PORT = 8792
base.WS_URL = os.getenv("AUDICI_RELAY_WS_URL", "ws://127.0.0.1:8792/audici/relay")
base.HTTP_STATUS = os.getenv(
    "AUDICI_RELAY_STATUS_URL", "http://127.0.0.1:8792/audici/relay-status")

FEATURES = base.FEATURES_CHAT + ["fast_reconnect", "room_reactions"]
REACTION = {1: "s", 2: "s", 3: "s", 4: "s", 5: "l"}


def w_bytes(buf, num, value):
    if value:
        buf += base.varint((num << 3) | 2) + base.varint(len(value)) + value


def track_bytes(track_id, title, artist="Penyanyi", suggested_by=None):
    buf = bytearray()
    base.w_str(buf, 1, track_id)
    base.w_str(buf, 2, title)
    base.w_str(buf, 3, artist)
    base.w_long(buf, 5, 200_000)
    if suggested_by:
        base.w_str(buf, 7, suggested_by)
    return bytes(buf)


def decode_track(data):
    f = base.fields(data)
    get = lambda n: f[n][0].decode() if n in f else ""
    return {"id": get(1), "title": get(2), "artist": get(3),
            "suggested_by": get(7)}


def suggest_envelope(track):
    buf = bytearray()
    w_bytes(buf, 1, track)
    return base.envelope("suggest_track", bytes(buf))


async def connect(websockets, features):
    ws = await websockets.connect(base.WS_URL, max_size=2 * 1024 * 1024)
    await ws.send(base.envelope("client_capabilities", base.encode_payload("", [
        (1, "b", True), (2, "b", False), (3, "s", "test"), (4, "ss", features)])))
    raw, _ = await base.recv_type(ws, "server_capabilities")
    return ws, base.decode_simple(raw, base.CAPS)


async def join(websockets, host, code, name, features):
    ws, _ = await connect(websockets, features)
    await ws.send(base.envelope("join_room", base.encode_payload("", [
        (1, "s", code), (2, "s", name)])))
    raw, _ = await base.recv_type(host, "join_request")
    req = base.decode_simple(raw, {1: "s", 2: "s"})
    assert req[2] == name, req
    await host.send(base.envelope(
        "approve_join", base.encode_payload("", [(1, "s", req[1])])))
    raw, _ = await base.recv_type(ws, "join_approved")
    return ws, base.decode_simple(raw, {1: "s", 2: "s"})[2]


async def main():
    import websockets

    host, caps = await connect(websockets, FEATURES)
    assert "room_reactions" in caps[4], caps[4]
    print("PASS server_capabilities mengiklankan room_reactions")
    await host.send(base.envelope(
        "create_room", base.encode_payload("", [(1, "s", "Host")])))
    raw, _ = await base.recv_type(host, "room_created")
    created = base.decode_simple(raw, {1: "s", 2: "s", 3: "s"})
    code = created[1]

    guest, guest_id = await join(websockets, host, code, "Guest", FEATURES)
    old, _old_id = await join(websockets, host, code, "Old", ["request_id"])
    print("PASS guest + klien lama join")

    # partner mengusulkan lagu: host menerima dengan nama penambah
    await guest.send(suggest_envelope(track_bytes("lagu1", "Lagu Partner")))
    raw, _ = await base.recv_type(guest, "suggestion_submitted")
    submitted = base.fields(raw)
    suggestion_id = submitted[1][0].decode()
    assert decode_track(submitted[2][0])["suggested_by"] == "Guest"
    raw, _ = await base.recv_type(host, "suggestion_received")
    received = base.fields(raw)
    assert received[1][0].decode() == suggestion_id
    assert received[3][0].decode() == "Guest"
    assert decode_track(received[4][0])["suggested_by"] == "Guest"
    print("PASS usulan partner sampai ke host, suggested_by=Guest")

    # usulan duplikat yang masih menunggu: ID lama, bukan error
    await guest.send(suggest_envelope(track_bytes("lagu1", "Lagu Partner")))
    raw, _ = await base.recv_type(guest, "suggestion_submitted")
    assert base.fields(raw)[1][0].decode() == suggestion_id
    print("PASS usulan duplikat mengembalikan ID yang sudah ada")

    # host setujui: kedua sisi menerima antrean dengan nama penambah
    await host.send(base.envelope("approve_suggestion", base.encode_payload(
        "", [(1, "s", suggestion_id)])))
    for ws, who in ((host, "host"), (guest, "guest")):
        raw, _ = await base.recv_type(ws, "sync_playback")
        queue = [decode_track(t) for t in base.fields(raw).get(6, [])]
        assert queue and queue[0]["id"] == "lagu1", (who, queue)
        assert queue[0]["suggested_by"] == "Guest", (who, queue)
    print("PASS antrean kedua sisi berisi lagu partner + nama penambah")

    # host menerbitkan ulang antrean polos: atribusi tetap bertahan
    buf = bytearray()
    base.w_str(buf, 1, "sync_queue")
    w_bytes(buf, 6, track_bytes("lagu1", "Lagu Partner"))
    await host.send(base.envelope("playback_action", bytes(buf)))
    raw, _ = await base.recv_type(guest, "sync_playback")
    queue = [decode_track(t) for t in base.fields(raw).get(6, [])]
    assert queue[0]["suggested_by"] == "Guest", queue
    print("PASS atribusi bertahan sesudah host menerbitkan ulang antrean")

    # usulan host sendiri langsung masuk antrean
    await host.send(suggest_envelope(track_bytes("lagu2", "Lagu Host")))
    raw, _ = await base.recv_type(guest, "sync_playback")
    queue = [decode_track(t) for t in base.fields(raw).get(6, [])]
    assert [t["id"] for t in queue] == ["lagu1", "lagu2"], queue
    assert queue[1]["suggested_by"] == "Host", queue
    print("PASS usulan host langsung masuk antrean bareng")

    # snapshot change_track host diambil sebelum lagu2 masuk antrean:
    # antrean kosong di snapshot lama tidak boleh menghapus lagu2
    buf = bytearray()
    base.w_str(buf, 1, "change_track")
    base.w_str(buf, 2, "lagu1")
    base.w_long(buf, 3, 0)
    w_bytes(buf, 4, track_bytes("lagu1", "Lagu Partner"))
    base.w_long(buf, 11, 1)
    await host.send(base.envelope("playback_action", bytes(buf)))
    raw, _ = await base.recv_type(guest, "sync_playback")
    queue = [decode_track(t) for t in base.fields(raw).get(6, [])]
    assert [t["id"] for t in queue] == ["lagu2"], queue
    print("PASS snapshot change_track lama tidak menghapus usulan member")

    # reaksi partner: sampai ke host + echo pengirim, identitas distempel
    await guest.send(base.envelope("room_reaction", base.encode_payload("", [
        (1, "s", "r1"), (2, "s", "palsu"), (4, "s", "heart")])))
    raw, _ = await base.recv_type(host, "room_reaction")
    msg = base.decode_simple(raw, REACTION)
    assert msg[1] == "r1" and msg[2] == guest_id and msg[3] == "Guest", msg
    assert msg[4] == "heart" and msg[5] > 0, msg
    raw, _ = await base.recv_type(guest, "room_reaction")
    assert base.decode_simple(raw, REACTION)[1] == "r1"
    print("PASS reaksi guest->host + echo pengirim, identitas distempel relay")

    # klien lama tidak menerima reaksi
    await base.assert_no_type(old, "room_reaction", timeout=1.0)
    print("PASS klien lama tanpa room_reactions tidak menerima reaksi")

    # kind tidak valid ditolak
    await guest.send(base.envelope("room_reaction", base.encode_payload("", [
        (1, "s", "r2"), (4, "s", "emoji")])))
    raw, _ = await base.recv_type(guest, "error")
    assert base.decode_simple(raw, {1: "s", 2: "s"})[1] == "invalid_payload"
    print("PASS kind reaksi tidak valid ditolak")

    # pesan lama tetap jalan
    await old.send(base.envelope("ping", base.encode_payload("", [
        (1, "l", 9), (2, "l", 1)])))
    await base.recv_type(old, "pong")
    print("PASS klien lama tetap bisa ping/pong")

    for ws in (old, guest, host):
        await ws.close()
    print("SEMUA UJI ANTREAN + REAKSI LULUS")


if __name__ == "__main__":
    serve = "--serve" in sys.argv
    proc = None
    if serve:
        import subprocess
        import time
        import urllib.request
        env = dict(os.environ, AUDICI_RELAY_PORT="8792")
        relay_path = os.path.join(
            os.path.dirname(os.path.abspath(__file__)), "audici_relay.py")
        proc = subprocess.Popen([sys.executable, relay_path], env=env,
                                stdout=subprocess.DEVNULL,
                                stderr=subprocess.DEVNULL)
        for _ in range(50):
            try:
                with urllib.request.urlopen(base.HTTP_STATUS, timeout=1) as resp:
                    if resp.status == 200:
                        break
            except Exception:
                time.sleep(0.2)
    try:
        asyncio.run(main())
    finally:
        if proc is not None:
            proc.terminate()
