# Build dan Rilis

## Jalur build

- Build APK lewat **GitHub Actions** di repo private Audici. Alasan: Gradle tidak bisa berjalan di VM asisten (kebijakan jaringan runtime memutus transfer TCP lokal klien-daemon Gradle) dan build berat di VPS pernah membekukan VPS; pola Actions sudah terbukti di proyek BBM, GrowTrack, Alkes.
- Repo dibuat manual oleh pemilik akun GitHub (aplikasi GitHub Muse tidak bisa membuat repo, 403). Asisten menyiapkan isi dan push sesudah repo ada.
- Flavor basis dipertahankan (FOSS/GMS/Izzy warisan Metrolist); untuk private cukup satu flavor yang disepakati.

## Pemeriksaan sebelum APK dibagikan

Mengikuti aturan rilis yang berlaku untuk semua APK pemilik:

1. Verifikasi dari **biner APK** (bukan konfigurasi build): package `com.audici.app`, versionName/versionCode, ikon ADS, tanda tangan rilis.
2. Cek `aapt`/apksigner dengan `JAVA_HOME=~/workspace/tools/jdk` (build-tools di `~/workspace/tools/android-sdk/build-tools/35.0.0/`).
3. APK dikirim sebagai berkas `.apk` langsung, bukan zip.
4. Sebutkan nomor versi secara eksplisit di setiap pengiriman.

## Penandatanganan

- Keystore rilis khusus Audici dibuat sebelum rilis pertama dan disimpan terpisah dari repo (pola keystore BBM/GrowTrack di folder `~/workspace/*-keystore/`, kredensial tidak ditulis di dokumen ini maupun memory).
- APK hasil job CI mentah tidak dipasang bila sertifikatnya berbeda dari sertifikat rilis.

## Distribusi

- Private: kirim APK langsung / folder Drive seperti proyek lain.
- Publik (nanti): GitHub Releases. Bukan Play Store.
