package org.torproject.vpn.ui.configure

import androidx.navigation.Navigation
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.hamcrest.CoreMatchers.not
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.vpn.R
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.utils.PreferenceHelper
import tools.fastlane.screengrab.Screengrab

@RunWith(AndroidJUnit4::class)
@LargeTest
class BridgeScreenshotsTest : ConfigureScreenshotTest() {
    private companion object {
        const val INVALID_BRIDGE_ONE = "not a bridge"
        const val INVALID_BRIDGE_TWO = "not another bridge"
        const val OBFUSCATED_BRIDGE_ONE =
            "obfs4 37.218.245.14:38224 D9A82D2F9C2F65A18407B1D2B764F130847F8B5D " +
                "cert=bjRaMrr1BRiAW8IE9U5z27fQaYgOhX1UCmOpg2pFpoMvo6ZgQMzLsaTzzQNTlm7hNcb+Sg iat-mode=0"
        const val OBFUSCATED_BRIDGE_TWO =
            "obfs4 209.148.46.65:443 74FAD13168806246602538555B5521A0383A1875 " +
                "cert=ssH+9rP8dG2NLDN2XuFw63hIO/9MNNinLmxQDpVa+7kTOa9/m+tGWT1SmSYpQ9uTBGa6Hw iat-mode=0"
    }

    @Test
    fun captureBridgeBot() {
        resetBridges()
        openBridgeOptions()
        Screengrab.screenshot("06-connection-settings")

        onView(withText(R.string.get_new_bridges)).perform(scrollTo())

        onView(withText(R.string.bridge_bot)).perform(scrollTo(), click())
        onView(withText(R.string.new_bridges)).check(matches(isDisplayed()))
        Screengrab.screenshot("17-bridge-bot")

        onView(withText(R.string.new_bridges)).perform(click())
        onView(withText(R.string.fetching_bridges)).check(matches(isDisplayed()))
        Screengrab.screenshot("17-bridge-bot-fetching")

        tryResolve(onView(withText(R.string.use_bridges)), matches(isDisplayed()), 30)
        Screengrab.screenshot("17-bridge-bot-results")

        onView(withText(R.string.use_bridges)).perform(click())
        onView(
            withId(com.google.android.material.R.id.snackbar_action)
        ).check(matches(isDisplayed()))
        Screengrab.screenshot("17-bridge-bot-saved")
    }

    @Test
    fun captureBridgeAddresses() {
        resetBridges()
        openBridgeOptions()
        onView(withId(R.id.bridge_entry)).perform(scrollTo(), click())
        onView(withText(R.string.bridge_addresses)).check(matches(isDisplayed()))
        onView(withId(R.id.textinput_bridges)).perform(closeSoftKeyboard())
        Screengrab.screenshot("16-add-bridges")

        onView(withId(R.id.textinput_bridges)).perform(
            replaceText("$INVALID_BRIDGE_ONE\n$INVALID_BRIDGE_TWO\n"),
            closeSoftKeyboard()
        )
        onView(withText(invalidBridgeMessage())).check(matches(isDisplayed()))
        onView(withText(R.string.action_save)).check(matches(not(isEnabled())))
        Screengrab.screenshot("16-add-bridges-errors")

        onView(withText(INVALID_BRIDGE_ONE)).perform(click())
        onView(withId(R.id.textinput_bridges)).perform(replaceText(""))
        onView(withText(INVALID_BRIDGE_TWO)).perform(click())
        onView(withId(R.id.textinput_bridges)).perform(
            replaceText("$OBFUSCATED_BRIDGE_ONE\n$OBFUSCATED_BRIDGE_TWO\n"),
            closeSoftKeyboard()
        )
        onView(withText(validBridgeMessage())).check(matches(isDisplayed()))
        onView(withText(R.string.action_save)).check(matches(isEnabled()))
        Screengrab.screenshot("16-add-bridges-multiple")

        onView(withText(R.string.action_save)).perform(click())
        onView(withText(R.string.bridge_options)).check(matches(isDisplayed()))
        onView(withId(R.id.radio_manual)).check(matches(isDisplayed()))
        Screengrab.screenshot("16-add-bridges-saved")
    }

