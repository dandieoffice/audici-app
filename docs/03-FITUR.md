# Daftar Fitur Audici

Status: **Ada** = bawaan basis, tinggal pakai. **Port** = diambil dari ArchiveTune. **Baru** = dibangun khas Audici. **Rencana** = disepakati, belum dikerjakan.

## Bawaan basis Metrolist (Ada)

- Putar lagu penuh YouTube Music, tanpa iklan, tanpa akun wajib
- Putar di latar, notifikasi player, Android Auto
- Unduh offline dan putar file lokal
- Pencarian + saran, beranda, halaman artis/album/playlist, radio/antrean berikutnya
- Lirik tersinkron live, terjemahan + romanisasi
- Playlist custom, library, riwayat dengar, statistik dasar
- Impor playlist (termasuk dari Spotify dan 30+ klien lain)
- Login Google opsional untuk library YouTube Music pribadi
- Multi-akun + ganti cepat
- SponsorBlock, Google Cast/F-Cast/SONOS/DLNA
- Scrobble Last.fm/Libre.fm, ListenBrainz, Discord Rich Presence
- Pengenalan musik (Shazam), putar video, canvas visual, filter konten
- Tema: warna dinamis dari artwork, gelap/terang, gonta-ganti warna aksen, gaya player/latar, font dan ikon aplikasi pilihan user
- AuDuo: bikin room / join kode, peran host/tamu, sinkron jam server + koreksi drift 800 ms
- Backup/restore, updater dalam aplikasi

## Port dari ArchiveTune (Rencana, sebagian dikerjakan di `feat/archivetune-audio`)

- Normalisasi volume EBU R128 (keras lagu rata antarlagu) - pengukuran R128 (BS.1770-4) sudah diimplementasi dari spesifikasi, bukan dicangkok dari sumber ArchiveTune (tidak ada sumbernya di repo ini): PCM yang lewat diukur saat normalisasi aktif, hasilnya disimpan per lagu dan dipakai untuk normalisasi pada pemutaran berikutnya; sebelum ada hasil ukur, estimasi metadata YouTube tetap dipakai
- Mode hi-res/lossless dan jalur bit-perfect/DAC - penanda kualitas stream di Detail Lagu (Hi-Res Lossless / Lossless / Tinggi / Standar). YouTube Music hanya menyajikan audio lossy (Opus/AAC, maks 48 kHz), jadi lossless sejati hanya dari file lokal (FLAC/ALAC). Belum ada jalur bit-perfect/DAC khusus
- Equalizer + EQ sistem + spatial audio lebih dalam - sudah ada di basis (EQ parametrik + preset + audio processor Android), tidak diubah
- Tempo, pitch, dan kecepatan putar - sudah ada di basis (preset tempo/pitch + SonicAudioProcessor), tidak diubah
- Crossfade antarlagu - sudah ada di basis, tidak diubah

## Khas Audici (Baru/Rencana)

- **Karaoke** (Baru): penekanan vokal (pembatalan kanal tengah WebAudio/native), lirik giliran warna per penyanyi (legenda titik warna + nama, pola Bergantian / Semua bareng), baris aktif membesar - mengikuti perilaku yang sudah dibangun di Audici web
- **Chat teks di room** (Baru, 14.1.3): pesan teks antaranggota room AuDuo lewat relay sendiri, signaling terbukti live di relay VPS + Koyeb (audici-relay/1.3)
- **Suara berdua** (Baru, 14.1.3): mesin WebRTC beneran di Android (stream-webrtc-android) dan desktop/Windows (webrtc-java), signaling voice_offer/voice_answer/voice_ice/voice_state lewat relay, mic eksplisit, musik tetap jalan. Belum teruji di perangkat asli dua HP/PC; bawaan hanya STUN publik, jadi dua HP di data seluler (CGNAT) kemungkinan wajib TURN - lihat 02-RELAY.md.
- **Recap** (Baru): recap dengar pribadi (total menit, lagu/artis teratas) + recap Duo (waktu di AuDuo, lagu berdua teratas), gaya Wrapped hijau-hitam, dari riwayat lokal
- **Relay sendiri** (Baru): relay AuDuo audici-relay/1.3 jalan di dua tempat, utama VPS (api.mysika.my.id) + cadangan Koyeb (mysika.my.id), klien fallback otomatis untuk server bawaan, sambung ulang cepat dan host sementara - lihat 02-RELAY.md
- **Mode Solo/Duo di layar masuk** (Rencana): nama bebas tanpa akun; Solo = full lokal tanpa room; Duo = langsung siap AuDuo. (Di basis, AuDuo mulai dari menu; Audici menambah pintu masuk ini.)
- **UI + animasi khas Audici** (Baru, dirombak 14.1.3): hijau-hitam khas Audici, dock navigasi 5 tab dengan pil geser mengikuti jari, header, Beranda, Koleksi, rekomendasi Pencarian, warna pemutar mengikuti sampul lagu, lembar akun, onboarding sekali tampil dengan logo ADS dan animasi sambutan
- **Logo ADS** (Ada): monogram ADS nomor 2, sudah terpasang sebagai ikon launcher

## Di luar cakupan

- Server unduh/streaming lagu (sengaja tidak ada; semua dari HP)
- Distribusi Play Store (rawan takedown untuk klien YouTube Music pihak ketiga; distribusi lewat GitHub Releases seperti basisnya)
- Fitur yang ditolak upstream dan tidak relevan: komentar, Shorts, alarm musik, visualizer audio
