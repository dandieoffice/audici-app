"""Relay AuDuo Audici: router FastAPI websocket, pola jembatan BBM (nempel backend mysikea).

Protokol mengikuti klien Audici (fork Metrolist):
shared/.../listentogether/network/{Protocol,PortableMessageCodec}.kt
Envelope protobuf: 1=type(string) 2=payload(bytes) 3=compressed(bool) 4=request_id(long).
Payload protobuf per tipe pesan, nomor field persis codec klien.
State hanya di memori; tidak menyimpan data pribadi.
Chat teks room ("chat_message", fitur "room_chat"): anggota room berkirim pesan
teks max 1000 karakter; relay memberi stempel pengirim + waktu server lalu
meneruskan ke semua anggota yang mendukung chat (termasuk pengirim). Riwayat
chat tidak disimpan; anggota yang baru gabung tidak menerima pesan lama.
Klien lama yang tidak kenal tipe ini tidak pernah dikirimi pesan chat.
Voice signaling ("voice_offer"/"voice_answer"/"voice_ice", fitur
"voice_signaling"): diteruskan hanya ke target_user_id di room yang sama,
from_user_id distempel pengirim; data buram (SDP / kandidat ICE JSON),
maks 32 KB. "voice_state": disebar ke anggota lain (bukan pengirim) dengan
user_id distempel pengirim. Audio tidak lewat relay (P2P WebRTC).
Sambung ulang cepat (fitur "fast_reconnect"): anggota yang putus ditahan
masa tenggang (bawaan 300 detik) dan bisa masuk lagi dengan session_token
yang sama sebagai anggota yang sama; snapshot state memakai posisi efektif,
chat terakhir (maks 50) dan status mic anggota lain diputar ulang hanya ke
yang menyambung ulang. Host yang putus tidak membubarkan room: sesudah
5 menit (bawaan 300 detik) suksesi jatuh ke co-host tersambung yang paling
lama bergabung, atau bila tidak ada, anggota tersambung yang paling lama
bergabung, supaya tamu tetap bisa mengendalikan putaran dan menyetujui
permintaan gabung; host lama yang menyambung ulang dengan token yang sama
mengambil alih lagi. Suksesi yang sama berlaku bila host keluar permanen.
Permintaan gabung saat host putus diantrekan, bukan ditolak. Semua memakai
tipe pesan lama, klien 14.1.2 tetap kompatibel.
Co-host (fitur "co_host"): hanya host yang bisa mengangkat/menurunkan
anggota lewat "set_co_host" {user_id, is_co_host}; perubahan disiarkan
sebagai "co_host_changed" {user_id, is_co_host} (payload sama dengan
set_co_host) hanya ke anggota yang mengiklankan fitur "co_host" (pola
chat/reaksi), lalu host menerima "ack". User info di snapshot room state
membawa is_co_host (field 5) dan joined_at_ms epoch (field 6); host
sendiri selalu is_co_host=false di snapshot. Co-host berhak menyetujui/menolak
permintaan gabung dan usulan lagu, menjalankan playback_action (termasuk
aksi antrean), dan mengeluarkan anggota biasa; co-host tidak bisa
mengeluarkan host atau co-host lain (host bisa mengeluarkan siapa pun
selain dirinya). Permintaan gabung dan usulan lagu diteruskan ke host
dan semua co-host yang tersambung. Room menampung maks 15 orang total
termasuk host dan permintaan gabung yang masih menunggu (pending).
Antrean bareng: usulan lagu partner ("suggest_track") distempel
suggested_by nama pengusul dan antrean kanonis room selalu membawa nama
itu, termasuk saat host menerbitkan ulang antrean lokalnya tanpa nama
penambah (relay mempertahankan suggested_by lama per lagu). Usulan saat
host putus disimpan dan diteruskan begitu host kembali / host sementara
terpilih; usulan dari host sendiri langsung masuk antrean. Persetujuan
di room berdua dilakukan klien host otomatis, relay tetap netral.
Reaksi melayang ("room_reaction", fitur "room_reactions"): jenis reaksi
terbatas (heart/star/music/headphones, ikon vektor di klien, tanpa
emoji); relay memberi stempel pengirim + waktu server lalu menyebar ke
anggota yang mendukung reaksi, termasuk pengirim sebagai konfirmasi.
Klien lama tidak pernah dikirimi reaksi.
Room global ("public_rooms"): host mengatur visibilitas room
(public/private), perlu persetujuan gabung atau tidak, dan nama room
("set_room_privacy" -> "room_privacy_changed"). Bawaan room private +
perlu persetujuan. Room public, atau room yang tidak perlu persetujuan,
bisa dimasuki langsung tanpa acc host. "list_public_rooms" (boleh di
luar room) membalas "public_rooms" berisi ringkasan room public saja
(maks 50, anggota terbanyak dulu); room private tidak pernah bocor di
daftar itu. Pesan privasi hanya dikirim ke anggota yang mengiklankan
fitur "public_rooms", pola yang sama dengan chat/reaksi, supaya klien
lama tidak menerima tipe pesan yang tidak dikenalnya.
Chat membawa mentions (field 6, hanya username anggota room, maks 10)
dan penanda system (field 7/8). Penanda system dari klien selalu
dipaksa mati; hanya relay yang membuat pesan system saat anggota
bergabung ("joined", join langsung maupun yang disetujui host) atau
keluar permanen ("left", leave/kick/masa tenggang habis), disiarkan ke
anggota berfitur "room_chat" dan disimpan di riwayat chat. Putus
sambungan dan sambung ulang bukan joined/left.
Endpoint rencana: wss://mysika.my.id/audici/relay
"""
import asyncio
import binascii
import gzip
import os
import secrets
import struct
import time
import uuid
from collections import deque

from fastapi import APIRouter, WebSocket, WebSocketDisconnect

router = APIRouter()  # TANPA prefix, path lengkap literal (pola mysikea)

# --- batas keamanan publik (bisa diatur env) ---
MAX_ENVELOPE = 256 * 1024            # sama dengan batas klien
MAX_PAYLOAD = 2 * 1024 * 1024
MAX_ROOMS = int(os.getenv("AUDICI_MAX_ROOMS", "500"))
MAX_MEMBERS = int(os.getenv("AUDICI_MAX_MEMBERS", "15"))  # total termasuk host + pending
MAX_QUEUE = 1000
MAX_QUEUE_BYTES = 200 * 1024         # sama dengan publishableQueue klien
RECONNECT_GRACE_S = float(os.getenv("AUDICI_RECONNECT_GRACE_S", "1800"))
# Host diberi waktu 5 menit buat masuk lagi sebelum peran pindah ke tamu.
HOST_PROMOTE_DELAY_S = float(os.getenv("AUDICI_HOST_PROMOTE_DELAY_S", "300"))
CHAT_HISTORY_MAX = int(os.getenv("AUDICI_CHAT_HISTORY_MAX", "50"))
JOIN_TIMEOUT_S = 120.0
BUFFER_TIMEOUT_S = 15.0
RATE_LIMIT = (60, 10.0)              # 60 pesan / 10 detik per koneksi
SERVER_VERSION = "audici-relay/1.6"  # 1.1: chat, 1.2: voice, 1.3: sambung ulang cepat, 1.4: reaksi + antrean bareng, 1.5: room global, 1.6: co-host + maks 15
FEATURES = ["request_id", "origin_tag", "drift_report", "desync_canary",
            "suggestion_ack", "replace_queue", "host_sequence", "track_revision",
            "room_chat", "voice_signaling", "fast_reconnect", "room_reactions",
            "public_rooms", "co_host"]
MAX_PUBLIC_ROOMS = 50
MAX_ROOM_NAME = 60
MAX_MENTIONS = 10
MAX_VOICE_SIGNAL_BYTES = 32 * 1024   # sama dengan MAX_VOICE_SIGNAL_BYTES klien
ROOM_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"  # tanpa I,L,O,0,1
REACTION_KINDS = {"heart", "star", "music", "headphones"}  # sama dengan RoomReactions klien

# --- protobuf minimal (mengikuti ProtoWriter/ProtoFields klien) ---

def _varint(value: int) -> bytes:
    value &= (1 << 64) - 1
    out = bytearray()
    while value > 0x7F:
        out.append((value & 0x7F) | 0x80)
        value >>= 7
    out.append(value)
    return bytes(out)


def _read_varint(data: bytes, pos: int):
    value = 0
    for i in range(10):
        if pos >= len(data):
            raise ValueError("varint terpotong")
        b = data[pos]
        pos += 1
        if i == 9 and b > 1:
            raise ValueError("varint overflow")
        value |= (b & 0x7F) << (i * 7)
        if not b & 0x80:
            return value, pos
    raise ValueError("varint tidak valid")


