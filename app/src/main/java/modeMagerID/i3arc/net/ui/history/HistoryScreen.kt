package modeMagerID.i3arc.net.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import modeMagerID.i3arc.net.data.Order
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.OrderType
import modeMagerID.i3arc.net.ui.components.AppCard
import modeMagerID.i3arc.net.ui.components.SegmentedControl
import modeMagerID.i3arc.net.ui.components.StatusPill
import modeMagerID.i3arc.net.ui.components.formatMeters
import modeMagerID.i3arc.net.ui.components.formatRupiah
import modeMagerID.i3arc.net.ui.theme.ModeTheme
import modeMagerID.i3arc.net.viewmodel.MainViewModel

@Composable
fun HistoryScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val c = ModeTheme.colors
    var confirmDelete by remember { mutableStateOf(false) }
    var filter by remember { mutableIntStateOf(0) }

    val all = vm.orders
    val shown = remember(all, filter) {
        when (filter) {
            1 -> all.filter { it.status == OrderStatus.PASSED }
            2 -> all.filter { it.status == OrderStatus.REJECTED }
            else -> all
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Riwayat",
                    color = c.accent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { confirmDelete = true }, enabled = all.isNotEmpty()) {
                    Text(
                        text = "Hapus",
                        color = if (all.isNotEmpty()) c.error else c.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                options = listOf("Semua", "Lolos", "Ditolak"),
                selected = filter,
                onSelect = { filter = it }
            )
            Spacer(Modifier.height(12.dp))
        }

        if (shown.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (all.isEmpty()) "Belum ada riwayat order" else "Tidak ada order pada filter ini",
                    color = c.textSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { order ->
                    OrderRow(order)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Hapus riwayat?") },
            text = { Text("Semua riwayat order akan dihapus dari perangkat ini.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    confirmDelete = false
                }) {
                    Text("Hapus", color = c.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Batal", color = c.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun OrderRow(order: Order) {
    val c = ModeTheme.colors
    val time = remember(order.timeMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(order.timeMillis))
    }
    val priceText = order.priceRp?.let { formatRupiah(it) } ?: "Tidak terbaca"
    val distanceText = order.pickupDistanceM?.let { formatMeters(it) } ?: "-"
    val ratingText = order.rating?.let { String.format(Locale.US, "%.2f", it) } ?: "-"
    val typeText = when (order.type) {
        OrderType.TRANSPORT -> "Transportasi"
        OrderType.COURIER -> "Kurir"
        OrderType.UNKNOWN -> "Tidak dikenal"
    }
    val statusText = when (order.status) {
        OrderStatus.PASSED -> "LOLOS"
        OrderStatus.REJECTED -> "DITOLAK"
        OrderStatus.UNREADABLE -> "TIDAK TERBACA"
    }
    val statusColor = when (order.status) {
        OrderStatus.PASSED -> c.success
        OrderStatus.REJECTED -> c.error
        OrderStatus.UNREADABLE -> c.textSecondary
    }

    AppCard(padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = priceText,
                color = c.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            StatusPill(text = statusText, color = statusColor)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$time  ·  $distanceText  ·  ★ $ratingText  ·  $typeText",
            color = c.textSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = order.reason,
            color = if (order.status == OrderStatus.PASSED) c.success else c.textPrimary,
            fontSize = 13.sp
        )
    }
}
