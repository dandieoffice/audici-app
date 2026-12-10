# Arsitektur Audici

## Basis

| Lapisan | Pilihan | Catatan |
|---|---|---|
| Kode dasar | Fork Metrolist v14.1.0 | Kotlin Multiplatform + Jetpack Compose, Media3/ExoPlayer |
| Donor fitur audio | ArchiveTune 14.1.0 | Sama-sama Kotlin/Compose, keturunan InnerTune, GPL-3.0 |
| Mesin katalog | InnerTubeX (dependensi eksternal Metrolist) | Klien Innertube YouTube Music |
| Solver stream | NewPipe Extractor di dalam aplikasi | Memecahkan signatureCipher + parameter n dari base.js resmi |
| Relay sinkron | Server Go bikinan sendiri | Protokol protobuf Listen Together dari repo Metrolist (`listenTogetherProto` + submodule `metroproto`) |

## Modul (warisan Metrolist, tidak diubah strukturnya)

- `androidApp` - UI Android, lifecycle, integrasi playback.
- `desktopApp` - UI desktop (fase belakangan).
- `iosApp` - host Swift/Xcode (fase belakangan).
- `shared` - logika + UI bersama (commonMain), termasuk Listen Together di `shared/src/commonMain/kotlin/com/metrolist/shared/listentogether`.
- `listenTogetherProto` - generasi protobuf JVM untuk protokol Listen Together.
- `opusDecoder` - decoder Opus JNI bawaan.

## Aliran putar lagu (tanpa server)

1. Aplikasi memanggil Innertube `music.youtube.com/youtubei/v1`: `/search` (client WEB_REMIX), `/browse`, `/next`, saran pencarian.
2. `/player` (client utama ANDROID_VR, rantai fallback banyak client) memberi `streamingData.adaptiveFormats`.
3. URL stream diselesaikan NewPipe Extractor (signature + parameter n), diputar ExoPlayer langsung dari googlevideo ke HP.
4. Akibatnya: tidak ada VPS, tidak ada antre unduh, mulai lagu cepat, bandwidth server nol.

Login Google (cookie WebView + SAPISIDHASH) hanya untuk fitur akun: library, playlist pribadi, lagu disukai, subscription. Cari dan putar jalan anonim.

## Aliran sinkron Listen Together

1. Satu pengguna membuat room dari menu Listen Together; server memberi kode room.
2. Pengguna lain join dengan kode itu. Ada peran host dan tamu, persis pola Metrolist.
3. Semua aksi (putar, jeda, seek, ganti lagu, antrean) dikirim sebagai pesan protobuf lewat WebSocket ke relay.
4. Relay meneruskan pesan ke anggota room yang sama. State lagu tidak disimpan permanen; room hidup di memori.
5. Sinkron memakai **jam server**: aksi diberi cap waktu berlaku (`effectiveAtServerTime`), semua HP mulai pada detik yang sama. Pengawas posisi di klien mengoreksi drift tiap 800 ms.
6. Alamat server bisa diganti dari pengaturan (`listenTogetherServerUrl`, divalidasi `isAllowedListenTogetherServerUrl`). Bawaan Metrolist `wss://metroserverx.meowery.eu/ws` diganti ke relay Audici pada build kita.

## Yang tidak berubah dari basis

Struktur modul, database Room, sistem tema, updater, dan seluruh fitur umum Metrolist dipertahankan apa adanya ("sisanya samain aja"). Modifikasi Audici dibatasi pada: rebrand, alamat relay bawaan, UI/animasi khas, dan fitur tambahan di 03-FITUR.md.
