"""Harness uji sambung ulang cepat relay AuDuo (audici-relay/1.3).

Skenario: tamu putus lalu menyambung ulang dengan token yang sama (state,
chat terakhir dan status mic pulih, chat tidak dobel), host keluar tidak
sengaja (room bertahan, permintaan gabung diantrekan, tamu tertua jadi host
sementara dan bisa mengendalikan putaran), host masuk lagi dengan token
yang sama dan mengambil alih, chat + voice signaling tetap sampai sesudah
rejoin, host sendirian yang putus tetap bisa kembali ke room yang sama,
klien lama tanpa room_chat tidak menerima putar ulang chat.

Jalankan lokal:  python3 test_relay_reconnect.py --serve
  (harness menyalakan relay sendiri, jeda host sementara dipercepat 2 dtk)
Live:            AUDICI_RELAY_WS_URL=wss://api.mysika.my.id/audici/relay \
                 AUDICI_RELAY_STATUS_URL=https://api.mysika.my.id/audici/relay-status \
                 python3 test_relay_reconnect.py
  (live memakai jeda host sementara bawaan 15 dtk, uji menunggu sampai 25 dtk)
"""
import asyncio
import gzip
import json
import os
import struct
import sys
import urllib.request

PORT = 8792
WS_URL = os.getenv("AUDICI_RELAY_WS_URL", f"ws://127.0.0.1:{PORT}/audici/relay")
HTTP_STATUS = os.getenv("AUDICI_RELAY_STATUS_URL", f"http://127.0.0.1:{PORT}/audici/relay-status")
FEATURES = ["request_id", "origin_tag", "drift_report", "desync_canary",
            "suggestion_ack", "replace_queue", "host_sequence",
            "track_revision", "room_chat", "voice_signaling", "fast_reconnect"]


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


def encode_payload(parts):
    """parts: list[(field, kind, value)] kind s=string l=long b=bool ss=[str] x=bytes."""
    buf = bytearray()
    for num, kind, value in parts:
        if kind == "s" and value:
            b = value.encode()
            buf += varint((num << 3) | 2) + varint(len(b)) + b
        elif kind == "x" and value:
            buf += varint((num << 3) | 2) + varint(len(value)) + value
        elif kind == "l" and value:
            buf += varint(num << 3) + varint(value)
        elif kind == "b" and value:
            buf += varint(num << 3) + varint(1)
        elif kind == "ss":
            for item in value or []:
                b = item.encode()
                buf += varint((num << 3) | 2) + varint(len(b)) + b
    return bytes(buf)


def envelope(msg_type, payload=b""):
    buf = bytearray()
    encode_into = encode_payload([(1, "s", msg_type)])
    buf += encode_into
    if payload:
        buf += varint((2 << 3) | 2) + varint(len(payload)) + payload
    return bytes(buf)


def track(track_id, title):
    return encode_payload([(1, "s", track_id), (2, "s", title),
                           (3, "s", "Artis"), (5, "l", 200000)])


def simple(payload, spec):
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


CHAT = {1: "s", 2: "s", 3: "s", 4: "s", 5: "l", 6: "ss", 7: "b", 8: "s"}


