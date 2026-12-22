package modeMagerID.i3arc.net.ui.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import modeMagerID.i3arc.net.auth.AuthManager
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.SegmentedControl
import modeMagerID.i3arc.net.ui.components.StatusDot
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.ui.theme.ThemeMode
import modeMagerID.i3arc.net.update.AppUpdateManager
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
import modeMagerID.i3arc.net.viewmodel.MainViewModel

private const val APP_NAME = "ModeMager"
private const val APP_DEVELOPER = "wr4ma"
private const val APP_VERSION = "1.3.20"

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
    var confirmLogout by remember { mutableStateOf(false) }
    var debugTab by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val updateState by AppUpdateManager.state.collectAsState()
    val session = AuthManager.session
    val isLord = AuthManager.isLord

    val installedVer = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: APP_VERSION
        } catch (_: Exception) {
            APP_VERSION
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = ">_ PENGATURAN",
            color = c.accent,
            fontSize = 19.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )

        if (session != null) {
            AppCard(padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionTitle("Akun Aktif")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "User: ${session.user}",
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        val expLabel = if (session.expireDate.isBlank()) "Lifetime" else session.expireDate
                        Text(
                            text = "Masa aktif: $expLabel",
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.error.copy(alpha = 0.14f))
                            .border(1.dp, c.error.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .clickable { confirmLogout = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "KELUAR",
                            color = c.error,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        AppCard(padding = 12.dp) {
            SectionTitle("Tampilan")
            Spacer(Modifier.height(8.dp))
            val modes = listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM)
            SegmentedControl(
                options = listOf("Dark", "Light", "System"),
                selected = modes.indexOf(s.themeMode).coerceAtLeast(0),
                onSelect = { i -> vm.updateSettings { st -> st.copy(themeMode = modes[i]) } }
            )
            Spacer(Modifier.height(8.dp))
            LineDivider()
            Spacer(Modifier.height(2.dp))
            ToggleRow(
                title = "Panel melayang HUD",
                info = "Menampilkan panel kontrol cepat mengambang di atas layar aplikasi inDrive.",
                checked = s.floatingPanel,
                onChange = { on ->
                    vm.updateSettings { st -> st.copy(floatingPanel = on) }
                    if (on) FloatingPanel.show(context) else FloatingPanel.hide(context)
                }
            )
        }

        AppCard(padding = 12.dp) {
            SectionTitle("Izin Sistem")
            Spacer(Modifier.height(6.dp))
            CompactActionRow(
                label = "Aksesibilitas",
                ok = accessibilityOn,
                statusText = if (accessibilityOn) "AKTIF" else "MATI",
                buttonText = "Atur",
                onClick = { openAccessibilitySettings(context) }
            )
            LineDivider()
            CompactActionRow(
                label = "Tampil di atas app",
                ok = overlayOn,
                statusText = if (overlayOn) "AKTIF" else "MATI",
                buttonText = "Atur",
                onClick = { openOverlaySettings(context) }
            )
            LineDivider()
            CompactActionRow(
                label = "Bebas baterai",
                ok = batteryOk,
                statusText = if (batteryOk) "AKTIF" else "MATI",
                buttonText = "Atur",
                onClick = { requestIgnoreBatteryOptimizations(context) }
            )
        }

        AppCard(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(
                    text = if (miui) "Anti-mati (MIUI / HyperOS)" else "Anti-mati",
                    info = "Kunci aplikasi di Recent Apps dan aktifkan izin latar belakang agar service aksesibilitas tidak dimatikan sistem."
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (secureOk) "[AUTO-HEAL]" else "[OPSIONAL]",
                    color = if (secureOk) c.success else c.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            if (miui) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniChipButton(
                        text = "Autostart",
                        onClick = { openMiuiAutostart(context) },
                        modifier = Modifier.weight(1f)
                    )
                    MiniChipButton(
                        text = "Hemat Baterai",
                        onClick = { openMiuiBatteryConfig(context) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniChipButton(
                        text = "Izin Pop-up",
                        onClick = { openMiuiPermissionEditor(context) },
                        modifier = Modifier.weight(1f)
                    )
                    MiniChipButton(
                        text = "Info Aplikasi",
                        onClick = { openAppDetails(context) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            LineDivider()
            Spacer(Modifier.height(6.dp))
            CompactActionRow(
                label = "Auto-pulihkan (ADB)",
                ok = secureOk,
                statusText = if (secureOk) "SIAP" else "BELUM",
                buttonText = if (secureOk) "Tersalin" else "Salin ADB",
                onClick = {
                    clipboard.setText(AnnotatedString(adbGrantCommand(context)))
                    Toast.makeText(context, "Perintah ADB disalin", Toast.LENGTH_SHORT).show()
                }
            )
            if (!secureOk) {
                Text(
                    text = adbGrantCommand(context),
                    color = c.cyan,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.surface2, RoundedCornerShape(6.dp))
                        .border(1.dp, c.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        if (isLord) {
            AppCard(padding = 12.dp) {
                ToggleRow(
                    title = "Mode Debug & Node Inspector",
                    info = "Merekam trace filter order dan struktur hierarki node layar inDrive saat Mode Debug aktif.",
                    checked = s.debugMode,
                    badge = if (s.debugMode) "ON" else null,
                    onChange = { on -> vm.updateSettings { st -> st.copy(debugMode = on) } }
                )
                AnimatedVisibility(
                    visible = s.debugMode,
                    enter = expandVertically(tween(140)) + fadeIn(tween(140)),
                    exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
                ) {
                    val activeDump = if (debugTab == 0) {
                        AppRepository.lastOrderDebugDump
                    } else {
                        AppRepository.lastScreenDebugDump
                    }
                    Column {
                        Spacer(Modifier.height(6.dp))
                        SegmentedControl(
                            options = listOf("Order Terakhir", "Node Inspector"),
                            selected = debugTab,
                            onSelect = { debugTab = it }
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 100.dp, max = 220.dp)
                                .background(c.surface2, RoundedCornerShape(6.dp))
                                .border(1.dp, c.border, RoundedCornerShape(6.dp))
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            Text(
                                text = activeDump,
                                color = c.textPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(
                                text = "Salin Debug",
                                onClick = {
                                    clipboard.setText(AnnotatedString(activeDump))
                                    Toast.makeText(context, "Teks debug disalin", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1.4f)
                            )
                            SecondaryButton(
                                text = "Hapus",
                                onClick = {
                                    AppRepository.clearDebugDump()
                                    Toast.makeText(context, "Log debug dihapus", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }
            }
        }

        AppCard(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionTitle("$APP_NAME // v$installedVer")
                    Text(
                        text = "by $APP_DEVELOPER · ${updateState.statusText}",
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (updateState.hasUpdate) {
                    PrimaryButton(
                        text = "Update v${updateState.latestVersion}",
                        onClick = { AppUpdateManager.openDialog() },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    SecondaryButton(
                        text = if (updateState.isChecking) "Mengecek..." else "Cek Update",
                        enabled = !updateState.isChecking,
                        onClick = {
                            scope.launch {
                                AppUpdateManager.checkForUpdate(context, manual = true)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                SecondaryButton(
                    text = "Reset Filter",
                    onClick = { confirmReset = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text(
            text = "Pembacaan layar diproses lokal di perangkat untuk menjaga kecepatan dan privasi.",
            color = c.textSecondary,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Keluar akun?", fontFamily = FontFamily.Monospace) },
            text = { Text("Monitoring otomatis akan dihentikan hingga Anda login kembali.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    AuthManager.logout(context)
                }) {
                    Text("KELUAR", color = c.error, fontFamily = FontFamily.Monospace)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text("BATAL", color = c.textPrimary, fontFamily = FontFamily.Monospace)
                }
            }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Reset konfigurasi?", fontFamily = FontFamily.Monospace) },
            text = { Text("Semua filter dan tema kembali ke nilai awal.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.resetSettings()
                    confirmReset = false
                }) {
                    Text("RESET", color = c.error, fontFamily = FontFamily.Monospace)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("BATAL", color = c.textPrimary, fontFamily = FontFamily.Monospace)
                }
            }
        )
    }
}

@Composable
private fun CompactActionRow(
    label: String,
    ok: Boolean,
    statusText: String,
    buttonText: String,
    onClick: () -> Unit
) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(if (ok) c.success else c.error)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = statusText,
                color = if (ok) c.success else c.textSecondary,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(c.surface2)
                .border(1.dp, c.border, RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = buttonText,
                color = c.cyan,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MiniChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ModeTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(c.surface2)
            .border(1.dp, c.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(PaddingValues(horizontal = 10.dp, vertical = 8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = c.textPrimary,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
