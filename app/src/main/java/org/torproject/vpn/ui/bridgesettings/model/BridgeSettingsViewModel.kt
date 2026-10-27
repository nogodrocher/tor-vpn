package org.torproject.vpn.ui.bridgesettings.model

import android.content.SharedPreferences
import android.graphics.drawable.Drawable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import org.torproject.vpn.utils.GetBridgeBotAppDrawable
import org.torproject.vpn.utils.NavigateURI
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.vpn.VpnStatusObservable

class BridgeSettingsViewModel(
    private val preferenceHelper: PreferenceHelper,
    private val getBridgeBotAppDrawable: GetBridgeBotAppDrawable,
    private val startVpn: () -> Unit,
    private val navigateURI: NavigateURI
) : ViewModel() {

    private val _state = MutableStateFlow(
        State(
            bridgeType = preferenceHelper.bridgeType,
            bridgeLines = preferenceHelper.bridgeLines.toList(),
            appDrawables = getBridgeBotAppDrawable()
        )
    )
    val state: StateFlow<State> = _state.asStateFlow()

    private val events = MutableSharedFlow<Event>(extraBufferCapacity = 1)

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener {
            _,
            key
        ->
        if (key == PreferenceHelper.BRIDGE_TYPE || key == PreferenceHelper.BRIDGE_LINES) {
            val newLines = preferenceHelper.bridgeLines.toList()
            val newType = preferenceHelper.bridgeType
            val showSnackbar = key == PreferenceHelper.BRIDGE_LINES &&
                newLines.isNotEmpty() &&
                newLines != _state.value.bridgeLines

            _state.update { currentState ->
                currentState.copy(
                    bridgeType = newType,
                    bridgeLines = newLines,
                    showBridgesAddedSnackbar = showSnackbar || currentState.showBridgesAddedSnackbar
                )
            }
        }
    }

    init {
        preferenceHelper.registerListener(preferenceChangeListener)
        events
            .filterIsInstance<Event.SelectBridgeType>()
            .onEach {
                preferenceHelper.bridgeType = it.bridgeType
                updateVPNSettings()
            }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.OpenBot>()
            .onEach { navigateURI(it.botType.uri, it.botType.errorMessageRes) }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.DismissBridgesAddedSnackbar>()
            .onEach {
                _state.update { currentState ->
                    currentState.copy(showBridgesAddedSnackbar = false)
                }
            }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.ResetBridgesAddedSnackbar>()
            .onEach {
                _state.update { currentState ->
                    currentState.copy(showBridgesAddedSnackbar = false)
                }
            }
            .launchIn(viewModelScope)

        events
            .filterIsInstance<Event.StartVpn>()
            .onEach { startVpn() }
            .launchIn(viewModelScope)
    }

    override fun onCleared() {
        preferenceHelper.unregisterListener(preferenceChangeListener)
    }

    fun onEvent(event: Event) = events.tryEmit(event)

    private fun updateVPNSettings() {
        if (VpnStatusObservable.isVPNActive()) {
            startVpn()
        }
    }

    data class State(
        val bridgeType: BridgeType = BridgeType.None,
        val bridgeLines: List<String> = emptyList(),
        val appDrawables: List<Pair<BridgeBotType, Drawable>> = emptyList(),
        val showBridgesAddedSnackbar: Boolean = false
    ) {
        val isManualOptionVisible: Boolean
            get() = bridgeType == BridgeType.Manual || bridgeLines.isNotEmpty()

        val isAddBridgeEntryVisible: Boolean
            get() = bridgeType != BridgeType.Manual && bridgeLines.isEmpty()
    }

    sealed interface Event {
        data class SelectBridgeType(val bridgeType: BridgeType) : Event
        data class OpenBot(val botType: BridgeBotType) : Event
        data object DismissBridgesAddedSnackbar : Event
        data object ResetBridgesAddedSnackbar : Event
        data object StartVpn : Event
    }
}
