package modeMagerID.i3arc.net.ui.dashboard

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.delay
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.MapZone
import modeMagerID.i3arc.net.data.MapZoneType
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AddressListEditor
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.MapRadiusPickerDialog
import modeMagerID.i3arc.net.ui.components.NumberField
import modeMagerID.i3arc.net.ui.components.PriceRangeInput
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.StatusChip
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.util.canDrawOverlay
import modeMagerID.i3arc.net.util.healAccessibility
import modeMagerID.i3arc.net.util.isAccessibilityEnabled
import modeMagerID.i3arc.net.util.openAccessibilitySettings
import modeMagerID.i3arc.net.util.openInDrive
import modeMagerID.i3arc.net.util.openOverlaySettings
import modeMagerID.i3arc.net.viewmodel.MainViewModel

@Composable
fun DashboardScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier
) {
    val c = ModeTheme.colors
    val s = vm.settings
    val context = LocalContext.current
    val tick = vm.resumeTick
    val accessibilityOn = remember(tick) { isAccessibilityEnabled(context) }
    val overlayOn = remember(tick) { canDrawOverlay(context) }
    val connected = vm.serviceConnected
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (_: Exception) {
            "?"
        }
    }

    var activeMapPicker by remember { mutableStateOf<MapZoneType?>(null) }

    var cooldownSec by remember { mutableIntStateOf(AppRepository.remainingCooldownSec()) }
    LaunchedEffect(AppRepository.antiDetectCooldownUntil) {
        while (true) {
            val rem = AppRepository.remainingCooldownSec()
            cooldownSec = rem
            if (rem <= 0) break
            delay(1000L)
        }
    }

    key(vm.resetCount) {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Terminal Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surface)
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            text = "INDRIVE_TERM // v$versionName",
                            color = c.textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = if (vm.monitoring && cooldownSec == 0) "[LIVE]" else "[IDLE]",
                        color = if (vm.monitoring && cooldownSec == 0) c.success else c.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.surface2)
                            .border(1.dp, c.border, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Kontrol utama
            item(key = "control") {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(
                            label = "Service",
                            ok = connected,
                            modifier = Modifier.weight(1f),
                            onClick = if (!connected) {
                                { openAccessibilitySettings(context) }
                            } else null
                        )
                        StatusChip(
                            label = "Overlay",
                            ok = overlayOn,
                            modifier = Modifier.weight(1f),
                            onClick = if (!overlayOn) {
                                { openOverlaySettings(context) }
                            } else null
                        )
                        StatusChip("Monitor", vm.monitoring && cooldownSec == 0, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(
                            text = if (vm.monitoring) "[ STOP ]" else "[ START ]",
                            onClick = {
                                if (vm.monitoring) {
                                    vm.updateMonitoring(false)
                                } else {
                                    vm.updateMonitoring(true)
                                    if (s.floatingPanel) FloatingPanel.show(context)
                                }
                            },
                            enabled = vm.monitoring || connected,
                            containerColor = if (vm.monitoring) c.error else null,
                            contentColor = if (vm.monitoring) Color.White else null,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(46.dp)
                        )
                        SecondaryButton(
                            text = "Buka inDrive",
                            onClick = {
                                if (s.floatingPanel) FloatingPanel.show(context)
                                if (!openInDrive(context)) {
                                    Toast.makeText(context, "inDrive tidak ditemukan", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = cooldownSec > 0,
                        enter = expandVertically(tween(140)) + fadeIn(tween(140)),
                        exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
                    ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            val m = cooldownSec / 60
                            val sec = cooldownSec % 60
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Jeda anti-deteksi aktif (%d:%02d) karena peringatan inDrive terdeteksi.",
                                    m, sec
                                ),
                                color = c.error,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(
                                text = "Akhiri Jeda Sekarang",
                                onClick = {
                                    AppRepository.clearAntiDetectCooldown()
                                    cooldownSec = 0
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = !connected,
                        enter = expandVertically(tween(140)) + fadeIn(tween(140)),
                        exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
                    ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (accessibilityOn) {
                                    "Service tercatat aktif tapi belum terhubung. Ketuk Pulihkan, atau matikan lalu nyalakan lagi di Aksesibilitas."
                                } else {
                                    "Service belum aktif (biasanya setelah force-stop / swipe dari Recent Apps). Aktifkan kembali."
                                },
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            PrimaryButton(
                                text = "Pulihkan Service",
                                onClick = {
                                    val ok = healAccessibility(context, restartIfZombie = true)
                                    if (!ok) openAccessibilitySettings(context)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            )
                        }
                    }
                    if (!overlayOn) {
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            text = "Aktifkan Overlay",
                            onClick = { openOverlaySettings(context) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Telemetry Stats
            item(key = "stats") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("SCAN", vm.total, c.cyan, Modifier.weight(1f))
                    StatCard("PASS", vm.passedCount, c.success, Modifier.weight(1f))
                    StatCard("DROP", vm.rejectedCount, c.error, Modifier.weight(1f))
                }
            }

            // Aksi otomatis
            item(key = "actions") {
                AppCard {
                    SectionTitle("Aksi Otomatis")
                    Spacer(Modifier.height(2.dp))
                    ToggleRow(
                        title = "Auto Terima Order",
                        info = "Otomatis klik tombol terima saat jendela order inDrive muncul dan lolos semua kriteria filter.",
                        checked = s.autoAuction,
                        onChange = { on ->
                            vm.updateSettings { st ->
                                if (on) st.copy(autoAuction = true, autoOfferHighest = false)
                                else st.copy(autoAuction = false)
                            }
                        }
                    )
                    LineDivider()
                    ToggleRow(
                        title = "Auto Tawar Tertinggi",
                        info = "Otomatis memilih dan menawar harga tertinggi yang tersedia pada kartu order (termasuk saat mode Split Screen).",
                        checked = s.autoOfferHighest,
                        onChange = { on ->
                            vm.updateSettings { st ->
                                if (on) st.copy(autoOfferHighest = true, autoAuction = false)
                                else st.copy(autoOfferHighest = false)
                            }
                        }
                    )
                    LineDivider()
                    ToggleRow(
                        title = "Auto Kurir",
                        info = "Mengizinkan order jenis kurir/pengiriman paket ikut diproses dan diterima otomatis.",
                        checked = s.autoCourier,
                        onChange = { on -> vm.updateSettings { st -> st.copy(autoCourier = on) } }
                    )
                    LineDivider()
                    ToggleRow(
                        title = "Auto Skip Order",
                        info = "Melakukan swipe ke kanan secara otomatis untuk melewati order yang tidak memenuhi kriteria filter.",
                        checked = s.autoSkipOrder,
                        onChange = { on -> vm.updateSettings { st -> st.copy(autoSkipOrder = on) } }
                    )
                }
            }

            // Anti-Deteksi
            item(key = "antidetect") {
                AppCard {
                    SectionTitle("Anti-Deteksi")
                    Spacer(Modifier.height(2.dp))
                    ToggleRow(
                        title = "Sentuhan & Jeda Alami",
                        info = "Mengacak koordinat sentuhan, menambahkan micro-drift jari, serta jeda reaksi alami agar perilaku menyerupai pengguna manusia.",
                        badge = if (s.humanizeInput) "AMAN" else null,
                        checked = s.humanizeInput,
                        onChange = { on -> vm.updateSettings { st -> st.copy(humanizeInput = on) } }
                    )
                    LineDivider()
                    ToggleRow(
                        title = "Auto-Jeda Saat Peringatan",
                        info = "Menutup dialog peringatan dan menghentikan otomatisasi sementara selama 5 menit jika sistem inDrive menampilkan peringatan.",
                        checked = s.autoCooldownOnWarning,
                        onChange = { on -> vm.updateSettings { st -> st.copy(autoCooldownOnWarning = on) } }
                    )
                }
            }

            // Filter Order (Harga, Jarak, Rating)
            item(key = "filters") {
                AppCard {
                    SectionTitle("Filter Order")
                    Spacer(Modifier.height(2.dp))
                    FilterBlock(
                        title = "Filter Harga",
                        info = "Menyaring order berdasarkan rentang tarif/ongkos minimum dan maksimum yang diinginkan.",
                        badge = if (s.priceFilter) formatRupiah(s.minPrice) + "–" + formatRupiah(s.maxPrice) else null,
                        checked = s.priceFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(priceFilter = on) } }
                    ) {
                        PriceRangeInput(
                            enabled = true,
                            minPrice = s.minPrice,
                            maxPrice = s.maxPrice,
                            onMinChange = { v -> vm.updateSettings { st -> st.copy(minPrice = v) } },
                            onMaxChange = { v -> vm.updateSettings { st -> st.copy(maxPrice = v) } }
                        )
                    }
                    LineDivider()
                    FilterBlock(
                        title = "Filter Jarak",
                        info = "Membatasi jarak penjemputan maksimum dari posisi Anda ke titik jemput penumpang.",
                        badge = if (s.distanceFilter) "≤ " + formatMeters(s.maxDistanceM) else null,
                        checked = s.distanceFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(distanceFilter = on) } }
                    ) {
                        NumberField(
                            label = "Jarak maksimum (meter)",
                            initial = s.maxDistanceM.toString(),
                            enabled = true,
                            decimal = false,
                            isError = false,
                            modifier = Modifier.fillMaxWidth(),
                            onTextChange = { t ->
                                val v = t.toIntOrNull() ?: 0
                                vm.updateSettings { st -> st.copy(maxDistanceM = v) }
                            }
                        )
                    }
                    LineDivider()
                    FilterBlock(
                        title = "Filter Rating",
                        info = "Menolak order dari penumpang yang memiliki rating di bawah batas minimum.",
                        badge = if (s.ratingFilter) "★ ≥ " + String.format(Locale.US, "%.2f", s.minRating) else null,
                        checked = s.ratingFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(ratingFilter = on) } }
                    ) {
                        NumberField(
                            label = "Rating minimum (0 - 5)",
                            initial = String.format(Locale.US, "%.2f", s.minRating),
                            enabled = true,
                            decimal = true,
                            isError = false,
                            modifier = Modifier.fillMaxWidth(),
                            onTextChange = { t ->
                                val v = (t.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceIn(0.0, 5.0)
                                vm.updateSettings { st -> st.copy(minRating = v) }
                            }
                        )
                    }
                }
            }

            // Filter Alamat & Zona Tujuan (Disatukan dalam 1 kotak termasuk Mode Pulang)
            item(key = "address_box") {
                AppCard {
                    SectionTitle(
                        text = "Filter Alamat & Zona",
                        info = "Hanya alamat tujuan yang diperiksa (alamat penjemputan diabaikan). Blacklist selalu diprioritaskan jika bentrok dengan whitelist."
                    )
                    Spacer(Modifier.height(2.dp))

                    // 1. Mode Arah Pulang (Basecamp)
                    FilterBlock(
                        title = "Mode Arah Pulang",
                        info = "Mengunci tujuan order hanya ke dalam radius titik basecamp pulang sambil tetap mempertahankan filter harga, jarak, dan rating.",
                        badge = if (s.homeModeActive) {
                            if (s.homeZone.configured) "PULANG · ${formatMeters(s.homeZone.radiusM)}" else "PULANG ON"
                        } else null,
                        checked = s.homeModeActive,
                        onChange = { on ->
                            if (on && !s.homeZone.configured) {
                                activeMapPicker = MapZoneType.HOME
                            } else {
                                vm.updateSettings { st ->
                                    st.copy(
                                        homeModeActive = on,
                                        homeZone = st.homeZone.copy(enabled = on)
                                    )
                                }
                            }
                        }
                    ) {
                        MapZoneSummaryBar(
                            zone = s.homeZone,
                            accentColor = c.accent,
                            buttonLabel = if (s.homeZone.configured) "Ubah Titik Pulang" else "Set Titik Basecamp",
                            onOpenMap = { activeMapPicker = MapZoneType.HOME }
                        )
                    }

                    LineDivider()

                    // 2. Whitelist Radius Peta
                    FilterBlock(
                        title = "Whitelist Radius Peta",
                        info = "Hanya menerima order dengan titik tujuan berada di dalam lingkaran radius peta yang ditentukan.",
                        badge = if (s.mapWhitelist.enabled && s.mapWhitelist.configured) {
                            formatMeters(s.mapWhitelist.radiusM)
                        } else null,
                        checked = s.mapWhitelist.enabled,
                        onChange = { on ->
                            if (on && !s.mapWhitelist.configured) {
                                activeMapPicker = MapZoneType.WHITELIST
                            } else {
                                vm.updateSettings { st ->
                                    st.copy(mapWhitelist = st.mapWhitelist.copy(enabled = on))
                                }
                            }
                        }
                    ) {
                        MapZoneSummaryBar(
                            zone = s.mapWhitelist,
                            accentColor = c.cyan,
                            buttonLabel = "Pilih Titik & Radius di Peta",
                            onOpenMap = { activeMapPicker = MapZoneType.WHITELIST }
                        )
                    }

                    LineDivider()

                    // 3. Blacklist Radius Peta
                    FilterBlock(
                        title = "Blacklist Radius Peta",
                        info = "Menolak otomatis order dengan titik tujuan berada di dalam lingkaran zona merah yang dihindari.",
                        badge = if (s.mapBlacklist.enabled && s.mapBlacklist.configured) {
                            formatMeters(s.mapBlacklist.radiusM)
                        } else null,
                        checked = s.mapBlacklist.enabled,
                        onChange = { on ->
                            if (on && !s.mapBlacklist.configured) {
                                activeMapPicker = MapZoneType.BLACKLIST
                            } else {
                                vm.updateSettings { st ->
                                    st.copy(mapBlacklist = st.mapBlacklist.copy(enabled = on))
                                }
                            }
                        }
                    ) {
                        MapZoneSummaryBar(
                            zone = s.mapBlacklist,
                            accentColor = c.error,
                            buttonLabel = "Pilih Titik & Radius di Peta",
                            onOpenMap = { activeMapPicker = MapZoneType.BLACKLIST }
                        )
                    }

                    LineDivider()

                    // 4. Whitelist Kata Kunci
                    FilterBlock(
                        title = "Whitelist Kata Kunci",
                        info = "Hanya menerima order yang alamat tujuannya mengandung salah satu kata kunci area yang didaftarkan.",
                        badge = if (s.addressFilter && s.addressKeyword.isNotBlank()) {
                            AddressTemplates.count(s.addressKeyword).toString() + " area"
                        } else null,
                        checked = s.addressFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(addressFilter = on) } }
                    ) {
                        AddressListEditor(
                            label = "Kata kunci whitelist (pisahkan koma)",
                            value = s.addressKeyword,
                            onValueChange = { t -> vm.updateSettings { st -> st.copy(addressKeyword = t) } }
                        )
                    }

                    LineDivider()

                    // 5. Blacklist Kata Kunci
                    FilterBlock(
                        title = "Blacklist Kata Kunci",
                        info = "Menolak order yang alamat tujuannya mengandung kata kunci area yang masuk daftar blokir.",
                        badge = if (s.addressBlacklistFilter && s.addressBlacklist.isNotBlank()) {
                            AddressTemplates.count(s.addressBlacklist).toString() + " area"
                        } else null,
                        checked = s.addressBlacklistFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(addressBlacklistFilter = on) } }
                    ) {
                        AddressListEditor(
                            label = "Kata kunci blacklist (pisahkan koma)",
                            value = s.addressBlacklist,
                            onValueChange = { t -> vm.updateSettings { st -> st.copy(addressBlacklist = t) } }
                        )
                    }
                }
            }
        }
    }

    activeMapPicker?.let { type ->
        val initial = when (type) {
            MapZoneType.WHITELIST -> s.mapWhitelist
            MapZoneType.BLACKLIST -> s.mapBlacklist
            MapZoneType.HOME -> s.homeZone
        }
        MapRadiusPickerDialog(
            zoneType = type,
            initialZone = initial,
            onDismiss = { activeMapPicker = null },
            onSave = { savedZone ->
                vm.updateSettings { st ->
                    when (type) {
                        MapZoneType.WHITELIST -> st.copy(mapWhitelist = savedZone)
                        MapZoneType.BLACKLIST -> st.copy(mapBlacklist = savedZone)
                        MapZoneType.HOME -> st.copy(homeZone = savedZone, homeModeActive = true)
                    }
                }
                activeMapPicker = null
                Toast.makeText(
                    context,
                    "${type.title} disimpan (${formatMeters(savedZone.radiusM)})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

@Composable
private fun MapZoneSummaryBar(
    zone: MapZone,
    accentColor: Color,
    buttonLabel: String,
    onOpenMap: () -> Unit
) {
    val c = ModeTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(c.surface2)
            .border(1.dp, c.border, RoundedCornerShape(6.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (zone.configured) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = zone.label.ifBlank {
                        String.format(Locale.US, "%.5f, %.5f", zone.lat, zone.lng)
                    },
                    color = c.textPrimary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = " R=${formatMeters(zone.radiusM)}",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Text(
                text = "Titik koordinat belum diatur (cukup set 1x di peta)",
                color = c.textSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        SecondaryButton(
            text = buttonLabel,
            onClick = onOpenMap,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FilterBlock(
    title: String,
    info: String? = null,
    badge: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        ToggleRow(title = title, checked = checked, onChange = onChange, badge = badge, info = info)
        AnimatedVisibility(
            visible = checked,
            enter = expandVertically(tween(140)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
        ) {
            Column(modifier = Modifier.padding(bottom = 8.dp), content = content)
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, valueColor: Color, modifier: Modifier) {
    val c = ModeTheme.colors
    AppCard(modifier = modifier, padding = 10.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                color = valueColor,
                fontSize = 21.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = label,
                color = c.textSecondary,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center
            )
        }
    }
}
