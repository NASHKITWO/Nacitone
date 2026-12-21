<p align="center">
  <img src="docs/banner.png" alt="Nacitone: musik YouTube dengan tampilan kaca" width="100%">
</p>

# Nacitone

**Pemutar musik untuk Android dan Windows dengan tampilan kaca, tanpa akun dan tanpa iklan, yang memutar musik dari YouTube Music.**

Satu aplikasi untuk mencari, mendengar, membaca lirik tersinkron, dan mengunduh lagu untuk didengar tanpa internet. Semua data tersimpan di perangkatmu.

[![Rilis terbaru](https://img.shields.io/github/v/release/NASHKITWO/Nacitone?style=for-the-badge&logo=github&label=rilis)](https://github.com/NASHKITWO/Nacitone/releases/latest)
[![Lisensi GPL-3.0](https://img.shields.io/badge/lisensi-GPL--3.0-blue?style=for-the-badge)](LICENSE)
[![Unduhan](https://img.shields.io/github/downloads/NASHKITWO/Nacitone/total?style=for-the-badge&label=unduhan&color=6750A4)](https://github.com/NASHKITWO/Nacitone/releases)
[![Situs web](https://img.shields.io/badge/situs-nacitone.xo.je-black?style=for-the-badge)](https://nacitone.xo.je)

**Unduh Nacitone**

[![Unduh di nacitone.xo.je](https://img.shields.io/badge/Unduh_di-nacitone.xo.je-000000?style=for-the-badge&logo=googlechrome&logoColor=white)](https://nacitone.xo.je)
[![Android](https://img.shields.io/badge/Android-APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/NASHKITWO/Nacitone/releases/latest)
[![Windows](https://img.shields.io/badge/Windows-MSI-0078D4?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/NASHKITWO/Nacitone/releases/latest)

---

**Hanya untuk pemakaian yang sah.** Nacitone adalah klien pihak ketiga untuk YouTube Music. Dukung para musisi lewat layanan resmi, dan patuhi syarat layanan YouTube. Lihat juga [PRIVACY.md](PRIVACY.md).

## Kenapa Nacitone

- **Tanpa akun.** Tidak ada login. Pustaka, playlist, dan riwayat tersimpan di perangkatmu, dan tidak ada server Nacitone yang mengumpulkan data.
- **Liquid glass.** Kaca bening bertepi gradien di bilah navigasi, mini player, tombol, dan chip, dengan tema hitam dan tema putih.
- **Pemutar yang hidup.** Cahaya berwarna sampul bergerak pelan dan mengulang mulus di pemutar penuh, jadi tiap lagu punya suasananya sendiri.
- **Hemat kuota.** Kualitas otomatis turun di jaringan seluler, ada penunjuk pemakaian data, dan unduhan untuk mode luring.
- **Terbuka.** Seluruh kode ada di repositori ini, berlisensi GPL-3.0.

## Tampilan

Aplikasi Android:

<p align="center">
  <img src="docs/screenshots/beranda.jpg" width="23%" alt="Beranda">
  <img src="docs/screenshots/pemutar.jpg" width="23%" alt="Pemutar penuh">
  <img src="docs/screenshots/lirik.jpg" width="23%" alt="Lirik tersinkron">
  <img src="docs/screenshots/rekap.jpg" width="23%" alt="Rekap mingguan">
</p>
<p align="center">
  <img src="docs/screenshots/cari.jpg" width="23%" alt="Cari">
  <img src="docs/screenshots/antrean.jpg" width="23%" alt="Antrean">
  <img src="docs/screenshots/beranda-mini.jpg" width="23%" alt="Mini player">
</p>

## Fitur

### Memutar dan audio
- Antrean yang bisa diubah, radio dari lagu apa pun, dan pemutaran lanjut otomatis.
- **Crossfade**, normalisasi volume, lewati hening, dan kecepatan putar.
- Equalizer, timer tidur, dan alarm musik.
- Android Auto dan widget layar utama.

### Lirik
- Lirik tersinkron yang menyorot baris aktif, termasuk di notifikasi dan layar kunci.
- Lirik mengambang yang bisa digeser dan diubah ukurannya.
- **Video lirik** dalam tiga gaya (Kaca, Sampul, Warna) dan **kartu cuplikan** untuk dibagikan sebagai gambar 1080x1920 atau video 15 detik, pas untuk Story.

### Pustaka dan penemuan
- Pencarian lagu, video, album, dan artis dalam satu layar.
- Pustaka lokal: lagu disukai, playlist buatan sendiri, dan unduhan luring.
- Riwayat per hari dengan pemilih tanggal.
- **Rekap mingguan** dan **Wrapped** tahunan yang bisa dibagikan sebagai gambar.
- Berbagi playlist lewat QR.

### Bersama
- **Dengar bersama** teman, dengan dashboard ruang sendiri.
- Pencatatan lagu ke Last.fm dan ListenBrainz (opsional).

### Tampilan dan sistem
- Tema hitam, putih, atau ikut sistem, dengan pilihan **warna aksen**.
- Pembaruan otomatis dari GitHub Releases.
- Laporkan masalah langsung dari layar Tentang. Info perangkat dan crash terakhir dilampirkan, dan tidak ada yang terkirim otomatis.

## Versi desktop (Windows)

Aplikasi native Compose Multiplatform dengan tema kaca yang sama.

- Beranda, Cari, Jelajah, halaman album dan playlist, serta pemutar penuh dengan lirik tersinkron dan latar bergerak.
- Panel **Sedang diputar** di sisi kanan dengan baris lirik yang sedang dinyanyikan.
- Layar **Rekap** dari riwayat putar.
- Pustaka lokal: lagu disukai, playlist, antrean yang bisa diatur, dan tombol **Simpan jadi playlist**.
- **Palet perintah** `Ctrl+K` untuk pindah halaman, mengontrol pemutaran, memutar playlist, atau mencari lagu.
- Kualitas audio, equalizer, timer tidur, dan warna aksen.

**Memasang:**

1. Pasang [VLC 64-bit](https://www.videolan.org/vlc/). Suara diputar lewat VLC.
2. Unduh `Nacitone-Desktop-<versi>.msi` dari [nacitone.xo.je](https://nacitone.xo.je) atau [Releases](https://github.com/NASHKITWO/Nacitone/releases/latest) lalu jalankan.
3. Pintasan muncul di Desktop dan menu Start. Pemasangan per pengguna, tanpa hak admin.

Sebagian lagu bisa gagal diputar karena YouTube meminta PoToken, yang belum didukung di desktop.

## Pasang di Android

1. Buka [nacitone.xo.je](https://nacitone.xo.je) atau [Releases](https://github.com/NASHKITWO/Nacitone/releases/latest).
2. Unduh `Nacitone-<versi>.apk`.
3. Izinkan pemasangan dari sumber ini, lalu buka berkas APK.

## Berkontribusi

Laporan masalah dan usulan fitur ada di [Issues](https://github.com/NASHKITWO/Nacitone/issues). Untuk membangun sendiri:

```bash
# Android (debug)
./gradlew :app:assembleFossDebug

# Desktop: jalankan dari sumber, atau buat pemasang MSI (di Windows)
./gradlew -Pdesktop :desktop:run
./gradlew -Pdesktop :desktop:packageMsi
```

APK debug ada di `app/build/outputs/apk/universalFoss/debug/app-universal-foss-debug.apk`. Untuk rilis bertanda tangan, lihat [PANDUAN_RILIS.md](PANDUAN_RILIS.md). Catatan perubahan tiap versi ada di [changelog.md](changelog.md).

## Dukung pengembangan

[![Dukung lewat Sociabuzz](https://img.shields.io/badge/Dukung-Sociabuzz-F26B21?style=for-the-badge)](https://sociabuzz.com/nacitwo/tribe)
[![Beri bintang](https://img.shields.io/github/stars/NASHKITWO/Nacitone?style=for-the-badge&logo=github)](https://github.com/NASHKITWO/Nacitone)

## Pembuat dan kredit

**Muhammad Ikhsan**, pendiri dan pengembang. Teknik Informatika, Universitas Pamulang.

[![Instagram](https://img.shields.io/badge/Instagram-@ikhsan2.1-E4405F?style=for-the-badge&logo=instagram&logoColor=white)](https://instagram.com/ikhsan2.1)
[![GitHub](https://img.shields.io/badge/GitHub-NASHKITWO-181717?style=for-the-badge&logo=github)](https://github.com/NASHKITWO)
[![Email](https://img.shields.io/badge/Email-ican3192@gmail.com-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:ican3192@gmail.com)

Nacitone diturunkan dari [Metrolist](https://github.com/MetrolistGroup/Metrolist), dan terima kasih kepada para kontributornya. Desktop memakai [vlcj](https://github.com/caprica/vlcj) untuk suara dan [LRCLIB](https://lrclib.net) untuk lirik tersinkron.

## Legal

Nacitone adalah perangkat lunak bebas di bawah [GNU GPL v3.0](LICENSE). Nacitone tidak berafiliasi dengan, dan tidak didukung oleh, YouTube atau Google. Kebijakan privasi: [PRIVACY.md](PRIVACY.md). Temuan keamanan: [SECURITY.md](SECURITY.md).

Proyek ini mendukung Palestina.

---

© Muhammad Ikhsan · [Lisensi](LICENSE) · [Rilis](https://github.com/NASHKITWO/Nacitone/releases) · [Situs web](https://nacitone.xo.je)
