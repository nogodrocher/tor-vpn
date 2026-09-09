package org.torproject.vpn.ui.configure

import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.pressBack
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isChecked
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import junit.framework.TestCase.assertTrue
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.onionmasq.logging.LogObservable
import org.torproject.vpn.R
import org.torproject.vpn.database.AppDatabase
import org.torproject.vpn.database.app.App
import org.torproject.vpn.database.app.Category
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.utils.PreferenceHelper
import tools.fastlane.screengrab.Screengrab

@RunWith(AndroidJUnit4::class)
@LargeTest
class ConfigureScreenshotsTest : ConfigureScreenshotTest() {
    @Test
    fun captureConfigureSubpages() {
        openConfigure()
        Screengrab.screenshot("03-settings")

        onView(withId(R.id.app_icon)).perform(click())
        composeText(R.string.launcher_hint)
        Screengrab.screenshot("08-app-icon")
        navigateUpFromCompose()

        onView(withText(R.string.tor_logs)).perform(scrollTo(), click())
        onView(withId(R.id.toolbar)).perform(pressBack())
        LogObservable.getInstance().logList.clear()
        onView(withText(R.string.tor_logs)).perform(scrollTo(), click())
        onView(withText(R.string.tor_logs)).check(matches(isDisplayed()))
        Screengrab.screenshot("09-tor-logs-empty")
        onView(withId(R.id.toolbar)).perform(pressBack())

        onView(withText(R.string.about_tor_vpn)).perform(scrollTo(), click())
        device.waitForIdle()
        Screengrab.screenshot("10-about")
        navigateUpFromCompose()
    }

    @Test
    fun captureConfigureTogglesAndVerboseDialogs() {
        PreferenceHelper(ApplicationProvider.getApplicationContext()).apply {
            startOnBoot = false
            verboseLogging = false
        }
        openConfigure()

        onView(allOf(withId(R.id.smItemSwitch), isDescendantOfA(withId(R.id.quickstart))))
            .perform(scrollTo(), click())
        onView(allOf(withId(R.id.smItemSwitch), isDescendantOfA(withId(R.id.quickstart))))
            .check(matches(isChecked()))
        Screengrab.screenshot("34-settings-connect-automatically")

        onView(allOf(withId(R.id.smItemSwitch), isDescendantOfA(withId(R.id.verbose_logs))))
            .perform(scrollTo(), click())
        onView(withText(R.string.enable_verbose_logs)).check(matches(isDisplayed()))
        Screengrab.screenshot("35-enable-verbose-logs")
        onView(withId(R.id.tv_action)).perform(click())

        onView(allOf(withId(R.id.smItemSwitch), isDescendantOfA(withId(R.id.verbose_logs))))
            .perform(scrollTo(), click())
        onView(withText(R.string.disable_verbose_logs)).check(matches(isDisplayed()))
        Screengrab.screenshot("36-disable-verbose-logs")
        onView(withId(R.id.tv_action_cancel)).perform(click())
    }

    @Test
    fun captureConfigureScrolledToBottom() {
        openConfigure()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val scrollView = UiScrollable(UiSelector().scrollable(true))
        scrollView.setAsVerticalList()
        assertTrue(
            "Configure screen scrolls to the bottom",
            scrollView.scrollToEnd(20)
        )
        Screengrab.screenshot("34c-settings-scrolled-down")
    }

    @Test
    fun captureSomeProtectedLabel() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        try {
            runBlocking {
                AppDatabase.getDatabase(context).appDao().apply {
                    insert(
                        App(
                            packageName = "org.torproject.vpn.screenshot.protected",
                            name = "Screenshot protected app",
                            uid = 20_001,
                            category = Category.OTHER,
                            isRoutingEnabled = true
                        )
                    )
                    insert(
                        App(
                            packageName = "org.torproject.vpn.screenshot.unprotected",
                            name = "Screenshot unprotected app",
                            uid = 20_002,
                            category = Category.OTHER,
                            isRoutingEnabled = false
                        )
                    )
                }
            }
            openConfigure()
            tryResolve(onView(withText(R.string.label_some_protected)), matches(isDisplayed()), 10)
            Screengrab.screenshot("48-configure-apps-some-protected")
        } finally {
            runBlocking {
                AppDatabase.getDatabase(context).appDao().apply {
                    delete("org.torproject.vpn.screenshot.protected")
                    delete("org.torproject.vpn.screenshot.unprotected")
                    updateGlobalRouting(true)
                }
            }
        }
    }

    @Test
    fun captureAlternateIconAndPopulatedLogs() {
        openConfigure()
        onView(withId(R.id.app_icon)).perform(click())
        composeText(R.string.app_name_weather).click()
        navigateUpFromCompose()

        LogObservable.getInstance().addLog("Screenshot test: Tor connection established")
        onView(withText(R.string.tor_logs)).perform(scrollTo(), click())
        tryResolve(onView(withId(R.id.rvLogList)), matches(isDisplayed()), 5)
        Screengrab.screenshot("38-tor-logs-populated")
        onView(withId(R.id.copy)).perform(click())
        Screengrab.screenshot("55-tor-logs-copied")
    }
}
