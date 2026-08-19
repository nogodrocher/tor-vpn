package org.torproject.vpn.ui.configure

import androidx.navigation.Navigation
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.activityScenarioRule
import org.junit.Before
import org.junit.Rule
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.utils.PreferenceHelper
import tools.fastlane.screengrab.Screengrab
import tools.fastlane.screengrab.UiAutomatorScreenshotStrategy
import tools.fastlane.screengrab.locale.LocaleTestRule

abstract class ConfigureScreenshotTest {
    @get:Rule
    val activityRule = activityScenarioRule<MainActivity>()

    @Rule
    @JvmField
    val localeTestRule = LocaleTestRule()

    @Before
    fun setup() {
        Screengrab.setDefaultScreenshotStrategy(UiAutomatorScreenshotStrategy())
        PreferenceHelper(ApplicationProvider.getApplicationContext()).shouldShowGuide = false
        activityRule.scenario.recreate()
    }

    protected fun openConfigure() {
        onView(withId(R.id.configure_fragment)).perform(click())
        onView(withId(R.id.app_icon)).check(matches(isDisplayed()))
    }

    protected fun navigateFromConfigure(actionId: Int) {
        activityRule.scenario.onActivity { activity ->
            Navigation.findNavController(
                activity,
                R.id.nav_host_fragment_activity_main
            ).navigate(actionId)
        }
    }
}
