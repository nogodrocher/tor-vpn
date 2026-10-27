package org.torproject.vpn.ui.bridgesettings.model

import android.content.SharedPreferences
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.torproject.vpn.utils.GetBridgeBotAppDrawable
import org.torproject.vpn.utils.NavigateURI
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.vpn.VpnStatusObservable

class BridgeSettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val preferenceHelper = mockk<PreferenceHelper>(relaxed = true)
    private val getBridgeBotAppDrawable = mockk<GetBridgeBotAppDrawable>(relaxed = true)
    private val navigateURI = mockk<NavigateURI>(relaxed = true)

    private var listenerSlot = slot<SharedPreferences.OnSharedPreferenceChangeListener>()
    private var vpnStarted = false

    private lateinit var viewModel: BridgeSettingsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        every { preferenceHelper.bridgeType } returns BridgeType.None
        every { preferenceHelper.bridgeLines } returns emptyList()
        every { getBridgeBotAppDrawable() } returns emptyList()
        every { preferenceHelper.registerListener(capture(listenerSlot)) } returns Unit

        mockkObject(VpnStatusObservable)

        viewModel = BridgeSettingsViewModel(
            preferenceHelper = preferenceHelper,
            getBridgeBotAppDrawable = getBridgeBotAppDrawable,
            startVpn = { vpnStarted = true },
            navigateURI = navigateURI
        )
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_loadsFromPreferences() = runTest(dispatcher) {
        val state = viewModel.state.value
        assertEquals(BridgeType.None, state.bridgeType)
        assertTrue(state.bridgeLines.isEmpty())
        assertFalse(state.showBridgesAddedSnackbar)
    }

    @Test
    fun stateVisibilityFlags_computedCorrectly() {
        val stateDefault = BridgeSettingsViewModel.State()
        assertFalse(stateDefault.isManualOptionVisible)
        assertTrue(stateDefault.isAddBridgeEntryVisible)

        val stateManual = BridgeSettingsViewModel.State(bridgeType = BridgeType.Manual)
        assertTrue(stateManual.isManualOptionVisible)
        assertFalse(stateManual.isAddBridgeEntryVisible)

        val stateWithLines = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.None,
            bridgeLines = listOf("line1")
        )
        assertTrue(stateWithLines.isManualOptionVisible)
        assertFalse(stateWithLines.isAddBridgeEntryVisible)
    }

    @Test
    fun preferenceChangeListener_updatesStateAndSnackbar() = runTest(dispatcher) {
        val newLines = listOf("obfs4 192.0.2.1:443 1234567890abcdef cert=abc iat-mode=0")
        every { preferenceHelper.bridgeLines } returns newLines
        every { preferenceHelper.bridgeType } returns BridgeType.Manual

        // Unrelated key ignored
        listenerSlot.captured.onSharedPreferenceChanged(mockk(), "unrelated_key")
        assertFalse(viewModel.state.value.showBridgesAddedSnackbar)

        // BRIDGE_LINES update sets showBridgesAddedSnackbar to true
        listenerSlot.captured.onSharedPreferenceChanged(mockk(), PreferenceHelper.BRIDGE_LINES)
        val state = viewModel.state.value
        assertEquals(newLines, state.bridgeLines)
        assertEquals(BridgeType.Manual, state.bridgeType)
        assertTrue(state.showBridgesAddedSnackbar)
    }

    @Test
    fun resetOrDismissSnackbar_resetsStateFlag() = runTest(dispatcher) {
        val newLines = listOf("obfs4 192.0.2.1:443 1234567890abcdef cert=abc iat-mode=0")
        every { preferenceHelper.bridgeLines } returns newLines
        listenerSlot.captured.onSharedPreferenceChanged(mockk(), PreferenceHelper.BRIDGE_LINES)
        assertTrue(viewModel.state.value.showBridgesAddedSnackbar)

        viewModel.onEvent(BridgeSettingsViewModel.Event.ResetBridgesAddedSnackbar)
        assertFalse(viewModel.state.value.showBridgesAddedSnackbar)
    }

    @Test
    fun selectBridgeType_updatesPreferences_startsVpnOnlyIfActive() = runTest(dispatcher) {
        every { VpnStatusObservable.isVPNActive() } returns false
        viewModel.onEvent(BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Obfs4))
        verify { preferenceHelper.bridgeType = BridgeType.Obfs4 }
        assertFalse(vpnStarted)

        every { VpnStatusObservable.isVPNActive() } returns true
        viewModel.onEvent(BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Snowflake))
        verify { preferenceHelper.bridgeType = BridgeType.Snowflake }
        assertTrue(vpnStarted)
    }

    @Test
    fun botEvents_triggersNavigateURI() = runTest(dispatcher) {
        viewModel.onEvent(BridgeSettingsViewModel.Event.OpenBot(BridgeBotType.Email))
        coVerify { navigateURI(BridgeBotType.Email.uri, BridgeBotType.Email.errorMessageRes) }

        viewModel.onEvent(BridgeSettingsViewModel.Event.OpenBot(BridgeBotType.WebBrowser))
        coVerify {
            navigateURI(BridgeBotType.WebBrowser.uri, BridgeBotType.WebBrowser.errorMessageRes)
        }

        viewModel.onEvent(BridgeSettingsViewModel.Event.OpenBot(BridgeBotType.Telegram))
        coVerify { navigateURI(BridgeBotType.Telegram.uri, BridgeBotType.Telegram.errorMessageRes) }
    }

    @Test
    fun startVpnEvent_callsStartVpn() = runTest(dispatcher) {
        assertFalse(vpnStarted)
        viewModel.onEvent(BridgeSettingsViewModel.Event.StartVpn)
        assertTrue(vpnStarted)
    }
}
