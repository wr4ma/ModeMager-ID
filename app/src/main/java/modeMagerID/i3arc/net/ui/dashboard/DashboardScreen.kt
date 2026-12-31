package modeMagerID.i3arc.net.ui.dashboard

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import modeMagerID.i3arc.net.auth.AuthManager
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.MapZoneType
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AddressTemplatePickerDialog
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.CompactDecimalField
import modeMagerID.i3arc.net.ui.components.CompactIntField
import modeMagerID.i3arc.net.ui.components.CompactMetersField
import modeMagerID.i3arc.net.ui.components.CompactMoneyField
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.MapRadiusPickerDialog
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.StatusDot
import modeMagerID.i3arc.net.ui.components.StatusPill
import modeMagerID.i3arc.net.ui.components.ToggleDropdownRow
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah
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

    var passengerFilterExpanded by rememberSaveable { mutableStateOf(true) }
    var courierFilterExpanded by rememberSaveable { mutableStateOf(s.autoCourier) }
    var locationFilterExpanded by rememberSaveable { mutableStateOf(true) }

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
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Split Status (Left) | Account Info (Right)
        AppCard(padding = 16.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Status Layanan & Permission
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val serviceLabel = when {
                        vm.monitoring && serviceReady -> "Aktif"
                        serviceReady -> "Siap"
                        else -> "Mati"
                    }
                    val serviceColor = when {
                        vm.monitoring && serviceReady -> c.success
                        serviceReady -> c.accent
                        else -> c.error
                    }
                    StatusItemRow(
                        label = "Layanan",
                        statusText = serviceLabel,
                        dotColor = serviceColor
                    )
                    StatusItemRow(
                        label = "Aksesibilitas",
                        statusText = if (accessibilityOn) "Aktif" else "Mati",
                        dotColor = if (accessibilityOn) c.success else c.error,
                        onClick = { openAccessibilitySettings(context) }
                    )
                    StatusItemRow(
                        label = "Overlay",
                        statusText = if (overlayOn) "Aktif" else "Mati",
                        dotColor = if (overlayOn) c.success else c.error,
                        onClick = { openOverlaySettings(context) }
                    )
                }

                // Vertical Divider
                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(c.border)
                )

                // Right: Nama, Status & Masa Aktif Akun
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = session?.user ?: "Tamu",
                            color = c.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (session != null) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable { confirmLogout = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                    contentDescription = "Keluar",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    StatusPill(
                        text = session?.role ?: "Non-Aktif",
                        color = if (session != null) c.accent else c.textSecondary
                    )

                    val remainingLabel = if (session != null) {
                        remember(session.expireDate, nowMs) {
                            AuthManager.formatRemainingTime(session.expireDate, nowMs)
                        }
                    } else {
                        "-"
                    }
                    Text(
                        text = "Masa aktif: $remainingLabel",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Card 2: Primary Action Card
        AppCard(padding = 16.dp) {
            if (cooldownSec > 0) {
                val m = cooldownSec / 60
                val sec = cooldownSec % 60
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.warning.copy(alpha = 0.14f))
                        .border(1.dp, c.warning.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jeda anti-deteksi: ${m}m ${sec}d",
                        color = c.warning,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Lanjut",
                        color = c.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { AppRepository.clearAntiDetectCooldown() }
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val active = vm.monitoring
                Button(
                    onClick = {
                        if (active) {
                            vm.updateMonitoring(false)
                        } else {
                            vm.updateMonitoring(true)
                            if (s.floatingPanel) FloatingPanel.show(context)
                        }
                    },
                    enabled = active || accessibilityOn,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) c.error.copy(alpha = 0.16f) else c.surface2,
                        contentColor = if (active) c.error else c.textPrimary,
                        disabledContainerColor = c.surface2.copy(alpha = 0.5f),
                        disabledContentColor = c.textSecondary
                    ),
                    border = if (active) BorderStroke(1.dp, c.error.copy(alpha = 0.45f)) else null,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Close else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (active) "Stop" else "Start",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { openInDrive(context) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, c.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = c.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = "Buka inDrive",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val permActionLabel = when {
                !accessibilityOn -> "Aktifkan Aksesibilitas"
                !overlayOn -> "Aktifkan Izin Overlay"
                else -> "Izin Aksesibilitas & Overlay"
            }
            OutlinedButton(
                onClick = {
                    if (!overlayOn && accessibilityOn) {
                        openOverlaySettings(context)
                    } else {
                        openAccessibilitySettings(context)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, c.border),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = c.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = permActionLabel,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        // Card 3: Aksi Order
        AppCard(padding = 16.dp) {
            SectionTitle("Aksi Order")
            Spacer(Modifier.height(6.dp))
            ToggleDropdownRow(
                title = "Auto Terima Order",
                info = "Normal: langsung klik Terima pada order yang lolos filter.\nTawaran Tertinggi: otomatis memilih nominal tawaran tertinggi untuk harga >= Rp10.000 (harga di bawah Rp10.000 otomatis pakai mode Normal).",
                checked = s.autoAuction,
                onChange = { on ->
                    vm.updateSettings { st -> st.copy(autoAuction = on) }
                },
                options = listOf("Normal", "Tawaran Tertinggi"),
                selectedIndex = if (s.autoOfferHighest) 1 else 0,
                onSelectOption = { idx ->
                    vm.updateSettings { st ->
                        st.copy(autoOfferHighest = (idx == 1))
                    }
                }
            )
            LineDivider()
            ToggleDropdownRow(
                title = "Auto Terima Kurir",
                info = "Normal: langsung klik Terima pada order kurir yang lolos filter.\nTawaran Tertinggi: otomatis memilih nominal tawaran tertinggi untuk harga >= Rp10.000 (harga di bawah Rp10.000 otomatis pakai mode Normal).",
                checked = s.autoCourier,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoCourier = on) } },
                options = listOf("Normal", "Tawaran Tertinggi"),
                selectedIndex = if (s.courierOfferHighest) 1 else 0,
                onSelectOption = { idx ->
                    vm.updateSettings { st -> st.copy(courierOfferHighest = (idx == 1)) }
                }
            )
            LineDivider()
            ToggleRow(
                title = "Auto Skip Order",
                info = "Menggeser/menyembunyikan order yang tidak memenuhi filter agar daftar order tetap bersih.",
                checked = s.autoSkipOrder,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoSkipOrder = on) } }
            )
            LineDivider()
            ToggleRow(
                title = "Auto Refresh Daftar",
                checked = s.autoRefreshOrder,
                badge = if (s.autoRefreshOrder) "1-2s" else null,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoRefreshOrder = on) } }
            )
        }

        // Card 4: Perlindungan Akun
        AppCard(padding = 16.dp) {
            SectionTitle("Perlindungan Akun")
            Spacer(Modifier.height(6.dp))
            ToggleRow(
                title = "Anti-Deteksi (Humanize)",
                info = "Menambahkan jeda reaksi manusiawi, variasi koordinat sentuhan acak, dan lengkungan geser alami.",
                checked = s.humanizeInput,
                onChange = { on -> vm.updateSettings { st -> st.copy(humanizeInput = on) } }
            )
            LineDivider()
            ToggleRow(
                title = "Jeda 5 Menit Saat Peringatan",
                info = "Jika inDrive menampilkan popup peringatan auto-clicker, tombol Tutup diklik otomatis dan robot berhenti selama 5 menit.",
                checked = s.autoCooldownOnWarning,
                onChange = { on -> vm.updateSettings { st -> st.copy(autoCooldownOnWarning = on) } }
            )
        }

        // Card 5: Filter Order Penumpang
        AppCard(padding = 16.dp) {
            CollapsibleFilterHeader(
                title = "Filter Order Penumpang",
                expanded = passengerFilterExpanded,
                onToggle = { passengerFilterExpanded = !passengerFilterExpanded }
            )
            AnimatedVisibility(visible = passengerFilterExpanded) {
                Column {
                    Spacer(Modifier.height(8.dp))

                    ToggleRow(
                        title = "Filter Tarif",
                        checked = s.priceFilter,
                        badge = if (s.priceFilter) "${formatRupiah(s.minPrice)}–${formatRupiah(s.maxPrice)}" else null,
                        onChange = { on -> vm.updateSettings { st -> st.copy(priceFilter = on) } }
                    )
                    if (s.priceFilter) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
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
                        title = "Jarak Jemput Maksimal",
                        checked = s.distanceFilter,
                        badge = if (s.distanceFilter) "≤ ${formatMeters(s.maxDistanceM)}" else null,
                        onChange = { on -> vm.updateSettings { st -> st.copy(distanceFilter = on) } }
                    )
                    if (s.distanceFilter) {
                        Box(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
                            CompactMetersField(
                                label = "Jarak maks",
                                meters = s.maxDistanceM,
                                onMeters = { m -> vm.updateSettings { st -> st.copy(maxDistanceM = m) } }
                            )
                        }
                    }

                    LineDivider()

                    ToggleRow(
                        title = "Rating & Orderan Penumpang",
                        checked = s.ratingFilter,
                        badge = if (s.ratingFilter) {
                            if (s.minReviews > 0) "★ ${String.format("%.2f", s.minRating)} · ≥${s.minReviews}x"
                            else "★ ${String.format("%.2f", s.minRating)}"
                        } else null,
                        onChange = { on -> vm.updateSettings { st -> st.copy(ratingFilter = on) } }
                    )
                    if (s.ratingFilter) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                        ) {
                            CompactDecimalField(
                                label = "Rating min (0 - 5)",
                                value = s.minRating,
                                onValue = { r -> vm.updateSettings { st -> st.copy(minRating = r) } },
                                modifier = Modifier.weight(1f)
                            )
                            CompactIntField(
                                label = "Min orderan",
                                value = s.minReviews,
                                onValue = { rev -> vm.updateSettings { st -> st.copy(minReviews = rev) } },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Card 6: Filter Order Kurir
        AppCard(padding = 16.dp) {
            CollapsibleFilterHeader(
                title = "Filter Order Kurir",
                expanded = courierFilterExpanded,
                badge = if (s.autoCourier) "Aktif" else "Nonaktif",
                badgeColor = if (s.autoCourier) c.success else c.textSecondary,
                onToggle = { courierFilterExpanded = !courierFilterExpanded }
            )
            AnimatedVisibility(visible = courierFilterExpanded) {
                Column {
                    Spacer(Modifier.height(10.dp))

                    ToggleRow(
                        title = "Ikuti Kriteria Filter Penumpang",
                        checked = s.courierFollowPassenger,
                        onChange = { on ->
                            vm.updateSettings { st -> st.copy(courierFollowPassenger = on) }
                        }
                    )

                    val courierCustomEnabled = !s.courierFollowPassenger
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (courierCustomEnabled) Modifier
                                else Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.background.copy(alpha = 0.55f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                    ) {
                        LineDivider()

                        ToggleRow(
                            title = "Filter Tarif Kurir",
                            checked = s.courierPriceFilter,
                            badge = if (s.courierPriceFilter) "${formatRupiah(s.courierMinPrice)}–${formatRupiah(s.courierMaxPrice)}" else null,
                            enabled = courierCustomEnabled,
                            onChange = { on -> vm.updateSettings { st -> st.copy(courierPriceFilter = on) } }
                        )
                        if (s.courierPriceFilter) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                            ) {
                                CompactMoneyField(
                                    label = "Min (Rp)",
                                    value = s.courierMinPrice,
                                    enabled = courierCustomEnabled,
                                    onValue = { v -> vm.updateSettings { st -> st.copy(courierMinPrice = v) } },
                                    modifier = Modifier.weight(1f)
                                )
                                CompactMoneyField(
                                    label = "Max (Rp)",
                                    value = s.courierMaxPrice,
                                    enabled = courierCustomEnabled,
                                    onValue = { v -> vm.updateSettings { st -> st.copy(courierMaxPrice = v) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        LineDivider()

                        ToggleRow(
                            title = "Jarak Jemput Maksimal Kurir",
                            checked = s.courierDistanceFilter,
                            badge = if (s.courierDistanceFilter) "≤ ${formatMeters(s.courierMaxDistanceM)}" else null,
                            enabled = courierCustomEnabled,
                            onChange = { on -> vm.updateSettings { st -> st.copy(courierDistanceFilter = on) } }
                        )
                        if (s.courierDistanceFilter) {
                            Box(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
                                CompactMetersField(
                                    label = "Jarak maks",
                                    meters = s.courierMaxDistanceM,
                                    enabled = courierCustomEnabled,
                                    onMeters = { m -> vm.updateSettings { st -> st.copy(courierMaxDistanceM = m) } }
                                )
                            }
                        }

                        LineDivider()

                        ToggleRow(
                            title = "Rating & Orderan Pengirim",
                            checked = s.courierRatingFilter,
                            badge = if (s.courierRatingFilter) {
                                if (s.courierMinReviews > 0) "★ ${String.format("%.2f", s.courierMinRating)} · ≥${s.courierMinReviews}x"
                                else "★ ${String.format("%.2f", s.courierMinRating)}"
                            } else null,
                            enabled = courierCustomEnabled,
                            onChange = { on -> vm.updateSettings { st -> st.copy(courierRatingFilter = on) } }
                        )
                        if (s.courierRatingFilter) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                            ) {
                                CompactDecimalField(
                                    label = "Rating min (0 - 5)",
                                    value = s.courierMinRating,
                                    enabled = courierCustomEnabled,
                                    onValue = { r -> vm.updateSettings { st -> st.copy(courierMinRating = r) } },
                                    modifier = Modifier.weight(1f)
                                )
                                CompactIntField(
                                    label = "Min orderan",
                                    value = s.courierMinReviews,
                                    enabled = courierCustomEnabled,
                                    onValue = { rev -> vm.updateSettings { st -> st.copy(courierMinReviews = rev) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 7: Filter Lokasi & Zona Peta
        AppCard(padding = 16.dp) {
            CollapsibleFilterHeader(
                title = "Lokasi & Zona Peta",
                expanded = locationFilterExpanded,
                onToggle = { locationFilterExpanded = !locationFilterExpanded }
            )
            AnimatedVisibility(visible = locationFilterExpanded) {
                Column {
                    Spacer(Modifier.height(6.dp))

                    ToggleRow(
                        title = "Mode Pulang (Basecamp)",
                        info = "Menggantikan whitelist tujuan sementara agar hanya menerima order yang mengarah ke radius titik pulang/basecamp Anda.",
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
                    if (s.homeModeActive || s.homeZone.configured) {
                        ZoneActionRow(
                            configured = s.homeZone.configured,
                            summary = if (s.homeZone.configured) {
                                "${s.homeZone.label} · ${formatMeters(s.homeZone.radiusM)}"
                            } else {
                                "Titik pulang belum diatur"
                            },
                            accentColor = c.accent,
                            onClick = { showHomeMapPicker = true }
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    LineDivider()

                    ToggleRow(
                        title = "Whitelist Zona Peta",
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
                        Spacer(Modifier.height(8.dp))
                    }

                    LineDivider()

                    ToggleRow(
                        title = "Blacklist Zona Peta",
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
                        Spacer(Modifier.height(8.dp))
                    }

                    LineDivider()

                    val wlCount = AddressTemplates.count(s.addressKeyword)
                    ToggleRow(
                        title = "Whitelist Kata Kunci Tujuan",
                        checked = s.addressFilter,
                        badge = if (s.addressFilter && wlCount > 0) "$wlCount area" else null,
                        onChange = { on -> vm.updateSettings { st -> st.copy(addressFilter = on) } }
                    )
                    if (s.addressFilter) {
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
                        Spacer(Modifier.height(8.dp))
                    }

                    LineDivider()

                    val blCount = AddressTemplates.count(s.addressBlacklist)
                    ToggleRow(
                        title = "Blacklist Kata Kunci Tujuan",
                        checked = s.addressBlacklistFilter,
                        badge = if (s.addressBlacklistFilter && blCount > 0) "$blCount area" else null,
                        onChange = { on -> vm.updateSettings { st -> st.copy(addressBlacklistFilter = on) } }
                    )
                    if (s.addressBlacklistFilter) {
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
        }

        Spacer(Modifier.height(12.dp))
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Keluar akun?", fontWeight = FontWeight.SemiBold) },
            text = { Text("Monitoring otomatis akan dihentikan hingga Anda login kembali.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    AuthManager.logout(context)
                }) {
                    Text("Keluar", color = c.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text("Batal", color = c.textPrimary)
                }
            }
        )
    }

    if (showWhitelistMapPicker) {
        MapRadiusPickerDialog(
            zoneType = MapZoneType.WHITELIST,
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
            zoneType = MapZoneType.BLACKLIST,
            initialZone = s.mapBlacklist,
            onDismiss = { showBlacklistMapPicker = false },
            onSave = { zone ->
                vm.updateSettings { st -> st.copy(mapBlacklist = zone.copy(enabled = true)) }
                showBlacklistMapPicker = false
            }
        )
    }

    if (showHomeMapPicker) {
        MapRadiusPickerDialog(
            zoneType = MapZoneType.HOME,
            initialZone = s.homeZone,
            onDismiss = { showHomeMapPicker = false },
            onSave = { zone ->
                vm.updateSettings { st ->
                    st.copy(
                        homeModeActive = true,
                        homeZone = zone.copy(enabled = true)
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
private fun StatusItemRow(
    label: String,
    statusText: String,
    dotColor: Color,
    onClick: (() -> Unit)? = null
) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick) else it }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            StatusDot(dotColor)
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = c.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = statusText,
            color = dotColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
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
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, if (configured) accentColor.copy(alpha = 0.35f) else c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = summary,
            color = if (configured) c.textPrimary else c.textSecondary,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (configured) "Ubah" else "Atur",
            color = accentColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CollapsibleFilterHeader(
    title: String,
    expanded: Boolean,
    badge: String? = null,
    badgeColor: Color? = null,
    onToggle: () -> Unit
) {
    val c = ModeTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(title)
            if (!badge.isNullOrBlank()) {
                val bColor = badgeColor ?: c.accent
                Spacer(Modifier.width(8.dp))
                Text(
                    text = badge,
                    color = bColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (expanded) "Minimize" else "Expand",
            tint = c.textSecondary,
            modifier = Modifier.size(22.dp)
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
