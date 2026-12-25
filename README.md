# ModeMager ID

<p align="center">
  <img src="logo.PNG" alt="ModeMager Logo" width="160"/>
</p>

<h3 align="center">Filter Order Otomatis buat inDrive</h3>
<p align="center">
  Biar nggak capek mantengin dan milihin order satu-satu. Tinggal atur kriteria, nyalain, dan biarkan ModeMager yang nyaring order sesuai mau kamu.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square" />
</p>

---

## Apa aja fiturnya?

- **Filter Order Lengkap**
  - **Tarif:** Atur batas minimal & maksimal harga (default Rp8.000 – Rp13.000).
  - **Jarak Jemput:** Batasi jarak jemput maksimal (default 2 km).
  - **Rating Penumpang:** Tolak penumpang dengan rating di bawah batas (default 4.80).
  - **Order Kurir:** Bisa pilih mau terima order kurir atau penumpang aja.
- **Aksi Otomatis**
  - **Auto Terima / Auto Tawar Tertinggi:** Otomatis klik terima atau tawar nominal tertinggi kalau order lolos semua filter.
  - **Auto Skip & Auto Refresh:** Geser otomatis order yang ditolak dan refresh daftar order tiap 1–2 detik.
  - **Auto Navigasi Motor:** Otomatis pindahin mode rute Google Maps dari mobil ke motor pas buka navigasi.
- **Zona Peta & Mode Pulang (Basecamp)**
  - **Whitelist & Blacklist Peta/Kata Kunci:** Pilih area tujuan yang mau diambil atau dihindari langsung di peta atau lewat daftar wilayah.
  - **Mode Pulang:** Kunci tujuan ke radius titik pulang/basecamp kamu pas lagi mau arah balik.
- **Panel Melayang (HUD)**
  - Kontrol cepat (`START`/`STOP`, status, info filter aktif, dan toggle Mode Pulang) langsung di atas layar inDrive. Kalau panelnya ditutup (`✕`), tinggal `STOP` lalu `START` lagi buat memunculkannya kembali.
- **Perlindungan Akun**
  - **Anti-Deteksi (Humanize):** Sentuhan & jeda dibuat lebih natural seperti tangan manusia.
  - **Auto Jeda 5 Menit:** Otomatis berhenti sementara 5 menit kalau muncul peringatan dari inDrive.

---

## Cara Pakai

1. Download dan install [`released/ModeMager-ID.apk`](released/ModeMager-ID.apk) di HP Android (minimal Android 8.0).
2. Buka ModeMager dan login dengan akun kamu.
3. Aktifkan izin **Aksesibilitas** dan **Tampil di atas aplikasi lain** (Overlay).
4. Atur filter order, zona peta, atau mode pulang sesuai kebutuhan.
5. Tekan **START** lalu buka aplikasi **inDrive**.

> **Tips pengguna Xiaomi/MIUI:** Kalau service sering mati sendiri di background, aktifkan *Autostart* dan matikan pembatasan baterai untuk ModeMager di pengaturan HP.

---

## Cara Kerja Singkat

1. **Baca Layar:** Accessibility Service memantau daftar/kartu order yang muncul di inDrive.
2. **Cek Filter:** Harga, jarak jemput, rating, jenis order, dan alamat tujuan dicek sesuai aturan kamu.
3. **Ambil Tindakan:** Kalau cocok (`PASSED`), sistem langsung proses terima/tawar. Kalau nggak cocok (`REJECTED`), dilewati atau di-skip otomatis.

---

## Build dari Source (Buat Developer)

Butuh **JDK 17**, **Gradle 8.7**, dan **Android SDK 34**:

```bash
git clone https://github.com/wr4ma/ModeMager-ID.git
cd ModeMager-ID
gradle assembleDebug
```

Hasil APK ada di `app/build/outputs/apk/debug/app-debug.apk`. Repo ini juga sudah pakai GitHub Actions ([`.github/workflows/build.yml`](.github/workflows/build.yml)) untuk auto-build ke folder `released/`.

---

## Catatan

ModeMager ID adalah proyek independen dan tidak berafiliasi dengan inDrive. Gunakan secara bijak dan pahami risiko serta aturan platform yang berlaku sebelum mengaktifkan fitur otomatisasi.
