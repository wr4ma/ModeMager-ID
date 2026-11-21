package modeMagerID.i3arc.net.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.StatusLine
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.ui.theme.ThemeMode
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.isAccessibilityEnabled
import modeMagerID.i3arc.net.util.isIgnoringBatteryOptimizations
import modeMagerID.i3arc.net.util.openAccessibilitySettings
import modeMagerID.i3arc.net.util.openOverlaySettings
import modeMagerID.i3arc.net.util.requestIgnoreBatteryOptimizations
import modeMagerID.i3arc.net.viewmodel.MainViewModel

private const val APP_NAME = "ModeMager - Indrive"
private const val APP_DEVELOPER = "wr4ma"
private const val APP_VERSION = "1.0.0"
private const val APP_DESCRIPTION =
    "Aplikasi pendamping untuk membantu pengguna memantau dan menyaring informasi permintaan order berdasarkan kriteria yang ditentukan."

@Composable
fun SettingsScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val c = ModeTheme.colors
    val s = vm.settings
    val context = LocalContext.current
    val tick = vm.resumeTick
    val accessibilityOn = remember(tick) { isAccessibilityEnabled(context) }
    val overlayOn = remember(tick) { canDrawOverlay(context) }
    val batteryOk = remember(tick) { isIgnoringBatteryOptimizations(context) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOption("Dark", s.themeMode == ThemeMode.DARK, Modifier.weight(1f)) {
                    vm.updateSettings { st -> st.copy(themeMode = ThemeMode.DARK) }
                }
                ThemeOption("Light", s.themeMode == ThemeMode.LIGHT, Modifier.weight(1f)) {
                    vm.updateSettings { st -> st.copy(themeMode = ThemeMode.LIGHT) }
                }
                ThemeOption("System", s.themeMode == ThemeMode.SYSTEM, Modifier.weight(1f)) {
                    vm.updateSettings { st -> st.copy(themeMode = ThemeMode.SYSTEM) }
                }
            }
        }

        // Panel melayang
        AppCard {
            SectionTitle("Panel melayang")
            ToggleRow(
                title = "Tampilkan panel melayang",
                subtitle = "Status dan daftar fitur aktif di atas inDrive (perlu izin Overlay)",
                checked = s.floatingPanel,
                onChange = { on ->
                    vm.updateSettings { st -> st.copy(floatingPanel = on) }
                    if (on) FloatingPanel.show(context) else FloatingPanel.hide(context)
                }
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
            Spacer(Modifier.height(16.dp))
            LineDivider()
            Spacer(Modifier.height(16.dp))
            StatusLine("Tampil di atas aplikasi lain", overlayOn, "Diizinkan", "Belum diizinkan")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Buka pengaturan Overlay",
                onClick = { openOverlaySettings(context) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            LineDivider()
            Spacer(Modifier.height(16.dp))
            StatusLine("Bebas optimasi baterai", batteryOk, "Aktif", "Belum aktif")
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "Minta pengecualian baterai",
                onClick = { requestIgnoreBatteryOptimizations(context) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Penting agar Accessibility Service tidak dimatikan sistem saat aplikasi ditutup/di-swipe. Di sebagian HP (misalnya Xiaomi/MIUI) masih perlu aktifkan juga \"Autostart\" dan \"No restrictions\" lewat aplikasi Keamanan bawaan HP.",
                color = c.textSecondary,
                fontSize = 12.sp
            )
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
            InfoLine("Versi", APP_VERSION)
            Spacer(Modifier.height(8.dp))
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
private fun ThemeOption(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        PrimaryButton(text = label, onClick = onClick, modifier = modifier)
    } else {
        SecondaryButton(text = label, onClick = onClick, modifier = modifier)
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
