package com.chargelink.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.chargelink.app.AppContainer
import com.chargelink.app.ui.history.HistoryViewModel
import com.chargelink.app.ui.home.HomeViewModel
import com.chargelink.app.ui.settings.SettingsViewModel

class ChargeLinkViewModelFactory(
    private val container: AppContainer
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(container) as T
            modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(container) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
            else -> throw IllegalArgumentException("ViewModel desconocido: ${modelClass.name}")
        }
    }
}
