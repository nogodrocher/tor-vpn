package org.torproject.vpn.ui.approuting.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.insertSeparators
import androidx.paging.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.torproject.onionmasq.OnionMasq
import org.torproject.onionmasq.errors.ProxyStoppedException
import org.torproject.vpn.database.app.App
import org.torproject.vpn.database.app.Category
import org.torproject.vpn.database.app.Routing
import org.torproject.vpn.paging.PagingItem
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

class AppRoutingViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)

    private val TAG = AppRoutingViewModel::class.java.simpleName

    val isProtectAllAppsEnabled = appManager.globalRouting.map { routing ->
        routing == Routing.ALL
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)

    val torApps: StateFlow<PagingData<App>>
        field = MutableStateFlow(PagingData.empty())

    val nonTorApps: StateFlow<PagingData<PagingItem>>
        field = MutableStateFlow(PagingData.empty())

    init {
        loadApps()
    }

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

    private fun loadApps() {
        val pagingConfig = PagingConfig(enablePlaceholders = true, pageSize = 20)
        Pager(config = pagingConfig, pagingSourceFactory = { appManager.pagedTorApps })
            .flow
            .distinctUntilChanged()
            .cachedIn(viewModelScope)
            .onEach { torApps.value = it }
            .launchIn(viewModelScope)

        Pager(config = pagingConfig, pagingSourceFactory = { appManager.pagedNonTorApps })
            .flow
            .map { pagingData ->
                pagingData.insertSeparators<App, PagingItem> { before, after ->
                    if (after == null) return@insertSeparators null
                    if (before?.category != after.category) after.category else null
                }
            }
            .distinctUntilChanged()
            .cachedIn(viewModelScope)
            .onEach { nonTorApps.value = it }
            .launchIn(viewModelScope)
    }
}