def parse_fields(data: bytes) -> dict:
    """{field_number: [(wire_type, value)]}; value int untuk wire 0/1/5, bytes untuk wire 2."""
    fields, pos, count = {}, 0, 0
    while pos < len(data):
        count += 1
        if count > 16384:
            raise ValueError("terlalu banyak field")
        tag, pos = _read_varint(data, pos)
        if tag == 0 or tag > 0xFFFFFFFF or tag >> 3 == 0:
            raise ValueError("tag tidak valid")
        wire = tag & 7
        if wire == 0:
            value, pos = _read_varint(data, pos)
        elif wire == 1:
            if pos + 8 > len(data):
                raise ValueError("fixed64 terpotong")
            value = struct.unpack_from("<q", data, pos)[0]
            pos += 8
        elif wire == 2:
            length, pos = _read_varint(data, pos)
            if length > len(data) - pos:
                raise ValueError("panjang field tidak valid")
            value = data[pos:pos + length]
            pos += length
        elif wire == 5:
            if pos + 4 > len(data):
                raise ValueError("fixed32 terpotong")
            value = struct.unpack_from("<i", data, pos)[0]
            pos += 4
        else:
            raise ValueError(f"wire type {wire} tidak didukung")
        fields.setdefault(tag >> 3, []).append((wire, value))
    return fields


class Writer:
    def __init__(self):
        self.buf = bytearray()

    def long(self, field, value):
        if value:
            self.buf += _varint(field << 3) + _varint(int(value))
        return self

    def bool(self, field, value):
        return self.long(field, 1 if value else 0)

    def float(self, field, value):
        bits = struct.unpack("<I", struct.pack("<f", float(value)))[0]
        if bits:
            self.buf += _varint((field << 3) | 5) + struct.pack("<I", bits)
        return self

    def bytes(self, field, value):
        if value:
            self.buf += _varint((field << 3) | 2) + _varint(len(value)) + value
        return self

    def string(self, field, value):
        return self.bytes(field, value.encode() if value else b"")

    def done(self):
        return bytes(self.buf)


def _f(fields, num, wire):
    items = fields.get(num)
    if not items:
        return None
    w, v = items[-1]
    if w != wire:
        raise ValueError("wire type salah")
    return v


def f_long(fields, num):
    return _f(fields, num, 0) or 0


def f_bool(fields, num):
    return bool(f_long(fields, num))


def f_float(fields, num):
    v = _f(fields, num, 5)
    return struct.unpack("<f", struct.pack("<i", v))[0] if v is not None else 0.0


def f_bytes(fields, num):
    return _f(fields, num, 2) or b""


def f_str(fields, num):
    return f_bytes(fields, num).decode("utf-8")  # strict, seperti klien


def f_opt_str(fields, num):
    return f_str(fields, num) or None


def f_strs(fields, num):
    return [v.decode("utf-8") for w, v in fields.get(num, []) if w == 2]


def f_nested(fields, num):
    items = [v for w, v in fields.get(num, []) if w == 2]
    return parse_fields(b"".join(items)) if items else None


def f_repeated(fields, num):
    return [parse_fields(v) for w, v in fields.get(num, []) if w == 2]


# --- payload <-> dict, nomor field persis PortableMessageCodec.kt ---

def decode_track(f):
    return {"id": f_str(f, 1), "title": f_str(f, 2), "artist": f_str(f, 3),
            "album": f_opt_str(f, 4), "duration": f_long(f, 5),
            "thumbnail": f_opt_str(f, 6), "suggested_by": f_opt_str(f, 7)}


def encode_track(t):
    return (Writer().string(1, t.get("id")).string(2, t.get("title")).string(3, t.get("artist"))
            .string(4, t.get("album")).long(5, t.get("duration", 0))
            .string(6, t.get("thumbnail")).string(7, t.get("suggested_by")).done())


def decode_room(f):
    return {"room_code": f_str(f, 1), "host_id": f_str(f, 2),
            "users": [{"user_id": f_str(u, 1), "username": f_str(u, 2),
                       "is_host": f_bool(u, 3), "is_connected": f_bool(u, 4),
                       "is_co_host": f_bool(u, 5), "joined_at_ms": f_long(u, 6)}
                      for u in f_repeated(f, 3)],
            "current_track": decode_track(f_nested(f, 4)) if f_nested(f, 4) else None,
            "is_playing": f_bool(f, 5), "position": f_long(f, 6), "last_update": f_long(f, 7),
            "volume": f_float(f, 8), "queue": [decode_track(t) for t in f_repeated(f, 9)],
            "revision": f_long(f, 10), "queue_title": f_opt_str(f, 11)}


def encode_room(r):
    w = Writer().string(1, r["room_code"]).string(2, r["host_id"])
    for u in r["users"]:
        w.bytes(3, Writer().string(1, u["user_id"]).string(2, u["username"])
                .bool(3, u["is_host"]).bool(4, u["is_connected"])
                .bool(5, u.get("is_co_host", False))
                .long(6, u.get("joined_at_ms", 0)).done())
    if r.get("current_track"):
        w.bytes(4, encode_track(r["current_track"]))
    w.bool(5, r["is_playing"]).long(6, r["position"]).long(7, r["last_update"]).float(8, r["volume"])
    for t in r.get("queue", []):
        w.bytes(9, encode_track(t))
    return w.long(10, r["revision"]).string(11, r.get("queue_title")).done()


def _playback(f):
    return {"action": f_str(f, 1), "track_id": f_opt_str(f, 2), "position": f_long(f, 3),
            "track_info": decode_track(f_nested(f, 4)) if f_nested(f, 4) else None,
            "insert_next": f_bool(f, 5) or None, "queue": [decode_track(t) for t in f_repeated(f, 6)],
            "queue_title": f_opt_str(f, 7), "volume": f_float(f, 8),
            "server_time": f_long(f, 9) or None, "revision": f_long(f, 10),
            "captured_at_server_time": f_long(f, 11) or None, "replace_queue": f_bool(f, 12),
            "origin_user_id": f_opt_str(f, 13), "host_sequence": f_long(f, 14)}


def _enc_playback(p):
    w = (Writer().string(1, p["action"]).string(2, p.get("track_id")).long(3, p.get("position") or 0))
    if p.get("track_info"):
        w.bytes(4, encode_track(p["track_info"]))
    w.bool(5, p.get("insert_next") is True)
    for t in p.get("queue") or []:
        w.bytes(6, encode_track(t))
    return (w.string(7, p.get("queue_title")).float(8, p.get("volume") if p.get("volume") is not None else 1.0)
            .long(9, p.get("server_time") or 0).long(10, p.get("revision", 0))
            .long(11, p.get("captured_at_server_time") or 0).bool(12, p.get("replace_queue", False))
            .string(13, p.get("origin_user_id")).long(14, p.get("host_sequence", 0)).done())


def decode_public_room_summary(f):
    return {"room_code": f_str(f, 1), "host_name": f_str(f, 2),
            "room_name": f_opt_str(f, 3), "member_count": f_long(f, 4),
            "current_track_title": f_opt_str(f, 5),
            "require_approval": f_bool(f, 6)}


def encode_public_room_summary(s):
    return (Writer().string(1, s.get("room_code")).string(2, s.get("host_name"))
            .string(3, s.get("room_name")).long(4, s.get("member_count", 0))
            .string(5, s.get("current_track_title"))
            .bool(6, s.get("require_approval", False)).done())


