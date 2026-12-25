ModeMager ID

<p align="center">
  <img src="logo.PNG" alt="ModeMager Logo" width="180"/>
</p>
<h3 align="center">Automated Order Filtering for inDrive</h3>
<p align="center">
  Filter order secara otomatis. Fokus pada order yang sesuai kriteria, tanpa perlu memilah semuanya secara manual.
</p>
<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" />
  <img src="https://img.shields.io/b/badge/Interface-Jetpack%20Compose-4285F4?style=flat-square" />
  <img src="https://img.shields.io/badge/Version-1.0.0-orange?style=flat-square" />
</p>

⸻

Overview

ModeMager ID adalah aplikasi Android pendamping untuk membantu proses penyaringan order pada aplikasi inDrive melalui sistem monitoring dan otomatisasi berbasis Accessibility Service.

ModeMager membaca informasi order yang tampil di layar, mengevaluasinya berdasarkan preferensi yang telah dikonfigurasi, kemudian menentukan apakah order memenuhi kriteria atau perlu dilewati.

Dilengkapi dashboard pengaturan, floating panel, filter yang dapat dikustomisasi, serta riwayat hasil pemrosesan order.

Dibuat untuk membantu pengalaman pemantauan order menjadi lebih praktis, efisien, dan sesuai preferensi pengguna.

⸻

Features

Smart Order Filtering

Evaluasi order berdasarkan kriteria yang dapat dikonfigurasi:

* Price Filter — Tentukan batas minimum dan maksimum harga order.
* Distance Filter — Batasi jarak penjemputan maksimum.
* Rating Filter — Tentukan rating minimum penumpang.
* Order Type Filter — Atur penerimaan order transportasi dan courier.
* Auction Control — Pengaturan pemrosesan order auction.
* Highest Offer — Pengaturan opsi penawaran tertinggi.

Automated Monitoring

* Monitoring order secara otomatis.
* Pemrosesan order melalui Accessibility Service.
* Otomatisasi tindakan berdasarkan hasil evaluasi filter.
* Kontrol monitoring melalui tombol Start dan Stop.

Floating Panel

Panel mengambang yang memudahkan akses kontrol ModeMager tanpa perlu terus membuka halaman utama aplikasi.

Order History

Pantau hasil evaluasi order sebelumnya, termasuk:

* Order yang lolos filter.
* Order yang ditolak.
* Order dengan data yang tidak dapat dibaca.
* Informasi alasan keputusan filter.

Customizable Interface

* Dark & Light theme.
* Dashboard konfigurasi.
* Pengaturan filter sesuai preferensi.
* Penyimpanan pengaturan aplikasi.

⸻

Default Configuration

Berikut konfigurasi bawaan ModeMager:

Parameter	Default
Minimum Price	Rp8.000
Maximum Price	Rp13.000
Maximum Pickup Distance	2 km
Minimum Rating	4.80
Price Filter	Enabled
Distance Filter	Enabled
Rating Filter	Enabled
Auction	Enabled
Highest Offer	Disabled
Courier Orders	Disabled
Floating Panel	Enabled
Theme	Dark

Semua parameter yang tersedia dapat disesuaikan melalui menu pengaturan aplikasi.

⸻

How It Works

ModeMager menggunakan mekanisme pemrosesan order dengan beberapa tahapan:

1. Screen Monitoring — Accessibility Service memantau elemen layar yang relevan.
2. Data Extraction — Informasi order dibaca dan diproses, seperti harga, jarak jemput, rating, serta jenis order.
3. Filter Evaluation — Data order dievaluasi terhadap kriteria yang diaktifkan.
4. Decision Engine — Order diklasifikasikan menjadi Passed, Rejected, atau Unreadable.
5. Automated Action — Sistem menjalankan tindakan sesuai hasil evaluasi dan konfigurasi monitoring.
6. History Logging — Hasil pemrosesan dicatat ke riwayat aplikasi.

Decision Status

Status	Description
PASSED	Order memenuhi semua kriteria aktif.
REJECTED	Order tidak memenuhi satu atau lebih kriteria.
UNREADABLE	Informasi penting order tidak dapat dibaca atau diidentifikasi dengan memadai.

⸻

Installation

Requirements

* Android 8.0 (Oreo) atau lebih baru.
* Aplikasi inDrive terinstal.
* Accessibility Service permission.
* Display overlay permission apabila menggunakan floating panel.

Setup

1. Download APK ModeMager ID.
2. Instal aplikasi di perangkat Android.
3. Buka ModeMager.
4. Aktifkan izin Accessibility Service untuk ModeMager melalui pengaturan Android.
5. Izinkan display over other apps jika ingin menggunakan Floating Panel.
6. Sesuaikan filter order melalui dashboard.
7. Tekan Start untuk memulai monitoring.

Pastikan semua permission yang dibutuhkan telah diaktifkan agar fungsi monitoring dan otomatisasi dapat berjalan.

⸻

Technology Stack

Technology	Purpose
Kotlin	Main programming language
Android SDK	Android platform development
Jetpack Compose	UI framework
Material 3	UI components & design system
Accessibility Service	Screen monitoring & interaction
Android Overlay	Floating panel
Gradle	Build system

⸻

Project Structure

