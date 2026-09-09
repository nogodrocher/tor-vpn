package org.torproject.vpn.ui.approuting

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.activityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject
import androidx.test.uiautomator.UiSelector
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.database.AppDatabase
import org.torproject.vpn.database.app.App
import org.torproject.vpn.database.app.Category
import org.torproject.vpn.extensions.navigateTo
import org.torproject.vpn.ui.navigation.Destination
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.vpn.ConnectionState
import org.torproject.vpn.vpn.VpnStatusObservable
import tools.fastlane.screengrab.Screengrab
import tools.fastlane.screengrab.UiAutomatorScreenshotStrategy
import tools.fastlane.screengrab.locale.LocaleTestRule

@RunWith(AndroidJUnit4::class)
@LargeTest
class AppNavigationScreenshotsTest {
    private companion object {
        const val CHROME = "Chrome"
        const val CHROME_PACKAGE = "com.android.chrome"
        const val TOR_APP_NAME = "Tor VPN"
        const val NO_RESULTS_QUERY = "no-such-app"
        const val UI_TIMEOUT_MILLIS = 10_000L
    }

    @get:Rule
    val rule = activityScenarioRule<MainActivity>()

    @Rule
    @JvmField
    val localeTestRule = LocaleTestRule()

    private lateinit var device: UiDevice
    private lateinit var context: Context

    @Before
    fun setup() {
        Screengrab.setDefaultScreenshotStrategy(UiAutomatorScreenshotStrategy())
        context = ApplicationProvider.getApplicationContext()
        PreferenceHelper(context).apply {
            shouldShowGuide = false
            recentSearches = emptyList()
        }
        runBlocking {
            AppDatabase.getDatabase(context).appDao().updateGlobalRouting(true)
        }
        rule.scenario.recreate()
        VpnStatusObservable.update(ConnectionState.CONNECTED)
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    }

    @Test
    fun captureRefreshAllCircuitsDialog() {
        openAppRouting()
        Screengrab.screenshot("05-app-routing")
        findByDescription(R.string.action_refresh_circuits).click()
        findByText(R.string.refresh_all_circuits)
        Screengrab.screenshot("21-refresh-all-circuits")
        findByText(R.string.action_cancel).click()
    }

    @Test
    fun captureSearchAndAppDetailDestinations() {
        openAppRouting()
        findByDescription(R.string.action_search).click()
        val searchInput = findSearchInput()
        findByText(R.string.search_hint)
        Screengrab.screenshot("22-app-search-empty")

        searchInput.setText(NO_RESULTS_QUERY)
        findByText(R.string.search_error_title)
        Screengrab.screenshot("23-app-search-no-results")

        findByDescription(R.string.action_clear).click()
        searchInput.setText(CHROME)
        val chromeResult = findAppResult()
        Screengrab.screenshot("24-app-search-results")

        chromeResult.click()
        findByText(R.string.action_protect_this_app)
        Screengrab.screenshot("25-app-detail")

        findByDescription(R.string.action_refresh).click()
        findByText(R.string.reload_app_circuits)
        Screengrab.screenshot("26-refresh-app-circuit")
        findByText(R.string.action_cancel).click()
    }

    @Test
    fun captureExpandedSystemApps() {
        openAppRouting()
        scrollToText(context.getString(R.string.app_routing_system_apps))

        findByTextMatches("Show \\d+ apps").click()
        findByTextMatches("Hide \\d+ apps")
        assertTrue(
            "Expanded system apps list scrolls",
            device.swipe(540, 2_000, 540, 900, 20)
        )
        Screengrab.screenshot("27-app-routing-system-apps-expanded")
    }

    @Test
    fun captureRecentSearches() {
        PreferenceHelper(context).recentSearches = listOf("Chrome", "Calendar")
        openAppRouting()
        findByDescription(R.string.action_search).click()
        findByText(R.string.category_header_recent)
        Screengrab.screenshot("41-app-search-recent")

        val clearAll = findByText(R.string.action_clear_all)
        clearAll.click()
        assertTrue(
            "Recent searches clear before the screenshot",
            clearAll.waitUntilGone(UI_TIMEOUT_MILLIS)
        )
    }

    @Test
    fun captureUnprotectedAppStates() {
        runBlocking {
            AppDatabase.getDatabase(context).appDao().updateGlobalRouting(false)
        }
        openAppRouting()
        findByText(R.string.action_protect_all_apps)
        Screengrab.screenshot("43-app-routing-none-protected")

        findByDescription(R.string.action_search).click()
        val searchInput = findSearchInput()
        searchInput.setText(CHROME)
        findAppResult().click()
        findByText(R.string.action_protect_this_app)
        Screengrab.screenshot("44-app-detail-unprotected")
    }