class Client:
    def __init__(self, name):
        self.name = name
        self.ws = None
        self.backlog = []
        self.queue = asyncio.Queue()
        self.pump_task = None

    async def connect(self, features=FEATURES):
        import websockets
        self.ws = await websockets.connect(WS_URL, max_size=2 * 1024 * 1024)
        self.backlog = []
        self.queue = asyncio.Queue()
        self.pump_task = asyncio.create_task(self._pump())
        await self.send("client_capabilities", [(1, "b", True), (3, "s", "test"),
                                                (4, "ss", features)])
        await self.wait("server_capabilities")
        return self

    async def _pump(self):
        try:
            async for raw in self.ws:
                f = fields(raw)
                payload = f.get(2, [b""])[0]
                if f.get(3, [0])[0]:
                    payload = gzip.decompress(payload)
                self.queue.put_nowait((f[1][0].decode(), payload))
        except Exception:
            pass

    async def send(self, msg_type, parts=()):
        await self.ws.send(envelope(msg_type, encode_payload(list(parts))))

    async def wait(self, want, timeout=10.0, pred=None):
        """Ambil frame tipe `want` pertama yang cocok; frame lain disimpan."""
        deadline = asyncio.get_event_loop().time() + timeout
        while True:
            for i, (t, p) in enumerate(self.backlog):
                if t == want and (pred is None or pred(p)):
                    return self.backlog.pop(i)[1]
            left = deadline - asyncio.get_event_loop().time()
            if left <= 0:
                raise AssertionError(
                    f"{self.name}: timeout menunggu {want}; backlog="
                    f"{[t for t, _ in self.backlog]}")
            try:
                item = await asyncio.wait_for(self.queue.get(), left)
            except asyncio.TimeoutError:
                continue
            self.backlog.append(item)

    async def assert_none(self, forbidden, timeout=0.8, pred=None):
        try:
            await self.wait(forbidden, timeout=timeout, pred=pred)
        except AssertionError:
            return
        raise AssertionError(f"{self.name}: frame {forbidden} tidak boleh sampai")

    async def close(self):
        if self.pump_task:
            self.pump_task.cancel()
        if self.ws:
            await self.ws.close()
            self.ws = None


async def join(host, guest, code, name, features=FEATURES):
    await guest.connect(features)
    await guest.send("join_room", [(1, "s", code), (2, "s", name)])
    raw = await host.wait("join_request", pred=lambda p: simple(p, {2: "s"})[2] == name)
    req_id = simple(raw, {1: "s"})[1]
    await host.send("approve_join", [(1, "s", req_id)])
    raw = await guest.wait("join_approved")
    f = fields(raw)
    return f[2][0].decode(), f[3][0].decode()  # user_id, session_token


def reconnected_state(payload):
    f = fields(payload)
    state = fields(f[3][0])
    track_id = fields(state[4][0])[1][0].decode() if 4 in state else None
    return {
        "room_code": f[1][0].decode(), "user_id": f[2][0].decode(),
        "is_host": bool(f[4][0]) if 4 in f else False,
        "host_id": state[2][0].decode(), "users": len(state.get(3, [])),
        "track_id": track_id, "is_playing": bool(state[5][0]) if 5 in state else False,
        "position": state[6][0] if 6 in state else 0,
        "queue": len(state.get(9, [])),
    }


