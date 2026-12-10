# Roadmap Audici

Prinsip: pakai source yang ada dan modifikasi, bukan bangun dari awal. Rilis private dulu; desain relay dan lisensi disiapkan aman untuk publik.

## Tahap 0 - Rebrand (sebagian selesai)

- [x] Clone Metrolist v14.1.0 ke `~/workspace/audici-app`
- [x] Nama aplikasi: Audici
- [x] applicationId: `com.audici.app`
- [x] Ikon launcher: logo ADS nomor 2 (adaptif + legacy semua kepadatan)
- [x] Mockup UI 3 layar (masuk, beranda, Now Playing) di `~/workspace/audici-app/mockup/`
- [x] Aksen bawaan hijau khas Audici
- [ ] String/atribusi About: kredit Metrolist + ArchiveTune sesuai GPL
- [x] Repo GitHub dibuat pemilik akun (kini publik dandieoffice/audici-app untuk cek pembaruan); push pertama

## Tahap 1 - Build pertama lolos

- [x] GitHub Actions build APK (Gradle tidak bisa jalan di VM asisten - kebijakan jaringan memutus TCP lokal daemon; pola sama seperti BBM/GrowTrack)
- [ ] Verifikasi APK dari biner: package, versi, tanda tangan, ikon ADS tampil
- [ ] Tes HP: putar, cari, lirik, unduh, tema

## Tahap 2 - Relay Go + AuDuo mandiri

- [ ] Implementasi relay Go dari skema `metroproto` (room, join kode, fanout, jam server, capabilities)
- [ ] Pasang pagar publik: rate limit, kode room acak, room auto-hapus, batas pesan/anggota
- [x] Deploy di Koyeb satu repo dengan backend mysika (relay cadangan audici-relay/1.3, utama di VPS)
- [x] Ganti `DEFAULT_SERVER_URL` di build Audici ke relay sendiri (+ fallback Koyeb)
- [ ] Tes dua HP asli: sinkron mulai/jeda/ganti lagu, ukur selisih posisi

## Tahap 3 - UI khas Audici

- [ ] Terapkan bahasa desain mockup ke layar utama (masuk Solo/Duo, beranda, Now Playing)
- [ ] Animasi khas (transisi halaman, lirik membesar di baris aktif, dsb.)
- [ ] Sisanya dipertahankan sama seperti basis

## Tahap 4 - Fitur khas

- [ ] Karaoke: tekan vokal + lirik giliran warna
- [ ] Port audio ArchiveTune: EBU R128, hi-res, EQ/spatial, tempo/pitch (sebagian: ukur R128 + penanda kualitas stream di `feat/archivetune-audio`; EQ/tempo/pitch sudah ada di basis; belum ada jalur bit-perfect/DAC)
- [x] Chat teks di room (lewat relay, signaling live VPS + Koyeb)
- [x] Recap pribadi + recap Duo

## Tahap 5 - Suara berdua dan publik

- [x] Voice chat WebRTC di room Android + Windows (mic eksplisit, indikator, saran headset) - mesin masuk 14.1.3, BELUM teruji perangkat asli dua HP/PC; TURN kemungkinan wajib untuk dua HP data seluler
- [x] Audit GPL + branding sebelum publik (06-LISENSI.md)
- [x] Rilis publik lewat GitHub Releases (bukan Play Store)
