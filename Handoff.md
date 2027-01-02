# Handoff Guide — ModeMager-ID

Dokumen ini menjadi panduan utama bagi setiap agent yang melanjutkan pengembangan repository **ModeMager-ID** agar memahami arsitektur proyek, alur build CI/CD (`build.yml`), dan aturan kerja yang berlaku.

---

## 1. Ringkasan Proyek
- **Nama Aplikasi**: ModeMager ID (`modeMagerID.i3arc.net`)
- **Fungsi**: Aplikasi Android pendamping untuk menyaring dan mengotomasi interaksi order pada aplikasi inDrive (`sinet.startup.inDriver`) menggunakan Android Accessibility Service.
- **Tech Stack**: Kotlin, Jetpack Compose, Material 3, Android SDK (`compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`), Gradle (`8.7` di CI), JDK 17.
- **Signing**: Build debug menggunakan keystore tetap `app/debug.keystore` (`signingConfigs.debugStable` di `app/build.gradle.kts`) agar update APK bisa langsung ditimpa tanpa uninstall.

---

## 2. Struktur Kode Utama (`app/src/main/java/modeMagerID/i3arc/net/`)
- **`accessibility/`**
  - `ModeMagerAccessibilityService.kt`: Service inti yang memantau window inDrive, membaca node, mengevaluasi order (`handleList`, `handleDetail`), melakukan tap (`performTap`), swipe (`swipeRight`), pull-to-refresh (`performPullToRefresh`), dan anti-deteksi cooldown.
  - `NodeReader.kt`, `OrderParser.kt`, `AddressExtractor.kt`, `FinanceParser.kt`: Utilitas parsing teks/node UI inDrive.
- **`service/`**
  - `FloatingPanelService.kt`: Overlay HUD mengambang (`TYPE_APPLICATION_OVERLAY`) berisi status `SYS:ONLINE`, live TCP ping, baterai, filter aktif, tombol `PULANG`, dan tombol `START`/`STOP`.
  - `TapIndicatorOverlay.kt`: Indikator visual titik klik otomatis. Menggunakan `TYPE_ACCESSIBILITY_OVERLAY` saat dipanggil dari `AccessibilityService` (dengan fallback `TYPE_APPLICATION_OVERLAY`) dan animasi berbasis `SystemClock.uptimeMillis()` + `postInvalidateOnAnimation()`.
- **`data/`**
  - `AppRepository.kt`, `AppSettings.kt`, `SettingsStore.kt`: State global dan persistensi `SharedPreferences`.
  - `Order.kt`, `Finance.kt`, `MapZone.kt`, `AddressTemplates.kt`: Model data order, zona peta, dan template alamat.
- **`filter/`**
  - `OrderFilterEngine.kt`, `GeoRadiusMatcher.kt`, `TextMatch.kt`: Mesin filter harga, jarak, rating, whitelist/blacklist alamat & peta, serta mode pulang.
- **`ui/`**
  - `dashboard/`, `settings/`, `history/`, `bookkeeping/`, `login/`, `splash/`, `components/`, `theme/`.
- **`update/` & `util/`**
  - `AppUpdateManager.kt`, `UpdateDialog.kt`, `ChangelogDialog.kt`: Pengecekan update APK dari repo (`released/Ver.wr` & `released/ModeMager-ID.apk`).
  - `SystemStatus.kt`: Helper izin sistem (Accessibility, Overlay, Battery Optimization, `WRITE_SECURE_SETTINGS` / `healAccessibility`, dan pintasan MIUI/HyperOS).

---

## 3. Alur Build & Release (`.github/workflows/build.yml`)
Workflow berjalan otomatis setiap ada **push ke branch `main`** (atau `workflow_dispatch`):

1. **Ekstrak `update.zip` (jika ada)**:
   - Jika ada file `update.zip` di root, workflow mengekstraknya (kecuali `.github/*`), menghapus `update.zip`, lalu commit & push dengan `[skip ci]`.
2. **Auto-Increment Versi (`released/Ver.wr`)**:
   - Membaca angka versi saat ini dari `released/Ver.wr` (default fallback `16` jika tidak valid), lalu menaikkannya `+1` (`next_ver`).
   - `app/build.gradle.kts` membaca `released/Ver.wr` untuk mengisi `versionCode = appVerCode` dan `versionName = "1.3.$appVerCode"`.
3. **Build APK**:
   - Menggunakan JDK 17 (Temurin) dan Gradle 8.7.
   - Menjalankan `gradle assembleDebug --no-daemon`.
