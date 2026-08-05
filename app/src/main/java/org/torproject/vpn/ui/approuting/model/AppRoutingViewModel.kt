package org.torproject.vpn.ui.approuting.model

import android.app.Application
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.insertSeparators
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
import org.torproject.vpn.paging.PagingItem
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

class AppRoutingViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)

    private val TAG = AppRoutingViewModel::class.java.simpleName

    val isProtectAllAppsEnabled = appManager.globalRouting.map { routing ->
        routing.isProtectingAllApps
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)

    val torApps: StateFlow<PagingData<App>>
        field = MutableStateFlow(PagingData.empty())

    val nonTorApps: StateFlow<PagingData<PagingItem>>
        field = MutableStateFlow(PagingData.empty())

    val categoryCount = appManager.categoryCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())

    val categoryExpansionState: Map<Category, Boolean>
        field = mutableStateMapOf<Category, Boolean>().apply {
            putAll(Category.entries.associateWith { it.isExpandedByDefault })
        }
    private val categoryExpansionFlow = snapshotFlow { categoryExpansionState.toMap() }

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

    fun updateExpansionState(category: Category, isExpanded: Boolean) {
        categoryExpansionState[category] = isExpanded
    }

    private fun loadApps() {
        val pagingConfig = PagingConfig(enablePlaceholders = false, pageSize = 20)
        Pager(config = pagingConfig, pagingSourceFactory = { appManager.pagedTorApps })
            .flow
            .distinctUntilChanged()
            .cachedIn(viewModelScope)
            .onEach { torApps.value = it }
            .launchIn(viewModelScope)

        Pager(config = pagingConfig, pagingSourceFactory = { appManager.pagedNonTorApps })
            .flow
            .cachedIn(viewModelScope)
            .map { pagingData ->
                pagingData.insertSeparators<App, PagingItem> { before, after ->
                    if (after == null) return@insertSeparators null
                    if (before?.category != after.category) after.category else null
                }
            }
            .combine(categoryExpansionFlow) { pagingData, expansionMap ->
                pagingData.filter { pagingItem ->
                    when (pagingItem) {
                        is App -> {
                            !pagingItem.category.canExpand
                                    || expansionMap.getValue(pagingItem.category)
                        }

                        else -> true
                    }
                }
            }
            .distinctUntilChanged()
            .onEach { nonTorApps.value = it }
            .launchIn(viewModelScope)
    }
}
