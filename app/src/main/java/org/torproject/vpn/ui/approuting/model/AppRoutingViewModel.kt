package org.torproject.vpn.ui.approuting.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.database.app.Routing
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

class AppRoutingViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)

    private val TAG = AppRoutingViewModel::class.java.simpleName

    val isProtectAllAppsEnabled = appManager.globalRouting.map { routing ->
        routing == Routing.ALL
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)

    val torPoweredApps = appManager.torApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    val apps = appManager.nonTorApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    fun protectAllApps(enabled: Boolean) {
        viewModelScope.launch {
            appManager.protectAllApps(enabled)
        }
    }

    fun updateRouting(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            appManager.protectApp(enabled, packageName)
            if (VpnStatusObservable.isVPNActive()) {
                VpnServiceCommand.startVpn(application)
            }
        }
    }

    fun refreshCircuits() {
        try {
            OnionMasq.refreshCircuits()
        } catch (exception: ProxyStoppedException) {
            Log.e(TAG, "Failed to refresh circuit", exception)
        }
    }
}
