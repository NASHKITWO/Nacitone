<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="assets/logo/nacitone-horizontal-white.svg">
  <img src="assets/logo/nacitone-horizontal.svg" alt="Nacitone" height="96">
</picture>

**Pemutar musik bergaya Nusantara: cepat, hemat kuota, dan terbuka. Android, dan pratinjau desktop Windows.**

[![Release](https://img.shields.io/github/v/release/NASHKITWO/Nacitone?style=flat-square&logo=github)](https://github.com/NASHKITWO/Nacitone/releases/latest)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square)](LICENSE)
[![Dukung](https://img.shields.io/badge/Dukung-Sociabuzz-orange?style=flat-square&logo=ko-fi&logoColor=white)](https://sociabuzz.com/nacitwo/tribe)

[![Unduh](https://img.shields.io/badge/Unduh_APK-6750A4?style=for-the-badge&logo=android&logoColor=white)](https://github.com/NASHKITWO/Nacitone/releases/latest)
[![Situs web](https://img.shields.io/badge/Situs_web-181717?style=for-the-badge&logo=googlechrome&logoColor=white)](https://nacitone.xo.je)
[![Privasi](https://img.shields.io/badge/Kebijakan_privasi-2E7D32?style=for-the-badge&logo=privateinternetaccess&logoColor=white)](PRIVACY.md)
[![Masalah](https://img.shields.io/badge/Laporkan_masalah-C62828?style=for-the-badge&logo=github&logoColor=white)](https://github.com/NASHKITWO/Nacitone/issues)

</div>

---

## Fitur

- **Tanpa akun.** Tidak perlu login. Pustaka, playlist, dan riwayat tersimpan di perangkat Anda.
- **Hemat kuota.** Kualitas otomatis lebih rendah di jaringan seluler, plus penunjuk pemakaian data per sesi.
- **Lirik tersinkron**, termasuk di notifikasi dan layar kunci, serta lirik mengambang yang bisa digeser dan diubah ukurannya sesuka Anda.
- **Video lirik** hanya teks, bersih tanpa grafik hias, dalam tiga gaya (Kaca, Sampul, Warna). Tersedia juga versi cepat satu ketukan.
- **Kartu cuplikan lagu** untuk dibagikan sebagai gambar 1080x1920 atau video 15 detik, cocok untuk Story Instagram.
- **Riwayat per hari** dengan pemilih tanggal.
- **Rekap Mingguan** bergaya "Wrapped" yang bisa dibagikan sebagai gambar.
- **Tema Nusantara** dan warna dinamis dari sampul lagu.
- **Berbagi playlist lewat QR**, widget layar utama, pengatur waktu tidur, dan alarm musik.
- **Listen Together** untuk mendengarkan bersama teman.
- **Pembaruan otomatis** dari GitHub Releases.
- **Laporkan masalah** langsung dari Tentang: info perangkat dan crash terakhir dilampirkan (tidak ada yang terkirim otomatis).

## Tampilan

<div align="center">

| Beranda | Pemutar | Lirik | Rekap mingguan |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/beranda.jpg" width="200"> | <img src="docs/screenshots/pemutar.jpg" width="200"> | <img src="docs/screenshots/lirik.jpg" width="200"> | <img src="docs/screenshots/rekap.jpg" width="200"> |

| Cari | Antrean | Mini player |
| :---: | :---: | :---: |
| <img src="docs/screenshots/cari.jpg" width="200"> | <img src="docs/screenshots/antrean.jpg" width="200"> | <img src="docs/screenshots/beranda-mini.jpg" width="200"> |

</div>

## Pasang

1. Buka halaman [Releases](https://github.com/NASHKITWO/Nacitone/releases/latest).
2. Unduh `Nacitone-<versi>.apk`.
3. Izinkan pemasangan dari sumber ini, lalu buka berkas APK.

## Versi desktop (pratinjau)

Aplikasi desktop native (Compose Multiplatform) dengan tema kaca yang sama: Beranda, Cari, Jelajah, Pustaka (riwayat dan antrean), halaman album dan playlist, serta pemutar penuh dengan lirik tersinkron.

- **Wajib pasang [VLC](https://www.videolan.org/vlc/) 64-bit.** Suara diputar lewat VLC.
- Belum ada login, pustaka akun, halaman artis, dan pengaturan. Sebagian lagu bisa gagal diputar karena YouTube meminta PoToken, yang belum didukung di desktop.
- Pemasang Windows (`.msi`) tidak ada di halaman Releases. Unduh dari tab [Actions](https://github.com/NASHKITWO/Nacitone/actions/workflows/desktop.yml): buka run **Desktop** terbaru yang hijau, lalu unduh artifact `nacitone-desktop-windows`.
- Jalankan dari sumber: `./gradlew -Pdesktop :desktop:run`. Buat pemasang: `./gradlew -Pdesktop :desktop:packageMsi` (Windows).

## Bangun sendiri

```bash
./gradlew :app:assembleFossDebug
```

APK debug: `app/build/outputs/apk/universalFoss/debug/app-universal-foss-debug.apk`

Untuk rilis bertanda tangan, lihat [PANDUAN_RILIS.md](PANDUAN_RILIS.md).

## Privasi dan keamanan

Nacitone tidak menjalankan server sendiri dan tidak mengumpulkan data pribadi. Layanan pihak ketiga yang dihubungi (YouTube Music, penyedia lirik, Listen Together, Last.fm) dijelaskan di [PRIVACY.md](PRIVACY.md). Temuan keamanan: lihat [SECURITY.md](SECURITY.md).

## Dukung pengembang

Nacitone gratis. Jika bermanfaat, dukung pengembangnya lewat [Sociabuzz](https://sociabuzz.com/nacitwo/tribe).

## Pengembang

**Muhammad Ikhsan**, Teknik Informatika, Universitas Pamulang

<p align="center">

[![Situs web](https://img.shields.io/badge/Situs_web-nacitone.xo.je-6750A4?style=for-the-badge&logo=googlechrome&logoColor=white)](https://nacitone.xo.je)
[![GitHub](https://img.shields.io/badge/GitHub-NASHKITWO-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/NASHKITWO)
[![Instagram](https://img.shields.io/badge/Instagram-@ikhsan2.1-E4405F?style=for-the-badge&logo=instagram&logoColor=white)](https://instagram.com/ikhsan2.1)
[![Email](https://img.shields.io/badge/Email-ican3192@gmail.com-EA4335?style=for-the-badge&logo=gmail&logoColor=white)](mailto:ican3192@gmail.com)
[![Dukung](https://img.shields.io/badge/Dukung-Sociabuzz-F58220?style=for-the-badge&logo=ko-fi&logoColor=white)](https://sociabuzz.com/nacitwo/tribe)

</p>

## Lisensi dan penghargaan

Nacitone adalah turunan dari [Metrolist](https://github.com/MetrolistGroup/Metrolist) (GPL-3.0) dan dirilis dengan lisensi yang sama. Terima kasih kepada para kontributor Metrolist dan proyek sumber terbuka yang dipakai di dalamnya. Berkas [LICENSE](LICENSE) dan tajuk hak cipta pada kode sumber dipertahankan. Jika Anda mendistribusikan aplikasi ini, sumber kodenya juga wajib dipublikasikan di bawah GPL-3.0.

Aplikasi ini tidak berafiliasi dengan YouTube atau Google.
