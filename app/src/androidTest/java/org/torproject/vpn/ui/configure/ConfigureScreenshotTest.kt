package org.torproject.vpn.ui.configure

import androidx.navigation.Navigation
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject
import androidx.test.uiautomator.UiSelector
import junit.framework.TestCase.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.utils.PreferenceHelper
import tools.fastlane.screengrab.Screengrab
import tools.fastlane.screengrab.UiAutomatorScreenshotStrategy
import tools.fastlane.screengrab.locale.LocaleTestRule

abstract class ConfigureScreenshotTest {
    @get:Rule
    val activityRule = MainActivityScenarioRule()

    @Rule
    @JvmField
    val localeTestRule = LocaleTestRule()

    protected lateinit var device: UiDevice

    @Before
    fun setup() {
        Screengrab.setDefaultScreenshotStrategy(UiAutomatorScreenshotStrategy())
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        PreferenceHelper(ApplicationProvider.getApplicationContext()).shouldShowGuide = false
        activityRule.scenario.recreate()
    }

    protected fun composeText(stringRes: Int): UiObject = composeText(
        ApplicationProvider.getApplicationContext<android.content.Context>().getString(stringRes)
    )

    protected fun composeText(text: String): UiObject =
        device.findObject(UiSelector().text(text)).also { composeObject ->
            if (!composeObject.exists()) {
                repeat(8) {
                    if (composeObject.exists()) return@repeat
                    device.swipe(540, 2_000, 540, 900, 20)
                }
            }
            assertTrue("$text is visible", composeObject.waitForExists(10_000))
        }

    protected fun navigateUpFromCompose() {
        device.pressBack()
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

/**
 * ComposeActivity is launched from MainActivity by these tests. AndroidX's
 * ActivityScenarioRule can lose the tracked MainActivity state while the
 * secondary activity is being torn down, and then reports a teardown NPE
 * even when the test body succeeded.
 */
class MainActivityScenarioRule : TestRule {
    lateinit var scenario: ActivityScenario<MainActivity>

    override fun apply(base: Statement, description: Description): Statement =
        object : Statement() {
            override fun evaluate() {
                scenario = ActivityScenario.launch(MainActivity::class.java)
                try {
                    base.evaluate()
                } finally {
                    try {
                        scenario.close()
                    } catch (exception: NullPointerException) {
                        if (exception.message !=
                            "Current state was null unexpectedly. Last stage = STARTED"
                        ) {
                            throw exception
                        }
                    }
                }
            }
        }
}
