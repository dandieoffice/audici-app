# Audici

Music player universal untuk Android (nanti juga iOS dan desktop), berbasis fork Metrolist dengan fitur khas Audici. Dengerin bareng (Listen Together) adalah fitur andalan, bukan satu-satunya isi: Audici tetap music player lengkap buat siapa aja, bisa dipakai full tanpa pernah masuk room.

**ADS** - Audio, Dandi, Suci. Nama publiknya Audici; logo monogram ADS nomor 2 (A-D-S bertumpuk, D berisi tombol play, S berbentuk waveform, hijau di atas hitam).

## Status

- Tahap: persiapan rilis private pertama.
- Basis kode: fork [Metrolist](https://github.com/MetrolistGroup/Metrolist) v14.1.0 (Kotlin Multiplatform, GPL-3.0).
- Rebrand tahap 1 selesai: nama Audici, applicationId `com.audici.app`, ikon launcher ADS.

## Fitur

Rincian lengkap di [docs/03-FITUR.md](docs/03-FITUR.md). Ringkasnya:

- **Bawaan basis (Metrolist):** putar YouTube Music tanpa iklan dan tanpa akun wajib, latar + Android Auto, unduh offline, file lokal, lirik tersinkron + terjemahan, playlist/library, impor playlist, scrobble Last.fm/ListenBrainz, Discord Rich Presence, casting, tema warna dinamis + gonta-ganti aksen/gaya player, Listen Together (bikin room / join kode).
- **Combo dari ArchiveTune:** normalisasi volume EBU R128, mode hi-res/lossless, EQ + spatial lebih dalam, tempo/pitch.
- **Khas Audici:** karaoke (tekan vokal + lirik giliran warna), chat teks di room, suara berdua di room, recap pribadi + recap Duo, relay sinkron milik sendiri, UI + animasi khas Audici.

## Cara kerja singkat

- Lagu diputar **langsung dari HP** lewat jalur Innertube YouTube Music (solver NewPipe di dalam aplikasi). Tidak ada server unduh, tidak butuh VPS.
- Sinkron dengerin bareng dibantu **relay mungil berbahasa Go** milik sendiri di Koyeb (satu repo dengan backend mysika). Relay hanya mengoper kode room, ID lagu, dan posisi detik - audio tidak pernah lewat relay. Lihat [docs/02-RELAY.md](docs/02-RELAY.md).
- Tanpa akun Google pun semua fitur inti jalan. Login hanya untuk library YouTube Music pribadi.

## Dokumentasi

- [docs/01-ARSITEKTUR.md](docs/01-ARSITEKTUR.md) - basis, modul, aliran data.
- [docs/02-RELAY.md](docs/02-RELAY.md) - spesifikasi relay Go dan keamanannya.
- [docs/03-FITUR.md](docs/03-FITUR.md) - daftar fitur per sumber dan statusnya.
- [docs/04-ROADMAP.md](docs/04-ROADMAP.md) - urutan pengerjaan.
- [docs/05-BUILD.md](docs/05-BUILD.md) - jalur build dan rilis.
- [docs/06-LISENSI.md](docs/06-LISENSI.md) - kewajiban GPL-3.0 dan aturan branding.

Indeks dokumentasi juga tersedia di [docs/README.md](docs/README.md).

## Lisensi

GPL-3.0, mengikuti basis Metrolist dan ArchiveTune. Nama, logo, dan branding Metrolist/ArchiveTune tidak ikut dilisensikan dan tidak dipakai; Audici memakai nama dan logo sendiri. Lihat [docs/06-LISENSI.md](docs/06-LISENSI.md).
