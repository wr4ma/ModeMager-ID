package modeMagerID.i3arc.net.update

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.ui.theme.ModeTheme

data class ChangelogEntry(
    val version: Int,
    val title: String,
    val changes: List<String>
)

object ChangelogHistory {
    private const val PREFS_FILE = "modemager_settings"
    private const val KEY_LAST_SEEN_VERSION = "lastSeenChangelogVersion"

    val entries = listOf(
        ChangelogEntry(
            version = 67,
            title = "Rantai Permintaan Saat Order Aktif",
            changes = listOf(
                "Saat jendela lelang muncul di atas tampilan order yang sedang berjalan (rantai permintaan), Auto Terima dan Tawaran Tertinggi tetap aktif tanpa mengecek filter jarak jemput.",
                "Filter lain (harga, rating, min. orderan, jenis order, dan whitelist/blacklist alamat & peta) tetap berlaku normal."
            )
        ),
        ChangelogEntry(
            version = 66,
            title = "Optimasi Performa & Interval Refresh Alami",
            changes = listOf(
                "Menghapus layar & modul lama yang tidak terpakai (Riwayat, Pembukuan, Finance, dan dump berkala 4 detik) agar aplikasi lebih ringan.",
                "Mengoptimasi pembacaan node Accessibility menjadi 1x scan per jendela, caching fitur/baterai di panel melayang, dan efisiensi timer Dashboard.",
                "Membuat interval Auto Refresh Daftar lebih manusiawi (2.8–5.2 detik dengan jeda jeda istirahat berkala 5.5–9.5 detik)."
            )
        ),
        ChangelogEntry(
            version = 65,
            title = "Mode Kurir & Toggle Kriteria Penumpang",
            changes = listOf(
                "Menambahkan dropdown mode Normal / Tawaran Tertinggi pada Auto Terima Kurir.",
                "Mengubah 'Ikuti Kriteria Filter Penumpang' pada Filter Order Kurir menjadi toggle; saat aktif, filter kurir otomatis mengikuti kriteria penumpang dan opsi di bawahnya dinonaktifkan."
            )
        ),
        ChangelogEntry(
            version = 64,
            title = "Filter Khusus Kurir & Kartu Lipat",
            changes = listOf(
                "Menambahkan kartu Filter Order Kurir terpisah (tarif, jarak, rating/orderan) yang otomatis dipakai saat Auto Terima Kurir aktif.",
                "Menambahkan tombol 1x klik 'Ikuti Kriteria Filter Penumpang' pada Filter Order Kurir.",
                "Judul kartu filter kini bisa diklik untuk minimize/expand secara otomatis."
            )
        ),
        ChangelogEntry(
            version = 63,
            title = "Penyederhanaan Kartu Kontrol",
            changes = listOf(
                "Menghapus teks status duplikat pada kartu kontrol utama karena status layanan dan izin sudah tampil di kartu atas."
            )
        ),
        ChangelogEntry(
            version = 62,
            title = "Perapihan Kartu Status & Header",
            changes = listOf(
                "Menghilangkan logo di kiri atas dan memindahkan judul ModeMager ke sisi kiri.",
                "Merapikan kartu atas dengan pemisah garis vertikal: status layanan & izin aksesibilitas/overlay di kiri, serta nama, status, dan masa aktif akun di kanan."
            )
        ),
        ChangelogEntry(
            version = 61,
            title = "Tampilan Baru Lebih Simpel & Bersih",
            changes = listOf(
                "Perombakan tema gelap slate-teal minimalis dengan kartu membulat, tipografi bersih, dan switch modern.",
                "Navigasi bar atas yang ringkas dengan tombol Pengaturan di kanan atas (menggantikan tab bawah).",
                "Kartu status layanan dan kontrol Start/Stop kini lebih sederhana, rapi, dan mudah dibaca."
            )
        ),
        ChangelogEntry(
            version = 60,
            title = "Auto Tutup / Lewati Jendela Lelang Ditolak Filter",
            changes = listOf(
                "Saat jendela lelang muncul dan order tidak memenuhi filter (misalnya jarak jemput melebihi batas), robot otomatis mengklik tombol Lewati tawaran atau Tutup agar layar tidak stuck."
            )
        ),
        ChangelogEntry(
            version = 59,
            title = "Reinstall APK Lokal Tanpa Download Ulang",
            changes = listOf(
                "Fitur Reinstall Aplikasi kini menyalin langsung APK versi yang sedang terinstall dari penyimpanan lokal (tanpa perlu mengunduh ulang).",
                "Otomatis mengikuti versi terbaru setiap kali aplikasi di-update, dengan fallback unduh dari server hanya jika file lokal gagal dibaca."
            )
        ),
        ChangelogEntry(
            version = 58,
            title = "Auto Lewati Tawaran saat Jendela Lelang Stuck",
            changes = listOf(
                "Jika tombol Terima atau Tawarkan harga sudah diklik 3 kali tetapi jendela lelang belum tertutup (terutama pada order kurir), robot otomatis mengklik tombol Lewati tawaran.",
                "Memperpanjang kunci percobaan klik lelang menjadi 30 detik agar tidak mengulang klik Terima/Tawar terus-menerus."
            )
        ),
        ChangelogEntry(
            version = 57,
            title = "Filter Orderan Penumpang & Warna Visual Touch",
            changes = listOf(
                "Menambahkan filter minimal jumlah orderan penumpang (default 0) di samping rating minimal.",
                "Menambahkan pilihan warna visual klik & swipe di Pengaturan.",
                "Memperbarui label menu awal: Auto Terima Kurir, Auto Skip Order, dan menghilangkan label Aman pada Anti-Deteksi."
            )
        ),
        ChangelogEntry(
            version = 56,
            title = "Visual Klik Kontras Tinggi & Jejak Swipe",
            changes = listOf(
                "Mengubah warna indikator klik menjadi kontras tinggi (merah-magenta dengan outline putih & titik kuning) agar jelas di layar terang maupun gelap.",
                "Menambahkan visual jejak swipe otomatis untuk Auto Skip, Auto Refresh (tarik ke bawah), dan gulir layar."
            )
        ),
        ChangelogEntry(
            version = 54,
            title = "Perbaikan Visual Klik & Dokumentasi Handoff",
            changes = listOf(
                "Visual klik sekarang memakai Accessibility Overlay agar tetap tampil di atas aplikasi inDrive tanpa terblokir.",
                "Animasi riak visual klik digambar langsung dengan timer internal sehingga tetap muncul meski skala animasi sistem dimatikan."
            )
        ),
        ChangelogEntry(
            version = 52,
            title = "Visual Klik & Live Ping HUD",
            changes = listOf(
                "Menambahkan indikator visual klik otomatis dengan toggle Tampilkan visual klik di Pengaturan.",
                "Menambahkan indikator live Ping (ms) di sebelah status SYS:ONLINE pada Panel Melayang."
            )
        ),
        ChangelogEntry(
            version = 51,
            title = "Pemulihan Service Cepat",
            changes = listOf(
                "Menambahkan tombol Install ulang versi saat ini di Pengaturan untuk memulihkan service yang bermasalah."
            )
        ),
        ChangelogEntry(
            version = 50,
            title = "Penyederhanaan Navigasi",
            changes = listOf(
                "Menghapus mode Split Screen dan mode navigasi motor Google Maps agar alur utama lebih ringan."
            )
        ),
        ChangelogEntry(
            version = 49,
            title = "Fokus Layar Permintaan Transportasi",
            changes = listOf(
                "Membatasi Auto Refresh dan Auto Skip agar hanya berjalan di layar daftar Permintaan transportasi."
            )
        ),
        ChangelogEntry(
            version = 46,
            title = "Auto Navigasi Motor (Google Maps)",
            changes = listOf(
                "Menambahkan toggle Auto navigasi motor di Pengaturan untuk otomatis mengalihkan Google Maps dari mode Mobil ke Sepeda Motor saat membuka navigasi dari inDrive."
            )
        ),
        ChangelogEntry(
            version = 45,
            title = "Aturan Harga Tawaran Tertinggi",
            changes = listOf(
                "Pada mode Tawaran Tertinggi, order dengan harga di bawah Rp10.000 otomatis diterima dengan mode Normal (tanpa tawar tertinggi)."
            )
        ),
        ChangelogEntry(
            version = 44,
            title = "Perbaikan Splitscreen inDrive + Maps",
            changes = listOf(
                "Menunggu jendela inDrive aktif dan mengecil ke panel atas sebelum membuka Google Maps di panel bawah agar tidak tertumpuk saat cold-start."
            )
        ),
        ChangelogEntry(
            version = 43,
            title = "Opsi Splitscreen inDrive + Maps",
            changes = listOf(
                "Menambahkan dropdown Buka inDrive (Mode Normal / Splitscreen) di Pengaturan untuk otomatis membuka inDrive & Google Maps secara berdampingan."
            )
        ),
        ChangelogEntry(
            version = 42,
            title = "Anti-Deteksi Split Screen & Riwayat APK",
            changes = listOf(
                "Jeda anti-burst khusus Auto Skip agar tetap aman tanpa memperlambat klik order yang lolos filter.",
                "Micro-break ringan (2,4-3,5 detik sesekali) pada Auto Refresh agar pola tarikan lebih natural.",
                "Arsip otomatis hingga 3 versi APK lama di folder released tanpa merusak link update OTA.",
                "Dialog changelog otomatis menampilkan 3 versi terakhir saat pertama kali dibuka setelah update."
            )
        ),
        ChangelogEntry(
            version = 41,
            title = "Auto Terima Order Terpadu",
            changes = listOf(
                "Menggabungkan Auto Terima Order & Tawaran Tertinggi menjadi satu kontrol dengan dropdown Normal / Tawaran Tertinggi."
            )
        ),
        ChangelogEntry(
            version = 40,
            title = "Optimasi Inline-First & Fast-Path",
            changes = listOf(
                "Menambahkan Inline-First dan Fast-Path cache untuk mempercepat eksekusi order yang lolos filter."
            )
        ),
        ChangelogEntry(
            version = 39,
            title = "Pembaruan Tema & Ikon",
            changes = listOf(
                "Pembaruan ikon launcher bertema cyberpunk terminal."
            )
        )
    )

