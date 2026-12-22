package modeMagerID.i3arc.net.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.KeywordField
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.SegmentedControl
import modeMagerID.i3arc.net.ui.components.StatusLine
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.ui.theme.ThemeMode
import modeMagerID.i3arc.net.util.adbGrantCommand
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.hasSecureSettingsPermission
import modeMagerID.i3arc.net.util.isAccessibilityEnabled
import modeMagerID.i3arc.net.util.isIgnoringBatteryOptimizations
import modeMagerID.i3arc.net.util.isMiui
import modeMagerID.i3arc.net.util.openAccessibilitySettings
import modeMagerID.i3arc.net.util.openAppDetails
import modeMagerID.i3arc.net.util.openMiuiAutostart
import modeMagerID.i3arc.net.util.openMiuiBatteryConfig
import modeMagerID.i3arc.net.util.openMiuiPermissionEditor
import modeMagerID.i3arc.net.util.openOverlaySettings
import modeMagerID.i3arc.net.util.requestIgnoreBatteryOptimizations
import modeMagerID.i3arc.net.update.AppUpdateManager
import modeMagerID.i3arc.net.viewmodel.MainViewModel

private const val APP_NAME = "ModeMager - Indrive"
private const val APP_DEVELOPER = "wr4ma"
private const val APP_VERSION = "1.3.1"
private const val APP_DESCRIPTION =
    "Aplikasi pendamping untuk membantu pengguna memantau dan menyaring informasi permintaan order berdasarkan kriteria yang ditentukan."

