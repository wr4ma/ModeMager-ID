package modeMagerID.i3arc.net.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import modeMagerID.i3arc.net.data.AppSettings
import modeMagerID.i3arc.net.data.Order
import modeMagerID.i3arc.net.data.OrderStatus
import modeMagerID.i3arc.net.data.sampleOrders

class MainViewModel : ViewModel() {

    var settings by mutableStateOf(AppSettings())
        private set

    var monitoring by mutableStateOf(false)
        private set

    var orders by mutableStateOf<List<Order>>(sampleOrders())
        private set

    val total: Int
        get() = orders.size

    val passedCount: Int
        get() = orders.count { it.status == OrderStatus.PASSED }

    val rejectedCount: Int
        get() = orders.count { it.status == OrderStatus.REJECTED }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settings = transform(settings)
    }

    fun updateMonitoring(on: Boolean) {
        monitoring = on
    }

    fun clearHistory() {
        orders = emptyList()
    }

    fun resetSettings() {
        settings = AppSettings()
    }
}