    fun recentThree(): List<ChangelogEntry> = entries.take(3)

    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt(KEY_LAST_SEEN_VERSION, -1)
        val current = AppUpdateManager.getInstalledVersionCode(context)
        return lastSeen < current
    }

    fun markSeen(context: Context) {
        val current = AppUpdateManager.getInstalledVersionCode(context)
        context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_SEEN_VERSION, current)
            .apply()
    }
}

@Composable
fun ChangelogHandler() {
    val context = LocalContext.current
    val updateState by AppUpdateManager.state.collectAsState()
    var show by remember { mutableStateOf(ChangelogHistory.shouldShow(context)) }
    val c = ModeTheme.colors

    if (show && !updateState.showDialog) {
        val recent = remember { ChangelogHistory.recentThree() }
        AlertDialog(
            onDismissRequest = {
                ChangelogHistory.markSeen(context)
                show = false
            },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = {
                Column {
                    Text(
                        text = "Apa yang Baru",
                        color = c.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ringkasan 3 versi terakhir",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recent.forEach { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surface2)
                                .border(1.dp, c.border, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "v${entry.version}",
                                    color = c.cyan,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(c.cyan.copy(alpha = 0.14f))
                                        .border(1.dp, c.cyan.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = entry.title,
                                    color = c.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            entry.changes.forEach { item ->
                                Text(
                                    text = "• $item",
                                    color = c.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.accent,
                        contentColor = c.background
                    ),
                    onClick = {
                        ChangelogHistory.markSeen(context)
                        show = false
                    }
                ) {
                    Text(
                        text = "Mengerti",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}
