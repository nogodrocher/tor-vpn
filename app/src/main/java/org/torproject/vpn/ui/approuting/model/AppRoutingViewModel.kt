package org.torproject.vpn.ui.approuting.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

class AppRoutingViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)
    private val preferenceHelper = PreferenceHelper(application)
    private val _apps = appManager.getInstalledApps()

    private val TAG = AppRoutingViewModel::class.java.simpleName

    val torPoweredApps: StateFlow<Set<String>>
        field = MutableStateFlow(appManager.getInstalledTorPoweredApps().keys)

    val apps: StateFlow<Set<String>>
        field = MutableStateFlow(getNonTorPoweredApps())

    fun getLabel(packageName: String): String {
        return _apps.getValue(packageName).loadLabel(appManager.packageManager).toString()
    }

    fun isRoutingEnabled(packageName: String): Boolean {
        return preferenceHelper.protectedApps.contains(packageName)
    }

    fun updateRouting(packageName: String, enabled: Boolean) {
        appManager.updateAppRouting(enabled, packageName)
        if (VpnStatusObservable.isVPNActive()) {
            VpnServiceCommand.startVpn(application)
        }
    }

    fun refreshCircuits() {
        try {
            OnionMasq.refreshCircuits()
        } catch (exception: ProxyStoppedException) {
            Log.e(TAG, "Failed to refresh circuit", exception)
        }
    }

    private fun getNonTorPoweredApps(): Set<String> {
        return _apps.keys.toMutableSet().apply {
            removeAll(appManager.getInstalledTorPoweredApps().keys)
        }
    }
}
