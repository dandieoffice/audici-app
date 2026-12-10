# Relay Sinkron Audici (Go)

## Peran

Relay hanya mengurus sinkron AuDuo: membuat room, meneruskan pesan protobuf antaranggota room, dan menyediakan jam server untuk cap waktu berlaku. Relay **tidak** menyentuh audio, akun, atau file apa pun.

## Kenapa bikin sendiri

- Server bawaan Metrolist (`wss://metroserverx.meowery.eu/ws`) adalah server pribadi maintainer; fork tidak bisa bergantung padanya (bisa mati/diblokir sepihak, dan membebaninya dengan userbase sendiri tidak etis).
- Klien Metrolist sudah mendukung alamat server custom dan protokolnya terbuka di repo (`listenTogetherProto`, `metroproto`), jadi server kompatibel bisa ditulis sendiri.
- Bukti beban enteng: server pribadi itu menanggung sesi dengar bersama seluruh pengguna publik Metrolist (16 ribu star). Pesan yang lewat hanya kode room, ID lagu, posisi detik - puluhan sampai ratusan byte.

## Pilihan teknis

- Bahasa: **Go** (satu binary, memori kecil, kuat untuk WebSocket massal).
- Tempat: **Koyeb**, satu repo dengan backend mysika (pola sama seperti jembatan BBM `routers/bbm_bridge.py` yang sudah live di Koyeb), bukan di VPS.
- Protokol: protobuf AuDuo persis skema upstream; model bersama dan codec klien tidak diganti (aturan repo: skema, generasi JVM, model shared, dan kedua codec harus tetap sinkron).
- Negosiasi kemampuan: klien membaca `ServerCapabilities` dari server; implementasi relay wajib menjawab sesuai skema.

## Keamanan (dirancang untuk publik sejak awal)

- Rate limit per koneksi dan per IP untuk pembuatan room dan pengiriman pesan.
- Kode room acak susah ditebak, masa berlaku terbatas, room terhapus otomatis sesudah kosong.
- Batas ukuran pesan dan batas anggota per room.
- Tidak ada data pribadi: tanpa akun, tanpa log isi pesan, tanpa penyimpanan permanen (state di memori).
- Audio dan kredensial tidak pernah melewati relay, jadi permukaan serangan kecil.

## Skala

- Fanout per room kecil (2-8 orang), bukan broadcast global; beban tumbuh linear dan ringan.
- Klien mendukung daftar banyak server; bila satu instance tidak cukup, tambah instance tanpa mengubah aplikasi.

## Status

Belum dibangun. Dibangun sesudah rebrand + build pertama lolos (lihat 04-ROADMAP.md). Selama relay belum live, build uji boleh memakai server bawaan Metrolist untuk mengetes AuDuo apa adanya.

## Chat teks room (AuDuo)

- Pesan baru `chat_message` (fitur `room_chat`): `ChatMessagePayload` di
  `metroproto/listentogether.proto`, model `ChatMessagePayload` di
  `shared/.../listentogether/network/Protocol.kt`, kedua codec
  (`PortableMessageCodec`, JVM `MessageCodec`), dan relay Python
  (`relay/audici_relay.py`, salinan deploy di `relay/DEPLOY.md`).
- Field: 1 `message_id`, 2 `from_user_id`, 3 `from_username`, 4 `text`,
  5 `sent_at_ms`. Klien kirim hanya `text` (plus `message_id` buat
  dedup); relay mengisi pengirim + jam server lalu broadcast ke anggota
  yang mengiklankan `room_chat`, termasuk pengirim. Teks max 1000 karakter.
- Riwayat tidak disimpan; anggota baru tidak menerima pesan lama.
- Backward compatible: relay tidak pernah mengirim chat ke koneksi tanpa
  fitur `room_chat`, dan klien yang kirim chat ke relay lama hanya
  mendapat error yang diabaikan diam-diam (room tetap jalan).
- Catatan build: `ChatMessagePayload` di `.proto` hidup di submodule
  upstream `metroproto`; codec JVM memakai class hasil generate dari
  proto itu, jadi proto harus mendarat dulu di upstream (lalu pointer
  submodule diperbarui) sebelum build JVM/CI bisa mengompile codec chat.
  Codec Portable (iOS) dan relay tidak tergantung generate itu.
## Voice signaling (AuDuo)

Klien mengiklankan fitur `voice_signaling` di `ClientCapabilities`. Relay hanya
meneruskan pesan voice ke koneksi yang mengiklankan fitur itu; klien lama yang
tidak mengenal pesan voice mengabaikannya (envelope tak dikenal ditolak di
`handleBinary` tanpa memutus koneksi).

- `voice_offer`, `voice_answer`, `voice_ice` - pesan tertarget: relay
  meneruskan hanya ke `target_user_id`, sambil mengisi `from_user_id` dengan
  ID user pengirim di room. Isi `data` buram bagi relay: teks SDP untuk offer
  dan answer, satu kandidat ICE sebagai JSON untuk ice. Batas 32 KB per pesan.
