package org.torproject.vpn.ui.configure

import androidx.core.os.bundleOf
import androidx.navigation.Navigation
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.pressBack
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Test
import org.junit.runner.RunWith
import org.torproject.vpn.R
import org.torproject.vpn.ui.help.OfflineHelpFragment
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import tools.fastlane.screengrab.Screengrab

@RunWith(AndroidJUnit4::class)
@LargeTest
class ConfigureDocumentsScreenshotsTest : ConfigureScreenshotTest() {
    @Test
    fun captureConfigureDocuments() {
        openConfigure()
        navigateFromConfigure(R.id.action_configureFragment_to_PrivacyPolicy)
        tryResolve(onView(withId(R.id.wv_help)), matches(isCompletelyDisplayed()), 15)
        Screengrab.screenshot("11-privacy-policy")
        onView(withId(R.id.toolbar)).perform(pressBack())

        navigateFromConfigure(R.id.action_configureFragment_to_Licenses)
        tryResolve(onView(withId(R.id.wv_help)), matches(isCompletelyDisplayed()), 15)
        Screengrab.screenshot("12-open-source-licenses")
    }

    @Test
    fun captureTroubleshootingDocuments() {
        openConfigure()
        navigateToOfflineHelp(OfflineHelpFragment.HELP_PAGE_PRIVATE_DNS)
        tryResolve(onView(withId(R.id.wv_help)), matches(isCompletelyDisplayed()), 15)
        Thread.sleep(2_000)
        Screengrab.screenshot("39-private-dns-help")

        onView(withId(R.id.toolbar)).perform(pressBack())
        navigateToOfflineHelp(OfflineHelpFragment.HELP_PAGE_BUG_REPORT)
        tryResolve(onView(withId(R.id.wv_help)), matches(isCompletelyDisplayed()), 15)
        Thread.sleep(2_000)
    }

    private fun navigateToOfflineHelp(page: Int) {
        activityRule.scenario.onActivity { activity ->
            Navigation.findNavController(activity, R.id.nav_host_fragment_activity_main).navigate(
                R.id.offlineHelpFragment,
                bundleOf("argHelpPageID" to page)
            )
        }
    }
}