# skema sederhana: field -> (nama, jenis); jenis: s=str o=opt-str l=long b=bool f=float t=track r=room ss=[str] tt=[track] ps=[ringkasan room public]
SCHEMAS = {
    "create_room": {1: ("username", "s")},
    "join_room": {1: ("room_code", "s"), 2: ("username", "s")},
    "approve_join": {1: ("user_id", "s")},
    "reject_join": {1: ("user_id", "s"), 2: ("reason", "o")},
    "buffer_ready": {1: ("track_id", "s"), 2: ("track_revision", "l")},
    "kick_user": {1: ("user_id", "s"), 2: ("reason", "o")},
    "transfer_host": {1: ("new_host_id", "s")},
    "set_co_host": {1: ("user_id", "s"), 2: ("is_co_host", "b")},
    # payload sama persis dengan set_co_host, sesuai codec klien
    "co_host_changed": {1: ("user_id", "s"), 2: ("is_co_host", "b")},
    "ping": {1: ("client_time", "l"), 2: ("sequence", "l"), 3: ("has_position", "b"),
             4: ("track_id", "o"), 5: ("position", "l"), 6: ("position_captured_at_server_time", "l"),
             7: ("has_state_hash", "b"), 8: ("state_hash", "l")},
    "reconnect": {1: ("session_token", "s")},
    "suggest_track": {1: ("track_info", "t")},
    "approve_suggestion": {1: ("suggestion_id", "s")},
    "reject_suggestion": {1: ("suggestion_id", "s"), 2: ("reason", "o")},
    "room_created": {1: ("room_code", "s"), 2: ("user_id", "s"), 3: ("session_token", "s")},
    "join_request": {1: ("user_id", "s"), 2: ("username", "s")},
    "join_approved": {1: ("room_code", "s"), 2: ("user_id", "s"), 3: ("session_token", "s"), 4: ("state", "r")},
    "join_rejected": {1: ("reason", "s")},
    "user_joined": {1: ("user_id", "s"), 2: ("username", "s"),
                    3: ("is_co_host", "b"), 4: ("joined_at_ms", "l")},
    "user_left": {1: ("user_id", "s"), 2: ("username", "s")},
    "buffer_wait": {1: ("track_id", "s"), 2: ("waiting_for", "ss")},
    "buffer_complete": {1: ("track_id", "s")},
    "error": {1: ("code", "s"), 2: ("message", "s")},
    "pong": {1: ("client_time", "l"), 2: ("server_receive_time", "l"), 3: ("server_send_time", "l"),
             4: ("sequence", "l"), 5: ("drift_valid", "b"), 6: ("drift_ms", "l"), 7: ("state_mismatch", "b")},
    "host_changed": {1: ("new_host_id", "s"), 2: ("new_host_name", "s")},
    "kicked": {1: ("reason", "s")},
    "sync_state": {1: ("current_track", "t"), 2: ("is_playing", "b"), 3: ("position", "l"),
                   4: ("last_update", "l"), 5: ("queue", "tt"), 6: ("volume", "f"),
                   7: ("revision", "l"), 8: ("queue_title", "o")},
    "reconnected": {1: ("room_code", "s"), 2: ("user_id", "s"), 3: ("state", "r"), 4: ("is_host", "b")},
    "user_reconnected": {1: ("user_id", "s"), 2: ("username", "s"),
                         3: ("is_co_host", "b"), 4: ("joined_at_ms", "l")},
    "user_disconnected": {1: ("user_id", "s"), 2: ("username", "s")},
    "suggestion_received": {1: ("suggestion_id", "s"), 2: ("from_user_id", "s"),
                            3: ("from_username", "s"), 4: ("track_info", "t")},
    "suggestion_approved": {1: ("suggestion_id", "s"), 2: ("track_info", "t")},
    "suggestion_rejected": {1: ("suggestion_id", "s"), 2: ("reason", "o")},
    "client_capabilities": {1: ("supports_protobuf", "b"), 2: ("supports_compression", "b"),
                            3: ("client_version", "s"), 4: ("features", "ss")},
    "server_capabilities": {1: ("supports_protobuf", "b"), 2: ("supports_compression", "b"),
                            3: ("server_version", "s"), 4: ("features", "ss"), 5: ("can_host", "b")},
    "server_restarting": {1: ("eta_ms", "l"), 2: ("reason", "o")},
    "suggestion_submitted": {1: ("suggestion_id", "s"), 2: ("track_info", "t")},
    "chat_message": {1: ("message_id", "s"), 2: ("from_user_id", "s"),
                     3: ("from_username", "s"), 4: ("text", "s"), 5: ("sent_at_ms", "l"),
                     6: ("mentions", "ss"), 7: ("system", "b"), 8: ("system_kind", "o")},
    "public_rooms": {1: ("rooms", "ps")},
    "set_room_privacy": {1: ("visibility", "s"), 2: ("require_approval", "b"),
                         3: ("room_name", "o")},
    "room_privacy_changed": {1: ("visibility", "s"), 2: ("require_approval", "b"),
                             3: ("room_name", "o")},
    "voice_offer": {1: ("from_user_id", "s"), 2: ("target_user_id", "s"), 3: ("data", "s")},
    "voice_answer": {1: ("from_user_id", "s"), 2: ("target_user_id", "s"), 3: ("data", "s")},
    "voice_ice": {1: ("from_user_id", "s"), 2: ("target_user_id", "s"), 3: ("data", "s")},
    "voice_state": {1: ("user_id", "s"), 2: ("mic_enabled", "b")},
    "room_reaction": {1: ("reaction_id", "s"), 2: ("from_user_id", "s"),
                      3: ("from_username", "s"), 4: ("kind", "s"), 5: ("sent_at_ms", "l")},
}
PAYLOADLESS = {"leave_room", "request_sync", "ack", "list_public_rooms"}
KNOWN_TYPES = set(SCHEMAS) | PAYLOADLESS | {"playback_action", "sync_playback"}


def decode_payload(msg_type, data: bytes):
    if msg_type in PAYLOADLESS:
        return None
    f = parse_fields(data)
    if msg_type in ("playback_action", "sync_playback"):
        return _playback(f)
    out = {}
    for num, (name, kind) in SCHEMAS[msg_type].items():
        if kind == "s":
            out[name] = f_str(f, num)
        elif kind == "o":
            out[name] = f_opt_str(f, num)
        elif kind == "l":
            out[name] = f_long(f, num)
        elif kind == "b":
            out[name] = f_bool(f, num)
        elif kind == "f":
            out[name] = f_float(f, num)
        elif kind == "ss":
            out[name] = f_strs(f, num)
        elif kind == "tt":
            out[name] = [decode_track(t) for t in f_repeated(f, num)]
        elif kind == "ps":
            out[name] = [decode_public_room_summary(s) for s in f_repeated(f, num)]
        elif kind == "t":
            nested = f_nested(f, num)
            out[name] = decode_track(nested) if nested else None
        elif kind == "r":
            nested = f_nested(f, num)
            if nested is None:
                raise ValueError("state room hilang")
            out[name] = decode_room(nested)
    return out


def encode_payload(msg_type, p) -> bytes:
    if msg_type in PAYLOADLESS or p is None:
        return b""
    if msg_type in ("playback_action", "sync_playback"):
        return _enc_playback(p)
    w = Writer()
    for num, (name, kind) in SCHEMAS[msg_type].items():
        v = p.get(name)
        if kind in ("s", "o"):
            w.string(num, v)
        elif kind == "l":
            w.long(num, v or 0)
        elif kind == "b":
            w.bool(num, bool(v))
        elif kind == "f":
            w.float(num, v or 0.0)
        elif kind == "ss":
            for item in v or []:
                w.string(num, item)
        elif kind == "tt":
            for t in v or []:
                w.bytes(num, encode_track(t))
        elif kind == "ps":
            for s in v or []:
                w.bytes(num, encode_public_room_summary(s))
        elif kind == "t":
            if v:
                w.bytes(num, encode_track(v))
        elif kind == "r":
            w.bytes(num, encode_room(v))
    return w.done()


def encode_envelope(msg_type, payload, request_id=0, compression=False) -> bytes:
    data = encode_payload(msg_type, payload)
    compressed = False
    if compression and len(data) > 100:
        gz = gzip.compress(data)
        if len(gz) < len(data):
            data, compressed = gz, True
    return (Writer().string(1, msg_type).bytes(2, data)
            .bool(3, compressed).long(4, request_id).done())


def decode_envelope(data: bytes):
    if len(data) > MAX_ENVELOPE:
        raise ValueError("envelope terlalu besar")
    f = parse_fields(data)
    msg_type = f_str(f, 1)
    if msg_type not in KNOWN_TYPES:
        raise ValueError(f"tipe pesan tidak dikenal: {msg_type}")
    payload = f_bytes(f, 2)
    if f_bool(f, 3):
        payload = gzip.decompress(payload)
        if len(payload) > MAX_PAYLOAD:
            raise ValueError("payload terlalu besar")
    return msg_type, payload, f_long(f, 4)


def room_state_hash(current_track_id, queue) -> int:
    """CRC-32 IEEE sama dengan roomStateHash di Protocol.kt."""
    data = ((current_track_id or "") + "\n").encode()
    for t in queue:
        data += (t["id"] + "\n").encode()
    return binascii.crc32(data) & 0xFFFFFFFF


def now_ms() -> int:
    return int(time.time() * 1000)


# --- state room di memori ---

class Member:
    def __init__(self, user_id, username, token):
        self.user_id, self.username, self.token = user_id, username, token
        self.conn = None            # Conn aktif atau None (sedang putus, masa tenggang)
        self.joined_at = time.monotonic()   # urutan suksesi (tahan lompatan jam dinding)
        self.joined_at_ms = now_ms()        # epoch ms buat klien (tampil/urutan gabung)
        self.is_co_host = False
        self.disconnected_at = None  # monotonic saat putus terakhir, None bila tersambung
        self.grace_task = None
        self.mic_enabled = False    # status mic terakhir yang dilaporkan klien