@Composable
fun SettingsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val c = ModeTheme.colors
    val s = vm.settings
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tick = vm.resumeTick
    val accessibilityOn = remember(tick) { isAccessibilityEnabled(context) }
    val overlayOn = remember(tick) { canDrawOverlay(context) }
    val batteryOk = remember(tick) { isIgnoringBatteryOptimizations(context) }
    val secureOk = remember(tick) { hasSecureSettingsPermission(context) }
    val miui = remember { isMiui() }
    var confirmReset by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val updateState by AppUpdateManager.state.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Pengaturan",
            color = c.accent,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        // Tema
        AppCard {
            SectionTitle("Tema")
            Spacer(Modifier.height(12.dp))
            val modes = listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM)
            SegmentedControl(
                options = listOf("Dark", "Light", "System"),
                selected = modes.indexOf(s.themeMode).coerceAtLeast(0),
                onSelect = { i -> vm.updateSettings { st -> st.copy(themeMode = modes[i]) } }
            )
        }

        // Panel melayang
        AppCard {
            SectionTitle("Panel melayang")
            ToggleRow(
                title = "Tampilkan panel melayang",
                subtitle = "Status dan fitur aktif di atas inDrive (perlu izin Overlay)",
                checked = s.floatingPanel,
                onChange = { on ->
                    vm.updateSettings { st -> st.copy(floatingPanel = on) }
                    if (on) FloatingPanel.show(context) else FloatingPanel.hide(context)
                }
            )
            LineDivider()
            ToggleRow(
                title = "Saldo dan pendapatan",
                subtitle = "Tampilkan di panel (dibaca dari layar inDrive saat layarnya terbuka)",
                checked = s.showFinance,
                onChange = { on -> vm.updateSettings { st -> st.copy(showFinance = on) } }
            )
            Spacer(Modifier.height(8.dp))
            KeywordField(
                label = "Kata label saldo (pisahkan koma)",
                initial = s.balanceKeywords,
                enabled = s.showFinance,
                modifier = Modifier.fillMaxWidth(),
                onTextChange = { t -> vm.updateSettings { st -> st.copy(balanceKeywords = t) } }
            )
            Spacer(Modifier.height(8.dp))
            KeywordField(
                label = "Kata label pendapatan (pisahkan koma)",
                initial = s.earningsKeywords,
                enabled = s.showFinance,
                modifier = Modifier.fillMaxWidth(),
                onTextChange = { t -> vm.updateSettings { st -> st.copy(earningsKeywords = t) } }
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Hapus saldo & pendapatan tersimpan",
                onClick = {
                    vm.clearFinance()
                    Toast.makeText(context, "Dihapus. Buka tab Performa di inDrive untuk membaca ulang", Toast.LENGTH_LONG).show()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Jika angka tidak terbaca, buka Node Inspector di Home pada layar inDrive yang menampilkan saldo/pendapatan, lihat tulisan labelnya, lalu masukkan di sini.",
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }

        // Izin
        AppCard {
            SectionTitle("Izin")
            Spacer(Modifier.height(12.dp))
            StatusLine("Accessibility Service", accessibilityOn, "Aktif", "Belum aktif")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Buka pengaturan Aksesibilitas",
                onClick = { openAccessibilitySettings(context) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            LineDivider()
            Spacer(Modifier.height(14.dp))
            StatusLine("Tampil di atas aplikasi lain", overlayOn, "Diizinkan", "Belum diizinkan")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Buka pengaturan Overlay",
                onClick = { openOverlaySettings(context) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            LineDivider()
            Spacer(Modifier.height(14.dp))
            StatusLine("Bebas optimasi baterai", batteryOk, "Aktif", "Belum aktif")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Minta pengecualian baterai",
                onClick = { requestIgnoreBatteryOptimizations(context) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Anti-mati
        AppCard {
            SectionTitle(if (miui) "Anti-mati (Xiaomi / MIUI / HyperOS)" else "Anti-mati")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Saat aplikasi di-swipe dari Recent Apps, MIUI melakukan force-stop dan Android otomatis mematikan Accessibility Service. " +
                    "Agar tidak perlu install ulang, lakukan langkah berikut:",
                color = c.textSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))

            if (miui) {
                Step("1", "Autostart: aktifkan untuk ModeMager")
                SecondaryButton(
                    text = "Buka Autostart",
                    onClick = { openMiuiAutostart(context) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Step("2", "Hemat baterai: pilih \"Tanpa batasan\"")
                SecondaryButton(
                    text = "Buka Hemat Baterai",
                    onClick = { openMiuiBatteryConfig(context) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Step("3", "Izin lain: \"Tampilkan di layar kunci\" dan \"Tampilkan pop-up saat di latar belakang\"")
                SecondaryButton(
                    text = "Buka Izin Aplikasi",
                    onClick = { openMiuiPermissionEditor(context) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Step("4", "Kunci ModeMager di Recent Apps (tahan kartu aplikasi, ketuk ikon gembok) agar \"Clear all\" tidak mematikannya")
                Spacer(Modifier.height(10.dp))
                Step("5", "Jika tombol Aksesibilitas abu-abu: Info aplikasi > ⋮ > \"Izinkan pengaturan terbatas\"")
                SecondaryButton(
                    text = "Buka Info Aplikasi",
                    onClick = { openAppDetails(context) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                LineDivider()
                Spacer(Modifier.height(14.dp))
            }

            StatusLine("Auto-pulihkan service", secureOk, "Siap", "Belum diaktifkan")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Opsional tapi paling ampuh: beri izin sekali lewat komputer (USB debugging). " +
                    "Setelah itu service dinyalakan lagi otomatis setiap ModeMager dibuka, tanpa ke Pengaturan.",
                color = c.textSecondary,
                fontSize = 12.sp
            )
            if (!secureOk) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = adbGrantCommand(context),
                    color = c.textPrimary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surface2, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = "Salin perintah adb",
                    onClick = {
                        clipboard.setText(AnnotatedString(adbGrantCommand(context)))
                        Toast.makeText(context, "Perintah disalin", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Privasi
        AppCard {
            SectionTitle("Privasi")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Accessibility Service dipakai hanya untuk membaca teks di layar inDrive (harga, jarak, rating) agar bisa disaring. Overlay dipakai untuk panel melayang. Semua data tersimpan di perangkat ini. Tidak ada data yang dikirim ke server, tidak ada akun yang disimpan, dan inDrive tidak dimodifikasi.",
                color = c.textSecondary,
                fontSize = 13.sp
            )
        }

        // Reset
        AppCard {
            SectionTitle("Konfigurasi")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Reset konfigurasi",
                onClick = { confirmReset = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // About
        AppCard {
            SectionTitle("Tentang aplikasi")
            Spacer(Modifier.height(12.dp))
            InfoLine("Nama", APP_NAME)
            InfoLine("Developer", APP_DEVELOPER)
            val installedVer = remember {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: APP_VERSION
                } catch (_: Exception) {
                    APP_VERSION
                }
            }
            InfoLine("Versi", installedVer)
            InfoLine("Status update", updateState.statusText)
            Spacer(Modifier.height(10.dp))
            if (updateState.hasUpdate) {
                PrimaryButton(
                    text = "Update ke v${updateState.latestVersion}",
                    onClick = { AppUpdateManager.openDialog() },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                SecondaryButton(
                    text = if (updateState.isChecking) "Memeriksa pembaruan..." else "Cek Update",
                    enabled = !updateState.isChecking,
                    onClick = {
                        scope.launch {
                            AppUpdateManager.checkForUpdate(context, manual = true)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(text = APP_DESCRIPTION, color = c.textSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Reset konfigurasi?") },
            text = { Text("Semua filter dan tema kembali ke nilai awal.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetSettings()
                    confirmReset = false
                }) {
                    Text("Reset", color = c.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Batal", color = c.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun Step(number: String, text: String) {
    val c = ModeTheme.colors
    Row(modifier = Modifier.padding(bottom = 6.dp)) {
        Text(
            text = number + ".",
            color = c.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(text = text, color = c.textPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = c.textSecondary,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Text(text = value, color = c.textPrimary, fontSize = 14.sp)
    }
}
