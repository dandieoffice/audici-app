# Relay Sinkron Audici (Go)

## Peran

Relay hanya mengurus sinkron Listen Together: membuat room, meneruskan pesan protobuf antaranggota room, dan menyediakan jam server untuk cap waktu berlaku. Relay **tidak** menyentuh audio, akun, atau file apa pun.

## Kenapa bikin sendiri

- Server bawaan Metrolist (`wss://metroserverx.meowery.eu/ws`) adalah server pribadi maintainer; fork tidak bisa bergantung padanya (bisa mati/diblokir sepihak, dan membebaninya dengan userbase sendiri tidak etis).
- Klien Metrolist sudah mendukung alamat server custom dan protokolnya terbuka di repo (`listenTogetherProto`, `metroproto`), jadi server kompatibel bisa ditulis sendiri.
- Bukti beban enteng: server pribadi itu menanggung Listen Together seluruh pengguna publik Metrolist (16 ribu star). Pesan yang lewat hanya kode room, ID lagu, posisi detik - puluhan sampai ratusan byte.

## Pilihan teknis

- Bahasa: **Go** (satu binary, memori kecil, kuat untuk WebSocket massal).
- Tempat: **Koyeb**, satu repo dengan backend mysika (pola sama seperti jembatan BBM `routers/bbm_bridge.py` yang sudah live di Koyeb), bukan di VPS.
- Protokol: protobuf Listen Together persis skema upstream; model bersama dan codec klien tidak diganti (aturan repo: skema, generasi JVM, model shared, dan kedua codec harus tetap sinkron).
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

Belum dibangun. Dibangun sesudah rebrand + build pertama lolos (lihat 04-ROADMAP.md). Selama relay belum live, build uji boleh memakai server bawaan Metrolist untuk mengetes Listen Together apa adanya.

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
