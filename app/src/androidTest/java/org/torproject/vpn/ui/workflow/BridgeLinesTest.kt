package org.torproject.vpn.ui.workflow

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.circumvention.SettingsRequest
import org.torproject.vpn.utils.getString
import org.torproject.vpn.vpn.GetBridgeLines

@LargeTest
class BridgeLinesTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    // This test covers the bridge lines flow, not the notification permission dialog
    // (ConnectFragmentTest covers that). POST_NOTIFICATIONS only exists on API 33+.
    @get:Rule
    val notificationPermissionRule: TestRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TestRule { base, _ -> base }
        }

    private var device: UiDevice? = null
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setup() {
        val instrumentation = getInstrumentation()
        device = UiDevice.getInstance(instrumentation)
    }

    @After
    fun tearDown() {
        try {
            if (::scenario.isInitialized) {
                scenario.close()
            }
        } catch (_: Exception) {
            // Ignore scenario cleanup exceptions when secondary activities are launched
        }
    }

    @Test
    fun testBridgeLinesFlow() {
        // Launch App.
        scenario = BridgeWorkflowHelper.arrangeMainActivity()

        // 1. Home / Connect Screen initial state
        BridgeWorkflowHelper.verifyConnectScreenInitialState()

        BridgeWorkflowHelper.navigateToBridgesScreen(composeTestRule)
        addManualBridgeLines()
        BridgeWorkflowHelper.navigateToConnectScreen(composeTestRule)
        BridgeWorkflowHelper.reconnect(device)
    }

    private fun addManualBridgeLines() {
        // Click "Add a new bridge" item on Bridge Settings screen
        composeTestRule.onNodeWithText(getString(R.string.add_new_bridge)).performClick()

        // Provide Bridges screen
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onNodeWithText(getString(R.string.add_bridge)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.add_bridge)).assertIsDisplayed()

        // Confirm supported bridge types
        composeTestRule.onNodeWithText(getString(R.string.obfs4_label)).assertIsDisplayed()

        // Fetch bridge lines using GetBridgeLines and insert into text field
        val validBridge = runBlocking {
            GetBridgeLines().invoke(SettingsRequest(null, listOf("obfs4"))).joinToString("\n")
        }
        composeTestRule.onNode(hasSetTextAction()).performTextInput(validBridge)

        // Click "Save" button
        composeTestRule.onNodeWithText(getString(R.string.action_save)).performClick()

        // Return to Bridge Settings screen with "Added by you" bridges configured
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onNodeWithText(getString(R.string.added_by_you)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.added_by_you)).assertIsDisplayed()
    }
}
