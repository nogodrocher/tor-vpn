package org.torproject.vpn.ui.approuting.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.extensions.observe
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.PROTECTED_APPS
import org.torproject.vpn.utils.PreferenceHelper.Companion.PROTECT_ALL_APPS
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

class AppRoutingViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)
    private val preferenceHelper = PreferenceHelper(application)
    private val _apps = appManager.getInstalledApps()

    private val TAG = AppRoutingViewModel::class.java.simpleName

    val protectedApps = preferenceHelper.observe(PROTECTED_APPS, viewModelScope) {
        preferenceHelper.protectedApps
    }

    val isProtectAllAppsEnabled = preferenceHelper.observe(PROTECT_ALL_APPS, viewModelScope) {
        preferenceHelper.protectAllApps
    }

    val torPoweredApps: StateFlow<Set<String>>
        field = MutableStateFlow(appManager.getInstalledTorPoweredApps().keys)

    val apps: StateFlow<Set<String>>
        field = MutableStateFlow(appManager.getNonTorPoweredApps())

    /**
     * Callback when super toggle for protecting/routing all apps is clicked
     */
    fun protectAllApps(enabled: Boolean) {
        appManager.protectAllApps(enabled)
    }

    fun getLabel(packageName: String): String {
        return _apps.getValue(packageName).loadLabel(appManager.packageManager).toString()
    }

    /**
     * Callback when protect/route button on individual app is clicked
     */
    fun updateRouting(packageName: String, enabled: Boolean) {
        preferenceHelper.protectAllApps = enabled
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
}
