package org.torproject.vpn.ui.home

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import androidx.appcompat.widget.AppCompatImageButton
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.contrib.RecyclerViewActions
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withParent
import androidx.test.espresso.matcher.ViewMatchers.withResourceName
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry.getInstrumentation
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject
import androidx.test.uiautomator.UiSelector
import java.util.Locale
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.hamcrest.CoreMatchers.instanceOf
import org.hamcrest.CoreMatchers.`is` as Is
import org.hamcrest.CoreMatchers.not
import org.hamcrest.Description
import org.hamcrest.Matcher
import org.hamcrest.Matchers
import org.hamcrest.TypeSafeMatcher
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.vpn.ComposeActivity
import org.torproject.vpn.Constants
import org.torproject.vpn.MainActivity
import org.torproject.vpn.R
import org.torproject.vpn.ui.exitselection.data.ExitNodeAdapter
import org.torproject.vpn.ui.navigation.Destination
import org.torproject.vpn.utils.ConnectHelper
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.utils.Json
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.vpn.ConnectionState
import org.torproject.vpn.vpn.VpnServiceCommand
import org.torproject.vpn.vpn.VpnStatusObservable
import tools.fastlane.screengrab.Screengrab
import tools.fastlane.screengrab.UiAutomatorScreenshotStrategy
import tools.fastlane.screengrab.locale.LocaleTestRule

@RunWith(AndroidJUnit4::class)
@LargeTest
class ConnectFragmentTest {
    @Rule
    @JvmField
    val localeTestRule = LocaleTestRule()

    private var device: UiDevice? = null
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setup() {
        Screengrab.setDefaultScreenshotStrategy(UiAutomatorScreenshotStrategy())
        val instrumentation = getInstrumentation()
        device = UiDevice.getInstance(instrumentation)
    }

    @After
    fun tearDown() {
        if (VpnStatusObservable.isVPNActive()) {
            VpnServiceCommand.stopVpn(ApplicationProvider.getApplicationContext())
            var tries = 0
            while (VpnStatusObservable.statusLiveData.value != ConnectionState.DISCONNECTED &&
                tries++ < 150
            ) {
                Thread.sleep(100)
            }
        }
        if (::scenario.isInitialized) {
            scenario.close()
        }
    }

    private fun arrangeMainActivity(showGuide: Boolean = false) {
        val preferenceHelper = PreferenceHelper(ApplicationProvider.getApplicationContext())
        preferenceHelper.clear()
        preferenceHelper.shouldShowGuide = showGuide
        VpnStatusObservable.update(ConnectionState.INIT)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @Test
    fun test01ExperimentalDialog() {
        arrangeMainActivity(showGuide = true)
        val preferenceHelper = PreferenceHelper(ApplicationProvider.getApplicationContext())
        assertTrue(
            "PreferenceHelper.shouldShowGuide should be true",
            preferenceHelper.shouldShowGuide
        )

        tryResolve(onView(withId(R.id.content_container)), matches(isDisplayed()))
        Screengrab.screenshot("01-connect-initial")
        onView(withId(R.id.btn_start_testing)).perform(click())

        tryResolve(onView(withId(R.id.tv_connect_action_btn)), matches(isCompletelyDisplayed()))
        assertFalse(
            "PreferenceHelper.shouldShowGuide should be false",
            preferenceHelper.shouldShowGuide
        )
    }

    @Test
    fun test02InitialState() {
        arrangeMainActivity()

        onView(withId(R.id.tv_connect_action_btn)).check(matches(isCompletelyDisplayed()))
        onView(withId(R.id.toolbar)).check(matches(isCompletelyDisplayed()))

        onView(withId(R.id.toolbar)).check(matches(hasDescendant(withText(R.string.app_name))))
        onView(withId(R.id.tv_connect_action_btn)).check(matches(withText(R.string.action_connect)))
        onView(withId(R.id.cl_apps_card)).check(matches(isCompletelyDisplayed()))
        onView(withId(R.id.cl_connection_card)).check(matches(isCompletelyDisplayed()))
        Screengrab.screenshot("02-connect-disconnected")
    }

    @Test
    fun test03ClickAppsCardAndBack() {
        arrangeMainActivity()
        val composeActivity = ComponentName(
            getInstrumentation().targetContext,
            ComposeActivity::class.java
        )
        val appRoutingIntent = Matchers.allOf(
            hasComponent(composeActivity),
            hasExtra(
                Constants.INTENT_SCREEN_KEY,
                Json.encodeToString<Destination>(Destination.AppRouting)
            )
        )

        Intents.init()
        try {
            intending(appRoutingIntent).respondWith(
                Instrumentation.ActivityResult(
                    Activity.RESULT_OK,
                    null
                )
            )
            onView(withId(R.id.cl_apps_card)).perform(click())
            intended(appRoutingIntent)
        } finally {
            Intents.release()
        }

        tryResolve(
            onView(withId(R.id.tv_connect_action_btn)),
            matches(isCompletelyDisplayed()),
            5
        )
    }

    @Test
    fun test04ClickConnectionCardAndBack() {
        arrangeMainActivity()

        onView(withId(R.id.cl_connection_card)).perform(click())

        onView(withId(R.id.toolbar)).check(
            matches(
                Matchers.allOf(
                    isDisplayed(),
                    hasDescendant(withText(R.string.bridges))
                )
            )
        )

        onView(
            Matchers.allOf(
                instanceOf(AppCompatImageButton::class.java),
                withParent(withId(R.id.toolbar))
            )
        ).perform(click())

        onView(withId(R.id.tv_connect_action_btn)).check(matches(isCompletelyDisplayed()))
        onView(withId(R.id.tv_connect_action_btn)).check(matches(withText(R.string.action_connect)))
    }

    @Test
    fun test05Connect() {
        arrangeMainActivity()

        // determine required permissions
        var needsNotificationPermission = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    ApplicationProvider.getApplicationContext(),
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                needsNotificationPermission = true
            }
        }
        val needsVpnPermission =
            VpnService.prepare(ApplicationProvider.getApplicationContext()) != null

