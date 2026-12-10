# Deploy relay AuDuo (audici_relay.py) ke VPS Tokyo

File ini (`audici_relay.py`) adalah salinan lengkap router relay yang sudah
ditambah chat teks room. File yang sama yang sedang live di VPS adalah
`/var/www/mysikea/backend/routers/audici_relay.py` (diambil 2026-12-10, 944
baris, `SERVER_VERSION` 1.0). Versi di sini: `SERVER_VERSION` 1.1 (chat).

## Yang berubah vs versi live di VPS

- Tipe pesan baru `chat_message` (fitur `room_chat`): skema protobuf
  `message_id` 1, `from_user_id` 2, `from_username` 3, `text` 4,
  `sent_at_ms` 5. Sama persis dengan `ChatMessagePayload` di
  `metroproto/listentogether.proto` dan `ChatMessagePayload` di
  `shared/src/commonMain/.../listentogether/network/Protocol.kt`.
- Relay memvalidasi teks (1-1000 karakter, di-trim), memberi stempel
  `from_user_id`, `from_username`, dan `sent_at_ms` (jam server), lalu
  broadcast ke semua anggota room yang mengiklankan fitur `room_chat`,
  termasuk pengirim. Riwayat chat tidak disimpan.
- `Conn.features` diisi dari `client_capabilities`; broadcast chat memakai
  filter `only_feature="room_chat"` supaya klien lama yang tidak kenal tipe
  ini tidak pernah menerima envelope yang tidak bisa mereka decode.
- `/audici/relay-status` sekarang juga mengembalikan `features`.
- Tidak ada perubahan format pesan lama, tidak ada migrasi, tidak ada
  dependensi baru.

## Cara deploy (BELUM dijalankan, butuh persetujuan user)

Backend mysika jalan sebagai service `mysikea.service` (uvicorn `main:app`,
port 8000, venv `/var/www/mysikea/backend/venv`). Satu-satunya cara
mengaktifkan relay baru adalah restart service itu, jadi deploy ini
memutus semua koneksi WebSocket yang sedang jalan sesaat (room AuDuo yang
aktif harus dibuat ulang oleh host).

```sh
# dari sandbox, pola SSH yang sama seperti biasa (askpass dari ~/.ssh/tokyo_pass)
scp -o StrictHostKeyChecking=accept-new \
  -o UserKnownHostsFile=/home/hatch/.ssh/known_hosts \
  relay/audici_relay.py ubuntu@43.130.228.96:/var/www/mysikea/backend/routers/audici_relay.py

ssh ubuntu@43.130.228.96 "cp /var/www/mysikea/backend/routers/audici_relay.py \
  /tmp/audici_relay.py.bak-YYYYMMDD && \
  python3 -m py_compile /var/www/mysikea/backend/routers/audici_relay.py && \
  sudo systemctl restart mysikea.service"

# verifikasi (tunggu beberapa detik sampai service up)
curl -s https://api.mysika.my.id/audici/relay-status
# harus jawab {"ok": true, "version": "audici-relay/1.1", ..., "features": [..., "room_chat"]}
```

Catatan: backup dulu file lama di VPS sebelum menimpa (perintah di atas
menyimpan `/tmp/audici_relay.py.bak-YYYYMMDD`). Jangan restart service di
jam ramai tanpa kabari user.

## Uji lokal sebelum deploy

Lihat `relay/test_relay_chat.py` (dibuat saat implementasi; tidak ikut
deploy, hanya harness). Menjalankan relay standalone di port lokal lalu
dua klien WebSocket (host + guest, keduanya mengiklankan `room_chat`)
membuat room, join, kirim chat, dan memastikan pesan diteruskan lengkap
dengan nama pengirim, pesan lama (playback/ping) tetap jalan, dan klien
tanpa fitur `room_chat` tidak menerima pesan chat.