async def main():
    host, guest, guest2, old = Client("host"), Client("guest"), Client("guest2"), Client("old")
    await host.connect()
    await host.send("create_room", [(1, "s", "Host")])
    raw = await host.wait("room_created")
    f = fields(raw)
    code, host_id, host_token = f[1][0].decode(), f[2][0].decode(), f[3][0].decode()
    guest_id, guest_token = await join(host, guest, code, "Guest")
    print(f"PASS room {code}, host+guest masuk")

    # host putar lagu + antrean, chat pertama
    await host.send("playback_action", [(1, "s", "change_track"), (2, "s", "track1"),
                                        (4, "x", track("track1", "Lagu Satu")),
                                        (6, "x", track("track2", "Lagu Dua"))])
    await guest.wait("sync_playback")
    await host.send("playback_action", [(1, "s", "play"), (3, "l", 10000)])
    await guest.wait("sync_playback", pred=lambda p: simple(p, {1: "s"})[1] == "play")
    await host.send("chat_message", [(1, "s", "m1"), (4, "s", "halo sebelum putus")])
    await guest.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m1")
    await guest.send("voice_state", [(2, "b", True)])
    raw = await host.wait("voice_state")
    assert simple(raw, {1: "s", 2: "b"}) == {1: guest_id, 2: True}
    print("PASS lagu jalan, chat m1 sampai, mic guest terlihat host")

    # tamu putus (jaringan/aplikasi mati), host tetap jalan
    await guest.close()
    await host.wait("user_disconnected", pred=lambda p: simple(p, {1: "s"})[1] == guest_id)
    raw = await host.wait("voice_state", pred=lambda p: simple(p, {1: "s", 2: "b"})[2] is False)
    print("PASS guest putus: host dapat user_disconnected + mic guest jujur mati")
    await host.send("chat_message", [(1, "s", "m2"), (4, "s", "pesan saat kamu putus")])
    await host.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m2")
    await host.send("voice_state", [(2, "b", True)])
    await asyncio.sleep(1.2)  # posisi lagu berjalan

    # tamu menyambung ulang dengan token sama, tanpa ketik kode
    await guest.connect()
    await guest.send("reconnect", [(1, "s", guest_token)])
    raw = await guest.wait("reconnected")
    st = reconnected_state(raw)
    assert st["room_code"] == code and st["user_id"] == guest_id and not st["is_host"], st
    assert st["track_id"] == "track1" and st["queue"] == 1 and st["is_playing"], st
    assert st["position"] >= 10000, st
    print(f"PASS guest reconnect token sama: user sama, lagu {st['track_id']} "
          f"posisi {st['position']} antrean {st['queue']}")
    seen = []
    for mid in ("m1", "m2"):
        raw = await guest.wait("chat_message", pred=lambda p, m=mid: simple(p, CHAT)[1] == m)
        seen.append(simple(raw, CHAT)[1])
    # pesan system joined ikut tersimpan di riwayat dan diputar ulang
    raw = await guest.wait(
        "chat_message", pred=lambda p: simple(p, CHAT)[8] == "joined")
    joined = simple(raw, CHAT)
    assert joined[7] is True and joined[4] == "Guest", joined
    await guest.assert_none("chat_message", timeout=0.6)
    print(f"PASS chat terakhir diputar ulang sekali saja: {seen} + system joined")
    raw = await guest.wait("voice_state", pred=lambda p: simple(p, {1: "s"})[1] == host_id)
    assert simple(raw, {2: "b"})[2] is True
    print("PASS status mic host pulih di guest sesudah reconnect")
    await host.wait("user_reconnected", pred=lambda p: simple(p, {1: "s"})[1] == guest_id)

    # chat sesudah rejoin + kiriman ulang id sama tidak dobel
    await guest.send("chat_message", [(1, "s", "m3"), (4, "s", "aku kembali")])
    await host.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m3")
    await guest.send("chat_message", [(1, "s", "m3"), (4, "s", "aku kembali")])
    await host.assert_none("chat_message", timeout=0.7,
                           pred=lambda p: simple(p, CHAT)[1] == "m3")
    print("PASS chat sesudah rejoin sampai, duplikat id ditolak relay")

    # host keluar tidak sengaja: room bertahan, gabung baru diantrekan
    await host.close()
    await guest.wait("user_disconnected", pred=lambda p: simple(p, {1: "s"})[1] == host_id)
    await guest2.connect()
    await guest2.send("join_room", [(1, "s", code), (2, "s", "Guest2")])
    await guest2.assert_none("error", timeout=0.8)
    print("PASS host putus: permintaan gabung diantrekan, tidak ditolak")
    raw = await guest.wait("host_changed", timeout=25.0)
    assert simple(raw, {1: "s"})[1] == guest_id, simple(raw, {1: "s", 2: "s"})
    print("PASS tamu tertua jadi host sementara, room tidak bubar")
    raw = await guest.wait("join_request", pred=lambda p: simple(p, {2: "s"})[2] == "Guest2")
    await guest.send("approve_join", [(1, "s", simple(raw, {1: "s"})[1])])
    raw = await guest2.wait("join_approved")
    guest2_id = fields(raw)[2][0].decode()
    print("PASS host sementara menyetujui tamu baru dari antrean")

    # host sementara mengendalikan putaran, chat + voice tetap jalan
    await guest.send("playback_action", [(1, "s", "pause"), (3, "l", 20000)])
    raw = await guest2.wait("sync_playback", pred=lambda p: simple(p, {1: "s"})[1] == "pause")
    await guest.send("chat_message", [(1, "s", "m4"), (4, "s", "host sementara di sini")])
    await guest2.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m4")
    await guest.send("voice_state", [(2, "b", True)])
    await guest.send("voice_offer", [(2, "s", guest2_id), (3, "s", "v=0 OFFER")])
    raw = await guest2.wait("voice_offer")
    assert simple(raw, {1: "s", 3: "s"}) == {1: guest_id, 3: "v=0 OFFER"}
    print("PASS host sementara pause lagu, chat + voice_offer sampai")

    # host lama masuk lagi dengan token sama: ambil alih
    await host.connect()
    await host.send("reconnect", [(1, "s", host_token)])
    raw = await host.wait("reconnected")
    st = reconnected_state(raw)
    assert st["is_host"] and st["host_id"] == host_id and st["users"] == 3, st
    assert st["track_id"] == "track1" and not st["is_playing"] and st["position"] == 20000, st
    print(f"PASS host lama reconnect: ambil alih lagi, state lagu/posisi {st['position']} pulih")
    raw = await guest.wait("host_changed", pred=lambda p: simple(p, {1: "s"})[1] == host_id)
    await guest2.wait("host_changed", pred=lambda p: simple(p, {1: "s"})[1] == host_id)
    await host.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m4")
    raw = await host.wait("voice_state", pred=lambda p: simple(p, {1: "s"})[1] == guest_id)
    assert simple(raw, {2: "b"})[2] is True
    print("PASS semua dapat host_changed balik, chat m4 + mic guest pulih di host")

    # chat + voice sesudah host kembali
    await host.send("chat_message", [(1, "s", "m5"), (4, "s", "host kembali")])
    await guest.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m5")
    await host.send("voice_offer", [(2, "s", guest_id), (3, "s", "v=0 HOST-OFFER")])
    raw = await guest.wait("voice_offer")
    assert simple(raw, {1: "s", 3: "s"}) == {1: host_id, 3: "v=0 HOST-OFFER"}
    print("PASS chat + voice signaling jalan sesudah host ambil alih")

    # klien lama tanpa room_chat: reconnect tidak dikirimi putar ulang chat
    old_id, old_token = await join(host, old, code, "Old", features=["request_id"])
    await old.close()
    await host.wait("user_disconnected", pred=lambda p: simple(p, {1: "s"})[1] == old_id)
    await host.send("chat_message", [(1, "s", "m6"), (4, "s", "untuk yang baru saja")])
    await guest.wait("chat_message", pred=lambda p: simple(p, CHAT)[1] == "m6")
    await old.connect(features=["request_id"])
    await old.send("reconnect", [(1, "s", old_token)])
    await old.wait("reconnected")
    await old.assert_none("chat_message", timeout=0.8)
    print("PASS klien lama reconnect tanpa putar ulang chat")

    # host sendirian putus: room bertahan di masa tenggang
    solo = Client("solo")
    await solo.connect()
    await solo.send("create_room", [(1, "s", "Solo")])
    raw = await solo.wait("room_created")
    f = fields(raw)
    solo_code, solo_token = f[1][0].decode(), f[3][0].decode()
    await solo.close()
    await asyncio.sleep(0.5)
    await solo.connect()
    await solo.send("reconnect", [(1, "s", solo_token)])
    st = reconnected_state(await solo.wait("reconnected"))
    assert st["room_code"] == solo_code and st["is_host"], st
    print(f"PASS host sendirian putus lalu kembali ke room {solo_code} yang sama")

    for c in (host, guest, guest2, old, solo):
        await c.close()
    with urllib.request.urlopen(HTTP_STATUS, timeout=5) as resp:
        status = json.loads(resp.read())
    assert status["version"].startswith("audici-relay/"), status
    assert "fast_reconnect" in status["features"], status
    print(f"PASS relay-status: {status}")
    print("SEMUA UJI RECONNECT LULUS")


if __name__ == "__main__":
    proc = None
    if "--serve" in sys.argv:
        import subprocess
        import time
        env = dict(os.environ, AUDICI_RELAY_PORT=str(PORT),
                   AUDICI_HOST_PROMOTE_DELAY_S=os.getenv("AUDICI_HOST_PROMOTE_DELAY_S", "2"))
        relay_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "audici_relay.py")
        proc = subprocess.Popen([sys.executable, relay_path], env=env,
                                stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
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