- `voice_state` - mic menyala atau mati: relay menyebar ke seluruh anggota
  room kecuali pengirim, supaya avatar peer menampilkan indikator mic.

Audio suara TIDAK lewat relay: sesudah signaling, kedua klien bicara langsung
P2P lewat WebRTC. Relay tidak pernah menerima atau menyimpan audio.

### Tambahan skema upstream (metroproto)

Skema `listentogether.proto` upstream belum punya pesan voice. Sampai skema
itu ditambah, codec JVM mengodekannya manual di wire format yang sama
(`MessageCodec`), dan codec portable sudah punya cabangnya. Tambahan yang
dibutuhkan di `metroproto/listentogether.proto` (nomor field jangan diubah,
supaya wire format tetap cocok):

```proto
message VoiceSignalPayload {
  string from_user_id = 1;
  string target_user_id = 2;
  string data = 3;
}

message VoiceStatePayload {
  string user_id = 1;
  bool mic_enabled = 2;
}
```

Sesudah skema di atas masuk upstream, ganti cabang manual di codec JVM dengan
tipe hasil generate `Listentogether.VoiceSignalPayload` dan
`Listentogether.VoiceStatePayload`, dan hapus komentar penanda di `MessageCodec`.

## Dua relay: utama (VPS) + cadangan (Koyeb)

Relay AuDuo yang sama (`relay/audici_relay.py`, `audici-relay/1.3`) jalan di
dua tempat, nempel backend mysika di kedua instance:

- **Utama**: `wss://api.mysika.my.id/audici/relay` di VPS
  (service `mysikea`), status `https://api.mysika.my.id/audici/relay-status`.
- **Cadangan**: `wss://mysika.my.id/audici/relay` di Koyeb, status
  `https://mysika.my.id/audici/relay-status`. Sumbernya repo backend
  `dandienter/mysikea`: berkas `backend/routers/audici_relay.py` didaftarkan
  di daftar `ROUTER_MODULES` pada `backend/main.py`. Push ke `main` repo itu
  otomatis deploy ke Koyeb (terbukti 11 Des 2026: relay-status berubah dari
  halaman SPA menjadi `audici-relay/1.3` sekitar 2 menit sesudah push) dan
  juga memicu workflow deploy VPS yang me-restart backend mysika di VPS.

State kedua relay terpisah total (memori masing-masing): room yang dibuat di
relay utama tidak ada di cadangan, begitu juga sebaliknya. Tidak ada sinkron
antar-relay.

### Fallback otomatis di klien

Hanya untuk server bawaan Audici; server custom pilihan user tidak pernah
dialihkan. Sekali pindah per episode, tidak bolak-balik:

- Buat/gabung room baru: relay utama gagal dihubungi sekali, klien langsung
  mencoba relay cadangan dan menampilkan pemberitahuan. Catatan jujur: gabung
  room yang host-nya masih di relay utama akan gagal di cadangan
  (`room_not_found`) karena room itu memang tidak ada di sana; fallback
  gabung hanya menolong bila host juga sudah pindah ke cadangan.
- Sudah di dalam room lalu putus: klien mencoba relay asal room sampai 5 kali
  sambung ulang. Sesudah itu host membuat room BARU di relay cadangan (kode
  room baru, wajib dibagikan ulang ke tamu) dan tamu mencoba gabung kode yang
  sama di cadangan. Sesi/token lama dibuang karena tidak dikenal relay
  cadangan. Pemberitahuan UI menjelaskan perpindahan ini.
- Permintaan room baru, keluar room, atau ganti server manual mereset
  fallback: percobaan berikutnya mulai dari relay utama lagi.
- Sesi yang tersimpan dari room di relay cadangan menyambung ulang ke
  cadangan (tempat room berada), tanpa mengubah pilihan server user.
### Mesin suara Android dan desktop (WebRTC)

Sejak 14.1.3 klien Android punya mesin suara beneran
(`shared/src/androidMain/.../AuDuoVoiceEngine.android.kt`, pustaka
`io.getstream:stream-webrtc-android`), dan desktop (Windows, macOS, Linux)
punya mesin yang sama lewat `dev.onvoid.webrtc:webrtc-java` 1.0.2
(Apache-2.0; `shared/src/desktopMain/.../AuDuoVoiceEngine.desktop.kt`).
Keduanya memakai signaling, perfect negotiation, dan aturan pasangan yang
persis sama, jadi PC bisa ngobrol dengan HP Android di room yang sama.
iOS belum punya runtime WebRTC, tombol mic di sana menjawab "tidak
tersedia". Suara hanya antara
dua anggota pertama room (host + tamu pertama); anggota berikutnya tidak
dapat koneksi suara. Mic mati secara bawaan, hanya menyala dari tombol mic
sesudah izin `RECORD_AUDIO` diberikan; menerima suara partner tidak butuh
mic sendiri menyala (offer dijawab receive-only). Mute mematikan track
sekaligus perekamnya, keluar room membuang peer connection dan perangkat
audio.

