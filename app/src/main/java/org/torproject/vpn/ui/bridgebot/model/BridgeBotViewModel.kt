package org.torproject.vpn.ui.bridgebot.model

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.torproject.onionmasq.logging.LogObservable
import org.torproject.vpn.circumvention.CircumventionApiManager
import org.torproject.vpn.circumvention.SettingsRequest
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType

class BridgeBotViewModel(application: Application) : AndroidViewModel(application) {

    private val TAG: String = BridgeBotViewModel::class.java.simpleName

    private val preferenceHelper = PreferenceHelper(application)
    private val circumventionApiManager = CircumventionApiManager()

    val botState: StateFlow<BotState>
        field = MutableStateFlow(BotState.IDLE)

    val bridges: StateFlow<List<String>>
        field = MutableStateFlow(emptyList())

    fun requestBridges() {
        botState.value = BotState.FETCHING
        circumventionApiManager.getDefaults(
            request = SettingsRequest(null, listOf("obfs4")),
            onResult = { response ->
                bridges.value = response?.settings
                    ?.filter { it.bridges.source == "bridgedb" }
                    ?.map { it.bridges }
                    ?.flatMap { it.bridge_strings ?: emptyList() } ?: emptyList()
                when {
                    bridges.value.isEmpty() -> TODO()
                    else -> botState.value = BotState.SUCCESS
                }
            },
            onError = { error ->
                Log.e(TAG, "Error fetching bridges", error)
                LogObservable.getInstance().addLog("Error fetching bridges: ${error.message}")
                botState.value = BotState.IDLE
            }
        )
    }

    fun saveBridges() {
        preferenceHelper.bridgeLines = bridges.value
        preferenceHelper.bridgeType = when {
            bridges.value.isEmpty() -> BridgeType.None
            else -> BridgeType.Manual
        }
    }
}
