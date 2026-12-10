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
