package modeMagerID.i3arc.net.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import modeMagerID.i3arc.net.filter.GeoRadiusMatcher
import modeMagerID.i3arc.net.update.AppUpdateManager

object AppRepository {

    var settings by mutableStateOf(AppSettings())
        private set

    var monitoring by mutableStateOf(false)
        private set

    var serviceConnected by mutableStateOf(false)
        private set

    var antiDetectCooldownUntil by mutableStateOf(0L)
        private set

    var orders by mutableStateOf<List<Order>>(emptyList())
        private set

    var lastDump by mutableStateOf("Belum ada data. Buka inDrive sebentar lalu kembali ke sini.")
        private set

    var lastOrderDebugDump by mutableStateOf("Belum ada snapshot order. Aktifkan Mode Debug lalu buka inDrive saat order muncul.")
        private set

    var lastScreenDebugDump by mutableStateOf("Belum ada snapshot layar. Aktifkan Mode Debug lalu buka inDrive.")
        private set

    private var appContext: Context? = null
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        appContext = app
        GeoRadiusMatcher.init(app)
        settings = SettingsStore.load(app)
        monitoring = SettingsStore.loadMonitoring(app)
        AppUpdateManager.startBackgroundChecker(app)
        initialized = true
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settings = transform(settings)
        appContext?.let { SettingsStore.save(it, settings) }
    }

    fun toggleHomeMode(): Boolean {
        val current = settings
        if (!current.homeModeActive && !current.homeZone.configured) {
            return false
        }
        val next = !current.homeModeActive
        updateSettings { st ->
            st.copy(
                homeModeActive = next,
                homeZone = st.homeZone.copy(enabled = next)
            )
        }
        return true
    }

    fun resetSettings() {
        settings = AppSettings()
        appContext?.let { SettingsStore.save(it, settings) }
    }

    fun updateMonitoring(on: Boolean) {
        monitoring = on
        if (on) {
            antiDetectCooldownUntil = 0L
        }
        appContext?.let { SettingsStore.saveMonitoring(it, on) }
    }

    fun triggerAntiDetectCooldown(durationMs: Long = 300_000L) {
        antiDetectCooldownUntil = System.currentTimeMillis() + durationMs
    }

    fun clearAntiDetectCooldown() {
        antiDetectCooldownUntil = 0L
    }

    fun remainingCooldownSec(): Int {
        val rem = antiDetectCooldownUntil - System.currentTimeMillis()
        return if (rem > 0L) ((rem + 999L) / 1000L).toInt() else 0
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

    fun updateDebugDump(text: String, isOrderScreen: Boolean) {
        lastScreenDebugDump = text
        if (isOrderScreen) {
            lastOrderDebugDump = text
        }
    }

    fun clearDebugDump() {
        lastOrderDebugDump = "Log order dibersihkan."
        lastScreenDebugDump = "Log layar dibersihkan."
    }
}
