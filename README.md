<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="assets/logo/nacitone-horizontal-white.svg">
  <img src="assets/logo/nacitone-horizontal.svg" alt="Nacitone" height="96">
</picture>

### Musik YouTube dengan tampilan kaca. Tanpa akun, tanpa iklan, terbuka untuk semua.

Pemutar musik untuk **Android** dan **Windows**: cepat, hemat kuota, dan enak dilihat.

[![Rilis](https://img.shields.io/github/v/release/NASHKITWO/Nacitone?style=flat-square&logo=github&label=rilis)](https://github.com/NASHKITWO/Nacitone/releases/latest)
[![Unduhan](https://img.shields.io/github/downloads/NASHKITWO/Nacitone/total?style=flat-square&label=unduhan&color=6750A4)](https://github.com/NASHKITWO/Nacitone/releases)
[![Lisensi](https://img.shields.io/badge/lisensi-GPL--3.0-blue?style=flat-square)](LICENSE)
[![Dukung](https://img.shields.io/badge/dukung-Sociabuzz-orange?style=flat-square)](https://sociabuzz.com/nacitwo/tribe)

[![Unduh untuk Android](https://img.shields.io/badge/Android-unduh_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/NASHKITWO/Nacitone/releases/latest)
[![Unduh untuk Windows](https://img.shields.io/badge/Windows-unduh_MSI-0078D4?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/NASHKITWO/Nacitone/releases/latest)

[Situs web](https://nacitone.xo.je) · [Privasi](PRIVACY.md) · [Keamanan](SECURITY.md) · [Laporkan masalah](https://github.com/NASHKITWO/Nacitone/issues)

</div>

---

## Tampilan

<div align="center">

| Beranda | Pemutar | Lirik | Rekap mingguan |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/beranda.jpg" width="200"> | <img src="docs/screenshots/pemutar.jpg" width="200"> | <img src="docs/screenshots/lirik.jpg" width="200"> | <img src="docs/screenshots/rekap.jpg" width="200"> |

| Cari | Antrean | Mini player |
| :---: | :---: | :---: |
| <img src="docs/screenshots/cari.jpg" width="200"> | <img src="docs/screenshots/antrean.jpg" width="200"> | <img src="docs/screenshots/beranda-mini.jpg" width="200"> |

</div>

## Kenapa Nacitone

- **Tanpa akun.** Tidak ada login. Pustaka, playlist, dan riwayat tersimpan di perangkatmu, dan tidak ada server Nacitone yang mengumpulkan data.
- **Liquid glass.** Kaca bening bertepi gradien di bilah navigasi, mini player, tombol, dan chip. Tersedia tema hitam dan tema putih.
- **Pemutar yang hidup.** Di pemutar penuh, cahaya berwarna sampul bergerak pelan dan mengulang mulus, jadi setiap lagu punya suasananya sendiri.
- **Hemat kuota.** Kualitas otomatis turun di jaringan seluler, ada penunjuk pemakaian data per sesi, dan unduhan untuk didengar tanpa internet.
- **Terbuka.** Seluruh kode ada di sini, berlisensi GPL-3.0.

## Fitur

### Memutar
- Antrean yang bisa diubah, radio dari lagu apa pun, dan pemutaran lanjut otomatis.
- Crossfade, normalisasi volume, lewati hening, dan kecepatan putar.
- Equalizer, timer tidur, dan alarm musik.
- Pemutaran di Android Auto serta widget layar utama.

### Lirik
- Lirik tersinkron yang menyorot baris aktif, termasuk di notifikasi dan layar kunci.
- Lirik mengambang yang bisa digeser dan diubah ukurannya.
- **Video lirik** dalam tiga gaya (Kaca, Sampul, Warna) dan **kartu cuplikan** untuk dibagikan sebagai gambar 1080x1920 atau video 15 detik, pas untuk Story Instagram.

### Menemukan dan mengingat
- Pencarian lagu, video, album, dan artis dalam satu layar.
- Riwayat per hari dengan pemilih tanggal.
- **Rekap mingguan** bergaya Wrapped yang bisa dibagikan sebagai gambar.
- Berbagi playlist lewat QR.

### Bersama
- **Dengar bersama** teman dengan dashboard sendiri.
- Pencatatan lagu ke Last.fm dan ListenBrainz (opsional).

### Menjaga tetap segar
- Pembaruan otomatis dari GitHub Releases.
- Laporkan masalah langsung dari layar Tentang. Info perangkat dan crash terakhir dilampirkan, dan tidak ada yang terkirim otomatis.

## Versi desktop (Windows)

Aplikasi native Compose Multiplatform dengan tema kaca yang sama.

- Beranda, Cari, Jelajah, halaman album dan playlist, serta pemutar penuh dengan lirik tersinkron dan latar bergerak.
- **Pustaka lokal:** lagu disukai dan playlist buatan sendiri, antrean yang bisa diatur, dan tombol **Simpan jadi playlist**.
- **Palet perintah:** tekan `Ctrl+K` untuk pindah halaman, mengontrol pemutaran, memutar playlist, atau mencari lagu.
- Kualitas audio, equalizer, timer tidur, dan ingat volume terakhir.

**Memasang:**

1. Pasang [VLC 64-bit](https://www.videolan.org/vlc/). Suara diputar lewat VLC.
2. Unduh `Nacitone-Desktop-<versi>.msi` dari [Releases](https://github.com/NASHKITWO/Nacitone/releases/latest) dan jalankan.
3. Pintasan muncul di Desktop dan menu Start. Pemasangan per pengguna, tanpa hak admin.

Sebagian lagu bisa gagal diputar karena YouTube meminta PoToken, yang belum didukung di desktop.

## Pasang di Android

1. Buka [Releases](https://github.com/NASHKITWO/Nacitone/releases/latest).
2. Unduh `Nacitone-<versi>.apk`.
3. Izinkan pemasangan dari sumber ini, lalu buka berkas APK.

## Bangun sendiri

```bash
# Android (debug)
./gradlew :app:assembleFossDebug

# Desktop: jalankan dari sumber, atau buat pemasang MSI (di Windows)
./gradlew -Pdesktop :desktop:run
./gradlew -Pdesktop :desktop:packageMsi
```

APK debug ada di `app/build/outputs/apk/universalFoss/debug/app-universal-foss-debug.apk`. Untuk rilis bertanda tangan, lihat [PANDUAN_RILIS.md](PANDUAN_RILIS.md). Catatan perubahan tiap versi ada di [changelog.md](changelog.md).

## Privasi dan keamanan

Nacitone tidak menjalankan server sendiri dan tidak mengumpulkan data pribadi. Layanan pihak ketiga yang dihubungi (YouTube Music, penyedia lirik, Dengar bersama, Last.fm) dijelaskan di [PRIVACY.md](PRIVACY.md). Temuan keamanan: lihat [SECURITY.md](SECURITY.md).

## Pengembang

**Muhammad Ikhsan**, pendiri dan pengembang. Teknik Informatika, Universitas Pamulang.

[Instagram @ikhsan2.1](https://instagram.com/ikhsan2.1) · [Email](mailto:ican3192@gmail.com) · [GitHub @NASHKITWO](https://github.com/NASHKITWO)

Suka dengan Nacitone? [Dukung pengembangannya](https://sociabuzz.com/nacitwo/tribe), beri bintang di repositori ini, atau ceritakan ke temanmu.

## Lisensi

Nacitone adalah perangkat lunak bebas di bawah [GNU GPL v3.0](LICENSE). Proyek ini diturunkan dari [Metrolist](https://github.com/MetrolistGroup/Metrolist), dan terima kasih kepada para kontributornya.

Proyek ini mendukung Palestina.
