# Deploy relay AuDuo (audici_relay.py) ke VPS

Relay live nempel backend mysika di VPS:
`/var/www/mysikea/backend/routers/audici_relay.py`, service `mysikea.service`
(uvicorn `main:app`, port 8000). Endpoint publik:
`wss://api.mysika.my.id/audici/relay`, status
`https://api.mysika.my.id/audici/relay-status`.

Versi file ini: `SERVER_VERSION` `audici-relay/1.2`
(1.1 = chat teks room `room_chat`, 1.2 = voice signaling `voice_signaling`).
Kode room 8 karakter, sesuai `ROOM_CODE_LENGTH` di UI klien.

## Isi relay

- Semua pesan lama Listen Together (room, playback, sync, saran lagu, ping).
- `chat_message` (fitur `room_chat`): teks 1-1000 karakter, relay menstempel
  `from_user_id`/`from_username`/`sent_at_ms`, broadcast ke anggota yang
  mengiklankan `room_chat` termasuk pengirim. Riwayat tidak disimpan.
- `voice_offer`/`voice_answer`/`voice_ice` (fitur `voice_signaling`):
  diteruskan hanya ke `target_user_id` di room yang sama, `from_user_id`
  distempel pengirim, `data` buram (SDP / kandidat ICE JSON) maks 32 KB.
  Target hilang/putus/tidak mendukung voice: dibuang diam-diam.
- `voice_state`: disebar ke anggota lain (bukan pengirim) yang mendukung
  `voice_signaling`, `user_id` distempel pengirim.
- Klien lama tanpa fitur terkait tidak pernah dikirimi chat/voice.
- Audio tidak lewat relay; suara P2P WebRTC sesudah signaling.
- `/audici/relay-status` mengembalikan `ok`, `version`, `rooms`, `members`,
  `features`.

## Cara deploy

Restart `mysikea.service` memutus koneksi WebSocket yang sedang jalan sesaat
(room AuDuo aktif harus dibuat ulang host). Backup dulu file live dengan nama
bertanggal, jangan ganggu endpoint mysika lain.

```sh
# IP tailnet VPS: /opt/hatch/bin/tailscale status (device vm-0-5-ubuntu-1)
SSH="ssh -i /home/hatch/.ssh/id_ed25519 -o IdentitiesOnly=yes \
  -o ProxyCommand=\"$HOME/workspace/tools/venv/bin/python $HOME/workspace/ts_connect.py %h %p\""
$SSH ubuntu@<ip-tailnet> 'sudo cp /var/www/mysikea/backend/routers/audici_relay.py \
  /var/www/mysikea/backend/routers/audici_relay.py.bak-$(date +%Y%m%d-%H%M%S)'
scp -i /home/hatch/.ssh/id_ed25519 -o IdentitiesOnly=yes \
  -o ProxyCommand="$HOME/workspace/tools/venv/bin/python $HOME/workspace/ts_connect.py %h %p" \
  relay/audici_relay.py ubuntu@<ip-tailnet>:/tmp/audici_relay.py.new
$SSH ubuntu@<ip-tailnet> 'python3 -m py_compile /tmp/audici_relay.py.new && \
  sudo cp /tmp/audici_relay.py.new /var/www/mysikea/backend/routers/audici_relay.py && \
  sudo systemctl restart mysikea.service'
curl -s https://api.mysika.my.id/audici/relay-status
# harus: {"ok":true,"version":"audici-relay/1.2",...,"features":[...,"room_chat","voice_signaling"]}
```

Rollback: salin kembali berkas `.bak-*` ke `audici_relay.py`, restart
`mysikea.service`, verifikasi relay-status.

## Uji

`relay/test_relay_chat.py` (tidak ikut deploy): dua klien WebSocket simulasi
(host + guest) membuat room 8 karakter, join, chat dua arah, keempat tipe
voice signaling sampai ke peer dan tidak balik ke pengirim, batas 32 KB,
klien lama tanpa fitur tidak menerima chat/voice, ping/pong tetap jalan.

```sh
# lokal (harness menyalakan relay sendiri)
~/workspace/tools/venv/bin/python relay/test_relay_chat.py --serve
# live sesudah deploy
AUDICI_RELAY_WS_URL=wss://api.mysika.my.id/audici/relay \
AUDICI_RELAY_STATUS_URL=https://api.mysika.my.id/audici/relay-status \
  ~/workspace/tools/venv/bin/python relay/test_relay_chat.py
```
