package org.torproject.vpn.ui.appsearch.model

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.torproject.vpn.database.app.App
import org.torproject.vpn.extensions.observe
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.RECENT_SEARCHES
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

@OptIn(ExperimentalCoroutinesApi::class)
class AppSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val appManager = AppManager(application)
    private val preferenceHelper = PreferenceHelper(application)

    private val _query = MutableStateFlow("")
    val searchResults: StateFlow<PagingData<App>>
        field = MutableStateFlow(PagingData.empty())

    val searchQueries = preferenceHelper.observe(RECENT_SEARCHES, viewModelScope) {
        preferenceHelper.recentSearches
    }

    init {
        _query.flatMapLatest { query ->
            Pager(
                config = PagingConfig(enablePlaceholders = false, pageSize = 20),
                pagingSourceFactory = { appManager.search(query) }
            ).flow
        }
            .distinctUntilChanged()
            .cachedIn(viewModelScope)
            .onEach { searchResults.value = it }
            .launchIn(viewModelScope)
    }

    fun search(query: String) {
        _query.value = query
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
