package modeMagerID.i3arc.net.ui.dashboard

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import modeMagerID.i3arc.net.auth.AuthManager
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.HomeZone
import modeMagerID.i3arc.net.data.MapZone
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.CompactDecimalField
import modeMagerID.i3arc.net.ui.components.CompactMetersField
import modeMagerID.i3arc.net.ui.components.CompactMoneyField
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.StatusDot
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah
import modeMagerID.i3arc.net.ui.map.MapRadiusPickerDialog
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.isAccessibilityEnabled
import modeMagerID.i3arc.net.util.openAccessibilitySettings
import modeMagerID.i3arc.net.util.openOverlaySettings
import modeMagerID.i3arc.net.viewmodel.MainViewModel

@Composable
fun DashboardScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val c = ModeTheme.colors
    val context = LocalContext.current
    val tick = vm.resumeTick
    val accessibilityOn = remember(tick) { isAccessibilityEnabled(context) }
    val overlayOn = remember(tick) { canDrawOverlay(context) }
    val serviceReady = accessibilityOn && vm.serviceConnected
    val s = vm.settings
    val cooldownSec = AppRepository.remainingCooldownSec()
    val session = AuthManager.session

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmLogout by remember { mutableStateOf(false) }

    var showWhitelistMapPicker by remember { mutableStateOf(false) }
    var showBlacklistMapPicker by remember { mutableStateOf(false) }
    var showHomeMapPicker by remember { mutableStateOf(false) }
    var showKeywordPicker by remember { mutableStateOf(false) }
    var showBlacklistPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            if (AuthManager.checkLocalExpiry(context)) break
            delay(1000L)
        }
    }

    val installedVer = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.3"
        } catch (_: Exception) {
            "1.3"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ">_ ",
                        color = c.cyan,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "MODEMAGER",
                        color = c.accent,
                        fontSize = 20.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Text(
                    text = "INDRIVE_TERM // v$installedVer",
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp
                )
            }

            if (session != null) {
                val remainingLabel = remember(session.expireDate, nowMs) {
                    AuthManager.formatRemainingTime(session.expireDate, nowMs)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.surface2)
                            .border(1.dp, c.cyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "${session.user} | ${session.role}",
                            color = c.cyan,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = remainingLabel,
                            color = if (remainingLabel == "Lifetime") c.success else c.textSecondary,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.error.copy(alpha = 0.14f))
                            .border(1.dp, c.error.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .clickable { confirmLogout = true }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = c.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        AppCard(padding = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(
                    label = "OVERLAY",
                    ok = overlayOn,
                    onClick = { openOverlaySettings(context) },
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    label = "MONITOR",
                    ok = serviceReady,
                    onClick = { openAccessibilitySettings(context) },
                    modifier = Modifier.weight(1f)
                )
            }
            if (!serviceReady) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (!accessibilityOn) {
                        "! Aktifkan layanan aksesibilitas ModeMager untuk memulai."
                    } else {
                        "! Aksesibilitas aktif namun service terputus. Matikan lalu hidupkan lagi."
                    },
                    color = c.error,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (cooldownSec > 0) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.warning.copy(alpha = 0.14f))
                        .border(1.dp, c.warning.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val m = cooldownSec / 60
                    val sec = cooldownSec % 60
                    Text(
                        text = "JEDA ANTI-DETEKSI: ${m}m ${sec}d",
                        color = c.warning,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "[LANJUT]",
                        color = c.accent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { AppRepository.clearAntiDetectCooldown() }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val active = vm.monitoring
                if (active) {
                    SecondaryButton(
                        text = "STOP",
                        onClick = { vm.setMonitoring(false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    )
                } else {
                    PrimaryButton(
                        text = "START",
                        enabled = accessibilityOn,
                        onClick = {
                            vm.setMonitoring(true)
                            if (s.floatingPanel) FloatingPanel.show(context)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    )
                }
                SecondaryButton(
                    text = "Buka inDrive",
                    onClick = { openInDrive(context) },
                    modifier = Modifier
                        .weight(1.25f)
                        .height(46.dp)
                )
            }
        }

        AppCard(padding = 12.dp) {
            SectionTitle("Aksi Order")
            Spacer(Modifier.height(4.dp))
            ToggleRow(
                title = "Auto terima order",
                info = "Otomatis membuka dan mengklik tombol Terima pada order yang lolos semua filter aktif.",
                checked = s.autoAuction,
                badge = if (s.autoAuction) "ON" else null,
                onChange = { on ->
                    vm.updateSettings { st ->
                        st.copy(
                            autoAuction = on,
                            autoOfferHighest = if (on) false else st.autoOfferHighest
                        )
                    }
                }
            )
            LineDivider()
            ToggleRow(
                title = "Auto tawar tertinggi",
                info = "Otomatis memilih nominal penawaran tertinggi yang tersedia di panel order lalu menekan Tawarkan.",
                checked = s.autoOfferHighest,
                badge = if (s.autoOfferHighest) "MAX" else null,
                onChange = { on ->
                    vm.updateSettings { st ->
                        st.copy(
                            autoOfferHighest = on,
                            autoAuction = if (on) false else st.autoAuction
                        )
                    }
                }
            )
            LineDivider()
            ToggleRow(
                title = "Terima order Kurir",
                info = "Mengizinkan pemrosesan order pengiriman barang/kurir selain order penumpang reguler.",
                checked = s.autoCourier,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoCourier = on) } }
            )
            LineDivider()
            ToggleRow(
                title = "Auto skip order ditolak",
                info = "Menggeser/menyembunyikan order yang tidak memenuhi filter agar daftar order tetap bersih.",
                checked = s.autoSkipOrder,
                badge = if (s.autoSkipOrder) "SKIP" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoSkipOrder = on) } }
            )
            LineDivider()
            ToggleRow(
                title = "Auto refresh daftar order",
                info = "Melakukan pull-to-refresh otomatis setiap 1–2 detik saat berada di daftar order inDrive agar order baru cepat masuk.",
                checked = s.autoRefreshOrder,
                badge = if (s.autoRefreshOrder) "1-2s" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoRefreshOrder = on) } }
            )
        }

        AppCard(padding = 12.dp) {
            SectionTitle("Perlindungan Akun")
            Spacer(Modifier.height(4.dp))
            ToggleRow(
                title = "Anti-Deteksi (Humanize)",
                info = "Menambahkan jeda reaksi manusiawi, variasi koordinat sentuhan acak, dan lengkungan geser alami.",
                checked = s.humanizeInput,
                badge = if (s.humanizeInput) "AMAN" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(humanizeInput = on) } }
            )
            LineDivider()
            ToggleRow(
                title = "Auto jeda 5 menit saat peringatan",
                info = "Jika inDrive menampilkan popup peringatan auto-clicker, tombol Tutup diklik otomatis dan robot berhenti selama 5 menit.",
                checked = s.autoCooldownOnWarning,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoCooldownOnWarning = on) } }
            )
        }

        AppCard(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(
                    text = "Mode Pulang (Basecamp)",
                    info = "Mengutamakan order yang tujuan akhirnya mengarah ke radius titik pulang/basecamp Anda."
                )
                Spacer(Modifier.weight(1f))
                if (s.homeModeActive && s.homeZone.configured) {
                    Text(
                        text = "[AKTIF]",
                        color = c.cyan,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            ToggleRow(
                title = "Aktifkan Mode Pulang",
                info = "Menggantikan whitelist tujuan sementara dengan zona basecamp pulang.",
                checked = s.homeModeActive,
                badge = if (s.homeModeActive && s.homeZone.configured) formatMeters(s.homeZone.radiusM) else null,
                onChange = { on ->
                    if (on && !s.homeZone.configured) {
                        showHomeMapPicker = true
                    } else {
                        vm.updateSettings { st ->
                            st.copy(
                                homeModeActive = on,
                                homeZone = st.homeZone.copy(enabled = on)
                            )
                        }
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            ZoneActionRow(
                configured = s.homeZone.configured,
                summary = if (s.homeZone.configured) {
                    "${s.homeZone.label} · ${formatMeters(s.homeZone.radiusM)}"
                } else {
                    "Titik pulang belum diatur"
                },
                accentColor = c.cyan,
                onClick = { showHomeMapPicker = true }
            )
        }

        AppCard(padding = 12.dp) {
            SectionTitle("Filter Order")
            Spacer(Modifier.height(4.dp))

            ToggleRow(
                title = "Filter tarif",
                info = "Hanya menerima order dengan tarif di antara batas minimal dan maksimal.",
                checked = s.priceFilter,
                badge = if (s.priceFilter) "${formatRupiah(s.minPrice)}–${formatRupiah(s.maxPrice)}" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(priceFilter = on) } }
            )
            if (s.priceFilter) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                ) {
                    CompactMoneyField(
                        label = "Min (Rp)",
                        value = s.minPrice,
                        onValue = { v -> vm.updateSettings { st -> st.copy(minPrice = v) } },
                        modifier = Modifier.weight(1f)
                    )
                    CompactMoneyField(
                        label = "Max (Rp)",
                        value = s.maxPrice,
                        onValue = { v -> vm.updateSettings { st -> st.copy(maxPrice = v) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LineDivider()

            ToggleRow(
                title = "Jarak jemput maksimal",
                info = "Menolak order apabila jarak lokasi penjemputan dari posisi Anda melebihi batas.",
                checked = s.distanceFilter,
                badge = if (s.distanceFilter) "≤ ${formatMeters(s.maxDistanceM)}" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(distanceFilter = on) } }
            )
            if (s.distanceFilter) {
                Box(modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)) {
                    CompactMetersField(
                        label = "Jarak maks",
                        meters = s.maxDistanceM,
                        onMeters = { m -> vm.updateSettings { st -> st.copy(maxDistanceM = m) } }
                    )
                }
            }

            LineDivider()

            ToggleRow(
                title = "Rating penumpang minimal",
                info = "Menolak order dari penumpang dengan rating di bawah nilai minimal.",
                checked = s.ratingFilter,
                badge = if (s.ratingFilter) "★ ${String.format("%.2f", s.minRating)}" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(ratingFilter = on) } }
            )
            if (s.ratingFilter) {
                Box(modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)) {
                    CompactDecimalField(
                        label = "Rating min (0 - 5)",
                        value = s.minRating,
                        onValue = { r -> vm.updateSettings { st -> st.copy(minRating = r) } }
                    )
                }
            }
        }

        AppCard(padding = 12.dp) {
            SectionTitle("Filter Lokasi & Zona Peta")
            Spacer(Modifier.height(4.dp))

            ToggleRow(
                title = "Whitelist zona peta",
                info = "Hanya menerima order yang tujuannya berada di dalam radius lingkaran peta terpilih.",
                checked = s.mapWhitelist.enabled,
                badge = if (s.mapWhitelist.enabled && s.mapWhitelist.configured) formatMeters(s.mapWhitelist.radiusM) else null,
                onChange = { on ->
                    if (on && !s.mapWhitelist.configured) {
                        showWhitelistMapPicker = true
                    } else {
                        vm.updateSettings { st -> st.copy(mapWhitelist = st.mapWhitelist.copy(enabled = on)) }
                    }
                }
            )
            if (s.mapWhitelist.enabled || s.mapWhitelist.configured) {
                Spacer(Modifier.height(4.dp))
                ZoneActionRow(
                    configured = s.mapWhitelist.configured,
                    summary = if (s.mapWhitelist.configured) {
                        "${s.mapWhitelist.label} · ${formatMeters(s.mapWhitelist.radiusM)}"
                    } else {
                        "Pilih titik & radius di peta"
                    },
                    accentColor = c.accent,
                    onClick = { showWhitelistMapPicker = true }
                )
                Spacer(Modifier.height(6.dp))
            }

            LineDivider()

            ToggleRow(
                title = "Blacklist zona peta",
                info = "Menolak otomatis semua order yang alamat tujuannya masuk ke dalam radius zona merah.",
                checked = s.mapBlacklist.enabled,
                badge = if (s.mapBlacklist.enabled && s.mapBlacklist.configured) formatMeters(s.mapBlacklist.radiusM) else null,
                onChange = { on ->
                    if (on && !s.mapBlacklist.configured) {
                        showBlacklistMapPicker = true
                    } else {
                        vm.updateSettings { st -> st.copy(mapBlacklist = st.mapBlacklist.copy(enabled = on)) }
                    }
                }
            )
            if (s.mapBlacklist.enabled || s.mapBlacklist.configured) {
                Spacer(Modifier.height(4.dp))
                ZoneActionRow(
                    configured = s.mapBlacklist.configured,
                    summary = if (s.mapBlacklist.configured) {
                        "${s.mapBlacklist.label} · ${formatMeters(s.mapBlacklist.radiusM)}"
                    } else {
                        "Pilih zona merah di peta"
                    },
                    accentColor = c.error,
                    onClick = { showBlacklistMapPicker = true }
                )
                Spacer(Modifier.height(6.dp))
            }

            LineDivider()

            val wlCount = AddressTemplates.count(s.addressKeyword)
            ToggleRow(
                title = "Whitelist kata kunci tujuan",
                info = "Hanya menerima order jika teks tujuan mengandung salah satu wilayah/kata kunci pilihan.",
                checked = s.addressFilter,
                badge = if (s.addressFilter && wlCount > 0) "$wlCount area" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(addressFilter = on) } }
            )
            if (s.addressFilter) {
                Spacer(Modifier.height(4.dp))
                ZoneActionRow(
                    configured = wlCount > 0,
                    summary = if (wlCount > 0) {
                        AddressTemplates.preview(s.addressKeyword)
                    } else {
                        "Pilih kata kunci area tujuan"
                    },
                    accentColor = c.accent,
                    onClick = { showKeywordPicker = true }
                )
                Spacer(Modifier.height(6.dp))
            }

            LineDivider()

            val blCount = AddressTemplates.count(s.addressBlacklist)
            ToggleRow(
                title = "Blacklist kata kunci tujuan",
                info = "Menolak otomatis order apabila teks tujuan mengandung kata kunci atau wilayah yang dihindari.",
                checked = s.addressBlacklistFilter,
                badge = if (s.addressBlacklistFilter && blCount > 0) "$blCount area" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(addressBlacklistFilter = on) } }
            )
            if (s.addressBlacklistFilter) {
                Spacer(Modifier.height(4.dp))
                ZoneActionRow(
                    configured = blCount > 0,
                    summary = if (blCount > 0) {
                        AddressTemplates.preview(s.addressBlacklist)
                    } else {
                        "Pilih kata kunci area hindari"
                    },
                    accentColor = c.error,
                    onClick = { showBlacklistPicker = true }
                )
            }
        }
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

    if (showWhitelistMapPicker) {
        MapRadiusPickerDialog(
            title = "Whitelist Zona Tujuan",
            subtitle = "Order dengan tujuan di dalam lingkaran ini akan diproses",
            accentColor = c.accent,
            initialZone = s.mapWhitelist,
            onDismiss = { showWhitelistMapPicker = false },
            onSave = { zone ->
                vm.updateSettings { st -> st.copy(mapWhitelist = zone.copy(enabled = true)) }
                showWhitelistMapPicker = false
            }
        )
    }

    if (showBlacklistMapPicker) {
        MapRadiusPickerDialog(
            title = "Blacklist Zona Merah",
            subtitle = "Order dengan tujuan di dalam lingkaran ini otomatis ditolak",
            accentColor = c.error,
            initialZone = s.mapBlacklist,
            onDismiss = { showBlacklistMapPicker = false },
            onSave = { zone ->
                vm.updateSettings { st -> st.copy(mapBlacklist = zone.copy(enabled = true)) }
                showBlacklistMapPicker = false
            }
        )
    }

    if (showHomeMapPicker) {
        val initialMap = MapZone(
            enabled = s.homeZone.enabled,
            latitude = s.homeZone.latitude,
            longitude = s.homeZone.longitude,
            radiusM = s.homeZone.radiusM,
            label = s.homeZone.label
        )
        MapRadiusPickerDialog(
            title = "Titik Basecamp Pulang",
            subtitle = "Order dengan tujuan di dalam radius ini diprioritaskan saat Mode Pulang aktif",
            accentColor = c.cyan,
            initialZone = initialMap,
            onDismiss = { showHomeMapPicker = false },
            onSave = { zone ->
                vm.updateSettings { st ->
                    st.copy(
                        homeModeActive = true,
                        homeZone = HomeZone(
                            enabled = true,
                            latitude = zone.latitude,
                            longitude = zone.longitude,
                            radiusM = zone.radiusM,
                            label = zone.label
                        )
                    )
                }
                showHomeMapPicker = false
            }
        )
    }

    if (showKeywordPicker) {
        AddressTemplatePickerDialog(
            title = "Whitelist Tujuan",
            subtitle = "Pilih wilayah atau tambah kata kunci manual",
            currentRaw = s.addressKeyword,
            onDismiss = { showKeywordPicker = false },
            onSave = { raw ->
                vm.updateSettings { st ->
                    st.copy(
                        addressKeyword = raw,
                        addressFilter = raw.isNotBlank()
                    )
                }
                showKeywordPicker = false
            }
        )
    }

    if (showBlacklistPicker) {
        AddressTemplatePickerDialog(
            title = "Blacklist Tujuan",
            subtitle = "Order ke wilayah terpilih otomatis ditolak",
            currentRaw = s.addressBlacklist,
            onDismiss = { showBlacklistPicker = false },
            onSave = { raw ->
                vm.updateSettings { st ->
                    st.copy(
                        addressBlacklist = raw,
                        addressBlacklistFilter = raw.isNotBlank()
                    )
                }
                showBlacklistPicker = false
            }
        )
    }
}

@Composable
private fun ZoneActionRow(
    configured: Boolean,
    summary: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(c.surface2)
            .border(1.dp, if (configured) accentColor.copy(alpha = 0.45f) else c.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = summary,
            color = if (configured) c.textPrimary else c.textSecondary,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (configured) "[UBAH]" else "[ATUR]",
            color = accentColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StatusChip(label: String, ok: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ModeTheme.colors
    val border = if (ok) c.success.copy(alpha = 0.5f) else c.error.copy(alpha = 0.55f)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(c.surface2)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(if (ok) c.success else c.error)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = c.textPrimary,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun openInDrive(context: android.content.Context) {
    val intent = context.packageManager.getLaunchIntentForPackage("sinet.startup.inDriver")
    if (intent != null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } else {
        Toast.makeText(context, "Aplikasi inDrive belum terpasang", Toast.LENGTH_SHORT).show()
    }
}
