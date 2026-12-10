# Lisensi dan Branding

## Lisensi kode

- Metrolist: GPL-3.0. ArchiveTune: GPL-3.0. Audici sebagai karya turunan keduanya: **GPL-3.0**.
- Suara berdua AuDuo memakai WebRTC lewat `io.getstream:stream-webrtc-android` di Android dan `dev.onvoid.webrtc:webrtc-java` di desktop (keduanya Apache-2.0; WebRTC di dalamnya BSD-3-Clause), kompatibel dengan GPL-3.0.
- Konsekuensi rilis publik: source code Audici wajib dibuka dengan lisensi yang sama, notice lisensi dan atribusi penulis asli dipertahankan.

## Branding

- README ArchiveTune menegaskan nama, logo, ikon, dan branding ArchiveTune adalah merek mereka dan **tidak** ikut dilisensikan GPL. Hal yang sama dihormati untuk Metrolist.
- Audici memakai nama dan logo sendiri: nama "Audici", logo monogram ADS nomor 2 (karya generate untuk proyek ini).
- Dilarang mengaku sebagai rilis resmi Metrolist atau ArchiveTune. Halaman About wajib menyebut Audici sebagai fork tidak resmi dari Metrolist dengan sumbangan fitur dari ArchiveTune.
- Upstream Metrolist menyatakan fork tidak mendapat dukungan mereka; jangan membuka issue/PR ke upstream untuk masalah khas Audici.

## Catatan kepatuhan lain

- Audici adalah klien pihak ketiga YouTube Music; jalur Innertube adalah API internal tidak resmi (sama seperti basisnya). Risiko perubahan dari sisi Google ditanggung dengan mengikuti pembaruan upstream.
- Relay Audici tidak menyimpan atau meneruskan konten audio dan tidak mengumpulkan data pribadi (lihat 02-RELAY.md).