    @Test
    fun captureSingleAppDisabled() {
        runBlocking {
            AppDatabase.getDatabase(context).appDao().updateRouting(CHROME_PACKAGE, false)
        }
        openAppRouting()
        Screengrab.screenshot("47-app-routing-app-disabled")
    }

    @Test
    fun captureAppRoutingDisconnected() {
        try {
            VpnStatusObservable.update(ConnectionState.INIT)
            openAppRouting()
            assertTrue(
                "Refresh circuits action is hidden while disconnected",
                device.findObject(
                    UiSelector().description(context.getString(R.string.action_refresh_circuits))
                ).waitUntilGone(UI_TIMEOUT_MILLIS)
            )
            Screengrab.screenshot("49-app-routing-disconnected")
        } finally {
            VpnStatusObservable.update(ConnectionState.CONNECTED)
        }
    }

    @Test
    fun captureTorAppDetail() {
        val packageName = context.packageName
        val uid = context.packageManager.getApplicationInfo(packageName, 0).uid
        runBlocking {
            AppDatabase.getDatabase(context).appDao().insert(
                listOf(
                    App(
                        packageName = packageName,
                        name = TOR_APP_NAME,
                        uid = uid,
                        category = Category.TOR,
                        isRoutingEnabled = false
                    )
                )
            )
        }
        try {
            openAppRouting()
            findByText(R.string.app_routing_tor_apps)
            val torApp = device.findObject(
                UiSelector().clickable(true).childSelector(UiSelector().text(TOR_APP_NAME))
            )
            assertTrue("$TOR_APP_NAME is visible", torApp.waitForExists(UI_TIMEOUT_MILLIS))
            torApp.click()
            findByText(R.string.tor_powered_app)
            findByText(context.getString(R.string.action_open_app, TOR_APP_NAME))
            Screengrab.screenshot("50-app-detail-tor-app")
        } finally {
            // leave the detail screen before deleting the row: AppDetailViewModel
            // collects AppDao.getApp(), which crashes on an empty result
            device.findObject(
                UiSelector().description(context.getString(R.string.accessibility_back_button))
            ).click()
            findByDescription(R.string.action_search)
            runBlocking {
                AppDatabase.getDatabase(context).appDao().delete(packageName)
            }
        }
    }

    private fun openAppRouting() {
        rule.scenario.onActivity { activity ->
            activity.navigateTo(Destination.AppRouting)
        }
        findByDescription(R.string.action_search)
    }

    private fun findSearchInput(): UiObject {
        val searchInput = device.findObject(UiSelector().className("android.widget.EditText"))
        assertTrue("Search field is visible", searchInput.waitForExists(UI_TIMEOUT_MILLIS))
        return searchInput
    }

    private fun findAppResult(): UiObject {
        val appResult = device.findObject(
            UiSelector().clickable(true).childSelector(UiSelector().text(CHROME))
        )
        assertTrue("$CHROME result is visible", appResult.waitForExists(UI_TIMEOUT_MILLIS))
        return appResult
    }

    private fun findByText(stringRes: Int): UiObject = findByText(context.getString(stringRes))

    private fun findByText(text: String): UiObject =
        device.findObject(UiSelector().text(text)).also { uiObject ->
            assertTrue(
                "$text is visible",
                uiObject.waitForExists(UI_TIMEOUT_MILLIS)
            )
        }

    private fun findByTextMatches(pattern: String): UiObject =
        device.findObject(UiSelector().textMatches(pattern)).also { uiObject ->
            assertTrue(
                "$pattern is visible",
                uiObject.waitForExists(UI_TIMEOUT_MILLIS)
            )
        }

    private fun scrollToText(text: String): UiObject {
        repeat(8) {
            device.findObject(UiSelector().text(text)).takeIf { it.exists() }?.let { return it }
            assertTrue("App Routing list scrolls", device.swipe(540, 2_000, 540, 900, 20))
        }
        return findByText(text)
    }

    private fun findByDescription(stringRes: Int): UiObject =
        device.findObject(UiSelector().description(context.getString(stringRes))).also { uiObject ->
            assertTrue(
                "${context.getString(stringRes)} is visible",
                uiObject.waitForExists(UI_TIMEOUT_MILLIS)
            )
        }
}
