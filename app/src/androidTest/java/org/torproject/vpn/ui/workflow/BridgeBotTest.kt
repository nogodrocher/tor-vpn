package org.torproject.vpn.ui.workflow

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.utils.getString

@LargeTest
class BridgeBotTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    // This test covers the bridge bot flow, not the notification permission dialog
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
    fun testBridgeBotFlow() {
        // Launch App.
        scenario = BridgeWorkflowHelper.arrangeMainActivity()

        // 1. Home / Connect Screen initial state
        BridgeWorkflowHelper.verifyConnectScreenInitialState()

        BridgeWorkflowHelper.navigateToBridgesScreen(composeTestRule)
        requestBridgesFromBridgeBot()
        BridgeWorkflowHelper.navigateToConnectScreen(composeTestRule)
        BridgeWorkflowHelper.reconnect(device)
    }

    private fun requestBridgesFromBridgeBot() {
        // Click "Bridge bot" item on Bridge Settings screen
        composeTestRule.onNodeWithText(getString(R.string.bridge_bot)).performClick()

        // Bridge Bot screen (Idle state)
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onNodeWithText(getString(R.string.bot_msg_welcome)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.bot_msg_welcome)).assertIsDisplayed()
        composeTestRule.onNodeWithText(getString(R.string.new_bridges)).assertIsDisplayed()

        // Click "New Bridges" button
        composeTestRule.onNodeWithText(getString(R.string.new_bridges)).performClick()

        // Bridge Bot screen (Fetching state)
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onNodeWithText(getString(R.string.fetching_bridges)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.fetching_bridges)).assertIsDisplayed()

        // Bridge Bot screen (Success state)
        composeTestRule.waitUntil(timeoutMillis = 60_000) {
            composeTestRule.onNodeWithText(getString(R.string.bot_msg_results)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.bot_msg_results)).assertIsDisplayed()
        composeTestRule.onNodeWithText(getString(R.string.use_bridges)).assertIsDisplayed()

        // Click "Use bridges" button to save bridges and return
        composeTestRule.onNodeWithText(getString(R.string.use_bridges)).performClick()

        // Return to Bridge Settings screen with "Added by you" bridges configured
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onNodeWithText(getString(R.string.added_by_you)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.added_by_you)).assertIsDisplayed()
    }
}
