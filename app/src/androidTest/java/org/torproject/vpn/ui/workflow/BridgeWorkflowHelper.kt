package org.torproject.vpn.ui.workflow

import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.UiDevice
import org.hamcrest.CoreMatchers.containsString
import org.torproject.vpn.ComposeActivity
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.utils.ConnectHelper
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.getString
import org.torproject.vpn.vpn.ConnectionState
import org.torproject.vpn.vpn.VpnStatusObservable

object BridgeWorkflowHelper {

    fun arrangeMainActivity(): ActivityScenario<MainActivity> {
        val preferenceHelper = PreferenceHelper(ApplicationProvider.getApplicationContext())
        preferenceHelper.clear()
        preferenceHelper.shouldShowGuide = false
        VpnStatusObservable.update(ConnectionState.INIT)
        return ActivityScenario.launch(MainActivity::class.java)
    }

    fun verifyConnectScreenInitialState() {
        tryResolve(
            onView(withId(R.id.cl_connection_card)),
            matches(isCompletelyDisplayed())
        )
        tryResolve(
            onView(withId(R.id.cl_apps_card)),
            matches(isCompletelyDisplayed())
        )
    }

    fun navigateToBridgesScreen(composeTestRule: ComposeTestRule) {
        // Navigate to Bridge settings screen by clicking connection card
        onView(withId(R.id.cl_connection_card)).perform(click())

        // Bridge Settings screen
        composeTestRule.waitUntil(timeoutMillis = 10_000) {
            composeTestRule.onNodeWithText(getString(R.string.bridges)).isDisplayed()
        }
        composeTestRule.onNodeWithText(getString(R.string.bridges)).assertIsDisplayed()
    }

    fun navigateToConnectScreen(composeTestRule: ComposeTestRule) {
        // Click top bar back button to return to Connect screen
        composeTestRule.onNodeWithContentDescription(
            getString(R.string.accessibility_back_button)
        ).performClick()

        waitForMainActivityReady()

        // Connect Screen with custom bridges configured
        tryResolve(
            onView(withId(R.id.cl_connection_card)),
            matches(isCompletelyDisplayed())
        )
        tryResolve(
            onView(withId(R.id.cl_connection_card)),
            matches(
                hasDescendant(
                    withText(containsString("(added by you)"))
                )
            )
        )
    }

    /**
     * Waits until [ComposeActivity] is destroyed and [MainActivity] is resumed with window focus.
     * ComposeActivity is destroyed only after the transition back to MainActivity has finished.
     */
    private fun waitForMainActivityReady(timeoutMs: Long = 10_000) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            var ready = false
            getInstrumentation().runOnMainSync {
                val registry = ActivityLifecycleMonitorRegistry.getInstance()
                val composeActivityAlive = Stage.entries
                    .filter { it != Stage.DESTROYED }
                    .any { stage ->
                        registry.getActivitiesInStage(stage).any { it is ComposeActivity }
                    }
                val mainActivityFocused = registry.getActivitiesInStage(Stage.RESUMED)
                    .any { it is MainActivity && it.hasWindowFocus() }
                ready = !composeActivityAlive && mainActivityFocused
            }
            if (ready) {
                getInstrumentation().waitForIdleSync()
                return
            }
            SystemClock.sleep(100)
        }
        throw AssertionError("MainActivity not ready for input within ${timeoutMs}ms")
    }

    fun reconnect(device: UiDevice?) {
        // Connect VPN with custom bridges. Bootstrapping through bridges is slower
        // than a direct connection, so allow more time than the default.
        ConnectHelper.connect(device, takeScreenshots = false)

        // Confirm connected state
        tryResolve(
            onView(withId(R.id.toolbar)),
            matches(
                hasDescendant(withText(R.string.state_connected))
            ),
            120
        )
        tryResolve(
            onView(withId(R.id.cl_down_stat)),
            matches(isCompletelyDisplayed())
        )
        tryResolve(
            onView(withId(R.id.cl_up_stat)),
            matches(isCompletelyDisplayed())
        )
    }
}
