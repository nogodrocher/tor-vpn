package org.torproject.vpn.ui.workflow

import android.Manifest
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.filters.LargeTest
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.UiDevice
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.utils.ConnectHelper
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.vpn.ConnectionState
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

/**
 * Tor VPN must not crash when started in airplane mode, or when restarted while still offline.
 * A crash kills the instrumentation too, so the test then fails with "Process crashed".
 *
 * The test runs inside the app process, so the restart relaunches MainActivity only.
 * TorApplication.onCreate runs once, before airplane mode is enabled.
 */
@LargeTest
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.R) // `cmd connectivity airplane-mode` needs API 30
class AirplaneModeTest {

    // ConnectFragmentTest covers the notification permission dialog. POST_NOTIFICATIONS is API 33+.
    @get:Rule
    val notificationPermissionRule: TestRule =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TestRule { base, _ -> base }
        }

    private lateinit var device: UiDevice
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setup() {
        device = UiDevice.getInstance(getInstrumentation())
        // Earlier tests can leave the VPN running.
        stopVpn()
    }

    @After
    fun tearDown() {
        try {
            stopVpn()
        } finally {
            try {
                setAirplaneMode(enabled = false)
                waitForPhysicalNetwork(available = true)
            } finally {
                try {
                    if (::scenario.isInitialized) {
                        scenario.close()
                    }
                } catch (_: Exception) {
                    // Ignore scenario cleanup exceptions
                }
            }
        }
    }

    @Test
    fun testNoCrashWhenStartedInAirplaneMode() {
        setAirplaneMode(enabled = true)
        waitForPhysicalNetwork(available = false)

        // 1. Start the app offline.
        scenario = BridgeWorkflowHelper.arrangeMainActivity()
        BridgeWorkflowHelper.verifyConnectScreenInitialState()
        assertAppStaysAlive()

        // 2. Start the VPN offline. Tor can't bootstrap.
        ConnectHelper.startConnecting(device)
        assertNoInternetShown()
        assertAppStaysAlive()
        assertNotConnected()

        // 3. Restart the app offline. The VPN service keeps running, as after a swipe-away,
        // so the connect screen shows "No internet" and "Cancel" instead of the info cards.
        scenario.close()
        waitFor(ACTIVITY_TIMEOUT, "MainActivity did not close") { !isMainActivityResumed() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        tryResolve(
            onView(withId(R.id.tv_connect_action_btn)),
            matches(allOf(isCompletelyDisplayed(), withText(R.string.action_cancel)))
        )
        assertNoInternetShown()
        assertAppStaysAlive()
        assertNotConnected()
    }

    private fun assertNoInternetShown() {
        tryResolve(
            onView(withId(R.id.toolbar)),
            matches(hasDescendant(withText(R.string.no_internet)))
        )
    }

    private fun assertNotConnected() {
        assertNotEquals(
            "VPN must not report connected without internet",
            ConnectionState.CONNECTED,
            VpnStatusObservable.statusLiveData.value
        )
    }

    /** Gives background work time to hit the missing network, then checks the app is still up. */
    private fun assertAppStaysAlive() {
        SystemClock.sleep(STABILITY_WINDOW.inWholeMilliseconds)
        getInstrumentation().waitForIdleSync()
        if (!isMainActivityResumed()) {
            throw AssertionError("MainActivity is no longer in the foreground")
        }
    }

    private fun isMainActivityResumed(): Boolean {
        var resumed = false
        getInstrumentation().runOnMainSync {
            resumed = ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .any { it is MainActivity }
        }
        return resumed
    }

    private fun setAirplaneMode(enabled: Boolean) {
        val mode = if (enabled) "enable" else "disable"
        val expected = if (enabled) "1" else "0"
        device.executeShellCommand("cmd connectivity airplane-mode $mode")
        waitFor(NETWORK_TIMEOUT, "Airplane mode was not ${mode}d") {
            device.executeShellCommand("settings get global airplane_mode_on").trim() == expected
        }
    }

    /** Waits until a Wi-Fi or cellular internet network is [available] or gone. Ignores VPNs. */
    private fun waitForPhysicalNetwork(available: Boolean) {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val state = if (available) "available" else "gone"
        waitFor(NETWORK_TIMEOUT, "Physical network not $state") {
            @Suppress("DEPRECATION")
            val hasPhysicalNetwork = connectivityManager.allNetworks.any { network ->
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                    ?: return@any false
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    (
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                        )
            }
            hasPhysicalNetwork == available
        }
    }

    private fun stopVpn() {
        if (!VpnStatusObservable.isVPNActive()) {
            return
        }
        VpnServiceCommand.stopVpn(context)
        waitFor(VPN_STOP_TIMEOUT, "VPN did not stop") { !VpnStatusObservable.isVPNActive() }
    }

    private fun waitFor(timeout: Duration, message: String, condition: () -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + timeout
        while (deadline.hasNotPassedNow()) {
            if (condition()) {
                return
            }
            SystemClock.sleep(POLL_INTERVAL.inWholeMilliseconds)
        }
        if (!condition()) {
            throw AssertionError("$message within $timeout")
        }
    }

    companion object {
        private val STABILITY_WINDOW = 10.seconds
        private val NETWORK_TIMEOUT = 30.seconds
        private val VPN_STOP_TIMEOUT = 30.seconds
        private val ACTIVITY_TIMEOUT = 10.seconds
        private val POLL_INTERVAL = 250.milliseconds
    }
}