class Room:
    def __init__(self, code, host: Member):
        self.code = code
        self.host_id = host.user_id
        self.members = {host.user_id: host}
        self.pending = {}           # user_id -> (username, Conn, task timeout)
        self.suggestions = {}       # suggestion_id -> (from_user_id, track)
        self.current_track = None
        self.is_playing = False
        self.position = 0
        self.last_update = now_ms()
        self.volume = 1.0
        self.queue = []
        self.queue_added_at = []  # sejajar queue: kapan lagu masuk antrean kanonis
        self.queue_title = None
        self.revision = 0
        self.buffer_ready = {}      # user_id -> (track_id, track_revision)
        self.buffer_task = None
        self.chat_history = deque(maxlen=CHAT_HISTORY_MAX)  # untuk putar ulang saat reconnect
        self.former_host_id = None  # host lama yang putus; berhak ambil alih saat reconnect
        self.host_disconnected_at = None
        self.visibility = "private"   # "public" tampil di daftar room global
        self.require_approval = True  # gabung perlu acc host (room public tetap langsung)
        self.room_name = None
        self.promote_task = None
        self.lock = asyncio.Lock()

    def state(self):
        # Snapshot posisi efektif saat ini, supaya yang baru menyambung ulang
        # langsung di posisi lagu yang benar tanpa menunggu sinkron berikutnya.
        at = now_ms()
        return {"room_code": self.code, "host_id": self.host_id,
                "users": [{"user_id": m.user_id, "username": m.username,
                           "is_host": m.user_id == self.host_id,
                           "is_connected": m.conn is not None,
                           # Host tidak pernah tampil sebagai co-host; bendera
                           # co-host host sementara muncul lagi sesudah host
                           # asal mengambil alih.
                           "is_co_host": m.is_co_host and m.user_id != self.host_id,
                           "joined_at_ms": m.joined_at_ms}
                          for m in self.members.values()],
                "current_track": self.current_track, "is_playing": self.is_playing,
                "position": self.effective_position(at),
                "last_update": at if self.is_playing else self.last_update,
                "volume": self.volume, "queue": list(self.queue),
                "revision": self.revision, "queue_title": self.queue_title}

    def effective_position(self, at_ms):
        if self.is_playing:
            return self.position + max(0, at_ms - self.last_update)
        return self.position


ROOMS = {}          # code -> Room
TOKENS = {}         # session_token -> (room_code, user_id)


class Conn:
    def __init__(self, ws: WebSocket):
        self.ws = ws
        self.compression = False
        self.room = None
        self.user_id = None
        self.features = set()     # fitur dari client_capabilities ("room_chat" dkk)
        self.pending_room = None    # room yang sedang diminta join
        self.pending_user_id = None
        self.sent_times = deque()
        self.send_lock = asyncio.Lock()

    async def send(self, msg_type, payload=None, request_id=0):
        data = encode_envelope(msg_type, payload, request_id, self.compression)
        async with self.send_lock:
            await self.ws.send_bytes(data)

    async def error(self, code, message, request_id=0):
        await self.send("error", {"code": code, "message": message}, request_id)

    def rate_ok(self):
        now = time.monotonic()
        limit, window = RATE_LIMIT
        while self.sent_times and self.sent_times[0] < now - window:
            self.sent_times.popleft()
        self.sent_times.append(now)
        return len(self.sent_times) <= limit


async def broadcast(room: Room, msg_type, payload, exclude_user_id=None, only_feature=None):
    """Teruskan ke anggota room. only_feature: hanya ke koneksi yang mengiklankan
    fitur itu (dipakai chat supaya klien lama yang tidak kenal tipe pesan tidak
    pernah menerima envelope yang tidak bisa mereka decode)."""
    for m in list(room.members.values()):
        if m.conn is not None and m.user_id != exclude_user_id:
            if only_feature is not None and only_feature not in m.conn.features:
                continue
            try:
                await m.conn.send(msg_type, payload)
            except Exception:
                pass


def room_privacy_payload(room: Room):
    return {"visibility": room.visibility,
            "require_approval": room.require_approval,
            "room_name": room.room_name}


async def broadcast_room_privacy(room: Room):
    # Hanya ke anggota yang mengiklankan public_rooms: klien lama tidak
    # kenal tipe ini dan tidak boleh menerimanya (pola chat/reaksi).
    await broadcast(room, "room_privacy_changed", room_privacy_payload(room),
                    only_feature="public_rooms")


def is_privileged(room: Room, user_id):
    """Host dan co-host: acc gabung/usulan, playback/antrean, kick anggota biasa."""
    if user_id == room.host_id:
        return True
    member = room.members.get(user_id)
    return member is not None and member.is_co_host


def privileged_members(room: Room):
    return [m for m in room.members.values() if is_privileged(room, m.user_id)]


def pick_successor(room: Room, exclude_user_id=None, connected_only=False):
    """Penerus host: co-host tersambung paling lama gabung, lalu anggota
    tersambung paling lama gabung. Bila tidak ada yang tersambung dan
    connected_only mati (host keluar permanen), urutan yang sama di antara
    anggota yang sedang putus supaya room tetap punya host."""
    candidates = [m for m in room.members.values() if m.user_id != exclude_user_id]
    tiers = [(True, True), (True, False)]
    if not connected_only:
        tiers += [(False, True), (False, False)]
    for want_connected, want_co_host in tiers:
        tier = [m for m in candidates
                if (m.conn is not None) == want_connected
                and m.is_co_host == want_co_host]
        if tier:
            return min(tier, key=lambda m: (m.joined_at, m.joined_at_ms, m.user_id))
    return None


async def broadcast_co_host_changed(room: Room, member: Member):
    # Hanya ke anggota berfitur co_host: klien lama tidak kenal tipe ini.
    await broadcast(room, "co_host_changed",
                    {"user_id": member.user_id,
                     "is_co_host": member.is_co_host and member.user_id != room.host_id},
                    only_feature="co_host")


def public_room_summary(room: Room):
    host = room.members.get(room.host_id)
    return {"room_code": room.code,
            "host_name": host.username if host else "",
            "room_name": room.room_name,
            "member_count": len(room.members),
            "current_track_title": (room.current_track or {}).get("title") or None,
            "require_approval": room.require_approval}


async def emit_system_chat(room: Room, user_id, username, kind):
    """Pesan system joined/left buatan relay saja, bukan dari klien."""
    chat = {"message_id": uuid.uuid4().hex, "from_user_id": user_id,
            "from_username": username, "text": username,
            "sent_at_ms": now_ms(), "mentions": [],
            "system": True, "system_kind": kind}
    room.chat_history.append(chat)
    await broadcast(room, "chat_message", chat, only_feature="room_chat")


def valid_username(name):
    return isinstance(name, str) and 1 <= len(name.strip()) <= 64


def valid_track(t):
    if not isinstance(t, dict) or not t.get("id") or len(t["id"]) > 128:
        return False
    for key in ("title", "artist", "album", "thumbnail", "suggested_by"):
        v = t.get(key)
        if v is not None and (not isinstance(v, str) or len(v) > 1024):
            return False
    return isinstance(t.get("duration", 0), int) and 0 <= t.get("duration", 0) <= 86_400_000


def queue_wire_size(queue):
    return sum(32 + sum(len((t.get(k) or "").encode())
                         for k in ("id", "title", "artist", "album", "thumbnail", "suggested_by"))
               for t in queue)


def new_room_code():
    for _ in range(100):
        code = "".join(secrets.choice(ROOM_ALPHABET) for _ in range(8))  # UI klien: ROOM_CODE_LENGTH=8
        if code not in ROOMS:
            return code
    return None


def drop_room(room: Room):
    ROOMS.pop(room.code, None)
    for m in room.members.values():
        TOKENS.pop(m.token, None)
        if m.grace_task:
            m.grace_task.cancel()
    for _, _, task in room.pending.values():
        task.cancel()
    if room.buffer_task:
        room.buffer_task.cancel()
    if room.promote_task:
        room.promote_task.cancel()


