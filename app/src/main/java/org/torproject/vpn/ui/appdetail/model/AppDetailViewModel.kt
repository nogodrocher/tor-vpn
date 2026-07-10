package org.torproject.vpn.ui.appdetail.model

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.circuit.CircuitCountryCodes
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.ui.approuting.data.AppManager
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

    private lateinit var applicationInfo: ApplicationInfo

    fun onInit(packageName: String) {
        isRouting.value = preferenceHelper.protectedApps.contains(packageName)
        applicationInfo = appManager.packageManager.getApplicationInfo(packageName, 0)
    }

    suspend fun onDataUsage() {
        while (true) {
            dataUsage.value = updateDataUsage(
                dataUsage.value,
                OnionMasq.getBytesReceivedForApp(applicationInfo.uid.toLong()),
                OnionMasq.getBytesSentForApp(applicationInfo.uid.toLong())
            )
            circuits.value = OnionMasq.getCircuitCountryCodesForAppUid(applicationInfo.uid)

            delay(1.seconds)
        }
    }

    fun getAppLabel(): String {
        return applicationInfo.loadLabel(appManager.packageManager).toString()
    }

    fun hasTorSupport(): Boolean {
        return appManager.isValidTorPoweredApp(applicationInfo.packageName)
    }

    fun updateRouting(enabled: Boolean) {
        isRouting.value = enabled
        appManager.updateAppRouting(enabled, applicationInfo.packageName)
        if (VpnStatusObservable.isVPNActive()) {
            VpnServiceCommand.startVpn(application)
        }
    }

    fun refreshCircuit() {
        try {
            OnionMasq.refreshCircuitsForApp(applicationInfo.uid.toLong())
        } catch (exception: ProxyStoppedException) {
            Log.e(TAG, "Failed to refresh circuit", exception)
        }
    }
}