    @Test
    fun captureBuiltInBridgeOptions() {
        resetBridges()
        openBridgeOptions()

        onView(withId(R.id.radio_obfs4)).perform(click())
        onView(withId(R.id.radio_obfs4)).check(matches(isDisplayed()))
        Screengrab.screenshot("32-bridge-options-obfs4")

        onView(withId(R.id.radio_snowflake)).perform(click())
        onView(withId(R.id.radio_snowflake)).check(matches(isDisplayed()))
        Screengrab.screenshot("33-bridge-options-snowflake")
    }

    @Test
    fun captureBridgeBotFailure() {
        resetBridges()
        openBridgeOptions()

        onView(withText(R.string.bridge_bot)).perform(scrollTo(), click())
        onView(withText(R.string.new_bridges)).check(matches(isDisplayed()))

        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        try {
            // cut all connectivity so the bridge fetch deterministically fails
            device.executeShellCommand("svc wifi disable")
            device.executeShellCommand("svc data disable")

            onView(withText(R.string.new_bridges)).perform(click())
            // the failure shows an error toast (LENGTH_LONG) and returns the bot
            // to its welcome message; capture while the toast is still up
            Thread.sleep(3_000)
            tryResolve(onView(withText(R.string.bot_msg_welcome)), matches(isDisplayed()), 30)
            Screengrab.screenshot("51-bridge-bot-failure")
        } finally {
            device.executeShellCommand("svc wifi enable")
            device.executeShellCommand("svc data enable")
            // wait out the error toast (LENGTH_LONG) so it can't cover the
            // snackbar captured by the next test
            Thread.sleep(4_000)
        }
    }

    @Test
    fun captureDuplicateBridgeSnackbar() {
        resetBridges()
        openBridgeOptions()
        onView(withId(R.id.bridge_entry)).perform(scrollTo(), click())
        onView(withText(R.string.bridge_addresses)).check(matches(isDisplayed()))
        onView(withId(R.id.textinput_bridges)).perform(closeSoftKeyboard())

        // Add the first bridge so the second paste is detected as a duplicate.
        onView(withId(R.id.textinput_bridges)).perform(
            replaceText("$OBFUSCATED_BRIDGE_ONE\n"),
            closeSoftKeyboard()
        )

        // Paste the same bridge again and capture the duplicate snackbar as soon
        // as UiAutomator sees it. The snackbar is LENGTH_SHORT, so an Espresso
        // assert-before-shot would miss it.
        onView(withId(R.id.textinput_bridges)).perform(replaceText("$OBFUSCATED_BRIDGE_ONE\n"))
        val snackbarText = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(R.string.duplicate_addresses)
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.wait(Until.findObject(By.text(snackbarText)), 5_000)
        Screengrab.screenshot("52-bridge-duplicate-snackbar")
        resetBridges()
    }

    private fun resetBridges() {
        PreferenceHelper(ApplicationProvider.getApplicationContext()).apply {
            bridgeLines = emptyList()
            bridgeType = PreferenceHelper.Companion.BridgeType.None
        }
    }

    private fun openBridgeOptions() {
        activityRule.scenario.onActivity { activity ->
            Navigation.findNavController(activity, R.id.nav_host_fragment_activity_main)
                .navigate(R.id.configure_fragment)
        }
        onView(withId(R.id.app_icon)).check(matches(isDisplayed()))
        onView(withId(R.id.bridges)).perform(scrollTo(), click())
        onView(withText(R.string.bridge_options)).check(matches(isDisplayed()))
    }

    private fun invalidBridgeMessage(): String =
        ApplicationProvider.getApplicationContext<android.content.Context>()
            .resources.getQuantityString(
                R.plurals.n_invalid_bridges,
                2,
                2,
                1
            )

    private fun validBridgeMessage(): String =
        ApplicationProvider.getApplicationContext<android.content.Context>()
            .resources.getQuantityString(
                R.plurals.n_bridges,
                2,
                "2 obfs4"
            )
}
