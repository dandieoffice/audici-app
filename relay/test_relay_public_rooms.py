"""Harness uji relay AuDuo: room global (public_rooms).

Bukan bagian dari deploy; hanya verifikasi lokal. Menjalankan relay lewat
--serve (uvicorn port 8793) lalu klien WebSocket independen menguji:
room public langsung dimasuki tanpa acc host (walau require_approval
true), room private + require_approval tetap pending sampai di-acc,
room private tanpa approval langsung masuk, list_public_rooms hanya
berisi room public (urut anggota terbanyak, ada ringkasan lagu/host),
set_room_privacy bukan host ditolak, pesan system joined/left buatan
relay, mentions hanya username anggota, dan system palsu dari klien
dipaksa mati.

Jalankan:  python3 test_relay_public_rooms.py --serve
"""
import asyncio
import gzip
import json
import os
import sys
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
os.environ.setdefault("AUDICI_RELAY_PORT", "8793")

import test_relay_chat as base

base.PORT = 8793
base.WS_URL = os.getenv("AUDICI_RELAY_WS_URL", "ws://127.0.0.1:8793/audici/relay")
base.HTTP_STATUS = os.getenv(
    "AUDICI_RELAY_STATUS_URL", "http://127.0.0.1:8793/audici/relay-status")

FEATURES = base.FEATURES_CHAT + ["fast_reconnect", "room_reactions", "public_rooms"]
PRIVACY = {1: "s", 2: "b", 3: "s"}
CHAT = {1: "s", 2: "s", 3: "s", 4: "s", 5: "l", 6: "ss", 7: "b", 8: "s"}
ERROR = {1: "s", 2: "s"}


def simple(payload, spec):
    return base.decode_simple(payload, spec)


class Client:
    def __init__(self, name):
        self.name = name
        self.ws = None
        self.backlog = []
        self.queue = asyncio.Queue()
        self.pump_task = None

    async def connect(self, features=FEATURES):
        import websockets
        self.ws = await websockets.connect(base.WS_URL, max_size=2 * 1024 * 1024)
        self.pump_task = asyncio.create_task(self._pump())
        await self.send("client_capabilities", [(1, "b", True), (3, "s", "test"),
                                                (4, "ss", features)])
        raw = await self.wait("server_capabilities")
        return simple(raw, base.CAPS)

    async def _pump(self):
        try:
            async for raw in self.ws:
                f = base.fields(raw)
                payload = f.get(2, [b""])[0]
                if f.get(3, [0])[0]:
                    payload = gzip.decompress(payload)
                self.queue.put_nowait((f[1][0].decode(), payload))
        except Exception:
            pass

    async def send(self, msg_type, parts=()):
        await self.ws.send(base.envelope(msg_type, base.encode_payload("", list(parts))))

    async def wait(self, want, timeout=5.0, pred=None):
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

    async def assert_none(self, forbidden, timeout=0.7, pred=None):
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


async def create_room(client, name):
    await client.send("create_room", [(1, "s", name)])
    created = simple(await client.wait("room_created"), {1: "s", 2: "s", 3: "s"})
    assert len(created[1]) == 8 and created[2], created
    return created[1], created[2]


async def set_privacy(client, visibility, require_approval, room_name=None):
    parts = [(1, "s", visibility), (2, "b", require_approval)]
    if room_name:
        parts.append((3, "s", room_name))
    await client.send("set_room_privacy", parts)
    got = simple(await client.wait("room_privacy_changed"), PRIVACY)
    assert got == {1: visibility, 2: require_approval, 3: room_name or ""}, got
    return got


def decode_summaries(payload):
    out = []
    for raw in base.fields(payload).get(1, []):
        out.append(simple(raw, {1: "s", 2: "s", 3: "s", 4: "l", 5: "s", 6: "b"}))
    return out


