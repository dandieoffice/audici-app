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
- Listen Together: bikin room / join kode, peran host/tamu, sinkron jam server + koreksi drift 800 ms
- Backup/restore, updater dalam aplikasi

## Port dari ArchiveTune (Rencana, sebagian dikerjakan di `feat/archivetune-audio`)

- Normalisasi volume EBU R128 (keras lagu rata antarlagu) - pengukuran R128 (BS.1770-4) sudah diimplementasi dari spesifikasi, bukan dicangkok dari sumber ArchiveTune (tidak ada sumbernya di repo ini): PCM yang lewat diukur saat normalisasi aktif, hasilnya disimpan per lagu dan dipakai untuk normalisasi pada pemutaran berikutnya; sebelum ada hasil ukur, estimasi metadata YouTube tetap dipakai
- Mode hi-res/lossless dan jalur bit-perfect/DAC - penanda kualitas stream di Detail Lagu (Hi-Res Lossless / Lossless / Tinggi / Standar). YouTube Music hanya menyajikan audio lossy (Opus/AAC, maks 48 kHz), jadi lossless sejati hanya dari file lokal (FLAC/ALAC). Belum ada jalur bit-perfect/DAC khusus
- Equalizer + EQ sistem + spatial audio lebih dalam - sudah ada di basis (EQ parametrik + preset + audio processor Android), tidak diubah
- Tempo, pitch, dan kecepatan putar - sudah ada di basis (preset tempo/pitch + SonicAudioProcessor), tidak diubah
- Crossfade antarlagu - sudah ada di basis, tidak diubah

## Khas Audici (Baru/Rencana)

- **Karaoke** (Baru): penekanan vokal (pembatalan kanal tengah WebAudio/native), lirik giliran warna per penyanyi (legenda titik warna + nama, pola Bergantian / Semua bareng), baris aktif membesar - mengikuti perilaku yang sudah dibangun di Audici web
- **Chat teks di room** (Rencana): pesan teks antaranggota room Listen Together, disalurkan lewat relay yang sama
- **Suara berdua** (Sebagian): signaling voice chat WebRTC di room sudah ada (pesan voice_offer, voice_answer, voice_ice, voice_state lewat relay; tombol mic eksplisit, indikator mic di avatar, saran headset) - lihat 02-RELAY.md. Audio WebRTC-nya sendiri BELUM: tidak ada runtime WebRTC di build ini, mic belum benar-benar menyala.
- **Recap** (Rencana): recap dengar pribadi (total menit, lagu/artis teratas) + recap Duo (waktu dengerin bareng, lagu berdua teratas), gaya Wrapped, dari riwayat lokal
- **Relay sendiri** (Rencana): lihat 02-RELAY.md
- **Mode Solo/Duo di layar masuk** (Rencana): nama bebas tanpa akun; Solo = full lokal tanpa room; Duo = langsung siap Listen Together. (Di basis, Listen Together mulai dari menu; Audici menambah pintu masuk ini.)
- **UI + animasi khas Audici** (Rencana): mengikuti bahasa desain Audici web - gelap, aksen hijau khas, sudut membulat konsisten, satu halaman per tampilan, tanpa elemen bertumpuk. Mockup awal: `~/workspace/audici-app/mockup/`
- **Logo ADS** (Ada): monogram ADS nomor 2, sudah terpasang sebagai ikon launcher

## Di luar cakupan

- Server unduh/streaming lagu (sengaja tidak ada; semua dari HP)
- Distribusi Play Store (rawan takedown untuk klien YouTube Music pihak ketiga; distribusi lewat GitHub Releases seperti basisnya)
- Fitur yang ditolak upstream dan tidak relevan: komentar, Shorts, alarm musik, visualizer audio