async def remove_member(room: Room, user_id, notify=True):
    """Hapus anggota permanen; pindah host / hapus room bila perlu."""
    member = room.members.pop(user_id, None)
    if member is None:
        return
    if room.former_host_id == user_id:
        room.former_host_id = None  # hak ambil alih gugur (keluar/dikeluarkan/tenggang habis)
    TOKENS.pop(member.token, None)
    if member.grace_task:
        member.grace_task.cancel()
    room.buffer_ready.pop(user_id, None)
    if not room.members:
        drop_room(room)
        return
    if notify:
        await broadcast(room, "user_left", {"user_id": user_id, "username": member.username})
        await emit_system_chat(room, user_id, member.username, "left")
    if room.host_id == user_id:
        # Suksesi: co-host tersambung paling lama gabung, lalu anggota
        # tersambung paling lama gabung (pick_successor). Hak ambil alih
        # host asal (former_host_id) tidak disentuh di sini.
        new_host = pick_successor(room, exclude_user_id=user_id)
        room.host_id = new_host.user_id
        if new_host.conn is not None:
            room.host_disconnected_at = None
            if room.promote_task:
                room.promote_task.cancel()
                room.promote_task = None
        else:
            # Penerus sedang putus: hitung 5 menit dari putusnya dia,
            # bukan dari sekarang.
            room.host_disconnected_at = new_host.disconnected_at or time.monotonic()
            schedule_host_promotion(room)
        await broadcast(room, "host_changed",
                        {"new_host_id": new_host.user_id, "new_host_name": new_host.username})
        await deliver_pending_joins(room, only_user_id=new_host.user_id)
        await deliver_pending_suggestions(room, only_user_id=new_host.user_id)
    await maybe_buffer_complete(room)


async def deliver_pending_joins(room: Room, only_user_id=None):
    """Kirim permintaan gabung yang terantre ke host/co-host tersambung.

    only_user_id membatasi ke satu penerima (yang baru jadi host/co-host
    atau baru menyambung ulang) supaya yang lain tidak menerima duplikat.
    """
    recipients = [m for m in privileged_members(room)
                  if m.conn is not None
                  and (only_user_id is None or m.user_id == only_user_id)]
    for pending_id, (username, _conn, _task) in list(room.pending.items()):
        for recipient in recipients:
            try:
                await recipient.conn.send("join_request",
                                          {"user_id": pending_id, "username": username})
            except Exception:
                pass


async def deliver_pending_suggestions(room: Room, only_user_id=None):
    """Teruskan usulan lagu yang menunggu ke host/co-host tersambung.

    Usulan partner saat host putus dulu hilang begitu saja; sekarang
    disimpan di room.suggestions dan dikirim ulang saat host/co-host
    kembali, host sementara terpilih, atau host berpindah. Pengusul
    sendiri tidak dikirimi usulannya. only_user_id: satu penerima saja.
    """
    recipients = [m for m in privileged_members(room)
                  if m.conn is not None
                  and (only_user_id is None or m.user_id == only_user_id)]
    if not recipients:
        return
    for suggestion_id, (from_user_id, track) in list(room.suggestions.items()):
        sender = room.members.get(from_user_id)
        for recipient in recipients:
            if recipient.user_id == from_user_id:
                continue
            try:
                await recipient.conn.send(
                    "suggestion_received",
                    {"suggestion_id": suggestion_id, "from_user_id": from_user_id,
                     "from_username": sender.username if sender else track.get("suggested_by") or "",
                     "track_info": track})
            except Exception:
                pass


async def approve_suggestion(room: Room, suggestion_id, origin_user_id):
    """Masukkan usulan ke antrean kanonis dan siarkan ke seluruh room."""
    entry = room.suggestions.pop(suggestion_id, None)
    if entry is None:
        return False
    _from_user_id, track = entry
    room.revision += 1
    room.last_update = now_ms()
    room.queue = room.queue + [track]
    room.queue_added_at = room.queue_added_at + [room.last_update]
    await broadcast(room, "suggestion_approved",
                    {"suggestion_id": suggestion_id, "track_info": track})
    await broadcast(room, "sync_playback",
                    {"action": "queue_add", "track_info": track, "queue": list(room.queue),
                     "queue_title": room.queue_title, "volume": room.volume,
                     "server_time": room.last_update, "revision": room.revision,
                     "origin_user_id": origin_user_id})
    return True


async def promote_interim_host(room: Room):
    """Host putus lebih dari 5 menit: suksesi ke co-host tersambung paling
    lama gabung, atau anggota tersambung paling lama gabung bila tidak
    ada co-host tersambung.

    Host lama dicatat di former_host_id dan mengambil alih lagi bila
    menyambung ulang dengan session_token yang sama sebelum tenggang habis.
    """
    host = room.members.get(room.host_id)
    if host is None or host.conn is not None:
        return
    new_host = pick_successor(room, exclude_user_id=room.host_id, connected_only=True)
    if new_host is None:
        return  # tidak ada yang tersambung; room menunggu di masa tenggang
    if room.former_host_id is None:
        # Jangan timpa hak ambil alih host asal bila host sementara ikut putus.
        room.former_host_id = room.host_id
    room.host_id = new_host.user_id
    room.host_disconnected_at = None
    await broadcast(room, "host_changed",
                    {"new_host_id": new_host.user_id, "new_host_name": new_host.username})
    await deliver_pending_joins(room, only_user_id=new_host.user_id)
    await deliver_pending_suggestions(room, only_user_id=new_host.user_id)
    await maybe_buffer_complete(room)


def schedule_host_promotion(room: Room):
    if room.promote_task:
        room.promote_task.cancel()
    # Sisa waktu menuju 5 menit sejak host putus; penerus yang sudah lama
    # putus tidak membuat anggota tersambung menunggu 5 menit lagi.
    delay = HOST_PROMOTE_DELAY_S
    if room.host_disconnected_at is not None:
        delay = max(0.0, HOST_PROMOTE_DELAY_S
                    - (time.monotonic() - room.host_disconnected_at))

    async def later():
        try:
            await asyncio.sleep(delay)
        except asyncio.CancelledError:
            return
        room.promote_task = None
        await promote_interim_host(room)

    room.promote_task = asyncio.create_task(later())


async def grace_expire(room: Room, user_id):
    try:
        await asyncio.sleep(RECONNECT_GRACE_S)
    except asyncio.CancelledError:
        return
    member = room.members.get(user_id)
    if member is not None and member.conn is None:
        await remove_member(room, user_id)


async def maybe_buffer_complete(room: Room):
    if not room.current_track:
        return
    track_id, revision = room.current_track["id"], room.revision
    # Ack tamu cukup cocok lagunya: revisi server naik tiap aksi host
    # (termasuk PLAY sesudah change_track), jadi menuntut revisi persis
    # membuat barrier macet sampai timeout walau tamu sudah siap.
    waiting = [m for m in room.members.values()
               if m.user_id != room.host_id and m.conn is not None
               and (room.buffer_ready.get(m.user_id) or (None,))[0] != track_id]
    if waiting:
        # Host dan co-host sama-sama bisa menjalankan playback, jadi
        # pemberitahuan menunggu buffer dikirim ke keduanya.
        for recipient in privileged_members(room):
            if recipient.conn is not None:
                try:
                    await recipient.conn.send(
                        "buffer_wait",
                        {"track_id": track_id,
                         "waiting_for": [m.username for m in waiting]})
                except Exception:
                    pass
        return
    if room.buffer_task:
        room.buffer_task.cancel()
        room.buffer_task = None
    await broadcast(room, "buffer_complete", {"track_id": track_id})


async def buffer_timeout(room: Room, track_id, revision):
    try:
        await asyncio.sleep(BUFFER_TIMEOUT_S)
    except asyncio.CancelledError:
        return
    if room.current_track and room.current_track["id"] == track_id and room.revision == revision:
        room.buffer_task = None
        await broadcast(room, "buffer_complete", {"track_id": track_id})


def _with_attribution(room: Room, queue):
    """Pertahankan suggested_by lama bila antrean baru tidak membawanya.

    Host menerbitkan ulang antrean lokalnya sebagai lagu polos; tanpa ini
    nama partner yang menambahkan lagu hilang dari antrean bareng.
    """
    known = {}
    for t in list(room.queue) + ([room.current_track] if room.current_track else []):
        if t.get("suggested_by"):
            known[t["id"]] = t["suggested_by"]
    for _uid, t in room.suggestions.values():
        if t.get("suggested_by"):
            known[t["id"]] = t["suggested_by"]
    out = []
    for t in queue or []:
        if not t.get("suggested_by") and t["id"] in known:
            t = dict(t, suggested_by=known[t["id"]])
        out.append(t)
    return out


def _set_room_queue(room: Room, queue):
    """Ganti antrean kanonis sambil mempertahankan waktu masuk lagu lama."""
    old_by_id = {}
    for track, added_at in zip(room.queue, room.queue_added_at):
        old_by_id.setdefault(track["id"], []).append(added_at)
    now = now_ms()
    room.queue = list(queue or [])
    room.queue_added_at = [
        old_by_id[track["id"]].pop(0) if old_by_id.get(track["id"]) else now
        for track in room.queue
    ]


