package org.torproject.vpn.ui.configure.model

import android.app.Application
import android.content.SharedPreferences
import android.widget.CompoundButton
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.torproject.vpn.R
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.utils.bridgeType
import org.torproject.vpn.utils.capitalizeFirstChar
import org.torproject.vpn.utils.getBridgeTypeLabel
import org.torproject.vpn.vpn.ConnectionState.CONNECTED
import org.torproject.vpn.vpn.VpnStatusObservable
import java.util.Locale

class ConfigureFragmentViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        val TAG = ConfigureFragmentViewModel::class.java.simpleName
    }
    private val preferenceHelper = PreferenceHelper(application)


    val startOnBoot: StateFlow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (PreferenceHelper.START_ON_BOOT == changedKey) {
                trySend(preferenceHelper.startOnBoot)
            }
        }
        trySend(preferenceHelper.startOnBoot)
        preferenceHelper.registerListener(listener)
        awaitClose { preferenceHelper.unregisterListener(listener) }
    }.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        preferenceHelper.startOnBoot
    )

    val verboseLogs: StateFlow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (PreferenceHelper.VERBOSE_LOGGING == changedKey) {
                trySend(preferenceHelper.verboseLogging)
            }
        }
        trySend(preferenceHelper.verboseLogging)
        preferenceHelper.registerListener(listener)
        awaitClose { preferenceHelper.unregisterListener(listener) }
    }.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        preferenceHelper.verboseLogging
    )

    val exitNodeCountry: String
        get() {
            val app = getApplication<Application>()
            val automaticExitNode = app.getString(R.string.exit_location_automatic)
            if (preferenceHelper.automaticExitNodeSelection) {
                return automaticExitNode
            }
            return preferenceHelper.exitNodeCountry?.let { countryCode ->
                Locale.Builder().setRegion(countryCode).build().displayCountry
            } ?: automaticExitNode
        }

    val selectedBridgeType: String
        get() {
            return when(preferenceHelper.bridgeType) {
                    BridgeType.None -> application.getString(R.string.no_bridge)
                    BridgeType.Snowflake -> application.getString(R.string.snowflake_built_in)
                    BridgeType.Obfs4 -> application.getString(R.string.obfs4_built_in)
                    BridgeType.Manual -> preferenceHelper.bridgeLines.toList().let { bridgeLines->
                        val uniqueTypes = bridgeLines.mapNotNull { it.bridgeType() }.toSet()

                        if (uniqueTypes.size > 1) {
                            application.getString(R.string.multiple_added_by_you)
                        }
                        var label: String = application.getString(R.string.bridge_type_added_by_you,
                            getBridgeTypeLabel(application, uniqueTypes.first())).trim()
                        if (label.startsWith("(") && label.endsWith(")")) {
                            label = label.substring(1, label.length - 1).capitalizeFirstChar()
                        }
                        return label
                    }
                }

        }

    val connectionState = VpnStatusObservable.statusLiveData
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = VpnStatusObservable.statusLiveData.value
        )

    val exitNodeSelectionEnabled = connectionState.map { state ->
        return@map state == CONNECTED
    }.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        false
    )

    private val allAppsProtected: StateFlow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (PreferenceHelper.PROTECT_ALL_APPS == changedKey) {
                trySend(preferenceHelper.protectAllApps)
            }
        }
        trySend(preferenceHelper.protectAllApps)
        preferenceHelper.registerListener(listener)
        awaitClose { preferenceHelper.unregisterListener(listener) }
    }.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        preferenceHelper.protectAllApps
    )

    private val someAppsProtected: StateFlow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (PreferenceHelper.PROTECTED_APPS == changedKey) {
                trySend(preferenceHelper.protectedApps.isNotEmpty())
            }
        }
        trySend(preferenceHelper.protectedApps.isNotEmpty())
        preferenceHelper.registerListener(listener)
        awaitClose { preferenceHelper.unregisterListener(listener) }
    }.stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        preferenceHelper.protectedApps.isNotEmpty()
    )

    fun onStartOnBootChanged(compoundButton: CompoundButton, isChecked: Boolean) {
        if (compoundButton.isPressed) {
            preferenceHelper.startOnBoot = isChecked
        }
    }

    val appProtectionLabel: StateFlow<String> = allAppsProtected.combine(someAppsProtected) { allApps, someApps ->
        if (allApps) {
            application.getString(R.string.apps_description_all_protected)
        } else if (someApps) {
            application.getString(R.string.label_some_protected)
        } else {
            application.getString(R.string.label_not_protected)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, "")
}