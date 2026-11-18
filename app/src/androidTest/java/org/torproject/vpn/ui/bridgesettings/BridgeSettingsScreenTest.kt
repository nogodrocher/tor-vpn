package org.torproject.vpn.ui.bridgesettings

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.torproject.vpn.R
import org.torproject.vpn.ui.bridgesettings.model.BridgeBotType
import org.torproject.vpn.ui.bridgesettings.model.BridgeSettingsViewModel
import org.torproject.vpn.utils.PreferenceHelper.Companion.BridgeType
import org.torproject.vpn.utils.getString

class BridgeSettingsScreenTest {

    @Test
    fun initialState_rendersTitleAndBridgeOptions() = runComposeUiTest {
        val state = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.None
        )

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = {}
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.bridges)).assertIsDisplayed()
        onNodeWithText(getString(R.string.use_a_bridge_info)).assertIsDisplayed()
        onNodeWithText(getString(R.string.bridge_option_no_bridge)).assertIsDisplayed()
        onNodeWithText(getString(R.string.obfs4_built_in)).assertIsDisplayed()
        onNodeWithText(getString(R.string.snowflake)).assertIsDisplayed()
        onNodeWithText(getString(R.string.add_new_bridge)).assertIsDisplayed()
    }

    @Test
    fun navigateUp_clicksBackButton_triggersCallback() = runComposeUiTest {
        var navigatedUp = false
        val state = BridgeSettingsViewModel.State()

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = {},
                onNavigateUp = { navigatedUp = true }
            )
        }
        waitForIdle()

        onNodeWithContentDescription(getString(R.string.accessibility_back_button)).performClick()
        waitForIdle()

        assertTrue(navigatedUp)
    }

    @Test
    fun selectBridgeTypeOptions_clickEmitsCorrespondingEvent() = runComposeUiTest {
        val events = mutableListOf<BridgeSettingsViewModel.Event>()
        val state = BridgeSettingsViewModel.State(bridgeType = BridgeType.None)

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = { events.add(it) }
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.bridge_option_no_bridge)).performClick()
        waitForIdle()
        onNodeWithText(getString(R.string.obfs4_built_in)).performClick()
        waitForIdle()
        onNodeWithText(getString(R.string.snowflake)).performClick()
        waitForIdle()

        assertEquals(
            listOf(
                BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.None),
                BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Obfs4),
                BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Snowflake)
            ),
            events
        )
    }

    @Test
    fun addNewBridgeEntry_clickTriggersNavigation() = runComposeUiTest {
        var navigated = false
        val state = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.None,
            bridgeLines = emptyList()
        )

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = {},
                onNavigateToBridgeLines = { navigated = true }
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.add_new_bridge)).performClick()
        waitForIdle()

        assertTrue(navigated)
    }

    @Test
    fun manualOption_clickEditAndRow_triggersNavigationAndEvent() = runComposeUiTest {
        var navigated = false
        var receivedEvent: BridgeSettingsViewModel.Event? = null
        val state = BridgeSettingsViewModel.State(
            bridgeType = BridgeType.Manual,
            bridgeLines = listOf("obfs4 192.0.2.1:443 1234567890abcdef cert=abc iat-mode=0")
        )

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = { receivedEvent = it },
                onNavigateToBridgeLines = { navigated = true }
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.added_by_you)).assertIsDisplayed()
        onNodeWithContentDescription(getString(R.string.edit_bridges)).performClick()
        waitForIdle()
        assertTrue(navigated)

        onNodeWithText(getString(R.string.added_by_you)).performClick()
        waitForIdle()
        assertEquals(
            BridgeSettingsViewModel.Event.SelectBridgeType(BridgeType.Manual),
            receivedEvent
        )
    }

    @Test
    fun botAndAppDrawablesItems_click_triggersCallbacksAndEmitsEvents() = runComposeUiTest {
        var navigatedToBot = false
        val events = mutableListOf<BridgeSettingsViewModel.Event>()
        val dummyDrawable = ColorDrawable(Color.TRANSPARENT)
        val state = BridgeSettingsViewModel.State(
            appDrawables = listOf(
                BridgeBotType.Email,
                BridgeBotType.WebBrowser
            ).map { it to dummyDrawable }
        )

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = { events.add(it) },
                onNavigateToBridgeBot = { navigatedToBot = true }
            )
        }

        waitForIdle()

        onNodeWithText(getString(R.string.bridge_bot)).performClick()
        waitForIdle()
        assertTrue(navigatedToBot)

        state.appDrawables.forEach { (botType, _) ->
            onNodeWithText(getString(botType.titleRes)).performClick()
            waitForIdle()
        }

        assertEquals(
            state.appDrawables.map { BridgeSettingsViewModel.Event.OpenBot(it.first) },
            events
        )
    }

    @Test
    fun botAndAppDrawablesItems_whenTelegramNotAvailable_telegramItemNotDisplayed() =
        runComposeUiTest {
            val dummyDrawable = ColorDrawable(Color.TRANSPARENT)
            val state = BridgeSettingsViewModel.State(
                appDrawables = listOf(
                    BridgeBotType.Email,
                    BridgeBotType.WebBrowser
                ).map { it to dummyDrawable }
            )

            setContent {
                BridgeSettingsScreen(
                    state = state,
                    onEvent = {}
                )
            }

            waitForIdle()
            onNodeWithText(getString(R.string.email_providers)).assertIsDisplayed()
            onNodeWithText(getString(R.string.web)).assertIsDisplayed()
            onNodeWithText(getString(R.string.telegram)).assertDoesNotExist()
        }

    @Test
    fun bridgesAddedSnackbar_clicksConnect_emitsStartVpnAndResetEvents() = runComposeUiTest {
        val events = mutableListOf<BridgeSettingsViewModel.Event>()
        val state = BridgeSettingsViewModel.State(
            showBridgesAddedSnackbar = true
        )

        setContent {
            BridgeSettingsScreen(
                state = state,
                onEvent = { events.add(it) }
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.bridges_added)).assertIsDisplayed()
        onNodeWithText(getString(R.string.action_connect)).assertIsDisplayed()
        onNodeWithText(getString(R.string.action_connect)).performClick()
        waitForIdle()

        assertEquals(
            listOf(
                BridgeSettingsViewModel.Event.StartVpn,
                BridgeSettingsViewModel.Event.ResetBridgesAddedSnackbar
            ),
            events
        )
    }
}