Musik tetap jalan selama ngobrol/karaoke: mesin suara tidak mengambil
audio focus dan tidak mengubah mode audio ke `MODE_IN_COMMUNICATION`
(keduanya bikin pemutar musik duck/pause dan suara pindah ke earpiece).
Suara partner diputar dengan atribut `USAGE_MEDIA` supaya bercampur dengan
musik di output yang sama. Di desktop suara partner diputar lewat
perangkat output bawaan dalam mode bersama (shared mode), bercampur dengan
musik; mic memakai echo cancellation, noise suppression, dan auto gain
control perangkat lunak WebRTC. Library native webrtc-java ikut di dalam
JAR classifier platform di classpath, jadi ia terbawa installer EXE
tunggal Windows dan diekstrak saat pertama dipakai; ukurannya menambah
sekitar 10 MB ke installer. PC tanpa mikrofon, atau yang akses
mikrofonnya ditolak pengaturan privasi Windows, mendapat pesan jelas dan
musik tetap jalan. Konsekuensinya, echo cancellation WebRTC hanya
tahu suara partner sebagai referensi, bukan musiknya, jadi di loudspeaker
partner bisa dengar bocoran lagu dari mic. Headset menghilangkan itu.

### STUN dan TURN

Bawaan klien hanya STUN publik (`stun.l.google.com:19302` dan
`stun.cloudflare.com:3478`). Itu cukup bila minimal satu HP berada di
belakang NAT yang bisa dipetakan (umumnya WiFi rumahan). Dua HP yang
sama-sama di belakang CGNAT operator seluler atau NAT simetris tidak bisa
saling menjangkau langsung: ICE gagal dan suara tidak pernah tersambung,
walau signaling lewat relay lancar. Untuk kasus itu TURN wajib ada.

Slot TURN sudah disiapkan kosong di kedua mesin
(`AuDuoVoiceEngine.android.kt` dan `AuDuoVoiceEngine.desktop.kt`,
`TURN_SERVERS`, tanpa kredensial apa pun karena repo ini publik). Cara
mengisinya nanti, urut dari yang paling aman:

1. Kredensial efemeral dari relay (disarankan): relay mengeluarkan
   username/password TURN berumur pendek per room (pola coturn
   `use-auth-secret`, HMAC-SHA1), klien memintanya saat masuk room.
   Butuh pesan protokol baru + server TURN (coturn di VPS cukup, beban
   suara Opus kecil, sekitar 30-50 kbps per arah).
2. Layanan TURN terkelola (mis. Cloudflare TURN) dengan kredensial
   efemeral yang sama polanya.
3. Kredensial statis yang ditulis ke `TURN_SERVERS` hanya untuk build
   pribadi, jangan pernah di-commit ke repo publik: siapa pun bisa
   memakai relay itu atas biaya pemiliknya.

## Antrean bareng + reaksi melayang (audici-relay/1.4)

- Antrean bareng: `suggest_track` partner distempel `suggested_by` nama
  pengusul oleh relay dan nama itu ikut di antrean kanonis room, jadi
  kedua sisi melihat siapa yang menambahkan tiap lagu. Saat host
  menerbitkan ulang antrean lokalnya tanpa nama penambah, relay
  mempertahankan `suggested_by` lama per lagu (klien baru juga mengingat
  atribusi ini sendiri). Usulan yang sama yang masih menunggu
  mengembalikan ID usulan yang sudah ada, bukan error. Usulan dari host
  sendiri langsung masuk antrean. Usulan saat host putus disimpan dan
  diteruskan begitu host kembali, host sementara terpilih, atau host
  berpindah. Di room berdua klien host menyetujui usulan partner
  otomatis; room lebih ramai mengikuti pengaturan host.
- Reaksi melayang: pesan baru `room_reaction` (fitur `room_reactions`).
  Field: 1 `reaction_id`, 2 `from_user_id`, 3 `from_username`, 4 `kind`,
  5 `sent_at_ms`. Klien kirim hanya `kind` (`heart`, `star`, `music`,
  `headphones` - ikon vektor, tanpa emoji) plus `reaction_id`; relay
  mengisi pengirim + jam server lalu broadcast hanya ke anggota yang
  mengiklankan `room_reactions`, termasuk pengirim sebagai konfirmasi.
  Klien lama tidak pernah dikirimi reaksi; reaksi ke relay lama hanya
  mendapat error yang diabaikan klien (room tetap jalan). Sama seperti
  chat dan voice, skema `.proto` upstream belum punya pesan ini, jadi
  kedua codec mengodekannya manual di wire format yang sama.
