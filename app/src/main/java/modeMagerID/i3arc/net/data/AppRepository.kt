package modeMagerID.i3arc.net.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import modeMagerID.i3arc.net.update.AppUpdateManager

/**
 * Penyimpanan status bersama untuk UI dan Accessibility Service
 * (keduanya berjalan di proses yang sama).
 */
object AppRepository {

    var settings by mutableStateOf(AppSettings())
        private set

    var monitoring by mutableStateOf(false)
        private set

    /** True selama Accessibility Service benar-benar terhubung ke sistem. */
    var serviceConnected by mutableStateOf(false)
        private set

    /** Ringkasan hasil pembacaan saldo/pendapatan terakhir (untuk diagnosa di Node Inspector). */
    var financeDebug by mutableStateOf("Belum ada pembacaan")
        private set

    /** Hapus saldo & pendapatan tersimpan (cache), lalu tunggu pembacaan baru dari layar. */
    fun clearFinance() {
        finance = FinanceSnapshot()
        financeDebug = "Cache dihapus, menunggu pembacaan baru"
        appContext?.let { SettingsStore.saveFinance(it, finance) }
    }

    fun updateFinanceDebug(text: String) {
        financeDebug = text
    }

    /** Saldo & pendapatan terakhir yang terbaca dari layar inDrive. */
    var finance by mutableStateOf(FinanceSnapshot())
        private set

    var orders by mutableStateOf<List<Order>>(emptyList())
        private set

    var lastDump by mutableStateOf("Belum ada data. Buka inDrive sebentar lalu kembali ke sini.")
        private set

    private var appContext: Context? = null
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        appContext = app
        settings = SettingsStore.load(app)
        // Pulihkan status START setelah proses aplikasi dimatikan/dimulai ulang.
        monitoring = SettingsStore.loadMonitoring(app)
        finance = SettingsStore.loadFinance(app)
        AppUpdateManager.startBackgroundChecker(app)
        initialized = true
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settings = transform(settings)
        appContext?.let { SettingsStore.save(it, settings) }
    }

    fun resetSettings() {
        settings = AppSettings()
        appContext?.let { SettingsStore.save(it, settings) }
    }

    fun updateMonitoring(on: Boolean) {
        monitoring = on
        appContext?.let { SettingsStore.saveMonitoring(it, on) }
    }

    fun updateServiceConnected(connected: Boolean) {
        serviceConnected = connected
    }

    /** Perbarui hanya bagian yang terbaca; tidak menyentuh state jika nilainya sama. */
    fun updateFinance(balance: FinanceReading?, earnings: FinanceReading?) {
        if (balance == null && earnings == null) return
        val cur = finance
        val next = cur.copy(
            balance = balance?.amount ?: cur.balance,
            balanceLabel = balance?.label ?: cur.balanceLabel,
            earnings = earnings?.amount ?: cur.earnings,
            earningsLabel = earnings?.label ?: cur.earningsLabel
        )
        val now = System.currentTimeMillis()
        // Nilai sama: cukup segarkan cap waktu sesekali agar tidak menulis terus-menerus.
        if (next == cur && now - cur.updatedAt < 30_000L) return
        finance = next.copy(updatedAt = now)
        appContext?.let { SettingsStore.saveFinance(it, finance) }
    }

    fun addOrder(order: Order) {
        orders = (listOf(order) + orders).take(200)
    }

    fun clearOrders() {
        orders = emptyList()
    }

    fun updateDump(text: String) {
        lastDump = text
    }
}
