package modeMagerID.i3arc.net.ui.dashboard

import android.widget.Toast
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.service.FloatingPanel
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.LineDivider
import modeMagerID.i3arc.net.ui.components.NumberField
import modeMagerID.i3arc.net.ui.components.PriceRangeInput
import modeMagerID.i3arc.net.ui.components.PrimaryButton
import modeMagerID.i3arc.net.ui.components.SecondaryButton
import modeMagerID.i3arc.net.ui.components.SectionTitle
import modeMagerID.i3arc.net.ui.components.StatusLine
import modeMagerID.i3arc.net.ui.components.StatusPill
import modeMagerID.i3arc.net.ui.components.ToggleRow
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.util.isAccessibilityEnabled
import modeMagerID.i3arc.net.util.openAccessibilitySettings
import modeMagerID.i3arc.net.util.openInDrive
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

    key(vm.resetCount) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ModeMager",
                        color = c.accent,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = "Indrive", color = c.textSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    StatusPill(
                        text = if (vm.monitoring) "Monitoring ON" else "Monitoring OFF",
                        color = if (vm.monitoring) c.success else c.error
                    )
                }
                Text(
                    text = "Monitoring",
                    color = c.accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // Monitoring card
            AppCard {
                SectionTitle("Monitoring")
                Spacer(Modifier.height(12.dp))
                StatusLine("Accessibility", accessibilityOn, "Aktif", "Belum aktif")
                Spacer(Modifier.height(8.dp))
                StatusLine("Monitoring + auto-klik", vm.monitoring, "Berjalan", "Berhenti")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        enabled = vm.monitoring || accessibilityOn,
                        containerColor = if (vm.monitoring) c.error else null,
                        contentColor = if (vm.monitoring) Color.White else null,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Buka inDrive",
                        onClick = {
                            if (s.floatingPanel) FloatingPanel.show(context)
                            if (!openInDrive(context)) {
                                Toast.makeText(context, "inDrive tidak ditemukan", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!accessibilityOn) {
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        text = "Aktifkan layanan Aksesibilitas",
                        onClick = { openAccessibilitySettings(context) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "START: membaca layar inDrive dan otomatis mengklik order yang lolos semua filter aktif. Tekan lagi (STOP) untuk menghentikan. Klik otomatis dapat melanggar syarat layanan inDrive dan menjadi tanggung jawab Anda.",
                    color = c.textSecondary,
                    fontSize = 12.sp
                )
            }

            // Filter card
            AppCard {
                SectionTitle("Filter")
                Spacer(Modifier.height(4.dp))
                ToggleRow(
                    title = "Auto Terima Order",
                    subtitle = "Klik Terima jika lolos filter",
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
                    subtitle = "Klik harga tawaran tertinggi (kanan bawah). Mematikan Auto Terima Order",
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
                    title = "Filter Harga",
                    subtitle = "Hanya harga dalam rentang",
                    checked = s.priceFilter,
                    onChange = { on -> vm.updateSettings { st -> st.copy(priceFilter = on) } }
                )
                PriceRangeInput(
                    enabled = s.priceFilter,
                    minPrice = s.minPrice,
                    maxPrice = s.maxPrice,
                    onMinChange = { v -> vm.updateSettings { st -> st.copy(minPrice = v) } },
                    onMaxChange = { v -> vm.updateSettings { st -> st.copy(maxPrice = v) } }
                )
                Spacer(Modifier.height(8.dp))
                LineDivider()
                ToggleRow(
                    title = "Filter Jarak",
                    subtitle = "Jarak penjemputan maksimum",
                    checked = s.distanceFilter,
                    onChange = { on -> vm.updateSettings { st -> st.copy(distanceFilter = on) } }
                )
                NumberField(
                    label = "Jarak maksimum (meter)",
                    initial = s.maxDistanceM.toString(),
                    enabled = s.distanceFilter,
                    decimal = false,
                    isError = false,
                    modifier = Modifier.fillMaxWidth(),
                    onTextChange = { t ->
                        val v = t.toIntOrNull() ?: 0
                        vm.updateSettings { st -> st.copy(maxDistanceM = v) }
                    }
                )
                Spacer(Modifier.height(8.dp))
                LineDivider()
                ToggleRow(
                    title = "Filter Rating",
                    subtitle = "Rating customer minimum",
                    checked = s.ratingFilter,
                    onChange = { on -> vm.updateSettings { st -> st.copy(ratingFilter = on) } }
                )
                NumberField(
                    label = "Rating minimum (0 - 5)",
                    initial = String.format(java.util.Locale.US, "%.2f", s.minRating),
                    enabled = s.ratingFilter,
                    decimal = true,
                    isError = false,
                    modifier = Modifier.fillMaxWidth(),
                    onTextChange = { t ->
                        val v = (t.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceIn(0.0, 5.0)
                        vm.updateSettings { st -> st.copy(minRating = v) }
                    }
                )
            }

            // Summary
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Terdeteksi", vm.total.toString(), c.textPrimary, Modifier.weight(1f))
                StatCard("Lolos", vm.passedCount.toString(), c.success, Modifier.weight(1f))
                StatCard("Ditolak", vm.rejectedCount.toString(), c.error, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, valueColor: Color, modifier: Modifier) {
    val c = ModeTheme.colors
    AppCard(modifier = modifier, padding = 12.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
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