def _preserve_queue_additions_after_snapshot(room: Room, incoming, captured_at, current_track_id):
    """Jangan biarkan snapshot host lama menghapus usulan member yang baru masuk.

    Host bisa mengambil snapshot antrean sebelum usulan member disetujui,
    lalu mengirim change_track sesudah relay memasukkan usulan itu. Lagu
    yang masuk sesudah captured_at snapshot bukan lagu yang sengaja
    dihapus host, jadi dipertahankan di belakang antrean snapshot.
    """
    if not captured_at:
        return list(incoming or [])
    present = {}
    for track in incoming or []:
        present[track["id"]] = present.get(track["id"], 0) + 1
    preserved = []
    for track, added_at in zip(room.queue, room.queue_added_at):
        if added_at <= captured_at or track["id"] == current_track_id:
            continue
        if present.get(track["id"], 0) > 0:
            present[track["id"]] -= 1
        else:
            preserved.append(track)
    return list(incoming or []) + preserved


def apply_playback(room: Room, p, origin_user_id):
    """Cermin ListenTogetherProtocolReducer klien + revision/server_time dari server."""
    action = p["action"]
    if p.get("queue"):
        p = dict(p, queue=_with_attribution(room, p["queue"]))
    if p.get("track_info") and not p["track_info"].get("suggested_by"):
        merged = _with_attribution(room, [p["track_info"]])
        p = dict(p, track_info=merged[0])
    if action == "play":
        room.is_playing = True
        room.position = p["position"]
    elif action == "pause":
        room.is_playing = False
        room.position = p["position"]
    elif action == "seek":
        room.position = p["position"]
    elif action == "change_track":
        room.current_track = p.get("track_info")
        room.position = p["position"] or 0
        room.is_playing = False
        _set_room_queue(room, _preserve_queue_additions_after_snapshot(
            room, p.get("queue") or [], p.get("captured_at_server_time"),
            (p.get("track_info") or {}).get("id") or p.get("track_id")))
        room.queue_title = p.get("queue_title")
        room.buffer_ready.clear()
    elif action == "sync_queue":
        _set_room_queue(room, _preserve_queue_additions_after_snapshot(
            room, p.get("queue") or [], p.get("captured_at_server_time"),
            (room.current_track or {}).get("id")))
        room.queue_title = p.get("queue_title")
    elif action == "queue_add":
        if p.get("queue"):
            _set_room_queue(room, p["queue"])
        elif p.get("track_info"):
            _set_room_queue(room, ([p["track_info"]] + room.queue)
                            if p.get("insert_next") else room.queue + [p["track_info"]])
    elif action == "queue_remove":
        if p.get("queue"):
            _set_room_queue(room, p["queue"])
        else:
            _set_room_queue(room, [t for t in room.queue if t["id"] != p.get("track_id")])
    elif action == "queue_clear":
        _set_room_queue(room, [])
    elif action == "set_volume":
        room.volume = min(1.0, max(0.0, p.get("volume", room.volume)))
    # skip_next/skip_prev: state menyusul lewat change_track host
    room.revision += 1
    room.last_update = now_ms()
    out = dict(p)
    out.update({"queue": list(room.queue), "queue_title": room.queue_title,
                "volume": room.volume, "server_time": room.last_update,
                "revision": room.revision, "origin_user_id": origin_user_id})
    if action == "change_track":
        out["replace_queue"] = True
    return out


async def admit_member(room: Room, conn: Conn, user_id, username):
    """Masukkan anggota baru: join langsung (public/tanpa acc) dan yang
    disetujui host lewat jalur yang sama persis."""
    member = Member(user_id, username, secrets.token_urlsafe(32))
    member.conn = conn
    room.members[member.user_id] = member
    TOKENS[member.token] = (room.code, member.user_id)
    conn.room, conn.user_id = room, member.user_id
    await conn.send("join_approved",
                    {"room_code": room.code, "user_id": member.user_id,
                     "session_token": member.token, "state": room.state()})
    await broadcast(room, "user_joined",
                    {"user_id": member.user_id, "username": username,
                     "is_co_host": False, "joined_at_ms": member.joined_at_ms},
                    exclude_user_id=member.user_id)
    if "public_rooms" in conn.features:
        try:
            await conn.send("room_privacy_changed", room_privacy_payload(room))
        except Exception:
            pass
    await emit_system_chat(room, member.user_id, username, "joined")
    if "voice_signaling" in conn.features:
        for other in list(room.members.values()):
            if other.user_id != member.user_id and other.conn is not None:
                try:
                    await conn.send("voice_state",
                                    {"user_id": other.user_id,
                                     "mic_enabled": other.mic_enabled})
                except Exception:
                    break
    if room.host_disconnected_at is not None and \
            time.monotonic() - room.host_disconnected_at >= HOST_PROMOTE_DELAY_S:
        # Host sudah putus lebih dari 5 menit dan jadwal promosi lewat
        # tanpa calon tersambung; anggota yang baru masuk ini memicunya.
        await promote_interim_host(room)
    return member


# --- handler per pesan ---

