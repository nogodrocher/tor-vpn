package org.torproject.vpn.ui.appdetail.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.circuit.CircuitCountryCodes
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.utils.updateDataUsage
import org.torproject.vpn.vpn.DataUsage
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

class AppDetailViewModel(
    private val application: Application,
    private val packageName: String
) : AndroidViewModel(application) {

    private val appManager = AppManager(application)

    private val TAG = AppDetailViewModel::class.java.simpleName

    val circuits: StateFlow<List<CircuitCountryCodes>>
        field = MutableStateFlow(emptyList())

    val dataUsage: StateFlow<DataUsage>
        field = MutableStateFlow(DataUsage())

    val app = appManager.getApp(packageName)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    suspend fun onDataUsage() {
        while (true) {
            app.value?.let {
                dataUsage.value = updateDataUsage(
                    dataUsage.value,
                    OnionMasq.getBytesReceivedForApp(it.uid.toLong()),
                    OnionMasq.getBytesSentForApp(it.uid.toLong())
                )
                circuits.value = OnionMasq.getCircuitCountryCodesForAppUid(it.uid)
            }

            delay(1.seconds)
        }
    }

    fun updateRouting(enabled: Boolean) {
        viewModelScope.launch {
            appManager.protectApp(enabled, packageName)
            if (VpnStatusObservable.isVPNActive()) {
                VpnServiceCommand.startVpn(application)
            }
        }
    }

    fun refreshCircuit() {
        try {
            OnionMasq.refreshCircuitsForApp(app.value!!.uid.toLong())
        } catch (exception: ProxyStoppedException) {
            Log.e(TAG, "Failed to refresh circuit", exception)
        }
    }

    companion object {
        fun factory(packageName: String) = viewModelFactory {
            initializer {
                AppDetailViewModel(
                    application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!,
                    packageName = packageName
                )
            }
        }
    }
}
