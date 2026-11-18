package org.torproject.vpn.ui.help.offline

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.torproject.vpn.R
import org.torproject.vpn.utils.getString

@OptIn(ExperimentalTestApi::class)
class OfflineHelpScreenTest {

    @Test
    fun defaultPage_rendersTopBarTitle() = runComposeUiTest {
        setContent {
            OfflineHelpScreen(
                page = OfflineHelpPage.Default
            )
        }
        waitForIdle()
        onNodeWithText(getString(R.string.help)).assertIsDisplayed()
    }

    @Test
    fun bugReportPage_rendersTopBarTitle() = runComposeUiTest {
        setContent {
            OfflineHelpScreen(
                page = OfflineHelpPage.BugReport
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.help)).assertIsDisplayed()
    }

    @Test
    fun licensesPage_rendersTopBarTitle() = runComposeUiTest {
        setContent {
            OfflineHelpScreen(
                page = OfflineHelpPage.Licenses
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.open_source_licenses)).assertIsDisplayed()
    }

    @Test
    fun privacyPolicyPage_rendersTopBarTitle() = runComposeUiTest {
        setContent {
            OfflineHelpScreen(
                page = OfflineHelpPage.PrivacyPolicy
            )
        }
        waitForIdle()

        onNodeWithText(getString(R.string.privacy_policy)).assertIsDisplayed()
    }

    @Test
    fun navigateUp_clicksBackButton_triggersCallback() = runComposeUiTest {
        var navigatedUp = false

        setContent {
            OfflineHelpScreen(
                page = OfflineHelpPage.Default,
                onNavigateUp = { navigatedUp = true }
            )
        }
        waitForIdle()

        onNodeWithContentDescription(getString(R.string.accessibility_back_button)).performClick()
        waitForIdle()

        assertTrue(navigatedUp)
    }
}