        // start VPN
        onView(withId(R.id.tv_connect_action_btn)).perform(click())

        if (needsNotificationPermission) {
            // handle Notification permission dialog
            val okButton: UiObject = device!!.findObject(UiSelector().text("Allow"))
            okButton.waitForExists(5_000)
            Screengrab.screenshot("45-notification-permission")
            okButton.click()
        }

        if (needsVpnPermission) {
            // handle VPN permission dialog
            val okButton = device!!.findObject(
                UiSelector().packageName("com.android.vpndialogs").resourceId("android:id/button1")
            )
            okButton.waitForExists(5_000)
            Screengrab.screenshot("46-vpn-consent")
            okButton.click()
        }

        tryResolve(
            onView(withId(R.id.toolbar)),
            matches(hasDescendant(withText(R.string.state_connected))),
            120
        )
        Screengrab.screenshot("24-connected-stats-wait-until")
    }

    @Test
    fun test06ReinitializeConnectedUIState() {
        arrangeMainActivity()
        ConnectHelper.connect(device, false)

        onView(
            Matchers.allOf(
                withText(R.string.action_configure),
                withResourceName("navigation_bar_item_small_label_view")
            )
        ).perform(click())

        onView(
            Matchers.allOf(
                withText(R.string.action_connect),
                withResourceName("navigation_bar_item_small_label_view")
            )
        ).perform(click())

        onView(
            withId(R.id.toolbar)
        ).check(matches(hasDescendant(withText(R.string.state_connected))))
    }

    @Test
    fun test07Disconnect() {
        arrangeMainActivity()
        ConnectHelper.connect(device, false)

        onView(withId(R.id.tv_connect_action_btn)).perform(click())

        tryResolve(
            onView(withId(R.id.toolbar)),
            matches(hasDescendant(withText(R.string.state_disconnected))),
            5
        )
        assertFalse("VPN should be inactive after disconnect", VpnStatusObservable.isVPNActive())
        onView(withId(R.id.cl_apps_card)).check(matches(not(isDisplayed())))
        onView(withId(R.id.cl_connection_card)).check(matches(not(isDisplayed())))
        Screengrab.screenshot("20-connect-disconnected")
    }

    @Test
    fun test08ReinitializeDisconnectedState() {
        arrangeMainActivity()

        ConnectHelper.connect(device, false)
        onView(withId(R.id.tv_connect_action_btn)).perform(click())
        tryResolve(
            onView(withId(R.id.toolbar)),
            matches(hasDescendant(withText(R.string.state_disconnected))),
            5
        )

        onView(
            Matchers.allOf(
                withText(R.string.action_configure),
                withResourceName("navigation_bar_item_small_label_view")
            )
        ).perform(click())
        onView(
            Matchers.allOf(
                withText(R.string.action_connect),
                withResourceName("navigation_bar_item_small_label_view")
            )
        ).perform(click())

        onView(
            withId(R.id.toolbar)
        ).check(matches(hasDescendant(withText(R.string.state_disconnected))))
        onView(withId(R.id.cl_apps_card)).check(matches(not(isDisplayed())))
        onView(withId(R.id.cl_connection_card)).check(matches(not(isDisplayed())))
    }

    @Test
    fun test09CountrySelection() {
        arrangeMainActivity()
        ConnectHelper.connect(device, false)

        onView(withId(R.id.cl_selection_exit_inner)).perform(click())
        onView(withId(R.id.rv_exit_nodes)).check(matches(isDisplayed()))
        Screengrab.screenshot("07-exit-location")

        onView(withId(R.id.automatic_container)).perform(click())

        onView(withId(R.id.rv_exit_nodes)).perform(
            RecyclerViewActions.actionOnHolderItem(
                Matchers.allOf(
                    Is(instanceOf(ExitNodeAdapter.ExitNodeCellViewHolder::class.java)),
                    containsCountryName(Locale.US)
                ),
                click()
            )
        )

        Screengrab.screenshot("30-exit-location-us-selected")
        pressBack()

        tryResolve(
            onView(withId(R.id.cl_selection_exit_inner)),
            matches(isCompletelyDisplayed()),
            3
        )
        tryResolve(
            onView(withId(R.id.imageView6)),
            matches(
                Matchers.allOf(
                    isCompletelyDisplayed(),
                    withContentDescription("us")
                )
            ),
            3
        )

        Screengrab.screenshot("31-connect-us-selected")

        assertEquals(
            "selected exit country should be the United States",
            "us",
            PreferenceHelper(ApplicationProvider.getApplicationContext()).exitNodeCountry
        )
    }

    @Test
    fun test10CaptureAutomaticExitReverted() {
        arrangeMainActivity()
        ConnectHelper.connect(device, false)

        onView(withId(R.id.cl_selection_exit_inner)).perform(click())
        onView(withId(R.id.rv_exit_nodes)).check(matches(isDisplayed()))

        onView(withId(R.id.rv_exit_nodes)).perform(
            RecyclerViewActions.actionOnHolderItem(
                Matchers.allOf(
                    Is(instanceOf(ExitNodeAdapter.ExitNodeCellViewHolder::class.java)),
                    containsCountryName(Locale.US)
                ),
                click()
            )
        )
        onView(withId(R.id.automatic_container)).perform(click())
        Screengrab.screenshot("53-exit-location-automatic")
        pressBack()

        tryResolve(
            onView(withId(R.id.cl_selection_exit_inner)),
            matches(isCompletelyDisplayed()),
            3
        )
        // in automatic mode the flag (imageView6) is GONE because
        // getFlagByCountryCode() returns null for the empty country code
        tryResolve(
            onView(withId(R.id.imageView6)),
            matches(not(isDisplayed())),
            3
        )
        Screengrab.screenshot("54-connect-automatic-exit")
    }

    @Test
    fun test11CaptureConnectionError() {
        arrangeMainActivity()
        tryResolve(onView(withId(R.id.tv_connect_action_btn)), matches(isCompletelyDisplayed()))

        VpnStatusObservable.update(ConnectionState.CONNECTION_ERROR)
        tryResolve(onView(withId(R.id.include_error)), matches(isDisplayed()))
        Screengrab.screenshot("28-connect-connection-error")
    }

    @Test
    fun test12CapturePrivateDnsError() {
        try {
            setPrivateDnsHostnameMode(true)
            arrangeMainActivity()

            tryResolve(onView(withId(R.id.tv_connect_action_btn)), matches(isDisplayed()))
            tryResolve(onView(withId(R.id.error_dns)), matches(isDisplayed()))
            Screengrab.screenshot("29-connect-private-dns-error")
        } finally {
            setPrivateDnsHostnameMode(false)
        }
    }

    @Test
    fun test13CapturePrivateDnsSnackbar() {
        try {
            setPrivateDnsHostnameMode(true)
            arrangeMainActivity()
            tryResolve(onView(withId(R.id.error_dns)), matches(isDisplayed()))

            setPrivateDnsHostnameMode(false)
            VpnStatusObservable.update(ConnectionState.INIT)
            tryResolve(onView(withText(R.string.error_private_dns_hint)), matches(isDisplayed()), 5)
            Screengrab.screenshot("29b-connect-private-dns-snackbar")
        } finally {
            setPrivateDnsHostnameMode(false)
        }
    }

    private fun setPrivateDnsHostnameMode(enabled: Boolean) {
        if (enabled) {
            device!!.executeShellCommand("settings put global private_dns_mode hostname")
            device!!.executeShellCommand(
                "settings put global private_dns_specifier screenshot.test.invalid"
            )
        } else {
            device!!.executeShellCommand("settings put global private_dns_mode opportunistic")
            device!!.executeShellCommand("settings delete global private_dns_specifier")
        }
    }

    private fun containsCountryName(
        locale: Locale
    ): Matcher<ExitNodeAdapter.ExitNodeCellViewHolder> {
        return object : TypeSafeMatcher<ExitNodeAdapter.ExitNodeCellViewHolder>() {
            override fun matchesSafely(
                customHolder: ExitNodeAdapter.ExitNodeCellViewHolder
            ): Boolean {
                return locale.displayCountry == customHolder.binding.tvTitle.text
            }

            override fun describeTo(description: Description) {
                description.appendText("item with Locale ${locale.displayCountry} found")
            }
        }
    }
}
