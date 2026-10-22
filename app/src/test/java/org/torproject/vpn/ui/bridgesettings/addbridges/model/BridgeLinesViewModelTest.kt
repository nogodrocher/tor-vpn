package org.torproject.vpn.ui.bridgesettings.addbridges.model

import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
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
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.vpn.VpnStatusObservable

class BridgeLinesViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private val validBridge =
        "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0"
    private val invalidBridge = "invalid_bridge_string"

    private val preferenceHelper = mockk<PreferenceHelper>(relaxed = true)

    private var vpnStarted = false
    private lateinit var viewModel: BridgeLinesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        every { preferenceHelper.bridgeLines } returns listOf(validBridge)

        mockkObject(VpnStatusObservable)
        every { VpnStatusObservable.isVPNActive() } returns true

        viewModel = BridgeLinesViewModel(
            preferenceHelper = preferenceHelper,
            startVpn = { vpnStarted = true }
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
        assertEquals(listOf(validBridge), state.bridgeLines)
        assertEquals(BridgeLinesViewModel.HelperText.SingleType(1, "obfs4"), state.helperText)
        assertFalse(state.hasError)
        assertTrue(state.isSaveEnabled)
    }

    @Test
    fun updateInputText_singleLineWithoutNewline() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.UpdateInputText("some text"))
        assertEquals("some text", viewModel.state.value.currentInputText)
        assertEquals(listOf(validBridge), viewModel.state.value.bridgeLines)
    }

    @Test
    fun updateInputText_withNewline_addsBridgeLine() = runTest(dispatcher) {
        val newBridge =
            "obfs4 192.0.2.2:443 1234567890abcdef1234567890abcdef12345678 cert=def iat-mode=0"
        viewModel.onEvent(BridgeLinesViewModel.Event.UpdateInputText("$newBridge\n"))

        assertEquals("", viewModel.state.value.currentInputText)
        assertTrue(viewModel.state.value.bridgeLines.contains(newBridge))
    }

    @Test
    fun addBridgeLine_duplicate_showsSnackbar() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.AddBridgeLine(validBridge))

        assertTrue(viewModel.state.value.showDuplicateSnackbar)

        viewModel.onEvent(BridgeLinesViewModel.Event.DismissDuplicateSnackbar)
        assertFalse(viewModel.state.value.showDuplicateSnackbar)
    }

    @Test
    fun removeBridgeLine_removesLine() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.RemoveBridgeLine(validBridge))

        assertTrue(viewModel.state.value.bridgeLines.isEmpty())
        assertEquals(BridgeLinesViewModel.HelperText.Empty, viewModel.state.value.helperText)
    }

    @Test
    fun editBridgeLine_unchipsToInputText() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.EditBridgeLine(validBridge))

        assertTrue(viewModel.state.value.bridgeLines.isEmpty())
        assertEquals(validBridge, viewModel.state.value.currentInputText)
    }

    @Test
    fun save_validLines_savesAndTriggersStartVpn() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.Save)

        verify { preferenceHelper.bridgeLines = listOf(validBridge) }
        verify { preferenceHelper.bridgeType = BridgeType.Manual }
        assertTrue(vpnStarted)
        assertTrue(viewModel.state.value.isSaveSuccess)
    }

    @Test
    fun save_emptyLines_savesAndSetsBridgeTypeNone() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.RemoveBridgeLine(validBridge))
        viewModel.onEvent(BridgeLinesViewModel.Event.Save)

        verify { preferenceHelper.bridgeLines = emptyList() }
        verify { preferenceHelper.bridgeType = BridgeType.None }
        assertTrue(viewModel.state.value.isSaveSuccess)
    }

    @Test
    fun saveEnabled_allBridgesRemoved_staysEnabledToClearSavedBridges() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.RemoveBridgeLine(validBridge))

        assertTrue(viewModel.state.value.isSaveEnabled)
    }

    @Test
    fun saveEnabled_noSavedBridges_disabledUntilInputOrBridgeAdded() = runTest(dispatcher) {
        every { preferenceHelper.bridgeLines } returns emptyList()
        val viewModel = BridgeLinesViewModel(preferenceHelper = preferenceHelper, startVpn = {})

        assertFalse(viewModel.state.value.isSaveEnabled)

        viewModel.onEvent(BridgeLinesViewModel.Event.UpdateInputText("   "))
        assertFalse(viewModel.state.value.isSaveEnabled)

        viewModel.onEvent(BridgeLinesViewModel.Event.UpdateInputText("obfs4"))
        assertTrue(viewModel.state.value.isSaveEnabled)

        viewModel.onEvent(BridgeLinesViewModel.Event.UpdateInputText(""))
        assertFalse(viewModel.state.value.isSaveEnabled)

        viewModel.onEvent(BridgeLinesViewModel.Event.AddBridgeLine(validBridge))
        assertTrue(viewModel.state.value.isSaveEnabled)

        viewModel.onEvent(BridgeLinesViewModel.Event.RemoveBridgeLine(validBridge))
        assertFalse(viewModel.state.value.isSaveEnabled)
    }

    @Test
    fun save_invalidLines_doesNotSave() = runTest(dispatcher) {
        viewModel.onEvent(BridgeLinesViewModel.Event.AddBridgeLine(invalidBridge))

        assertTrue(viewModel.state.value.hasError)
        assertEquals(
            BridgeLinesViewModel.HelperText.InvalidBridges(1, 2),
            viewModel.state.value.helperText
        )
        assertFalse(viewModel.state.value.isSaveEnabled)

        viewModel.onEvent(BridgeLinesViewModel.Event.Save)

        assertFalse(viewModel.state.value.isSaveSuccess)
    }
}