ModeMager-ID/
├── .github/
│   └── workflows/
│       └── build.yml
├── app/
│   └── src/main/
│       ├── java/
│       │   └── modeMagerID/i3arc/net/
│       │       ├── accessibility/
│       │       ├── data/
│       │       ├── filter/
│       │       ├── service/
│       │       ├── ui/
│       │       │   ├── components/
│       │       │   ├── dashboard/
│       │       │   ├── history/
│       │       │   ├── settings/
│       │       │   ├── splash/
│       │       │   └── theme/
│       │       └── viewmodel/
│       └── AndroidManifest.xml
├── build.gradle.kts
├── settings.gradle.kts
└── README.md

⸻

Build from Source

Prerequisites

* JDK 17
* Gradle 8.7
* Android SDK 34

Build Debug APK

Clone repository:

git clone https://github.com/wr4ma/ModeMager-ID.git
cd ModeMager-ID

Build APK:

gradle assembleDebug

APK output:

app/build/outputs/apk/debug/app-debug.apk

⸻

Automated Build

This repository includes GitHub Actions for automated APK builds.

Workflow is triggered when:

* A commit is pushed to the main branch.
* A workflow is manually triggered using workflow_dispatch.

Build artifacts are uploaded as:

ModeMager-debug-APK

The workflow also supports an optional update.zip mechanism for applying repository updates before the build process.

⸻

Permissions

ModeMager uses Android permissions for its core functionality.

Permission	Purpose
Accessibility Service	Read relevant screen information and perform supported UI interactions
Display Over Other Apps	Display the floating control panel

Accessibility permission must be activated manually by the user from Android Settings.

⸻

Disclaimer

ModeMager ID is an independent third-party project and is not affiliated with, endorsed by, or officially connected to inDrive.

This application is provided for personal use and automation purposes. Use it responsibly and understand the applicable platform policies, terms of service, and local regulations before enabling automated interactions.

The developer is not responsible for account restrictions, service interruptions, or other consequences resulting from the use of this application.

⸻

Contributing

Contributions, suggestions, bug reports, and feature requests are welcome.

If you encounter a bug or have an idea for improvement, feel free to open an Issue in this repository.

⸻

Developer

wr4ma

GitHub: @wr4ma

⸻

<p align="center">
  Made for a simpler workflow.
  <br/>
  <strong>ModeMager ID</strong>
</p>

⸻

Changelog 1.1.0

* Fix: Accessibility Service / Node Inspector tidak jalan lagi setelah aplikasi ditutup (MIUI).
  * Notifikasi foreground ringan agar proses tidak mudah dimatikan sistem.
  * Status START disimpan, panel melayang dipulihkan otomatis saat service tersambung lagi.
  * Deteksi "service mati / belum terhubung" + tombol Pulihkan service.
  * Opsional: auto-pulihkan tanpa ke Pengaturan dengan
    `adb shell pm grant modeMagerID.i3arc.net android.permission.WRITE_SECURE_SETTINGS`
  * Pintasan MIUI: Autostart, Hemat Baterai, Izin Aplikasi.
* Auto Skip Order kini swipe ke KANAN.
* UI baru: flat, ringan (tanpa shadow/blur), animasi halus, dashboard LazyColumn.

⸻

Changelog 1.2.0

* Icon launcher baru dari logo.PNG (adaptive icon + fallback).
* Panel melayang: blok Saldo (biru) dan Pendapatan (kuning) terpisah, dibaca dari layar inDrive.
  Kata label bisa diubah di Pengaturan > Panel melayang.
* Filter alamat dipecah menjadi Whitelist dan Blacklist, masing-masing punya dropdown template
  wilayah: Cimahi, Kabupaten Bandung Barat, Kota Bandung, Bandung Timur, Kabupaten Bandung.
* Pencocokan alamat kini dimulai dari awal kata (mis. "andir" tidak cocok dengan "Mandiri").

⸻

Changelog 1.2.1

* Saldo/pendapatan: normalisasi spasi khusus pada "Rp 0", pembacaan ulang agar layar yang lambat
  dimuat tetap terbaca, dan pencarian nominal lebih ketat.
* Whitelist/Blacklist alamat kini hanya memeriksa alamat TUJUAN (bukan penjemputan).
  Tujuan yang terbaca dicatat di Riwayat dengan format [tujuan: ...].

⸻

Changelog 1.2.2

* Saldo/pendapatan dibaca ulang tiap 4 detik selama inDrive terbuka (layar diam tetap diperbarui).
* Pembacaan tidak lagi bergantung pada isVisibleToUser; memakai posisi node di layar.
* Node Inspector menampilkan diagnosa "Baca saldo: ..." dan Home menampilkan nomor versi.

Changelog 1.2.3

* Penanda "data lama" pada saldo/pendapatan yang tersimpan, dan tombol hapus cache di Pengaturan.

⸻

Changelog 1.3.0

* Layar lelang: order dibaca ulang cepat (350 ms, maks 25 dtk) sampai klik Terima/Tawar berhasil,
  jeda klik dipersingkat dan dibatasi jumlah percobaannya, order diproses lebih dulu daripada
  saldo/dump, dan semua jendela inDrive dibaca (bukan hanya yang pertama).
* Tab Riwayat diganti Pembukuan (Coming soon).

Changelog 1.3.1

* Pembacaan saldo/pendapatan ditulis ulang: label harus label sungguhan (bukan "Saldo kurang. Tambah dana"),
  nominal dicari hanya di grup kecil yang satu induk dengan label, "Gol: Rp..." diabaikan,
  dan bacaan terbaik dipilih (tidak lagi "yang pertama menang").