async def handle(conn: Conn, msg_type, payload, request_id):
    room, user_id = conn.room, conn.user_id

    if msg_type == "client_capabilities":
        conn.compression = bool(payload.get("supports_compression"))
        conn.features = {f for f in (payload.get("features") or []) if isinstance(f, str)}
        await conn.send("server_capabilities",
                        {"supports_protobuf": True, "supports_compression": conn.compression,
                         "server_version": SERVER_VERSION, "features": FEATURES, "can_host": True},
                        request_id)
        return

    if msg_type == "ping":
        recv = now_ms()
        drift_valid, drift_ms, mismatch = False, 0, False
        if room is not None and payload.get("has_state_hash"):
            mismatch = room_state_hash(
                room.current_track["id"] if room.current_track else None, room.queue) != payload["state_hash"]
        if (room is not None and payload.get("has_position") and room.current_track
                and payload.get("track_id") == room.current_track["id"]
                and payload.get("position_captured_at_server_time", 0) > 0):
            expected = room.effective_position(payload["position_captured_at_server_time"])
            drift_ms = expected - payload["position"]
            drift_valid = True
        await conn.send("pong",
                        {"client_time": payload["client_time"], "server_receive_time": recv,
                         "server_send_time": now_ms(), "sequence": payload["sequence"],
                         "drift_valid": drift_valid, "drift_ms": drift_ms,
                         "state_mismatch": mismatch}, request_id)
        return

    if msg_type == "list_public_rooms":
        # Boleh di luar maupun di dalam room. Hanya room public yang
        # tampil; room private tidak bocor sama sekali.
        public = [r for r in ROOMS.values() if r.visibility == "public"]
        public.sort(key=lambda r: (-len(r.members), r.code))
        await conn.send("public_rooms",
                        {"rooms": [public_room_summary(r)
                                   for r in public[:MAX_PUBLIC_ROOMS]]},
                        request_id)
        return

    if msg_type == "create_room":
        if room is not None:
            return await conn.error("already_in_room", "You are already in a room", request_id)
        if not valid_username(payload.get("username")):
            return await conn.error("invalid_username", "Invalid username", request_id)
        if len(ROOMS) >= MAX_ROOMS:
            return await conn.error("server_full", "Server is full", request_id)
        code = new_room_code()
        if code is None:
            return await conn.error("server_full", "Server is full", request_id)
        member = Member(uuid.uuid4().hex, payload["username"].strip(), secrets.token_urlsafe(32))
        member.conn = conn
        room = Room(code, member)
        ROOMS[code] = room
        TOKENS[member.token] = (code, member.user_id)
        conn.room, conn.user_id = room, member.user_id
        await conn.send("room_created", {"room_code": code, "user_id": member.user_id,
                                         "session_token": member.token}, request_id)
        return

    if msg_type == "join_room":
        if room is not None or conn.pending_room is not None:
            return await conn.error("already_in_room", "You are already in a room", request_id)
        if not valid_username(payload.get("username")):
            return await conn.error("invalid_username", "Invalid username", request_id)
        room = ROOMS.get((payload.get("room_code") or "").strip().upper())
        if room is None:
            return await conn.error("room_not_found", "Room not found", request_id)
        if len(room.members) + len(room.pending) >= MAX_MEMBERS:
            return await conn.error("room_full", "Room is full", request_id)
        if room.visibility == "public" or not room.require_approval:
            # Room global / tanpa acc: langsung masuk, tanpa join_request
            # ke host, walau host sedang putus.
            await admit_member(room, conn, uuid.uuid4().hex,
                               payload["username"].strip())
            return
        # Host sedang putus: permintaan tetap diantrekan (batas JOIN_TIMEOUT_S)
        # dan diteruskan begitu host kembali atau host sementara terpilih.
        pending_id = uuid.uuid4().hex
        conn.pending_room, conn.pending_user_id = room, pending_id

        async def expire():
            try:
                await asyncio.sleep(JOIN_TIMEOUT_S)
            except asyncio.CancelledError:
                return
            entry = room.pending.pop(pending_id, None)
            if entry is not None:
                entry[1].pending_room = entry[1].pending_user_id = None
                try:
                    await entry[1].send("join_rejected", {"reason": "Join request timed out"})
                except Exception:
                    pass

        room.pending[pending_id] = (payload["username"].strip(), conn, asyncio.create_task(expire()))
        await deliver_pending_joins(room)
        return

    if msg_type == "reconnect":
        entry = TOKENS.get(payload.get("session_token") or "")
        if entry is None:
            return await conn.error("session_not_found", "Session not found", request_id)
        room = ROOMS.get(entry[0])
        member = room.members.get(entry[1]) if room else None
        if member is None:
            return await conn.error("session_not_found", "Session not found", request_id)
        if member.conn is not None and member.conn is not conn:
            try:
                await member.conn.ws.close(code=4000)
            except Exception:
                pass
        if member.grace_task:
            member.grace_task.cancel()
            member.grace_task = None
        was_disconnected = member.conn is None
        member.conn = conn
        member.disconnected_at = None
        conn.room, conn.user_id = room, member.user_id
        reclaimed_host = False
        interim_host = room.members.get(room.host_id)
        if room.former_host_id == member.user_id and room.host_id != member.user_id:
            # Host lama kembali dengan identitas yang sama: ambil alih lagi
            # dari host sementara sebelum snapshot dikirim.
            room.host_id = member.user_id
            room.former_host_id = None
            reclaimed_host = True
        if member.user_id == room.host_id:
            room.host_disconnected_at = None
            if room.promote_task:
                room.promote_task.cancel()
                room.promote_task = None
        await conn.send("reconnected",
                        {"room_code": room.code, "user_id": member.user_id, "state": room.state(),
                         "is_host": member.user_id == room.host_id}, request_id)
        if was_disconnected:
            await broadcast(room, "user_reconnected",
                            {"user_id": member.user_id, "username": member.username,
                             "is_co_host": member.is_co_host
                             and member.user_id != room.host_id,
                             "joined_at_ms": member.joined_at_ms},
                            exclude_user_id=member.user_id)
        if reclaimed_host:
            await broadcast(room, "host_changed",
                            {"new_host_id": member.user_id, "new_host_name": member.username},
                            exclude_user_id=member.user_id)
            if interim_host is not None and interim_host.is_co_host:
                # Host sementara yang tadinya co-host kembali tampil
                # sebagai co-host sesudah host asal mengambil alih.
                await broadcast_co_host_changed(room, interim_host)
        # Pulihkan chat terakhir + status mic anggota lain, hanya ke yang
        # menyambung ulang. Klien membuang duplikat berdasarkan message_id.
        if "room_chat" in conn.features:
            for chat in list(room.chat_history):
                try:
                    await conn.send("chat_message", chat)
                except Exception:
                    break
        if "voice_signaling" in conn.features:
            for other in list(room.members.values()):
                if other.user_id != member.user_id and other.conn is not None:
                    try:
                        await conn.send("voice_state",
                                        {"user_id": other.user_id,
                                         "mic_enabled": other.mic_enabled})
                    except Exception:
                        break
        if is_privileged(room, member.user_id):
            # Host/co-host yang baru kembali menerima antrean permintaan
            # gabung dan usulan yang menunggu selama ia putus.
            await deliver_pending_joins(room, only_user_id=member.user_id)
            await deliver_pending_suggestions(room, only_user_id=member.user_id)
        if member.user_id != room.host_id and room.host_disconnected_at is not None and \
                time.monotonic() - room.host_disconnected_at >= HOST_PROMOTE_DELAY_S:
            # Host sudah lama putus dan baru ada anggota tersambung lagi.
            await promote_interim_host(room)
        return

    # pesan berikut wajib sudah di dalam room
    if room is None or user_id not in room.members:
        return await conn.error("not_in_room", "You are not in a room", request_id)
    is_host = user_id == room.host_id
    privileged = is_privileged(room, user_id)  # host atau co-host

    if msg_type == "leave_room":
        if room.former_host_id == user_id:
            room.former_host_id = None
        conn.room = conn.user_id = None
        member = room.members.get(user_id)
        if member is not None:
            member.conn = None
        await remove_member(room, user_id)
        return

    if msg_type == "set_room_privacy":
        if not is_host:
            return await conn.error("not_host", "Only the host can do that", request_id)
        visibility = (payload.get("visibility") or "").strip()
        room_name = (payload.get("room_name") or "").strip() or None
        if visibility not in ("public", "private") or \
                (room_name is not None and len(room_name) > MAX_ROOM_NAME):
            return await conn.error("invalid_payload", "Invalid room privacy", request_id)
        room.visibility = visibility
        room.require_approval = bool(payload.get("require_approval"))
        room.room_name = room_name
        await broadcast_room_privacy(room)
        return

    if msg_type == "set_co_host":
        if not is_host:
            return await conn.error("not_host", "Only the host can do that", request_id)
        target = room.members.get(payload.get("user_id") or "")
        if target is None:
            return await conn.error("user_not_found", "User not found in room", request_id)
        if target.user_id == room.host_id:
            return await conn.error("invalid_payload", "The host cannot be a co-host",
                                    request_id)
        target.is_co_host = bool(payload.get("is_co_host"))
        await broadcast_co_host_changed(room, target)
        if target.is_co_host:
            # Co-host baru langsung menerima permintaan gabung dan usulan
            # yang sedang menunggu persetujuan.
            await deliver_pending_joins(room, only_user_id=target.user_id)
            await deliver_pending_suggestions(room, only_user_id=target.user_id)
        await conn.send("ack", None, request_id)
        return

    if msg_type in ("approve_join", "reject_join"):
        if not privileged:
            return await conn.error("not_host",
                                    "Only the host or a co-host can do that", request_id)
        entry = room.pending.pop(payload.get("user_id") or "", None)
        if entry is None:
            return await conn.error("user_not_found", "User not found in room", request_id)
        username, guest_conn, task = entry
        task.cancel()
        guest_conn.pending_room = guest_conn.pending_user_id = None
        if msg_type == "reject_join":
            await guest_conn.send("join_rejected", {"reason": payload.get("reason") or "Rejected by host"})
            return
        await admit_member(room, guest_conn, payload["user_id"], username)
        return

    if msg_type == "playback_action":
        if not privileged:
            return await conn.error("not_host",
                                    "Only the host or a co-host can control playback",
                                    request_id)
        p = payload
        if p["position"] < 0 or not (0.0 <= p.get("volume", 1.0) <= 1.0):
            return await conn.error("invalid_payload", "Invalid playback payload", request_id)
        queue = p.get("queue") or []
        if len(queue) > MAX_QUEUE or queue_wire_size(queue) > MAX_QUEUE_BYTES:
            return await conn.error("queue_too_large", "Queue is too large", request_id)
        if (p.get("track_info") and not valid_track(p["track_info"])) or \
                any(not valid_track(t) for t in queue):
            return await conn.error("invalid_payload", "Invalid track info", request_id)
        async with room.lock:
            out = apply_playback(room, p, user_id)
        await broadcast(room, "sync_playback", out)  # termasuk host: echo antrean kanonis
        if p["action"] == "change_track" and room.current_track:
            if room.buffer_task:
                room.buffer_task.cancel()
            room.buffer_task = asyncio.create_task(
                buffer_timeout(room, room.current_track["id"], room.revision))
            await maybe_buffer_complete(room)
        return

    if msg_type == "buffer_ready":
        room.buffer_ready[user_id] = (payload["track_id"], payload["track_revision"])
        await maybe_buffer_complete(room)
        return

    if msg_type == "request_sync":
        await conn.send("sync_state",
                        {"current_track": room.current_track, "is_playing": room.is_playing,
                         "position": room.position, "last_update": room.last_update,
                         "queue": list(room.queue), "volume": room.volume,
                         "revision": room.revision, "queue_title": room.queue_title}, request_id)
        return

    if msg_type == "kick_user":
        if not privileged:
            return await conn.error("not_host",
                                    "Only the host or a co-host can do that", request_id)
        target = room.members.get(payload.get("user_id") or "")
        if target is None or target.user_id == user_id:
            return await conn.error("user_not_found", "User not found in room", request_id)
        if not is_host and (target.user_id == room.host_id or target.is_co_host):
            # Co-host hanya boleh mengeluarkan anggota biasa; mengeluarkan
            # host/co-host lain khusus host.
            return await conn.error(
                "forbidden",
                "Co-hosts cannot kick the host or another co-host", request_id)
        if target.conn is not None:
            await target.conn.send("kicked", {"reason": payload.get("reason") or "Kicked by host"})
            target.conn.room = target.conn.user_id = None
            target.conn = None
        await remove_member(room, target.user_id)
        return

    if msg_type == "transfer_host":
        if not is_host:
            return await conn.error("not_host", "Only the host can do that", request_id)
        target = room.members.get(payload.get("new_host_id") or "")
        if target is None:
            return await conn.error("user_not_found", "User not found in room", request_id)
        room.host_id = target.user_id
        room.former_host_id = None
        if target.conn is not None:
            room.host_disconnected_at = None
            if room.promote_task:
                room.promote_task.cancel()
                room.promote_task = None
        else:
            room.host_disconnected_at = target.disconnected_at or time.monotonic()
            schedule_host_promotion(room)
        await broadcast(room, "host_changed",
                        {"new_host_id": target.user_id, "new_host_name": target.username})
        await deliver_pending_joins(room, only_user_id=target.user_id)
        await deliver_pending_suggestions(room, only_user_id=target.user_id)
        return

    if msg_type == "chat_message":
        text = (payload.get("text") or "").strip()
        if not text or len(text) > 1000:
            return await conn.error("invalid_payload", "Chat message must be 1-1000 characters", request_id)
        member = room.members[user_id]
        message_id = payload.get("message_id") or uuid.uuid4().hex
        if any(c["message_id"] == message_id and c["from_user_id"] == user_id
               for c in room.chat_history):
            return  # kiriman ulang sesudah reconnect; sudah tersimpan dan tersebar
        # Mentions hanya username anggota room (unik, maks 10); penanda
        # system dari klien dipaksa mati supaya tidak bisa memalsukan
        # pesan joined/left buatan relay.
        member_names = {m.username for m in room.members.values()}
        mentions = []
        for name in payload.get("mentions") or []:
            if isinstance(name, str) and name in member_names \
                    and name not in mentions and len(mentions) < MAX_MENTIONS:
                mentions.append(name)
        chat = {"message_id": message_id,
                "from_user_id": user_id, "from_username": member.username,
                "text": text, "sent_at_ms": now_ms(), "mentions": mentions,
                "system": False, "system_kind": None}
        room.chat_history.append(chat)
        await broadcast(room, "chat_message", chat, only_feature="room_chat")
        return

    if msg_type in ("voice_offer", "voice_answer", "voice_ice"):
        target_id = payload.get("target_user_id") or ""
        data = payload.get("data") or ""
        if not target_id.strip() or not data.strip() or len(data.encode()) > MAX_VOICE_SIGNAL_BYTES:
            return await conn.error("invalid_payload", "Invalid voice signal", request_id)
        target = room.members.get(target_id)
        # target hilang/putus/tidak dukung voice: buang diam-diam (balapan ICE
        # saat peer keluar tidak boleh memunculkan error di klien pengirim)
        if target is None or target.user_id == user_id or target.conn is None:
            return
        if "voice_signaling" not in target.conn.features:
            return
        try:
            await target.conn.send(msg_type, {"from_user_id": user_id,
                                              "target_user_id": target_id, "data": data})
        except Exception:
            pass
        return

    if msg_type == "voice_state":
        room.members[user_id].mic_enabled = bool(payload.get("mic_enabled"))
        await broadcast(room, "voice_state",
                        {"user_id": user_id, "mic_enabled": room.members[user_id].mic_enabled},
                        exclude_user_id=user_id, only_feature="voice_signaling")
        return

    if msg_type == "room_reaction":
        kind = payload.get("kind") or ""
        reaction_id = payload.get("reaction_id") or uuid.uuid4().hex
        if kind not in REACTION_KINDS or len(reaction_id) > 128:
            return await conn.error("invalid_payload", "Invalid room reaction", request_id)
        member = room.members[user_id]
        await broadcast(room, "room_reaction",
                        {"reaction_id": reaction_id, "from_user_id": user_id,
                         "from_username": member.username, "kind": kind,
                         "sent_at_ms": now_ms()},
                        only_feature="room_reactions")
        return

    if msg_type == "suggest_track":
        track = payload.get("track_info")
        if not valid_track(track):
            return await conn.error("invalid_payload", "Invalid track info", request_id)
        # Usulan lagu yang sama yang masih menunggu: kembalikan ID yang
        # sudah ada, bukan error, supaya kiriman ulang sesudah reconnect
        # tidak menghalangi partner mengusulkan lagi.
        for existing_id, (_uid, existing_track) in room.suggestions.items():
            if existing_track["id"] == track["id"]:
                await conn.send("suggestion_submitted",
                                {"suggestion_id": existing_id, "track_info": existing_track},
                                request_id)
                return
        suggestion_id = uuid.uuid4().hex
        track = dict(track, suggested_by=room.members[user_id].username)
        room.suggestions[suggestion_id] = (user_id, track)
        await conn.send("suggestion_submitted",
                        {"suggestion_id": suggestion_id, "track_info": track}, request_id)
        if privileged:
            # Host/co-host mengusulkan lagunya sendiri: langsung masuk
            # antrean bareng, tidak menggantung menunggu persetujuan
            # diri sendiri (mereka memang berhak menyetujui usulan).
            await approve_suggestion(room, suggestion_id, user_id)
        else:
            # Host/co-host putus: usulan tetap disimpan dan diteruskan
            # saat mereka kembali (deliver_pending_suggestions).
            await deliver_pending_suggestions(room)
        return

    if msg_type in ("approve_suggestion", "reject_suggestion"):
        if not privileged:
            return await conn.error("not_host",
                                    "Only the host or a co-host can do that", request_id)
        suggestion_id = payload.get("suggestion_id") or ""
        if msg_type == "approve_suggestion":
            if not await approve_suggestion(room, suggestion_id, user_id):
                return await conn.error("suggestion_not_found", "Suggestion not found", request_id)
        else:
            entry = room.suggestions.pop(suggestion_id, None)
            if entry is None:
                return await conn.error("suggestion_not_found", "Suggestion not found", request_id)
            await broadcast(room, "suggestion_rejected",
                            {"suggestion_id": suggestion_id,
                             "reason": payload.get("reason")})
        await conn.send("ack", None, request_id)
        return

    await conn.error("unsupported", f"Unsupported message: {msg_type}", request_id)