4. **Simpan APK & Push ke `released/`**:
   - `released/ModeMager-ID.apk` yang lama diarsipkan menjadi `released/ModeMager-ID-v<prev_ver>.apk`.
   - APK hasil build baru disalin ke `released/ModeMager-ID.apk`.
   - Hanya **3 versi arsip `ModeMager-ID-v*.apk` terbaru** yang disimpan; versi lebih lama dihapus otomatis.
   - Workflow melakukan commit `"Release APK v<next_ver> [skip ci]"`, `git pull --rebase origin main`, lalu `git push`.
   - Workflow juga mengunggah artifact `ModeMager-debug-apk`.

---

## 4. Aturan Kerja untuk Agent
1. **Jangan Ubah Konfigurasi Build APK**:
   - **Dilarang** mengubah `.github/workflows/build.yml`, `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, maupun isi folder `released/` (`Ver.wr` dan `.apk`) kecuali user memintanya secara eksplisit.
2. **Wajib Catat Setiap Perubahan & Statusnya di `Handoff.md`**:
   - Setiap kali melakukan perubahan pada repository, agent **wajib** mencatatnya di bagian **5. Log Perubahan & Status** pada `Handoff.md` lengkap dengan tanggal, ringkasan perubahan, file yang diubah, dan statusnya (**Selesai** / **Belum Selesai**).
   - Jika ada pekerjaan yang tertunda atau gagal diverifikasi, tandai statusnya **Belum Selesai** dan jelaskan kendala serta langkah lanjutannya.
3. **Wajib Perbarui Changelog (`ChangelogDialog.kt`) Sebelum Push**:
   - Agar dialog **"Apa yang Baru"** selalu berubah di setiap update APK, cek angka versi saat ini di `released/Ver.wr` (**tanpa** mengubah isi `released/Ver.wr`).
   - Tambahkan `ChangelogEntry(version = <Ver.wr + 1>, title = "...", changes = listOf(...))` di urutan paling atas `ChangelogHistory.entries` pada `app/src/main/java/modeMagerID/i3arc/net/update/ChangelogDialog.kt` sebelum commit dan push.
   - Catat juga ringkasan perubahan tersebut di Bagian 5 `Handoff.md`.
4. **Otomatis Push ke `main`**:
   - Setiap selesai membuat perubahan yang diminta user, langsung commit dan push ke branch `main`.
   - **Jangan** tambahkan `[skip ci]` pada pesan commit perubahan kode agar GitHub Actions (`build.yml`) otomatis mem-build APK versi baru.
5. **Selalu `pull --rebase` Sebelum `push`**:
   - Karena GitHub Actions membuat commit release (`Release APK v... [skip ci]`) langsung ke `main` setelah setiap build, branch `main` di remote sering lebih maju 1 commit dari lokal. Selalu jalankan `git pull --rebase origin main` sebelum `git push`.
6. **Build Lokal di VM**:
   - Jika build lokal dengan `gradle assembleDebug --no-daemon` gagal karena rate-limit (`429 Too Many Requests`) dari Maven Central di environment VM, pastikan kode diperiksa dengan cermat lalu push ke `main` agar GitHub Actions yang menjalankan build resmi.

---

## 5. Log Perubahan & Status

| Tanggal | Perubahan | File Terkait | Status |
|---|---|---|---|
| 2026-12-28 | Perbaikan visual klik agar memakai `TYPE_ACCESSIBILITY_OVERLAY` (dengan fallback `TYPE_APPLICATION_OVERLAY`), `layoutInDisplayCutoutMode`, dan animasi `SystemClock.uptimeMillis()` + `postInvalidateOnAnimation()` yang tahan terhadap Animator scale `0x`. | `ModeMagerAccessibilityService.kt`, `TapIndicatorOverlay.kt`, `SettingsScreen.kt` | **Selesai** |
| 2026-12-28 | Pembuatan `Handoff.md` berisi arsitektur repo, alur `build.yml`, aturan larangan ubah build APK, aturan wajib catat status perubahan, dan aturan otomatis push ke `main`. | `Handoff.md` | **Selesai** |
| 2026-12-28 | Memperbarui `ChangelogHistory.entries` (v49–v54) di `ChangelogDialog.kt` dan menambahkan aturan wajib update changelog sebelum push ke `Handoff.md`. | `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-28 | Meningkatkan kontras visual klik (`#FF2E63` + outline putih + titik `#FFE600`, durasi 560ms) dan menambahkan visual jejak swipe (`showSwipe`) untuk Auto Skip, Auto Refresh, dan auto-scroll (`v56`). | `TapIndicatorOverlay.kt`, `ModeMagerAccessibilityService.kt`, `SettingsScreen.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-28 | Memperbarui label menu awal (`Auto Terima Kurir`, `Auto Skip Order`, hapus badge `AMAN`), menambahkan filter minimal orderan penumpang (`minReviews = 0` default), dan menambahkan pengaturan warna visual touch (`tapIndicatorColor`) di Pengaturan (`v57`). | `DashboardScreen.kt`, `OrderFilterEngine.kt`, `Components.kt`, `AppSettings.kt`, `SettingsStore.kt`, `SettingsScreen.kt`, `TapIndicatorOverlay.kt`, `FloatingPanelService.kt`, `ModeMagerAccessibilityService.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-29 | Menambahkan fallback klik otomatis tombol `Lewati tawaran` setelah 3x klik Terima/Tawarkan gagal menutup jendela lelang (mencegah stuck klik berulang pada order kurir) dan memperpanjang kunci `clickGate` menjadi 30 detik (`v58`). | `OrderParser.kt`, `ModeMagerAccessibilityService.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-29 | Mengubah fitur Reinstall APK agar membaca langsung APK yang sedang terinstall via `applicationInfo.sourceDir` tanpa download ulang (fallback ke GitHub jika gagal) serta memperbarui teks dialog Reinstall (`v59`). | `AppUpdateManager.kt`, `UpdateDialog.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-29 | Menambahkan auto-dismiss (`Lewati tawaran` / `Tutup`) pada jendela lelang saat order ditolak filter (termasuk jarak melebihi batas) agar layar tidak stuck (`v60`). | `ModeMagerAccessibilityService.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-29 | Perombakan UI menjadi lebih simpel & minimalis (tema dark slate-teal, top bar dengan ikon Pengaturan, kartu 20dp, switch pill modern, dan Dashboard 2-card hero) (`v61`). | `Color.kt`, `Components.kt`, `MainActivity.kt`, `DashboardScreen.kt`, `SettingsScreen.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-30 | Merapikan TopBar (hapus logo kiri, judul ModeMager rata kiri) dan Card 1 Dashboard (kiri: status layanan & izin aksesibilitas/overlay, garis vertikal, kanan: nama, status & masa aktif akun) (`v62`). | `MainActivity.kt`, `DashboardScreen.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-30 | Menghapus teks status duplikat (`Layanan Terhubung` & detail aksesibilitas/overlay) pada Card 2 Dashboard agar lebih ringkas (`v63`). | `DashboardScreen.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-31 | Menambahkan filter order spesifik untuk mode kurir (`courierPriceFilter`, `courierDistanceFilter`, `courierRatingFilter`) beserta tombol 1x klik ikuti filter penumpang, dan membuat judul kartu filter dapat diklik untuk minimize/expand (`v64`). | `AppSettings.kt`, `SettingsStore.kt`, `OrderFilterEngine.kt`, `ModeMagerAccessibilityService.kt`, `DashboardScreen.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2026-12-31 | Menambahkan dropdown `Normal` / `Tawaran Tertinggi` pada `Auto Terima Kurir` (`courierOfferHighest`) serta mengubah `Ikuti Kriteria Filter Penumpang` menjadi toggle (`courierFollowPassenger`) yang menonaktifkan (abu-abu gelap) opsi filter kurir di bawahnya saat aktif (`v65`). | `AppSettings.kt`, `SettingsStore.kt`, `Components.kt`, `DashboardScreen.kt`, `ModeMagerAccessibilityService.kt`, `FloatingPanelService.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2027-01-02 | Menghapus dead code (`HistoryScreen`, `BookkeepingScreen`, `Finance`, `FinanceParser`, `lastDump`/`orders`), optimasi single-pass `NodeReader.collect`, caching `FloatingPanelService` & timer `DashboardScreen`, serta interval Auto Refresh lebih manusiawi 2.8–5.2s + micro-break 5.5–9.5s (`v66`). | `ModeMagerAccessibilityService.kt`, `FloatingPanelService.kt`, `DashboardScreen.kt`, `AppRepository.kt`, `MainViewModel.kt`, `Components.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |
| 2027-01-02 | Mengabaikan filter jarak pada jendela lelang saat order aktif terdeteksi (rantai permintaan) agar Auto Terima dan Tawaran Tertinggi tetap berjalan tanpa cek jarak jemput (`v67`). | `ModeMagerAccessibilityService.kt`, `ChangelogDialog.kt`, `Handoff.md` | **Selesai** |

