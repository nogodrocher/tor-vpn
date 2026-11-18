package org.torproject.vpn.ui.bridgesettings.addbridges

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.torproject.vpn.R
import org.torproject.vpn.ui.bridgesettings.addbridges.model.BridgeLinesViewModel
import org.torproject.vpn.utils.getString

class BridgeLinesScreenTest {

    @Test
    fun initialState_rendersTitleAndDescription() = runComposeUiTest {
        val state = BridgeLinesViewModel.State(
            bridgeLines = emptyList(),
            helperText = BridgeLinesViewModel.HelperText.Empty
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.add_bridge)).assertIsDisplayed()
        onNodeWithText(getString(R.string.bridge_address_dialog_description)).assertIsDisplayed()
        onNodeWithText(getString(R.string.action_paste_bridges)).assertIsDisplayed()
    }

    @Test
    fun navigateUp_clicksBackButton_triggersOnNavigateUpCallback() = runComposeUiTest {
        var navigatedUp = false
        val state = BridgeLinesViewModel.State()

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            ) { navigatedUp = true }
        }
        waitForIdle()

        onNodeWithContentDescription(getString(R.string.accessibility_back_button)).performClick()
        waitForIdle()

        assertTrue(navigatedUp)
    }

    @Test
    fun loadedBridgeLine_displaysBridgeChipText() = runComposeUiTest {
        val bridgeLine =
            "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0"
        val state = BridgeLinesViewModel.State(
            bridgeLines = listOf(bridgeLine),
            helperText = BridgeLinesViewModel.HelperText.SingleType(1, "obfs4")
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText(bridgeLine).assertIsDisplayed()
    }

    @Test
    fun editBridgeLine_clicksBridgeChip_emitsEditBridgeLineEvent() = runComposeUiTest {
        var receivedEvent: BridgeLinesViewModel.Event? = null
        val bridgeLine =
            "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0"
        val state = BridgeLinesViewModel.State(
            bridgeLines = listOf(bridgeLine)
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }
        waitForIdle()

        onNodeWithText(bridgeLine).performClick()
        waitForIdle()

        assertTrue(receivedEvent is BridgeLinesViewModel.Event.EditBridgeLine)
        assertEquals(
            bridgeLine,
            (receivedEvent as BridgeLinesViewModel.Event.EditBridgeLine).line
        )
    }

    @Test
    fun saveAction_clicksSaveButton_emitsSaveEvent() = runComposeUiTest {
        var receivedEvent: BridgeLinesViewModel.Event? = null
        val state = BridgeLinesViewModel.State(
            bridgeLines = emptyList(),
            hasSavedBridges = true
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.action_save)).performClick()
        waitForIdle()

        assertEquals(BridgeLinesViewModel.Event.Save, receivedEvent)
    }

    @Test
    fun emptyState_withoutSavedBridges_disablesSaveButton() = runComposeUiTest {
        setContent {
            BridgeLinesScreen(state = BridgeLinesViewModel.State())
        }
        waitForIdle()

        onNodeWithText(getString(R.string.action_save)).assertIsNotEnabled()
    }

    @Test
    fun invalidBridgeLine_disablesSaveButton() = runComposeUiTest {
        val state = BridgeLinesViewModel.State(
            bridgeLines = listOf("invalid_bridge_format"),
            hasError = true
        )

        setContent {
            BridgeLinesScreen(state = state)
        }
        waitForIdle()

        onNodeWithText(getString(R.string.action_save)).assertIsNotEnabled()
    }

    @Test
    fun removeBridge_clicksRemoveIcon_emitsRemoveBridgeLineEvent() = runComposeUiTest {
        var receivedEvent: BridgeLinesViewModel.Event? = null
        val bridgeLine =
            "obfs4 192.0.2.1:443 1234567890abcdef1234567890abcdef12345678 cert=abc iat-mode=0"
        val state = BridgeLinesViewModel.State(
            bridgeLines = listOf(bridgeLine)
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }
        waitForIdle()

        onNodeWithContentDescription(getString(R.string.remove_bridge)).performClick()
        waitForIdle()

        assertTrue(receivedEvent is BridgeLinesViewModel.Event.RemoveBridgeLine)
        assertEquals(
            bridgeLine,
            (receivedEvent as BridgeLinesViewModel.Event.RemoveBridgeLine).line
        )
    }

    @Test
    fun inputTextChange_typesInTextField_emitsUpdateInputTextEvent() = runComposeUiTest {
        var receivedEvent: BridgeLinesViewModel.Event? = null
        val state = BridgeLinesViewModel.State(
            currentInputText = ""
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }
        waitForIdle()

        onNode(hasSetTextAction()).performTextInput("obfs4 ")

        assertTrue(receivedEvent is BridgeLinesViewModel.Event.UpdateInputText)
        assertEquals(
            "obfs4 ",
            (receivedEvent as BridgeLinesViewModel.Event.UpdateInputText).text
        )
    }

    @Test
    fun bridgeTypeRow_displaysBridgeTypeChips() = runComposeUiTest {
        val state = BridgeLinesViewModel.State()

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.snowflake_label)).assertIsDisplayed()
        onNodeWithText(getString(R.string.obfs4_label)).assertIsDisplayed()
        onNodeWithText(getString(R.string.webtunnel_label)).assertIsDisplayed()
    }

    @Test
    fun saveSuccess_resetsSuccessStateAndNavigatesUp() = runComposeUiTest {
        var resetEventEmitted = false
        var navigatedUp = false
        val state = BridgeLinesViewModel.State(
            isSaveSuccess = true
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = { event ->
                    if (event is BridgeLinesViewModel.Event.ResetSaveSuccess) {
                        resetEventEmitted = true
                    }
                }
            ) { navigatedUp = true }
        }
        waitForIdle()

        assertTrue(resetEventEmitted)
        assertTrue(navigatedUp)
    }

    @Test
    fun helperText_singleType_displaysFormattedText() = runComposeUiTest {
        val typeLabel = getString(R.string.obfs4_label)
        val state = BridgeLinesViewModel.State(
            helperText = BridgeLinesViewModel.HelperText.SingleType(1, "obfs4")
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText("1 $typeLabel", substring = true).assertIsDisplayed()
    }

    @Test
    fun helperText_multipleTypes_displaysFormattedText() = runComposeUiTest {
        val state = BridgeLinesViewModel.State(
            helperText = BridgeLinesViewModel.HelperText.MultipleTypes(2)
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText("2", substring = true).assertIsDisplayed()
    }

    @Test
    fun helperText_invalidBridges_displaysFormattedText() = runComposeUiTest {
        val state = BridgeLinesViewModel.State(
            helperText = BridgeLinesViewModel.HelperText.InvalidBridges(1, 1),
            hasError = true
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText("1", substring = true).assertIsDisplayed()
    }

    @Test
    fun invalidBridgeLine_displaysBridgeChip() = runComposeUiTest {
        val invalidBridgeLine = "invalid_bridge_format"
        val state = BridgeLinesViewModel.State(
            bridgeLines = listOf(invalidBridgeLine),
            hasError = true
        )

        setContent {
            BridgeLinesScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText(invalidBridgeLine).assertIsDisplayed()
        onNodeWithContentDescription(getString(R.string.remove_bridge)).assertIsDisplayed()
    }
}
