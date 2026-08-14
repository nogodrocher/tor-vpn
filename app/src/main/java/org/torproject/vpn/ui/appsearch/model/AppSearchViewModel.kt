package org.torproject.vpn.ui.appsearch.model

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import org.torproject.vpn.extensions.observe
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.RECENT_SEARCHES
import org.torproject.vpn.utils.distinctPagedFlow
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

@OptIn(ExperimentalCoroutinesApi::class)
class AppSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)
    private val preferenceHelper = PreferenceHelper(application)

    private val queryFlow = MutableStateFlow("")
    val searchResults = queryFlow.flatMapLatest { query ->
        distinctPagedFlow { appManager.search(query) }
    }.cachedIn(viewModelScope)

    val searchQueries = preferenceHelper.observe(RECENT_SEARCHES, viewModelScope) {
        preferenceHelper.recentSearches
    }

    fun search(query: String) {
        queryFlow.value = query
    }

    fun updateRouting(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            appManager.protectApp(enabled, packageName)
            if (VpnStatusObservable.isVPNActive()) {
                VpnServiceCommand.startVpn(application)
            }
        }
    }

    fun saveSearchQuery(query: String) {
        // We don't want to save empty or duplicate queries
        if (query.isBlank() || searchQueries.value.any { it.equals(query, ignoreCase = true) }) {
            return
        }

        val recentSearches = searchQueries.value.toMutableList().apply {
            add(0, query)
        }
        val limitedSearches = when {
            recentSearches.size >= 5 -> recentSearches.take(5)
            else -> recentSearches
        }

        preferenceHelper.recentSearches = limitedSearches
    }

    fun clearSearchQueries() {
        preferenceHelper.recentSearches = emptyList()
    }
}
