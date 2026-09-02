package org.torproject.vpn.ui.exitselection.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.torproject.onionmasq.OnionMasq
import org.torproject.vpn.extensions.observe
import org.torproject.vpn.utils.Country
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.EXIT_NODE_COUNTRY

class ExitSelectionViewModel(application: Application) : AndroidViewModel(application) {

    private val TAG = ExitSelectionViewModel::class.java.simpleName

    private val preferenceHelper = PreferenceHelper(application)

    val currentExit = preferenceHelper.observe(EXIT_NODE_COUNTRY, viewModelScope) {
        preferenceHelper.exitNodeCountry
    }

    private val relayCountries = preferenceHelper.relayCountries
    val availableExits: StateFlow<List<Country>>
        field = MutableStateFlow(
            when {
                relayCountries.isEmpty() -> Country.entries

                else -> {
                    Country.entries.filter { country ->
                        country == Country.RANDOM || country.code in relayCountries
                    }
                }
            }
        )

    fun setExit(country: Country) {
        try {
            when (country) {
                Country.RANDOM -> OnionMasq.setCountryCode(null)
                else -> OnionMasq.setCountryCode(country.code)
            }
            OnionMasq.refreshCircuits()
            preferenceHelper.exitNodeCountry = country
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to set exit for ${country.code}", exception)
        }
    }
}
