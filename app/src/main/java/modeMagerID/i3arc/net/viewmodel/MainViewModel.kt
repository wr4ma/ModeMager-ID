package modeMagerID.i3arc.net.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.Order
import modeMagerID.i3arc.net.data.OrderStatus

class MainViewModel : ViewModel() {

    val settings: AppSettings
        get() = AppRepository.settings

    val monitoring: Boolean
        get() = AppRepository.monitoring

    fun clearFinance() = AppRepository.clearFinance()

    val financeDebug: String
        get() = AppRepository.financeDebug

    val serviceConnected: Boolean
        get() = AppRepository.serviceConnected

    val orders: List<Order>
        get() = AppRepository.orders

    val lastDump: String
        get() = AppRepository.lastDump

    var resumeTick by mutableIntStateOf(0)
        private set

    var resetCount by mutableIntStateOf(0)
        private set

    val total: Int
        get() = orders.size

    val passedCount: Int
        get() = orders.count { it.status == OrderStatus.PASSED }

    val rejectedCount: Int
        get() = orders.count { it.status == OrderStatus.REJECTED }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        AppRepository.updateSettings(transform)
    }

    fun updateMonitoring(on: Boolean) {
        AppRepository.updateMonitoring(on)
    }

    fun clearHistory() {
        AppRepository.clearOrders()
    }

    fun resetSettings() {
        AppRepository.resetSettings()
        resetCount = resetCount + 1
    }

    fun onResume() {
        resumeTick = resumeTick + 1
    }
}
