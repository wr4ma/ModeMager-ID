package modeMagerID.i3arc.net.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import modeMagerID.i3arc.net.data.AppRepository
import modeMagerID.i3arc.net.data.AppSettings

class MainViewModel : ViewModel() {

    val settings: AppSettings
        get() = AppRepository.settings

    val monitoring: Boolean
        get() = AppRepository.monitoring

    val serviceConnected: Boolean
        get() = AppRepository.serviceConnected

    var resumeTick by mutableIntStateOf(0)
        private set

    var resetCount by mutableIntStateOf(0)
        private set

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        AppRepository.updateSettings(transform)
    }

    fun updateMonitoring(on: Boolean) {
        AppRepository.updateMonitoring(on)
    }

    fun resetSettings() {
        AppRepository.resetSettings()
        resetCount = resetCount + 1
    }

    fun onResume() {
        resumeTick = resumeTick + 1
    }
}