async def main():
    clients = []

    def client(name):
        c = Client(name)
        clients.append(c)
        return c

    try:
        # --- room public: langsung masuk tanpa acc, walau approval true ---
        host_a, guest_a = client("hostA"), client("guestA")
        caps = await host_a.connect()
        assert "public_rooms" in caps[4], caps[4]
        print("PASS server_capabilities mengiklankan public_rooms")
        code_a, host_a_id = await create_room(host_a, "HostA")
        await set_privacy(host_a, "public", True, "Room Publik A")
        print("PASS host set public + require_approval + nama room, dapat broadcast")

        await guest_a.connect()
        await guest_a.send("join_room", [(1, "s", code_a), (2, "s", "GuestA")])
        approved = simple(await guest_a.wait("join_approved"), {1: "s", 2: "s"})
        guest_a_id = approved[2]
        assert approved[1] == code_a and guest_a_id, approved
        privacy = simple(await guest_a.wait("room_privacy_changed"), PRIVACY)
        assert privacy == {1: "public", 2: True, 3: "Room Publik A"}, privacy
        await host_a.assert_none("join_request")
        joined = simple(await host_a.wait("user_joined"), {1: "s", 2: "s"})
        assert joined == {1: guest_a_id, 2: "GuestA"}, joined
        print("PASS public join tanpa acc: join_approved + privacy ke tamu, "
              "user_joined ke host, tanpa join_request")

        # pesan system joined buatan relay sampai ke host dan tamu
        for who in (host_a, guest_a):
            chat = simple(await who.wait(
                "chat_message",
                pred=lambda p: simple(p, CHAT)[8] == "joined"), CHAT)
            assert chat[2] == guest_a_id and chat[3] == "GuestA", chat
            assert chat[4] == "GuestA" and chat[5] > 0, chat
            assert chat[6] == [] and chat[7] is True and chat[8] == "joined", chat
        print("PASS system chat joined (system=true, kind=joined, teks=nama) "
              "ke host + tamu")

        # mentions tervalidasi + system palsu dari klien dipaksa mati
        await guest_a.send("chat_message", [
            (1, "s", "m-mention"), (4, "s", "halo @HostA"),
            (6, "ss", ["HostA", "BukanMember", "GuestA", "HostA"]),
            (7, "b", True), (8, "s", "joined")])
        chat = simple(await host_a.wait(
            "chat_message", pred=lambda p: simple(p, CHAT)[1] == "m-mention"), CHAT)
        assert chat[6] == ["HostA", "GuestA"], chat
        assert chat[7] is False and chat[8] == "", chat
        print("PASS mentions hanya username anggota (unik), system palsu "
              "klien dipaksa false/kosong")

        # lagu berjalan buat ringkasan daftar public
        track = bytearray()
        base.w_str(track, 1, "laguA")
        base.w_str(track, 2, "Lagu Room A")
        base.w_str(track, 3, "Penyanyi")
        base.w_long(track, 5, 200_000)
        playback = bytearray()
        base.w_str(playback, 1, "change_track")
        base.w_str(playback, 2, "laguA")
        playback += base.varint((4 << 3) | 2) + base.varint(len(track)) + track
        await host_a.ws.send(base.envelope("playback_action", bytes(playback)))
        await guest_a.wait("sync_playback")

        # --- room private + approval: pending sampai host acc ---
        host_b, guest_b = client("hostB"), client("guestB")
        await host_b.connect()
        code_b, _ = await create_room(host_b, "HostB")
        await guest_b.connect()
        await guest_b.send("join_room", [(1, "s", code_b), (2, "s", "GuestB")])
        await guest_b.assert_none("join_approved")
        req = simple(await host_b.wait("join_request"), {1: "s", 2: "s"})
        assert req[2] == "GuestB", req
        print("PASS private + require_approval: tamu pending, host dapat join_request")
        await host_b.send("approve_join", [(1, "s", req[1])])
        await guest_b.wait("join_approved")
        privacy = simple(await guest_b.wait("room_privacy_changed"), PRIVACY)
        assert privacy == {1: "private", 2: True, 3: ""}, privacy
        print("PASS sesudah di-acc tamu masuk + tahu privasi bawaan private/approval")

        # bukan host tidak boleh mengubah privasi
        await guest_b.send("set_room_privacy",
                           [(1, "s", "public"), (2, "b", False), (3, "s", "Bajakan")])
        err = simple(await guest_b.wait("error"), ERROR)
        assert err[1] == "not_host", err
        await host_b.assert_none("room_privacy_changed")
        print("PASS set_room_privacy bukan host ditolak not_host, tidak disiarkan")

        # host: visibility / nama room tidak valid ditolak
        await host_b.send("set_room_privacy", [(1, "s", "terbuka"), (2, "b", True)])
        err = simple(await host_b.wait("error"), ERROR)
        assert err[1] == "invalid_payload", err
        await host_b.send("set_room_privacy",
                          [(1, "s", "public"), (2, "b", True), (3, "s", "x" * 61)])
        err = simple(await host_b.wait("error"), ERROR)
        assert err[1] == "invalid_payload", err
        print("PASS visibility asing + room_name 61 karakter ditolak invalid_payload")

        # --- room private tanpa approval: langsung masuk ---
        host_c, guest_c = client("hostC"), client("guestC")
        await host_c.connect()
        code_c, _ = await create_room(host_c, "HostC")
        await set_privacy(host_c, "private", False, "Room C")
        await guest_c.connect()
        await guest_c.send("join_room", [(1, "s", code_c), (2, "s", "GuestC")])
        await guest_c.wait("join_approved")
        privacy = simple(await guest_c.wait("room_privacy_changed"), PRIVACY)
        assert privacy == {1: "private", 2: False, 3: "Room C"}, privacy
        await host_c.assert_none("join_request")
        print("PASS private tanpa approval langsung masuk tanpa join_request")

        # --- daftar public: hanya public, anggota terbanyak dulu ---
        host_d = client("hostD")
        await host_d.connect()
        code_d, _ = await create_room(host_d, "HostD")
        await set_privacy(host_d, "public", False)

        outsider = client("outsider")
        await outsider.connect()
        await outsider.send("list_public_rooms")
        rooms = decode_summaries(await outsider.wait("public_rooms"))
        codes = [r[1] for r in rooms]
        assert codes == [code_a, code_d], rooms
        assert code_b not in codes and code_c not in codes, rooms
        first = rooms[0]
        assert first[2] == "HostA" and first[3] == "Room Publik A", first
        assert first[4] == 2 and first[5] == "Lagu Room A" and first[6] is True, first
        second = rooms[1]
        assert second[2] == "HostD" and second[4] == 1 and second[6] is False, second
        print(f"PASS list_public_rooms di luar room hanya public, urut anggota: {rooms}")

        # --- system left saat anggota keluar ---
        await guest_a.send("leave_room")
        left = simple(await host_a.wait("user_left"), {1: "s", 2: "s"})
        assert left == {1: guest_a_id, 2: "GuestA"}, left
        chat = simple(await host_a.wait(
            "chat_message", pred=lambda p: simple(p, CHAT)[8] == "left"), CHAT)
        assert chat[2] == guest_a_id and chat[3] == "GuestA" and chat[4] == "GuestA", chat
        assert chat[7] is True and chat[8] == "left", chat
        print("PASS system chat left ke anggota yang tinggal sesudah leave_room")
    finally:
        for c in clients:
            await c.close()

    with urllib.request.urlopen(base.HTTP_STATUS, timeout=5) as resp:
        status = json.loads(resp.read())
    assert status["version"] == "audici-relay/1.5", status
    assert "public_rooms" in status["features"], status
    print(f"PASS relay-status: {status}")
    print("SEMUA UJI ROOM GLOBAL LULUS")


if __name__ == "__main__":
    serve = "--serve" in sys.argv
    proc = None
    if serve:
        import subprocess
        import time
        env = dict(os.environ, AUDICI_RELAY_PORT="8793")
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
