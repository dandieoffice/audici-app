<div align="center">

<img src="assets/ic_launcher-playstore.png" alt="Logo Audici" width="160" />

# Audici

**Music player universal dengan AuDuo sebagai fitur andalan.**

*Dengerin bareng, karaoke bareng.*

Putar musik, bikin room, ajak orang tersayang dengerin lagu yang sama di detik yang sama.

[![Rilis terbaru](https://img.shields.io/github/v/release/dandieoffice/audici-app?label=rilis&color=22c55e)](https://github.com/dandieoffice/audici-app/releases/latest)
[![Lisensi](https://img.shields.io/badge/lisensi-GPL--3.0-22c55e)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%20%7C%20Windows-22c55e)](#unduh)

</div>

## Tentang Audici

Audici adalah music player lengkap untuk Android dan Windows. Tanpa akun Google pun semua fitur inti jalan: cari lagu, putar di latar, unduh untuk offline, lirik tersinkron, playlist, dan library. Login hanya diperlukan untuk library YouTube Music pribadi.

Nama Audici lahir dari monogram **ADS**: Audio, Dandi, Suci. Logo ADS hijau di atas hitam adalah identitas resmi Audici di semua platform.

## Fitur unggulan

- **AuDuo, sesi dengar bersama.** Bikin room, bagikan kode atau tautan `audici://auduo/<KODE>`, lalu putar, jeda, dan ganti lagu tersinkron untuk semua anggota room. Sinkronisasi dibantu relay milik Audici sendiri; audio tetap diputar langsung dari perangkat masing-masing, tidak pernah lewat relay.
- **Karaoke.** Tekan vokal, lirik berjalan bergiliran warna, nyanyi bergantian di room yang sama.
- **Chat teks room.** Ngobrol tanpa keluar dari pemutar.
- **Suara berdua.** Ngobrol suara langsung dengan pasangan room sambil lagu tetap jalan.
- **Recap pribadi dan Duo.** Ringkasan lagu, artis, dan menit di AuDuo, gaya Wrapped.
- **Pemutar lengkap.** Putar tanpa iklan, latar dan Android Auto, unduh offline, berkas lokal, lirik tersinkron plus terjemahan, impor playlist, scrobble Last.fm dan ListenBrainz, Discord Rich Presence, casting, tema warna dinamis, dan audio yang dirawat serius (normalisasi volume EBU R128, EQ, tempo dan pitch).

## Unduh

Rilis resmi hanya dari halaman [GitHub Releases](https://github.com/dandieoffice/audici-app/releases/latest):

- **Android:** berkas `Audici-v<versi>.apk`, pasang langsung. Versi baru menimpa versi lama, data tetap aman.
- **Windows:** berkas installer `.exe` satu berkas, pasang per pengguna tanpa admin. Karena belum ditandatangani sertifikat berbayar, Windows SmartScreen mungkin muncul; pilih **More info**, lalu **Run anyway**.

Cek pembaruan di dalam aplikasi selalu mengarah ke repo ini, bukan ke server lain.

## Cara build

Butuh JDK 21 dan Android SDK. Build rilis resmi berjalan di GitHub Actions; build lokal untuk pengembangan:

```bash
# Android (APK release)
./gradlew :androidApp:assembleRelease

# Windows (installer EXE, dijalankan di Windows)
./gradlew :desktopApp:packageReleaseExe
```

Detail jalur build dan rilis ada di [docs/05-BUILD.md](docs/05-BUILD.md).

## Dokumentasi

- [Arsitektur](docs/01-ARSITEKTUR.md) - basis, modul, aliran data.
- [Relay AuDuo](docs/02-RELAY.md) - spesifikasi relay dan keamanannya.
- [Fitur](docs/03-FITUR.md) - daftar fitur dan statusnya.
- [Roadmap](docs/04-ROADMAP.md) - urutan pengerjaan.
- [Build dan rilis](docs/05-BUILD.md) - jalur build resmi.
- [Lisensi](docs/06-LISENSI.md) - kewajiban GPL-3.0 dan aturan branding.
- [Privasi](docs/07-PRIVASI.md) - data apa saja yang disentuh Audici.

## Kreator

Audici dibuat dan dirawat oleh **Ahmad Dandi Subhani** ([@dandisubhani_](https://www.instagram.com/dandisubhani_) di Instagram).

**Audici mendukung Palestina.** Audici stands with Palestine. 🇵🇸

## Lisensi

Audici adalah fork tidak resmi dari [Metrolist](https://github.com/MetrolistGroup/Metrolist) dengan sumbangan fitur dari ArchiveTune, dirilis di bawah lisensi [GPL-3.0](LICENSE). Nama, logo, dan branding Metrolist serta ArchiveTune adalah milik proyek masing-masing, tidak ikut dilisensikan, dan tidak dipakai di Audici. Audici bukan rilis resmi Metrolist maupun ArchiveTune.
