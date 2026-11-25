package org.torproject.vpn.ui.workflow

import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.torproject.vpn.BuildConfig
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.utils.ConnectHelper
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable

/**
 * A regular browser (not Tor Browser) must exit through Tor while the VPN is connected:
 * https://check.torproject.org must show "Congratulations. This browser is configured to use Tor."
 *
 * Uses the defaults (all apps protected, no bridges), so the browser goes through the VPN.
 */
@LargeTest
class TorExitBrowserTest {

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
    private var browserPackage: String? = null

    @Before
    fun setup() {
        device = UiDevice.getInstance(getInstrumentation())
        stopVpn()
    }

    @After
    fun tearDown() {
        browserPackage?.let { device.executeShellCommand("am force-stop $it") }
        try {
            if (::scenario.isInitialized) {
                scenario.close()
            }
        } catch (_: Exception) {
            // Ignore scenario cleanup exceptions while the browser is in the foreground
        } finally {
            stopVpn()
        }
    }

    @Test
    fun testBrowserExitsThroughTor() {
        val browser = resolveDefaultBrowser()
        assumeTrue("No browser installed that handles https links", browser != null)
        browserPackage = browser

        scenario = BridgeWorkflowHelper.arrangeMainActivity()
        BridgeWorkflowHelper.verifyConnectScreenInitialState()
        ConnectHelper.connect(device, takeScreenshots = false)
        tryResolve(
            onView(withId(R.id.toolbar)),
            matches(hasDescendant(withText(R.string.state_connected))),
            120
        )

        openInBrowser(browser!!, CHECK_URL)
        waitForTorCheckResult(browser)
    }

    /**
     * Returns the default https handler package, or null if none is installed or no default is
     * set. Uses the shell, which is not subject to package visibility filtering.
     */
    private fun resolveDefaultBrowser(): String? {
        val output = device.executeShellCommand(
            "cmd package resolve-activity --brief " +
                "-a android.intent.action.VIEW " +
                "-c android.intent.category.BROWSABLE " +
                "-d $CHECK_URL"
        )
        // Last line is "<package>/<activity>", "No activity found", or the "android" chooser.
        val component = output.trim().lineSequence().lastOrNull()?.trim().orEmpty()
        val pkg = component.substringBefore('/', missingDelimiterValue = "")
        return pkg.takeIf {
            it.isNotEmpty() &&
                it != "android" &&
                !it.startsWith("com.android.internal.app") &&
                it != BuildConfig.APPLICATION_ID
        }
    }

    private fun openInBrowser(browser: String, url: String) {
        // Fresh browser process, so no connection from before the VPN is reused.
        device.executeShellCommand("am force-stop $browser")
        device.executeShellCommand(
            "am start -W -a android.intent.action.VIEW " +
                "-c android.intent.category.BROWSABLE -p $browser -d $url"
        )
        val opened = device.wait(
            Until.hasObject(By.pkg(browser).depth(0)),
            BROWSER_LAUNCH_TIMEOUT.inWholeMilliseconds
        )
        if (!opened) {
            throw AssertionError("Browser $browser did not open within $BROWSER_LAUNCH_TIMEOUT")
        }
    }

    /** Waits for the page verdict, dismissing browser first-run screens meanwhile. */
    private fun waitForTorCheckResult(browser: String) {
        val success = By.pkg(browser).text(SUCCESS_PATTERN)
        val failure = By.pkg(browser).text(FAILURE_PATTERN)
        val deadline = TimeSource.Monotonic.markNow() + PAGE_LOAD_TIMEOUT
        while (deadline.hasNotPassedNow()) {
            if (device.hasObject(failure)) {
                throw AssertionError("check.torproject.org reports that $browser does not use Tor")
            }
            if (device.hasObject(success)) {
                return
            }
            dismissFirstRunScreens(browser)
            SystemClock.sleep(POLL_INTERVAL.inWholeMilliseconds)
        }
        throw AssertionError(
            "check.torproject.org did not report Tor usage in $browser within $PAGE_LOAD_TIMEOUT"
        )
    }

    private fun stopVpn() {
        if (!VpnStatusObservable.isVPNActive()) {
            return
        }
        VpnServiceCommand.stopVpn(ApplicationProvider.getApplicationContext())
    }

    private fun dismissFirstRunScreens(browser: String) {
        val button = device.findObject(By.pkg(browser).clickable(true).text(FIRST_RUN_PATTERN))
            ?: device.findObject(By.pkg(browser).clickable(true).desc(FIRST_RUN_PATTERN))
            ?: return
        Log.i(
            TAG,
            "Dismissing browser first-run screen: ${button.text ?: button.contentDescription}"
        )
        button.click()
        device.waitForIdle()
    }

    companion object {
        private const val TAG = "TorExitBrowserTest"
        private const val CHECK_URL = "https://check.torproject.org"
        private val BROWSER_LAUNCH_TIMEOUT = 15.seconds
        private val PAGE_LOAD_TIMEOUT = 90.seconds
        private val POLL_INTERVAL = 500.milliseconds

        private val SUCCESS_PATTERN: Pattern = Pattern.compile(
            ".*Congratulations\\. This browser is configured to use Tor\\..*",
            Pattern.DOTALL
        )

        // Page heading is "Sorry. You are not using Tor."
        private val FAILURE_PATTERN: Pattern = Pattern.compile(
            ".*You are not using Tor.*",
            Pattern.DOTALL
        )

        // Chrome and Firefox first-run buttons that skip sign-in or accept defaults.
        private val FIRST_RUN_PATTERN: Pattern = Pattern.compile(
            "(?i)(Use without an account|Accept & continue|Accept and continue|" +
                "No thanks|No, thanks|Not now|Skip|Got it|Continue|Done)"
        )
    }
}