async def on_disconnect(conn: Conn):
    if conn.pending_room is not None:
        entry = conn.pending_room.pending.pop(conn.pending_user_id, None)
        if entry is not None:
            entry[2].cancel()
        conn.pending_room = conn.pending_user_id = None
    room, user_id = conn.room, conn.user_id
    conn.room = conn.user_id = None
    if room is None:
        return
    member = room.members.get(user_id)
    if member is None or member.conn is not conn:
        return
    member.conn = None
    member.disconnected_at = time.monotonic()
    await broadcast(room, "user_disconnected",
                    {"user_id": user_id, "username": member.username}, exclude_user_id=user_id)
    if member.mic_enabled:
        # Suaranya tidak sampai ke siapa pun selama putus; jangan tampilkan
        # mic menyala. Klien melaporkan ulang status aslinya saat reconnect.
        member.mic_enabled = False
        await broadcast(room, "voice_state",
                        {"user_id": user_id, "mic_enabled": False},
                        exclude_user_id=user_id, only_feature="voice_signaling")
    if room.host_id == user_id:
        room.host_disconnected_at = member.disconnected_at
        schedule_host_promotion(room)
    member.grace_task = asyncio.create_task(grace_expire(room, user_id))
    await maybe_buffer_complete(room)


@router.websocket("/audici/relay")
async def audici_relay(ws: WebSocket):
    await ws.accept()
    conn = Conn(ws)
    try:
        while True:
            data = await ws.receive_bytes()
            if not conn.rate_ok():
                await conn.error("rate_limited", "Too many messages")
                await ws.close(code=4029)
                break
            try:
                msg_type, payload_bytes, request_id = decode_envelope(data)
                payload = decode_payload(msg_type, payload_bytes)
            except Exception:
                await conn.error("invalid_message", "Invalid message")
                continue
            try:
                await handle(conn, msg_type, payload, request_id)
            except WebSocketDisconnect:
                raise
            except Exception:
                try:
                    await conn.error("server_error", "Server error", request_id)
                except Exception:
                    break
    except WebSocketDisconnect:
        pass
    finally:
        await on_disconnect(conn)


@router.get("/audici/relay-status")
async def audici_relay_status():
    return {"ok": True, "version": SERVER_VERSION, "rooms": len(ROOMS),
            "members": sum(len(r.members) for r in ROOMS.values()),
            "features": FEATURES}


if __name__ == "__main__":  # uji lokal: python audici_relay.py
    import uvicorn
    from fastapi import FastAPI
    app = FastAPI()
    app.include_router(router)
    uvicorn.run(app, host="127.0.0.1", port=int(os.getenv("AUDICI_RELAY_PORT", "8791")))
