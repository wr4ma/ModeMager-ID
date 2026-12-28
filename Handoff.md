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
1. **Otomatis Push ke `main`**:
   - Setiap selesai membuat perubahan yang diminta user, langsung commit dan push ke branch `main`.
   - **Jangan** tambahkan `[skip ci]` pada pesan commit perubahan kode agar GitHub Actions (`build.yml`) otomatis mem-build APK versi baru.
2. **Selalu `pull --rebase` Sebelum `push`**:
   - Karena GitHub Actions membuat commit release (`Release APK v... [skip ci]`) langsung ke `main` setelah setiap build, branch `main` di remote sering lebih maju 1 commit dari lokal. Selalu jalankan `git pull --rebase origin main` sebelum `git push`.
3. **Jangan Ubah `released/` Secara Manual**:
   - Jangan mengedit `released/Ver.wr` atau file `.apk` di `released/` secara manual kecuali user memintanya secara eksplisit. Biarkan `build.yml` yang mengelola versi dan file APK.
4. **Build Lokal di VM**:
   - Jika build lokal dengan `gradle assembleDebug --no-daemon` gagal karena rate-limit (`429 Too Many Requests`) dari Maven Central di environment VM, pastikan kode diperiksa dengan cermat lalu push ke `main` agar GitHub Actions yang menjalankan build resmi.

---

## 5. Catatan Perubahan Terakhir
- **Perbaikan Visual Klik (`TapIndicatorOverlay`)**:
  - `ModeMagerAccessibilityService.performTap()` sekarang mengirim konteks `this` (`AccessibilityService`) ke `TapIndicatorOverlay.show()`, bukan `applicationContext`.
  - `TapIndicatorOverlay` menggunakan `TYPE_ACCESSIBILITY_OVERLAY` saat dipanggil dari `AccessibilityService` (dengan fallback `TYPE_APPLICATION_OVERLAY` jika diperlukan) serta mengatur `layoutInDisplayCutoutMode`.
  - Animasi riak lingkaran & titik tengah digambar langsung di `onDraw()` menggunakan `SystemClock.uptimeMillis()` dan `postInvalidateOnAnimation()` dengan ukuran window `64dp`, sehingga tetap terlihat meski *Animator duration scale* di Opsi Pengembang dimatikan (`0x`) dan tidak terpotong batas window.
