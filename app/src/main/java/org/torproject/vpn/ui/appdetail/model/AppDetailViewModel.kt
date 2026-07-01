package org.torproject.vpn.ui.appdetail.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.circuit.CircuitCountryCodes
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.ui.approuting.model.App
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.updateDataUsage
import org.torproject.vpn.vpn.DataUsage
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable
import kotlin.time.Duration.Companion.seconds

class AppDetailViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)
    private val preferenceHelper = PreferenceHelper(application)

    private val TAG = AppDetailViewModel::class.java.simpleName

    val circuits: StateFlow<List<CircuitCountryCodes>>
        field = MutableStateFlow(emptyList())

    val dataUsage: StateFlow<DataUsage>
        field = MutableStateFlow(DataUsage())

    val isRouting: StateFlow<Boolean>
        field = MutableStateFlow(true)

    fun onInit(app: App) {
        isRouting.value = preferenceHelper.protectedApps.contains(app.packageName)
        viewModelScope.launch {
            while (isActive) {
                dataUsage.value = updateDataUsage(
                    dataUsage.value,
                    OnionMasq.getBytesReceivedForApp(app.uid),
                    OnionMasq.getBytesSentForApp(app.uid)
                )
                circuits.value = OnionMasq.getCircuitCountryCodesForAppUid(app.uid.toInt())

                delay(1.seconds)
            }
        }
    }

    fun hasTorSupport(uid: Long): Boolean {
        return appManager.getTorPoweredApps().contains(uid)
    }

    fun updateRouting(enabled: Boolean, packageName: String) {
        isRouting.value = enabled
        appManager.onAppIdChanged(enabled, packageName)
        if (VpnStatusObservable.isVPNActive()) {
            VpnServiceCommand.startVpn(application)
        }
    }

    fun refreshCircuit(uid: Long) {
        try {
            OnionMasq.refreshCircuitsForApp(uid)
        } catch (exception: ProxyStoppedException) {
            Log.e(TAG, "Failed to refresh circuit", exception)
        }
    }
}
