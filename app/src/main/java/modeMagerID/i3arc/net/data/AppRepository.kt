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
        monitoring = SettingsStore.loadMonitoring(app)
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
