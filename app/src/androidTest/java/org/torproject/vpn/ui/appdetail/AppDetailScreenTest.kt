package org.torproject.vpn.ui.appdetail

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.torproject.onionmasq.circuit.CircuitCountryCodes
import org.torproject.vpn.R
import org.torproject.vpn.database.app.App
import org.torproject.vpn.database.app.Category
import org.torproject.vpn.ui.appdetail.model.AppDetailViewModel

class AppDetailScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun nullApp_rendersScreen() {
        val state = AppDetailViewModel.State(app = null)

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }
    }

    @Test
    fun loadedApp_displaysAppName() {
        val testApp = App(
            packageName = "com.example.test",
            name = "Test Application",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10001
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }

        composeTestRule.onNodeWithText("Test Application").assertIsDisplayed()
    }

    @Test
    fun navigateUp_clicksBackButton_triggersOnNavigateUpCallback() {
        var navigatedUp = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.test",
            name = "Test App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10001
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {},
                onNavigateUp = { navigatedUp = true }
            )
        }

        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.accessibility_back_button)
        ).performClick()

        assertTrue(navigatedUp)
    }

    @Test
    fun torSupportedApp_displaysTorSupportDetails() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "org.torproject.torbrowser",
            name = "Tor Browser",
            category = Category.TOR,
            isRoutingEnabled = true,
            uid = 10002
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.tor_powered_app)
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.action_open_app, testApp.name)
        ).assertIsDisplayed()
    }

    @Test
    fun openAppAction_canOpenAppTrue_emitsOpenAppEvent() {
        var receivedEvent: AppDetailViewModel.Event? = null
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "org.torproject.torbrowser",
            name = "Tor Browser",
            category = Category.TOR,
            isRoutingEnabled = true,
            uid = 10002
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            canOpenApp = true,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.action_open_app, testApp.name)
        ).performClick()

        assertTrue(receivedEvent is AppDetailViewModel.Event.OpenApp)
        assertEquals(testApp, (receivedEvent as AppDetailViewModel.Event.OpenApp).app)
    }

    @Test
    fun torSupportedApp_refreshMenuButtonNotShown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "org.torproject.torbrowser",
            name = "Tor Browser",
            category = Category.TOR,
            isRoutingEnabled = true,
            uid = 10002
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }

        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.action_refresh)
        ).assertDoesNotExist()
    }

    @Test
    fun nonTorApp_displaysDataUsageAndProtectionOption() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.nontor",
            name = "Non Tor App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10003
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }

        composeTestRule.onNodeWithText(context.getString(R.string.up)).assertIsDisplayed()
        composeTestRule.onNodeWithText(context.getString(R.string.down)).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            context.getString(R.string.action_protect_this_app)
        ).assertIsDisplayed()
    }

    @Test
    fun nonTorApp_withCircuits_displaysCircuitsSection() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.nontor",
            name = "Non Tor App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10004
        )
        val circuits = listOf(
            CircuitCountryCodes(arrayListOf("US", "DE", "FR"))
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            circuits = circuits,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }

        composeTestRule.onNodeWithText(context.getString(R.string.circuits)).assertIsDisplayed()
    }

    @Test
    fun toggleProtection_emitsUpdateRoutingEvent() {
        var receivedEvent: AppDetailViewModel.Event? = null
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.test",
            name = "Test App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10005
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }

        composeTestRule.onNodeWithText(
            context.getString(R.string.action_protect_this_app)
        ).performClick()

        assertTrue(receivedEvent is AppDetailViewModel.Event.UpdateRouting)
        assertEquals(false, (receivedEvent as AppDetailViewModel.Event.UpdateRouting).enabled)
    }

    @Test
    fun refreshCircuitAction_showsDialogAndEmitsRefreshCircuitEvent() {
        var receivedEvent: AppDetailViewModel.Event? = null
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.test",
            name = "Test App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10006
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }

        // Click refresh icon button in top bar menu
        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.action_refresh)
        ).performClick()

        // Verify refresh confirmation dialog appears
        composeTestRule.onNodeWithText(
            context.getString(R.string.reload_app_circuits)
        ).assertIsDisplayed()

        // Confirm dialog
        composeTestRule.onNodeWithText(
            context.getString(R.string.action_refresh)
        ).performClick()

        // Verify RefreshCircuit event was emitted
        assertEquals(AppDetailViewModel.Event.RefreshCircuit, receivedEvent)
    }

    @Test
    fun refreshCircuitDialog_cancelDismissesDialogWithoutEvent() {
        var receivedEvent: AppDetailViewModel.Event? = null
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.test",
            name = "Test App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10007
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = true
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = { event -> receivedEvent = event }
            )
        }

        // Click refresh icon button in top bar menu
        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.action_refresh)
        ).performClick()

        // Click Cancel in dialog
        composeTestRule.onNodeWithText(
            context.getString(R.string.action_cancel)
        ).performClick()

        // Verify no event was emitted
        assertNull(receivedEvent)
    }

    @Test
    fun vpnInactive_refreshMenuButtonNotShown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testApp = App(
            packageName = "com.example.test",
            name = "Test App",
            category = Category.OTHER,
            isRoutingEnabled = true,
            uid = 10008
        )
        val state = AppDetailViewModel.State(
            app = testApp,
            isVPNActive = false
        )

        composeTestRule.setContent {
            AppDetailScreen(
                state = state,
                onEvent = {}
            )
        }

        composeTestRule.onNodeWithContentDescription(
            context.getString(R.string.action_refresh)
        ).assertDoesNotExist()
    }
}
