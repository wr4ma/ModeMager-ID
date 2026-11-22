package modeMagerID.i3arc.net.ui.dashboard

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AddressListEditor
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.KeywordField
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.NumberField
import modeMagerID.i3arc.net.ui.components.PriceRangeInput
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.StatusChip
import modeMagerID.i3arc.net.ui.components.StatusPill
import modeMagerID.i3arc.net.ui.components.ToggleRow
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
        } catch (e: Exception) {
            "?"
        }
    }

    key(vm.resetCount) {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item(key = "header") {
                val pillColor by animateColorAsState(
                    targetValue = when {
                        !connected -> c.error
                        vm.monitoring -> c.success
                        else -> c.textSecondary
                    },
                    animationSpec = tween(250),
                    label = "pillColor"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ModeMager",
                            color = c.accent,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(text = "Indrive  ·  v" + versionName, color = c.textSecondary, fontSize = 13.sp)
                    }
                    StatusPill(
                        text = when {
                            !connected -> "Service mati"
                            vm.monitoring -> "Monitoring ON"
                            else -> "Monitoring OFF"
                        },
                        color = pillColor
                    )
                }
            }

            // Kontrol utama
            item(key = "control") {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip("Service", connected, Modifier.weight(1f))
                        StatusChip("Overlay", overlayOn, Modifier.weight(1f))
                        StatusChip("Monitor", vm.monitoring, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(
                        text = if (vm.monitoring) "STOP" else "START",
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
                            .fillMaxWidth()
                            .height(54.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        text = "Buka inDrive",
                        onClick = {
                            if (s.floatingPanel) FloatingPanel.show(context)
                            if (!openInDrive(context)) {
                                Toast.makeText(context, "inDrive tidak ditemukan", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    )

                    AnimatedVisibility(
                        visible = !connected,
                        enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        Column {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (accessibilityOn) {
                                    "Service tercatat aktif tapi belum terhubung. Ketuk Pulihkan, atau matikan lalu nyalakan lagi di Aksesibilitas."
                                } else {
                                    "Service belum aktif (biasanya karena aplikasi di-force-stop / di-swipe dari Recent Apps). Aktifkan kembali."
                                },
                                color = c.textSecondary,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            PrimaryButton(
                                text = "Pulihkan service",
                                onClick = {
                                    val ok = healAccessibility(context, restartIfZombie = true)
                                    if (!ok) openAccessibilitySettings(context)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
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

            // Ringkasan
            item(key = "stats") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Terdeteksi", vm.total, c.textPrimary, Modifier.weight(1f))
                    StatCard("Lolos", vm.passedCount, c.success, Modifier.weight(1f))
                    StatCard("Ditolak", vm.rejectedCount, c.error, Modifier.weight(1f))
                }
            }

            // Aksi otomatis
            item(key = "actions") {
                AppCard {
                    SectionTitle("Aksi otomatis")
                    Spacer(Modifier.height(4.dp))
                    ToggleRow(
                        title = "Auto Terima Order",
                        subtitle = "Terima harga dari customer",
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
                        subtitle = "Otomatis tawarkan harga tertinggi",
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
                        subtitle = "Izinkan order kurir",
                        checked = s.autoCourier,
                        onChange = { on -> vm.updateSettings { st -> st.copy(autoCourier = on) } }
                    )
                    LineDivider()
                    ToggleRow(
                        title = "Auto Skip Order",
                        subtitle = "Swipe kanan otomatis untuk order yang tidak memenuhi kriteria",
                        checked = s.autoSkipOrder,
                        onChange = { on -> vm.updateSettings { st -> st.copy(autoSkipOrder = on) } }
                    )
                }
            }

            // Filter
            item(key = "filters") {
                AppCard {
                    SectionTitle("Filter order")
                    Spacer(Modifier.height(4.dp))
                    FilterBlock(
                        title = "Filter Harga",
                        subtitle = "Hanya harga dalam rentang",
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
                        subtitle = "Jarak penjemputan maksimum",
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
                        subtitle = "Rating customer minimum",
                        checked = s.ratingFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(ratingFilter = on) } }
                    ) {
                        NumberField(
                            label = "Rating minimum (0 - 5)",
                            initial = String.format(java.util.Locale.US, "%.2f", s.minRating),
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
                    LineDivider()
                    FilterBlock(
                        title = "Whitelist Alamat Tujuan",
                        subtitle = "Hanya order yang tujuannya cocok kata kunci",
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
                    FilterBlock(
                        title = "Blacklist Alamat Tujuan",
                        subtitle = "Tolak order yang tujuannya cocok kata kunci",
                        checked = s.addressBlacklistFilter,
                        onChange = { on -> vm.updateSettings { st -> st.copy(addressBlacklistFilter = on) } }
                    ) {
                        AddressListEditor(
                            label = "Kata kunci blacklist (pisahkan koma)",
                            value = s.addressBlacklist,
                            onValueChange = { t -> vm.updateSettings { st -> st.copy(addressBlacklist = t) } }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Hanya alamat TUJUAN yang diperiksa, alamat penjemputan diabaikan. Pencocokan dimulai dari awal kata. Blacklist selalu menang jika bentrok dengan whitelist. Tujuan yang dipakai tercatat di Riwayat.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            // Node Inspector
            item(key = "inspector") {
                NodeInspectorCard(lastDump = vm.lastDump, connected = connected, financeDebug = vm.financeDebug)
            }
        }
    }
}

/** Toggle + isi yang hanya tampil (dengan animasi) saat filter aktif. */
@Composable
private fun FilterBlock(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        ToggleRow(title = title, subtitle = subtitle, checked = checked, onChange = onChange)
        AnimatedVisibility(
            visible = checked,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            Column(modifier = Modifier.padding(bottom = 10.dp), content = content)
        }
    }
}

@Composable
private fun NodeInspectorCard(lastDump: String, connected: Boolean, financeDebug: String) {
    val c = ModeTheme.colors
    val clipboard = LocalClipboardManager.current
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "chevron"
    )

    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionTitle("Node Inspector")
                Text(
                    text = if (connected) {
                        "Buka inDrive sebentar, lalu kembali ke sini untuk cek hasil baca"
                    } else {
                        "Service belum terhubung, aktifkan dulu agar bisa membaca layar"
                    },
                    color = c.textSecondary,
                    fontSize = 11.sp
                )
            }
            Text(
                text = "▾",
                color = c.textSecondary,
                fontSize = 18.sp,
                modifier = Modifier.graphicsLayer { rotationZ = rotation }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Baca saldo: " + financeDebug,
            color = c.textSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .background(c.surface2, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    Text(
                        text = lastDump,
                        color = c.textPrimary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = "Salin hasil baca",
                    onClick = { clipboard.setText(AnnotatedString(lastDump)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, valueColor: Color, modifier: Modifier) {
    val c = ModeTheme.colors
    AppCard(modifier = modifier, padding = 12.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                color = valueColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = c.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
